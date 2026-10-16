#!/usr/bin/env python3
"""Bookkeeper · deploy/caddy 本机可重复验证（仅标准库）。

验证目标（本机回环，不触碰生产）：
  1) Caddyfile.staging 可通过 `caddy validate`；
  2) 静态站点：首页 / changelog / APK 的 GET、HEAD、Content-Length、Last-Modified、Range(206)；
  3) 目录列表关闭；README.md / 启动脚本 / config / .env 等被拒绝（404）；
  4) 仅 3 个白名单 API 路径会被代理到 127.0.0.1:<api-port>，其余 /api/* 一律 404 且**不会**到达后端；
  5) 请求体、Authorization、401/409/422/429 状态码与 Retry-After 正确透传；
  6) 记录 Caddy 默认转发的 X-Forwarded-For 形态（用于生产代理链评估，属 INFO 输出）。

边界：
  - 站点根目录与 stub API 全部使用临时目录 / 回环地址，结束后清理；
  - 不读取、不使用任何真实密钥；不连接生产服务；
  - stub API 仅实现测试所需的固定响应，不写入任何数据库。

用法：
  python deploy/caddy/local_verify.py --caddy <caddy.exe 路径> [--api-port 8001] [--keep]
"""

from __future__ import annotations

import argparse
import http.server
import ipaddress
import json
import os
import shutil
import socket
import socketserver
import subprocess
import sys
import tempfile
import threading
import time
import urllib.error
import urllib.request
from pathlib import Path

STAGING_ADDR = "127.0.0.1:8899"
STUB_REQUESTS: list[dict] = []
RESULTS: list[tuple[str, bool, str]] = []


def record(name: str, ok: bool, detail: str = "") -> None:
    RESULTS.append((name, ok, detail))
    mark = "PASS" if ok else "FAIL"
    print(f"[{mark}] {name}" + (f" — {detail}" if detail else ""))


def port_in_use(host: str, port: int) -> bool:
    with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as probe:
        probe.settimeout(0.5)
        return probe.connect_ex((host, port)) == 0


def listening_addresses(port: int) -> tuple[set[str], str]:
    """读取操作系统监听表，返回 (监听该端口的本地地址集合, 证据来源)。

    仅凭 HTTP 响应无法证明监听范围（通配监听同样会对回环请求返回 200），
    因此这里直接读 socket 监听表：Windows 用 `netstat -ano`，POSIX 用 /proc/net/tcp*。
    """
    addresses: set[str] = set()
    if sys.platform == "win32":
        output = subprocess.run(
            ["netstat", "-ano"], capture_output=True, text=True,
            encoding="utf-8", errors="replace",
        ).stdout
        for line in output.splitlines():
            parts = line.split()
            if len(parts) < 4 or parts[0].upper() != "TCP" or parts[-2].upper() != "LISTENING":
                continue
            local = parts[1]
            host, _, local_port = local.rpartition(":")
            if local_port != str(port):
                continue
            addresses.add(host.strip("[]"))
        return addresses, "netstat -ano"

    # POSIX：/proc/net/tcp（IPv4）与 /proc/net/tcp6（IPv6），st=0A 表示 LISTEN
    proc_files = (("/proc/net/tcp", 4), ("/proc/net/tcp6", 6))
    for path, version in proc_files:
        try:
            content = Path(path).read_text(encoding="utf-8", errors="replace")
        except OSError:
            continue
        for line in content.splitlines()[1:]:
            fields = line.split()
            if len(fields) < 4 or fields[3] != "0A":
                continue
            raw_address, _, raw_port = fields[1].partition(":")
            if int(raw_port, 16) != port:
                continue
            packed = bytes.fromhex(raw_address)
            if version == 4:
                addresses.add(str(ipaddress.ip_address(packed[::-1])))
            else:
                # /proc 中 IPv6 为 4 个 32 位小端字
                words = [packed[index:index + 4][::-1] for index in range(0, 16, 4)]
                addresses.add(str(ipaddress.ip_address(b"".join(words))))
    if not addresses and not Path("/proc/net/tcp").exists():
        raise RuntimeError("无法获取监听表（非 Windows 且无 /proc/net/tcp）")
    return addresses, "/proc/net/tcp*"


def non_loopback_ipv4_addresses() -> list[str]:
    """本机非回环 IPv4 地址（用于探测通配监听是否可从局域网侧访问）。"""
    candidates: set[str] = set()
    try:
        with socket.socket(socket.AF_INET, socket.SOCK_DGRAM) as probe:
            probe.settimeout(0.5)
            probe.connect(("203.0.113.1", 9))  # 仅取路由，不发包
            candidates.add(probe.getsockname()[0])
    except OSError:
        pass
    try:
        for address in socket.gethostbyname_ex(socket.gethostname())[2]:
            candidates.add(address)
    except OSError:
        pass
    return sorted(
        address for address in candidates if not ipaddress.ip_address(address).is_loopback
    )


def non_loopback_reachable(port: int, timeout: float = 1.0) -> list[str]:
    """尝试经本机非回环地址连接该端口；返回可连通的地址列表（空 = 仅回环可达）。"""
    reachable: list[str] = []
    for address in non_loopback_ipv4_addresses():
        with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as probe:
            probe.settimeout(timeout)
            if probe.connect_ex((address, port)) == 0:
                reachable.append(address)
    return reachable


# --------------------------------------------------------------------------
# stub API：绑 127.0.0.1，仅用于本机验证；行为由请求体内容驱动，便于验证透传
# --------------------------------------------------------------------------
class StubHandler(http.server.BaseHTTPRequestHandler):
    server_version = "BookkeeperStub/1.0"

    def log_message(self, *args) -> None:  # 静默
        pass

    def _body(self) -> bytes:
        length = int(self.headers.get("Content-Length") or 0)
        return self.rfile.read(length) if length else b""

    def _send(self, status: int, payload: dict | None = None, extra: dict | None = None) -> None:
        raw = json.dumps(payload or {}, ensure_ascii=False).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(raw)))
        for key, value in (extra or {}).items():
            self.send_header(key, value)
        self.end_headers()
        if self.command != "HEAD":
            self.wfile.write(raw)

    def _remember(self) -> None:
        STUB_REQUESTS.append(
            {
                "method": self.command,
                "path": self.path,
                "authorization": self.headers.get("Authorization"),
                "x_forwarded_for": self.headers.get("X-Forwarded-For"),
                "x_real_ip": self.headers.get("X-Real-IP"),
            }
        )

    def do_GET(self) -> None:  # noqa: N802
        self._remember()
        if self.path == "/api/v1/users/me":
            if self.headers.get("Authorization") != "Bearer stub-token":
                return self._send(401, {"detail": "missing_token"}, {"WWW-Authenticate": "Bearer"})
            return self._send(200, {"id": "u-stub", "email": "stub@example.com", "status": "active"})
        return self._send(404, {"detail": "stub_not_found"})

    def do_POST(self) -> None:  # noqa: N802
        self._remember()
        body = self._body()
        if self.path == "/api/v1/auth/login":
            if b"wrong" in body:
                return self._send(401, {"detail": "invalid_credentials"})
            if b"limited" in body:
                return self._send(429, {"detail": "rate_limited"}, {"Retry-After": "57"})
            return self._send(
                200,
                {"access_token": "stub-token", "token_type": "bearer", "expires_in": 86400},
            )
        if self.path == "/api/v1/auth/register":
            if b"dup" in body:
                return self._send(409, {"detail": "email_taken"})
            if b"bad" in body:
                return self._send(422, {"detail": [{"msg": "invalid input"}]})
            return self._send(
                201, {"id": "u-new", "email": "new@example.com", "created_at": "2026-10-16T00:00:00"}
            )
        return self._send(404, {"detail": "stub_not_found"})


class ThreadingStub(socketserver.ThreadingTCPServer):
    allow_reuse_address = True
    daemon_threads = True


class NginxSimHandler(http.server.BaseHTTPRequestHandler):
    """模拟「外部 nginx」：把自己看到的客户端 IP **追加**到 X-Forwarded-For
    （等价 `proxy_add_x_forwarded_for`），再转发给本机 Caddy。
    仅用于端到端验证「可信代理链 → 后端限流身份」。
    """

    upstream = "127.0.0.1:8897"
    server_version = "NginxSim/1.0"

    def log_message(self, *args) -> None:
        pass

    def _proxy(self) -> None:
        length = int(self.headers.get("Content-Length") or 0)
        body = self.rfile.read(length) if length else None
        forwarded = self.headers.get("X-Forwarded-For")
        simulated = self.headers.get("X-Simulated-Client") or "198.51.100.9"
        chain = f"{forwarded}, {simulated}" if forwarded else simulated
        headers = {
            "Content-Type": self.headers.get("Content-Type", "application/json"),
            "X-Forwarded-For": chain,
        }
        if self.headers.get("Authorization"):
            headers["Authorization"] = self.headers["Authorization"]
        try:
            status, response_headers, payload = http_call(
                f"http://{self.upstream}{self.path}", method=self.command, body=body, headers=headers
            )
        except Exception as error:  # noqa: BLE001
            payload = f"nginx-sim upstream error: {error}".encode()
            status, response_headers = 502, {}
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(payload)))
        if response_headers.get("Retry-After"):
            self.send_header("Retry-After", response_headers["Retry-After"])
        self.end_headers()
        self.wfile.write(payload)

    do_GET = _proxy
    do_POST = _proxy


# --------------------------------------------------------------------------
# HTTP 辅助
# --------------------------------------------------------------------------
def http_call(
    url: str,
    method: str = "GET",
    body: bytes | None = None,
    headers: dict | None = None,
) -> tuple[int, dict, bytes]:
    request = urllib.request.Request(url, data=body, method=method)
    for key, value in (headers or {}).items():
        request.add_header(key, value)
    try:
        with urllib.request.urlopen(request, timeout=10) as response:
            return response.status, dict(response.headers), response.read()
    except urllib.error.HTTPError as error:
        return error.code, dict(error.headers), error.read()


def build_site(root: Path) -> None:
    (root / "versions").mkdir(parents=True)
    (root / "downloads").mkdir()
    (root / "assets" / "sub").mkdir(parents=True)
    (root / "config").mkdir()
    (root / "index.html").write_text("<html><body>BK-INDEX-OK</body></html>", encoding="utf-8")
    (root / "versions" / "changelog.md").write_text("# changelog stub\n", encoding="utf-8")
    (root / "downloads" / "bookkeeper-latest.apk").write_bytes(b"BKAPK" * 1024)
    (root / "assets" / "app.css").write_text("body{}", encoding="utf-8")
    # 以下文件必须无法通过 HTTP 下载
    (root / "README.md").write_text("internal readme", encoding="utf-8")
    (root / "start-server.bat").write_text("@echo off", encoding="utf-8")
    (root / "config" / "app.ini").write_text("[x]\nk=v\n", encoding="utf-8")
    (root / ".env").write_text("DUMMY=1\n", encoding="utf-8")


def research_trusted_proxies(
    caddy: Path, workdir: Path, site: Path, api_port: int, base_caddyfile: Path
) -> None:
    """对照实验：Caddy 配置 `trusted_proxies` 前/后，上游收到的 XFF 有何不同。

    做法：用临时变体配置（8899→8898，并在全局 `servers` 块加入
    `trusted_proxies static 127.0.0.1`，模拟"外部 nginx 的 IP 已知且可信"），
    观察 stub 后端收到的 X-Forwarded-For。
    """
    variant_port = 8898
    config_text = caddyfile_text(base_caddyfile, variant_port, trust_local_peer=True)
    variant = workdir / "Caddyfile.trusted-variant"
    variant.write_text(config_text, encoding="utf-8")

    env = dict(os.environ)
    env["BOOKKEEPER_SITE_ROOT"] = str(site)
    env["BOOKKEEPER_API_UPSTREAM"] = f"127.0.0.1:{api_port}"
    log = open(workdir / "caddy-trusted.log", "w", encoding="utf-8")  # noqa: SIM115
    proc = subprocess.Popen(
        [str(caddy), "run", "--config", str(variant), "--adapter", "caddyfile"],
        env=env, stdout=log, stderr=subprocess.STDOUT,
    )
    base = f"http://127.0.0.1:{variant_port}"
    try:
        ready = False
        for _ in range(40):
            try:
                http_call(base + "/")
                ready = True
                break
            except Exception:  # noqa: BLE001
                time.sleep(0.5)
        record("对照实验：trusted_proxies 变体配置可启动", ready)
        if not ready:
            return

        http_call(base + "/api/v1/users/me", headers={"X-Forwarded-For": "198.51.100.7"})
        single = STUB_REQUESTS[-1]["x_forwarded_for"]
        print(f"[INFO] trusted_proxies 生效后：客户端 XFF=198.51.100.7 → 后端收到 {single!r}")
        record(
            "trusted_proxies 生效：保留上游链并追加直连对端（127.0.0.1）",
            single == "198.51.100.7, 127.0.0.1",
            f"got={single!r}",
        )

        http_call(base + "/api/v1/users/me", headers={"X-Forwarded-For": "1.1.1.1, 198.51.100.7"})
        chained = STUB_REQUESTS[-1]["x_forwarded_for"]
        print(f"[INFO] 伪造链 '1.1.1.1, 198.51.100.7' → 后端收到 {chained!r}")
        record(
            "trusted_proxies 生效：链路原样保留（由后端按可信列表从右向左取真实客户端）",
            chained == "1.1.1.1, 198.51.100.7, 127.0.0.1",
            f"got={chained!r}",
        )
    finally:
        proc.terminate()
        try:
            proc.wait(timeout=10)
        except subprocess.TimeoutExpired:
            proc.kill()
        log.close()


def run_backend_e2e(
    caddy: Path, workdir: Path, site: Path, python: Path, api_port: int
) -> None:
    """三段链路端到端：测试客户端 → nginx 模拟(18080) → Caddy(8897) → 真实后端(api_port)。

    目的：证明「Caddy trusted_proxies + 后端 BK_TRUSTED_PROXIES」同时配置后：
      - 不同真实客户端各自独立计数（不会共享同一个限流桶）；
      - 客户端伪造的 X-Forwarded-For 左端值不会另开桶、也不会顶替真实身份。
    使用**临时 SQLite 库**与**回环地址**，不触碰生产库、不注册真实用户。
    """
    server_dir = Path(__file__).resolve().parents[2] / "server"
    db_file = workdir / "e2e.db"
    caddy_port, nginx_port = 8897, 18080

    for host_port in (caddy_port, nginx_port, api_port):
        if port_in_use("127.0.0.1", host_port):
            record(f"E2E：端口 {host_port} 空闲", False, "被占用")
            return

    script = (
        "import sys; sys.path.insert(0, r'{server}');"
        "import app.models;"
        "from app.database.base import Base;"
        "from app.database.connection import make_engine;"
        "Base.metadata.create_all(make_engine('sqlite:///{db}'))"
    ).format(server=server_dir, db=db_file.as_posix())
    bootstrap = subprocess.run(
        [str(python), "-c", script], capture_output=True, text=True,
        encoding="utf-8", errors="replace",
    )
    record(
        "E2E：临时 SQLite 建表成功（不触碰生产库）",
        bootstrap.returncode == 0,
        (bootstrap.stderr or "").strip()[-200:],
    )
    if bootstrap.returncode != 0:
        return

    env = dict(os.environ)
    env.update(
        {
            "BK_ENV": "dev",
            "BK_DATABASE_URL": f"sqlite:///{db_file.as_posix()}",
            "BK_TRUSTED_PROXIES": "127.0.0.1",
            "BK_AUTH_REGISTER_RATE_LIMIT": "1",
            "BK_AUTH_LOGIN_RATE_LIMIT": "10",
            "BK_LOG_DIR": str(workdir / "logs"),
        }
    )
    variant_text = caddyfile_text(Path(__file__).with_name("Caddyfile.staging"), caddy_port, trust_local_peer=True)
    variant = workdir / "Caddyfile.e2e-variant"
    variant.write_text(variant_text, encoding="utf-8")

    backend_log = open(workdir / "backend.log", "w", encoding="utf-8")  # noqa: SIM115
    caddy_log = open(workdir / "caddy-e2e.log", "w", encoding="utf-8")  # noqa: SIM115
    backend = subprocess.Popen(
        [
            str(python), "-m", "uvicorn", "app.main:app",
            "--host", "127.0.0.1", "--port", str(api_port), "--no-proxy-headers",
        ],
        cwd=str(server_dir), env=env, stdout=backend_log, stderr=subprocess.STDOUT,
    )
    NginxSimHandler.upstream = f"127.0.0.1:{caddy_port}"
    nginx_sim = ThreadingStub(("127.0.0.1", nginx_port), NginxSimHandler)
    threading.Thread(target=nginx_sim.serve_forever, daemon=True).start()
    caddy_proc = subprocess.Popen(
        [str(caddy), "run", "--config", str(variant), "--adapter", "caddyfile"],
        env={**env, "BOOKKEEPER_SITE_ROOT": str(site)},
        stdout=caddy_log, stderr=subprocess.STDOUT,
    )
    try:
        # 先等真实后端就绪（uvicorn 冷启动），再等三段链路可用
        backend_ready = False
        for _ in range(60):
            try:
                status, _, _ = http_call(f"http://127.0.0.1:{api_port}/health")
                if status == 200:
                    backend_ready = True
                    break
            except Exception:  # noqa: BLE001
                time.sleep(0.5)
        record("E2E：真实后端 /health 就绪（临时库）", backend_ready)
        if not backend_ready:
            print((workdir / "backend.log").read_text(encoding="utf-8", errors="replace")[-600:])
            return

        ready = False
        for _ in range(30):
            try:
                status, _, _ = http_call(f"http://127.0.0.1:{nginx_port}/")
                ready = status == 200
                if ready:
                    break
            except Exception:  # noqa: BLE001
                time.sleep(0.5)
        record("E2E：三段链路已就绪（客户端→nginx 模拟→Caddy→后端）", ready)
        if not ready:
            return

        def register(email: str, simulated_client: str, spoof: str | None = None) -> tuple[int, str]:
            headers = {
                "X-Simulated-Client": simulated_client,
                "Content-Type": "application/json",
            }
            if spoof:
                headers["X-Forwarded-For"] = spoof
            status, _, payload = http_call(
                f"http://127.0.0.1:{nginx_port}/api/v1/auth/register",
                method="POST",
                body=json.dumps({"email": email, "password": "password123"}).encode(),
                headers=headers,
            )
            return status, payload.decode("utf-8", errors="replace")[:120]

        first, first_body = register("e2e-a1@example.com", "198.51.100.11", spoof="1.1.1.1")
        record("E2E：客户端 A 首次注册 → 201", first == 201, f"HTTP {first} {first_body}")
        second, _ = register("e2e-a2@example.com", "198.51.100.11", spoof="1.1.1.1")
        record(
            "E2E：同一客户端 A 第二次注册 → 429（配额 1/分/IP 生效）",
            second == 429,
            f"HTTP {second}",
        )
        third, third_body = register("e2e-b1@example.com", "198.51.100.12", spoof="1.1.1.1")
        record(
            "E2E：客户端 B（伪造同一左端 1.1.1.1）→ 201（身份取自真实客户端，未被伪造值顶替）",
            third == 201,
            f"HTTP {third} {third_body}",
        )
        fourth, _ = register("e2e-b2@example.com", "198.51.100.12", spoof="1.1.1.1")
        record("E2E：客户端 B 第二次 → 429（B 拥有独立配额）", fourth == 429, f"HTTP {fourth}")
        fifth, fifth_body = register("e2e-c1@example.com", "198.51.100.13")
        record("E2E：客户端 C（无伪造头）→ 201（第三个独立桶）", fifth == 201, f"HTTP {fifth} {fifth_body}")
    finally:
        for proc in (caddy_proc, backend):
            proc.terminate()
            try:
                proc.wait(timeout=10)
            except subprocess.TimeoutExpired:
                proc.kill()
        caddy_log.close()
        backend_log.close()
        nginx_sim.shutdown()
        nginx_sim.server_close()


def caddyfile_text(base: Path, port: int, *, trust_local_peer: bool) -> str:
    """生成变体配置：替换监听端口；(可选) 在全局 servers 块加入 trusted_proxies。"""
    text = base.read_text(encoding="utf-8").replace("127.0.0.1:8899", f"127.0.0.1:{port}")
    if trust_local_peer:
        text = text.replace(
            "\tauto_https off\n}",
            "\tauto_https off\n\tservers {\n\t\ttrusted_proxies static 127.0.0.1\n\t}\n}",
        )
    return text


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--caddy", required=True, help="caddy.exe 路径")
    parser.add_argument("--caddyfile", default=str(Path(__file__).with_name("Caddyfile.staging")))
    parser.add_argument("--api-port", type=int, default=8001)
    parser.add_argument("--keep", action="store_true", help="保留临时目录（排障用）")
    parser.add_argument(
        "--research-trusted-proxies",
        action="store_true",
        help="追加对照实验：证明 Caddy trusted_proxies 对上游 XFF 的影响",
    )
    parser.add_argument(
        "--backend-e2e",
        action="store_true",
        help="追加端到端验证：三段链路 + 真实后端 + 临时库（需 --python 指向 server venv）",
    )
    parser.add_argument("--python", default=sys.executable, help="server venv 的 python 路径（E2E 用）")
    args = parser.parse_args()

    caddy = Path(args.caddy)
    caddyfile = Path(args.caddyfile)
    if not caddy.is_file():
        print(f"caddy 二进制不存在：{caddy}")
        return 2
    if not caddyfile.is_file():
        print(f"Caddyfile 不存在：{caddyfile}")
        return 2
    if port_in_use("127.0.0.1", 8899):
        print("127.0.0.1:8899 已被占用，请先释放后再运行验证")
        return 2
    if port_in_use("127.0.0.1", args.api_port):
        print(f"127.0.0.1:{args.api_port} 已被占用（stub API 需要该端口）")
        return 2

    workdir = Path(tempfile.mkdtemp(prefix="bk-caddy-verify-"))
    site = workdir / "site"
    site.mkdir()
    build_site(site)
    apk_size = (site / "downloads" / "bookkeeper-latest.apk").stat().st_size

    env = dict(os.environ)
    env["BOOKKEEPER_SITE_ROOT"] = str(site)
    env["BOOKKEEPER_API_UPSTREAM"] = f"127.0.0.1:{args.api_port}"

    print("=== 1) 配置校验（caddy validate）===")
    validated = subprocess.run(
        [str(caddy), "validate", "--config", str(caddyfile), "--adapter", "caddyfile"],
        env=env, capture_output=True, text=True, encoding="utf-8", errors="replace",
    )
    record("caddy validate 通过", validated.returncode == 0, (validated.stderr or "").strip()[-200:])
    if validated.returncode != 0:
        return 1

    stub = ThreadingStub(("127.0.0.1", args.api_port), StubHandler)
    stub_thread = threading.Thread(target=stub.serve_forever, daemon=True)
    stub_thread.start()

    caddy_log = open(workdir / "caddy.log", "w", encoding="utf-8")  # noqa: SIM115
    caddy_proc = subprocess.Popen(
        [str(caddy), "run", "--config", str(caddyfile), "--adapter", "caddyfile"],
        env=env, stdout=caddy_log, stderr=subprocess.STDOUT,
    )
    base = f"http://{STAGING_ADDR}"
    try:
        ready = False
        for _ in range(40):
            try:
                http_call(base + "/")
                ready = True
                break
            except Exception:  # noqa: BLE001 - 启动期连接失败属预期
                time.sleep(0.5)
        record("Caddy 已在 127.0.0.1:8899 提供服务", ready)
        if not ready:
            print((workdir / "caddy.log").read_text(encoding="utf-8", errors="replace")[-800:])
            return 1

        print("=== 2.5) 监听范围（socket 级证据；不以 HTTP 响应代替）===")
        try:
            addresses, source = listening_addresses(8899)
        except RuntimeError as error:
            record("读取 8899 监听表", False, str(error))
        else:
            record(
                "读取 8899 监听表",
                bool(addresses),
                f"来源={source} 监听地址={sorted(addresses)}",
            )
            record(
                "8899 未监听通配地址（0.0.0.0 / ::）",
                not (addresses & {"0.0.0.0", "::"}),
                f"got={sorted(addresses)}",
            )
            record(
                "8899 仅监听回环地址 127.0.0.1",
                addresses == {"127.0.0.1"},
                f"got={sorted(addresses)}",
            )
        reachable = non_loopback_reachable(8899)
        record(
            "8899 经本机非回环地址不可达",
            not reachable,
            f"可连通地址={reachable}" if reachable else "无非回环可达路径",
        )

        print("=== 2) 静态站点行为 ===")
        status, headers, body = http_call(base + "/")
        record("GET / → 200 且返回首页", status == 200 and b"BK-INDEX-OK" in body, f"HTTP {status}")
        status, headers, _ = http_call(base + "/", method="HEAD")
        record(
            "HEAD / → 200 且带 Content-Length",
            status == 200 and int(headers.get("Content-Length", "0")) > 0,
            f"HTTP {status}, CL={headers.get('Content-Length')}",
        )
        status, headers, body = http_call(base + "/versions/changelog.md")
        record(
            "GET /versions/changelog.md → 200",
            status == 200 and b"changelog" in body,
            f"HTTP {status}",
        )
        status, headers, _ = http_call(base + "/downloads/bookkeeper-latest.apk")
        record(
            "GET APK → 200 + Content-Length + Last-Modified",
            status == 200
            and int(headers.get("Content-Length", "0")) == apk_size
            and bool(headers.get("Last-Modified")),
            f"HTTP {status}, CL={headers.get('Content-Length')}, LM={headers.get('Last-Modified')}",
        )
        status, headers, body = http_call(
            base + "/downloads/bookkeeper-latest.apk", headers={"Range": "bytes=0-9"}
        )
        record(
            "APK Range 请求 → 206 + Content-Range + 10 字节",
            status == 206 and len(body) == 10 and headers.get("Content-Range", "").startswith("bytes 0-9/"),
            f"HTTP {status}, CR={headers.get('Content-Range')}, len={len(body)}",
        )
        status, _, body = http_call(base + "/assets/sub/")
        record(
            "目录列表已关闭（/assets/sub/ → 404 且不列目录）",
            status == 404 and b"app.css" not in body,
            f"HTTP {status}",
        )

        print("=== 3) 禁止下载清单 ===")
        for path in ("/README.md", "/start-server.bat", "/config/app.ini", "/.env"):
            status, _, _ = http_call(base + path)
            record(f"{path} → 404", status == 404, f"HTTP {status}")

        print("=== 4) API 白名单与透传 ===")
        login_ok, _, body = http_call(
            base + "/api/v1/auth/login",
            method="POST",
            body=json.dumps({"email": "a@example.com", "password": "ok"}).encode(),
            headers={"Content-Type": "application/json"},
        )
        record(
            "POST /api/v1/auth/login 请求体透传 → 200 + token",
            login_ok == 200 and json.loads(body).get("access_token") == "stub-token",
            f"HTTP {login_ok}",
        )
        wrong, _, body = http_call(
            base + "/api/v1/auth/login",
            method="POST",
            body=json.dumps({"email": "a@example.com", "password": "wrong"}).encode(),
            headers={"Content-Type": "application/json"},
        )
        record("登录失败 → 401 透传", wrong == 401 and b"invalid_credentials" in body, f"HTTP {wrong}")
        limited, headers, body = http_call(
            base + "/api/v1/auth/login",
            method="POST",
            body=json.dumps({"email": "a@example.com", "password": "limited"}).encode(),
            headers={"Content-Type": "application/json"},
        )
        record(
            "限流 → 429 + Retry-After 透传",
            limited == 429 and headers.get("Retry-After") == "57",
            f"HTTP {limited}, Retry-After={headers.get('Retry-After')}",
        )
        dup, _, body = http_call(
            base + "/api/v1/auth/register",
            method="POST",
            body=json.dumps({"email": "dup@example.com", "password": "x" * 8}).encode(),
            headers={"Content-Type": "application/json"},
        )
        record("重复注册 → 409 透传", dup == 409 and b"email_taken" in body, f"HTTP {dup}")
        bad, _, _ = http_call(
            base + "/api/v1/auth/register",
            method="POST",
            body=json.dumps({"email": "bad", "password": "x"}).encode(),
            headers={"Content-Type": "application/json"},
        )
        record("非法输入 → 422 透传", bad == 422, f"HTTP {bad}")
        created, _, _ = http_call(
            base + "/api/v1/auth/register",
            method="POST",
            body=json.dumps({"email": "new@example.com", "password": "password123"}).encode(),
            headers={"Content-Type": "application/json"},
        )
        record("正常注册 → 201 透传", created == 201, f"HTTP {created}")
        me_ok, _, body = http_call(
            base + "/api/v1/users/me", headers={"Authorization": "Bearer stub-token"}
        )
        record(
            "GET /api/v1/users/me（Authorization 透传）→ 200",
            me_ok == 200 and b"stub@example.com" in body,
            f"HTTP {me_ok}",
        )
        me_401, _, _ = http_call(base + "/api/v1/users/me")
        record("无 Authorization → 401 透传", me_401 == 401, f"HTTP {me_401}")

        print("=== 5) 未列入白名单的 API 一律不转发 ===")
        for path in ("/api/v1/candidates", "/api/v1/import-tasks", "/api/v1/transactions", "/api/gateway/suggest"):
            status, _, _ = http_call(base + path)
            record(f"{path} → 404", status == 404, f"HTTP {status}")
        proxied_paths = [item["path"] for item in STUB_REQUESTS]
        unexpected = [
            path for path in proxied_paths
            if path not in ("/api/v1/auth/login", "/api/v1/auth/register", "/api/v1/users/me")
        ]
        record("stub 后端未收到任何白名单外的路径", not unexpected, f"意外路径={unexpected}")

        print("=== 6) X-Forwarded-For 形态（INFO，供生产代理链评估）===")
        http_call(base + "/api/v1/users/me", headers={"X-Forwarded-For": "198.51.100.7"})
        last = STUB_REQUESTS[-1]
        print(f"[INFO] 客户端携带 XFF=198.51.100.7 时，后端实际收到 XFF={last['x_forwarded_for']!r}")
        print("[INFO] （Caddy 未配置 trusted_proxies 时，会把直连对端追加/写入该头；生产链路口径见 README）")

        if args.research_trusted_proxies:
            # 必须在 stub API 仍存活时执行（该实验需要上游可达）
            print("=== 7) 对照实验：Caddy trusted_proxies ===")
            research_trusted_proxies(caddy, workdir, site, args.api_port, caddyfile)
    finally:
        caddy_proc.terminate()
        try:
            caddy_proc.wait(timeout=10)
        except subprocess.TimeoutExpired:
            caddy_proc.kill()
        caddy_log.close()
        stub.shutdown()
        stub.server_close()

    if args.backend_e2e:
        print("=== 8) 端到端：三段链路 + 真实后端（临时库）===")
        run_backend_e2e(caddy, workdir, site, Path(args.python), args.api_port)

    if args.keep:
        print(f"[INFO] 临时目录保留：{workdir}")
    else:
        shutil.rmtree(workdir, ignore_errors=True)

    failed = [name for name, ok, _ in RESULTS if not ok]
    print(f"\n=== 汇总：{len(RESULTS) - len(failed)}/{len(RESULTS)} 项通过 ===")
    if failed:
        print("失败项：" + "; ".join(failed))
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())

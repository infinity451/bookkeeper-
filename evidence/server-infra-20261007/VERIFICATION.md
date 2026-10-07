# 服务器基础设施准备 · 本机验证证据（2026-10-07）

> 范围：仅「自动化服务器基础设施准备」工作流的**本机**验证。
> **没有任何服务器侧验证**（当前无可用服务器与凭据）——不得将本文件解读为"已部署"。
> 主机：Windows（本机）· Docker Desktop 28.3.2 · venv Python 3.12.3

## 1. 骨架 HTTP 行为（真实 ASGI 启动 + 真实 HTTP 请求）

方式：在仓库 venv 内以 uvicorn 启动 `server/app/main.py`，用 urllib 发起真实请求。

```text
GET /health => (200, '{"status":"ok"}')
GET /v1/anything => 404 (expect 404: no business routes)
GET /openapi.json => 404 (expect 404: docs disabled)
server stopped cleanly: True
```

## 2. 镜像构建

命令：`docker build -t bookkeeper-backend-skeleton:local D:\Learn\bookkeeper\server`

```text
#8 Successfully installed annotated-doc-0.0.5 annotated-types-0.8.0 anyio-4.15.1 click-8.5.0
   fastapi-0.141.1 h11-0.16.0 idna-3.20 pydantic-2.13.5 pydantic-core-2.46.5 starlette-1.7.0
   typing-extensions-4.16.0 typing-inspection-0.4.4 uvicorn-0.52.4
#10 [6/6] RUN useradd --uid 10001 --create-home --shell /usr/sbin/nologin appuser
#11 naming to docker.io/library/bookkeeper-backend-skeleton:local done
```

## 3. 容器运行 + 健康检查

命令：`docker run --rm -d --name bk-skeleton-test -p 18080:8000 bookkeeper-backend-skeleton:local`

```text
== container /health ==
{"status":"ok"}

== running user ==
appuser

== healthcheck status ==
health status: healthy (after ~5s)

== health log ==
exit=0
```

验证后：`docker rm -f bk-skeleton-test` 已删除测试容器；首次构建产生的旧镜像（dangling）亦已按 ID 删除。

## 4. 编排校验

命令：`docker compose -f deploy/docker-compose.yml config`（`DOMAIN=api.example.com`、`ACME_EMAIL=ops@example.com`）

```text
compose config: OK (syntax + interpolation 通过)
name: bookkeeper
services:
  backend: build=D:\Learn\bookkeeper\server / image=bookkeeper-backend-skeleton:local / healthcheck=CMD python -c ...
  caddy:   image=caddy:2-alpine / ports 80,443 / depends_on backend(service_healthy)
```

## 5. Caddy 配置校验

命令：`caddy validate --config /etc/caddy/Caddyfile --adapter caddyfile`（caddy:2-alpine 容器，挂载本目录 Caddyfile）

```text
{"level":"info","msg":"adapted config to JSON","adapter":"caddyfile"}
{"level":"info","msg":"enabling automatic HTTP->HTTPS redirects","server_name":"srv0"}
Valid configuration
```

（首次校验提示 "Caddyfile input is not formatted"，已用官方 `caddy fmt --overwrite` 规范化后复验通过，无警告。）

## 6. 脚本语法与分层排障行为

```text
bash -n health-check.sh → exit=0
bash -n backup.sh       → exit=0
bash -n restore.sh      → exit=0
```

`./health-check.sh example.com` 实测输出（Git Bash；仅验证脚本控制流）：

```text
== 1/5 DNS 解析：example.com ==
解析结果：
  - 198.18.0.227
== 2/5 TCP 443 连通性 ==
OK：example.com:443 可连接
== 3/5 TLS 证书 ==
FAIL[TLS] TLS 握手失败
排查提示：检查 Caddy 证书申请日志（docker compose logs caddy）
script-exit=1
```

> 说明：本机处于代理（fake-IP）网络环境，第 3 层在示例域名上的失败属**本机网络环境特性**，不是脚本缺陷；
> 本项只证明脚本能**逐层定位并报出失败层**（这正是它的用途）。

## 7. 凭据隔离

```text
git check-ignore -v .env          → .gitignore:21:.env
git check-ignore -v deploy/.env   → .gitignore:61:deploy/.env
git check-ignore -v server/.env   → .gitignore:21:.env
新产物 Secret 扫描（sk-*/password=/PRIVATE KEY/api_key=）→ 0 命中
```

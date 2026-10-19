"""后端配置（进程环境变量 + 可选 server/.env；不引入额外依赖）。

加载优先级（高 → 低）：
1. 进程环境变量（Windows 服务 / NSSM / 计划任务的推荐口径）；
2. `server/.env` 文件（本机开发便利；**必须保存为 UTF-8**，其它编码会明确报错）；
3. 代码内默认值（仅适用于 dev）。

约定：
- 变量前缀 BK_（见 server/.env.example）；
- 相对路径一律按 server/ 目录解析，避免受启动工作目录影响；
- **安全基线（B-2 口径 A）**：`BK_ENV != dev` 时
  * 仍使用仓库内公开的默认 BK_TOKEN_SECRET → 启动直接失败（不是告警）；
  * 未显式配置 BK_DATABASE_URL → 启动直接失败（禁止静默回落 SQLite）。
"""

from __future__ import annotations

import os
from dataclasses import dataclass
from pathlib import Path

from app.core.client_ip import parse_trusted_proxies

SERVER_DIR = Path(__file__).resolve().parents[2]
ENV_FILE_NAME = ".env"

DEV_ENV = "dev"

# 仅用于本机开发/测试；长度 ≥32 字节以满足 HS256 密钥强度建议。
# 该值是仓库内公开常量：非 dev 环境使用它会直接拒绝启动（B-2）。
DEFAULT_DEV_TOKEN_SECRET = "dev-insecure-secret-change-me-0123456789"
DEFAULT_DATABASE_URL = "sqlite:///./bookkeeper-dev.db"
MIN_TOKEN_SECRET_BYTES = 32

# 认证接口轻量限流（I-7）：按客户端 IP 的滑动窗口；窗口固定 60 秒。
AUTH_RATE_LIMIT_WINDOW_SECONDS = 60.0
DEFAULT_AUTH_LOGIN_RATE_LIMIT = 10
DEFAULT_AUTH_REGISTER_RATE_LIMIT = 5


class ConfigurationError(RuntimeError):
    """配置不满足加载规则或非 dev 安全基线。"""


@dataclass(frozen=True)
class Settings:
    env: str
    database_url: str
    database_url_configured: bool
    token_secret: str
    token_ttl_minutes: int
    log_dir: Path
    log_level: str
    app_version: str
    auth_login_rate_limit: int
    auth_register_rate_limit: int
    auth_rate_limit_window_seconds: float
    # 可信反向代理（IP/CIDR 列表）。**默认空 = 不信任任何请求头**（安全默认值）。
    trusted_proxies: tuple[str, ...] = ()
    # 交互式 API 文档（/docs、/redoc、/openapi.json）。安全默认关闭。
    enable_api_docs: bool = False

    @property
    def is_dev(self) -> bool:
        return self.env == DEV_ENV

    @property
    def uses_default_secret(self) -> bool:
        return self.token_secret == DEFAULT_DEV_TOKEN_SECRET


def env_file_path() -> Path:
    """`server/.env` 路径（测试可 monkeypatch `config.SERVER_DIR`）。"""
    return SERVER_DIR / ENV_FILE_NAME


def _parse_env_file(path: Path) -> dict[str, str]:
    """极简 .env 解析：`KEY=VALUE`、`#` 注释、可选引号；非法行明确报错（不静默忽略）。"""
    if not path.exists():
        return {}
    try:
        text = path.read_text(encoding="utf-8-sig")
    except UnicodeDecodeError as exc:
        raise ConfigurationError(
            f"{path} 不是 UTF-8 编码（{exc}）；请另存为 UTF-8 后重试。"
        ) from exc

    values: dict[str, str] = {}
    for number, raw_line in enumerate(text.splitlines(), start=1):
        line = raw_line.strip()
        if not line or line.startswith("#"):
            continue
        if line.startswith("export "):
            line = line[len("export "):].strip()
        key, separator, value = line.partition("=")
        if not separator:
            raise ConfigurationError(f"{path} 第 {number} 行不是 KEY=VALUE 形式：{line!r}")
        key = key.strip()
        if not key:
            raise ConfigurationError(f"{path} 第 {number} 行缺少变量名")
        value = value.strip()
        if len(value) >= 2 and value[0] == value[-1] and value[0] in ("'", '"'):
            value = value[1:-1]
        values[key] = value
    return values


def _lookup(name: str, file_values: dict[str, str]) -> str | None:
    """进程环境变量优先；其次 .env；都没有 → None（由调用方决定默认值）。"""
    value = os.environ.get(name)
    if value not in (None, ""):
        return value
    value = file_values.get(name)
    return value if value not in (None, "") else None


def _int_value(name: str, raw: str | None, default: int, minimum: int = 1) -> int:
    if raw is None:
        return default
    try:
        value = int(raw)
    except ValueError as exc:
        raise ConfigurationError(f"{name} 必须是整数（当前={raw!r}）") from exc
    if value < minimum:
        raise ConfigurationError(f"{name} 必须 ≥ {minimum}（当前={value}）")
    return value


def _bool_value(name: str, raw: str | None, default: bool = False) -> bool:
    if raw is None:
        return default
    normalized = raw.strip().lower()
    if normalized in {"1", "true", "yes", "on"}:
        return True
    if normalized in {"0", "false", "no", "off"}:
        return False
    raise ConfigurationError(
        f"{name} 必须是布尔值（true/false/1/0/yes/no/on/off，当前={raw!r}）"
    )


def load_settings() -> Settings:
    file_values = _parse_env_file(env_file_path())

    env = (_lookup("BK_ENV", file_values) or DEV_ENV).strip().lower()

    database_url_raw = _lookup("BK_DATABASE_URL", file_values)
    database_url = database_url_raw or DEFAULT_DATABASE_URL
    if database_url.startswith("sqlite:///./"):
        # 相对 sqlite 路径 → 固定到 server/ 目录
        rel = database_url[len("sqlite:///./"):]
        database_url = f"sqlite:///{(SERVER_DIR / rel).as_posix()}"

    token_secret = _lookup("BK_TOKEN_SECRET", file_values) or DEFAULT_DEV_TOKEN_SECRET

    try:
        trusted_proxies = parse_trusted_proxies(_lookup("BK_TRUSTED_PROXIES", file_values))
    except ValueError as exc:
        raise ConfigurationError(f"BK_TRUSTED_PROXIES 配置非法：{exc}") from exc

    log_dir_raw = _lookup("BK_LOG_DIR", file_values) or "./logs"
    log_dir = Path(log_dir_raw)
    if not log_dir.is_absolute():
        log_dir = SERVER_DIR / log_dir

    settings = Settings(
        env=env,
        database_url=database_url,
        database_url_configured=database_url_raw is not None,
        token_secret=token_secret,
        token_ttl_minutes=_int_value(
            "BK_TOKEN_TTL_MINUTES", _lookup("BK_TOKEN_TTL_MINUTES", file_values), 1440
        ),
        log_dir=log_dir,
        log_level=(_lookup("BK_LOG_LEVEL", file_values) or "INFO").upper(),
        app_version="0.1.0-foundation",
        auth_login_rate_limit=_int_value(
            "BK_AUTH_LOGIN_RATE_LIMIT",
            _lookup("BK_AUTH_LOGIN_RATE_LIMIT", file_values),
            DEFAULT_AUTH_LOGIN_RATE_LIMIT,
        ),
        auth_register_rate_limit=_int_value(
            "BK_AUTH_REGISTER_RATE_LIMIT",
            _lookup("BK_AUTH_REGISTER_RATE_LIMIT", file_values),
            DEFAULT_AUTH_REGISTER_RATE_LIMIT,
        ),
        auth_rate_limit_window_seconds=AUTH_RATE_LIMIT_WINDOW_SECONDS,
        trusted_proxies=trusted_proxies,
        enable_api_docs=_bool_value(
            "BK_ENABLE_API_DOCS",
            _lookup("BK_ENABLE_API_DOCS", file_values),
            default=False,
        ),
    )
    _validate_security_baseline(settings)
    return settings


def _validate_security_baseline(settings: Settings) -> None:
    """B-2 口径 A：非 dev 环境不满足安全基线时**启动即失败**。"""
    if settings.is_dev:
        return

    problems: list[str] = []
    if settings.uses_default_secret:
        problems.append("BK_TOKEN_SECRET 仍是仓库内公开的开发默认值")
    elif len(settings.token_secret.encode("utf-8")) < MIN_TOKEN_SECRET_BYTES:
        problems.append(f"BK_TOKEN_SECRET 少于 {MIN_TOKEN_SECRET_BYTES} 字节")
    if not settings.database_url_configured:
        problems.append("未显式配置 BK_DATABASE_URL（禁止静默回落 SQLite）")

    if problems:
        raise ConfigurationError(
            f"非 dev 环境（BK_ENV={settings.env}）配置不满足安全基线："
            + "；".join(problems)
            + "。请在进程环境变量或 server/.env 中完成配置后重试。"
        )

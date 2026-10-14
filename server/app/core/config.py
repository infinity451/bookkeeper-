"""后端配置（环境变量驱动；不引入额外依赖）。

约定：
- 变量前缀 BK_（见 server/.env.example）；
- 相对路径一律按 server/ 目录解析，避免受启动工作目录影响；
- BK_TOKEN_SECRET 默认值仅用于本机开发/测试，正式环境必须替换。
"""

from __future__ import annotations

import os
from dataclasses import dataclass
from pathlib import Path

SERVER_DIR = Path(__file__).resolve().parents[2]

# 仅用于本机开发/测试；长度 ≥32 字节以满足 HS256 密钥强度建议。
DEFAULT_DEV_TOKEN_SECRET = "dev-insecure-secret-change-me-0123456789"


@dataclass(frozen=True)
class Settings:
    env: str
    database_url: str
    token_secret: str
    token_ttl_minutes: int
    log_dir: Path
    log_level: str
    app_version: str

    @property
    def uses_default_secret(self) -> bool:
        return self.token_secret == DEFAULT_DEV_TOKEN_SECRET


def _env(name: str, default: str) -> str:
    value = os.environ.get(name)
    return value if value not in (None, "") else default


def load_settings() -> Settings:
    database_url = _env("BK_DATABASE_URL", "sqlite:///./bookkeeper-dev.db")
    if database_url.startswith("sqlite:///./"):
        # 相对 sqlite 路径 → 固定到 server/ 目录
        rel = database_url[len("sqlite:///./"):]
        database_url = f"sqlite:///{(SERVER_DIR / rel).as_posix()}"

    log_dir_raw = _env("BK_LOG_DIR", "./logs")
    log_dir = Path(log_dir_raw)
    if not log_dir.is_absolute():
        log_dir = SERVER_DIR / log_dir

    return Settings(
        env=_env("BK_ENV", "dev"),
        database_url=database_url,
        token_secret=_env("BK_TOKEN_SECRET", DEFAULT_DEV_TOKEN_SECRET),
        token_ttl_minutes=int(_env("BK_TOKEN_TTL_MINUTES", "1440")),
        log_dir=log_dir,
        log_level=_env("BK_LOG_LEVEL", "INFO").upper(),
        app_version="0.1.0-foundation",
    )

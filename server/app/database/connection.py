"""数据库引擎与会话（配置来自 BK_DATABASE_URL；测试通过依赖覆盖注入临时库）。

- I-2：SQLite 连接显式 `PRAGMA foreign_keys=ON`，使 CASCADE / SET NULL 与 PostgreSQL 行为一致；
- I-11：PostgreSQL（长期运行的 Windows 服务口径）启用 `pool_pre_ping` 与 `pool_recycle`，
  避免空闲断连导致的 `OperationalError`。SQLite 本地文件连接不适用该池化参数。
"""

from __future__ import annotations

from collections.abc import Iterator

from sqlalchemy import create_engine, event
from sqlalchemy.engine import Engine
from sqlalchemy.orm import Session, sessionmaker

from app.core.config import load_settings

_settings = load_settings()

# I-11：连接失效检测与回收（PostgreSQL 生效；常量便于测试断言）。
POOL_PRE_PING = True
POOL_RECYCLE_SECONDS = 1800


def _enable_sqlite_foreign_keys(dbapi_connection, _connection_record) -> None:
    """I-2：SQLite 默认 foreign_keys=OFF，必须在每个连接上显式开启。"""
    cursor = dbapi_connection.cursor()
    try:
        cursor.execute("PRAGMA foreign_keys=ON")
    finally:
        cursor.close()


def make_engine(database_url: str | None = None) -> Engine:
    url = database_url or _settings.database_url
    if url.startswith("sqlite"):
        engine = create_engine(
            url, future=True, connect_args={"check_same_thread": False}
        )
        event.listen(engine, "connect", _enable_sqlite_foreign_keys)
        return engine
    return create_engine(
        url,
        future=True,
        pool_pre_ping=POOL_PRE_PING,
        pool_recycle=POOL_RECYCLE_SECONDS,
    )


engine: Engine = make_engine()
SessionLocal = sessionmaker(bind=engine, autoflush=False, autocommit=False, expire_on_commit=False)


def get_db() -> Iterator[Session]:
    """FastAPI 依赖：每请求一个会话。"""
    db = SessionLocal()
    try:
        yield db
    finally:
        db.close()

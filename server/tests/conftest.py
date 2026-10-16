"""pytest 夹具：临时 SQLite + FastAPI TestClient（依赖覆盖，不触碰真实数据库）。"""

from __future__ import annotations

import pytest
from fastapi.testclient import TestClient
from sqlalchemy.orm import sessionmaker

import app.models  # noqa: F401  # 注册模型
from app.core import rate_limit
from app.database.base import Base
from app.database.connection import get_db, make_engine
from app.main import app


@pytest.fixture(autouse=True)
def _test_baseline(monkeypatch):
    """测试基线（S-12 相关纪律）：

    - 显式把 BK_ENV pin 到 dev —— 测试**不**依赖也不掩盖生产安全基线；
      生产基线（默认密钥 / 缺失 BK_DATABASE_URL 必须启动失败）由
      `tests/test_config_baseline.py` 显式覆盖；
    - 限流是进程内状态，必须在每个用例前后清空，避免跨用例串扰。
    """
    monkeypatch.setenv("BK_ENV", "dev")
    rate_limit.reset()
    yield
    rate_limit.reset()


@pytest.fixture()
def session_factory(tmp_path):
    # 用与生产一致的引擎工厂（含 SQLite 外键 PRAGMA，I-2），保证测试库行为贴近真实部署。
    engine = make_engine(f"sqlite:///{tmp_path / 'test.db'}")
    Base.metadata.create_all(engine)
    return sessionmaker(bind=engine, autoflush=False, expire_on_commit=False)


@pytest.fixture()
def client(session_factory):
    def override_get_db():
        db = session_factory()
        try:
            yield db
        finally:
            db.close()

    app.dependency_overrides[get_db] = override_get_db
    with TestClient(app) as test_client:
        yield test_client
    app.dependency_overrides.clear()


@pytest.fixture()
def client_factory(session_factory):
    """返回工厂：`client_factory(peer_ip)` → 指定 TCP 对端地址的 TestClient（用于可信代理测试）。

    与 `client` 夹具一致地覆盖数据库依赖；用完统一关闭并清理依赖覆盖。
    """

    def override_get_db():
        db = session_factory()
        try:
            yield db
        finally:
            db.close()

    app.dependency_overrides[get_db] = override_get_db
    created: list[TestClient] = []

    def make(peer: str = "testclient") -> TestClient:
        test_client = TestClient(app, client=(peer, 50_000 + len(created)))
        test_client.__enter__()
        created.append(test_client)
        return test_client

    yield make
    for test_client in created:
        test_client.__exit__(None, None, None)
    app.dependency_overrides.clear()

"""连接池健康设置（I-11）：PostgreSQL 启用 pre_ping/recycle；SQLite 走本地连接参数。"""

from __future__ import annotations

from app.database import connection


def test_postgres_engine_gets_pool_health_options(monkeypatch):
    real_create_engine = connection.create_engine
    captured: dict = {}

    def spy(url, **kwargs):
        captured["url"] = url
        captured["kwargs"] = kwargs
        return real_create_engine("sqlite://")

    monkeypatch.setattr(connection, "create_engine", spy)
    engine = connection.make_engine("postgresql+psycopg://user:pw@127.0.0.1:5432/bookkeeper")
    engine.dispose()

    assert captured["url"].startswith("postgresql+psycopg")
    assert captured["kwargs"]["pool_pre_ping"] is True
    assert captured["kwargs"]["pool_recycle"] == connection.POOL_RECYCLE_SECONDS


def test_sqlite_engine_keeps_local_connection_arguments(monkeypatch, tmp_path):
    real_create_engine = connection.create_engine
    captured: dict = {}

    def spy(url, **kwargs):
        captured["url"] = url
        captured["kwargs"] = kwargs
        return real_create_engine(url, **kwargs)

    monkeypatch.setattr(connection, "create_engine", spy)
    engine = connection.make_engine(f"sqlite:///{tmp_path / 'pool.db'}")
    engine.dispose()

    assert captured["kwargs"]["connect_args"]["check_same_thread"] is False
    assert "pool_pre_ping" not in captured["kwargs"]

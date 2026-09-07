"""pytest 共享配置与 fixtures。

确保测试能 import 项目根下的 app 包，并提供"每个用例独立的内存 SQLite 会话"，
内置固定预置类目基线，满足契约"测试间不共享运行时状态"。
"""

import sys
from pathlib import Path

import pytest
from sqlalchemy import create_engine, event
from sqlalchemy.orm import sessionmaker
from sqlalchemy.pool import StaticPool

from app.models import Base
from app.services.category import seed_categories

# 将项目根（tests/self 向上两级）加入 sys.path，保证 from app... 可用。
_PROJECT_ROOT = Path(__file__).resolve().parents[2]
if str(_PROJECT_ROOT) not in sys.path:
    sys.path.insert(0, str(_PROJECT_ROOT))


@pytest.fixture
def session():
    """每个测试独立的 SQLite 内存会话（StaticPool 固定单连接共享同一内存库）。

    先 create_all 建表，再 seed 预置类目，保证测试在固定预置类目基线下执行。
    """
    engine = create_engine(
        "sqlite:///:memory:",
        connect_args={"check_same_thread": False},
        poolclass=StaticPool,
    )

    @event.listens_for(engine, "connect")
    def _enable_fk(dbapi_connection, _record):
        # SQLite 需显式开启外键，删除保护依赖外键一致性。
        cursor = dbapi_connection.cursor()
        cursor.execute("PRAGMA foreign_keys=ON")
        cursor.close()

    Base.metadata.create_all(engine)
    Session = sessionmaker(bind=engine)
    s = Session()
    seed_categories(s)
    yield s
    s.close()
    engine.dispose()

"""数据库访问层：engine / session / init_db。

职责：建立 SQLite 数据库连接与话管理；建表时确保外键约束开启。
依赖边界：依赖 SQLAlchemy 与 app.models 中的模型元数据（Base）。
业务链路位置：所有数据读写（类目/交易/用户规则）的底层入口；删除保护依赖外键一致性。
关键约束：SQLite 默认关闭外键，必须对每个连接显式 PRAGMA foreign_keys=ON，
否则引用约束/级联不生效，删除保护将失效。
"""

from pathlib import Path

from sqlalchemy import create_engine, event
from sqlalchemy.orm import sessionmaker

from app.models import Base

# 项目根目录（本文件位于 app/ 下，父目录即项目根），数据文件固定在项目内，遵循白名单。
_BASE_DIR = Path(__file__).resolve().parent.parent
_DATA_DIR = _BASE_DIR / "data"
_DATA_DIR.mkdir(parents=True, exist_ok=True)

# 本地 SQLite 数据库文件（本地优先；数据不出本机）。
DATABASE_URL = f"sqlite:///{_DATA_DIR / 'bookkeeper.db'}"

# 创建 engine；check_same_thread=False 允许 FastAPI 多线程访问。
engine = create_engine(
    DATABASE_URL,
    connect_args={"check_same_thread": False},
)


@event.listens_for(engine, "connect")
def _enable_sqlite_fk(dbapi_connection, _connection_record) -> None:
    """为每个 SQLite 连接启用外键约束。

    设计原因：SQLite 默认关闭外键；任务书删除保护依赖 Transaction/UserRule
    引用 Category 的外键一致性，必须每个连接显式开启，否则级联/引用约束不生效。
    """
    cursor = dbapi_connection.cursor()
    cursor.execute("PRAGMA foreign_keys=ON")
    cursor.close()


# 会话工厂：每请求/每测试一个会话，避免共享状态（契约测试要求测试间不共享运行时状态）。
SessionLocal = sessionmaker(bind=engine, autocommit=False, autoflush=False)


def init_db() -> None:
    """初始化数据库：按模型元数据创建所有表（幂等）。

    副作用：create_all 对已存在的表不重复创建，重复调用无副作用。
    """
    Base.metadata.create_all(bind=engine)

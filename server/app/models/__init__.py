"""ORM 模型集合（Backend Foundation v1.2，对齐任务书 §5）。

导入本模块即注册全部模型到 Base.metadata（Alembic / 测试建表依赖此行为）。
"""

from app.models.candidate import Candidate
from app.models.category import Category
from app.models.import_task import ImportTask
from app.models.login_identity import LoginIdentity
from app.models.transaction import Transaction
from app.models.user import User

__all__ = [
    "User",
    "LoginIdentity",
    "Category",
    "Transaction",
    "Candidate",
    "ImportTask",
]

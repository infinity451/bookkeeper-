"""SQLite 外键实际生效（I-2）：CASCADE 与 SET NULL 的执行结果验证。"""

from __future__ import annotations

from datetime import date

from sqlalchemy import delete, func, select, text
from sqlalchemy.orm import Session

from app.database.base import Base
from app.database.connection import make_engine
from app.models.candidate import Candidate
from app.models.category import Category
from app.models.import_task import ImportTask
from app.models.login_identity import LoginIdentity
from app.models.transaction import Transaction
from app.models.user import User


def test_sqlite_pragma_is_on_and_cascade_set_null_take_effect(tmp_path):
    engine = make_engine(f"sqlite:///{tmp_path / 'fk.db'}")
    Base.metadata.create_all(engine)

    # ① PRAGMA 真的开启（而不是只看配置代码）。
    with engine.connect() as connection:
        assert connection.execute(text("PRAGMA foreign_keys")).scalar() == 1

    # ② 造数据：一个用户 + 各类子表 + 一个归属该用户的类目（SET NULL 目标）。
    with Session(engine) as session:
        user = User(status="active")
        session.add(user)
        session.flush()
        session.add(
            LoginIdentity(
                user_id=user.id, type="email", identifier="fk@example.com", password_hash="x"
            )
        )
        session.add(
            Candidate(
                user_id=user.id,
                source_type="test",
                identity_key="wx:fk-1",
                identity_level="L1",
                amount_cents=100,
                tx_date=date(2026, 10, 1),
            )
        )
        session.add(ImportTask(user_id=user.id, type="email"))
        category = Category(
            name="用户私有类目", kind="expense", user_id=user.id, is_system=False, sort_order=0
        )
        session.add(category)
        session.flush()
        session.add(
            Transaction(
                user_id=user.id,
                amount_cents=100,
                tx_type="expense",
                category_id=category.id,
                tx_date=date(2026, 10, 1),
                pay_method="现金",
                classification_source="manual",
            )
        )
        session.commit()
        user_id, category_id = user.id, category.id

    # ③ 删用户：子表 CASCADE 清空；类目的 user_id 变 NULL（SET NULL）。
    with Session(engine) as session:
        session.execute(delete(User).where(User.id == user_id))
        session.commit()

    with Session(engine) as session:
        assert session.get(User, user_id) is None
        assert session.scalar(select(func.count()).select_from(LoginIdentity)) == 0
        assert session.scalar(select(func.count()).select_from(Candidate)) == 0
        assert session.scalar(select(func.count()).select_from(ImportTask)) == 0
        assert session.scalar(select(func.count()).select_from(Transaction)) == 0
        category_after = session.get(Category, category_id)
        assert category_after is not None
        assert category_after.user_id is None

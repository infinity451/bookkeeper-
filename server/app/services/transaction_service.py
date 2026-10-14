"""交易服务（本版只读；D3 不上传账本数据，表为空表起步）。"""

from __future__ import annotations

from sqlalchemy import func, select
from sqlalchemy.orm import Session

from app.models.transaction import Transaction
from app.models.user import User


def list_transactions(
    db: Session, user: User, limit: int = 50, offset: int = 0
) -> tuple[list[Transaction], int]:
    items = list(
        db.scalars(
            select(Transaction)
            .where(Transaction.user_id == user.id)
            .order_by(Transaction.tx_date.desc(), Transaction.created_at.desc())
            .limit(limit)
            .offset(offset)
        )
    )
    total = db.scalar(
        select(func.count()).select_from(Transaction).where(Transaction.user_id == user.id)
    ) or 0
    return items, total


def get_transaction(db: Session, user: User, transaction_id: str) -> Transaction | None:
    return db.scalar(
        select(Transaction).where(
            Transaction.id == transaction_id, Transaction.user_id == user.id
        )
    )

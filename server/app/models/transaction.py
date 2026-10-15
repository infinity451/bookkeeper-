"""Transaction：正式账本（对齐 Android/Web 契约：金额整数分、叶子类目、UTC；任务书 §5.4）。

本版（D3）不提供任何写入路径：表为空表起步，仅由测试数据验证结构。
`candidate_id` / `external_tx_id` 为 D6 预留字段（可空），用于未来候选追溯与查重。
"""

from __future__ import annotations

from datetime import date, datetime

from sqlalchemy import (
    Date,
    DateTime,
    ForeignKey,
    Index,
    Integer,
    String,
    Text,
    UniqueConstraint,
)
from sqlalchemy.orm import Mapped, mapped_column

from app.database.base import Base, new_id, utcnow


class Transaction(Base):
    __tablename__ = "transactions"
    # I-1（D6）：external_tx_id 为外部交易身份 → 每用户唯一；
    # NULL 表示"无外部单号"（手工/导入未带单号），可存在多条（SQL 唯一约束不约束 NULL）。
    __table_args__ = (
        UniqueConstraint(
            "user_id", "external_tx_id", name="uq_transactions_user_external_tx_id"
        ),
        Index("ix_transactions_user_date", "user_id", "tx_date"),
        Index("ix_transactions_external_tx_id", "external_tx_id"),
    )

    id: Mapped[str] = mapped_column(String(32), primary_key=True, default=new_id)
    user_id: Mapped[str] = mapped_column(
        String(32), ForeignKey("users.id", ondelete="CASCADE"), nullable=False
    )
    amount_cents: Mapped[int] = mapped_column(Integer, nullable=False)
    tx_type: Mapped[str] = mapped_column(String(16), nullable=False)
    category_id: Mapped[str] = mapped_column(
        String(32), ForeignKey("categories.id"), index=True, nullable=False
    )
    tx_date: Mapped[date] = mapped_column(Date, nullable=False)
    remark: Mapped[str | None] = mapped_column(Text, nullable=True)
    pay_method: Mapped[str] = mapped_column(String(16), default="其他", nullable=False)
    classification_source: Mapped[str] = mapped_column(
        String(16), default="unclassified", nullable=False
    )
    source: Mapped[str | None] = mapped_column(String(32), nullable=True)
    # D6 预留：来源候选 id（不加外键，避免与 candidates 的循环依赖）
    candidate_id: Mapped[str | None] = mapped_column(String(32), nullable=True)
    # D6 预留：外部交易单号（未来微信/支付宝查重与身份追踪）
    external_tx_id: Mapped[str | None] = mapped_column(String(64), nullable=True)
    created_at: Mapped[datetime] = mapped_column(DateTime, default=utcnow, nullable=False)
    updated_at: Mapped[datetime] = mapped_column(
        DateTime, default=utcnow, onupdate=utcnow, nullable=False
    )

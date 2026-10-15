"""Candidate：候选账单（任务书 §5.5；身份字段来自 automation-recon POC v2 设计，D6 冻结）。"""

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

STATUS_VALUES = ("pending", "needs_review", "confirmed", "rejected", "error")
# 服务端决定的初始状态（I-4：客户端不得直接创建已审核状态）。
INITIAL_STATUS = "pending"


class Candidate(Base):
    __tablename__ = "candidates"
    # I-1（D6 身份语义，按字段实际含义分别处理）：
    # - external_tx_id：外部交易单号（L1 确定身份）→ 每用户唯一，NULL 不参与唯一（可多条）；
    # - identity_key：L1/L2/L3 复合身份串，其中 L3 是**弱指纹**（同日期+金额+备注的多笔真实交易
    #   可能相同，T4 回放已证实）→ 只建索引，**绝不**加唯一约束；
    # - merchant_order_id：商户单号仅在商户维度内唯一（不带商户维度不唯一）→ 只建索引，不加唯一约束。
    __table_args__ = (
        UniqueConstraint(
            "user_id", "external_tx_id", name="uq_candidates_user_external_tx_id"
        ),
        Index("ix_candidates_user_status", "user_id", "status"),
        Index("ix_candidates_identity_key", "identity_key"),
        Index("ix_candidates_user_identity_key", "user_id", "identity_key"),
        Index("ix_candidates_user_merchant_order", "user_id", "merchant_order_id"),
    )

    id: Mapped[str] = mapped_column(String(32), primary_key=True, default=new_id)
    user_id: Mapped[str] = mapped_column(
        String(32), ForeignKey("users.id", ondelete="CASCADE"), nullable=False
    )
    batch_id: Mapped[str | None] = mapped_column(String(32), nullable=True)
    source_type: Mapped[str] = mapped_column(String(32), nullable=False)
    identity_key: Mapped[str] = mapped_column(String(128), nullable=False)
    identity_level: Mapped[str] = mapped_column(String(4), nullable=False)
    external_tx_id: Mapped[str | None] = mapped_column(String(64), nullable=True)
    merchant_order_id: Mapped[str | None] = mapped_column(String(64), nullable=True)
    amount_cents: Mapped[int] = mapped_column(Integer, nullable=False)
    tx_date: Mapped[date] = mapped_column(Date, nullable=False)
    remark: Mapped[str | None] = mapped_column(Text, nullable=True)
    status: Mapped[str] = mapped_column(String(16), default="pending", nullable=False)
    created_at: Mapped[datetime] = mapped_column(DateTime, default=utcnow, nullable=False)
    updated_at: Mapped[datetime] = mapped_column(
        DateTime, default=utcnow, onupdate=utcnow, nullable=False
    )

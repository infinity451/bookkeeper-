"""Category：两级类目树（叶子被交易引用；系统类目 user_id 为空；任务书 §5.3）。

数据口径来自既有冻结 seed（与 Web/Android 一致，共 16 个一级 / 91 个类目），
见 app/data/category_seed.py（含来源文件哈希）。
"""

from __future__ import annotations

from datetime import datetime

from sqlalchemy import Boolean, DateTime, ForeignKey, Index, Integer, String
from sqlalchemy.orm import Mapped, mapped_column

from app.database.base import Base, new_id, utcnow


class Category(Base):
    __tablename__ = "categories"
    __table_args__ = (Index("ix_categories_kind_parent", "kind", "parent_id"),)

    id: Mapped[str] = mapped_column(String(32), primary_key=True, default=new_id)
    user_id: Mapped[str | None] = mapped_column(
        String(32), ForeignKey("users.id", ondelete="SET NULL"), index=True, nullable=True
    )
    parent_id: Mapped[str | None] = mapped_column(
        String(32), ForeignKey("categories.id", ondelete="CASCADE"), nullable=True
    )
    name: Mapped[str] = mapped_column(String(64), nullable=False)
    kind: Mapped[str] = mapped_column(String(16), nullable=False)
    sort_order: Mapped[int] = mapped_column(Integer, default=0, nullable=False)
    is_system: Mapped[bool] = mapped_column(Boolean, default=False, nullable=False)
    created_at: Mapped[datetime] = mapped_column(DateTime, default=utcnow, nullable=False)

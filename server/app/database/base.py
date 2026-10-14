"""SQLAlchemy 声明基类与通用字段工具。

约定（与 Android/Web 既有契约对齐）：
- 主键为 32 位 hex UUID 字符串；
- 时间戳存储为 UTC（naive），与既有"UTC naive"口径一致。
"""

from __future__ import annotations

import uuid
from datetime import datetime, timezone

from sqlalchemy.orm import DeclarativeBase


class Base(DeclarativeBase):
    """所有 ORM 模型的声明基类。"""


def new_id() -> str:
    return uuid.uuid4().hex


def utcnow() -> datetime:
    return datetime.now(timezone.utc).replace(tzinfo=None)

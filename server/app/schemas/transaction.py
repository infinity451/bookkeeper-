"""交易 schema（本版只读；D3 不上传账本数据）。"""

from __future__ import annotations

from datetime import date, datetime

from pydantic import BaseModel, ConfigDict


class TransactionOut(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: str
    amount_cents: int
    tx_type: str
    category_id: str
    tx_date: date
    remark: str | None
    pay_method: str
    classification_source: str
    source: str | None
    external_tx_id: str | None
    created_at: datetime


class TransactionListResponse(BaseModel):
    items: list[TransactionOut]
    total: int

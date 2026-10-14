"""候选账单 schema（身份字段对齐 POC v2 设计；D6）。"""

from __future__ import annotations

from datetime import date, datetime
from typing import Literal

from pydantic import BaseModel, ConfigDict, field_validator

IdentityLevel = Literal["L1", "L2", "L3"]
CandidateStatus = Literal["pending", "needs_review", "confirmed", "rejected", "error"]


class CandidateCreate(BaseModel):
    source_type: str
    identity_key: str
    identity_level: IdentityLevel
    amount_cents: int
    tx_date: date
    external_tx_id: str | None = None
    merchant_order_id: str | None = None
    remark: str | None = None
    batch_id: str | None = None
    status: CandidateStatus = "pending"

    @field_validator("amount_cents")
    @classmethod
    def _amount_positive(cls, value: int) -> int:
        if value <= 0:
            raise ValueError("金额必须为大于 0 的整数分")
        return value

    @field_validator("identity_key", "source_type")
    @classmethod
    def _not_blank(cls, value: str) -> str:
        if not (value or "").strip():
            raise ValueError("字段不能为空")
        return value.strip()


class CandidateOut(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: str
    batch_id: str | None
    source_type: str
    identity_key: str
    identity_level: str
    external_tx_id: str | None
    merchant_order_id: str | None
    amount_cents: int
    tx_date: date
    remark: str | None
    status: str
    created_at: datetime
    updated_at: datetime


class CandidateListResponse(BaseModel):
    items: list[CandidateOut]
    total: int

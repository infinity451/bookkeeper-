"""用户信息 schema。"""

from __future__ import annotations

from datetime import datetime

from pydantic import BaseModel


class UserMeResponse(BaseModel):
    id: str
    email: str
    status: str
    created_at: datetime

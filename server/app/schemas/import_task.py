"""导入任务 schema（本版仅台账；无真实执行器）。"""

from __future__ import annotations

from datetime import datetime
from typing import Literal

from pydantic import BaseModel, ConfigDict

ImportTaskType = Literal["email", "file", "manual"]
ImportTaskStatus = Literal["pending", "running", "succeeded", "failed", "cancelled"]


class ImportTaskCreate(BaseModel):
    type: ImportTaskType
    source: str | None = None


class ImportTaskOut(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: str
    type: str
    status: str
    source: str | None
    created_at: datetime
    finished_at: datetime | None


class ImportTaskListResponse(BaseModel):
    items: list[ImportTaskOut]
    total: int

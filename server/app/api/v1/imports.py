"""导入任务接口（Phase 5 骨架：任务台账；无真实执行器）。"""

from __future__ import annotations

from fastapi import APIRouter, Depends, HTTPException, Query
from sqlalchemy.orm import Session

from app.core.security import get_current_user
from app.database.connection import get_db
from app.models.user import User
from app.schemas.import_task import (
    ImportTaskCreate,
    ImportTaskListResponse,
    ImportTaskOut,
)
from app.services import import_task_service

router = APIRouter(prefix="/import-tasks", tags=["import-tasks"])


@router.post("", status_code=201, response_model=ImportTaskOut)
def create_import_task(
    payload: ImportTaskCreate,
    current: User = Depends(get_current_user),
    db: Session = Depends(get_db),
) -> ImportTaskOut:
    task = import_task_service.create_task(db, current, payload)
    return ImportTaskOut.model_validate(task)


@router.get("", response_model=ImportTaskListResponse)
def list_import_tasks(
    limit: int = Query(default=50, ge=1, le=200),
    offset: int = Query(default=0, ge=0),
    current: User = Depends(get_current_user),
    db: Session = Depends(get_db),
) -> ImportTaskListResponse:
    items, total = import_task_service.list_tasks(db, current, limit=limit, offset=offset)
    return ImportTaskListResponse(
        items=[ImportTaskOut.model_validate(item) for item in items],
        total=total,
    )


@router.get("/{task_id}", response_model=ImportTaskOut)
def get_import_task(
    task_id: str,
    current: User = Depends(get_current_user),
    db: Session = Depends(get_db),
) -> ImportTaskOut:
    task = import_task_service.get_task(db, current, task_id)
    if task is None:
        raise HTTPException(status_code=404, detail="import_task_not_found")
    return ImportTaskOut.model_validate(task)

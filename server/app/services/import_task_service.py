"""导入任务台账服务（最小 CRUD；不实现任何真实执行器）。"""

from __future__ import annotations

from sqlalchemy import func, select
from sqlalchemy.orm import Session

from app.models.import_task import ImportTask
from app.models.user import User
from app.schemas.import_task import ImportTaskCreate


def create_task(db: Session, user: User, payload: ImportTaskCreate) -> ImportTask:
    task = ImportTask(user_id=user.id, type=payload.type, status="pending", source=payload.source)
    db.add(task)
    db.commit()
    db.refresh(task)
    return task


def list_tasks(
    db: Session, user: User, limit: int = 50, offset: int = 0
) -> tuple[list[ImportTask], int]:
    items = list(
        db.scalars(
            select(ImportTask)
            .where(ImportTask.user_id == user.id)
            .order_by(ImportTask.created_at.desc())
            .limit(limit)
            .offset(offset)
        )
    )
    total = db.scalar(
        select(func.count()).select_from(ImportTask).where(ImportTask.user_id == user.id)
    ) or 0
    return items, total


def get_task(db: Session, user: User, task_id: str) -> ImportTask | None:
    return db.scalar(
        select(ImportTask).where(ImportTask.id == task_id, ImportTask.user_id == user.id)
    )

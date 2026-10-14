"""用户接口：当前登录用户信息。"""

from __future__ import annotations

from fastapi import APIRouter, Depends
from sqlalchemy.orm import Session

from app.core.security import get_current_user
from app.database.connection import get_db
from app.models.user import User
from app.schemas.user import UserMeResponse
from app.services import auth_service

router = APIRouter(prefix="/users", tags=["users"])


@router.get("/me", response_model=UserMeResponse)
def me(current: User = Depends(get_current_user), db: Session = Depends(get_db)) -> UserMeResponse:
    email = auth_service.get_primary_email(db, current)
    return UserMeResponse(
        id=current.id,
        email=email or "",
        status=current.status,
        created_at=current.created_at,
    )

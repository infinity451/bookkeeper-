"""认证接口：邮箱注册 / 邮箱登录（D5：/api/v1/auth/*）。"""

from __future__ import annotations

from fastapi import APIRouter, Depends, HTTPException
from sqlalchemy.orm import Session

from app.database.connection import get_db
from app.schemas.auth import LoginRequest, RegisterRequest, RegisterResponse, TokenResponse
from app.services import auth_service
from app.services.auth_service import AuthError

router = APIRouter(prefix="/auth", tags=["auth"])


@router.post("/register", status_code=201, response_model=RegisterResponse)
def register(payload: RegisterRequest, db: Session = Depends(get_db)) -> RegisterResponse:
    try:
        user = auth_service.register(db, payload.email, payload.password)
    except AuthError as exc:
        status_code = 409 if exc.code == "email_taken" else 400
        raise HTTPException(status_code=status_code, detail=exc.code) from exc
    return RegisterResponse(
        id=user.id,
        email=payload.email.strip().lower(),
        created_at=user.created_at,
    )


@router.post("/login", response_model=TokenResponse)
def login(payload: LoginRequest, db: Session = Depends(get_db)) -> TokenResponse:
    try:
        _, token, expires_in = auth_service.login(db, payload.email, payload.password)
    except AuthError as exc:
        raise HTTPException(status_code=401, detail=exc.code) from exc
    return TokenResponse(access_token=token, expires_in=expires_in)

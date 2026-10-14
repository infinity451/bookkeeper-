"""认证安全设施：密码哈希（bcrypt）、Token（JWT/HS256）、当前用户依赖。"""

from __future__ import annotations

import datetime as dt

import bcrypt
import jwt
from fastapi import Depends, Header, HTTPException
from sqlalchemy.orm import Session

from app.core.config import Settings, load_settings
from app.database.connection import get_db
from app.models.user import User

ALGORITHM = "HS256"


def hash_password(password: str) -> str:
    return bcrypt.hashpw(password.encode("utf-8"), bcrypt.gensalt()).decode("utf-8")


def verify_password(password: str, password_hash: str) -> bool:
    try:
        return bcrypt.checkpw(password.encode("utf-8"), password_hash.encode("utf-8"))
    except (ValueError, TypeError):
        return False


def create_access_token(user_id: str, settings: Settings | None = None) -> tuple[str, int]:
    """返回 (token, expires_in_seconds)。"""
    current = settings or load_settings()
    expires_in = current.token_ttl_minutes * 60
    now = dt.datetime.now(dt.timezone.utc)
    payload = {
        "sub": user_id,
        "iat": int(now.timestamp()),
        "exp": int((now + dt.timedelta(seconds=expires_in)).timestamp()),
    }
    token = jwt.encode(payload, current.token_secret, algorithm=ALGORITHM)
    return token, expires_in


def decode_token(token: str, settings: Settings | None = None) -> str | None:
    current = settings or load_settings()
    try:
        payload = jwt.decode(token, current.token_secret, algorithms=[ALGORITHM])
    except jwt.PyJWTError:
        return None
    subject = payload.get("sub")
    return subject if isinstance(subject, str) and subject else None


def get_current_user(
    authorization: str | None = Header(default=None),
    db: Session = Depends(get_db),
) -> User:
    """FastAPI 依赖：Bearer Token → 当前用户（失败一律 401）。"""
    unauthorized = HTTPException(
        status_code=401,
        detail="invalid_token",
        headers={"WWW-Authenticate": "Bearer"},
    )
    if not authorization or not authorization.lower().startswith("bearer "):
        raise HTTPException(
            status_code=401,
            detail="missing_token",
            headers={"WWW-Authenticate": "Bearer"},
        )
    token = authorization.split(" ", 1)[1].strip()
    user_id = decode_token(token)
    if not user_id:
        raise unauthorized
    user = db.get(User, user_id)
    if user is None or user.status != "active":
        raise unauthorized
    return user

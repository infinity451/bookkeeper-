"""认证安全设施：密码哈希（bcrypt）、Token（JWT/HS256）、当前用户依赖。

安全口径：
- bcrypt 输入上限 72 字节（I-8）：超过该长度的密码**明确拒绝**，
  绝不做静默截断（截断会让长密码失去额外强度，且不同密码可能等价）。
- Token 强制要求 `exp` 与 `iat` 声明（B-2 / S-1）：缺失任一即视为无效。
"""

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

# bcrypt 的硬上限（字节）。注意：限制的是 UTF-8 编码后的**字节数**，不是字符数。
MAX_PASSWORD_BYTES = 72

# JWT 必须携带的声明（B-2）：缺 exp 的 token 等于永不过期，必须拒绝。
REQUIRED_CLAIMS = ("exp", "iat")


def password_bytes(password: str) -> bytes:
    return (password or "").encode("utf-8")


def is_password_within_bcrypt_limit(password: str) -> bool:
    """UTF-8 编码后是否在 bcrypt 72 字节上限内。"""
    return len(password_bytes(password)) <= MAX_PASSWORD_BYTES


def hash_password(password: str) -> str:
    raw = password_bytes(password)
    if len(raw) > MAX_PASSWORD_BYTES:
        raise ValueError(
            f"密码超过 bcrypt 上限 {MAX_PASSWORD_BYTES} 字节（UTF-8 编码后）"
        )
    return bcrypt.hashpw(raw, bcrypt.gensalt()).decode("utf-8")


def verify_password(password: str, password_hash: str) -> bool:
    raw = password_bytes(password)
    if len(raw) > MAX_PASSWORD_BYTES:
        # 注册路径已拒绝超限密码；此处一律判失败，避免"截断后相等"的假通过。
        return False
    try:
        return bcrypt.checkpw(raw, password_hash.encode("utf-8"))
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
        payload = jwt.decode(
            token,
            current.token_secret,
            algorithms=[ALGORITHM],
            options={"require": list(REQUIRED_CLAIMS)},
        )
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

"""账号服务：邮箱注册 / 登录（第一阶段只实现 email）。"""

from __future__ import annotations

from sqlalchemy import select
from sqlalchemy.orm import Session

from app.core.security import create_access_token, hash_password, verify_password
from app.models.login_identity import LoginIdentity
from app.models.user import User

# I-5：账号不存在时，仍然跑一次同成本的 bcrypt 校验，避免用响应时间区分
# 「邮箱已注册」与「邮箱未注册」（账号枚举）。该哈希对应一次性随机口令，
# 不是任何真实密码；只用于消耗与真实校验同等的计算量。
DUMMY_PASSWORD_HASH = (
    "$2b$12$KMev5J5IfCPEXphkr5iCIu1gIOTJdrfKdfuMDRKeFtQMyt/7iWctG"
)


class AuthError(Exception):
    def __init__(self, code: str, message: str):
        super().__init__(message)
        self.code = code
        self.message = message


def _normalize_email(email: str) -> str:
    return email.strip().lower()


def find_email_identity(db: Session, email: str) -> LoginIdentity | None:
    return db.scalar(
        select(LoginIdentity).where(
            LoginIdentity.type == "email",
            LoginIdentity.identifier == _normalize_email(email),
        )
    )


def get_primary_email(db: Session, user: User) -> str | None:
    identity = db.scalar(
        select(LoginIdentity).where(
            LoginIdentity.user_id == user.id,
            LoginIdentity.type == "email",
        )
    )
    return identity.identifier if identity else None


def register(db: Session, email: str, password: str) -> User:
    normalized = _normalize_email(email)
    if find_email_identity(db, normalized) is not None:
        raise AuthError("email_taken", "该邮箱已注册")

    user = User(status="active")
    db.add(user)
    db.flush()  # 取得 user.id
    db.add(
        LoginIdentity(
            user_id=user.id,
            type="email",
            identifier=normalized,
            password_hash=hash_password(password),
        )
    )
    db.commit()
    db.refresh(user)
    return user


def login(db: Session, email: str, password: str) -> tuple[User, str, int]:
    identity = find_email_identity(db, email)
    stored_hash = identity.password_hash if identity is not None else DUMMY_PASSWORD_HASH
    password_ok = verify_password(password, stored_hash)
    if identity is None or not password_ok:
        raise AuthError("invalid_credentials", "邮箱或密码不正确")
    user = db.get(User, identity.user_id)
    if user is None or user.status != "active":
        raise AuthError("invalid_credentials", "账号不可用")
    token, expires_in = create_access_token(user.id)
    return user, token, expires_in

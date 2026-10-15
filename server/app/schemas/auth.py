"""认证相关 schema（邮箱注册/登录/Token）。

边界（I-8 / I-9）：
- 邮箱长度与数据库列 `String(255)` 对齐（超长请求在进库前就被拒，避免 PostgreSQL 500）；
- 密码按 **UTF-8 编码后的字节数** 校验 bcrypt 72 字节上限，明确拒绝而非静默截断。
"""

from __future__ import annotations

import re
from datetime import datetime

from pydantic import BaseModel, field_validator

from app.core.security import MAX_PASSWORD_BYTES

EMAIL_PATTERN = re.compile(r"^[^@\s]+@[^@\s]+\.[^@\s]+$")
MIN_PASSWORD_LENGTH = 8
# 与 login_identities.identifier / users 契约列宽一致（String(255)）。
EMAIL_MAX_LENGTH = 255


def _validate_email_length(value: str) -> str:
    if len(value or "") > EMAIL_MAX_LENGTH:
        raise ValueError(f"邮箱长度不能超过 {EMAIL_MAX_LENGTH} 个字符")
    return value


def _validate_password_bytes(value: str) -> str:
    candidate = value or ""
    if len(candidate.encode("utf-8")) > MAX_PASSWORD_BYTES:
        raise ValueError(
            f"密码超过 {MAX_PASSWORD_BYTES} 字节（按 UTF-8 编码计算）"
        )
    return candidate


class RegisterRequest(BaseModel):
    email: str
    password: str

    @field_validator("email")
    @classmethod
    def _validate_email(cls, value: str) -> str:
        _validate_email_length(value)
        candidate = (value or "").strip()
        if not EMAIL_PATTERN.match(candidate):
            raise ValueError("邮箱格式不正确")
        return candidate

    @field_validator("password")
    @classmethod
    def _validate_password(cls, value: str) -> str:
        if len(value or "") < MIN_PASSWORD_LENGTH:
            raise ValueError(f"密码至少 {MIN_PASSWORD_LENGTH} 位")
        return _validate_password_bytes(value)


class LoginRequest(BaseModel):
    """登录：不校验邮箱格式（避免改变既有 401 语义），但限制长度与密码字节上限。"""

    email: str
    password: str

    @field_validator("email")
    @classmethod
    def _validate_login_email(cls, value: str) -> str:
        return _validate_email_length(value)

    @field_validator("password")
    @classmethod
    def _validate_login_password(cls, value: str) -> str:
        return _validate_password_bytes(value)


class TokenResponse(BaseModel):
    access_token: str
    token_type: str = "bearer"
    expires_in: int


class RegisterResponse(BaseModel):
    id: str
    email: str
    created_at: datetime

"""认证相关 schema（邮箱注册/登录/Token）。"""

from __future__ import annotations

import re
from datetime import datetime

from pydantic import BaseModel, field_validator

EMAIL_PATTERN = re.compile(r"^[^@\s]+@[^@\s]+\.[^@\s]+$")
MIN_PASSWORD_LENGTH = 8


class RegisterRequest(BaseModel):
    email: str
    password: str

    @field_validator("email")
    @classmethod
    def _validate_email(cls, value: str) -> str:
        candidate = (value or "").strip()
        if not EMAIL_PATTERN.match(candidate):
            raise ValueError("邮箱格式不正确")
        return candidate

    @field_validator("password")
    @classmethod
    def _validate_password(cls, value: str) -> str:
        if len(value or "") < MIN_PASSWORD_LENGTH:
            raise ValueError(f"密码至少 {MIN_PASSWORD_LENGTH} 位")
        return value


class LoginRequest(BaseModel):
    email: str
    password: str


class TokenResponse(BaseModel):
    access_token: str
    token_type: str = "bearer"
    expires_in: int


class RegisterResponse(BaseModel):
    id: str
    email: str
    created_at: datetime

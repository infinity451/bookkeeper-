"""认证接口：邮箱注册 / 邮箱登录（D5：/api/v1/auth/*）。

I-7：注册 / 登录按客户端 IP 做轻量滑动窗口限流（进程内，单实例部署口径；
详见 `app/core/rate_limit.py` 的部署边界说明）。
"""

from __future__ import annotations

from fastapi import APIRouter, Depends, HTTPException, Request
from sqlalchemy.orm import Session

from app.core import rate_limit
from app.core.client_ip import resolve_client_ip
from app.core.config import load_settings
from app.database.connection import get_db
from app.schemas.auth import LoginRequest, RegisterRequest, RegisterResponse, TokenResponse
from app.services import auth_service
from app.services.auth_service import AuthError

router = APIRouter(prefix="/auth", tags=["auth"])


def _enforce_rate_limit(
    request: Request,
    scope: str,
    limit: int,
    window_seconds: float,
    trusted_proxies: tuple[str, ...] = (),
) -> None:
    """超出配额 → 429 + Retry-After（错误码与网关侧 `rate_limited` 口径一致）。

    客户端身份按 `app/core/client_ip.py` 的信任边界解析：仅当 TCP 对端命中
    `BK_TRUSTED_PROXIES` 时才采信 `X-Forwarded-For`，并从右向左取第一个不可信地址。
    """
    peer = request.client.host if request.client else None
    identity = resolve_client_ip(peer, request.headers.get("x-forwarded-for"), trusted_proxies)
    allowed, retry_after = rate_limit.hit(f"{scope}:{identity}", limit, window_seconds)
    if not allowed:
        raise HTTPException(
            status_code=429,
            detail="rate_limited",
            headers={"Retry-After": str(retry_after)},
        )


@router.post("/register", status_code=201, response_model=RegisterResponse)
def register(
    payload: RegisterRequest,
    request: Request,
    db: Session = Depends(get_db),
) -> RegisterResponse:
    settings = load_settings()
    _enforce_rate_limit(
        request,
        "auth_register",
        settings.auth_register_rate_limit,
        settings.auth_rate_limit_window_seconds,
        settings.trusted_proxies,
    )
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
def login(
    payload: LoginRequest,
    request: Request,
    db: Session = Depends(get_db),
) -> TokenResponse:
    settings = load_settings()
    _enforce_rate_limit(
        request,
        "auth_login",
        settings.auth_login_rate_limit,
        settings.auth_rate_limit_window_seconds,
        settings.trusted_proxies,
    )
    try:
        _, token, expires_in = auth_service.login(db, payload.email, payload.password)
    except AuthError as exc:
        raise HTTPException(status_code=401, detail=exc.code) from exc
    return TokenResponse(access_token=token, expires_in=expires_in)

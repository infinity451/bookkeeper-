"""认证测试：注册 / 登录 / Token 生命周期（Phase 3 验收）。"""

from __future__ import annotations

import datetime as dt

import jwt

from app.core.config import load_settings
from app.core.security import ALGORITHM
from app.services import auth_service
from tests.helpers import auth_header, register_and_login


def test_register_returns_user(client):
    response = client.post(
        "/api/v1/auth/register",
        json={"email": "alice@example.com", "password": "password123"},
    )
    assert response.status_code == 201
    body = response.json()
    assert body["email"] == "alice@example.com"
    assert body["id"]
    assert body["created_at"]


def test_register_rejects_duplicate_email(client):
    payload = {"email": "dup@example.com", "password": "password123"}
    assert client.post("/api/v1/auth/register", json=payload).status_code == 201
    second = client.post("/api/v1/auth/register", json=payload)
    assert second.status_code == 409
    assert second.json()["detail"] == "email_taken"


def test_register_validates_email_and_password(client):
    bad_email = client.post(
        "/api/v1/auth/register", json={"email": "not-an-email", "password": "password123"}
    )
    short_password = client.post(
        "/api/v1/auth/register", json={"email": "bob@example.com", "password": "short"}
    )
    assert bad_email.status_code == 422
    assert short_password.status_code == 422


def test_login_success_and_me(client):
    user_id, token = register_and_login(client, "carol@example.com")
    me = client.get("/api/v1/users/me", headers=auth_header(token))
    assert me.status_code == 200
    assert me.json()["id"] == user_id
    assert me.json()["email"] == "carol@example.com"


def test_login_rejects_wrong_password(client):
    client.post(
        "/api/v1/auth/register",
        json={"email": "dave@example.com", "password": "password123"},
    )
    response = client.post(
        "/api/v1/auth/login",
        json={"email": "dave@example.com", "password": "wrong-password"},
    )
    assert response.status_code == 401
    assert response.json()["detail"] == "invalid_credentials"


def test_missing_and_invalid_token_rejected(client):
    assert client.get("/api/v1/users/me").status_code == 401
    response = client.get("/api/v1/users/me", headers=auth_header("not-a-token"))
    assert response.status_code == 401


def test_expired_token_rejected(client):
    user_id, _ = register_and_login(client, "erin@example.com")
    settings = load_settings()
    past = dt.datetime.now(dt.timezone.utc) - dt.timedelta(hours=1)
    expired = jwt.encode(
        {"sub": user_id, "iat": int(past.timestamp()), "exp": int(past.timestamp()) + 10},
        settings.token_secret,
        algorithm=ALGORITHM,
    )
    response = client.get("/api/v1/users/me", headers=auth_header(expired))
    assert response.status_code == 401


def test_login_runs_bcrypt_even_when_account_does_not_exist(client, monkeypatch):
    """I-5：账号不存在也必须执行同成本 bcrypt 校验（不做存在性短路）。"""
    client.post(
        "/api/v1/auth/register",
        json={"email": "known@example.com", "password": "password123"},
    )
    seen_hashes: list[str] = []
    real_verify = auth_service.verify_password

    def spy(password: str, password_hash: str) -> bool:
        seen_hashes.append(password_hash)
        return real_verify(password, password_hash)

    monkeypatch.setattr(auth_service, "verify_password", spy)

    unknown = client.post(
        "/api/v1/auth/login",
        json={"email": "unknown@example.com", "password": "password123"},
    )
    known = client.post(
        "/api/v1/auth/login",
        json={"email": "known@example.com", "password": "password123"},
    )

    assert unknown.status_code == 401
    assert known.status_code == 200
    assert len(seen_hashes) == 2
    assert seen_hashes[0] == auth_service.DUMMY_PASSWORD_HASH


def test_register_rejects_password_over_bcrypt_byte_limit(client):
    """I-8：限制按 UTF-8 字节数（24 个中文字符 = 72 字节允许；25 个 = 75 字节拒绝）。"""
    allowed = client.post(
        "/api/v1/auth/register",
        json={"email": "bytes72@example.com", "password": "密" * 24},
    )
    assert allowed.status_code == 201

    rejected = client.post(
        "/api/v1/auth/register",
        json={"email": "bytes75@example.com", "password": "密" * 25},
    )
    assert rejected.status_code == 422


def test_login_rejects_password_over_limit_instead_of_truncating(client):
    """I-8：长密码登录不得因 bcrypt 截断而与短密码等价（请求层直接拒绝）。"""
    secret = "a" * 72
    assert (
        client.post(
            "/api/v1/auth/register",
            json={"email": "truncate@example.com", "password": secret},
        ).status_code
        == 201
    )

    over_limit = client.post(
        "/api/v1/auth/login",
        json={"email": "truncate@example.com", "password": "a" * 73},
    )
    assert over_limit.status_code == 422
    # 恰好 72 字节仍可正常登录（边界不误伤）。
    assert (
        client.post(
            "/api/v1/auth/login",
            json={"email": "truncate@example.com", "password": secret},
        ).status_code
        == 200
    )


def test_email_length_matches_database_column(client):
    """I-9：邮箱长度与 String(255) 对齐 —— 超长请求在进库前被拒（避免 PostgreSQL 500）。"""
    too_long = ("a" * 250) + "@example.com"  # 262 字符
    assert (
        client.post(
            "/api/v1/auth/register",
            json={"email": too_long, "password": "password123"},
        ).status_code
        == 422
    )
    assert (
        client.post(
            "/api/v1/auth/login", json={"email": too_long, "password": "password123"}
        ).status_code
        == 422
    )

    allowed = ("a" * 240) + "@example.com"  # 252 字符 ≤ 255
    assert (
        client.post(
            "/api/v1/auth/register",
            json={"email": allowed, "password": "password123"},
        ).status_code
        == 201
    )

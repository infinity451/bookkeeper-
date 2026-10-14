"""认证测试：注册 / 登录 / Token 生命周期（Phase 3 验收）。"""

from __future__ import annotations

import datetime as dt

import jwt

from app.core.config import load_settings
from app.core.security import ALGORITHM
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

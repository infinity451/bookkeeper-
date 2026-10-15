"""认证限流（I-7）：429 + Retry-After、按作用域/键隔离、窗口过期恢复。"""

from __future__ import annotations

from app.core import rate_limit

LOGIN_PAYLOAD = {"email": "nobody@example.com", "password": "password123"}


def test_login_rate_limit_returns_429_with_retry_after(client, monkeypatch):
    monkeypatch.setenv("BK_AUTH_LOGIN_RATE_LIMIT", "2")

    assert client.post("/api/v1/auth/login", json=LOGIN_PAYLOAD).status_code == 401
    assert client.post("/api/v1/auth/login", json=LOGIN_PAYLOAD).status_code == 401

    blocked = client.post("/api/v1/auth/login", json=LOGIN_PAYLOAD)
    assert blocked.status_code == 429
    assert blocked.json()["detail"] == "rate_limited"
    assert int(blocked.headers["Retry-After"]) >= 1


def test_register_rate_limit_is_a_separate_scope(client, monkeypatch):
    monkeypatch.setenv("BK_AUTH_REGISTER_RATE_LIMIT", "1")
    monkeypatch.setenv("BK_AUTH_LOGIN_RATE_LIMIT", "50")

    first = client.post(
        "/api/v1/auth/register",
        json={"email": "rl1@example.com", "password": "password123"},
    )
    assert first.status_code == 201

    second = client.post(
        "/api/v1/auth/register",
        json={"email": "rl2@example.com", "password": "password123"},
    )
    assert second.status_code == 429
    assert second.json()["detail"] == "rate_limited"

    # 注册被限流不应影响登录作用域（登录仍走业务校验：401 而非 429）。
    assert client.post("/api/v1/auth/login", json=LOGIN_PAYLOAD).status_code == 401


def test_reset_clears_state_between_cases(client, monkeypatch):
    monkeypatch.setenv("BK_AUTH_LOGIN_RATE_LIMIT", "1")
    assert client.post("/api/v1/auth/login", json=LOGIN_PAYLOAD).status_code == 401
    assert client.post("/api/v1/auth/login", json=LOGIN_PAYLOAD).status_code == 429

    rate_limit.reset()

    assert client.post("/api/v1/auth/login", json=LOGIN_PAYLOAD).status_code == 401


def test_limiter_buckets_are_isolated_per_key():
    rate_limit.reset()
    assert rate_limit.hit("login:10.0.0.1", 1, 60.0)[0] is True
    assert rate_limit.hit("login:10.0.0.1", 1, 60.0)[0] is False
    # 另一个 IP / 另一个作用域互不影响。
    assert rate_limit.hit("login:10.0.0.2", 1, 60.0)[0] is True
    assert rate_limit.hit("register:10.0.0.1", 1, 60.0)[0] is True


def test_window_expiry_restores_budget():
    now = [1_000.0]
    rate_limit.reset()
    rate_limit.set_clock_for_tests(lambda: now[0])
    try:
        assert rate_limit.hit("k", 1, 10.0) == (True, 0)
        allowed, retry_after = rate_limit.hit("k", 1, 10.0)
        assert allowed is False
        assert retry_after >= 1

        now[0] += 10.0
        assert rate_limit.hit("k", 1, 10.0)[0] is True
    finally:
        rate_limit.set_clock_for_tests(None)

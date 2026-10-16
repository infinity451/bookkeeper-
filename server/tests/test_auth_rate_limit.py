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


# ---------------------------------------------------------------------------
# 可信代理下的客户端身份（BK_TRUSTED_PROXIES）
# ---------------------------------------------------------------------------
LOGIN = {"email": "nobody@example.com", "password": "password123"}


def test_untrusted_peer_cannot_spoof_client_ip(client, monkeypatch):
    """未配置可信代理时：请求头被完全忽略 —— 伪造不同 XFF 不能另开限流桶。"""
    monkeypatch.setenv("BK_AUTH_LOGIN_RATE_LIMIT", "1")

    first = client.post("/api/v1/auth/login", json=LOGIN, headers={"X-Forwarded-For": "1.1.1.1"})
    assert first.status_code == 401

    spoofed = client.post("/api/v1/auth/login", json=LOGIN, headers={"X-Forwarded-For": "2.2.2.2"})
    assert spoofed.status_code == 429  # 与第一次同属一个桶（均按 TCP 对端计数）


def test_trusted_peer_separates_buckets_by_real_client(client_factory, monkeypatch):
    """可信对端时：不同真实客户端各自独立计数（不会共享同一个桶）。"""
    monkeypatch.setenv("BK_TRUSTED_PROXIES", "127.0.0.1")
    monkeypatch.setenv("BK_AUTH_LOGIN_RATE_LIMIT", "1")
    trusted = client_factory("127.0.0.1")

    assert (
        trusted.post("/api/v1/auth/login", json=LOGIN, headers={"X-Forwarded-For": "198.51.100.11"})
        .status_code
        == 401
    )
    assert (
        trusted.post("/api/v1/auth/login", json=LOGIN, headers={"X-Forwarded-For": "198.51.100.11"})
        .status_code
        == 429
    )
    # 另一个真实客户端 → 独立桶（首跳仍是 401 而不是 429）
    assert (
        trusted.post("/api/v1/auth/login", json=LOGIN, headers={"X-Forwarded-For": "198.51.100.12"})
        .status_code
        == 401
    )


def test_spoofed_leftmost_does_not_take_over_bucket(client_factory, monkeypatch):
    """客户端伪造的链左端不生效：身份取自「右端首个不可信地址」。"""
    monkeypatch.setenv("BK_TRUSTED_PROXIES", "127.0.0.1")
    monkeypatch.setenv("BK_AUTH_LOGIN_RATE_LIMIT", "1")
    trusted = client_factory("127.0.0.1")

    chain_a = "9.9.9.9, 198.51.100.21"
    assert trusted.post("/api/v1/auth/login", json=LOGIN, headers={"X-Forwarded-For": chain_a}).status_code == 401
    assert trusted.post("/api/v1/auth/login", json=LOGIN, headers={"X-Forwarded-For": chain_a}).status_code == 429
    # 同一伪造左端、不同真实客户端 → 仍是独立桶
    chain_b = "9.9.9.9, 198.51.100.22"
    assert trusted.post("/api/v1/auth/login", json=LOGIN, headers={"X-Forwarded-For": chain_b}).status_code == 401


def test_register_and_login_use_same_trust_boundary(client_factory, monkeypatch):
    """注册接口同样按可信代理口径取身份（两个作用域各自独立计数）。"""
    monkeypatch.setenv("BK_TRUSTED_PROXIES", "127.0.0.1")
    monkeypatch.setenv("BK_AUTH_REGISTER_RATE_LIMIT", "1")
    monkeypatch.setenv("BK_AUTH_LOGIN_RATE_LIMIT", "1")
    trusted = client_factory("127.0.0.1")

    payload = {"email": "rl-trusted@example.com", "password": "password123"}
    assert (
        trusted.post("/api/v1/auth/register", json=payload, headers={"X-Forwarded-For": "198.51.100.31"})
        .status_code
        == 201
    )
    assert (
        trusted.post("/api/v1/auth/register", json=payload, headers={"X-Forwarded-For": "198.51.100.31"})
        .status_code
        == 429
    )
    # 另一个真实客户端仍可注册（独立桶）
    other = {"email": "rl-trusted2@example.com", "password": "password123"}
    assert (
        trusted.post("/api/v1/auth/register", json=other, headers={"X-Forwarded-For": "198.51.100.32"})
        .status_code
        == 201
    )

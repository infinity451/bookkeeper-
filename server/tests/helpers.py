"""测试辅助：注册 + 登录，返回 (user_id, token)。"""

from __future__ import annotations

from pathlib import Path

from app.core.config import Settings

TEST_TOKEN_SECRET = "unit-test-secret-0123456789abcdefghijklmn"


def register_and_login(client, email: str, password: str = "password123") -> tuple[str, str]:
    register = client.post("/api/v1/auth/register", json={"email": email, "password": password})
    assert register.status_code == 201, register.text
    user_id = register.json()["id"]
    login = client.post("/api/v1/auth/login", json={"email": email, "password": password})
    assert login.status_code == 200, login.text
    return user_id, login.json()["access_token"]


def auth_header(token: str) -> dict:
    return {"Authorization": f"Bearer {token}"}


def make_test_settings(**overrides) -> Settings:
    """构造测试用 Settings（不读环境变量；字段与 `load_settings()` 返回值一致）。"""
    values = dict(
        env="dev",
        database_url="sqlite://",
        database_url_configured=True,
        token_secret=TEST_TOKEN_SECRET,
        token_ttl_minutes=60,
        log_dir=Path("."),
        log_level="INFO",
        app_version="test",
        auth_login_rate_limit=10,
        auth_register_rate_limit=5,
        auth_rate_limit_window_seconds=60.0,
        trusted_proxies=(),
        enable_api_docs=False,
    )
    values.update(overrides)
    return Settings(**values)

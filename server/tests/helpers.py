"""测试辅助：注册 + 登录，返回 (user_id, token)。"""

from __future__ import annotations


def register_and_login(client, email: str, password: str = "password123") -> tuple[str, str]:
    register = client.post("/api/v1/auth/register", json={"email": email, "password": password})
    assert register.status_code == 201, register.text
    user_id = register.json()["id"]
    login = client.post("/api/v1/auth/login", json={"email": email, "password": password})
    assert login.status_code == 200, login.text
    return user_id, login.json()["access_token"]


def auth_header(token: str) -> dict:
    return {"Authorization": f"Bearer {token}"}

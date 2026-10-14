"""用户数据隔离测试：A 用户的数据对 B 用户不可见（Phase 2/3 验收项）。"""

from __future__ import annotations

from tests.helpers import auth_header, register_and_login
from tests.test_candidates_import_tasks import CANDIDATE_PAYLOAD


def test_candidates_and_tasks_are_isolated_between_users(client):
    _, token_a = register_and_login(client, "user-a@example.com")
    _, token_b = register_and_login(client, "user-b@example.com")
    headers_a = auth_header(token_a)
    headers_b = auth_header(token_b)

    created = client.post("/api/v1/candidates", json=CANDIDATE_PAYLOAD, headers=headers_a)
    assert created.status_code == 201
    candidate_id = created.json()["id"]
    client.post("/api/v1/import-tasks", json={"type": "email"}, headers=headers_a)

    assert client.get("/api/v1/candidates", headers=headers_a).json()["total"] == 1
    assert client.get("/api/v1/import-tasks", headers=headers_a).json()["total"] == 1

    assert client.get("/api/v1/candidates", headers=headers_b).json()["total"] == 0
    assert client.get("/api/v1/import-tasks", headers=headers_b).json()["total"] == 0
    assert client.get(f"/api/v1/candidates/{candidate_id}", headers=headers_b).status_code == 404

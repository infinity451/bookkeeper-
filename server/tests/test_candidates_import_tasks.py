"""Candidate / ImportTask / Transactions 接口骨架测试（Phase 5 验收）。"""

from __future__ import annotations

from tests.helpers import auth_header, register_and_login

CANDIDATE_PAYLOAD = {
    "source_type": "wechat_email",
    "identity_key": "wx:4200000000000000000000000001",
    "identity_level": "L1",
    "external_tx_id": "4200000000000000000000000001",
    "merchant_order_id": "1623000000000000",
    "amount_cents": 1500,
    "tx_date": "2026-10-01",
    "remark": "测试候选",
}


def test_candidate_crud_skeleton(client):
    _, token = register_and_login(client, "cand@example.com")
    headers = auth_header(token)

    created = client.post("/api/v1/candidates", json=CANDIDATE_PAYLOAD, headers=headers)
    assert created.status_code == 201
    candidate_id = created.json()["id"]
    assert created.json()["identity_level"] == "L1"
    assert created.json()["external_tx_id"] == CANDIDATE_PAYLOAD["external_tx_id"]

    listed = client.get("/api/v1/candidates", headers=headers)
    assert listed.status_code == 200
    assert listed.json()["total"] == 1

    filtered = client.get("/api/v1/candidates?status=confirmed", headers=headers)
    assert filtered.json()["total"] == 0

    fetched = client.get(f"/api/v1/candidates/{candidate_id}", headers=headers)
    assert fetched.status_code == 200


def test_candidate_rejects_invalid_amount(client):
    _, token = register_and_login(client, "cand2@example.com")
    payload = dict(CANDIDATE_PAYLOAD, amount_cents=0)
    response = client.post("/api/v1/candidates", json=payload, headers=auth_header(token))
    assert response.status_code == 422


def test_candidate_status_is_server_decided(client):
    """I-4：客户端不能创建已审核状态 —— 传 confirmed 也只会落 pending。"""
    _, token = register_and_login(client, "cand3@example.com")
    headers = auth_header(token)
    payload = dict(CANDIDATE_PAYLOAD, external_tx_id="4200000000000000000000000003")
    payload["status"] = "confirmed"

    created = client.post("/api/v1/candidates", json=payload, headers=headers)
    assert created.status_code == 201
    assert created.json()["status"] == "pending"

    fetched = client.get(f"/api/v1/candidates/{created.json()['id']}", headers=headers)
    assert fetched.json()["status"] == "pending"
    assert client.get("/api/v1/candidates?status=confirmed", headers=headers).json()["total"] == 0


def test_candidate_duplicate_external_tx_id_is_rejected(client):
    """I-1：同一用户的 external_tx_id 受数据库唯一约束保护（D6 幂等身份）。"""
    _, token = register_and_login(client, "cand4@example.com")
    headers = auth_header(token)
    payload = dict(CANDIDATE_PAYLOAD, external_tx_id="4200000000000000000000000004")

    assert client.post("/api/v1/candidates", json=payload, headers=headers).status_code == 201
    duplicate = client.post("/api/v1/candidates", json=payload, headers=headers)
    assert duplicate.status_code == 409
    assert duplicate.json()["detail"] == "candidate_identity_conflict"

    # 另一个用户使用同一个外部单号不受影响（唯一性按 user 维度）。
    _, other_token = register_and_login(client, "cand5@example.com")
    other = client.post("/api/v1/candidates", json=payload, headers=auth_header(other_token))
    assert other.status_code == 201


def test_candidates_without_external_tx_id_can_coexist(client):
    """I-1：external_tx_id 为空（NULL）时允许存在多条（唯一约束不约束 NULL）。"""
    _, token = register_and_login(client, "cand6@example.com")
    headers = auth_header(token)
    payload = dict(CANDIDATE_PAYLOAD)
    payload.pop("external_tx_id")
    payload["identity_level"] = "L3"
    payload["identity_key"] = "fp:2026-10-01:1500:expense:测试"

    first = client.post("/api/v1/candidates", json=payload, headers=headers)
    second = client.post("/api/v1/candidates", json=payload, headers=headers)

    assert first.status_code == 201
    assert second.status_code == 201
    assert client.get("/api/v1/candidates", headers=headers).json()["total"] == 2


def test_import_task_skeleton(client):
    _, token = register_and_login(client, "task@example.com")
    headers = auth_header(token)
    created = client.post(
        "/api/v1/import-tasks", json={"type": "email", "source": "test"}, headers=headers
    )
    assert created.status_code == 201
    assert created.json()["status"] == "pending"

    listed = client.get("/api/v1/import-tasks", headers=headers)
    assert listed.status_code == 200
    assert listed.json()["total"] == 1


def test_transactions_empty_and_read_only(client):
    _, token = register_and_login(client, "tx@example.com")
    headers = auth_header(token)
    listed = client.get("/api/v1/transactions", headers=headers)
    assert listed.status_code == 200
    assert listed.json() == {"items": [], "total": 0}


def test_unauthenticated_access_rejected(client):
    assert client.get("/api/v1/candidates").status_code == 401
    assert client.post("/api/v1/candidates", json=CANDIDATE_PAYLOAD).status_code == 401
    assert client.get("/api/v1/transactions").status_code == 401

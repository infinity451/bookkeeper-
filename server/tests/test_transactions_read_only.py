"""D3 只读边界（I-10）：在有真实数据的情况下证明「读得到 + 写不进」。

设计要点（避免空表假绿）：
- 先直接写入 1 条 transaction（经 ORM/Session，不走 HTTP），
  断言 GET 能看到它 —— 若查询漏了 user_id 过滤或表为空，都会立刻失败；
- 再对 POST/PUT/PATCH/DELETE 断言 405，并回查行数未变。
"""

from __future__ import annotations

from datetime import date

from sqlalchemy import func, select

from app.models.category import Category
from app.models.transaction import Transaction
from tests.helpers import auth_header, register_and_login


def _seed_transaction(session_factory, user_id: str, amount_cents: int = 1500) -> str:
    with session_factory() as session:
        category = Category(name="只读边界类目", kind="expense", is_system=False, sort_order=0)
        session.add(category)
        session.flush()
        transaction = Transaction(
            user_id=user_id,
            amount_cents=amount_cents,
            tx_type="expense",
            category_id=category.id,
            tx_date=date(2026, 10, 1),
            remark="只读边界",
            pay_method="微信",
            classification_source="manual",
        )
        session.add(transaction)
        session.commit()
        return transaction.id


def test_read_path_returns_real_rows_and_write_methods_are_rejected(client, session_factory):
    user_id, token = register_and_login(client, "readonly@example.com")
    transaction_id = _seed_transaction(session_factory, user_id)
    headers = auth_header(token)

    listed = client.get("/api/v1/transactions", headers=headers)
    assert listed.status_code == 200
    body = listed.json()
    assert body["total"] == 1
    assert body["items"][0]["id"] == transaction_id
    assert body["items"][0]["amount_cents"] == 1500

    single = client.get(f"/api/v1/transactions/{transaction_id}", headers=headers)
    assert single.status_code == 200
    assert single.json()["id"] == transaction_id

    attempts = [
        ("POST", "/api/v1/transactions"),
        ("PUT", f"/api/v1/transactions/{transaction_id}"),
        ("PATCH", f"/api/v1/transactions/{transaction_id}"),
        ("DELETE", f"/api/v1/transactions/{transaction_id}"),
    ]
    for method, path in attempts:
        response = client.request(method, path, json={}, headers=headers)
        assert response.status_code == 405, (method, path, response.status_code, response.text)

    # 写尝试之后：行数不变、内容不变（真实的越界写入会被这条断言识别）。
    with session_factory() as session:
        assert session.scalar(select(func.count()).select_from(Transaction)) == 1
        stored = session.get(Transaction, transaction_id)
        assert stored is not None
        assert stored.amount_cents == 1500
        assert stored.remark == "只读边界"


def test_transactions_are_isolated_between_users_when_table_is_not_empty(
    client, session_factory
):
    owner_id, _ = register_and_login(client, "txowner@example.com")
    _seed_transaction(session_factory, owner_id, amount_cents=999)

    _, other_token = register_and_login(client, "txother@example.com")
    body = client.get("/api/v1/transactions", headers=auth_header(other_token)).json()

    assert body == {"items": [], "total": 0}

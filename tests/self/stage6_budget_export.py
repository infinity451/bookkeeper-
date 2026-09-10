"""Stage 6.5 跨端金标生成器（预算 set/get/progress/advice 口径）。

用 Web 冻结实现（app/services/budget.py）在**合成数据集**上生成
`android/app/src/test/resources/crossend/budget/golden_budget.json`：
设置校验用例、悬空预算读取、进度边界用例、建议用例（含摘要文本与 stub LLM 路径）。

隐私：全为合成数据；建议摘要只含聚合数字（不含备注/商户/单笔明细）。
纪律：只读调用 Web 实现；不修改任何冻结材料；金标机器生成、可重跑。
"""

import hashlib
import json
import sys
from datetime import date
from pathlib import Path

PROJECT_ROOT = Path(__file__).resolve().parents[2]
if str(PROJECT_ROOT) not in sys.path:
    sys.path.insert(0, str(PROJECT_ROOT))

from sqlalchemy import create_engine, event  # noqa: E402
from sqlalchemy.orm import sessionmaker  # noqa: E402
from sqlalchemy.pool import StaticPool  # noqa: E402

from app.models import Base, Budget, Category, Transaction  # noqa: E402
from app.services import llm as llm_svc  # noqa: E402
from app.services.budget import (  # noqa: E402
    build_advice_summary,
    budget_advice,
    budget_progress,
    get_budgets,
    set_budget,
)
from app.services.category import seed_categories  # noqa: E402

OUT_DIR = PROJECT_ROOT / "android" / "app" / "src" / "test" / "resources" / "crossend" / "budget"
WEB_SOURCES = ["app/services/budget.py", "app/services/category.py", "app/models.py"]
TODAY = date(2026, 9, 5)

BASE_TRANSACTIONS = [
    (date(2026, 9, 1), "expense", 300, "餐饮·三餐", "三餐"),
    (date(2026, 9, 3), "expense", 100, "餐饮·外卖", "外卖"),
    (date(2026, 9, 4), "expense", 600, "交通出行·打车", "打车"),
    (date(2026, 9, 10), "expense", 9999, "餐饮·三餐", "未来日期"),
    (date(2026, 8, 31), "expense", 5000, "餐饮·三餐", "上月"),
    (date(2026, 9, 2), "income", 500000, "工资薪酬·工资", "收入"),
]


def _sha256(path: Path) -> str:
    return hashlib.sha256(path.read_bytes()).hexdigest()


def fresh_session():
    engine = create_engine(
        "sqlite:///:memory:", connect_args={"check_same_thread": False}, poolclass=StaticPool
    )

    @event.listens_for(engine, "connect")
    def _fk(conn, _record):
        conn.cursor().execute("PRAGMA foreign_keys=ON")

    Base.metadata.create_all(engine)
    session = sessionmaker(bind=engine)()
    seed_categories(session)
    return session


def resolve(session, path):
    top_name, leaf_name = path.split("·")
    top = session.query(Category).filter(
        Category.name == top_name, Category.parent_id.is_(None)
    ).first()
    return session.query(Category).filter(
        Category.name == leaf_name, Category.parent_id == top.id
    ).first().id


def top_id(session, name):
    return session.query(Category).filter(
        Category.name == name, Category.parent_id.is_(None)
    ).first().id


def seed_transactions(session, items):
    for tx_date, tx_type, amount, path, remark in items:
        session.add(Transaction(
            amount=amount, tx_type=tx_type, category_id=resolve(session, path),
            tx_date=tx_date, remark=remark, pay_method="其他",
            classification_source="manual",
        ))
    session.commit()


def seed_budgets(session, budgets, orphans=()):
    for item in budgets:
        if item["scope_type"] == "total":
            session.add(Budget(scope_type="total", category_id=None, amount_cents=item["amount_cents"]))
        else:
            session.add(Budget(scope_type="category", category_id=top_id(session, item["category_path"]),
                               amount_cents=item["amount_cents"]))
    for orphan in orphans:
        session.add(Budget(scope_type="category", category_id=None, amount_cents=orphan["amount_cents"]))
    session.commit()


def progress_json(p):
    return sanitize(canonical_order(
        {
            "month": p["month"],
            "as_of": p["as_of"],
            "total": p["total"],
            "categories": p["categories"],
            "orphans": p["orphans"],
        }
    ))


def canonical_order(document):
    """把 `categories` / `orphans` 按「类目名（Unicode 码位）升序、空名最后」归一。

    依据：同 scope 预算的排列顺序**不在冻结口径内**；Web `get_budgets` 用
    `ORDER BY scope_type, created_at`，created_at 并列时 SQLite 返回顺序不稳定
    （实测同一夹具多次运行顺序不同）。金标因此做确定性归一，跨端成员与数值仍逐项相等。
    """
    for key in ("categories", "orphans"):
        items = document.get(key)
        if isinstance(items, list):
            document[key] = sorted(
                items,
                key=lambda item: (
                    item.get("category_name") is None,
                    item.get("category_name") or "",
                ),
            )
    return document


def build_set_cases():
    cases = []

    def run(case_id, scope_type, target, category_path, amount):
        session = fresh_session()
        category_id = None
        if target == "top":
            category_id = top_id(session, category_path)
        elif target == "leaf":
            category_id = resolve(session, category_path)
        elif target == "income":
            category_id = top_id(session, category_path)
        elif target == "missing":
            category_id = "不存在的类目"
        try:
            set_budget(session, scope_type, amount, category_id=category_id)
            row = session.query(Budget).one()
            cases.append({
                "id": case_id, "scope_type": scope_type, "target": target,
                "category_path": category_path, "amount_cents": amount,
                "expected": {"ok": True, "category_name": (
                    session.get(Category, row.category_id).name if row.category_id else None
                ), "amount_cents": row.amount_cents},
            })
        except ValueError as exc:
            cases.append({
                "id": case_id, "scope_type": scope_type, "target": target,
                "category_path": category_path, "amount_cents": amount,
                "expected": {"ok": False, "error": str(exc)[:40]},
            })

    run("total_ok", "total", "none", None, 100000)
    run("total_with_category", "total", "top", "餐饮", 100000)
    run("category_top_ok", "category", "top", "餐饮", 500)
    run("category_missing_arg", "category", "none", None, 500)
    run("category_not_found", "category", "missing", None, 500)
    run("category_leaf_rejected", "category", "leaf", "餐饮·三餐", 500)
    run("category_income_rejected", "category", "income", "工资薪酬", 500)
    run("amount_zero", "total", "none", None, 0)
    run("amount_negative", "total", "none", None, -1)

    # 覆盖更新 + total 唯一
    session = fresh_session()
    set_budget(session, "total", 100000)
    set_budget(session, "total", 200000)
    cases.append({
        "id": "total_overwrite", "scope_type": "total", "target": "none",
        "category_path": None, "amount_cents": 200000,
        "expected": {"ok": True, "category_name": None, "amount_cents": 200000,
                     "row_count": session.query(Budget).count()},
    })
    session = fresh_session()
    set_budget(session, "category", 500, category_id=top_id(session, "餐饮"))
    set_budget(session, "category", 700, category_id=top_id(session, "餐饮"))
    cases.append({
        "id": "category_overwrite", "scope_type": "category", "target": "top",
        "category_path": "餐饮", "amount_cents": 700,
        "expected": {"ok": True, "category_name": "餐饮", "amount_cents": 700,
                     "row_count": session.query(Budget).count()},
    })
    return cases


def sanitize(node):
    """去掉本地主键，把非空 category_id 占位化：跨端只比语义，且金标必须字节可复现。

    （`id` / `category_id` 都是每次生成的 UUID，跨端不同；Android 侧比较时同样跳过这两项。）
    """
    if isinstance(node, dict):
        result = {}
        for key, value in node.items():
            if key == "id":
                continue
            if key == "category_id" and value is not None:
                result[key] = "<category>"
                continue
            result[key] = sanitize(value)
        return result
    if isinstance(node, list):
        return [sanitize(item) for item in node]
    return node


def build_orphan_case():
    session = fresh_session()
    seed_budgets(session, [
        {"scope_type": "total", "amount_cents": 100000},
        {"scope_type": "category", "category_path": "餐饮", "amount_cents": 500},
    ], orphans=[{"amount_cents": 300}])
    budgets = get_budgets(session)
    return {
        "budgets": [{"scope_type": "total", "amount_cents": 100000},
                    {"scope_type": "category", "category_path": "餐饮", "amount_cents": 500}],
        "orphans": [{"amount_cents": 300}],
        "expected": sanitize(canonical_order({
            "total": budgets["total"],
            "categories": budgets["categories"],
            "orphans": budgets["orphans"],
        })),
    }


def progress_case(case_id, transactions, budgets, orphans=(), today=TODAY):
    session = fresh_session()
    seed_transactions(session, transactions)
    seed_budgets(session, budgets, orphans)
    progress = budget_progress(session, today=today)
    return {
        "id": case_id,
        "today": today.isoformat(),
        "transactions": [{"tx_date": d.isoformat(), "tx_type": t, "amount_cents": a,
                          "category_path": p, "remark": r} for d, t, a, p, r in transactions],
        "budgets": budgets,
        "orphans": list(orphans),
        "expected": progress_json(progress),
    }


def build_progress_cases():
    cases = [
        progress_case("total_only", BASE_TRANSACTIONS, [{"scope_type": "total", "amount_cents": 100000}]),
        progress_case("category_meal_500", BASE_TRANSACTIONS,
                      [{"scope_type": "category", "category_path": "餐饮", "amount_cents": 500}]),
        progress_case("category_taxi_over", BASE_TRANSACTIONS,
                      [{"scope_type": "category", "category_path": "交通出行", "amount_cents": 500}]),
        progress_case("category_exactly_used", BASE_TRANSACTIONS,
                      [{"scope_type": "category", "category_path": "餐饮", "amount_cents": 400}]),
        progress_case("over_by_one_cent", [(date(2026, 9, 2), "expense", 101, "交通出行·打车", "打车")],
                      [{"scope_type": "category", "category_path": "交通出行", "amount_cents": 100}]),
        progress_case("no_budget", BASE_TRANSACTIONS, []),
        progress_case("total_and_categories", BASE_TRANSACTIONS, [
            {"scope_type": "total", "amount_cents": 100000},
            {"scope_type": "category", "category_path": "餐饮", "amount_cents": 500},
            {"scope_type": "category", "category_path": "交通出行", "amount_cents": 500},
        ]),
        progress_case("income_excluded", [(date(2026, 9, 2), "income", 888888, "工资薪酬·工资", "收入")],
                      [{"scope_type": "total", "amount_cents": 100000}]),
        progress_case("only_category_no_total", BASE_TRANSACTIONS,
                      [{"scope_type": "category", "category_path": "交通出行", "amount_cents": 10000}]),
        progress_case("no_spending_this_month", [], [{"scope_type": "total", "amount_cents": 50000}]),
        progress_case("partial_window_shifted", BASE_TRANSACTIONS,
                      [{"scope_type": "total", "amount_cents": 100000}], today=date(2026, 9, 10)),
        progress_case("orphan_not_calculated", BASE_TRANSACTIONS, [
            {"scope_type": "total", "amount_cents": 100000},
            {"scope_type": "category", "category_path": "餐饮", "amount_cents": 500},
        ], orphans=[{"amount_cents": 300}]),
        progress_case("total_counts_unbudgeted_categories",
                      [(date(2026, 9, 1), "expense", 700, "餐饮·三餐", "三餐"),
                       (date(2026, 9, 2), "expense", 300, "购物消费·日用品", "日用品")],
                      [{"scope_type": "total", "amount_cents": 10000},
                       {"scope_type": "category", "category_path": "餐饮", "amount_cents": 1000}]),
    ]
    return cases


def guard_no_tie_ordering(case_id, session, today):
    """金标守卫：建议摘要的顺序断言只在**无并列**时成立。

    依据（已实测）：Web 侧 `get_budgets` 用 `ORDER BY scope_type, created_at`；
    同一秒/微秒级并列行的返回顺序不稳定（同一夹具连跑 3 次，0.1% 并列类目的次序
    与第 5 名成员都会变），故任何依赖并列顺序或边界取舍的跨端断言都不可验证。
    这里直接失败，避免把不可验证的断言写进金标。
    """
    progress = budget_progress(session, today=today)
    keys = [
        (c["over"], c["usage_pct"])
        for c in sorted(
            progress["categories"],
            key=lambda c: (
                0 if c["over"] else 1,
                -(c["usage_pct"] if c["usage_pct"] is not None else -1.0),
            ),
        )
    ]
    if len(set(keys)) != len(keys):
        raise AssertionError(
            f"{case_id}: 分类使用率并列，跨端顺序/边界取舍不可验证"
            "（见 guard_no_tie_ordering 注释），请调整夹具使使用率互不相同"
        )


def advice_case(case_id, transactions, budgets, stub, orphans=(), today=TODAY):
    session = fresh_session()
    seed_transactions(session, transactions)
    seed_budgets(session, budgets, orphans)
    guard_no_tie_ordering(case_id, session, today)
    box = {"calls": 0}

    def call(text):
        box["calls"] += 1
        if stub["kind"] == "ok":
            return {"advice": stub["advice"]}
        if stub["kind"] == "bad":
            return stub["value"]
        raise llm_svc.LLMError(stub["code"], stub.get("message", "打桩错误"))

    result = budget_advice(session, today=today, llm_call=call)
    return {
        "id": case_id,
        "today": today.isoformat(),
        "transactions": [{"tx_date": d.isoformat(), "tx_type": t, "amount_cents": a,
                          "category_path": p, "remark": r} for d, t, a, p, r in transactions],
        "budgets": budgets,
        "orphans": list(orphans),
        "stub": stub,
        "expect_call": box["calls"] > 0,
        "expected": {
            "status": result["status"],
            "advice": result["advice"],
            "summary": result["summary"],
            "summary_text": result["summary_text"],
            "error_code": result["error_code"],
            "error": result["error"],
        },
        "llm_calls": box["calls"],
    }


def build_advice_cases():
    # 说明：前 5 项分类的使用率互不相同（120% / 80% / 0.3% / 0.2% / 0.1%），
    # 第 6 项 0.0% 被截断——保证「超支优先 + 使用率降序 + top_n 截断」可跨端逐项断言。
    # 注意使用率是 round 1 位的展示值，金额需保证**取整后**仍互不相同。
    # 若出现并列，guard_no_tie_ordering 会直接失败（并列顺序/边界取舍无冻结口径）。
    top5_transactions = [
        (date(2026, 9, 1), "expense", 400, "餐饮·三餐", "三餐"),
        (date(2026, 9, 2), "expense", 600, "交通出行·打车", "打车"),
        (date(2026, 9, 3), "expense", 300, "购物消费·日用品", "日用品"),
        (date(2026, 9, 3), "expense", 200, "居住缴费·水电燃气", "水电"),
        (date(2026, 9, 3), "expense", 100, "娱乐休闲·游戏", "游戏"),
        (date(2026, 9, 3), "expense", 20, "医疗健康·医疗", "医疗"),
    ]
    top5_budgets = [
        {"scope_type": "category", "category_path": "交通出行", "amount_cents": 500},
        {"scope_type": "category", "category_path": "餐饮", "amount_cents": 500},
        {"scope_type": "category", "category_path": "购物消费", "amount_cents": 100000},
        {"scope_type": "category", "category_path": "居住缴费", "amount_cents": 100000},
        {"scope_type": "category", "category_path": "娱乐休闲", "amount_cents": 100000},
        {"scope_type": "category", "category_path": "医疗健康", "amount_cents": 100000},
    ]
    ok_stub = {"kind": "ok", "advice": "本月交通已超支，建议压缩打车；餐饮接近预算，建议减少外卖。"}
    return [
        advice_case("empty_no_budget", BASE_TRANSACTIONS, [], {"kind": "empty"}),
        advice_case("ok_total_only", BASE_TRANSACTIONS,
                    [{"scope_type": "total", "amount_cents": 100000}], ok_stub),
        advice_case("ok_category_only", BASE_TRANSACTIONS,
                    [{"scope_type": "category", "category_path": "餐饮", "amount_cents": 500}], ok_stub),
        advice_case("ok_top5_over_first", top5_transactions, top5_budgets, ok_stub),
        advice_case("sensitive_details_excluded",
                    [(date(2026, 9, 1), "expense", 300, "餐饮·三餐", "美团外卖订单号 2026090112345678"),
                     (date(2026, 9, 3), "expense", 100, "餐饮·三餐", "楼下早餐摊")],
                    [{"scope_type": "total", "amount_cents": 100000}], ok_stub),
        advice_case("error_unavailable", BASE_TRANSACTIONS,
                    [{"scope_type": "total", "amount_cents": 100000}],
                    {"kind": "error", "code": "unavailable"}),
        advice_case("error_unconfigured", BASE_TRANSACTIONS,
                    [{"scope_type": "total", "amount_cents": 100000}],
                    {"kind": "error", "code": "unconfigured"}),
        advice_case("error_timeout", BASE_TRANSACTIONS,
                    [{"scope_type": "total", "amount_cents": 100000}],
                    {"kind": "error", "code": "timeout"}),
        advice_case("bad_empty_advice", BASE_TRANSACTIONS,
                    [{"scope_type": "total", "amount_cents": 100000}],
                    {"kind": "ok", "advice": "   "}),
        advice_case("bad_non_string", BASE_TRANSACTIONS,
                    [{"scope_type": "total", "amount_cents": 100000}],
                    {"kind": "bad", "value": {"advice": 123}}),
    ]


def main():
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    document = {
        "_meta": {
            "generated_by": "tests/self/stage6_budget_export.py",
            "today": TODAY.isoformat(),
            "ordering_note": (
                "顺序口径说明（两处，均为冻结口径未定义项，金标做确定性归一）："
                "① 同 scope 预算列表顺序：Web get_budgets 用 ORDER BY scope_type, created_at，"
                "created_at 并列时 SQLite 返回顺序不稳定（实测同一夹具多次运行顺序不同），"
                "故金标对 categories/orphans 按「类目名升序、空名最后」归一；"
                "② 建议摘要分类顺序：冻结口径只定义「先超支、再使用率降序，取前 top_n」，"
                "未定义使用率并列时的次序与并列处的边界取舍，故金标只包含使用率互不相同的夹具"
                "（生成器 guard_no_tie_ordering 会拒绝并列）。两处的确定性次序由 Android 实现"
                "与 Android 侧单测保证，Web 源码未做任何修改。"
            ),
            "web_source_sha256": {path: _sha256(PROJECT_ROOT / path) for path in WEB_SOURCES},
        },
        "set_cases": build_set_cases(),
        "orphan_case": build_orphan_case(),
        "progress_cases": build_progress_cases(),
        "advice_cases": build_advice_cases(),
    }
    (OUT_DIR / "golden_budget.json").write_text(
        json.dumps(document, ensure_ascii=False, indent=1, default=str) + "\n", encoding="utf-8"
    )
    print("written:", OUT_DIR / "golden_budget.json")
    print("set:", len(document["set_cases"]), "progress:", len(document["progress_cases"]),
          "advice:", len(document["advice_cases"]))


if __name__ == "__main__":
    main()

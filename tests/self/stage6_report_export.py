"""Stage 6.4 跨端金标生成器（月报 + 异常提醒口径）。

用 Web 冻结实现（app/services/report.py）在**合成数据集**上生成
`android/app/src/test/resources/crossend/report/golden_report.json`：
数据集（交易）+ 各月报用例 + 各异常提醒用例的逐项期望值。

隐私：数据集全为合成数据；不读取/不写入任何真实账单。
纪律：只读调用 Web 实现，不修改任何冻结材料；金标机器生成、可重跑。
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

from app.models import Base, Category, Transaction  # noqa: E402
from app.services.category import seed_categories  # noqa: E402
from app.services.report import alert_monthly_categories, build_monthly_report  # noqa: E402

OUT_DIR = PROJECT_ROOT / "android" / "app" / "src" / "test" / "resources" / "crossend" / "report"
WEB_SOURCES = ["app/services/report.py", "app/services/category.py", "app/models.py"]
TODAY = date(2026, 9, 15)

# (日期, 类型, 金额分, 一级, 二级)
DATASET = [
    (date(2025, 10, 5), "expense", 500, "餐饮", "三餐"),
    (date(2025, 11, 6), "expense", 200, "交通出行", "打车"),
    (date(2025, 12, 7), "expense", 300, "购物消费", "日用品"),
    (date(2025, 12, 20), "income", 100000, "工资薪酬", "工资"),
    (date(2026, 1, 5), "expense", 800, "餐饮", "三餐"),
    (date(2026, 1, 20), "income", 100000, "工资薪酬", "工资"),
    (date(2026, 2, 5), "expense", 900, "餐饮", "三餐"),
    (date(2026, 2, 6), "expense", 300, "交通出行", "打车"),
    (date(2026, 2, 20), "income", 100000, "工资薪酬", "工资"),
    (date(2026, 3, 5), "expense", 1000, "餐饮", "三餐"),
    (date(2026, 3, 20), "income", 100000, "工资薪酬", "工资"),
    # 2026-04 无任何交易（趋势空月记 0）
    (date(2026, 5, 5), "expense", 1000, "餐饮", "三餐"),
    (date(2026, 5, 20), "income", 100000, "工资薪酬", "工资"),
    # 严格边界：学习工作 05/06/07 各 1000（均值 1000），08 = 2001 → 恰好 >2 倍（+1 分触发）
    (date(2026, 5, 8), "expense", 1000, "学习工作", "书籍"),
    (date(2026, 6, 8), "expense", 1000, "学习工作", "书籍"),
    (date(2026, 7, 8), "expense", 1000, "学习工作", "书籍"),
    (date(2026, 8, 8), "expense", 2001, "学习工作", "书籍"),
    (date(2026, 6, 5), "expense", 1000, "餐饮", "三餐"),
    (date(2026, 6, 20), "income", 100000, "工资薪酬", "工资"),
    (date(2026, 7, 5), "expense", 1000, "餐饮", "三餐"),
    (date(2026, 7, 6), "expense", 100, "交通出行", "打车"),
    (date(2026, 7, 7), "expense", 500, "娱乐休闲", "游戏"),
    (date(2026, 7, 20), "income", 100000, "工资薪酬", "工资"),
    (date(2026, 8, 5), "expense", 2000, "餐饮", "三餐"),
    (date(2026, 8, 6), "expense", 100, "交通出行", "打车"),
    (date(2026, 8, 7), "expense", 400, "购物消费", "日用品"),
    (date(2026, 8, 20), "income", 100000, "工资薪酬", "工资"),
    (date(2026, 9, 5), "expense", 600, "餐饮", "三餐"),
    (date(2026, 9, 6), "expense", 50, "交通出行", "打车"),
    (date(2026, 9, 20), "expense", 9999, "餐饮", "三餐"),  # 未来日期：部分月/趋势均须排除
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


def leaf_id(session, top_name, leaf_name):
    top = session.query(Category).filter(
        Category.name == top_name, Category.parent_id.is_(None)
    ).first()
    leaf = session.query(Category).filter(
        Category.name == leaf_name, Category.parent_id == top.id
    ).first()
    return leaf.id


def seed_dataset(session):
    for tx_date, tx_type, amount, top, leaf in DATASET:
        session.add(Transaction(
            amount=amount, tx_type=tx_type, category_id=leaf_id(session, top, leaf),
            tx_date=tx_date, remark=f"{top}·{leaf}", pay_method="其他",
            classification_source="manual",
        ))
    session.commit()


def build():
    session = fresh_session()
    seed_dataset(session)

    reports = []
    for case_id, month in (
        ("default_completed", None),
        ("explicit_completed", "2026-07"),
        ("partial_current", "2026-09"),
        ("future_month", "2026-12"),
        ("invalid_month", "2026-13"),
    ):
        try:
            reports.append({
                "id": case_id,
                "month": month,
                "expected": build_monthly_report(session, month=month, today=TODAY),
            })
        except ValueError as exc:
            reports.append({"id": case_id, "month": month, "error": str(exc)[:40]})

    alerts = []
    for case_id, month in (
        ("default_with_alerts", None),
        ("month_with_notes", "2026-07"),
        ("partial_current", "2026-09"),
        ("future_month", "2026-12"),
        ("history_insufficient", "2025-12"),
    ):
        alerts.append({
            "id": case_id,
            "month": month,
            "n": 2.0,
            "expected": alert_monthly_categories(session, month=month, today=TODAY, n=2.0),
        })

    empty_session = fresh_session()
    alerts_empty = alert_monthly_categories(empty_session, month=None, today=TODAY, n=2.0)

    def jsonable(value):
        return json.loads(json.dumps(value, ensure_ascii=False, default=str))

    return {
        "_meta": {
            "generated_by": "tests/self/stage6_report_export.py",
            "today": TODAY.isoformat(),
            "web_source_sha256": {path: _sha256(PROJECT_ROOT / path) for path in WEB_SOURCES},
        },
        "dataset": [
            {"tx_date": d.isoformat(), "tx_type": t, "amount_cents": a,
             "category_path": f"{top}·{leaf}", "remark": f"{top}·{leaf}"}
            for d, t, a, top, leaf in DATASET
        ],
        "reports": [
            {**{k: v for k, v in case.items() if k != "expected"},
             **({"expected": jsonable(case["expected"])} if "expected" in case else {})}
            for case in reports
        ],
        "alerts": [
            {"id": case["id"], "month": case["month"], "n": case["n"],
             "expected": jsonable(case["expected"])}
            for case in alerts
        ],
        "alerts_empty": {"month": None, "n": 2.0, "expected": jsonable(alerts_empty)},
    }


def main():
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    document = build()
    (OUT_DIR / "golden_report.json").write_text(
        json.dumps(document, ensure_ascii=False, indent=1) + "\n", encoding="utf-8"
    )
    print("written:", OUT_DIR / "golden_report.json")
    print("reports:", [case["id"] for case in document["reports"]])
    print("alerts:", [case["id"] for case in document["alerts"]])


if __name__ == "__main__":
    main()

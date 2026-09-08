"""Stage 4.3 冻结评测样本与固定评测库（只读，不写正式库）。

与 tests/self/test_ask.py 固定库数据一致（金额分；today=2026-09-05 注入）。
冻结纪律（STAGE4-PLAN v0.2）：样本/库/today 同步冻结；评测后不得据结果调 prompt/样本/代码刷分。
主样本 Q01-Q10 计任务书"10 条 ≥80%"口径；Q11/Q12 澄清正例为扩展校验（必须 clarify）。
"""

from datetime import date

from sqlalchemy import create_engine, event
from sqlalchemy.orm import sessionmaker
from sqlalchemy.pool import StaticPool

from app.models import Base
from app.services.category import seed_categories
from app.services.transaction import create_transaction

TODAY = date(2026, 9, 5)


def _leaf(session, leaf_name, top_name):
    from app.models import Category

    top = session.query(Category).filter(
        Category.name == top_name, Category.parent_id.is_(None)
    ).first()
    leaf = session.query(Category).filter(
        Category.name == leaf_name, Category.parent_id == top.id
    ).first()
    assert leaf is not None, f"叶子类目缺失: {top_name}/{leaf_name}"
    return leaf


def build_session():
    """独立内存评测库（StaticPool 单连接，仅本评测进程可见，不触碰任何正式库）。"""
    engine = create_engine(
        "sqlite:///:memory:",
        connect_args={"check_same_thread": False},
        poolclass=StaticPool,
    )

    @event.listens_for(engine, "connect")
    def _enable_fk(dbapi_connection, _record):
        cursor = dbapi_connection.cursor()
        cursor.execute("PRAGMA foreign_keys=ON")
        cursor.close()

    Base.metadata.create_all(engine)
    s = sessionmaker(bind=engine)()
    seed_categories(s)

    meal = _leaf(s, "三餐", "餐饮")
    takeout = _leaf(s, "外卖", "餐饮")
    taxi = _leaf(s, "打车", "交通出行")
    daily = _leaf(s, "日用品", "购物消费")
    part = _leaf(s, "兼职收入", "兼职经营")
    salary = _leaf(s, "工资", "工资薪酬")
    rows = [
        (300, "expense", date(2026, 9, 1), meal),
        (100, "expense", date(2026, 9, 1), takeout),
        (80000, "income", date(2026, 9, 3), part),
        (600, "expense", date(2026, 9, 5), taxi),
        (1200, "expense", date(2026, 8, 3), meal),
        (800, "expense", date(2026, 8, 20), takeout),
        (500, "expense", date(2026, 8, 25), daily),
        (500000, "income", date(2026, 8, 10), salary),
        (2000, "expense", date(2026, 7, 15), meal),
        (400, "expense", date(2026, 3, 10), meal),
        (9999, "expense", date(2026, 9, 10), meal),  # >today：本月/近N天窗口应排除
    ]
    for amount, tx_type, d, leaf in rows:
        create_transaction(s, amount=amount, tx_type=tx_type, tx_date=d,
                           classification_method="manual", category_id=leaf.id)
    return s


# 冻结样本（expected 为该固定库上的精确答案，金额单位分）
SAMPLES = [
    {"id": "Q01", "text": "这个月花了多少钱",
     "expected": {"status": "ok", "metric": "expense_total", "amount_cents": 1000}},
    {"id": "Q02", "text": "上个月支出了多少",
     "expected": {"status": "ok", "metric": "expense_total", "amount_cents": 2500}},
    {"id": "Q03", "text": "本月收入多少",
     "expected": {"status": "ok", "metric": "income_total", "amount_cents": 80000}},
    {"id": "Q04", "text": "上个月收入是多少",
     "expected": {"status": "ok", "metric": "income_total", "amount_cents": 500000}},
    {"id": "Q05", "text": "这个月餐饮花了多少",
     "expected": {"status": "ok", "metric": "expense_total", "amount_cents": 400,
                  "category": "餐饮"}},
    {"id": "Q06", "text": "近 7 天支出多少",
     "expected": {"status": "ok", "metric": "expense_total", "amount_cents": 1000}},
    {"id": "Q07", "text": "2026-03 月支出合计",
     "expected": {"status": "ok", "metric": "expense_total", "amount_cents": 400}},
    {"id": "Q08", "text": "这个月共记了几笔账",
     "expected": {"status": "ok", "metric": "count", "count": 4}},
    {"id": "Q09", "text": "这个月结余多少",
     "expected": {"status": "ok", "metric": "balance", "amount_cents": 79000}},
    {"id": "Q10", "text": "我预算还剩多少",
     "expected": {"status": "unsupported"}},
    # 澄清正例（扩展校验，不计入 10 条主口径）：必须澄清、绝不编数字。
    {"id": "Q11", "text": "从上次发工资到现在花了多少",
     "expected": {"status": "clarify"}},
    {"id": "Q12", "text": "这阵子开销多少",
     "expected": {"status": "clarify"}},
]

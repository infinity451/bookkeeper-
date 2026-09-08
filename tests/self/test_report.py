"""Stage 4.1 月度报告服务自测（判卷注入前，规划稿 v0.2 口径）。

覆盖：最近已完成自然月默认口径（含跨年）；月份参数校验；收支分列合计（分）；
叶子→一级类目汇总与占比；近 12 月趋势（空月补 0、含部分月截至 today）；
环比（分侧、上月为 0/不存在不可比）；部分月标记与"不做环比/数据截至今日"；
未来月兜底；金额全程整数分不浮点。
测试确定性：全部用例注入固定 today=2026-09-05（2026-08 为最近已完成自然月，2026-09 为部分月）。
"""

from datetime import date

import pytest

from app.models import Category
from app.services.report import (
    build_monthly_report,
    default_month_key,
    month_key,
)
from app.services.transaction import create_transaction

TODAY = date(2026, 9, 5)  # 固定注入：2026-08 已完成，2026-09 为未完成当月


def _leaf(session, leaf_name, top_name):
    top = session.query(Category).filter(
        Category.name == top_name, Category.parent_id.is_(None)
    ).first()
    assert top is not None, f"一级类目缺失: {top_name}"
    leaf = session.query(Category).filter(
        Category.name == leaf_name, Category.parent_id == top.id
    ).first()
    assert leaf is not None, f"叶子类目缺失: {top_name}/{leaf_name}"
    return leaf


def _add(session, amount, tx_type, d, leaf):
    """造一笔 manual 交易（金额单位分）。"""
    return create_transaction(
        session,
        amount=amount,
        tx_type=tx_type,
        tx_date=d,
        classification_method="manual",
        category_id=leaf.id,
    )


def _by_name(items, name):
    hit = [it for it in items if it["name"] == name]
    assert len(hit) == 1, f"应恰有一条一级类目 {name}，实际 {[it['name'] for it in items]}"
    return hit[0]


def _months_12(last_month):
    """以 last_month('YYYY-MM') 为末月的连续 12 个月键序列（升序）。"""
    y, m = int(last_month[:4]), int(last_month[5:])
    out = []
    for _ in range(12):
        out.append(month_key(y, m))
        m -= 1
        if m == 0:
            y, m = y - 1, 12
    return list(reversed(out))


# ---------- 默认月 / 参数校验 ----------

def test_default_month_is_last_completed_month():
    """最近已完成自然月 = 当前自然月的上一月；跨年正确。"""
    assert default_month_key(today=date(2026, 9, 5)) == "2026-08"
    assert default_month_key(today=date(2026, 1, 15)) == "2025-12"
    assert default_month_key(today=date(2025, 12, 31)) == "2025-11"


def test_month_param_validation():
    """月份参数须严格 'YYYY-MM' 两位月；非法抛 ValueError。

    注：空串与 None 语义等价 = 未传参（走默认最近已完成月），不算非法格式。
    """
    for bad in ("2026/08", "2026-13", "2026-00", "2026-8", "2026-1", "abc"):
        with pytest.raises(ValueError):
            build_monthly_report(session=None, month=bad, today=TODAY)


def test_default_month_report_uses_last_completed(session):
    """不传 month 时报告落在最近已完成自然月（2026-08），并统计该月数据。"""
    breakfast = _leaf(session, "三餐", "餐饮")
    _add(session, 1000, "expense", date(2026, 8, 15), breakfast)
    report = build_monthly_report(session, today=TODAY)
    assert report["month"] == "2026-08"
    assert report["is_partial"] is False
    assert report["expense_total"] == 1000


# ---------- 分列合计 / 一级类目汇总 ----------

def test_totals_split_and_category_rollup(session):
    """支出/收入分列合计（分）；叶子金额汇总到一级类目并带占比；本月外交易不计入。"""
    breakfast = _leaf(session, "三餐", "餐饮")
    takeout = _leaf(session, "外卖", "餐饮")
    daily = _leaf(session, "日用品", "购物消费")
    salary = _leaf(session, "工资", "工资薪酬")
    # 2026-08（目标月）
    _add(session, 1200, "expense", date(2026, 8, 3), breakfast)
    _add(session, 800, "expense", date(2026, 8, 20), takeout)
    _add(session, 500, "expense", date(2026, 8, 25), daily)
    _add(session, 500000, "income", date(2026, 8, 10), salary)
    # 2026-07 / 2026-09（非目标月，不应计入）
    _add(session, 9999, "expense", date(2026, 7, 31), breakfast)
    _add(session, 7777, "expense", date(2026, 9, 2), breakfast)

    report = build_monthly_report(session, month="2026-08", today=TODAY)
    assert report["expense_total"] == 2500
    assert report["income_total"] == 500000
    # 叶子 1200+800 汇总到一级"餐饮"，购物消费单独一级。
    expense_cats = report["expense_by_category"]
    assert len(expense_cats) == 2
    dining = _by_name(expense_cats, "餐饮")
    shopping = _by_name(expense_cats, "购物消费")
    assert dining["amount"] == 2000
    assert shopping["amount"] == 500
    assert dining["share_pct"] == pytest.approx(80.0)
    assert shopping["share_pct"] == pytest.approx(20.0)
    # 收入一级汇总独立成树。
    income_cats = report["income_by_category"]
    assert len(income_cats) == 1
    assert income_cats[0]["name"] == "工资薪酬"
    assert income_cats[0]["amount"] == 500000
    assert income_cats[0]["share_pct"] == pytest.approx(100.0)


def test_absent_side_returns_empty_categories(session):
    """某向无交易 → 合计 0 且对应一级汇总为空列表。"""
    breakfast = _leaf(session, "三餐", "餐饮")
    _add(session, 100, "expense", date(2026, 8, 1), breakfast)
    report = build_monthly_report(session, month="2026-08", today=TODAY)
    assert report["expense_total"] == 100
    assert report["income_total"] == 0
    assert report["income_by_category"] == []


# ---------- 趋势 / 环比 ----------

def test_trend_12_months_zero_filled(session):
    """趋势含目标月往前共 12 个自然月；空月记 0；收支分列。"""
    breakfast = _leaf(session, "三餐", "餐饮")
    salary = _leaf(session, "工资", "工资薪酬")
    _add(session, 100, "expense", date(2025, 9, 10), breakfast)  # 窗口首月
    _add(session, 300, "expense", date(2026, 8, 15), breakfast)  # 窗口末月（目标月）
    _add(session, 1000, "income", date(2026, 8, 20), salary)

    report = build_monthly_report(session, month="2026-08", today=TODAY)
    trend = report["trend"]
    assert len(trend) == 12
    assert [t["month"] for t in trend] == _months_12("2026-08")
    assert trend[0] == {"month": "2025-09", "expense": 100, "income": 0}
    assert trend[-1] == {"month": "2026-08", "expense": 300, "income": 1000}
    # 中间空月全部补 0。
    for t in trend[1:-1]:
        assert t["expense"] == 0 and t["income"] == 0


def test_comparison_pct_per_side(session):
    """已完成月环比按支出/收入分侧；上月有数据 → 百分比可比。"""
    breakfast = _leaf(session, "三餐", "餐饮")
    salary = _leaf(session, "工资", "工资薪酬")
    _add(session, 2000, "expense", date(2026, 7, 10), breakfast)
    _add(session, 3000, "expense", date(2026, 8, 10), breakfast)
    _add(session, 100000, "income", date(2026, 7, 5), salary)
    _add(session, 100000, "income", date(2026, 8, 5), salary)

    report = build_monthly_report(session, month="2026-08", today=TODAY)
    comp = report["comparison"]
    assert comp["applicable"] is True and comp["reason"] is None
    assert comp["expense"]["comparable"] is True
    assert comp["expense"]["this"] == 3000 and comp["expense"]["last"] == 2000
    assert comp["expense"]["pct"] == pytest.approx(50.0)
    assert comp["income"]["comparable"] is True
    assert comp["income"]["pct"] == pytest.approx(0.0)


def test_comparison_not_comparable_when_last_zero_or_missing(session):
    """上月合计为 0 / 上月不存在 → 明确不可比（reason 分向给出，不产出百分比）。"""
    breakfast = _leaf(session, "三餐", "餐饮")
    salary = _leaf(session, "工资", "工资薪酬")
    # 场景一：8 月支出 3000；上月（7 月）无支出但有收入 → 支出侧不可比、收入侧可比。
    _add(session, 2000, "income", date(2026, 7, 5), salary)
    _add(session, 3000, "expense", date(2026, 8, 10), breakfast)
    report = build_monthly_report(session, month="2026-08", today=TODAY)
    exp_side = report["comparison"]["expense"]
    assert exp_side["comparable"] is False and exp_side["pct"] is None
    assert "上月无支出数据" in exp_side["reason"]
    assert report["comparison"]["income"]["comparable"] is True
    assert report["comparison"]["income"]["pct"] == pytest.approx(-100.0)

    # 场景二：项目最早月（目标月 2026-05，上月 2026-04 无任何交易）→ 两侧均不可比。
    report2 = build_monthly_report(session, month="2026-05", today=TODAY)
    assert report2["comparison"]["applicable"] is True
    assert report2["comparison"]["expense"]["comparable"] is False
    assert report2["comparison"]["income"]["comparable"] is False
    assert "上月无支出数据" in report2["comparison"]["expense"]["reason"]
    assert "上月无收入数据" in report2["comparison"]["income"]["reason"]


# ---------- 部分月 / 未来月 ----------

def test_partial_month_flag_no_comparison_cap_to_today(session):
    """显式查看未完成当月：标部分月(as_of=today)、统计上界截到 today、不做环比。"""
    breakfast = _leaf(session, "三餐", "餐饮")
    salary = _leaf(session, "工资", "工资薪酬")
    _add(session, 500, "expense", date(2026, 9, 1), breakfast)   # today 前 → 计入
    _add(session, 200, "income", date(2026, 9, 3), salary)       # today 前 → 计入
    _add(session, 999, "expense", date(2026, 9, 10), breakfast)  # today 后 → 排除（数据截至今日）

    report = build_monthly_report(session, month="2026-09", today=TODAY)
    assert report["month"] == "2026-09"
    assert report["is_partial"] is True
    assert report["as_of"] == "2026-09-05"
    assert report["expense_total"] == 500  # 9/10 的 999 不入账
    assert report["income_total"] == 200
    comp = report["comparison"]
    assert comp["applicable"] is False
    assert "部分月" in comp["reason"]
    assert comp["expense"]["comparable"] is False and comp["expense"]["pct"] is None
    assert comp["income"]["comparable"] is False and comp["income"]["pct"] is None
    # 趋势末月（2026-09）同样只截至 today。
    assert report["trend"][-1]["month"] == "2026-09"
    assert report["trend"][-1]["expense"] == 500


def test_partial_month_default_not_used(session):
    """未完成当月不会被默认选中（默认永远是最近已完成月）。"""
    breakfast = _leaf(session, "三餐", "餐饮")
    _add(session, 500, "expense", date(2026, 9, 1), breakfast)
    report = build_monthly_report(session, today=TODAY)
    assert report["month"] == "2026-08"  # 默认非 2026-09
    assert report["expense_total"] == 0  # 8 月无数据


def test_future_month_no_data_no_comparison(session):
    """未来月兜底：无数据、is_partial=False、不做环比（reason 说明尚未开始）。"""
    breakfast = _leaf(session, "三餐", "餐饮")
    _add(session, 100, "expense", date(2026, 8, 1), breakfast)
    report = build_monthly_report(session, month="2026-12", today=TODAY)
    assert report["is_partial"] is False
    assert report["expense_total"] == 0
    assert report["income_total"] == 0
    comp = report["comparison"]
    assert comp["applicable"] is False
    assert "尚未开始" in comp["reason"]


# ---------- 整数分不浮点 ----------

def test_amounts_are_integer_cents(session):
    """金额全程整数（分），不出现浮点换算误差。"""
    breakfast = _leaf(session, "三餐", "餐饮")
    _add(session, 12345, "expense", date(2026, 8, 1), breakfast)
    _add(session, 555, "expense", date(2026, 8, 2), breakfast)
    report = build_monthly_report(session, month="2026-08", today=TODAY)
    assert report["expense_total"] == 12900
    assert isinstance(report["expense_total"], int)
    assert isinstance(report["trend"][-1]["expense"], int)
    assert report["comparison"]["expense"]["this"] == 12900

"""Stage 4.2 月度异常提醒服务自测（判卷注入前，规划稿 v0.2 口径，冻结）。

覆盖：触发（当月合计 > N×前3月月均）；精确阈值不触发（严格大于）；N 参数化（含非法 N）；
历史不足 3 个完整自然月 → 不评估；基线均值为 0 → 不触发并提示；当月为 0 → 不报；
部分月/未来月 → 不评估；无交易数据 → 不评估；收入不参与；金额整数分。
测试确定性：固定注入 today=2026-09-05（默认目标月 = 最近已完成自然月 2026-08，与报告同月）。
基线月 = 2026-05/06/07；账本最早交易须 ≤ 2026-05-01 所在月才视为历史充分。
"""

from datetime import date

import pytest

from app.models import Category
from app.services.report import alert_monthly_categories
from app.services.transaction import create_transaction

TODAY = date(2026, 9, 5)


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


def _add(session, amount, d, leaf, tx_type="expense"):
    """造一笔 manual 交易（金额单位分）。"""
    return create_transaction(
        session,
        amount=amount,
        tx_type=tx_type,
        tx_date=d,
        classification_method="manual",
        category_id=leaf.id,
    )


def _alert_by_name(alerts, name):
    hit = [a for a in alerts if a["category_name"] == name]
    return hit[0] if hit else None


# ---------- 触发 / 阈值边界 / N 参数 ----------

def test_trigger_above_n_times_avg(session):
    """支出一级类目当月合计 > 2×前3月月均 → 提醒（含月均/倍数输出）；低于阈值不提醒。"""
    breakfast = _leaf(session, "三餐", "餐饮")
    daily = _leaf(session, "日用品", "购物消费")
    # 餐饮：基线月各 10000 分（月均 10000），8 月 25000 → 2.5 倍，触发。
    for d in (date(2026, 5, 3), date(2026, 6, 3), date(2026, 7, 3)):
        _add(session, 10000, d, breakfast)
    _add(session, 25000, date(2026, 8, 10), breakfast)
    # 购物消费：基线月均 5000，8 月 9000（< 10000 阈值）→ 不触发。
    for d in (date(2026, 5, 5), date(2026, 6, 5), date(2026, 7, 5)):
        _add(session, 5000, d, daily)
    _add(session, 9000, date(2026, 8, 15), daily)

    result = alert_monthly_categories(session, today=TODAY)
    assert result["month"] == "2026-08"  # 默认目标月与报告同月
    assert result["evaluated"] is True and result["reason"] is None
    assert result["threshold_n"] == 2.0
    assert len(result["alerts"]) == 1
    alert = _alert_by_name(result["alerts"], "餐饮")
    assert alert["month_total"] == 25000
    assert alert["baseline_avg"] == pytest.approx(10000.0)
    assert alert["ratio"] == pytest.approx(2.5)
    assert alert["n"] == 2.0
    assert _alert_by_name(result["alerts"], "购物消费") is None
    assert result["notes"] == []


def test_strict_greater_than_threshold(session):
    """恰好等于 N×均值 → 不触发（严格大于）；多 1 分 → 触发。"""
    breakfast = _leaf(session, "三餐", "餐饮")
    for d in (date(2026, 5, 1), date(2026, 6, 1), date(2026, 7, 1)):
        _add(session, 10000, d, breakfast)  # 月均 10000，2×阈值 = 20000
    _add(session, 20000, date(2026, 8, 10), breakfast)  # 恰等于阈值
    result = alert_monthly_categories(session, today=TODAY)
    assert result["alerts"] == []
    # 再多 1 分：20001×3 > 2×30000 → 触发。
    _add(session, 1, date(2026, 8, 11), breakfast)
    result2 = alert_monthly_categories(session, today=TODAY)
    assert len(result2["alerts"]) == 1
    assert result2["alerts"][0]["month_total"] == 20001
    assert result2["alerts"][0]["ratio"] == pytest.approx(2.0)


def test_n_parameter_changes_threshold(session):
    """N 参数化：同一数据随 N 变化触发与否；非法 N 抛 ValueError。"""
    breakfast = _leaf(session, "三餐", "餐饮")
    for d in (date(2026, 5, 1), date(2026, 6, 1), date(2026, 7, 1)):
        _add(session, 10000, d, breakfast)  # 月均 10000
    _add(session, 25000, date(2026, 8, 10), breakfast)
    assert alert_monthly_categories(session, today=TODAY, n=2)["alerts"]
    assert alert_monthly_categories(session, today=TODAY, n=3)["alerts"] == []  # 阈值 30000
    assert alert_monthly_categories(session, today=TODAY, n=1.5)["alerts"]  # 阈值 15000
    for bad_n in (0, -1, "a"):
        with pytest.raises(ValueError):
            alert_monthly_categories(session, today=TODAY, n=bad_n)


# ---------- 历史不足 / 基线为 0 / 当月为 0 ----------

def test_insufficient_history_not_evaluated(session):
    """账本最早交易晚于基线首月（不足 3 个完整自然月）→ 不评估。"""
    breakfast = _leaf(session, "三餐", "餐饮")
    # 账本从 2026-06 才开始：目标月 2026-08 往前只有 06/07 两个完整历史月。
    _add(session, 100, date(2026, 6, 3), breakfast)
    _add(session, 100, date(2026, 7, 3), breakfast)
    _add(session, 300, date(2026, 8, 10), breakfast)
    result = alert_monthly_categories(session, today=TODAY)
    assert result["evaluated"] is False
    assert "历史不足" in result["reason"]
    assert result["alerts"] == [] and result["notes"] == []


def test_history_just_enough_still_evaluates(session):
    """账本最早交易恰在基线首月（2026-05）→ 历史充分，正常评估。"""
    breakfast = _leaf(session, "三餐", "餐饮")
    _add(session, 10000, date(2026, 5, 2), breakfast)
    _add(session, 10000, date(2026, 6, 2), breakfast)
    _add(session, 10000, date(2026, 7, 2), breakfast)
    _add(session, 25000, date(2026, 8, 2), breakfast)
    result = alert_monthly_categories(session, today=TODAY)
    assert result["evaluated"] is True
    assert len(result["alerts"]) == 1


def test_zero_baseline_not_triggered_with_note(session):
    """基线均值为 0（该类近 3 月无支出）但当月有支出 → 不触发，notes 提示。"""
    breakfast = _leaf(session, "三餐", "餐饮")
    medical = _leaf(session, "医疗", "医疗健康")
    # 历史充分：餐饮提供账本起点 2026-05。
    for d in (date(2026, 5, 1), date(2026, 6, 1), date(2026, 7, 1)):
        _add(session, 10000, d, breakfast)
    _add(session, 25000, date(2026, 8, 10), breakfast)  # 餐饮触发
    _add(session, 5000, date(2026, 8, 20), medical)     # 医疗：前 3 月无支出
    result = alert_monthly_categories(session, today=TODAY)
    assert len(result["alerts"]) == 1
    assert _alert_by_name(result["alerts"], "餐饮") is not None
    assert len(result["notes"]) == 1
    note = result["notes"][0]
    assert note["category_name"] == "医疗健康"
    assert "近 3 月无支出" in note["reason"]


def test_zero_month_total_not_reported(session):
    """当月合计为 0 → 不报（既不出现在 alerts 也不进 notes）。"""
    breakfast = _leaf(session, "三餐", "餐饮")
    taxi = _leaf(session, "打车", "交通出行")
    for d in (date(2026, 5, 1), date(2026, 6, 1), date(2026, 7, 1)):
        _add(session, 10000, d, breakfast)  # 餐饮：有基线但 8 月无支出
        _add(session, 2000, d, taxi)        # 交通：月均 2000，阈值 4000
    _add(session, 5000, date(2026, 8, 15), taxi)  # 交通 8 月 5000 > 4000 → 触发
    result = alert_monthly_categories(session, today=TODAY)
    assert len(result["alerts"]) == 1
    assert _alert_by_name(result["alerts"], "交通出行") is not None
    assert _alert_by_name(result["alerts"], "餐饮") is None  # 当月 0 → 不报
    assert result["notes"] == []


# ---------- 部分月 / 未来月 / 无数据 / 收入不参与 ----------

def test_partial_and_future_month_not_evaluated(session):
    """未完成当月（部分月）与未来月 → 不评估（reason 说明，不做提醒）。"""
    breakfast = _leaf(session, "三餐", "餐饮")
    for d in (date(2026, 5, 1), date(2026, 6, 1), date(2026, 7, 1)):
        _add(session, 10000, d, breakfast)
    partial = alert_monthly_categories(session, month="2026-09", today=TODAY)
    assert partial["evaluated"] is False and partial["is_partial"] is True
    assert "部分月" in partial["reason"]
    assert partial["alerts"] == []
    future = alert_monthly_categories(session, month="2026-12", today=TODAY)
    assert future["evaluated"] is False
    assert "尚未开始" in future["reason"]
    assert future["alerts"] == []


def test_no_transactions_not_evaluated(session):
    """账本无任何交易 → 不评估。"""
    result = alert_monthly_categories(session, today=TODAY)
    assert result["evaluated"] is False
    assert "无交易数据" in result["reason"]


def test_income_never_triggers(session):
    """只检查支出一级类目：收入再多也不产生提醒。"""
    salary = _leaf(session, "工资", "工资薪酬")
    for d in (date(2026, 5, 1), date(2026, 6, 1), date(2026, 7, 1), date(2026, 8, 1)):
        _add(session, 500000, d, salary, tx_type="income")  # 每月 5000 元收入
    result = alert_monthly_categories(session, today=TODAY)
    # 收入树不参与评估：账本最早交易 2026-05 提供历史，但无支出 → 无 alerts/notes。
    assert result["evaluated"] is True
    assert result["alerts"] == [] and result["notes"] == []


def test_quiet_month_after_real_history(session):
    """历史充分但目标月完全无支出 → 评估进行、无提醒（当月 0 全局不报）。"""
    breakfast = _leaf(session, "三餐", "餐饮")
    for d in (date(2026, 5, 1), date(2026, 6, 1), date(2026, 7, 1)):
        _add(session, 10000, d, breakfast)
    result = alert_monthly_categories(session, today=TODAY)
    assert result["evaluated"] is True
    assert result["alerts"] == [] and result["notes"] == []


# ---------- 确定性 / 整数分 ----------

def test_amounts_integer_cents_no_float_drift(session):
    """金额整数分、触发判定无浮点除法误差；输出月均为 round 衍生值。"""
    breakfast = _leaf(session, "三餐", "餐饮")
    _add(session, 11111, date(2026, 5, 1), breakfast)
    _add(session, 11111, date(2026, 6, 1), breakfast)
    _add(session, 11111, date(2026, 7, 1), breakfast)
    _add(session, 33334, date(2026, 8, 1), breakfast)
    result = alert_monthly_categories(session, today=TODAY)
    # 月均 11111.0；阈值 22222 → 33334×3 > 2×33333 → 触发。
    assert len(result["alerts"]) == 1
    alert = result["alerts"][0]
    assert isinstance(alert["month_total"], int)
    assert alert["month_total"] == 33334
    assert alert["baseline_avg"] == pytest.approx(11111.0)
    assert alert["ratio"] == pytest.approx(3.0)

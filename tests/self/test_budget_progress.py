"""Stage 5.2 预算进度服务自测（判卷注入前，STAGE5-PLAN v0.3 冻结口径）。

覆盖：总预算进度；分类预算（含其全部二级叶子）；总与分类并存；仅分类；无预算（不计算不预警）；
当月无支出；预算刚好用完（严格大于 → 不超支）；超支（剩余为负、使用率 >100）；部分月窗口
（未来日期/上月不入账）；类目汇总口径；收入不参与；删除类目后的 orphan 不参与计算；
预算 >0 既有设置规则保持。
测试确定性：固定注入 today=2026-09-05，窗口 2026-09-01..2026-09-05；金额一律整数分。
"""

from datetime import date

import pytest

from app.models import Budget, Category
from app.services.budget import budget_progress, get_budgets, set_budget
from app.services.transaction import create_transaction

TODAY = date(2026, 9, 5)


def _top(session, name, kind="expense"):
    top = session.query(Category).filter(
        Category.name == name, Category.parent_id.is_(None), Category.kind == kind
    ).first()
    assert top is not None, f"一级类目缺失: {name}"
    return top


def _leaf(session, leaf_name, top_name, kind="expense"):
    top = _top(session, top_name, kind=kind)
    leaf = session.query(Category).filter(
        Category.name == leaf_name, Category.parent_id == top.id
    ).first()
    assert leaf is not None, f"叶子类目缺失: {top_name}/{leaf_name}"
    return leaf


def _add(session, amount, d, leaf, tx_type="expense"):
    return create_transaction(
        session, amount=amount, tx_type=tx_type, tx_date=d,
        classification_method="manual", category_id=leaf.id,
    )


def _seed_month(session):
    """当月（2026-09）支出：餐饮 400（三餐300+外卖100）、交通 600；另有未来/上月/收入干扰项。"""
    meal = _leaf(session, "三餐", "餐饮")
    takeout = _leaf(session, "外卖", "餐饮")
    taxi = _leaf(session, "打车", "交通出行")
    salary = _leaf(session, "工资", "工资薪酬", kind="income")
    _add(session, 300, date(2026, 9, 1), meal)
    _add(session, 100, date(2026, 9, 3), takeout)
    _add(session, 600, date(2026, 9, 4), taxi)
    _add(session, 9999, date(2026, 9, 10), meal)          # today 之后 → 不入窗口
    _add(session, 5000, date(2026, 8, 31), meal)          # 上月 → 不入窗口
    _add(session, 500000, date(2026, 9, 2), salary, tx_type="income")  # 收入不参与
    return meal, takeout, taxi


def _by_name(items, name):
    hit = [i for i in items if i["category_name"] == name]
    assert len(hit) == 1, f"应恰有一条分类预算 {name}"
    return hit[0]


# ---------- 总预算 ----------

def test_total_budget_progress(session):
    _seed_month(session)
    set_budget(session, "total", 100000)  # 1000 元
    p = budget_progress(session, today=TODAY)
    assert p["month"] == "2026-09" and p["as_of"] == "2026-09-05"
    t = p["total"]
    assert t["budget_cents"] == 100000
    assert t["spent_cents"] == 1000            # 300+100+600；未来/上月/收入均不计
    assert t["remaining_cents"] == 99000
    assert t["usage_pct"] == pytest.approx(1.0)
    assert t["over"] is False and t["level"] == "normal"
    assert p["categories"] == [] and p["orphans"] == []


# ---------- 分类预算（含二级叶子） ----------

def test_category_budget_includes_all_leaves(session):
    _seed_month(session)
    set_budget(session, "category", 500, category_id=_top(session, "餐饮").id)
    p = budget_progress(session, today=TODAY)
    assert p["total"] is None
    c = _by_name(p["categories"], "餐饮")
    assert c["spent_cents"] == 400             # 三餐 300 + 外卖 100
    assert c["remaining_cents"] == 100
    assert c["usage_pct"] == pytest.approx(80.0)
    assert c["over"] is False and c["level"] == "near"   # 使用率 ≥80% 未超支


def test_total_and_category_are_independent(session):
    """并存：total 含全部支出（含未设预算类目），分类只含自身；互不约束。"""
    _seed_month(session)
    set_budget(session, "total", 100000)
    set_budget(session, "category", 500, category_id=_top(session, "餐饮").id)
    set_budget(session, "category", 500, category_id=_top(session, "交通出行").id)
    p = budget_progress(session, today=TODAY)
    assert p["total"]["spent_cents"] == 1000    # 全部支出
    assert _by_name(p["categories"], "餐饮")["spent_cents"] == 400
    assert _by_name(p["categories"], "交通出行")["spent_cents"] == 600
    assert len(p["categories"]) == 2


def test_only_category_budget_no_total(session):
    _seed_month(session)
    set_budget(session, "category", 10000, category_id=_top(session, "交通出行").id)
    p = budget_progress(session, today=TODAY)
    assert p["total"] is None                  # 未设置 → 不计算
    assert len(p["categories"]) == 1
    assert p["categories"][0]["category_name"] == "交通出行"


# ---------- 无预算 / 无支出 ----------

def test_no_budget_no_progress_no_alert(session):
    _seed_month(session)
    p = budget_progress(session, today=TODAY)
    assert p["total"] is None
    assert p["categories"] == [] and p["orphans"] == []


def test_budget_with_no_spending_this_month(session):
    """当月无支出：已支出 0、剩余=预算、使用率 0%、不超支。"""
    set_budget(session, "total", 50000)
    p = budget_progress(session, today=TODAY)
    t = p["total"]
    assert t["spent_cents"] == 0
    assert t["remaining_cents"] == 50000
    assert t["usage_pct"] == pytest.approx(0.0)
    assert t["over"] is False and t["level"] == "normal"


# ---------- 刚好用完 / 超支（严格大于） ----------

def test_budget_exactly_used_is_not_over(session):
    """已支出 == 预算 → 不超支（严格大于），剩余 0，使用率 100%。"""
    _seed_month(session)
    set_budget(session, "category", 400, category_id=_top(session, "餐饮").id)
    c = _by_name(budget_progress(session, today=TODAY)["categories"], "餐饮")
    assert c["spent_cents"] == 400 and c["budget_cents"] == 400
    assert c["over"] is False
    assert c["remaining_cents"] == 0
    assert c["usage_pct"] == pytest.approx(100.0)
    assert c["level"] == "near"                # 未超支 → 不判 over


def test_over_budget_flags_over_and_negative_remaining(session):
    """已支出 > 预算 → over=True、剩余为负、使用率 >100%。"""
    _seed_month(session)
    set_budget(session, "category", 500, category_id=_top(session, "交通出行").id)
    c = _by_name(budget_progress(session, today=TODAY)["categories"], "交通出行")
    assert c["spent_cents"] == 600 and c["budget_cents"] == 500
    assert c["over"] is True and c["level"] == "over"
    assert c["remaining_cents"] == -100
    assert c["usage_pct"] == pytest.approx(120.0)


def test_over_by_one_cent(session):
    """超出 1 分即超支（严格大于）。"""
    taxi = _leaf(session, "打车", "交通出行")
    _add(session, 101, date(2026, 9, 2), taxi)
    set_budget(session, "category", 100, category_id=_top(session, "交通出行").id)
    c = _by_name(budget_progress(session, today=TODAY)["categories"], "交通出行")
    assert c["over"] is True and c["remaining_cents"] == -1


# ---------- 部分月 / 未来日期边界 ----------

def test_partial_month_window_excludes_future_and_previous_month(session):
    """窗口 = 当月 1 日..today：today 之后的日期与上月数据都不入账。"""
    _seed_month(session)
    set_budget(session, "total", 100000)
    t = budget_progress(session, today=TODAY)["total"]
    assert t["spent_cents"] == 1000            # 不含 9/10 的 9999 与 8/31 的 5000

    # today 移到 9/10 → 该笔未来支出进入窗口（口径随 today 一致变化）
    t2 = budget_progress(session, today=date(2026, 9, 10))["total"]
    assert t2["spent_cents"] == 1000 + 9999    # 10999 分，仍低于预算
    assert t2["budget_cents"] == 100000
    assert t2["over"] is False


def test_progress_uses_only_current_month(session):
    """上月与下月支出均不影响当月进度。"""
    meal = _leaf(session, "三餐", "餐饮")
    _add(session, 12345, date(2026, 8, 15), meal)
    _add(session, 54321, date(2026, 10, 1), meal)
    set_budget(session, "total", 100000)
    assert budget_progress(session, today=TODAY)["total"]["spent_cents"] == 0


# ---------- 类目汇总 / 收入不参与 ----------

def test_income_excluded_from_spent(session):
    """收入行不计入已支出（无论总预算还是分类预算）。"""
    salary = _leaf(session, "工资", "工资薪酬", kind="income")
    _add(session, 888888, date(2026, 9, 2), salary, tx_type="income")
    set_budget(session, "total", 100000)
    assert budget_progress(session, today=TODAY)["total"]["spent_cents"] == 0


def test_total_counts_categories_without_budget(session):
    """总预算统计全部支出，包括未设置分类预算的一级类目。"""
    meal = _leaf(session, "三餐", "餐饮")
    daily = _leaf(session, "日用品", "购物消费")
    _add(session, 700, date(2026, 9, 1), meal)
    _add(session, 300, date(2026, 9, 2), daily)
    set_budget(session, "total", 10000)
    set_budget(session, "category", 1000, category_id=_top(session, "餐饮").id)
    p = budget_progress(session, today=TODAY)
    assert p["total"]["spent_cents"] == 1000            # 700 + 300
    assert _by_name(p["categories"], "餐饮")["spent_cents"] == 700
    assert len(p["categories"]) == 1                    # 购物消费未设预算 → 不出现


# ---------- orphan 不参与 ----------

def test_orphan_budget_not_calculated(session):
    """类目删除后的悬空预算：保留在 orphans、不参与正常分类预算计算。"""
    _seed_month(session)
    set_budget(session, "total", 100000)
    set_budget(session, "category", 500, category_id=_top(session, "医疗健康").id)
    set_budget(session, "category", 500, category_id=_top(session, "餐饮").id)

    session.delete(_top(session, "医疗健康"))   # 模拟类目被删除（DB 层 SET NULL）
    session.commit()
    session.expire_all()

    p = budget_progress(session, today=TODAY)
    assert len(p["categories"]) == 1
    assert p["categories"][0]["category_name"] == "餐饮"
    assert len(p["orphans"]) == 1
    orphan = p["orphans"][0]
    assert orphan["category_deleted"] is True
    assert orphan["budget_cents"] == 500
    assert "spent_cents" not in orphan          # 悬空不计算进度
    # 总预算仍按全部支出正常计算
    assert p["total"]["spent_cents"] == 1000


# ---------- 既有设置规则保持 ----------

def test_budget_positive_rule_unchanged(session):
    """5.1 既有规则保持：预算必须 > 0；未设置预算不因进度计算被创建。"""
    with pytest.raises(ValueError):
        set_budget(session, "total", 0)
    budget_progress(session, today=TODAY)
    assert get_budgets(session) == {"total": None, "categories": [], "orphans": []}
    assert session.query(Budget).count() == 0

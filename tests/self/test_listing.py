"""任务 1.2 流水服务自测（判卷注入前）。

覆盖：分页列表（每页 20）、日期闭区间筛选（含首尾边界）、类目/类型筛选、
编辑默认不重分类、编辑明确"自动分类"才重跑、手动改类目置 manual、auto 未命中保留原分类、
删除后不可见。
"""

from datetime import date

import pytest

from app.models import Category
from app.services.transaction import (
    create_transaction,
    delete_transaction,
    get_transaction,
    list_transactions,
    update_transaction,
)


def _leaf(session, name, parent_name):
    top = session.query(Category).filter(
        Category.name == parent_name, Category.parent_id.is_(None)
    ).first()
    return session.query(Category).filter(
        Category.name == name, Category.parent_id == top.id
    ).first()


def _manual_tx(session, amount, tx_type, tx_date, remark=None, category_id=None, pay_method="其他"):
    return create_transaction(
        session, amount=amount, tx_type=tx_type, tx_date=tx_date, remark=remark,
        pay_method=pay_method, classification_method="manual", category_id=category_id,
    )


def test_list_all_newest_first(session):
    """无筛选返回全部，按日期倒序（新→旧）。"""
    breakfast = _leaf(session, "三餐", "餐饮")
    for d in (date(2026, 1, 1), date(2026, 1, 3), date(2026, 1, 2)):
        _manual_tx(session, 100, "expense", d, category_id=breakfast.id)
    items, total, page, pages = list_transactions(session)
    assert total == 3
    dates = [t.tx_date for t in items]
    assert dates == [date(2026, 1, 3), date(2026, 1, 2), date(2026, 1, 1)]


def test_list_closed_interval_includes_edges(session):
    """日期范围闭区间：start 与 end 当日都包含，区间外排除。"""
    breakfast = _leaf(session, "三餐", "餐饮")
    for d in (date(2026, 1, 1), date(2026, 1, 2), date(2026, 1, 5), date(2026, 1, 8)):
        _manual_tx(session, 100, "expense", d, category_id=breakfast.id)
    items, total, _, _ = list_transactions(session, start=date(2026, 1, 2), end=date(2026, 1, 5))
    assert total == 2  # 边界 1-02 与 1-05 都包含；1-01 / 1-08 排除
    assert {t.tx_date for t in items} == {date(2026, 1, 2), date(2026, 1, 5)}


def test_list_category_filter(session):
    """按叶子类目筛选。"""
    breakfast = _leaf(session, "三餐", "餐饮")
    takeout = _leaf(session, "外卖", "餐饮")
    _manual_tx(session, 100, "expense", date(2026, 1, 1), category_id=breakfast.id)
    _manual_tx(session, 200, "expense", date(2026, 1, 1), category_id=takeout.id)
    items, total, _, _ = list_transactions(session, category_id=takeout.id)
    assert total == 1
    assert items[0].category_id == takeout.id


def test_list_tx_type_filter(session):
    """按收支类型筛选。"""
    breakfast = _leaf(session, "三餐", "餐饮")
    salary = _leaf(session, "工资", "工资薪酬")
    _manual_tx(session, 100, "expense", date(2026, 1, 1), category_id=breakfast.id)
    _manual_tx(session, 1000, "income", date(2026, 1, 1), category_id=salary.id)
    _, total_income, _, _ = list_transactions(session, tx_type="income")
    assert total_income == 1
    _, total_all, _, _ = list_transactions(session)
    assert total_all == 2


def test_list_page_size_20(session):
    """固定每页 20 条：25 笔 → 第 1 页 20 条、第 2 页 5 条。"""
    breakfast = _leaf(session, "三餐", "餐饮")
    for i in range(25):
        _manual_tx(session, 100 + i, "expense", date(2026, 1, 1), remark=f"b{i}", category_id=breakfast.id)
    items1, total, page, pages = list_transactions(session, page=1)
    assert len(items1) == 20 and total == 25 and pages == 2 and page == 1
    items2, _, page2, _ = list_transactions(session, page=2)
    assert len(items2) == 5 and page2 == 2


def test_edit_remark_keeps_category_and_source(session):
    """编辑默认不重新分类：仅改备注，category_id 与 classification_source 保持原样。"""
    breakfast = _leaf(session, "三餐", "餐饮")
    tx = _manual_tx(session, 1200, "expense", date(2026, 1, 1), remark="早餐店", category_id=breakfast.id)
    updated = update_transaction(
        session, tx.id, amount=tx.amount, tx_date=tx.tx_date,
        remark="美团外卖（只改备注）",  # 备注含命中词也不得重分类
        classification_method="manual",
    )
    assert updated.category_id == breakfast.id
    assert updated.classification_source == "manual"
    assert updated.remark == "美团外卖（只改备注）"


def test_edit_auto_reclassifies(session):
    """编辑中明确选择"自动分类"才重跑规则并更新两字段。"""
    breakfast = _leaf(session, "三餐", "餐饮")
    takeout = _leaf(session, "外卖", "餐饮")
    tx = _manual_tx(session, 3000, "expense", date(2026, 1, 1), remark="原备注", category_id=breakfast.id)
    updated = update_transaction(
        session, tx.id, amount=tx.amount, tx_date=tx.tx_date,
        remark="美团外卖", classification_method="auto",
    )
    assert updated.category_id == takeout.id
    assert updated.classification_source == "builtin_rule"


def test_edit_manual_change_category_sets_manual(session):
    """手动改类目 = 用户决定：类目更新且来源记 manual（覆盖原自动来源）。"""
    breakfast = _leaf(session, "三餐", "餐饮")
    takeout = _leaf(session, "外卖", "餐饮")
    # 先走自动分类入库（美团外卖 → 外卖，builtin_rule）
    tx = create_transaction(
        session, amount=3000, tx_type="expense", tx_date=date(2026, 1, 1),
        remark="美团外卖", classification_method="auto",
    )
    assert tx.category_id == takeout.id and tx.classification_source == "builtin_rule"
    updated = update_transaction(
        session, tx.id, amount=tx.amount, tx_date=tx.tx_date,
        remark="美团外卖", category_id=breakfast.id, classification_method="manual",
    )
    assert updated.category_id == breakfast.id
    assert updated.classification_source == "manual"


def test_edit_auto_unclassified_keeps_original(session):
    """编辑选自动但未命中：保留原类目与来源，不静默改变。"""
    breakfast = _leaf(session, "三餐", "餐饮")
    tx = _manual_tx(session, 1200, "expense", date(2026, 1, 1), remark="原备注", category_id=breakfast.id)
    updated = update_transaction(
        session, tx.id, amount=tx.amount, tx_date=tx.tx_date,
        remark="某个未知商户xyz", classification_method="auto",
    )
    assert updated.category_id == breakfast.id
    assert updated.classification_source == "manual"


def test_delete_removes_and_invisible(session):
    """删除后不可见：列表不含、按 id 取不到。"""
    breakfast = _leaf(session, "三餐", "餐饮")
    tx = _manual_tx(session, 1200, "expense", date(2026, 1, 1), category_id=breakfast.id)
    assert delete_transaction(session, tx.id) is True
    assert get_transaction(session, tx.id) is None
    _, total, _, _ = list_transactions(session)
    assert total == 0


def test_delete_missing_returns_false(session):
    """删除不存在的交易返回 False。"""
    assert delete_transaction(session, "不存在id") is False


def test_update_missing_raises(session):
    """编辑不存在的交易应报错。"""
    with pytest.raises(ValueError):
        update_transaction(session, "不存在id", amount=100, tx_date=date(2026, 1, 1))

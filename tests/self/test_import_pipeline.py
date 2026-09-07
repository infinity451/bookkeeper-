"""阶段 2 · 任务 2.3/2.4/2.5 导入链路自测：预览、去重、导入即分类（可回滚）。

去重口径（封死）：金额(分)+日期完全一致，且备注归一化后相同或互为子串 → 判重跳过。
导入分类：支出走规则（未命中落兜底"其他"并标 unclassified）；收入默认"收入·其他"(manual)。
批量入库单事务，失败整批回滚。
"""

from datetime import date

import pytest

from app.models import Category, Transaction
from app.services.importing import (
    build_preview,
    import_records,
    mark_duplicates,
)
from app.services.transaction import create_transaction


def _leaf(session, name, parent_name):
    top = session.query(Category).filter(
        Category.name == parent_name, Category.parent_id.is_(None)
    ).first()
    return session.query(Category).filter(
        Category.name == name, Category.parent_id == top.id
    ).first()


def _rec(date_, amount, remark, tx_type="expense"):
    return {"tx_date": date_, "amount_cents": amount,
            "tx_type": tx_type, "remark": remark, "source": "test"}


# ---- 去重（2.4）----

def test_duplicate_same_remark_normalized(session):
    """与库中交易 金额+日期一致、备注归一化后相同 → 判重。"""
    takeout = _leaf(session, "外卖", "餐饮")
    create_transaction(session, amount=3000, tx_type="expense", tx_date=date(2026, 3, 1),
                       remark="美团外卖 午餐", classification_method="manual", category_id=takeout.id)
    flags = mark_duplicates(session, [_rec(date(2026, 3, 1), 3000, "美团外卖 午餐")])
    assert flags == [True]


def test_duplicate_substring_remark(session):
    """备注互为子串（一长一短）→ 判重。"""
    takeout = _leaf(session, "外卖", "餐饮")
    create_transaction(session, amount=3000, tx_type="expense", tx_date=date(2026, 3, 1),
                       remark="美团外卖", classification_method="manual", category_id=takeout.id)
    flags = mark_duplicates(session, [_rec(date(2026, 3, 1), 3000, "美团外卖 午餐订单")])
    assert flags == [True]


def test_not_duplicate_different_amount_or_date(session):
    """金额或日期不同 → 不判重。"""
    takeout = _leaf(session, "外卖", "餐饮")
    create_transaction(session, amount=3000, tx_type="expense", tx_date=date(2026, 3, 1),
                       remark="美团外卖", classification_method="manual", category_id=takeout.id)
    assert mark_duplicates(session, [_rec(date(2026, 3, 1), 3100, "美团外卖")]) == [False]
    assert mark_duplicates(session, [_rec(date(2026, 3, 2), 3000, "美团外卖")]) == [False]


def test_inner_duplicate_second_marked(session):
    """本次记录内部重复：后出现者判重，首条保留。"""
    flags = mark_duplicates(session, [
        _rec(date(2026, 3, 1), 1000, "同一笔"),
        _rec(date(2026, 3, 1), 1000, "同一笔"),
        _rec(date(2026, 3, 1), 1000, "另一笔"),
    ])
    assert flags == [False, True, False]


def test_empty_remark_never_duplicate(session):
    """备注为空不做子串判重（空串是任意串子串，宁可不判重）。"""
    flags = mark_duplicates(session, [
        _rec(date(2026, 3, 1), 1000, ""),
        _rec(date(2026, 3, 1), 1000, ""),
    ])
    assert flags == [False, False]


def test_same_remark_different_amount_not_duplicate(session):
    """同备注但金额或日期不同 → 不判重（去重必须先满足金额+日期一致）。"""
    flags = mark_duplicates(session, [
        _rec(date(2026, 3, 1), 1000, "收钱码收款"),
        _rec(date(2026, 3, 1), 2000, "收钱码收款"),   # 金额不同
        _rec(date(2026, 3, 2), 1000, "收钱码收款"),   # 日期不同
        _rec(date(2026, 3, 1), 1000, "收钱码收款"),   # 真正重复
    ])
    assert flags == [False, False, False, True]


# ---- 预览（2.3）----

def test_preview_summary(session):
    pv = build_preview(session, [
        _rec(date(2026, 3, 1), 1000, "a"),
        _rec(date(2026, 3, 1), 1000, "a"),   # 内部重复
        _rec(date(2026, 3, 2), 200000, "b", tx_type="income"),
        _rec(date(2026, 3, 3), 500, "c"),
    ])
    assert pv["total"] == 4
    assert pv["expense_n"] == 3 and pv["income_n"] == 1
    # 收支分列且不含重复行金额；重复行金额单列
    assert pv["expense_sum_cents"] == 1500   # 1000(首条) + 500，重复的 1000 不计入
    assert pv["income_sum_cents"] == 200000
    assert pv["duplicate_n"] == 1
    assert pv["duplicate_sum_cents"] == 1000


# ---- 导入即分类（2.5）----

def test_import_expense_hit_builtin(session):
    """支出命中内置规则：类目与 source 正确。"""
    takeout = _leaf(session, "外卖", "餐饮")
    result = import_records(session, [_rec(date(2026, 3, 1), 3000, "美团外卖")])
    assert result["imported"] == 1
    tx = session.query(Transaction).one()
    assert tx.category_id == takeout.id
    assert tx.classification_source == "builtin_rule"


def test_import_expense_unclassified_fallback(session):
    """支出未命中：落兜底"其他·其他"并标 unclassified（不静默猜类目）。"""
    fallback = _leaf(session, "其他", "其他")
    import_records(session, [_rec(date(2026, 3, 1), 1000, "某不知名小店xyz")])
    tx = session.query(Transaction).one()
    assert tx.category_id == fallback.id
    assert tx.classification_source == "unclassified"


def test_import_income_default_other(session):
    """收入默认归"收入·其他"（其他收入→其他），source=manual。"""
    other_inc = _leaf(session, "其他", "其他收入")
    import_records(session, [_rec(date(2026, 3, 1), 50000, "朋友转账", tx_type="income")])
    tx = session.query(Transaction).one()
    assert tx.category_id == other_inc.id
    assert tx.classification_source == "manual"
    assert tx.tx_type == "income"


def test_import_skips_duplicate(session):
    """与库重复的行跳过不落库。"""
    takeout = _leaf(session, "外卖", "餐饮")
    create_transaction(session, amount=3000, tx_type="expense", tx_date=date(2026, 3, 1),
                       remark="美团外卖", classification_method="manual", category_id=takeout.id)
    before = session.query(Transaction).count()
    result = import_records(session, [
        _rec(date(2026, 3, 1), 3000, "美团外卖"),      # 与库重复 → skip
        _rec(date(2026, 3, 2), 2000, "肯德基"),
    ])
    assert result["imported"] == 1 and result["skipped"] == 1
    assert session.query(Transaction).count() == before + 1


def test_import_rollback_on_failure(session):
    """批量导入中出现非法记录 → 整批回滚，不留半批。"""
    before = session.query(Transaction).count()
    with pytest.raises(ValueError):
        import_records(session, [
            _rec(date(2026, 3, 1), 3000, "美团外卖"),
            _rec(date(2026, 3, 2), 0, "金额非法"),
        ])
    assert session.query(Transaction).count() == before

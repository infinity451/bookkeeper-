"""阶段 1.1 记账服务自测（判卷注入前）。

覆盖：手动支出/收入入库、自动分类命中、自动分类未命中兜底/报错、金额校验、非叶子类目拒绝、类型不一致拒绝。
"""

from datetime import date

import pytest

from app.models import Category
from app.services.transaction import create_transaction


def _leaf(session, name, parent_name):
    top = session.query(Category).filter(
        Category.name == parent_name, Category.parent_id.is_(None)
    ).first()
    return session.query(Category).filter(
        Category.name == name, Category.parent_id == top.id
    ).first()


def test_create_manual_expense(session):
    """手动支出入库，classification_source=manual。"""
    leaf = _leaf(session, "三餐", "餐饮")
    tx = create_transaction(
        session, amount=1200, tx_type="expense", tx_date=date(2026, 1, 1),
        remark="食堂", pay_method="微信", classification_method="manual", category_id=leaf.id,
    )
    assert tx.amount == 1200
    assert tx.classification_source == "manual"
    assert tx.tx_type == "expense"


def test_create_manual_income(session):
    """手动收入入库，classification_source=manual。"""
    leaf = _leaf(session, "工资", "工资薪酬")
    tx = create_transaction(
        session, amount=1000000, tx_type="income", tx_date=date(2026, 1, 1),
        remark="工资", pay_method="银行卡", classification_method="manual", category_id=leaf.id,
    )
    assert tx.tx_type == "income"
    assert tx.classification_source == "manual"


def test_create_auto_hit(session):
    """自动分类命中：使用分类结果类目与 source。"""
    takeout = _leaf(session, "外卖", "餐饮")
    tx = create_transaction(
        session, amount=3000, tx_type="expense", tx_date=date(2026, 1, 1),
        remark="美团外卖", pay_method="微信", classification_method="auto",
    )
    assert tx.category_id == takeout.id
    assert tx.classification_source == "builtin_rule"


def test_auto_unclassified_no_fallback(session):
    """自动分类未命中且无兜底 → 报错（不静默）。"""
    with pytest.raises(ValueError):
        create_transaction(
            session, amount=3000, tx_type="expense", tx_date=date(2026, 1, 1),
            remark="某某便利店", pay_method="微信", classification_method="auto",
        )


def test_auto_unclassified_with_fallback(session):
    """自动分类未命中但有兜底 → 用兜底类目，source=manual。"""
    fallback = _leaf(session, "其他", "其他")  # 支出兜底
    tx = create_transaction(
        session, amount=3000, tx_type="expense", tx_date=date(2026, 1, 1),
        remark="某某便利店", pay_method="微信", classification_method="auto",
        fallback_category_id=fallback.id,
    )
    assert tx.category_id == fallback.id
    assert tx.classification_source == "manual"


def test_amount_invalid(session):
    """金额非法（<=0）→ 报错而非静默。"""
    leaf = _leaf(session, "三餐", "餐饮")
    with pytest.raises(ValueError):
        create_transaction(
            session, amount=-100, tx_type="expense", tx_date=date(2026, 1, 1),
            classification_method="manual", category_id=leaf.id,
        )


def test_non_leaf_rejected(session):
    """非叶子类目（一级）→ 拒绝。"""
    top = session.query(Category).filter(
        Category.name == "餐饮", Category.parent_id.is_(None)
    ).first()
    with pytest.raises(ValueError):
        create_transaction(
            session, amount=100, tx_type="expense", tx_date=date(2026, 1, 1),
            classification_method="manual", category_id=top.id,
        )


def test_type_mismatch_rejected(session):
    """类目类型与交易类型不一致 → 拒绝。"""
    leaf = _leaf(session, "三餐", "餐饮")  # expense 类目
    with pytest.raises(ValueError):
        create_transaction(
            session, amount=100, tx_type="income", tx_date=date(2026, 1, 1),
            classification_method="manual", category_id=leaf.id,
        )


def test_create_with_source_override(session):
    """source_override（Stage 3 对话确认入口）覆盖最终分类来源；非法取值拒绝。"""
    leaf = _leaf(session, "三餐", "餐饮")
    tx = create_transaction(
        session, amount=1000, tx_type="expense", tx_date=date(2026, 1, 1),
        remark="对话记账测试", classification_method="manual", category_id=leaf.id,
        source_override="unclassified",
    )
    assert tx.classification_source == "unclassified"
    with pytest.raises(ValueError):
        create_transaction(
            session, amount=1000, tx_type="expense", tx_date=date(2026, 1, 1),
            remark="非法来源", classification_method="manual", category_id=leaf.id,
            source_override="llm_guess",
        )

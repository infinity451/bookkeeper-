"""任务 1.4 纠错反馈学习自测（防误学）。

覆盖：规则分类被推翻后学习一条 UserRule 且同商户再次自动命中新规则；
重复纠正覆盖更新（merchant_token 唯一，保留最近一次用户决定）；
纯手选不学；备注无法识别商户不学；收入编辑不学。
"""

from datetime import date

from app.models import Category, UserRule
from app.services.classify import _classify
from app.services.transaction import create_transaction, update_transaction


def _leaf(session, name, parent_name):
    top = session.query(Category).filter(
        Category.name == parent_name, Category.parent_id.is_(None)
    ).first()
    return session.query(Category).filter(
        Category.name == name, Category.parent_id == top.id
    ).first()


def test_correct_auto_classification_learns_one_rule(session):
    """规则分类被推翻后改一次：UserRule 落库一条，同商户再次自动命中新规则。"""
    takeout = _leaf(session, "外卖", "餐饮")
    san = _leaf(session, "三餐", "餐饮")
    # 先自动分类入库（美团外卖 → 外卖, builtin_rule）
    tx = create_transaction(
        session, amount=3000, tx_type="expense", tx_date=date(2026, 1, 1),
        remark="美团外卖", classification_method="auto",
    )
    assert tx.category_id == takeout.id and tx.classification_source == "builtin_rule"
    # 用户编辑中把类目推翻为 三餐（手动）
    update_transaction(
        session, tx.id, amount=3000, tx_date=date(2026, 1, 1),
        remark="美团外卖", pay_method="微信", category_id=san.id, classification_method="manual",
    )
    rules = session.query(UserRule).all()
    assert len(rules) == 1
    assert rules[0].merchant_token == "美团"
    assert rules[0].category_id == san.id
    # 同商户再次自动分类 → 命中 user_rule 新规则（优先级高于 builtin）
    r = _classify(session, "美团外卖", 3000, "expense")
    assert r["source"] == "user_rule" and r["category_id"] == san.id


def test_manual_never_learns(session):
    """纯手选（来源 manual）改类目 → 不产生 UserRule。"""
    san = _leaf(session, "三餐", "餐饮")
    takeout = _leaf(session, "外卖", "餐饮")
    tx = create_transaction(
        session, amount=1200, tx_type="expense", tx_date=date(2026, 1, 1),
        remark="随便吃的", classification_method="manual", category_id=san.id,
    )
    update_transaction(
        session, tx.id, amount=1200, tx_date=date(2026, 1, 1),
        remark="随便吃的", category_id=takeout.id, classification_method="manual",
    )
    assert session.query(UserRule).count() == 0


def test_repeat_correction_overwrites_keeps_latest(session):
    """同一商户重复纠正：UserRule 始终一条，覆盖更新为最近一次用户决定。"""
    san = _leaf(session, "三餐", "餐饮")
    coffee = _leaf(session, "咖啡奶茶", "餐饮")
    tx1 = create_transaction(
        session, amount=3000, tx_type="expense", tx_date=date(2026, 1, 1),
        remark="美团外卖", classification_method="auto",
    )
    assert tx1.classification_source == "builtin_rule"
    update_transaction(
        session, tx1.id, amount=3000, tx_date=date(2026, 1, 1),
        remark="美团外卖", category_id=san.id, classification_method="manual",
    )
    # 第二次纠正：新一笔美团外卖已命中 user_rule(三餐)，再改到 咖啡奶茶 → 覆盖
    tx2 = create_transaction(
        session, amount=3500, tx_type="expense", tx_date=date(2026, 1, 2),
        remark="美团外卖", classification_method="auto",
    )
    assert tx2.classification_source == "user_rule" and tx2.category_id == san.id
    update_transaction(
        session, tx2.id, amount=3500, tx_date=date(2026, 1, 2),
        remark="美团外卖", category_id=coffee.id, classification_method="manual",
    )
    rules = session.query(UserRule).all()
    assert len(rules) == 1  # 不新增行
    assert rules[0].merchant_token == "美团"
    assert rules[0].category_id == coffee.id  # 最近一次用户决定


def test_unrecognized_merchant_not_learned(session):
    """备注无法识别内置商户（用户自标 token）→ 不学。"""
    san = _leaf(session, "三餐", "餐饮")
    coffee = _leaf(session, "咖啡奶茶", "餐饮")
    # 预置一条"明确标注"的用户规则（token 非内置商户名）
    session.add(UserRule(merchant_token="商户X", category_id=san.id))
    session.commit()
    tx = create_transaction(
        session, amount=2000, tx_type="expense", tx_date=date(2026, 1, 1),
        remark="商户X", classification_method="auto",
    )
    assert tx.classification_source == "user_rule"  # 命中预置用户规则
    update_transaction(
        session, tx.id, amount=2000, tx_date=date(2026, 1, 1),
        remark="商户X", category_id=coffee.id, classification_method="manual",
    )
    rules = session.query(UserRule).all()
    assert len(rules) == 1  # 未新增
    assert rules[0].merchant_token == "商户X" and rules[0].category_id == san.id  # 原规则未被改动


def test_income_edit_never_learns(session):
    """收入行不允许自动：编辑收入类目不产生 UserRule。"""
    salary = _leaf(session, "工资", "工资薪酬")
    other_income = _leaf(session, "其他", "其他收入")
    tx = create_transaction(
        session, amount=1000000, tx_type="income", tx_date=date(2026, 1, 1),
        remark="工资", classification_method="manual", category_id=salary.id,
    )
    update_transaction(
        session, tx.id, amount=1000000, tx_date=date(2026, 1, 1),
        remark="工资", category_id=other_income.id, classification_method="manual",
    )
    assert session.query(UserRule).count() == 0

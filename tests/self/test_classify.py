"""阶段 1.1 规则分类基础自测（判卷注入前）。

覆盖：归一化、内置规则命中（hit_rule=命中的关键词）、更长关键词优先、等长歧义→未分类、
未命中→未分类、income 契约返回、user_rule 优先于 builtin、user_rule 歧义。
说明：此处用 _classify(session,...) 以复用同一会话（隔离）；契约入口 classify() 在阶段 1.3 校验。
"""

import pytest

from app.models import Category, UserRule
from app.services import classify


def _leaf(session, name, parent_name):
    """查某一级下的二级叶子类目。"""
    top = session.query(Category).filter(
        Category.name == parent_name, Category.parent_id.is_(None)
    ).first()
    return session.query(Category).filter(
        Category.name == name, Category.parent_id == top.id
    ).first()


def test_normalize_fullwidth_and_case():
    """归一化：全角转半角、英文字母转小写、去首尾空白。"""
    assert classify.normalize("  ＭＥＩＴＵＡＮ 美团 ") == "meituan 美团"


def test_normalize_punctuation():
    """归一化：常见中文标点统一为空格。"""
    assert classify.normalize("美团，外卖；") == "美团 外卖"


def test_builtin_hit_session(session):
    takeout = _leaf(session, "外卖", "餐饮")
    result = classify._classify(session, "美团", 1000, "expense")
    assert result["source"] == "builtin_rule"
    assert result["category_id"] == takeout.id
    assert result["hit_rule"] == "美团"
    assert result["is_unclassified"] is False


def test_unmatched_unclassified(session):
    """无关键词商户 → 未分类（不乱猜）。"""
    result = classify._classify(session, "某某便利店", 1000, "expense")
    assert result["is_unclassified"] is True
    assert result["category_id"] is None
    assert result["source"] == "unclassified"


def test_income_contract(session):
    """收入输入按契约返回：引擎不处理（is_unclassified=False）。"""
    result = classify._classify(session, "任意备注", 100, "income")
    assert result == {
        "category_id": None,
        "hit_rule": None,
        "source": "unclassified",
        "is_unclassified": False,
    }


def test_user_rule_priority(session):
    """user_rule 优先于 builtin_rule。"""
    breakfast = _leaf(session, "三餐", "餐饮")
    session.add(UserRule(merchant_token="美团", category_id=breakfast.id))
    session.commit()
    result = classify._classify(session, "美团外卖", 1000, "expense")
    assert result["source"] == "user_rule"
    assert result["category_id"] == breakfast.id
    assert result["hit_rule"] == "美团"


def test_user_rule_ambiguity(session):
    """多条用户规则命中不同类目 → 歧义未分类，不随机。"""
    breakfast = _leaf(session, "三餐", "餐饮")
    taxi = _leaf(session, "打车", "交通出行")
    session.add_all([
        UserRule(merchant_token="商户A", category_id=breakfast.id),
        UserRule(merchant_token="商户B", category_id=taxi.id),
    ])
    session.commit()
    result = classify._classify(session, "商户A商户B", 1000, "expense")
    assert result["is_unclassified"] is True
    assert result["category_id"] is None


def test_longer_keyword_priority(session, monkeypatch):
    """内置规则更长关键词优先。"""
    takeout = _leaf(session, "外卖", "餐饮")
    taxi = _leaf(session, "打车", "交通出行")
    monkeypatch.setattr(classify, "BUILTIN_RULES", [
        {"keywords": ["长词外卖"], "category_path": ["餐饮", "外卖"]},
        {"keywords": ["短"], "category_path": ["交通出行", "打车"]},
    ])
    result = classify._classify(session, "长词外卖", 1000, "expense")
    assert result["category_id"] == takeout.id
    assert result["hit_rule"] == "长词外卖"


def test_equal_length_ambiguity(session, monkeypatch):
    """等长关键词命中不同类目 → 歧义未分类，不随机。"""
    takeout = _leaf(session, "外卖", "餐饮")
    taxi = _leaf(session, "打车", "交通出行")
    monkeypatch.setattr(classify, "BUILTIN_RULES", [
        {"keywords": ["甲乙"], "category_path": ["餐饮", "外卖"]},
        {"keywords": ["丙丁"], "category_path": ["交通出行", "打车"]},
    ])
    result = classify._classify(session, "甲乙丙丁", 1000, "expense")
    assert result["is_unclassified"] is True
    assert result["category_id"] is None

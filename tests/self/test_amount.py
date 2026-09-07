"""阶段 0.1 反向验证：金额解析（金额以分存储、拒绝非法输入而非静默）。

覆盖：合法金额多形式解析、超两位小数拒绝、负值拒绝、非法字符拒绝、空/零拒绝。
"""

import pytest

from app.services.amount import parse_amount_to_cents


def test_parse_integer_yuan():
    """整数元 → 分。"""
    assert parse_amount_to_cents("10") == 1000


def test_parse_one_decimal():
    """一位小数 → 分。"""
    assert parse_amount_to_cents("10.5") == 1050


def test_parse_two_decimals():
    """两位小数 → 分。"""
    assert parse_amount_to_cents("10.55") == 1055


def test_parse_min_basic():
    """最小合法金额 0.01 元 → 1 分。"""
    assert parse_amount_to_cents("0.01") == 1


def test_parse_float_input():
    """float 输入可解析。"""
    assert parse_amount_to_cents(12.34) == 1234


def test_parse_fullwidth_and_comma():
    """全角数字与千分位逗号应归一化。"""
    assert parse_amount_to_cents("１，２３４.５") == 123450


def test_parse_negative_rejected():
    """负金额应拒绝。"""
    with pytest.raises(ValueError):
        parse_amount_to_cents("-5")


def test_parse_three_decimals_rejected():
    """超过两位小数应拒绝，而非四舍五入。"""
    with pytest.raises(ValueError):
        parse_amount_to_cents("10.555")


def test_parse_invalid_char_rejected():
    """非法字符应拒绝。"""
    with pytest.raises(ValueError):
        parse_amount_to_cents("abc")


def test_parse_empty_rejected():
    """空输入应拒绝。"""
    with pytest.raises(ValueError):
        parse_amount_to_cents("")


def test_parse_zero_rejected():
    """金额 0/0.00 应拒绝（必须大于 0）。"""
    with pytest.raises(ValueError):
        parse_amount_to_cents("0")

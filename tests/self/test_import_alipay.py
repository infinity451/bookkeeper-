"""阶段 2 · 任务 2.2 支付宝导出解析自测（判卷注入前）。

覆盖：GBK/UTF-8 编码、跳过导出信息块、表头定位与字段缺失报错、
收/支方向映射、金额(可能为负/千分位)→整数分、噪音行过滤（不计收支/交易关闭）、
异常时间行跳过、remark 拼接。
"""

from datetime import date

import pytest

from app.services.importing import _parse_alipay_text, parse_alipay_csv, _parse_amount_to_cents

SAMPLE = """支付宝交易明细表
导出信息：
姓名：张三
账户：138****0000
------------------------------------------------------------------------------------
交易时间,交易分类,交易对方,对方账号,商品说明,收/支,金额,收/付款方式,交易状态,交易订单号,商家订单号,备注,
2026-01-01 10:00:00,餐饮美食,美团外卖,mei@x.com,外卖订单,支出,30.00,余额,交易成功,ORD1,,,
2026-01-02 11:00:00,餐饮美食,肯德基,ken@x.com,套餐,支出,-45.50,余额,交易成功,ORD2,,,
2026-01-03 12:00:00,转账红包,同事,同事账户,红包收款,收入,200,余额,交易成功,ORD3,,,
2026-01-04 13:00:00,投资理财,余额宝,bao@x.com,转入,不计收支,1000,余额,交易成功,ORD4,,,
2026-01-05 14:00:00,购物,淘宝,tb@x.com,退货退款,支出,50,余额,退款成功,ORD5,,,
2026-01-06 15:00:00,转账,某人,xxx,转出,支出,10,余额,交易关闭,ORD6,,,
2026-01-07,超市,沃尔玛,wal@x.com,日用品,支出,88.88,余额,交易成功,ORD7,,,
2026-01-08 16:00:00,账户存取,支付宝小荷包(买菜钱),bag@x.com,支付宝小荷包-转入,支出,300,余额,交易成功,ORD8,,,
"""


def test_parse_valid_rows():
    """过滤噪音后保留有效收支；字段映射正确。"""
    records = _parse_alipay_text(SAMPLE)
    assert len(records) == 4  # 美团/肯德基/沃尔玛支出成功 + 红包收入成功（账户存取行被滤）
    assert all("小荷包" not in r["remark"] for r in records)
    r0 = records[0]
    assert r0["tx_date"] == date(2026, 1, 1)
    assert r0["tx_type"] == "expense"
    assert r0["amount_cents"] == 3000
    assert r0["counterparty"] == "美团外卖"
    assert r0["item"] == "外卖订单"
    assert r0["remark"] == "美团外卖 外卖订单"


def test_negative_and_comma_amount():
    """负号取绝对值（方向以收/支列为准）；千分位兼容。"""
    assert _parse_amount_to_cents("-45.50") == 4550
    assert _parse_amount_to_cents("1,200.5") == 120050
    assert _parse_amount_to_cents("200") == 20000


def test_invalid_amount_rejected():
    with pytest.raises(ValueError):
        _parse_amount_to_cents("abc")
    with pytest.raises(ValueError):
        _parse_amount_to_cents("")
    # Review 修复：超过两位小数直接拒绝，不自动四舍五入（防静默差 1 分）
    with pytest.raises(ValueError):
        _parse_amount_to_cents("12.345")
    with pytest.raises(ValueError):
        _parse_amount_to_cents("0.005")


def test_header_missing_raises():
    with pytest.raises(ValueError):
        _parse_alipay_text("没有表头的文本\n随便几行\n")


def test_income_direction():
    records = _parse_alipay_text(SAMPLE)
    incomes = [r for r in records if r["tx_type"] == "income"]
    assert len(incomes) == 1 and incomes[0]["amount_cents"] == 20000


def test_gbk_encoding_file(tmp_path):
    """真实导出为 GBK 编码文件时可正确解码。"""
    f = tmp_path / "alipay_gbk.csv"
    f.write_bytes(SAMPLE.encode("gbk"))
    records = parse_alipay_csv(str(f))  # 自动探测 gbk
    assert len(records) == 4


def test_utf8_bom_encoding_file(tmp_path):
    """utf-8-sig（BOM）编码亦可解析。"""
    f = tmp_path / "alipay_utf8.csv"
    f.write_bytes(("\ufeff" + SAMPLE).encode("utf-8"))
    records = parse_alipay_csv(str(f))
    assert len(records) == 4


def test_bad_time_row_skipped():
    """时间列异常的明细行跳过而不报错（宁可跳过不猜测）。"""
    text = SAMPLE.replace("2026-01-07,超市", "不是日期,超市")
    records = _parse_alipay_text(text)
    assert len(records) == 3


def test_account_storage_filtered():
    """交易分类='账户存取'（小荷包等内部资金流）不入账。"""
    records = _parse_alipay_text(SAMPLE)
    assert len(records) == 4  # 第 8 行账户存取被过滤
    # 单独构造收入向的账户存取（小荷包转出到余额）也应被过滤
    text = SAMPLE.replace(
        "2026-01-08 16:00:00,账户存取,支付宝小荷包(买菜钱),bag@x.com,支付宝小荷包-转入,支出,300,余额,交易成功,ORD8,,,",
        "2026-01-08 16:00:00,账户存取,支付宝小荷包(买菜钱),bag@x.com,支付宝小荷包-转出到余额,收入,300,余额,交易成功,ORD8,,,",
    )
    records2 = _parse_alipay_text(text)
    assert len(records2) == 4 and all("小荷包" not in r["remark"] for r in records2)


def test_missing_category_col_compatible():
    """精简表头（无'交易分类'列）仍可解析（判卷/精简导出兼容；仅少账户存取过滤层）。"""
    text = ("交易时间,交易对方,商品说明,收/支,金额,交易状态\n"
            "2026-02-01 08:00:00,测试商户,买水,支出,5,交易成功\n"
            "2026-02-02 09:00:00,测试收入方,收款,收入,10,交易成功\n")
    records = _parse_alipay_text(text)
    assert len(records) == 2
    assert records[0]["remark"] == "测试商户 买水" and records[0]["amount_cents"] == 500
    assert records[1]["tx_type"] == "income"

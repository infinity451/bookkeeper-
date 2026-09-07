"""阶段 2 · 任务 2.1 微信导出解析自测（判卷注入前）。

覆盖：XLSX 读取、信息区跳过、表头定位/缺列报错、收/支+状态过滤规则、
金额→分、remark 拼接、时间异常行跳过。
"""

from datetime import date

import pytest
from openpyxl import Workbook

from app.services.importing import parse_wechat_xlsx, _parse_amount_to_cents

HEADER = ["交易时间", "交易类型", "交易对方", "商品", "收/支", "金额(元)", "支付方式", "当前状态", "交易单号", "商户单号", "备注"]


def _make_xlsx(tmp_path, rows, header_idx=3):
    """构造类真实结构的微信 xlsx：信息区若干行 + 表头 + 明细。"""
    wb = Workbook()
    ws = wb.active
    for i in range(header_idx):
        ws.append([f"信息行{i}"])
    ws.append(HEADER)
    for r in rows:
        ws.append(r)
    f = tmp_path / "wx.xlsx"
    wb.save(f)
    wb.close()
    return str(f)


def test_wechat_valid_rows_filtered(tmp_path):
    """仅保留 支出(支付成功/对方已收钱/已转账) 与 收入(已存入零钱)，其余剔除。"""
    rows = [
        ["2026-02-01 12:00:00", "商户消费", "美团外卖", "午餐订单", "支出", "30.00", "零钱", "支付成功", "A1", "", ""],
        ["2026-02-02 13:00:00", "转账", "朋友", "转账", "支出", "100", "零钱", "对方已收钱", "A2", "", ""],
        ["2026-02-03 14:00:00", "收款", "同事", "转账", "收入", "50", "零钱", "已存入零钱", "A3", "", ""],
        ["2026-02-04 15:00:00", "商户消费", "超市", "购物", "支出", "20", "零钱", "已全额退款", "A4", "", ""],
        ["2026-02-05 16:00:00", "退款", "商家", "退货", "收入", "30", "零钱", "已全额退款", "A5", "", ""],
        ["2026-02-06 17:00:00", "提现", "零钱提现", "提现", "/", "200", "银行卡", "提现已到账", "A6", "", ""],
        ["2026-02-07 18:00:00", "转账", "家人", "转账", "支出", "15", "零钱", "已转账", "A7", "", ""],
        ["2026-02-08 19:00:00", "转账", "某友", "转账", "支出", "10", "零钱", "对方已退还", "A8", "", ""],
    ]
    path = _make_xlsx(tmp_path, rows)
    recs = parse_wechat_xlsx(path)
    assert len(recs) == 4  # 行0/1/2/6
    r0 = recs[0]
    assert r0["tx_date"] == date(2026, 2, 1)
    assert r0["tx_type"] == "expense"
    assert r0["amount_cents"] == 3000
    assert r0["counterparty"] == "美团外卖"
    assert r0["remark"] == "美团外卖 午餐订单"
    assert [r["tx_type"] for r in recs] == ["expense", "expense", "income", "expense"]


def test_wechat_amount_without_yuan_sign(tmp_path):
    """金额(元)列无 ¥/负号（真实账单如此），仍可正确转分。"""
    rows = [["2026-02-01 12:00:00", "a", "b", "c", "支出", "19.9", "零钱", "支付成功", "A1", "", ""]]
    recs = parse_wechat_xlsx(_make_xlsx(tmp_path, rows))
    assert recs[0]["amount_cents"] == 1990


def test_wechat_bad_time_row_skipped(tmp_path):
    rows = [["不是日期", "a", "b", "c", "支出", "5", "零钱", "支付成功", "A1", "", ""]]
    recs = parse_wechat_xlsx(_make_xlsx(tmp_path, rows))
    assert recs == []


def test_wechat_header_missing_raises(tmp_path):
    wb = Workbook()
    ws = wb.active
    ws.append(["随便"])
    f = tmp_path / "bad.xlsx"
    wb.save(f)
    wb.close()
    with pytest.raises(ValueError):
        parse_wechat_xlsx(str(f))


def test_wechat_corrupted_file_raises_valueerror(tmp_path):
    """损坏/非 xlsx 文件 → 抛 ValueError（可读错误，不 500、零写入）。"""
    f = tmp_path / "corrupt.xlsx"
    f.write_bytes(b"this is not a real xlsx file content")
    with pytest.raises(ValueError) as ei:
        parse_wechat_xlsx(str(f))
    assert "无法读取微信账单文件" in str(ei.value)

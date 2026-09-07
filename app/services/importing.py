"""账单导入解析服务（阶段 2）。

职责：解析微信/支付宝平台导出的账单 → 规范化交易记录，供导入预览/去重/入库使用。
依赖边界：解析文本类账单只用标准库（csv）；微信官方 XLSX 的读取依赖
    openpyxl（见 BLOCKED.md，待领导裁决），解析入口预留为"行流 + 列名映射"。
业务链路位置：阶段 2 导入链路最前端：解析 → 预览 → 去重 → 导入即分类入库（可回滚）。
关键设计：
- 编码自适应（utf-8-sig / gbk），兼容平台导出差异。
- 支付宝账单行有"不计收支/交易关闭/退款成功"等噪音行：仅收/支为 支出|收入 且
  交易状态为"交易成功"的行才入库（观察 testdata 真实账单 91 行中有效收支 42 行）。
- 金额以整数分解析（Decimal 转分，避免浮点误差），方向以平台"收/支"列为准。
"""

import csv
from datetime import date
from decimal import Decimal, InvalidOperation
from pathlib import Path
from typing import List, Optional


def _decode_text(raw: bytes) -> str:
    """字节 → 文本：优先 utf-8-sig，其次 gbk（支付宝/微信导出常见 GBK）。"""
    for enc in ("utf-8-sig", "gbk"):
        try:
            return raw.decode(enc)
        except UnicodeDecodeError:
            continue
    return raw.decode("gbk", errors="replace")


def _parse_amount_to_cents(text: str) -> int:
    """金额文本（'12' / '-12.34' / '1,200.5'）→ 整数分。

    返回绝对值（方向由收/支列决定）；非法为空或非数字抛 ValueError。
    设计原因：避免浮点累计误差；方向字段为准，符号仅兼容处理。
    """
    cleaned = text.strip().replace(",", "")
    if not cleaned:
        raise ValueError("金额为空")
    try:
        cents = int((Decimal(cleaned) * 100).to_integral_value())
    except (InvalidOperation, ValueError):
        raise ValueError(f"金额非法: {text!r}")
    return abs(cents)


def parse_alipay_csv(path: str, encoding: Optional[str] = None) -> List[dict]:
    """解析支付宝「交易明细」导出 CSV 文件 → 规范化记录列表。

    参数：path 文件路径；encoding 可选（缺省自动探测 utf-8-sig/gbk）。
    返回：每条 {"source": 'alipay', "tx_date": date, "tx_type": 'expense'|'income',
        "amount_cents": int, "counterparty": str, "item": str, "remark": str}，
        已过滤"不计收支/交易关闭"等噪音行。
    异常：ValueError——找不到表头。
    """
    raw = Path(path).read_bytes()
    text = raw.decode(encoding) if encoding else _decode_text(raw)
    return _parse_alipay_text(text)


def _parse_alipay_text(text: str) -> List[dict]:
    """解析支付宝导出文本（表头搜索 + 行过滤），与 parse_alipay_csv 共享（供测试复用）。"""
    rows = list(csv.reader(text.splitlines()))
    header_idx = None
    for i, row in enumerate(rows):
        if len(row) >= 6 and row[0].strip() == "交易时间" and "收/支" in row:
            header_idx = i
            break
    if header_idx is None:
        raise ValueError("未找到支付宝账单表头（须含'交易时间'与'收/支'列）")
    header = [h.strip() for h in rows[header_idx]]
    need = ("交易时间", "交易对方", "商品说明", "收/支", "金额", "交易状态")
    missing = [n for n in need if n not in header]
    if missing:
        raise ValueError(f"支付宝表头缺少字段: {missing}")
    idx = {n: header.index(n) for n in need}
    max_col = max(idx.values())

    records: List[dict] = []
    for row in rows[header_idx + 1:]:
        if len(row) <= max_col or not row[idx["交易时间"]].strip():
            continue
        inout = row[idx["收/支"]].strip()
        status = row[idx["交易状态"]].strip()
        # 只收有效收支：不计收支（转账/理财/收钱码等）与未成功交易不重复计入（宁缺勿错）。
        if inout not in ("支出", "收入") or status != "交易成功":
            continue
        dstr = row[idx["交易时间"]].strip()[:10]  # 取日期部分（YYYY-MM-DD[ HH:MM:SS]）
        try:
            tx_date = date.fromisoformat(dstr)
        except ValueError:
            continue  # 时间列异常行跳过，不做猜测
        counterparty = row[idx["交易对方"]].strip()
        item = row[idx["商品说明"]].strip()
        amount_cents = _parse_amount_to_cents(row[idx["金额"]])
        records.append({
            "source": "alipay",
            "tx_date": tx_date,
            "tx_type": "expense" if inout == "支出" else "income",
            "amount_cents": amount_cents,
            "counterparty": counterparty,
            "item": item,
            "remark": f"{counterparty} {item}".strip(),
        })
    return records

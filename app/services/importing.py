"""账单导入解析服务（阶段 2）。

职责：解析微信/支付宝平台导出的账单 → 规范化交易记录，供导入预览/去重/入库使用。
依赖边界：解析文本类账单只用标准库（csv）；微信官方 XLSX 的读取依赖
    openpyxl（见 BLOCKED.md，待领导裁决），解析入口预留为"行流 + 列名映射"。
业务链路位置：阶段 2 导入链路最前端：解析 → 预览 → 去重 → 导入即分类入库（可回滚）。
关键设计：
- 编码自适应（utf-8-sig / gbk），兼容平台导出差异。
- 支付宝账单行有"不计收支/交易关闭/退款成功/账户存取"等噪音行：仅收/支为 支出|收入、
  交易状态为"交易成功"、且交易分类不为"账户存取"（内部资金流，如小荷包转入/转出）的行才入库
  （观察 testdata 真实账单 91 行中有效收支 40 行——其中小荷包内部流转被排除）。
- 金额以整数分解析（Decimal 转分，避免浮点误差），方向以平台"收/支"列为准。
"""

import csv
import re
from datetime import date
from decimal import Decimal, InvalidOperation
from pathlib import Path
from typing import List, Optional

from openpyxl import load_workbook
from sqlalchemy.orm import Session

from app.models import Category, Transaction
from app.services.classify import _classify, normalize


def _decode_text(raw: bytes) -> str:
    """字节 → 文本：优先 utf-8-sig，其次 gbk（支付宝/微信导出常见 GBK）。"""
    for enc in ("utf-8-sig", "gbk"):
        try:
            return raw.decode(enc)
        except UnicodeDecodeError:
            continue
    return raw.decode("gbk", errors="replace")


# 平台金额允许形式：可选正负号 + 整数 + 最多两位小数（与手动入口口径一致）
_AMOUNT_RE = re.compile(r"^[+-]?\d+(\.\d{1,2})?$")


def _parse_amount_to_cents(text: str) -> int:
    """金额文本（'12' / '-12.34' / '1,200.5'）→ 整数分。

    返回绝对值（方向由收/支列决定）；非法为空或非数字抛 ValueError。
    设计原因：避免浮点累计误差；方向字段为准，符号仅兼容处理。
    关键约束（Review 修复）：**超过两位小数直接拒绝，不自动四舍五入**
    （平台正常导出两位小数；防御 12.345→静默差 1 分的脏数据，宁缺勿错）。
    """
    cleaned = text.strip().replace(",", "")
    if not cleaned:
        raise ValueError("金额为空")
    if not _AMOUNT_RE.fullmatch(cleaned):
        raise ValueError(f"金额格式非法（须为数字且最多两位小数）: {text!r}")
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
    # "交易分类"为可选列：支付宝以"账户存取"标识内部资金进出（小荷包转入/转出等），
    # 此类不是普通收支，与微信"提现/中性交易"口径对齐后跳过（第二轮真实数据 Review）。
    cat_idx = header.index("交易分类") if "交易分类" in header else None
    max_col = max(idx.values())

    records: List[dict] = []
    for row in rows[header_idx + 1:]:
        if len(row) <= max_col or not row[idx["交易时间"]].strip():
            continue
        if cat_idx is not None and len(row) > cat_idx and row[cat_idx].strip() == "账户存取":
            continue  # 内部资金存取（小荷包等资金池移动），不当普通收支入账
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


# ---------------------------------------------------------------------------
# 通用导入链路：去重判定 → 预览 → 导入即分类入库（批量可回滚）
# 任务 2.3 / 2.4 / 2.5。输入为规范化记录流（见 parse_* 系列），与平台格式解耦。
# ---------------------------------------------------------------------------


def _dup_remarks(a: str, b: str) -> bool:
    """备注去重判定：归一化后相同或互为子串（任务 2.4 口径封死）。

    空备注不做子串比较（"" 是任意串的子串，会造成误判：宁可不判重也不错判）。
    """
    na, nb = normalize(a), normalize(b)
    if not na or not nb:
        return False
    return na == nb or na in nb or nb in na


def _fallback_leaf(session: Session, tx_type: str) -> Category:
    """导入兜底类目：支出→"其他/其他"，收入→"其他收入/其他"（收入·其他）。

    设计原因：收入默认归"收入·其他"（任务书）；支出规则未命中时落兜底"其他"
    并以 unclassified 标注（待用户确认，不静默猜类目）。
    """
    top_name = "其他" if tx_type == "expense" else "其他收入"
    top = session.query(Category).filter(
        Category.name == top_name, Category.parent_id.is_(None), Category.kind == tx_type
    ).first()
    if top is None:
        raise ValueError(f"缺少{tx_type}兜底类目，请先初始化预置类目")
    leaf = session.query(Category).filter(
        Category.name == "其他", Category.parent_id == top.id
    ).first()
    if leaf is None:
        raise ValueError(f"缺少{tx_type}兜底叶子类目")
    return leaf


def mark_duplicates(session: Session, records: List[dict]) -> List[bool]:
    """标记与库中已有交易重复、以及记录内部重复的行（任务 2.4 口径）。

    口径：金额(分) + 日期完全一致，且备注归一化后相同或互为子串 → 判重。
    与库比较、本次记录内部比较均须先满足 金额+日期 一致（内部去重不得只看备注）。
    返回与 records 等长的 bool 列表（True=重复，应跳过）。
    """
    flags: List[bool] = []
    seen_inner: List[tuple] = []  # (tx_date, amount_cents, remark_norm)
    for rec in records:
        dup = False
        # 1) 与库中已有交易比较（先按金额+日期过滤，再比较备注）
        q = session.query(Transaction).filter(
            Transaction.tx_date == rec["tx_date"],
            Transaction.amount == rec["amount_cents"],
        )
        for tx in q.all():
            if _dup_remarks(rec["remark"], tx.remark or ""):
                dup = True
                break
        # 2) 与本次记录前面的行比较：金额+日期一致才比较备注（口径封死）
        if not dup:
            for d, amt, prev_norm in seen_inner:
                if d == rec["tx_date"] and amt == rec["amount_cents"]:
                    if _dup_remarks(rec["remark"], prev_norm):
                        dup = True
                        break
            if not dup:
                seen_inner.append((rec["tx_date"], rec["amount_cents"], normalize(rec["remark"])))
        flags.append(dup)
    return flags


def build_preview(session: Session, records: List[dict]) -> dict:
    """导入前预览（任务 2.3）：行数、收支分列金额、重复行数与金额、逐行标记。

    金额口径（Review 优化）：支出/收入金额**分列**且**不含将被跳过的重复行**；
    重复行金额单列展示，避免"合计混算收支与不会入账行"误导。
    """
    dup_flags = mark_duplicates(session, records)
    rows = []
    expense_sum = income_sum = dup_sum = 0
    for rec, dup in zip(records, dup_flags):
        rows.append({
            "tx_date": rec["tx_date"],
            "tx_type": rec["tx_type"],
            "amount_cents": rec["amount_cents"],
            "remark": rec["remark"],
            "duplicate": dup,
        })
        if dup:
            dup_sum += rec["amount_cents"]
        elif rec["tx_type"] == "expense":
            expense_sum += rec["amount_cents"]
        else:
            income_sum += rec["amount_cents"]
    return {
        "total": len(records),
        "expense_n": sum(1 for r in records if r["tx_type"] == "expense"),
        "income_n": sum(1 for r in records if r["tx_type"] == "income"),
        "expense_sum_cents": expense_sum,
        "income_sum_cents": income_sum,
        "duplicate_n": sum(dup_flags),
        "duplicate_sum_cents": dup_sum,
        "rows": rows,
    }


def import_records(
    session: Session,
    records: List[dict],
    skip_duplicates: bool = True,
) -> dict:
    """批量导入：去重跳过 → 支出走规则分类（未命中落兜底并标 unclassified）、
    收入默认归"收入·其他"（source=manual）→ 单事务入库；失败整批回滚。

    参数：records 规范化记录流；skip_duplicates True=跳过重复行。
    返回：{"imported": 导入数, "skipped": 重复跳过数}。
    异常：ValueError（金额非法等）→ 整个事务回滚（可回滚死规矩）。
    设计原因：批量导入要么全成功要么全不落库，避免"部分导入"给用户半对半错的数据；
        支出未命中绝不静默猜类目（宁缺勿错），落兜底"其他"并以 unclassified 标注待确认。
    """
    dup_flags = mark_duplicates(session, records)
    imported = 0
    skipped = 0
    try:
        for rec, dup in zip(records, dup_flags):
            if dup and skip_duplicates:
                skipped += 1
                continue
            amount = rec["amount_cents"]
            if not isinstance(amount, int) or amount <= 0:
                raise ValueError("导入记录金额非法（必须为大于 0 的整数分）")
            if rec["tx_type"] == "income":
                leaf = _fallback_leaf(session, "income")
                source = "manual"  # 收入行一律 manual（契约，默认归收入·其他）
            else:
                result = _classify(session, rec["remark"], amount, "expense")
                if result.get("category_id") and result.get("is_unclassified") is False:
                    leaf = session.get(Category, result["category_id"])
                    if leaf is None or leaf.parent_id is None:
                        raise ValueError("规则命中的类目不可用")
                    source = result["source"]
                else:
                    # 支出规则未命中 → 落兜底"其他"，标注 unclassified（待用户确认）
                    leaf = _fallback_leaf(session, "expense")
                    source = "unclassified"
            tx = Transaction(
                amount=amount,
                tx_type=rec["tx_type"],
                category_id=leaf.id,
                tx_date=rec["tx_date"],
                remark=rec["remark"],
                pay_method="其他",
                classification_source=source,
            )
            session.add(tx)
            imported += 1
        session.commit()
    except Exception:
        session.rollback()  # 整批回滚，不留半批数据
        raise
    return {"imported": imported, "skipped": skipped}


# ---------------------------------------------------------------------------
# 微信官方账单（任务 2.1）：XLSX 解析（openpyxl）
# ---------------------------------------------------------------------------

# 微信账单保留组合（收/支, 当前状态）：
# 支出：支付成功（消费）/ 对方已收钱（转给他人已收）/ 已转账 —— 钱真实流出；
# 收入：已存入零钱（收款/红包到账）—— 钱真实流入。
# 剔除：已全额退款（支出与收入均已退）、对方已退还（转出被退回）、
#       提现已到账（"/" 中性：零钱↔银行卡内部转移）。
# 依据：testdata 真实微信账单 144 行组合分布；宁缺勿错，不与"内部转账/退款"重复记账。
_WECHAT_KEEP = {
    "支出": {"支付成功", "对方已收钱", "已转账"},
    "收入": {"已存入零钱"},
}
_WECHAT_HEADER_NEED = ("交易时间", "交易对方", "商品", "收/支", "金额(元)", "当前状态")


def parse_wechat_xlsx(path: str) -> List[dict]:
    """解析微信「微信支付账单流水文件」导出 XLSX → 规范化记录列表。

    结构说明（真实账单）：首部为导出信息区（昵称/时间/笔数汇总/注意事项），
    表头行（含"交易时间"与"收/支"）在其后；明细按 收/支 + 当前状态 过滤（见 _WECHAT_KEEP）。
    返回：与 parse_alipay_csv 相同结构的记录流，source='wechat'。
    异常：ValueError——找不到表头或缺少必需列。
    """
    records: List[dict] = []
    try:
        wb = load_workbook(path, read_only=True, data_only=True)
    except Exception as exc:  # 损坏/加密/非 xlsx（如 zipfile.BadZipFile）→ 统一可读 ValueError
        raise ValueError(f"无法读取微信账单文件（可能损坏、加密或不是有效的 xlsx）：{type(exc).__name__}") from exc
    try:
        ws = wb[wb.sheetnames[0]]
        rows = [list(row) if row else [] for row in ws.iter_rows(values_only=True)]
    except Exception as exc:  # 结构损坏等
        raise ValueError(f"微信账单文件内容无法解析：{type(exc).__name__}") from exc
    finally:
        wb.close()

    header_idx = None
    for i, row in enumerate(rows):
        if any("交易时间" in str(c) for c in row) and any("收/支" in str(c) for c in row):
            header_idx = i
            break
    if header_idx is None:
        raise ValueError("未找到微信账单表头（须含'交易时间'与'收/支'）")
    header = [str(c).strip() for c in rows[header_idx]]
    missing = [n for n in _WECHAT_HEADER_NEED if n not in header]
    if missing:
        raise ValueError(f"微信表头缺少字段: {missing}")
    idx = {n: header.index(n) for n in _WECHAT_HEADER_NEED}
    max_col = max(idx.values())

    records: List[dict] = []
    for row in rows[header_idx + 1:]:
        if len(row) <= max_col or not str(row[idx["交易时间"]]).strip():
            continue
        inout = str(row[idx["收/支"]]).strip()
        status = str(row[idx["当前状态"]]).strip()
        if inout not in _WECHAT_KEEP or status not in _WECHAT_KEEP[inout]:
            continue  # 中性"/"、退款、提现等不计入账本（宁缺勿错）
        dstr = str(row[idx["交易时间"]]).strip()[:10]
        try:
            tx_date = date.fromisoformat(dstr)
        except ValueError:
            continue  # 时间异常行跳过
        counterparty = str(row[idx["交易对方"]] or "").strip()
        item = str(row[idx["商品"]] or "").strip()
        amount_cents = _parse_amount_to_cents(str(row[idx["金额(元)"]]))
        records.append({
            "source": "wechat",
            "tx_date": tx_date,
            "tx_type": "expense" if inout == "支出" else "income",
            "amount_cents": amount_cents,
            "counterparty": counterparty,
            "item": item,
            "remark": f"{counterparty} {item}".strip(),
        })
    return records

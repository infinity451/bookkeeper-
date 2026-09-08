"""月度报告与异常提醒业务服务（Stage 4.1/4.2）：确定性聚合月度收支统计。

职责：4.1 按自然月聚合账本交易，输出收支分列合计、一级类目汇总（含其下二级金额）、
近 12 个自然月趋势与"目标月 vs 上月"环比；提供最近已完成自然月默认口径与"部分月"语义。
4.2 对支出一级类目做异常提醒：当月合计 > N × 前 3 个完整自然月月均值 → 提醒。
依赖边界：依赖 app.models（Transaction/Category）与 SQLAlchemy Session；不依赖页面层。
业务链路位置：阶段 4 月度报告/异常提醒数据源（/report 页展示调用；本轮只落服务层，页面后做）。
关键约束（口径见 STAGE4-PLAN.md v0.2）：
- 金额一律整数（分），本服务只做整数累加，不做浮点换算（占比/环比/均值为展示衍生值）；
- 月份 = tx_date 所在自然月；默认月 = 最近已完成自然月（当前自然月的上一月，当月未完不默认）；
- 显式查看未完成当月 → is_partial=True，统计上界截到 today（"数据截至今日"），不做环比/异常提醒；
- 环比 = (本月 − 上月)/上月；上月为 0 或不存在 → comparable=False（不可比，不产出误导百分比）；
- 趋势 = 近 12 个自然月（含目标月）收支合计序列，无交易月记 0；
- 异常提醒仅对已完成月评估；基线 = 前 3 个完整自然月月均值；历史不足 3 月 → 不评估；
  基线均值为 0 或当月为 0 → 不触发（不产出误导性阈值）。
"""

import re
from collections import defaultdict
from datetime import date, timedelta
from typing import Dict, List, Optional, Tuple

from sqlalchemy import func
from sqlalchemy.orm import Session

from app.models import Category, Transaction


def month_add(year: int, month: int, delta: int) -> Tuple[int, int]:
    """返回 (year, month) 平移 delta 个月后的月份（delta 可为负、可跨年）。"""
    total = year * 12 + (month - 1) + delta
    return total // 12, total % 12 + 1


def month_key(year: int, month: int) -> str:
    """月份键 'YYYY-MM'（请求参数与趋势序列共用）。"""
    return f"{year:04d}-{month:02d}"


def default_month_key(today: Optional[date] = None) -> str:
    """最近已完成自然月 = 当前自然月的上一月（当月未完，永不默认）。"""
    today = today or date.today()
    y, m = month_add(today.year, today.month, -1)
    return month_key(y, m)


def _parse_month(month: str) -> Tuple[int, int]:
    """严格校验月份参数 'YYYY-MM'（两位月）并返回 (year, month)；非法抛 ValueError。"""
    if not re.fullmatch(r"\d{4}-(0[1-9]|1[0-2])", month or ""):
        raise ValueError("月份格式须为 YYYY-MM")
    return int(month[:4]), int(month[5:])


def _last_day(year: int, month: int) -> date:
    """该自然月最后一天（下月 1 日前移一天）。"""
    y, m = month_add(year, month, 1)
    return date(y, m, 1) - timedelta(days=1)


def _top_index(session: Session):
    """建叶子类目 id → 一级类目 映射（类目删除受保护，叶子必挂一级）。"""
    cats = session.query(Category).all()
    tops = {c.id: c for c in cats if c.parent_id is None}
    leaf_to_top = {
        c.id: tops[c.parent_id] for c in cats if c.parent_id is not None and c.parent_id in tops
    }
    return leaf_to_top, tops


def _sum_range(session: Session, begin: date, end: date, leaf_to_top: Dict[str, Category]):
    """统计 [begin, end]（闭区间）内交易：两向合计 + 按一级类目（top）的两向聚合。

    金额只做整数（分）累加；tx_type 与叶子所属 kind 由入库校验保证一致。
    """
    expense_total = 0
    income_total = 0
    by_top = {"expense": defaultdict(int), "income": defaultdict(int)}
    rows = (
        session.query(Transaction)
        .filter(Transaction.tx_date >= begin, Transaction.tx_date <= end)
        .all()
    )
    for tx in rows:
        top = leaf_to_top[tx.category_id]
        by_top[tx.tx_type][top.id] += tx.amount
        if tx.tx_type == "expense":
            expense_total += tx.amount
        else:
            income_total += tx.amount
    return expense_total, income_total, by_top


def _category_list(totals_map: Dict[str, int], kind_total: int, tops: Dict[str, Category]) -> List[dict]:
    """一级类目汇总列表（按树 sort_order 升序）；占比 share_pct 为展示衍生值（保留 1 位百分数）。"""
    if kind_total == 0:
        return []
    items = []
    for top_id, amount in totals_map.items():
        top = tops[top_id]
        items.append(
            {
                "id": top.id,
                "name": top.name,
                "amount": amount,
                "share_pct": round(amount / kind_total * 100, 1),
            }
        )
    items.sort(key=lambda it: tops[it["id"]].sort_order)
    return items


def _side_comparison(this_total: int, last_total: int, side_name: str) -> dict:
    """单侧环比：仅当状态为已完成月且上月合计 > 0 时可比（上月为 0/不存在 → 明确不可比）。"""
    if last_total == 0:
        return {
            "this": this_total,
            "last": last_total,
            "comparable": False,
            "pct": None,
            "reason": f"上月无{side_name}数据，不可比",
        }
    return {
        "this": this_total,
        "last": last_total,
        "comparable": True,
        "pct": round((this_total - last_total) / last_total * 100, 2),
        "reason": None,
    }


def build_monthly_report(
    session: Session,
    month: Optional[str] = None,
    today: Optional[date] = None,
) -> dict:
    """构建一份月度报告（确定性、金额单位分）。

    参数：
        session 数据库会话；month 'YYYY-MM'（None → 默认最近已完成自然月）；
        today 参考日期（测试注入固定值保证确定性；None → 真实当天）。
    返回：
        {
          month, is_partial, as_of,                     # 目标月与部分月标记（as_of 仅部分月给 "YYYY-MM-DD"）
          expense_total, income_total,                  # 分列合计（分）
          expense_by_category, income_by_category,      # 一级类目汇总：[{id,name,amount,share_pct}] 树序
          trend,                                        # 近 12 个自然月（含目标月）[{month,expense,income}] 升序，空月记 0
          comparison,                                   # {applicable, reason, expense:{...}, income:{...}}
        }
    异常：ValueError —— month 格式非法。
    关键语义：
        - 统计上界统一 min(目标月末日, today)：部分月即"数据截至今日"，未来日期不入当月统计；
        - 环比仅对已完成月计算；部分月/未来月 applicable=False 并给出原因；
        - 上月合计为 0（含上月无任何交易）→ 该侧 comparable=False，不产出误导百分比。
    """
    today = today or date.today()
    current = (today.year, today.month)
    month = month or default_month_key(today)
    year, mon = _parse_month(month)
    target = (year, mon)

    if target < current:
        status = "completed"
    elif target == current:
        status = "partial"
    else:
        status = "future"

    leaf_to_top, tops = _top_index(session)

    start = date(year, mon, 1)
    end = min(_last_day(year, mon), today)  # 部分月"数据截至今日"；未来月区间为空
    expense_total, income_total, by_top = _sum_range(session, start, end, leaf_to_top)

    # 环比：仅已完成月需要上月合计（上月必为完整历史月，窗口不截 today）。
    last_expense = last_income = 0
    if status == "completed":
        prev_y, prev_m = month_add(year, mon, -1)
        last_expense, last_income, _ = _sum_range(
            session, date(prev_y, prev_m, 1), _last_day(prev_y, prev_m), leaf_to_top
        )

    # 近 12 个自然月趋势（含目标月，升序；目标月为部分月时该月如实展示截至 today 的数据）。
    first_y, first_m = month_add(year, mon, -11)
    trend_start = date(first_y, first_m, 1)
    trend_end = min(_last_day(year, mon), today)
    bucket: Dict[Tuple[int, int], Dict[str, int]] = {}
    rows = (
        session.query(Transaction)
        .filter(Transaction.tx_date >= trend_start, Transaction.tx_date <= trend_end)
        .all()
    )
    for tx in rows:
        key = (tx.tx_date.year, tx.tx_date.month)
        b = bucket.setdefault(key, {"expense": 0, "income": 0})
        b[tx.tx_type] += tx.amount
    trend = []
    yy, mm = first_y, first_m
    for _ in range(12):
        b = bucket.get((yy, mm), {"expense": 0, "income": 0})
        trend.append({"month": month_key(yy, mm), "expense": b["expense"], "income": b["income"]})
        yy, mm = month_add(yy, mm, 1)

    applicable = status == "completed"
    if applicable:
        reason = None
    elif status == "partial":
        reason = "目标月为部分月（数据截至今日），不做环比"
    else:
        reason = "目标月尚未开始，不做环比"

    return {
        "month": month_key(year, mon),
        "is_partial": status == "partial",
        "as_of": today.isoformat() if status == "partial" else None,
        "expense_total": expense_total,
        "income_total": income_total,
        "expense_by_category": _category_list(by_top["expense"], expense_total, tops),
        "income_by_category": _category_list(by_top["income"], income_total, tops),
        "trend": trend,
        "comparison": {
            "applicable": applicable,
            "reason": reason,
            "expense": _side_comparison(expense_total, last_expense, "支出"),
            "income": _side_comparison(income_total, last_income, "收入"),
        },
    }


def alert_monthly_categories(
    session: Session,
    month: Optional[str] = None,
    today: Optional[date] = None,
    n: float = 2.0,
) -> dict:
    """月度异常提醒（Stage 4.2）：支出一级类目当月合计 > N × 前 3 个完整自然月月均值 → 提醒。

    参数：
        session 数据库会话；month 'YYYY-MM'（None → 默认最近已完成自然月，与报告同月）；
        today 参考日期（测试注入固定值保证确定性；None → 真实当天）；
        n 倍数阈值（默认 2.0，参数化保持）。
    返回：
        {
          month, is_partial, threshold_n, evaluated, reason,
          alerts: [ {category_id, category_name, month_total, baseline_avg, ratio, n} ],
          notes:  [ {category_id, category_name, reason} ],
        }
    异常：ValueError —— month 格式非法、n 非正数。
    关键语义（口径 v0.2，冻结）：
        - 目标月 = 报告同月；仅**已完成自然月**评估；部分月/未来月 → evaluated=False + reason；
        - 只检查支出一级类目（收入不参与）；
        - 基线 = 前 3 个完整自然月该一级类目合计 / 3（月均值）；
        - 历史不足：账本最早交易月晚于基线首月 → 不足 3 个完整历史月 → 不评估（全局）；
        - 当月合计为 0 → 不报（无提醒价值，也不提示）；
        - 基线均值为 0（前 3 月该类无支出）但当月 > 0 → 不触发，notes 提示（宁缺勿错）；
        - 触发判定用整数比较 month_total×3 > n×base_total，避免浮点除法误差；
        - ratio/baseline_avg 为展示衍生值（round），不产出误导性百分比/阈值。
    """
    today = today or date.today()
    current = (today.year, today.month)
    month = month or default_month_key(today)
    year, mon = _parse_month(month)
    target = (year, mon)
    if not (isinstance(n, (int, float)) and n > 0):
        raise ValueError("N 必须为正数")

    def _skip(reason: str) -> dict:
        """不评估的返回骨架（evaluated=False，alerts/notes 恒空）。"""
        return {
            "month": month_key(year, mon),
            "is_partial": target == current,
            "threshold_n": float(n),
            "evaluated": False,
            "reason": reason,
            "alerts": [],
            "notes": [],
        }

    if target > current:
        return _skip("目标月尚未开始，不做异常提醒")
    if target == current:
        return _skip("目标月为部分月（数据截至今日），不做异常提醒")

    # 历史充分性（账本起点）：目标月往前须有 3 个完整的账本自然月（基线首月 = 目标月 − 3）。
    earliest = session.query(func.min(Transaction.tx_date)).scalar()
    if earliest is None:
        return _skip("账本无交易数据，暂不预警")
    base_first_y, base_first_m = month_add(year, mon, -3)
    if (earliest.year, earliest.month) > (base_first_y, base_first_m):
        return _skip("账本历史不足 3 个完整自然月，暂不预警")

    # 一次窗口查询：基线首月 1 日 .. 目标月末（目标为已完成月，其末日必早于 today），
    # 只取支出，按 (年,月) × 一级类目聚合。
    leaf_to_top, tops = _top_index(session)
    expense_tops = [
        c for c in tops.values() if c.parent_id is None and c.kind == "expense"
    ]
    expense_tops.sort(key=lambda c: c.sort_order)

    win_start = date(base_first_y, base_first_m, 1)
    win_end = _last_day(year, mon)
    agg: Dict[Tuple[int, int], Dict[str, int]] = defaultdict(lambda: defaultdict(int))
    rows = (
        session.query(Transaction)
        .filter(Transaction.tx_date >= win_start, Transaction.tx_date <= win_end)
        .all()
    )
    for tx in rows:
        if tx.tx_type != "expense":
            continue
        top = leaf_to_top[tx.category_id]
        agg[(tx.tx_date.year, tx.tx_date.month)][top.id] += tx.amount

    base_keys = []
    yy, mm = base_first_y, base_first_m
    for _ in range(3):
        base_keys.append((yy, mm))
        yy, mm = month_add(yy, mm, 1)
    target_key = (year, mon)

    alerts: List[dict] = []
    notes: List[dict] = []
    for top in expense_tops:
        month_amount = agg[target_key].get(top.id, 0)
        if month_amount == 0:
            continue  # 当月为 0 → 不报
        base_total = sum(agg[k].get(top.id, 0) for k in base_keys)
        if base_total == 0:
            # 基线均值为 0：历史无该类支出，除零无意义 → 不触发，提示而非猜测阈值。
            notes.append(
                {
                    "category_id": top.id,
                    "category_name": top.name,
                    "reason": "该类近 3 月无支出，暂不预警",
                }
            )
            continue
        # 触发判定：month_amount > n × (base_total/3) ⇔ month_amount×3 > n×base_total（整数侧，无浮点误差）。
        if month_amount * 3 > n * base_total:
            alerts.append(
                {
                    "category_id": top.id,
                    "category_name": top.name,
                    "month_total": month_amount,
                    "baseline_avg": round(base_total / 3, 2),
                    "ratio": round(month_amount * 3 / base_total, 2),
                    "n": float(n),
                }
            )
    alerts.sort(key=lambda a: a["ratio"], reverse=True)  # 最异常在前

    return {
        "month": month_key(year, mon),
        "is_partial": False,
        "threshold_n": float(n),
        "evaluated": True,
        "reason": None,
        "alerts": alerts,
        "notes": notes,
    }

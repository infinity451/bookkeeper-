"""Stage 5 预算服务（app/services/budget.py）：5.1 设置/读取 + 5.2 当月进度。

职责：
- 5.1：预算（总 / 一级支出类目）的设置与读取——scope 校验、金额校验、覆盖更新、
  "类目已删除"悬空标记；
- 5.2：当月预算进度（确定性）——已支出 / 剩余 / 使用率 / 超支判定。
依赖边界：依赖 app.models（Budget / Category / Transaction）与 SQLAlchemy Session；不依赖页面层。
业务链路位置：阶段 5 预算功能的唯一数据入口（5.3 页面、5.4 建议的数据源）。
关键约束（STAGE5-PLAN v0.3 冻结口径）：
- scope_type ∈ {total, category}；total 恒 category_id=NULL 且**全局仅 1 条**（服务层 upsert 保证）；
- category 只能引用 **expense 一级类目**；收入一级 / 叶子 / 不存在类目 → ValueError；
- amount_cents 为整数分且必须 > 0（0、负数、浮点、字符串一律拒绝，不静默转换）；
- 同一 scope 重复设置 = **覆盖更新**（不新增行）；"未设置预算" ≠ "预算为 0"；
- category_id FK 为 ON DELETE SET NULL：被引用一级类目删除后**记录保留、category_id 变 NULL**，
  读取时归入 `orphans` 并标记 `category_deleted=True`（不参与正常分类预算计算）；
- **不扩展** Stage 0/1 删除保护（删除类目是否被预算引用不影响删除判定）；
- 进度：周期 = 自然月、窗口 = 当月 1 日..today；金额整数分确定性累加；收入不参与；
  分类预算含其全部二级叶子；剩余可负；使用率为展示衍生值（round 1 位，预算 ≤0 时 None）；
  超支 = 已支出 **严格大于** 预算；未设置预算不计算不预警；orphan 不参与。
"""

from calendar import monthrange
from collections import defaultdict
from datetime import date
from typing import Dict, List, Optional

from sqlalchemy.orm import Session

from app.models import Budget, Category, Transaction
from app.services import llm as llm_svc

SCOPE_TOTAL = "total"
SCOPE_CATEGORY = "category"


def _validate_amount(amount_cents: int) -> None:
    """额度校验：必须为 > 0 的整数分（拒绝 bool/float/str/0/负数）。"""
    if isinstance(amount_cents, bool) or not isinstance(amount_cents, int) or amount_cents <= 0:
        raise ValueError("预算金额必须为大于 0 的整数（分）")


def set_budget(
    session: Session,
    scope_type: str,
    amount_cents: int,
    category_id: Optional[str] = None,
) -> Budget:
    """设置/覆盖一条预算（总或一级支出类目）。

    参数：
        session 数据库会话；scope_type 'total'|'category'；amount_cents 整数分且 > 0；
        category_id —— scope_type='category' 时必填，必须为现有 **expense 一级类目**；
                       scope_type='total' 时必须为 None。
    返回：已提交的 Budget（覆盖时返回被更新的同一行）。
    异常：ValueError —— scope_type 非法 / 金额非法 / total 带类目 / category 缺类目 /
          类目不存在 / 类目非一级 / 类目非支出。
    关键语义：同 scope 覆盖更新（不新增行）；total 全局仅 1 条。
    """
    if scope_type not in (SCOPE_TOTAL, SCOPE_CATEGORY):
        raise ValueError("scope_type 必须为 total 或 category")
    _validate_amount(amount_cents)

    if scope_type == SCOPE_TOTAL:
        if category_id is not None:
            raise ValueError("总预算不允许指定类目")
        row = session.query(Budget).filter(Budget.scope_type == SCOPE_TOTAL).first()
    else:
        if not category_id:
            raise ValueError("分类预算必须指定一级类目")
        cat = session.get(Category, category_id)
        if cat is None:
            raise ValueError("类目不存在")
        if cat.parent_id is not None:
            raise ValueError("分类预算只能设置到一级类目")
        if cat.kind != "expense":
            raise ValueError("分类预算只能设置到支出一级类目")
        row = (
            session.query(Budget)
            .filter(Budget.scope_type == SCOPE_CATEGORY, Budget.category_id == category_id)
            .first()
        )

    if row is None:
        row = Budget(scope_type=scope_type, category_id=category_id, amount_cents=amount_cents)
        session.add(row)
    else:
        row.amount_cents = amount_cents  # 覆盖更新：不新增行
    session.commit()
    session.refresh(row)
    return row


def get_budgets(session: Session) -> Dict[str, object]:
    """读取全部预算，按可用性分组。

    返回：
        {
          "total": item | None,      # 总预算（全局仅 1 条；未设置 → None）
          "categories": [item, ...], # 正常分类预算（引用现存 expense 一级类目）
          "orphans": [item, ...],    # 悬空分类预算（类目已删除，category_id 为 NULL）
        }
        item = {"id", "scope_type", "category_id", "category_name", "amount_cents",
                "category_deleted"}
    关键语义：悬空预算**记录保留**但 `category_deleted=True` 且只出现在 `orphans`，
    不参与正常分类预算（5.2 进度计算须跳过）。
    """
    rows = session.query(Budget).order_by(Budget.scope_type, Budget.created_at).all()
    tops = {
        c.id: c
        for c in session.query(Category).filter(Category.parent_id.is_(None)).all()
    }
    total: Optional[dict] = None
    categories: List[dict] = []
    orphans: List[dict] = []
    for b in rows:
        cat = tops.get(b.category_id) if b.category_id else None
        deleted = b.scope_type == SCOPE_CATEGORY and cat is None
        item = {
            "id": b.id,
            "scope_type": b.scope_type,
            "category_id": b.category_id,
            "category_name": cat.name if cat is not None else None,
            "amount_cents": b.amount_cents,
            "category_deleted": deleted,
        }
        if b.scope_type == SCOPE_TOTAL:
            total = item
        elif deleted:
            orphans.append(item)
        else:
            categories.append(item)
    return {"total": total, "categories": categories, "orphans": orphans}


def _leaf_top_index(session: Session) -> Dict[str, str]:
    """叶子类目 id → 一级类目 id 映射（类目删除受保护，叶子必挂一级）。"""
    cats = session.query(Category).all()
    top_ids = {c.id for c in cats if c.parent_id is None}
    return {
        c.id: c.parent_id
        for c in cats
        if c.parent_id is not None and c.parent_id in top_ids
    }


def budget_progress(session: Session, today: Optional[date] = None) -> dict:
    """当月预算进度（确定性；本函数**不写库**）。

    参数：today 参考日期（测试注入固定值保证确定性；None → 真实当天）。
    返回：
        {
          "month": "YYYY-MM", "as_of": "YYYY-MM-DD",
          "total": item | None,          # 总预算进度（未设置 → None，不计算不预警）
          "categories": [item, ...],     # 已设置且正常的分类预算进度
          "orphans": [item, ...],        # 悬空（类目已删除）——只标记、不计算
        }
        item = {"scope_type","category_id","category_name","budget_cents","spent_cents",
                "remaining_cents","usage_pct","over","level"}
    口径（v0.3）：
        - 窗口 = 当月 1 日 .. today（未来日期不入账）；只统计支出（收入不参与）；
        - 已支出：total = 窗口内全部支出；分类 = 该一级类目**含其全部二级叶子**；
        - 剩余 = 预算 − 已支出（可为负）；使用率 = 已支出 ÷ 预算 × 100%（round 1 位；
          预算 ≤0 时 None）；超支 = 已支出 **>** 预算（严格大于）；
        - level（仅展示）：over=超支｜near=使用率 ≥80% 且未超支｜normal=其余；
        - 未设置预算的 scope 不出现；orphan 不参与正常分类预算计算。
    """
    today = today or date.today()
    start = date(today.year, today.month, 1)
    budgets = get_budgets(session)
    leaf_to_top = _leaf_top_index(session)

    rows = (
        session.query(Transaction)
        .filter(
            Transaction.tx_type == "expense",
            Transaction.tx_date >= start,
            Transaction.tx_date <= today,
        )
        .all()
    )
    spent_total = 0
    spent_by_top: Dict[str, int] = defaultdict(int)
    for tx in rows:
        spent_total += tx.amount  # 整数分累加，无浮点
        spent_by_top[leaf_to_top[tx.category_id]] += tx.amount

    def _item(scope_type, category_id, category_name, budget_cents, spent_cents) -> dict:
        remaining = budget_cents - spent_cents
        usage = round(spent_cents / budget_cents * 100, 1) if budget_cents > 0 else None
        over = spent_cents > budget_cents
        if over:
            level = "over"
        elif usage is not None and usage >= 80:
            level = "near"
        else:
            level = "normal"
        return {
            "scope_type": scope_type,
            "category_id": category_id,
            "category_name": category_name,
            "budget_cents": budget_cents,
            "spent_cents": spent_cents,
            "remaining_cents": remaining,
            "usage_pct": usage,
            "over": over,
            "level": level,
        }

    total_item = None
    if budgets["total"] is not None:
        total_item = _item(SCOPE_TOTAL, None, None, budgets["total"]["amount_cents"], spent_total)

    categories: List[dict] = [
        _item(
            SCOPE_CATEGORY,
            c["category_id"],
            c["category_name"],
            c["amount_cents"],
            spent_by_top.get(c["category_id"], 0),
        )
        for c in budgets["categories"]
    ]

    # 悬空预算：记录保留但不计算进度（不参与正常分类预算）。
    orphans: List[dict] = [
        {
            "scope_type": SCOPE_CATEGORY,
            "category_id": None,
            "category_name": None,
            "budget_cents": o["amount_cents"],
            "category_deleted": True,
        }
        for o in budgets["orphans"]
    ]

    return {
        "month": f"{today.year:04d}-{today.month:02d}",
        "as_of": today.isoformat(),
        "total": total_item,
        "categories": categories,
        "orphans": orphans,
    }


# ---------------- 5.4 预算调整建议（服务端聚合摘要 → LLM 只出文本） ----------------

def _yuan_text(cents: int) -> str:
    """分 → 元文本（两位小数，仅展示用；负值保留符号）。"""
    return f"{cents / 100:.2f}"


def _days_left(today: date) -> int:
    """当月剩余天数（不含今天，即明天起到月末的天数）。"""
    return monthrange(today.year, today.month)[1] - today.day


def build_advice_summary(progress: dict, top_n: int = 5) -> dict:
    """把 `budget_progress` 结果压成 LLM 输入摘要（服务端确定性构造）。

    参数：progress = budget_progress() 返回值；top_n 分类条目上限（默认 5）。
    返回：{"month","as_of","days_left","total"|None,"top_categories":[...],"top_n"}
        total = {budget_cents, spent_cents, remaining_cents, usage_pct, over} | None
        top_categories 每项 = {category_name, budget_cents, spent_cents, remaining_cents,
                              usage_pct, over, level}
    关键约束（v0.3 §三）：**只含聚合数字**——不含备注、商户、单笔明细、支付方式、原始账单文本；
    分类条目按「先超支、再使用率降序」取前 top_n；未设置预算的分类不出现；orphan 不出现。
    """
    ordered = sorted(
        progress["categories"],
        key=lambda c: (
            0 if c["over"] else 1,
            -(c["usage_pct"] if c["usage_pct"] is not None else -1.0),
        ),
    )[:top_n]
    total = progress["total"]
    return {
        "month": progress["month"],
        "as_of": progress["as_of"],
        "days_left": _days_left(date.fromisoformat(progress["as_of"])),
        "total": None if total is None else {
            "budget_cents": total["budget_cents"],
            "spent_cents": total["spent_cents"],
            "remaining_cents": total["remaining_cents"],
            "usage_pct": total["usage_pct"],
            "over": total["over"],
        },
        "top_categories": [
            {
                "category_name": c["category_name"],
                "budget_cents": c["budget_cents"],
                "spent_cents": c["spent_cents"],
                "remaining_cents": c["remaining_cents"],
                "usage_pct": c["usage_pct"],
                "over": c["over"],
                "level": c["level"],
            }
            for c in ordered
        ],
        "top_n": top_n,
    }


def format_advice_summary_text(summary: dict) -> str:
    """摘要 dict → 发送给 LLM 的中文文本（确定性格式化；金额服务端换算为元文本）。"""
    lines = [
        f"【当月预算摘要】{summary['month']}（数据截至 {summary['as_of']}，剩余 {summary['days_left']} 天）"
    ]
    t = summary["total"]
    if t is None:
        lines.append("总预算：未设置")
    else:
        usage = f"{t['usage_pct']:g}%" if t["usage_pct"] is not None else "不可计算"
        lines.append(
            f"总预算：{_yuan_text(t['budget_cents'])} 元 ｜ 已支出：{_yuan_text(t['spent_cents'])} 元 ｜ "
            f"剩余：{_yuan_text(t['remaining_cents'])} 元 ｜ 使用率：{usage}"
            + ("（已超支）" if t["over"] else "")
        )
    cats = summary["top_categories"]
    if cats:
        lines.append(f"分类预算（超支优先、使用率从高到低，最多 {summary['top_n']} 项）：")
        for c in cats:
            usage = f"{c['usage_pct']:g}%" if c["usage_pct"] is not None else "不可计算"
            lines.append(
                f"- {c['category_name']}：预算 {_yuan_text(c['budget_cents'])} 元，已支出 "
                f"{_yuan_text(c['spent_cents'])} 元，剩余 {_yuan_text(c['remaining_cents'])} 元，"
                f"使用率 {usage}" + ("（已超支）" if c["over"] else "")
            )
    else:
        lines.append("分类预算：未设置")
    lines.append("（本摘要不含交易明细、备注、商户与支付方式。）")
    return "\n".join(lines)


def budget_advice(
    session: Session,
    today: Optional[date] = None,
    llm_call=None,
) -> dict:
    """生成当月预算调整建议（**只读、不写库**；LLM 只出文本，服务端不解析其中数字）。

    参数：session；today 参考日期（测试注入固定值）；llm_call 可注入（默认真实
        llm.chat_for_budget_advice；测试打桩不联网）。
    返回：
        {"status": "ok"|"empty"|"error", "kind": "budget_advice", "advice": str|None,
         "summary": dict, "summary_text": str|None, "error_code": str|None, "error": str|None}
    关键语义（STAGE5-PLAN v0.3 §三）：
        - 由调用方在用户**显式点击**时触发（服务层不做自动触发/定时）；
        - 输入仅聚合摘要（不含备注/商户/单笔明细/支付方式/账单文本）；
        - LLM 不可用/超时/返回异常 → status=error + error_code（unconfigured/unavailable/
          timeout/bad_response），**不降级编建议**；
        - 未设置任何预算 → status=empty 且**不调用 LLM**；
        - 全程无写库路径（不改预算、不改交易）。
    """
    progress = budget_progress(session, today=today)
    summary = build_advice_summary(progress)
    if progress["total"] is None and not progress["categories"]:
        return {
            "status": "empty",
            "kind": "budget_advice",
            "advice": None,
            "summary": summary,
            "summary_text": None,
            "error_code": None,
            "error": "尚未设置预算，无法生成调整建议",
        }

    summary_text = format_advice_summary_text(summary)
    try:
        data = (llm_call or llm_svc.chat_for_budget_advice)(summary_text)
    except llm_svc.LLMError as exc:
        return {
            "status": "error",
            "kind": "budget_advice",
            "advice": None,
            "summary": summary,
            "summary_text": summary_text,
            "error_code": exc.code,
            "error": str(exc),
        }

    advice = data.get("advice") if isinstance(data, dict) else None
    if not isinstance(advice, str) or not advice.strip():
        return {
            "status": "error",
            "kind": "budget_advice",
            "advice": None,
            "summary": summary,
            "summary_text": summary_text,
            "error_code": "bad_response",
            "error": "模型返回无法解析建议",
        }
    return {
        "status": "ok",
        "kind": "budget_advice",
        "advice": advice.strip(),   # 原样展示；服务端不解析其中数字
        "summary": summary,
        "summary_text": summary_text,
        "error_code": None,
        "error": None,
    }

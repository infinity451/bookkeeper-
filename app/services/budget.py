"""Stage 5.1 预算设置服务（app/services/budget.py）。

职责：预算（总 / 一级支出类目）的设置与读取——scope 校验、金额校验、覆盖更新、
"类目已删除"悬空标记；为 5.2 进度、5.3 页面、5.4 建议提供数据入口。
依赖边界：依赖 app.models（Budget / Category）与 SQLAlchemy Session；不依赖页面层。
业务链路位置：阶段 5 预算功能的唯一数据入口（本文件只做设置/读取，不做进度与超支计算）。
关键约束（STAGE5-PLAN v0.3 冻结口径）：
- scope_type ∈ {total, category}；total 恒 category_id=NULL 且**全局仅 1 条**（服务层 upsert 保证）；
- category 只能引用 **expense 一级类目**；收入一级 / 叶子 / 不存在类目 → ValueError；
- amount_cents 为整数分且必须 > 0（0、负数、浮点、字符串一律拒绝，不静默转换）；
- 同一 scope 重复设置 = **覆盖更新**（不新增行）；"未设置预算" ≠ "预算为 0"；
- category_id FK 为 ON DELETE SET NULL：被引用一级类目删除后**记录保留、category_id 变 NULL**，
  读取时归入 `orphans` 并标记 `category_deleted=True`（不参与正常分类预算计算）；
- **不扩展** Stage 0/1 删除保护（删除类目是否被预算引用不影响删除判定）。
"""

from typing import Dict, List, Optional

from sqlalchemy.orm import Session

from app.models import Budget, Category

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

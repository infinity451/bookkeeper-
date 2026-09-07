"""交易业务服务：创建交易（含自动分类前置）。

职责：承载"新增一笔账"的入库校验与自动分类逻辑，作为记账页/导入流程的统一入库入口。
依赖边界：依赖 app.models、app.services.classify。
业务链路位置：记账（阶段 1.1）入库核心；保证 classification_source 随记录落库。
关键约束：
- 金额必填且 > 0（分）；收支都必须选叶子类目；自动分类先跑规则，未命中须由调用方兜底或报错（不静默错分类）。
- 收入行不允许"自动"（契约，任务 1.4）；收入默认归"收入·其他"由调用方指定。
"""

from datetime import date
from typing import Optional

from sqlalchemy.orm import Session

from app.models import Category, Transaction, UserRule, CLASSIFICATION_SOURCES
from app.services.classify import _classify, detect_merchant


def _ensure_leaf(session: Session, category_id: str, tx_type: str) -> Category:
    """校验类目为叶子且 kind 与交易类型一致；否则抛 ValueError。"""
    cat = session.get(Category, category_id)
    if cat is None:
        raise ValueError("类目不存在")
    if cat.parent_id is None:
        raise ValueError("必须选择叶子类目（二级类目）")
    if cat.kind != tx_type:
        raise ValueError("类目类型与交易类型不一致")
    return cat


def create_transaction(
    session: Session,
    amount: int,
    tx_type: str,
    tx_date: date,
    remark: Optional[str] = None,
    pay_method: str = "其他",
    classification_method: str = "manual",
    category_id: Optional[str] = None,
    fallback_category_id: Optional[str] = None,
    source_override: Optional[str] = None,
) -> Transaction:
    """创建一笔交易：自动分类在入库前完成，classification_source 随记录落库。

    参数：
        amount 金额（分，必为 >0 的整数）；tx_type 'expense'|'income'；tx_date date；
        remark 备注；pay_method 契约固定集；classification_method 'manual'|'auto'；
        category_id —— manual 时必填；auto 命中后由分类结果决定，可为 None；
        fallback_category_id —— auto 未命中时的兜底类目（用户补选或确认归"其他"）；
        source_override —— Stage 3 对话确认入口使用：由调用方显式指定最终分类来源
            （如规则命中经用户确认→builtin_rule；LLM 候选经确认→manual；选"未分类"→unclassified），
            覆盖默认计算；取值须在契约枚举内。
    返回：已提交的 Transaction。
    异常：ValueError —— 金额非法、类目非叶子/类型不一致、auto 未分类且无兜底、source_override 非法。
    关键原因：自动分类未命中时绝不静默错分类（宁可不确定，不记错）。
    """
    if classification_method == "auto":
        result = _classify(session, remark or "", amount, tx_type)
        if result.get("category_id") and result.get("is_unclassified") is False:
            category_id = result["category_id"]
            source = result["source"]
        else:
            # 自动分类未命中：必须由调用方给出兜底类目，否则报错。
            if fallback_category_id is None:
                raise ValueError("自动分类未命中，请补选类目或确认归'其他'")
            category_id = fallback_category_id
            source = "manual"
    else:
        source = "manual"

    if source_override is not None:
        if source_override not in CLASSIFICATION_SOURCES:
            raise ValueError(f"非法分类来源: {source_override}")
        source = source_override

    if category_id is None:
        raise ValueError("必须选择叶子类目")
    if not isinstance(amount, int) or amount <= 0:
        raise ValueError("金额必须为大于 0 的整数（分）")

    cat = _ensure_leaf(session, category_id, tx_type)

    tx = Transaction(
        amount=amount,
        tx_type=tx_type,
        category_id=cat.id,
        tx_date=tx_date,
        remark=remark,
        pay_method=pay_method,
        classification_source=source,
    )
    session.add(tx)
    session.commit()
    session.refresh(tx)
    return tx


def get_transaction(session: Session, tx_id: str) -> Optional[Transaction]:
    """按 id 取单笔交易；不存在返回 None。"""
    return session.get(Transaction, tx_id)


def list_transactions(
    session: Session,
    start: Optional[date] = None,
    end: Optional[date] = None,
    category_id: Optional[str] = None,
    tx_type: Optional[str] = None,
    page: int = 1,
    page_size: int = 20,
):
    """分页查询交易流水（任务 1.2）。

    参数：start/end——日期范围，**闭区间**（>=start 且 <=end，首尾日期都包含）；
        category_id——叶子类目筛选；tx_type——'expense'|'income'；
        page 从 1 起；page_size 每页条数（任务书固定每页 20 条）。
    返回：(items, total, page, pages)——items 按 tx_date 倒序（新→旧），total 为筛选后总数。
    """
    q = session.query(Transaction)
    if start is not None:
        q = q.filter(Transaction.tx_date >= start)
    if end is not None:
        q = q.filter(Transaction.tx_date <= end)
    if category_id:
        q = q.filter(Transaction.category_id == category_id)
    if tx_type in ("expense", "income"):
        q = q.filter(Transaction.tx_type == tx_type)
    total = q.count()
    pages = max(1, (total + page_size - 1) // page_size)
    page = max(1, min(page, pages))
    items = (
        q.order_by(Transaction.tx_date.desc(), Transaction.id.desc())
        .offset((page - 1) * page_size)
        .limit(page_size)
        .all()
    )
    return items, total, page, pages


def update_transaction(
    session: Session,
    tx_id: str,
    amount: int,
    tx_date: date,
    remark: Optional[str] = None,
    pay_method: str = "其他",
    category_id: Optional[str] = None,
    classification_method: str = "manual",
) -> Transaction:
    """编辑一笔交易（任务 1.2「编辑重分类规则」封死）。

    规则：编辑**默认不自动重新分类**——即使改了备注，原 category_id 与 classification_source 保持不变；
        仅当 classification_method='auto'（本编辑中用户明确选择"自动分类"）才重跑规则并更新两字段
        （未命中时保留原两字段，不静默改变，宁可不改也不错改）；
        manual 且用户改选了类目 → 采用新类目并把来源记 manual（用户决定覆盖原规则/来源）。
    返回：更新后的 Transaction。
    异常：ValueError——交易不存在、金额非法、类目非叶子/类型不一致。
    """
    tx = session.get(Transaction, tx_id)
    if tx is None:
        raise ValueError("交易不存在")
    if not isinstance(amount, int) or amount <= 0:
        raise ValueError("金额必须为大于 0 的整数（分）")

    if classification_method == "auto":
        # 明确选择"自动分类"：重跑规则；命中则更新类目与来源，未命中保持原分类（不静默改变）。
        result = _classify(session, remark or "", amount, tx.tx_type)
        if result.get("category_id") and result.get("is_unclassified") is False:
            _ensure_leaf(session, result["category_id"], tx.tx_type)
            tx.category_id = result["category_id"]
            tx.classification_source = result["source"]
    elif category_id is not None:
        cat = _ensure_leaf(session, category_id, tx.tx_type)
        if cat.id != tx.category_id:
            # 用户在本编辑中改选类目 = 用户决定；原自动来源作废，记 manual。
            old_source = tx.classification_source
            tx.category_id = cat.id
            tx.classification_source = "manual"
            # 纠错学习（防误学）：仅"原分类确实来自规则引擎（builtin/user_rule）且被推翻"才学；
            # 且须能从原备注识别内置商户（此刻 tx.remark 仍是编辑前原值，尚未被下方覆盖）。
            if old_source in ("builtin_rule", "user_rule"):
                merchant = detect_merchant(tx.remark or "")
                if merchant is not None:
                    upsert_user_rule(session, merchant, cat.id)
        # 类目未变：仅改备注/金额/日期等 → 默认不重分类，两字段保持原样。

    tx.amount = amount
    tx.tx_date = tx_date
    tx.remark = remark
    tx.pay_method = pay_method
    session.commit()
    session.refresh(tx)
    return tx


def delete_transaction(session: Session, tx_id: str) -> bool:
    """删除一笔交易。

    返回：True=删除成功；False=交易不存在（调用方给出可读提示）。
    """
    tx = session.get(Transaction, tx_id)
    if tx is None:
        return False
    session.delete(tx)
    session.commit()
    return True


def upsert_user_rule(session: Session, merchant_token: str, category_id: str) -> UserRule:
    """写入/覆盖一条用户纠错规则（任务 1.4）。

    防误学约束由调用方保证（仅规则引擎产生过分类且被用户改类目推翻时才调用本函数）。
    关键约束：merchant_token 唯一——同一商户再次纠正时**覆盖更新**（不新增行），
    因此"改 A→改回 B"始终保留**最近一次**用户决定。
    返回：最新 UserRule。
    """
    rule = session.query(UserRule).filter(
        UserRule.merchant_token == merchant_token
    ).first()
    if rule is None:
        rule = UserRule(merchant_token=merchant_token, category_id=category_id)
        session.add(rule)
    else:
        rule.category_id = category_id
    session.commit()
    session.refresh(rule)
    return rule

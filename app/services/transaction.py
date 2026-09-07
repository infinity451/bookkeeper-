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

from app.models import Category, Transaction
from app.services.classify import _classify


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
) -> Transaction:
    """创建一笔交易：自动分类在入库前完成，classification_source 随记录落库。

    参数：
        amount 金额（分，必为 >0 的整数）；tx_type 'expense'|'income'；tx_date date；
        remark 备注；pay_method 契约固定集；classification_method 'manual'|'auto'；
        category_id —— manual 时必填；auto 命中后由分类结果决定，可为 None；
        fallback_category_id —— auto 未命中时的兜底类目（用户补选或确认归"其他"）。
    返回：已提交的 Transaction。
    异常：ValueError —— 金额非法、类目非叶子/类型不一致、auto 未分类且无兜底。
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

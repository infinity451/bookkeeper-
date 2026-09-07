"""规则分类引擎（阶段 1 完整实现；阶段 0 先提供内置规则库结构供类目删除保护引用）。

职责：对支出备注做关键词规则匹配，返回可解释的分类结果。
主要入口：classify(remark, amount, tx_type) -> dict。
依赖边界：依赖 app.models（查询类目）；被记账流程/导入流程调用，未来被阶段 3 LLM 作为第一优先候选。
业务链路位置：账本"自动分类"核心服务。
设计要点：
- 只对支出方向处理；收入由调用方决定（默认收入·其他，不做自动命中）。
- 匹配基于归一化后的备注子串；优先级 user_rule > builtin_rule；builtin 内更长关键词优先；
  等长歧义（命中不同类目）→ 返回未分类，不随机选择（宁可不确定，不记错）。
- 内置规则库的构成与时间线须记 PROGRESS；以 samples/ 判卷样本为输入属红线（禁止）；
  判卷样本注入前规则库冻结并 git commit（基线）。

阶段说明：本文件当前为最小骨架——提供内置规则库数据结构与引用集合函数，供阶段 0.1
类目删除保护判断"被内置规则库引用"；classify() 的完整匹配逻辑在阶段 1.3 实现并测试。
"""

from typing import Any, Dict, List, Set

# 内置规则库：每条规则 = {"keywords": 命中关键词列表, "category_path": [一级类目名, 二级(叶子)类目名]}
# 阶段 0 提供一个最小可测集，用于删除保护引用检查；阶段 1.3 按任务书充实并校正准确率。
BUILTIN_RULES: List[Dict[str, Any]] = [
    {"keywords": ["美团", "饿了么"], "category_path": ["餐饮", "外卖"]},
    {"keywords": ["滴滴", "高德打车"], "category_path": ["交通", "打车"]},
]


def get_builtin_rule_category_ids(session) -> Set[str]:
    """解析内置规则库引用的叶子类目 id 集合。

    用途：供类目删除保护判断"是否被内置规则库引用"。
    实现思路：每条规则的 category_path 描述"一级名/二级名"，此处沿树定位到叶子类目。
    关键约束：仅返回真实存在且为叶子（二级）的类目 id；解析不到则忽略，不阻塞删除。
    """
    from app.models import Category

    ids: Set[str] = set()
    for rule in BUILTIN_RULES:
        top_name, leaf_name = rule["category_path"]
        top = (
            session.query(Category)
            .filter(Category.name == top_name, Category.parent_id.is_(None))
            .first()
        )
        if top is None:
            continue
        leaf = (
            session.query(Category)
            .filter(
                Category.name == leaf_name,
                Category.parent_id == top.id,
            )
            .first()
        )
        if leaf is not None:
            ids.add(leaf.id)
    return ids


def classify(remark: str, amount: int, tx_type: str) -> dict:
    """按备注对交易做规则分类（签名/返回与公共契约一致）。

    参数：remark 交易备注；amount 金额（整数分，当前版本不参与分类，为将来扩展预留）；
        tx_type 'expense'|'income'。
    返回：{"category_id": str|None, "hit_rule": str|None, "source": str, "is_unclassified": bool}。
    阶段说明：完整匹配逻辑在阶段 1.3 实现并测试；当前占位——income 按契约返回"引擎未处理"，
        仅当 tx_type 为 income 时给出符合契约的占位返回，expense 逻辑待阶段 1.3 实现。
    """
    if tx_type == "income":
        return {
            "category_id": None,
            "hit_rule": None,
            "source": "unclassified",
            "is_unclassified": False,
        }
    # 阶段 1.3 在此实现支出方向的归一化 + 子串匹配 + 优先级 + 歧义→未分类。
    raise NotImplementedError("支出方向规则分类将在阶段 1.3 实现")

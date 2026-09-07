"""规则分类引擎（只对支出方向）。

职责：基于备注对支出做关键词规则匹配，返回可解释的分类结果。
主要入口：classify(remark, amount, tx_type) -> dict（公共契约签名，内部自建会话）；
        为便于业务/测试复用同会话，核心逻辑在 _classify(session, ...)，供记账流程同一事务调用。
依赖边界：依赖 app.models（Category/UserRule）与 app.db（SessionLocal）。
业务链路位置：账本"自动分类"核心服务；收入由调用方决定（默认收入·其他，不做自动命中）。
设计要点：
- 归一化（去首尾空白、全角转半角、常见标点统一、英文字母转小写）+ 子串匹配。
- 优先级 user_rule > builtin_rule；builtin 内更长关键词优先。
- 同一优先级出现多个等长、命中不同类目的关键词 → 判定歧义，返回未分类（不随机）。
  理由：宁可不确定，不记错（任务书总原则）。
- 金额参数当前版本不参与分类（为将来扩展预留）。
内置规则库红线：构成/时间线记 PROGRESS；不得以 samples/ 判卷样本为输入；冻结后不得为提分修改。
"""

import re
import unicodedata
from typing import Any, Dict, List, Optional, Sequence, Set, Tuple

# 内置规则库：每条规则 = {"keywords": 命中关键词列表, "category_path": [一级类目名, 二级(叶子)类目名]}
# 阶段 0/1.1 提供基础集（供记账页自动分类与删除保护引用）；阶段 1.3 按要求扩充别名/平台/品牌词并校正准确率。
# 每条规则：merchant=商户名（识别维度），keywords=匹配该商户的具体关键词/别名，
# category_path=[一级类目名, 二级(叶子)类目名]（分类维度）。商户与分类在此显式分离。
BUILTIN_RULES: List[Dict[str, Any]] = [
    {"merchant": "美团", "keywords": ["美团", "美团外卖"], "category_path": ["餐饮", "外卖"]},
    {"merchant": "饿了么", "keywords": ["饿了么"], "category_path": ["餐饮", "外卖"]},
    {"merchant": "星巴克", "keywords": ["星巴克"], "category_path": ["餐饮", "咖啡奶茶"]},
    {"merchant": "滴滴", "keywords": ["滴滴", "滴滴出行", "滴滴打车"], "category_path": ["交通出行", "打车"]},
    {"merchant": "高德打车", "keywords": ["高德打车"], "category_path": ["交通出行", "打车"]},
    {"merchant": "京东", "keywords": ["京东"], "category_path": ["购物消费", "数码家电"]},
]


def normalize(text: Optional[str]) -> str:
    """归一化备注/关键词：去首尾空白、全角转半角、常见标点统一、英文字母转小写。

    作用：让不同书写形式的同一商户名（如"美团"全角/半角、大小写等）能统一匹配。
    实现思路：unicodedata NFKC 转半角（覆盖全角字母数字/标点），再统一常见中文标点为空格，
    合并连续空白，最终整体转小写并去首尾空白。
    """
    if not text:
        return ""
    text = unicodedata.normalize("NFKC", text).strip().lower()
    # 常见标点统一为空格（半角 + 全角），避免标点影响子串连续匹配。
    text = re.sub(r"[,.:;!?()\[\]{}<>…—\-·。、，！？；：()【】《》“”‘’]", " ", text)
    text = re.sub(r"\s+", " ", text)
    return text.strip()


def _resolve_path(session, path: Sequence[str]) -> Optional[str]:
    """沿"一级名/二级名"路径定位叶子类目 id；定位不到返回 None（不阻塞分类）。"""
    from app.models import Category

    top = (
        session.query(Category)
        .filter(Category.name == path[0], Category.parent_id.is_(None))
        .first()
    )
    if top is None:
        return None
    leaf = (
        session.query(Category)
        .filter(Category.name == path[1], Category.parent_id == top.id)
        .first()
    )
    return leaf.id if leaf is not None else None


def get_builtin_rule_category_ids(session) -> Set[str]:
    """解析内置规则库引用的叶子类目 id 集合（供类目删除保护判断"被内置规则库引用"）。"""
    ids: Set[str] = set()
    for rule in BUILTIN_RULES:
        lid = _resolve_path(session, rule["category_path"])
        if lid is not None:
            ids.add(lid)
    return ids


def _match_user_rule(session, norm: str) -> Optional[Tuple[str, str]]:
    """匹配用户纠错规则（user_rule，优先级最高）。

    返回 (命中的 merchant_token, 目标类目 id)；存在命中不同类目的多条用户规则时返回 None（视为歧义）。
    """
    from app.models import UserRule

    matches: List[Tuple[str, str]] = []
    for rule in session.query(UserRule).all():
        token = normalize(rule.merchant_token)
        if token and token in norm:
            matches.append((token, rule.category_id))
    if not matches:
        return None
    cat_ids = {c for _, c in matches}
    if len(cat_ids) == 1:
        return matches[0]
    return None  # 多用户规则命中不同类目 → 歧义，不随机


def _match_builtin(session, norm: str) -> Optional[Tuple[str, str]]:
    """匹配内置规则库（builtin_rule）。

    返回 (命中关键词, 目标类目 id)。规则：更长关键词优先；出现等长、命中不同类目的关键词 → 视为歧义返回 None。
    """
    matches: List[Tuple[str, str]] = []  # (normalized 关键词, 类目 id)
    for rule in BUILTIN_RULES:
        leaf_id = _resolve_path(session, rule["category_path"])
        if leaf_id is None:
            continue
        for kw in rule["keywords"]:
            nk = normalize(kw)
            if nk and nk in norm:
                matches.append((nk, leaf_id))
    if not matches:
        return None
    max_len = max(len(k) for k, _ in matches)
    top = [(k, c) for k, c in matches if len(k) == max_len]
    cat_ids = {c for _, c in top}
    if len(cat_ids) == 1:
        return top[0]
    return None  # 等长歧义：命中不同类目，不随机


def _classify(session, remark: str, amount: int, tx_type: str) -> dict:
    """分类核心（接受会话，供记账流程同一事务调用）。

    语义与返回结构见 classify()；此处不自行建会话。
    """
    if tx_type == "income":
        # 契约：引擎不处理收入，返回"未分类"且 is_unclassified=False（语义=引擎未处理收入）。
        return {
            "category_id": None,
            "hit_rule": None,
            "source": "unclassified",
            "is_unclassified": False,
        }

    norm = normalize(remark)
    if not norm:
        return {"category_id": None, "hit_rule": None, "source": "unclassified", "is_unclassified": True}

    # user_rule 优先
    ur = _match_user_rule(session, norm)
    if ur is not None:
        return {"category_id": ur[1], "hit_rule": ur[0], "source": "user_rule", "is_unclassified": False}

    # builtin_rule
    br = _match_builtin(session, norm)
    if br is not None:
        return {"category_id": br[1], "hit_rule": br[0], "source": "builtin_rule", "is_unclassified": False}

    # 未命中 / 歧义
    return {"category_id": None, "hit_rule": None, "source": "unclassified", "is_unclassified": True}


def classify(remark: str, amount: int, tx_type: str) -> dict:
    """按备注对交易做规则分类（公共契约签名与返回结构）。

    参数：remark 交易备注；amount 金额（整数分，当前版本不参与分类，为将来扩展预留）；
        tx_type 'expense'|'income'。
    返回：{"category_id": str|None, "hit_rule": str|None, "source": str, "is_unclassified": bool}。
        source ∈ {builtin_rule, user_rule, unclassified}；hit_rule = 实际命中的关键词字符串。
        金额为将来扩展预留，当前规则仅基于备注（任务书契约）。
    说明：本函数为新会话入口（按契约签名不接收 session）；业务/测试如需同会话，
        请直接调用 _classify(session, ...)。
    """
    from app.db import SessionLocal

    with SessionLocal() as session:
        return _classify(session, remark, amount, tx_type)

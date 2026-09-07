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
# 规则库中立性：本库为执行者按常识自建（非 samples/ 判卷样本输入），构成与时间线见 PROGRESS；
# 判卷样本注入前冻结并 git commit（基线），冻结后不得为提分修改。
BUILTIN_RULES: List[Dict[str, Any]] = [
    # ---- 餐饮 ----
    {"merchant": "美团", "keywords": ["美团外卖", "美团"], "category_path": ["餐饮", "外卖"]},
    {"merchant": "饿了么", "keywords": ["饿了么"], "category_path": ["餐饮", "外卖"]},
    {"merchant": "肯德基", "keywords": ["肯德基", "kfc"], "category_path": ["餐饮", "三餐"]},
    {"merchant": "麦当劳", "keywords": ["麦当劳", "金拱门"], "category_path": ["餐饮", "三餐"]},
    {"merchant": "汉堡王", "keywords": ["汉堡王"], "category_path": ["餐饮", "三餐"]},
    {"merchant": "沙县小吃", "keywords": ["沙县小吃"], "category_path": ["餐饮", "三餐"]},
    {"merchant": "兰州拉面", "keywords": ["兰州拉面"], "category_path": ["餐饮", "三餐"]},
    {"merchant": "老乡鸡", "keywords": ["老乡鸡"], "category_path": ["餐饮", "三餐"]},
    {"merchant": "星巴克", "keywords": ["星巴克", "starbucks"], "category_path": ["餐饮", "咖啡奶茶"]},
    {"merchant": "瑞幸咖啡", "keywords": ["瑞幸"], "category_path": ["餐饮", "咖啡奶茶"]},
    {"merchant": "喜茶", "keywords": ["喜茶"], "category_path": ["餐饮", "咖啡奶茶"]},
    {"merchant": "奈雪的茶", "keywords": ["奈雪"], "category_path": ["餐饮", "咖啡奶茶"]},
    {"merchant": "蜜雪冰城", "keywords": ["蜜雪冰城"], "category_path": ["餐饮", "咖啡奶茶"]},
    {"merchant": "古茗", "keywords": ["古茗"], "category_path": ["餐饮", "咖啡奶茶"]},
    {"merchant": "海底捞", "keywords": ["海底捞"], "category_path": ["餐饮", "聚餐"]},
    {"merchant": "小龙坎", "keywords": ["小龙坎"], "category_path": ["餐饮", "聚餐"]},
    {"merchant": "巴奴火锅", "keywords": ["巴奴"], "category_path": ["餐饮", "聚餐"]},
    {"merchant": "外婆家", "keywords": ["外婆家"], "category_path": ["餐饮", "聚餐"]},
    {"merchant": "叮咚买菜", "keywords": ["叮咚买菜"], "category_path": ["餐饮", "买菜"]},
    {"merchant": "盒马鲜生", "keywords": ["盒马"], "category_path": ["餐饮", "买菜"]},
    {"merchant": "朴朴超市", "keywords": ["朴朴"], "category_path": ["餐饮", "买菜"]},
    {"merchant": "良品铺子", "keywords": ["良品铺子"], "category_path": ["餐饮", "零食饮料"]},
    {"merchant": "三只松鼠", "keywords": ["三只松鼠"], "category_path": ["餐饮", "零食饮料"]},
    {"merchant": "百草味", "keywords": ["百草味"], "category_path": ["餐饮", "零食饮料"]},
    # ---- 交通出行 ----
    {"merchant": "滴滴", "keywords": ["滴滴出行", "滴滴打车", "滴滴"], "category_path": ["交通出行", "打车"]},
    {"merchant": "高德打车", "keywords": ["高德打车"], "category_path": ["交通出行", "打车"]},
    {"merchant": "T3出行", "keywords": ["t3出行"], "category_path": ["交通出行", "打车"]},
    {"merchant": "曹操出行", "keywords": ["曹操出行"], "category_path": ["交通出行", "打车"]},
    {"merchant": "花小猪", "keywords": ["花小猪"], "category_path": ["交通出行", "打车"]},
    {"merchant": "共享单车", "keywords": ["哈啰单车", "哈啰出行", "青桔单车", "美团单车"], "category_path": ["交通出行", "公共交通"]},
    {"merchant": "公共交通", "keywords": ["地铁", "公交车", "公交", "有轨电车"], "category_path": ["交通出行", "公共交通"]},
    {"merchant": "12306", "keywords": ["12306", "铁路12306"], "category_path": ["交通出行", "火车飞机"]},
    {"merchant": "国航", "keywords": ["中国国航", "国航"], "category_path": ["交通出行", "火车飞机"]},
    {"merchant": "南航", "keywords": ["南方航空", "南航"], "category_path": ["交通出行", "火车飞机"]},
    {"merchant": "东航", "keywords": ["东方航空", "东航"], "category_path": ["交通出行", "火车飞机"]},
    {"merchant": "春秋航空", "keywords": ["春秋航空"], "category_path": ["交通出行", "火车飞机"]},
    {"merchant": "中石化", "keywords": ["中石化", "中国石化"], "category_path": ["交通出行", "加油"]},
    {"merchant": "中石油", "keywords": ["中石油", "中国石油"], "category_path": ["交通出行", "加油"]},
    {"merchant": "壳牌", "keywords": ["壳牌"], "category_path": ["交通出行", "加油"]},
    {"merchant": "途虎养车", "keywords": ["途虎"], "category_path": ["交通出行", "车辆"]},
    {"merchant": "洗车", "keywords": ["洗车"], "category_path": ["交通出行", "车辆"]},
    {"merchant": "停车缴费", "keywords": ["停车费", "停车缴费", "停车场"], "category_path": ["交通出行", "停车"]},
    # ---- 购物消费 ----
    {"merchant": "京东", "keywords": ["京东商城", "京东"], "category_path": ["购物消费", "数码家电"]},
    {"merchant": "华为商城", "keywords": ["华为商城", "华为官网"], "category_path": ["购物消费", "数码家电"]},
    {"merchant": "小米商城", "keywords": ["小米商城", "小米官网"], "category_path": ["购物消费", "数码家电"]},
    {"merchant": "苏宁易购", "keywords": ["苏宁"], "category_path": ["购物消费", "数码家电"]},
    {"merchant": "优衣库", "keywords": ["优衣库", "uniqlo"], "category_path": ["购物消费", "服装鞋包"]},
    {"merchant": "ZARA", "keywords": ["zara"], "category_path": ["购物消费", "服装鞋包"]},
    {"merchant": "耐克", "keywords": ["耐克", "nike"], "category_path": ["购物消费", "服装鞋包"]},
    {"merchant": "阿迪达斯", "keywords": ["阿迪达斯", "adidas"], "category_path": ["购物消费", "服装鞋包"]},
    {"merchant": "李宁", "keywords": ["李宁"], "category_path": ["购物消费", "服装鞋包"]},
    {"merchant": "海澜之家", "keywords": ["海澜之家"], "category_path": ["购物消费", "服装鞋包"]},
    {"merchant": "名创优品", "keywords": ["名创优品"], "category_path": ["购物消费", "日用品"]},
    {"merchant": "无印良品", "keywords": ["无印良品"], "category_path": ["购物消费", "日用品"]},
    {"merchant": "沃尔玛", "keywords": ["沃尔玛"], "category_path": ["购物消费", "日用品"]},
    {"merchant": "大润发", "keywords": ["大润发"], "category_path": ["购物消费", "日用品"]},
    {"merchant": "丝芙兰", "keywords": ["丝芙兰"], "category_path": ["购物消费", "美妆"]},
    {"merchant": "屈臣氏", "keywords": ["屈臣氏"], "category_path": ["购物消费", "美妆"]},
    {"merchant": "完美日记", "keywords": ["完美日记"], "category_path": ["购物消费", "美妆"]},
    {"merchant": "孩子王", "keywords": ["孩子王"], "category_path": ["购物消费", "母婴"]},
    # ---- 居住缴费 ----
    {"merchant": "自如租房", "keywords": ["自如"], "category_path": ["居住缴费", "房租房贷"]},
    {"merchant": "贝壳找房", "keywords": ["贝壳找房", "链家"], "category_path": ["居住缴费", "房租房贷"]},
    {"merchant": "水电燃气", "keywords": ["电费", "水费", "燃气费", "天然气费"], "category_path": ["居住缴费", "水电燃气"]},
    {"merchant": "物业费", "keywords": ["物业费"], "category_path": ["居住缴费", "物业"]},
    {"merchant": "移动通信", "keywords": ["中国移动", "移动话费"], "category_path": ["居住缴费", "网络通信"]},
    {"merchant": "联通通信", "keywords": ["中国联通", "联通话费"], "category_path": ["居住缴费", "网络通信"]},
    {"merchant": "电信宽带", "keywords": ["中国电信", "电信宽带"], "category_path": ["居住缴费", "网络通信"]},
    # ---- 娱乐休闲 ----
    {"merchant": "Steam", "keywords": ["steam"], "category_path": ["娱乐休闲", "游戏"]},
    {"merchant": "王者荣耀", "keywords": ["王者荣耀"], "category_path": ["娱乐休闲", "游戏"]},
    {"merchant": "米哈游", "keywords": ["米哈游", "原神"], "category_path": ["娱乐休闲", "游戏"]},
    {"merchant": "腾讯视频", "keywords": ["腾讯视频"], "category_path": ["娱乐休闲", "影视音乐"]},
    {"merchant": "爱奇艺", "keywords": ["爱奇艺"], "category_path": ["娱乐休闲", "影视音乐"]},
    {"merchant": "优酷", "keywords": ["优酷"], "category_path": ["娱乐休闲", "影视音乐"]},
    {"merchant": "哔哩哔哩", "keywords": ["哔哩哔哩", "b站"], "category_path": ["娱乐休闲", "影视音乐"]},
    {"merchant": "芒果TV", "keywords": ["芒果tv"], "category_path": ["娱乐休闲", "影视音乐"]},
    {"merchant": "网易云音乐", "keywords": ["网易云音乐"], "category_path": ["娱乐休闲", "影视音乐"]},
    {"merchant": "QQ音乐", "keywords": ["qq音乐"], "category_path": ["娱乐休闲", "影视音乐"]},
    {"merchant": "电影院线", "keywords": ["影城", "电影院"], "category_path": ["娱乐休闲", "影视音乐"]},
    {"merchant": "淘票票", "keywords": ["淘票票"], "category_path": ["娱乐休闲", "影视音乐"]},
    {"merchant": "百度网盘", "keywords": ["百度网盘"], "category_path": ["娱乐休闲", "会员订阅"]},
    {"merchant": "WPS", "keywords": ["wps"], "category_path": ["娱乐休闲", "会员订阅"]},
    {"merchant": "知乎盐选", "keywords": ["知乎盐选", "盐选会员"], "category_path": ["娱乐休闲", "会员订阅"]},
    {"merchant": "KTV", "keywords": ["ktv"], "category_path": ["娱乐休闲", "娱乐活动"]},
    {"merchant": "剧本杀", "keywords": ["剧本杀"], "category_path": ["娱乐休闲", "娱乐活动"]},
    {"merchant": "密室逃脱", "keywords": ["密室逃脱"], "category_path": ["娱乐休闲", "娱乐活动"]},
    {"merchant": "携程旅行", "keywords": ["携程"], "category_path": ["娱乐休闲", "旅游"]},
    {"merchant": "去哪儿旅行", "keywords": ["去哪儿"], "category_path": ["娱乐休闲", "旅游"]},
    {"merchant": "同程旅行", "keywords": ["同程"], "category_path": ["娱乐休闲", "旅游"]},
    {"merchant": "飞猪旅行", "keywords": ["飞猪"], "category_path": ["娱乐休闲", "旅游"]},
    {"merchant": "华住酒店", "keywords": ["华住"], "category_path": ["娱乐休闲", "旅游"]},
    {"merchant": "如家酒店", "keywords": ["如家"], "category_path": ["娱乐休闲", "旅游"]},
    {"merchant": "汉庭酒店", "keywords": ["汉庭"], "category_path": ["娱乐休闲", "旅游"]},
    {"merchant": "亚朵酒店", "keywords": ["亚朵"], "category_path": ["娱乐休闲", "旅游"]},
    # ---- 医疗健康 ----
    {"merchant": "医院门诊", "keywords": ["人民医院", "中心医院", "医院"], "category_path": ["医疗健康", "医疗"]},
    {"merchant": "药店", "keywords": ["大药房", "叮当快药", "药店"], "category_path": ["医疗健康", "药品"]},
    {"merchant": "口腔眼科", "keywords": ["口腔医院", "牙科", "眼科医院"], "category_path": ["医疗健康", "牙科眼科"]},
    {"merchant": "保险", "keywords": ["保险费", "保费"], "category_path": ["医疗健康", "保险"]},
    {"merchant": "健身房", "keywords": ["超级猩猩", "乐刻", "健身房"], "category_path": ["医疗健康", "健身运动"]},
    # ---- 学习工作 ----
    {"merchant": "新东方", "keywords": ["新东方"], "category_path": ["学习工作", "教育培训"]},
    {"merchant": "学而思", "keywords": ["学而思"], "category_path": ["学习工作", "教育培训"]},
    {"merchant": "猿辅导", "keywords": ["猿辅导"], "category_path": ["学习工作", "教育培训"]},
    {"merchant": "驾校培训", "keywords": ["驾校"], "category_path": ["学习工作", "教育培训"]},
    {"merchant": "当当", "keywords": ["当当"], "category_path": ["学习工作", "书籍"]},
    {"merchant": "西西弗书店", "keywords": ["西西弗"], "category_path": ["学习工作", "书籍"]},
    {"merchant": "文具办公", "keywords": ["办公用品", "文具店"], "category_path": ["学习工作", "办公"]},
    {"merchant": "得力文具", "keywords": ["得力"], "category_path": ["学习工作", "办公"]},
    {"merchant": "印象笔记", "keywords": ["印象笔记"], "category_path": ["学习工作", "软件服务"]},
    {"merchant": "Adobe", "keywords": ["adobe"], "category_path": ["学习工作", "软件服务"]},
    {"merchant": "语雀", "keywords": ["语雀"], "category_path": ["学习工作", "软件服务"]},
    # ---- 人情往来 ----
    {"merchant": "红包", "keywords": ["微信红包", "发红包"], "category_path": ["人情往来", "红包礼金"]},
    {"merchant": "鲜花礼物", "keywords": ["野兽派", "鲜花", "花店"], "category_path": ["人情往来", "礼物"]},
    {"merchant": "请客", "keywords": ["请客"], "category_path": ["人情往来", "请客聚会"]},
    {"merchant": "聚会", "keywords": ["聚餐", "聚会"], "category_path": ["人情往来", "请客聚会"]},
    {"merchant": "慈善捐赠", "keywords": ["腾讯公益", "水滴筹", "轻松筹"], "category_path": ["人情往来", "慈善"]},
    # ---- 其他 ----
    {"merchant": "手续费", "keywords": ["手续费", "服务费"], "category_path": ["其他", "税费手续费"]},
    {"merchant": "罚款", "keywords": ["违章罚款", "交通罚单", "罚款"], "category_path": ["其他", "罚款"]},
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


def detect_merchant(remark: Optional[str]) -> Optional[str]:
    """从备注中识别命中的内置商户名（纠错学习的"可识别商户"判定，防误学）。

    返回：命中关键词中**最长**的那个所对应的 merchant；若多个等长关键词命中不同商户
        （歧义）则返回 None；无命中返回 None。
    用途：仅在"原分类确实来自规则引擎（builtin_rule/user_rule）且被用户改类目推翻"时
        调用本函数提取商户 token 用于学习——备注中识别不到内置商户则**不学习**（防误学死规矩）。
    """
    norm = normalize(remark)
    if not norm:
        return None
    hits: List[Tuple[str, str]] = []  # (命中关键词, merchant)
    for rule in BUILTIN_RULES:
        for kw in rule["keywords"]:
            nk = normalize(kw)
            if nk and nk in norm:
                hits.append((nk, rule["merchant"]))
    if not hits:
        return None
    max_len = max(len(k) for k, _ in hits)
    top_merchants = [m for k, m in hits if len(k) == max_len]
    return top_merchants[0] if len(set(top_merchants)) == 1 else None

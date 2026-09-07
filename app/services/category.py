"""类目业务服务：删除保护 + 预置类目 seed。

职责：对类目做业务级约束（删除保护）与初始化（seed 两级树）。
依赖边界：依赖 app.models（Category/Transaction/UserRule）与 app.services.classify（内置规则引用）。
业务链路位置：类目管理（阶段 0）的核心服务；记账/流水（阶段 1）依赖其保证类目数据一致。
关键约束：删除保护规则契约封死（五类阻止）；seed 幂等、类目 kind 二级继承一级。
"""

from typing import List, Optional, Set, Tuple

from sqlalchemy.orm import Session

from app.models import Category, Transaction, UserRule
from app.services.classify import get_builtin_rule_category_ids

# 预置两级类目树（顺序即 sort_order）。
# 每项：(一级名, kind, 一级是否系统兜底, [二级叶子名列表])。
# is_system 仅对兜底类目标 True（支出"其他"、收入"其他收入"），其余 False。
SEED_CATEGORIES = [
    ("餐饮", "expense", False, ["三餐", "外卖", "零食饮料", "咖啡奶茶", "买菜", "聚餐"]),
    ("交通出行", "expense", False, ["公共交通", "打车", "加油", "停车", "车辆", "火车飞机"]),
    ("购物消费", "expense", False, ["日用品", "服装鞋包", "数码家电", "美妆", "母婴", "其他购物"]),
    ("居住缴费", "expense", False, ["房租房贷", "水电燃气", "物业", "网络通信", "家居维修"]),
    ("娱乐休闲", "expense", False, ["游戏", "影视音乐", "会员订阅", "娱乐活动", "旅游"]),
    ("医疗健康", "expense", False, ["医疗", "药品", "牙科眼科", "保险", "健身运动"]),
    ("学习工作", "expense", False, ["教育培训", "书籍", "办公", "软件服务", "职业发展"]),
    ("人情往来", "expense", False, ["红包礼金", "礼物", "请客聚会", "慈善"]),
    ("其他", "expense", True, ["税费手续费", "罚款", "无法分类", "其他"]),
    # 收入体系：与支出彻底分开，一级 7 个，各自带二级叶子；兜底"其他收入"→"其他"标 is_system。
    ("工资薪酬", "income", False, ["工资", "加班工资", "奖金", "津贴补贴"]),
    ("兼职经营", "income", False, ["兼职收入", "自由职业", "生意经营", "内容创作"]),
    ("投资理财", "income", False, ["股票收益", "基金收益", "银行利息", "债券收益", "其他投资收益"]),
    ("资产收入", "income", False, ["房租", "车位租金", "设备/物品出租", "其他租赁收入"]),
    ("退款报销", "income", False, ["商品退款", "服务退款", "消费报销", "其他退款报销"]),
    ("红包礼金", "income", False, ["红包", "礼金", "长辈赠与", "其他赠与"]),
    ("其他收入", "income", True, ["意外收入", "奖励", "返利优惠", "其他"]),
]

# 二级兜底类目：判断某叶子类目是否为系统预置兜底（支出"其他"→"其他"、收入"其他收入"→"其他"）。
_SYSTEM_LEAVES: Set[Tuple[str, str]] = {("其他", "其他"), ("其他收入", "其他")}


def _leaf_is_system(top_name: str, leaf_name: str) -> bool:
    """判断某个二级叶子类目是否为系统预置兜底类目。"""
    return (top_name, leaf_name) in _SYSTEM_LEAVES


def seed_categories(session: Session) -> None:
    """初始化预置两级类目树（幂等）。

    实现思路：按 (一级名, kind, parent_id=None) / (二级名, parent_id=一级.id) 逐级查询，
    不存在才插入；重复执行不产生重复类目。
    关键约束：kind 由一级决定、二级继承；兜底类目标 is_system=True。
    副作用：向传入会话提交新增类目。
    """
    for idx, (top_name, kind, top_system, leaves) in enumerate(SEED_CATEGORIES):
        top = (
            session.query(Category)
            .filter(Category.name == top_name, Category.parent_id.is_(None), Category.kind == kind)
            .first()
        )
        if top is None:
            top = Category(name=top_name, parent_id=None, sort_order=idx, kind=kind, is_system=top_system)
            session.add(top)
            session.flush()  # 取得一级 id，供二级引用
        for j, leaf_name in enumerate(leaves):
            leaf = (
                session.query(Category)
                .filter(Category.name == leaf_name, Category.parent_id == top.id)
                .first()
            )
            if leaf is None:
                leaf = Category(
                    name=leaf_name,
                    parent_id=top.id,
                    sort_order=j,
                    kind=kind,  # 二级继承一级
                    is_system=_leaf_is_system(top_name, leaf_name),
                )
                session.add(leaf)
    session.commit()


def delete_category(session: Session, category_id: str) -> Tuple[bool, str]:
    """删除一个类目，带完整删除保护（任务书 0.1 契约定死）。

    返回：(ok, message)。
    阻止删除的情形（任一命中即阻止并给可读提示）：
      ① 类目不存在；② is_system（系统预置）；③ 非叶子（仍挂有二级，需先删/迁移其全部二级）；
      ④ 被任何 Transaction 引用；⑤ 被任何 UserRule 引用；⑥ 被内置规则库引用。
    仅"叶子 + 无交易/用户规则/内置规则引用 + 非系统"可删。
    实现思路：逐项检查上述引用，全部通过才执行删除。
    """
    category = session.get(Category, category_id)
    if category is None:
        return False, "类目不存在"
    if category.is_system:
        return False, "系统预置类目不可删除"
    if category.children:
        return False, "该类目下仍有二级类目，请先删除或迁移其全部二级类目"
    if session.query(Transaction).filter(Transaction.category_id == category_id).first() is not None:
        return False, "该类目已被交易引用，不可删除"
    if session.query(UserRule).filter(UserRule.category_id == category_id).first() is not None:
        return False, "该类目已被用户规则引用，不可删除"
    if category_id in get_builtin_rule_category_ids(session):
        return False, "该类目被内置规则库引用，不可删除"

    session.delete(category)
    session.commit()
    return True, "删除成功"


def get_category_tree(session: Session, kind: Optional[str] = None) -> List[dict]:
    """返回两级类目树，供记账/导入表单做级联下拉。

    参数：kind 可选，按 'expense'/'income' 过滤一级。
    返回：list of {"top": 一级类目对象, "children": [二级叶子类目对象]}，按 sort_order 排序。
    设计：交易只挂叶子（二级），因此表单按一级分组展示其二级供选择。
    """
    q = session.query(Category).filter(Category.parent_id.is_(None))
    if kind in ("expense", "income"):
        q = q.filter(Category.kind == kind)
    tops = q.order_by(Category.sort_order).all()
    tree: List[dict] = []
    for top in tops:
        children = (
            session.query(Category)
            .filter(Category.parent_id == top.id)
            .order_by(Category.sort_order)
            .all()
        )
        tree.append({"top": top, "children": children})
    return tree

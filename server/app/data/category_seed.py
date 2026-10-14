"""冻结类目 seed（与 Web/Android 既有契约一致）。

来源：仓库根 Web 应用 `app/services/category.py:SEED_CATEGORIES`（冻结口径）。
源文件 SHA256：CCE4D27CA5A6C981EB3942E7DCB6FE0974D1E3DC5DEF78825AC1709E84C48360

口径：
- 16 个一级（9 支出 + 7 收入）+ 75 个二级叶子 = 91 个类目；
- 二级继承一级 kind；交易只引用叶子（本 seed 只负责建树）；
- 兜底类目标 is_system=True：支出「其他→其他」、收入「其他收入→其他」；
- 幂等：按 (name, parent_id, kind) 查重后插入。

运行（本机开发）：
    .venv\\Scripts\\python.exe -m app.data.category_seed
"""

from __future__ import annotations

from sqlalchemy import select
from sqlalchemy.orm import Session

from app.models.category import Category

# 预置两级类目树（顺序即 sort_order）。每项：(一级名, kind, 一级是否系统兜底, [二级叶子名列表])。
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
    # 收入体系：与支出彻底分开，一级 7 个，各自带二级叶子；兜底「其他收入」→「其他」标 is_system。
    ("工资薪酬", "income", False, ["工资", "加班工资", "奖金", "津贴补贴"]),
    ("兼职经营", "income", False, ["兼职收入", "自由职业", "生意经营", "内容创作"]),
    ("投资理财", "income", False, ["股票收益", "基金收益", "银行利息", "债券收益", "其他投资收益"]),
    ("资产收入", "income", False, ["房租", "车位租金", "设备/物品出租", "其他租赁收入"]),
    ("退款报销", "income", False, ["商品退款", "服务退款", "消费报销", "其他退款报销"]),
    ("红包礼金", "income", False, ["红包", "礼金", "长辈赠与", "其他赠与"]),
    ("其他收入", "income", True, ["意外收入", "奖励", "返利优惠", "其他"]),
]

# 二级兜底类目：支出「其他→其他」、收入「其他收入→其他」。
_SYSTEM_LEAVES = {("其他", "其他"), ("其他收入", "其他")}


def seed_system_categories(session: Session) -> int:
    """幂等写入系统预置类目；返回本次新增的类目数量。"""
    inserted = 0
    for idx, (top_name, kind, top_system, leaves) in enumerate(SEED_CATEGORIES):
        top = session.scalar(
            select(Category).where(
                Category.name == top_name,
                Category.parent_id.is_(None),
                Category.kind == kind,
            )
        )
        if top is None:
            top = Category(
                name=top_name,
                parent_id=None,
                sort_order=idx,
                kind=kind,
                is_system=top_system,
                user_id=None,
            )
            session.add(top)
            session.flush()  # 取得一级 id，供二级引用
            inserted += 1

        for j, leaf_name in enumerate(leaves):
            leaf = session.scalar(
                select(Category).where(
                    Category.name == leaf_name,
                    Category.parent_id == top.id,
                )
            )
            if leaf is None:
                session.add(
                    Category(
                        name=leaf_name,
                        parent_id=top.id,
                        sort_order=j,
                        kind=kind,
                        is_system=(top_name, leaf_name) in _SYSTEM_LEAVES,
                        user_id=None,
                    )
                )
                inserted += 1
    session.commit()
    return inserted


def main() -> None:
    from app.database.connection import SessionLocal

    with SessionLocal() as session:
        inserted = seed_system_categories(session)
    print(f"seeded categories: inserted={inserted}")


if __name__ == "__main__":
    main()

package com.bookkeeper.app.core.category

import com.bookkeeper.app.core.model.CategoryKind

/** 预置二级叶子：(名称, is_system)。仅“其他/其他”“其他收入/其他”为系统兜底。 */
data class SeedLeaf(val name: String, val isSystem: Boolean = false)

/** 预置一级类目：(名称, kind, is_system, 二级叶子列表)。 */
data class SeedTop(
    val name: String,
    val kind: CategoryKind,
    val isSystem: Boolean,
    val leaves: List<SeedLeaf>,
)

/**
 * 预置两级类目树（对齐 Web `app/services/category.py:SEED_CATEGORIES`）。
 *
 * 共 16 个一级（9 支出 + 7 收入）、75 个二级叶子（合计 91 个节点）。
 * 顺序即 sort_order；二级 kind 继承一级；is_system 仅两个兜底叶子及“其他/其他收入”一级为 true。
 */
object CategorySeed {

    val TOPS: List<SeedTop> = listOf(
        SeedTop("餐饮", CategoryKind.EXPENSE, false, listOf(
            SeedLeaf("三餐"), SeedLeaf("外卖"), SeedLeaf("零食饮料"),
            SeedLeaf("咖啡奶茶"), SeedLeaf("买菜"), SeedLeaf("聚餐"),
        )),
        SeedTop("交通出行", CategoryKind.EXPENSE, false, listOf(
            SeedLeaf("公共交通"), SeedLeaf("打车"), SeedLeaf("加油"),
            SeedLeaf("停车"), SeedLeaf("车辆"), SeedLeaf("火车飞机"),
        )),
        SeedTop("购物消费", CategoryKind.EXPENSE, false, listOf(
            SeedLeaf("日用品"), SeedLeaf("服装鞋包"), SeedLeaf("数码家电"),
            SeedLeaf("美妆"), SeedLeaf("母婴"), SeedLeaf("其他购物"),
        )),
        SeedTop("居住缴费", CategoryKind.EXPENSE, false, listOf(
            SeedLeaf("房租房贷"), SeedLeaf("水电燃气"), SeedLeaf("物业"),
            SeedLeaf("网络通信"), SeedLeaf("家居维修"),
        )),
        SeedTop("娱乐休闲", CategoryKind.EXPENSE, false, listOf(
            SeedLeaf("游戏"), SeedLeaf("影视音乐"), SeedLeaf("会员订阅"),
            SeedLeaf("娱乐活动"), SeedLeaf("旅游"),
        )),
        SeedTop("医疗健康", CategoryKind.EXPENSE, false, listOf(
            SeedLeaf("医疗"), SeedLeaf("药品"), SeedLeaf("牙科眼科"),
            SeedLeaf("保险"), SeedLeaf("健身运动"),
        )),
        SeedTop("学习工作", CategoryKind.EXPENSE, false, listOf(
            SeedLeaf("教育培训"), SeedLeaf("书籍"), SeedLeaf("办公"),
            SeedLeaf("软件服务"), SeedLeaf("职业发展"),
        )),
        SeedTop("人情往来", CategoryKind.EXPENSE, false, listOf(
            SeedLeaf("红包礼金"), SeedLeaf("礼物"), SeedLeaf("请客聚会"), SeedLeaf("慈善"),
        )),
        SeedTop("其他", CategoryKind.EXPENSE, true, listOf(
            SeedLeaf("税费手续费"), SeedLeaf("罚款"), SeedLeaf("无法分类"), SeedLeaf("其他", true),
        )),
        SeedTop("工资薪酬", CategoryKind.INCOME, false, listOf(
            SeedLeaf("工资"), SeedLeaf("加班工资"), SeedLeaf("奖金"), SeedLeaf("津贴补贴"),
        )),
        SeedTop("兼职经营", CategoryKind.INCOME, false, listOf(
            SeedLeaf("兼职收入"), SeedLeaf("自由职业"), SeedLeaf("生意经营"), SeedLeaf("内容创作"),
        )),
        SeedTop("投资理财", CategoryKind.INCOME, false, listOf(
            SeedLeaf("股票收益"), SeedLeaf("基金收益"), SeedLeaf("银行利息"),
            SeedLeaf("债券收益"), SeedLeaf("其他投资收益"),
        )),
        SeedTop("资产收入", CategoryKind.INCOME, false, listOf(
            SeedLeaf("房租"), SeedLeaf("车位租金"), SeedLeaf("设备/物品出租"),
            SeedLeaf("其他租赁收入"),
        )),
        SeedTop("退款报销", CategoryKind.INCOME, false, listOf(
            SeedLeaf("商品退款"), SeedLeaf("服务退款"), SeedLeaf("消费报销"),
            SeedLeaf("其他退款报销"),
        )),
        SeedTop("红包礼金", CategoryKind.INCOME, false, listOf(
            SeedLeaf("红包"), SeedLeaf("礼金"), SeedLeaf("长辈赠与"), SeedLeaf("其他赠与"),
        )),
        SeedTop("其他收入", CategoryKind.INCOME, true, listOf(
            SeedLeaf("意外收入"), SeedLeaf("奖励"), SeedLeaf("返利优惠"), SeedLeaf("其他", true),
        )),
    )
}

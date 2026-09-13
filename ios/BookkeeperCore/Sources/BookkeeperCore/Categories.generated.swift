// 本文件由 ios/tools/generate_ios_contract.py 生成，禁止手改。
// 口径来源（只读）：app/services/category.py（Web 基准，与 Android CategorySeed.kt 交叉校验一致）
//   category.py     sha256 = cce4d27ca5a6c981eb3942e7dcb6fe0974d1e3dc5def78825ac1709e84c48360
//   CategorySeed.kt sha256 = e5b4da8e65f0b261797bf17a6c72a34e5d9a1a8ab4f98303da4dbf7ffd638c3e

import Foundation

/// 预置两级类目树（16 一级 + 75 二级 = 91 节点，与冻结实现逐项一致）。
public enum CategorySeed {

    public struct Leaf: Sendable, Equatable {
        public let name: String
        public let isSystem: Bool
        public init(name: String, isSystem: Bool) {
            self.name = name
            self.isSystem = isSystem
        }
    }

    public struct Top: Sendable, Equatable {
        public let name: String
        public let kind: CategoryKind
        public let isSystem: Bool
        public let leaves: [Leaf]
        public init(name: String, kind: CategoryKind, isSystem: Bool, leaves: [Leaf]) {
            self.name = name
            self.kind = kind
            self.isSystem = isSystem
            self.leaves = leaves
        }
    }

    /// 顺序即 sort_order（一级按本数组下标、二级按各自 leaves 下标）。
    public static let tops: [Top] = [
        Top(name: "餐饮", kind: .expense, isSystem: false, leaves: [
            Leaf(name: "三餐", isSystem: false),
            Leaf(name: "外卖", isSystem: false),
            Leaf(name: "零食饮料", isSystem: false),
            Leaf(name: "咖啡奶茶", isSystem: false),
            Leaf(name: "买菜", isSystem: false),
            Leaf(name: "聚餐", isSystem: false),
        ]),
        Top(name: "交通出行", kind: .expense, isSystem: false, leaves: [
            Leaf(name: "公共交通", isSystem: false),
            Leaf(name: "打车", isSystem: false),
            Leaf(name: "加油", isSystem: false),
            Leaf(name: "停车", isSystem: false),
            Leaf(name: "车辆", isSystem: false),
            Leaf(name: "火车飞机", isSystem: false),
        ]),
        Top(name: "购物消费", kind: .expense, isSystem: false, leaves: [
            Leaf(name: "日用品", isSystem: false),
            Leaf(name: "服装鞋包", isSystem: false),
            Leaf(name: "数码家电", isSystem: false),
            Leaf(name: "美妆", isSystem: false),
            Leaf(name: "母婴", isSystem: false),
            Leaf(name: "其他购物", isSystem: false),
        ]),
        Top(name: "居住缴费", kind: .expense, isSystem: false, leaves: [
            Leaf(name: "房租房贷", isSystem: false),
            Leaf(name: "水电燃气", isSystem: false),
            Leaf(name: "物业", isSystem: false),
            Leaf(name: "网络通信", isSystem: false),
            Leaf(name: "家居维修", isSystem: false),
        ]),
        Top(name: "娱乐休闲", kind: .expense, isSystem: false, leaves: [
            Leaf(name: "游戏", isSystem: false),
            Leaf(name: "影视音乐", isSystem: false),
            Leaf(name: "会员订阅", isSystem: false),
            Leaf(name: "娱乐活动", isSystem: false),
            Leaf(name: "旅游", isSystem: false),
        ]),
        Top(name: "医疗健康", kind: .expense, isSystem: false, leaves: [
            Leaf(name: "医疗", isSystem: false),
            Leaf(name: "药品", isSystem: false),
            Leaf(name: "牙科眼科", isSystem: false),
            Leaf(name: "保险", isSystem: false),
            Leaf(name: "健身运动", isSystem: false),
        ]),
        Top(name: "学习工作", kind: .expense, isSystem: false, leaves: [
            Leaf(name: "教育培训", isSystem: false),
            Leaf(name: "书籍", isSystem: false),
            Leaf(name: "办公", isSystem: false),
            Leaf(name: "软件服务", isSystem: false),
            Leaf(name: "职业发展", isSystem: false),
        ]),
        Top(name: "人情往来", kind: .expense, isSystem: false, leaves: [
            Leaf(name: "红包礼金", isSystem: false),
            Leaf(name: "礼物", isSystem: false),
            Leaf(name: "请客聚会", isSystem: false),
            Leaf(name: "慈善", isSystem: false),
        ]),
        Top(name: "其他", kind: .expense, isSystem: true, leaves: [
            Leaf(name: "税费手续费", isSystem: false),
            Leaf(name: "罚款", isSystem: false),
            Leaf(name: "无法分类", isSystem: false),
            Leaf(name: "其他", isSystem: true),
        ]),
        Top(name: "工资薪酬", kind: .income, isSystem: false, leaves: [
            Leaf(name: "工资", isSystem: false),
            Leaf(name: "加班工资", isSystem: false),
            Leaf(name: "奖金", isSystem: false),
            Leaf(name: "津贴补贴", isSystem: false),
        ]),
        Top(name: "兼职经营", kind: .income, isSystem: false, leaves: [
            Leaf(name: "兼职收入", isSystem: false),
            Leaf(name: "自由职业", isSystem: false),
            Leaf(name: "生意经营", isSystem: false),
            Leaf(name: "内容创作", isSystem: false),
        ]),
        Top(name: "投资理财", kind: .income, isSystem: false, leaves: [
            Leaf(name: "股票收益", isSystem: false),
            Leaf(name: "基金收益", isSystem: false),
            Leaf(name: "银行利息", isSystem: false),
            Leaf(name: "债券收益", isSystem: false),
            Leaf(name: "其他投资收益", isSystem: false),
        ]),
        Top(name: "资产收入", kind: .income, isSystem: false, leaves: [
            Leaf(name: "房租", isSystem: false),
            Leaf(name: "车位租金", isSystem: false),
            Leaf(name: "设备/物品出租", isSystem: false),
            Leaf(name: "其他租赁收入", isSystem: false),
        ]),
        Top(name: "退款报销", kind: .income, isSystem: false, leaves: [
            Leaf(name: "商品退款", isSystem: false),
            Leaf(name: "服务退款", isSystem: false),
            Leaf(name: "消费报销", isSystem: false),
            Leaf(name: "其他退款报销", isSystem: false),
        ]),
        Top(name: "红包礼金", kind: .income, isSystem: false, leaves: [
            Leaf(name: "红包", isSystem: false),
            Leaf(name: "礼金", isSystem: false),
            Leaf(name: "长辈赠与", isSystem: false),
            Leaf(name: "其他赠与", isSystem: false),
        ]),
        Top(name: "其他收入", kind: .income, isSystem: true, leaves: [
            Leaf(name: "意外收入", isSystem: false),
            Leaf(name: "奖励", isSystem: false),
            Leaf(name: "返利优惠", isSystem: false),
            Leaf(name: "其他", isSystem: true),
        ]),
    ]

    /// 节点总数（一级 + 二级），用于自检与跨端断言。
    public static var nodeCount: Int { tops.count + tops.reduce(0) { $0 + $1.leaves.count } }
}

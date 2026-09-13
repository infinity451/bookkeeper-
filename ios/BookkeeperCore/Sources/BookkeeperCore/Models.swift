// Bookkeeper 核心数据模型（与 Android 0.1.0 / Web 冻结实现字段语义一一对应）。
// 纪律：金额一律整数分（Int64）；日期一律本地自然日（LocalDate），不引入时区歧义。
import Foundation

/// 金额（整数分）。禁止用浮点表示金额。
public typealias Cents = Int64

/// 类目归属（一级决定、二级继承；Stage 1-5 冻结枚举）。
public enum CategoryKind: String, Sendable, CaseIterable {
    case expense
    case income
}

/// 交易方向（契约固定枚举）。
public enum TxType: String, Sendable, CaseIterable {
    case expense
    case income

    public var categoryKind: CategoryKind {
        switch self {
        case .expense: return .expense
        case .income: return .income
        }
    }
}

/// 支付方式（契约固定集，不得扩展；wire 值为中文，与 Web/Android 一致）。
public enum PayMethod: String, Sendable, CaseIterable {
    case cash = "现金"
    case wechat = "微信"
    case alipay = "支付宝"
    case bankCard = "银行卡"
    case other = "其他"
}

/// 分类来源（契约固定枚举）。
public enum ClassificationSource: String, Sendable, CaseIterable {
    case manual
    case builtinRule = "builtin_rule"
    case userRule = "user_rule"
    case unclassified
}

/// 删除类目失败原因（跨端只比较 wire，不比较中文文案）。
public enum DeleteBlockReason: String, Sendable, CaseIterable {
    case none
    case system
    case nonLeaf = "non_leaf"
    case transaction
    case userRule = "user_rule"
    case builtinRule = "builtin_rule"
    case notFound = "not_found"
    case other
}

/// 本地自然日（无时区歧义；ISO 8601 `yyyy-MM-dd`）。
public struct LocalDate: Sendable, Hashable, Comparable, CustomStringConvertible {
    public let year: Int
    public let month: Int
    public let day: Int

    public init(year: Int, month: Int, day: Int) {
        self.year = year
        self.month = month
        self.day = day
    }

    /// 解析 `yyyy-MM-dd`；非法或非该格式返回 nil（不猜测、不静默纠正）。
    public init?(iso: String) {
        let parts = iso.split(separator: "-", omittingEmptySubsequences: false)
        guard parts.count == 3,
              let yearValue = Int(parts[0]), parts[0].count == 4,
              let monthValue = Int(parts[1]), parts[1].count == 2,
              let dayValue = Int(parts[2]), parts[2].count == 2,
              (1...12).contains(monthValue),
              (1...31).contains(dayValue)
        else { return nil }
        self.init(year: yearValue, month: monthValue, day: dayValue)
    }

    public var description: String {
        String(format: "%04d-%02d-%02d", year, month, day)
    }

    public static func < (lhs: LocalDate, rhs: LocalDate) -> Bool {
        if lhs.year != rhs.year { return lhs.year < rhs.year }
        if lhs.month != rhs.month { return lhs.month < rhs.month }
        return lhs.day < rhs.day
    }

    /// 该月天数（与 Python/Java 的日历一致，含闰年）。
    public var daysInMonth: Int {
        switch month {
        case 1, 3, 5, 7, 8, 10, 12: return 31
        case 4, 6, 9, 11: return 30
        default:
            let leap = (year % 4 == 0 && year % 100 != 0) || year % 400 == 0
            return leap ? 29 : 28
        }
    }

    /// 加减天数（用于"昨天/近 N 天"等确定性推算）。
    public func adding(days: Int) -> LocalDate {
        var y = year, m = month, d = day + days
        while d > daysInMonthFor(year: y, month: m) {
            d -= daysInMonthFor(year: y, month: m)
            m += 1
            if m > 12 { m = 1; y += 1 }
        }
        while d < 1 {
            m -= 1
            if m < 1 { m = 12; y -= 1 }
            d += daysInMonthFor(year: y, month: m)
        }
        return LocalDate(year: y, month: m, day: d)
    }

    private func daysInMonthFor(year: Int, month: Int) -> Int {
        LocalDate(year: year, month: month, day: 1).daysInMonth
    }
}

/// 类目节点（两级树；交易/用户规则只引用叶子）。
public struct CategoryNode: Sendable, Hashable {
    public let id: String
    public let name: String
    public let parentId: String?
    public let sortOrder: Int
    public let kind: CategoryKind
    public let isSystem: Bool

    public init(id: String, name: String, parentId: String?, sortOrder: Int, kind: CategoryKind, isSystem: Bool) {
        self.id = id
        self.name = name
        self.parentId = parentId
        self.sortOrder = sortOrder
        self.kind = kind
        self.isSystem = isSystem
    }

    public var isLeaf: Bool { parentId != nil }
}

/// 一笔账（金额单位：分）。
public struct TransactionRecord: Sendable, Hashable {
    public let id: String
    public let amountCents: Cents
    public let txType: TxType
    public let categoryId: String
    public let txDate: LocalDate
    public let remark: String?
    public let payMethod: PayMethod
    public let classificationSource: ClassificationSource
    public let createdAtUtc: String
    public let updatedAtUtc: String

    public init(
        id: String,
        amountCents: Cents,
        txType: TxType,
        categoryId: String,
        txDate: LocalDate,
        remark: String?,
        payMethod: PayMethod,
        classificationSource: ClassificationSource,
        createdAtUtc: String,
        updatedAtUtc: String
    ) {
        self.id = id
        self.amountCents = amountCents
        self.txType = txType
        self.categoryId = categoryId
        self.txDate = txDate
        self.remark = remark
        self.payMethod = payMethod
        self.classificationSource = classificationSource
        self.createdAtUtc = createdAtUtc
        self.updatedAtUtc = updatedAtUtc
    }
}

/// 用户纠错规则（merchant_token 唯一；重复纠正覆盖更新）。
public struct UserRuleRecord: Sendable, Hashable {
    public let id: String
    public let merchantToken: String
    public let categoryId: String
    public let createdAtUtc: String
    public let updatedAtUtc: String
}

/// 导入/去重输入的规范化记录。
public struct ImportRecord: Sendable, Hashable {
    public let txDate: LocalDate
    public let amountCents: Cents
    public let txType: TxType
    public let remark: String?
    public let source: String?
    public let counterparty: String?
    public let item: String?

    public init(
        txDate: LocalDate,
        amountCents: Cents,
        txType: TxType,
        remark: String?,
        source: String? = nil,
        counterparty: String? = nil,
        item: String? = nil
    ) {
        self.txDate = txDate
        self.amountCents = amountCents
        self.txType = txType
        self.remark = remark
        self.source = source
        self.counterparty = counterparty
        self.item = item
    }
}

/// 去重比较所需的已有交易视图。
public struct ExistingTransaction: Sendable, Hashable {
    public let txDate: LocalDate
    public let amountCents: Cents
    public let txType: TxType
    public let remark: String?

    public init(txDate: LocalDate, amountCents: Cents, txType: TxType, remark: String?) {
        self.txDate = txDate
        self.amountCents = amountCents
        self.txType = txType
        self.remark = remark
    }
}

/// 分类结果（categoryId 为本地 id；跨端比较用类目路径）。
public struct ClassificationResult: Sendable, Hashable {
    public let categoryId: String?
    public let hitRule: String?
    public let source: ClassificationSource
    public let isUnclassified: Bool

    public init(categoryId: String?, hitRule: String?, source: ClassificationSource, isUnclassified: Bool) {
        self.categoryId = categoryId
        self.hitRule = hitRule
        self.source = source
        self.isUnclassified = isUnclassified
    }
}

/// 日期解析结果：date == nil 且 ambiguous == false 表示"无日期词（默认今天）"。
public struct DateParseResult: Sendable, Hashable {
    public let date: LocalDate?
    public let ambiguous: Bool

    public init(date: LocalDate?, ambiguous: Bool) {
        self.date = date
        self.ambiguous = ambiguous
    }
}

public struct DeleteResult: Sendable, Hashable {
    public let ok: Bool
    public let reason: DeleteBlockReason
    public let message: String
}

/// 流水分页结果（每页 20 条固定；日期倒序）。
public struct TransactionPage: Sendable {
    public let items: [TransactionRecord]
    public let total: Int
    public let page: Int
    public let pages: Int

    public init(items: [TransactionRecord], total: Int, page: Int, pages: Int) {
        self.items = items
        self.total = total
        self.page = page
        self.pages = pages
    }
}

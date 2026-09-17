// 预算 + 建议的协议模型（字段与 Web `app/services/budget.py` 返回结构、Android `core/budget/BudgetModels.kt` 一一对应）。
//
// 铁律：金额一律整数分（`Cents`）；`usage_pct` 是**展示衍生值**（服务层 round(…,1) 产出）；
// 未设置预算 ≠ 预算为 0；`orphans`（类目已删除的悬空预算）只标记、不参与计算。
import Foundation

/// 预算范围：总预算 / 一级支出类目预算（wire 值与 Web/Android 一致）。
public enum BudgetScope: String, Sendable, CaseIterable {
    case total
    case category

    public static func fromWire(_ value: String?) -> BudgetScope? {
        guard let value else { return nil }
        return BudgetScope(rawValue: value)
    }
}

/// 数据库中的一条预算记录。
public struct BudgetRow: Sendable, Equatable {
    public let id: String
    public let scopeType: BudgetScope
    public let categoryId: String?
    public let amountCents: Cents
    public let createdAtUtc: String
    public let updatedAtUtc: String

    public init(id: String, scopeType: BudgetScope, categoryId: String?, amountCents: Cents,
                createdAtUtc: String, updatedAtUtc: String) {
        self.id = id
        self.scopeType = scopeType
        self.categoryId = categoryId
        self.amountCents = amountCents
        self.createdAtUtc = createdAtUtc
        self.updatedAtUtc = updatedAtUtc
    }
}

/// 读取出的预算条目（悬空条目 `categoryName == nil` 且 `categoryDeleted == true`）。
public struct BudgetItem: Sendable, Equatable {
    public let id: String
    public let scopeType: BudgetScope
    public let categoryId: String?
    public let categoryName: String?
    public let amountCents: Cents
    public let categoryDeleted: Bool

    public init(id: String, scopeType: BudgetScope, categoryId: String?, categoryName: String?,
                amountCents: Cents, categoryDeleted: Bool) {
        self.id = id
        self.scopeType = scopeType
        self.categoryId = categoryId
        self.categoryName = categoryName
        self.amountCents = amountCents
        self.categoryDeleted = categoryDeleted
    }
}

/// 全部预算的分组视图（与 Web `get_budgets` 返回结构一致）。
public struct Budgets: Sendable, Equatable {
    public let total: BudgetItem?
    public let categories: [BudgetItem]
    public let orphans: [BudgetItem]

    public init(total: BudgetItem?, categories: [BudgetItem], orphans: [BudgetItem]) {
        self.total = total
        self.categories = categories
        self.orphans = orphans
    }
}

/// 单条预算的当月进度（`level` 仅展示：over/near/normal）。
public struct BudgetProgressItem: Sendable, Equatable {
    public let scopeType: BudgetScope
    public let categoryId: String?
    public let categoryName: String?
    public let budgetCents: Cents
    public let spentCents: Cents
    public let remainingCents: Cents
    public let usagePct: Double?
    public let over: Bool
    public let level: String

    public init(scopeType: BudgetScope, categoryId: String?, categoryName: String?, budgetCents: Cents,
                spentCents: Cents, remainingCents: Cents, usagePct: Double?, over: Bool, level: String) {
        self.scopeType = scopeType
        self.categoryId = categoryId
        self.categoryName = categoryName
        self.budgetCents = budgetCents
        self.spentCents = spentCents
        self.remainingCents = remainingCents
        self.usagePct = usagePct
        self.over = over
        self.level = level
    }
}

/// 悬空预算（类目已删除）：只标记，不计算进度。
public struct BudgetOrphan: Sendable, Equatable {
    public let scopeType: BudgetScope
    public let categoryId: String?
    public let categoryName: String?
    public let budgetCents: Cents
    public let categoryDeleted: Bool

    public init(scopeType: BudgetScope, categoryId: String?, categoryName: String?,
                budgetCents: Cents, categoryDeleted: Bool) {
        self.scopeType = scopeType
        self.categoryId = categoryId
        self.categoryName = categoryName
        self.budgetCents = budgetCents
        self.categoryDeleted = categoryDeleted
    }
}

/// 当月预算进度（窗口 = 当月 1 日..today）。
public struct BudgetProgress: Sendable, Equatable {
    public let month: String      // "YYYY-MM"
    public let asOf: String       // "YYYY-MM-DD"
    public let total: BudgetProgressItem?
    public let categories: [BudgetProgressItem]
    public let orphans: [BudgetOrphan]

    public init(month: String, asOf: String, total: BudgetProgressItem?,
                categories: [BudgetProgressItem], orphans: [BudgetOrphan]) {
        self.month = month
        self.asOf = asOf
        self.total = total
        self.categories = categories
        self.orphans = orphans
    }
}

/// 建议摘要里的总预算部分（只含聚合数字）。
public struct BudgetTotalSummary: Sendable, Equatable {
    public let budgetCents: Cents
    public let spentCents: Cents
    public let remainingCents: Cents
    public let usagePct: Double?
    public let over: Bool

    public init(budgetCents: Cents, spentCents: Cents, remainingCents: Cents,
                usagePct: Double?, over: Bool) {
        self.budgetCents = budgetCents
        self.spentCents = spentCents
        self.remainingCents = remainingCents
        self.usagePct = usagePct
        self.over = over
    }
}

/// 建议摘要里的分类预算条目（只含聚合数字；不含备注/商户/单笔明细/支付方式）。
public struct BudgetCategorySummary: Sendable, Equatable {
    public let categoryName: String?
    public let budgetCents: Cents
    public let spentCents: Cents
    public let remainingCents: Cents
    public let usagePct: Double?
    public let over: Bool
    public let level: String

    public init(categoryName: String?, budgetCents: Cents, spentCents: Cents, remainingCents: Cents,
                usagePct: Double?, over: Bool, level: String) {
        self.categoryName = categoryName
        self.budgetCents = budgetCents
        self.spentCents = spentCents
        self.remainingCents = remainingCents
        self.usagePct = usagePct
        self.over = over
        self.level = level
    }
}

/// 送给 LLM 的**聚合摘要**（服务端/本地确定性构造；不含任何账本明细）。
public struct AdviceSummary: Sendable, Equatable {
    public let month: String
    public let asOf: String
    public let daysLeft: Int
    public let total: BudgetTotalSummary?
    public let topCategories: [BudgetCategorySummary]
    public let topN: Int

    public init(month: String, asOf: String, daysLeft: Int, total: BudgetTotalSummary?,
                topCategories: [BudgetCategorySummary], topN: Int) {
        self.month = month
        self.asOf = asOf
        self.daysLeft = daysLeft
        self.total = total
        self.topCategories = topCategories
        self.topN = topN
    }
}

/// 建议通道的返回值（与 Android `AdviceOutcome` 同语义）：
/// `ok` = 可用建议文本；`badResponse` = 通道没有给出可用建议（由服务层统一 `bad_response`）；
/// `failure` = 通道错误码与文案（unconfigured/unavailable/timeout/rate_limited/…）。
public enum AdviceOutcome: Sendable, Equatable {
    case ok(String)
    case badResponse
    case failure(code: String, message: String)
}

/// 预算建议通道（生产实现 = Gateway 或用户 Key 直连；测试可注入打桩）。
public protocol BudgetAdviceClient {
    func advise(summaryText: String) -> AdviceOutcome
}

/// 建议生成结果（只含建议文本与本地聚合摘要；不落库、不改账务）。
public struct BudgetAdviceResult: Sendable, Equatable {
    public let status: String          // ok | empty | error
    public let kind: String            // 恒为 budget_advice
    public let advice: String?
    public let summary: AdviceSummary
    public let summaryText: String?
    public let errorCode: String?
    public let error: String?

    public init(status: String, kind: String = "budget_advice", advice: String?,
                summary: AdviceSummary, summaryText: String?, errorCode: String?, error: String?) {
        self.status = status
        self.kind = kind
        self.advice = advice
        self.summary = summary
        self.summaryText = summaryText
        self.errorCode = errorCode
        self.error = error
    }
}

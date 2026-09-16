// 月报 + 异常提醒的协议模型（字段与 Web `app/services/report.py` 返回结构、Android `core/report/ReportModels.kt` 一一对应）。
//
// 铁律：金额一律整数分（`Cents`）；`sharePct` / `pct` / `baselineAvg` / `ratio` / `n` 是**展示衍生值**
// （由服务层 round 产出，UI 不再二次计算）；月报与提醒的数字以 `ReportService` 为唯一事实来源。
import Foundation

/// 一级类目汇总：`amountCents` 已含其下二级明细金额（与 Web `_sum_range`/`_category_list` 同口径）。
public struct CategoryTotal: Sendable, Equatable {
    public let id: String
    public let name: String
    public let amountCents: Cents
    public let sharePct: Double

    public init(id: String, name: String, amountCents: Cents, sharePct: Double) {
        self.id = id
        self.name = name
        self.amountCents = amountCents
        self.sharePct = sharePct
    }
}

/// 近 12 个自然月趋势点（升序；无交易的自然月记 0）。
public struct TrendPoint: Sendable, Equatable {
    public let month: String          // "YYYY-MM"
    public let expenseCents: Cents
    public let incomeCents: Cents

    public init(month: String, expenseCents: Cents, incomeCents: Cents) {
        self.month = month
        self.expenseCents = expenseCents
        self.incomeCents = incomeCents
    }
}

/// 单侧（支出/收入）环比：仅当上月合计 > 0 时可比（上月为 0/不存在 → `comparable=false`，不产出误导百分比）。
public struct SideComparison: Sendable, Equatable {
    public let thisCents: Cents
    public let lastCents: Cents
    public let comparable: Bool
    public let pct: Double?
    public let reason: String?

    public init(thisCents: Cents, lastCents: Cents, comparable: Bool, pct: Double?, reason: String?) {
        self.thisCents = thisCents
        self.lastCents = lastCents
        self.comparable = comparable
        self.pct = pct
        self.reason = reason
    }
}

/// 环比整体：仅已完成月 `applicable=true`（部分月/未来月给出不可比原因）。
public struct Comparison: Sendable, Equatable {
    public let applicable: Bool
    public let reason: String?
    public let expense: SideComparison
    public let income: SideComparison

    public init(applicable: Bool, reason: String?, expense: SideComparison, income: SideComparison) {
        self.applicable = applicable
        self.reason = reason
        self.expense = expense
        self.income = income
    }
}

/// 月度报告（不落库、不改库；只读聚合结果）。
public struct MonthlyReport: Sendable, Equatable {
    public let month: String          // "YYYY-MM"
    public let isPartial: Bool        // true = 目标月为"当前自然月"（数据截至 today）
    public let asOf: String?          // 仅部分月给 "YYYY-MM-DD"
    public let expenseTotalCents: Cents
    public let incomeTotalCents: Cents
    public let expenseByCategory: [CategoryTotal]
    public let incomeByCategory: [CategoryTotal]
    public let trend: [TrendPoint]
    public let comparison: Comparison

    public init(
        month: String,
        isPartial: Bool,
        asOf: String?,
        expenseTotalCents: Cents,
        incomeTotalCents: Cents,
        expenseByCategory: [CategoryTotal],
        incomeByCategory: [CategoryTotal],
        trend: [TrendPoint],
        comparison: Comparison
    ) {
        self.month = month
        self.isPartial = isPartial
        self.asOf = asOf
        self.expenseTotalCents = expenseTotalCents
        self.incomeTotalCents = incomeTotalCents
        self.expenseByCategory = expenseByCategory
        self.incomeByCategory = incomeByCategory
        self.trend = trend
        self.comparison = comparison
    }
}

/// 异常提醒条目（支出一级类目：当月合计 > n × 前 3 个完整自然月月均值）。
public struct AlertItem: Sendable, Equatable {
    public let categoryId: String
    public let categoryName: String
    public let monthTotalCents: Cents
    public let baselineAvg: Double    // 展示衍生值：前 3 月合计 / 3（round 2）
    public let ratio: Double          // 展示衍生值：当月合计 / 月均值（round 2）
    public let n: Double

    public init(categoryId: String, categoryName: String, monthTotalCents: Cents,
                baselineAvg: Double, ratio: Double, n: Double) {
        self.categoryId = categoryId
        self.categoryName = categoryName
        self.monthTotalCents = monthTotalCents
        self.baselineAvg = baselineAvg
        self.ratio = ratio
        self.n = n
    }
}

/// 不触发但需要提示的情形（例如前 3 月该一级类目无支出 → 基线为 0，不猜阈值）。
public struct AlertNote: Sendable, Equatable {
    public let categoryId: String
    public let categoryName: String
    public let reason: String

    public init(categoryId: String, categoryName: String, reason: String) {
        self.categoryId = categoryId
        self.categoryName = categoryName
        self.reason = reason
    }
}

/// 异常提醒结果：`evaluated=false` 时 `reason` 说明为何不评估（部分月/未来月/历史不足/空库）。
public struct AlertResult: Sendable, Equatable {
    public let month: String
    public let isPartial: Bool
    public let thresholdN: Double
    public let evaluated: Bool
    public let reason: String?
    public let alerts: [AlertItem]
    public let notes: [AlertNote]

    public init(month: String, isPartial: Bool, thresholdN: Double, evaluated: Bool,
                reason: String?, alerts: [AlertItem], notes: [AlertNote]) {
        self.month = month
        self.isPartial = isPartial
        self.thresholdN = thresholdN
        self.evaluated = evaluated
        self.reason = reason
        self.alerts = alerts
        self.notes = notes
    }
}

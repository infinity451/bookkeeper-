package com.bookkeeper.app.core.report

/** 一级类目汇总（share_pct 为展示衍生值，保留 1 位）。 */
data class CategoryTotal(
    val id: String,
    val name: String,
    val amountCents: Long,
    val sharePct: Double,
)

/** 近 12 月趋势点（空月记 0）。 */
data class TrendPoint(
    val month: String,
    val expenseCents: Long,
    val incomeCents: Long,
)

/** 单侧环比：仅当上月合计 > 0 时可比。 */
data class SideComparison(
    val thisCents: Long,
    val lastCents: Long,
    val comparable: Boolean,
    val pct: Double?,
    val reason: String?,
)

data class Comparison(
    val applicable: Boolean,
    val reason: String?,
    val expense: SideComparison,
    val income: SideComparison,
)

data class MonthlyReport(
    val month: String,
    val isPartial: Boolean,
    val asOf: String?,
    val expenseTotalCents: Long,
    val incomeTotalCents: Long,
    val expenseByCategory: List<CategoryTotal>,
    val incomeByCategory: List<CategoryTotal>,
    val trend: List<TrendPoint>,
    val comparison: Comparison,
)

data class AlertItem(
    val categoryId: String,
    val categoryName: String,
    val monthTotalCents: Long,
    val baselineAvg: Double,
    val ratio: Double,
    val n: Double,
)

data class AlertNote(
    val categoryId: String,
    val categoryName: String,
    val reason: String,
)

data class AlertResult(
    val month: String,
    val isPartial: Boolean,
    val thresholdN: Double,
    val evaluated: Boolean,
    val reason: String?,
    val alerts: List<AlertItem>,
    val notes: List<AlertNote>,
)

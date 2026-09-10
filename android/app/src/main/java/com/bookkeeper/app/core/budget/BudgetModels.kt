package com.bookkeeper.app.core.budget

/** 预算范围：总预算 / 一级支出类目预算。 */
enum class BudgetScope(val wire: String) {
    TOTAL("total"),
    CATEGORY("category"),
    ;

    companion object {
        fun fromWire(value: String?): BudgetScope? = entries.firstOrNull { it.wire == value }
    }
}

/** 数据库中的一条预算记录。 */
data class BudgetRow(
    val id: String,
    val scopeType: BudgetScope,
    val categoryId: String?,
    val amountCents: Long,
    val createdAtUtc: String,
    val updatedAtUtc: String,
)

/** 读取出的预算条目（悬空条目 categoryName=null 且 categoryDeleted=true）。 */
data class BudgetItem(
    val id: String,
    val scopeType: BudgetScope,
    val categoryId: String?,
    val categoryName: String?,
    val amountCents: Long,
    val categoryDeleted: Boolean,
)

data class Budgets(
    val total: BudgetItem?,
    val categories: List<BudgetItem>,
    val orphans: List<BudgetItem>,
)

data class BudgetProgressItem(
    val scopeType: BudgetScope,
    val categoryId: String?,
    val categoryName: String?,
    val budgetCents: Long,
    val spentCents: Long,
    val remainingCents: Long,
    val usagePct: Double?,
    val over: Boolean,
    val level: String,
)

data class BudgetOrphan(
    val scopeType: BudgetScope,
    val categoryId: String?,
    val categoryName: String?,
    val budgetCents: Long,
    val categoryDeleted: Boolean,
)

data class BudgetProgress(
    val month: String,
    val asOf: String,
    val total: BudgetProgressItem?,
    val categories: List<BudgetProgressItem>,
    val orphans: List<BudgetOrphan>,
)

data class BudgetTotalSummary(
    val budgetCents: Long,
    val spentCents: Long,
    val remainingCents: Long,
    val usagePct: Double?,
    val over: Boolean,
)

data class BudgetCategorySummary(
    val categoryName: String?,
    val budgetCents: Long,
    val spentCents: Long,
    val remainingCents: Long,
    val usagePct: Double?,
    val over: Boolean,
    val level: String,
)

data class AdviceSummary(
    val month: String,
    val asOf: String,
    val daysLeft: Int,
    val total: BudgetTotalSummary?,
    val topCategories: List<BudgetCategorySummary>,
    val topN: Int,
)

/** LLM 建议通道结果（只含建议文本；错误码与 Stage 3-5 语义一致）。 */
sealed class AdviceOutcome {
    data class Ok(val advice: String) : AdviceOutcome()
    data class Failure(val code: String, val message: String) : AdviceOutcome()

    /**
     * 通道返回了"不是可用建议文本"的响应（非字符串/不可解析）。
     * 与 Web `budget_advice` 一致：由服务层统一给出 `bad_response` 与固定文案。
     */
    data object BadResponse : AdviceOutcome()
}

/** 预算建议通道抽象（生产实现走 App → Gateway；测试可注入）。 */
interface AdviceClient {
    fun advise(summaryText: String): AdviceOutcome
}

data class BudgetAdviceResult(
    val status: String,                 // ok | empty | error
    val kind: String = "budget_advice",
    val advice: String?,
    val summary: AdviceSummary,
    val summaryText: String?,
    val errorCode: String?,
    val error: String?,
)

package com.bookkeeper.app.core.ask

/**
 * 自然语言查账（Stage 6.6，口径严格对齐 Web `app/services/ask.py`）。
 *
 * 硬边界：LLM 只输出 {intent, time_type} 两个**枚举**；N、日期、日期范围、类目全部由本地
 * 确定性解析；金额/笔数只由本地数据库查询聚合产生（LLM 不生成、不接触任何账务数字）。
 */
enum class AskIntent(val wire: String) {
    EXPENSE_TOTAL("expense_total"),
    INCOME_TOTAL("income_total"),
    BALANCE("balance"),
    COUNT("count"),
    UNSUPPORTED("unsupported"),
    ;

    companion object {
        /** 非法/缺失 → null（调用方据此澄清，绝不猜）。 */
        fun fromWire(value: String?): AskIntent? = entries.firstOrNull { it.wire == value }

        val DIRECTION: Map<AskIntent, String> = mapOf(
            EXPENSE_TOTAL to "expense",
            INCOME_TOTAL to "income",
        )
    }
}

enum class AskTimeType(val wire: String) {
    THIS_MONTH("this_month"),
    LAST_MONTH("last_month"),
    TODAY("today"),
    RECENT_DAYS("recent_days"),
    MONTH("month"),
    RANGE("range"),
    UNSUPPORTED("unsupported"),
    ;

    companion object {
        fun fromWire(value: String?): AskTimeType? = entries.firstOrNull { it.wire == value }
    }
}

/** 意图通道结果：只含两个枚举（或错误）。 */
sealed class IntentOutcome {
    data class Ok(val intent: AskIntent?, val timeType: AskTimeType?) : IntentOutcome()
    data class Failure(val code: String, val message: String) : IntentOutcome()

    /** 通道返回的不是可用对象（非 JSON/非对象）→ 澄清，不猜。 */
    data object BadResponse : IntentOutcome()
}

/** 查账意图通道抽象（生产实现走 App → Gateway；测试可注入）。 */
interface IntentClient {
    fun intent(text: String): IntentOutcome
}

/** 诊断信息：LLM 给的枚举 + 本地解析出的时间窗口与类目（不含任何猜测）。 */
data class AskTrace(
    val intent: String,
    val timeType: String,
    val localType: String,
    val from: String,
    val to: String,
    val category: String?,
)

/**
 * 四态结果（ok / clarify / unsupported / error）。
 * 金额为整数分；count 为笔数；period 为服务层/computed 的闭区间。
 */
data class AskResult(
    val status: String,
    val kind: String = "ask",
    val intent: AskIntent?,
    val timeType: AskTimeType?,
    val periodFrom: String? = null,
    val periodTo: String? = null,
    val categoryName: String? = null,
    val amountCents: Long? = null,
    val count: Int? = null,
    val question: String? = null,
    val reason: String? = null,
    val errorCode: String? = null,
    val error: String? = null,
    val trace: AskTrace? = null,
)

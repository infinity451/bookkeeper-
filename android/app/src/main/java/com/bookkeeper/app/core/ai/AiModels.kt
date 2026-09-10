package com.bookkeeper.app.core.ai

import com.bookkeeper.app.core.model.ClassificationSource
import com.bookkeeper.app.core.model.TxType
import java.time.LocalDate

/** AI 入口三态（与 Stage 3 契约一致：success / confirm / error；任何状态都不直接入账）。 */
enum class AiStatus { SUCCESS, CONFIRM, ERROR }

/** 需要用户澄清的项。 */
enum class AiNeed(val wire: String) {
    AMOUNT("amount"),
    DATE("date"),
    CATEGORY("category"),
}

/** 确认卡候选；categoryId=null 表示"未分类"（落对应方向兜底叶子并记 unclassified）。 */
data class AiCandidate(
    val categoryId: String?,
    val categoryPath: String?,
    val source: ClassificationSource,
    val isDefault: Boolean,
    val isUnclassified: Boolean = false,
)

/**
 * 解析结果：金额/日期**一定来自本地确定性解析**；LLM 只提供理解结果（方向/候选）。
 * 失败（error）不落库、不猜分类。
 */
data class AiParseState(
    val status: AiStatus,
    val need: AiNeed?,
    val txType: TxType,
    val amountCents: Long?,
    val txDate: LocalDate?,
    val dateNote: String?,
    val remark: String,
    val candidates: List<AiCandidate>,
    val errorCode: String?,
    val error: String?,
)

/** 入账结果（确认后经确定性账务核心写入本地库）。 */
data class AiConfirmResult(
    val ok: Boolean,
    val errorCode: String?,
    val error: String?,
    val transactionId: String?,
)

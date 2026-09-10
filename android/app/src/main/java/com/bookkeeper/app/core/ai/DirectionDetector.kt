package com.bookkeeper.app.core.ai

import com.bookkeeper.app.core.classify.Normalizer
import com.bookkeeper.app.core.model.TxType

/**
 * 方向启发（本地确定性，对齐 Web `app/services/llm.py:detect_direction`）。
 *
 * 命中明确收入语义词 → income，否则 expense（仅启发，最终由用户在确认卡决定）。
 * 该判断不依赖 LLM，也不使用金额/日期。
 */
object DirectionDetector {

    private val INCOME_HINTS = listOf(
        "收到", "收款", "工资", "奖金", "报销到账", "退款到账", "红包到账", "转入到账",
    )

    fun detect(text: String?): TxType {
        val norm = Normalizer.normalize(text)
        return if (INCOME_HINTS.any { norm.contains(it) }) TxType.INCOME else TxType.EXPENSE
    }
}

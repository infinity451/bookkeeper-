package com.bookkeeper.app.core.money

/**
 * 手动/表单金额解析（对齐 Web `app/services/amount.py:parse_amount_to_cents`）。
 *
 * 死规矩：最多两位小数、必须 > 0；超位/负号/非法字符直接拒绝，不静默舍入。
 * 金额统一用整数分（Long；SQLite INTEGER 64 位）。
 */
object AmountParser {

    private val AMOUNT_PATTERN = Regex("^\\d+(\\.\\d{1,2})?$")
    private const val FULL_WIDTH = "０１２３４５６７８９．，　"
    private const val HALF_WIDTH = "0123456789., "

    /** 全角转半角、去首尾空白、去千分位逗号（与 Web `_normalize` 一致）。 */
    fun normalize(text: String): String {
        val sb = StringBuilder(text.length)
        for (ch in text) {
            val index = FULL_WIDTH.indexOf(ch)
            sb.append(if (index >= 0) HALF_WIDTH[index] else ch)
        }
        return sb.toString().trim().replace(",", "")
    }

    /** 解析金额（元）为整数分；非法输入抛 [IllegalArgumentException]（不静默舍入）。 */
    fun parse(value: Any?): Long {
        val text = normalize(pythonString(value))
        if (text.isEmpty()) throw IllegalArgumentException("金额不能为空")
        if (text.startsWith("-") || text.startsWith("+") || text.contains("+")) {
            throw IllegalArgumentException("金额必须为不含正负号的非负小数值")
        }
        if (!AMOUNT_PATTERN.matches(text)) {
            throw IllegalArgumentException("金额格式非法：最多两位小数，且不能为负")
        }
        val cents = if (text.contains(".")) {
            val parts = text.split(".", limit = 2)
            val whole = parts[0].toLongOrNull() ?: throw IllegalArgumentException("金额超出可表示范围")
            val frac = parts[1].padEnd(2, '0').toLongOrNull() ?: throw IllegalArgumentException("金额超出可表示范围")
            whole * 100 + frac
        } else {
            val whole = text.toLongOrNull() ?: throw IllegalArgumentException("金额超出可表示范围")
            whole * 100
        }
        if (cents <= 0) throw IllegalArgumentException("金额必须大于 0")
        return cents
    }

    /**
     * 模拟 Python `str(value or "")` 的取值语义（用于与 Web 行为逐项一致）：
     * null/false/0 → ""；其余转字符串。
     */
    fun pythonString(value: Any?): String = when (value) {
        null -> ""
        is Boolean -> if (value) "True" else ""
        is Int -> if (value == 0) "" else value.toString()
        is Long -> if (value == 0L) "" else value.toString()
        is Double -> if (value == 0.0) "" else value.toString()
        is Float -> if (value == 0.0f) "" else value.toString()
        else -> value.toString()
    }
}

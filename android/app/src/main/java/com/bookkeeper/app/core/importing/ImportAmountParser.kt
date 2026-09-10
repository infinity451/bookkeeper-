package com.bookkeeper.app.core.importing

import kotlin.math.abs

/**
 * 平台账单金额解析（对齐 Web `app/services/importing.py:_parse_amount_to_cents`）。
 *
 * 与手动入口不同：允许正负号（方向以平台"收/支"列为准），返回**绝对值**整数分；
 * 去千分位逗号；超过两位小数/非法字符直接拒绝（不静默舍入）。
 */
object ImportAmountParser {

    private val AMOUNT_PATTERN = Regex("^[+-]?\\d+(\\.\\d{1,2})?$")

    fun parseToAbsoluteCents(text: String?): Long {
        val cleaned = (text ?: "").trim().replace(",", "")
        if (cleaned.isEmpty()) throw IllegalArgumentException("金额为空")
        if (!AMOUNT_PATTERN.matches(cleaned)) {
            throw IllegalArgumentException("金额格式非法（须为数字且最多两位小数）: $text")
        }
        val body = cleaned.removePrefix("+").removePrefix("-")
        val parts = body.split(".", limit = 2)
        val whole = parts[0].toLongOrNull() ?: throw IllegalArgumentException("金额非法: $text")
        val frac = if (parts.size > 1) {
            parts[1].padEnd(2, '0').toLongOrNull() ?: throw IllegalArgumentException("金额非法: $text")
        } else {
            0L
        }
        return abs(whole * 100 + frac)
    }
}

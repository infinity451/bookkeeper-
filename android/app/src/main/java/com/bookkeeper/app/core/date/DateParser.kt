package com.bookkeeper.app.core.date

import com.bookkeeper.app.core.model.DateParseResult
import java.time.LocalDate

/**
 * 日期确定性解析（对齐 Web `app/services/llm.py:parse_date_from_text`）。
 *
 * 规则：周几/星期/礼拜无上下文 → 歧义（须澄清）；显式日期/相对日期唯一 → 返回；
 * 多个不同日期 → 歧义；无日期词 → (null, false) 由调用方默认今天。绝不猜测。
 */
object DateParser {

    private val WEEKDAY = Regex("周[一二三四五六日天]|星期[一二三四五六日天]|礼拜[一二三四五六日天]")
    private val ABS_DATE = Regex("(\\p{Nd}{4})-(\\p{Nd}{1,2})-(\\p{Nd}{1,2})")
    private val CN_DATE = Regex("(\\p{Nd}{1,2})[月/](\\p{Nd}{1,2})[日号]?")
    private val RELATIVE = linkedMapOf(
        "今天" to 0, "今日" to 0,
        "昨天" to -1, "昨日" to -1,
        "明天" to 1, "明日" to 1,
        "前天" to -2, "后天" to 2,
    )

    fun parse(text: String, today: LocalDate): DateParseResult {
        if (WEEKDAY.containsMatchIn(text)) return DateParseResult(null, true)

        val found = LinkedHashSet<LocalDate>()
        for (match in ABS_DATE.findAll(text)) {
            val year = unicodeDigitsToInt(match.groupValues[1]) ?: continue
            val month = unicodeDigitsToInt(match.groupValues[2]) ?: continue
            val day = unicodeDigitsToInt(match.groupValues[3]) ?: continue
            runCatching { LocalDate.of(year, month, day) }.getOrNull()?.let { found.add(it) }
        }
        for (match in CN_DATE.findAll(text)) {
            val month = unicodeDigitsToInt(match.groupValues[1]) ?: continue
            val day = unicodeDigitsToInt(match.groupValues[2]) ?: continue
            runCatching { LocalDate.of(today.year, month, day) }.getOrNull()?.let { found.add(it) }
        }
        for ((word, delta) in RELATIVE) {
            if (text.contains(word)) found.add(today.plusDays(delta.toLong()))
        }

        return when {
            found.isEmpty() -> DateParseResult(null, false)
            found.size == 1 -> DateParseResult(found.first(), false)
            else -> DateParseResult(null, true)
        }
    }

    private fun unicodeDigitsToInt(value: String): Int? {
        val sb = StringBuilder(value.length)
        for (ch in value) {
            val digit = Character.digit(ch, 10)
            if (digit < 0) return null
            sb.append(digit)
        }
        return sb.toString().toIntOrNull()
    }
}

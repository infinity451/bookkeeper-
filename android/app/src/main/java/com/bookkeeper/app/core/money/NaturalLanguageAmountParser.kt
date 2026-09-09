package com.bookkeeper.app.core.money

/**
 * 自然语言金额确定性解析（对齐 Web `app/services/llm.py:parse_amount_from_text`）。
 *
 * 仅当出现**恰一个唯一金额**时返回分；无金额/歧义/超两位/角分口语 → null（澄清，不猜）。
 * 该解析是金额权威来源；LLM 不得生成/修改金额（Stage 3 冻结口径）。
 */
object NaturalLanguageAmountParser {

    // Python `\d` 匹配 Unicode 数字；Kotlin 用 \p{Nd} 并做 Unicode→ASCII 转换。
    private val TOKEN_RE = Regex("(?<![\\p{Nd}.])([¥￥])?(\\p{Nd}+(?:\\.\\p{Nd}{1,2})?)(?!\\p{Nd})")
    private val UNIT_RE = Regex("\\s*(元|块|块钱|角)")

    /** 返回唯一金额（分）或 null（无法唯一确定）。 */
    fun parseAmountFromText(text: String): Long? {
        val cents = LinkedHashSet<Long>()
        for (match in TOKEN_RE.findAll(text)) {
            val prefix = match.groups[1]?.value
            val num = match.groups[2]!!.value
            val tail = text.substring(match.range.last + 1)
            val unitMatch = UNIT_RE.matchAt(tail, 0)
            if (unitMatch != null) {
                // Python 仅检查 ASCII 数字（"30块5"歧义；"30块５"不歧义）。
                val after = tail.substring(unitMatch.range.last + 1)
                if (after.isNotEmpty() && after[0] in '0'..'9') return null
            }
            val unit = unitMatch?.groups?.get(1)?.value
            val dot = num.indexOf('.')
            val whole = if (dot >= 0) num.substring(0, dot) else num
            val frac = if (dot >= 0) num.substring(dot + 1) else ""
            if (prefix == null && frac.isEmpty() && unit == null) continue
            if (unit == "角") {
                if (frac.isNotEmpty()) return null
                cents.add((unicodeDigitsToLong(whole) ?: return null) * 10)
            } else {
                val fracPadded = if (frac.isEmpty()) "00" else frac.padEnd(2, '0')
                val wholeValue = unicodeDigitsToLong(whole) ?: return null
                val fracValue = unicodeDigitsToLong(fracPadded) ?: return null
                cents.add(wholeValue * 100 + fracValue)
            }
        }
        return if (cents.size == 1) cents.first() else null
    }

    private fun unicodeDigitsToLong(value: String): Long? {
        val sb = StringBuilder(value.length)
        for (ch in value) {
            val digit = Character.digit(ch, 10)
            if (digit < 0) return null
            sb.append(digit)
        }
        return sb.toString().toLongOrNull()
    }
}

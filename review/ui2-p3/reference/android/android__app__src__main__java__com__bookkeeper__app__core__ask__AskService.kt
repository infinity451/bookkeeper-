package com.bookkeeper.app.core.ask

import com.bookkeeper.app.core.category.CategoryCatalog
import com.bookkeeper.app.core.model.CategoryNode
import com.bookkeeper.app.core.model.TxType
import com.bookkeeper.app.data.db.LedgerDao
import java.time.LocalDate
import java.time.YearMonth

/**
 * 自然语言查账服务（Stage 6.6，口径严格对齐 Web `app/services/ask.py`）。
 *
 * 链路：问句 → LLM 只给 {intent, time_type} 枚举 → 本地确定性解析 N/日期/范围/类目 →
 * 本地数据库确定性聚合 → 四态结果（ok / clarify / unsupported / error）。
 *
 * 纪律：
 * - LLM 输出越界（非法枚举/缺失）→ **澄清**，绝不猜；
 * - 本地时间解析与 LLM 时间类型交叉校验，不一致 → 澄清（不答非所问）；
 * - 类目必须落回当前冻结类目树；方向冲突/多候选/跨方向同名 → 澄清；
 * - 金额（整数分）与笔数只由本地查询聚合产出；本流程**不写库**；
 * - LLM 通道错误（unconfigured/unavailable/timeout/bad_response）沿用 Stage 3 语义 → error，不降级编数字。
 */
object AskService {

    private const val CLARIFY_EMPTY = "请描述你想查的内容，如：本月支出了多少"
    private const val CLARIFY_NOT_UNDERSTOOD = "没能理解你想查什么，请换个说法"
    private const val CLARIFY_NO_INTENT = "没能理解你想查什么，请换个说法（如：本月支出了多少）"
    private const val CLARIFY_NO_TIME =
        "没能确定查询的时间范围，请说明（如：本月 / 上月 / 近 7 天 / 2026-03）"
    private const val CLARIFY_TIME_MISMATCH =
        "时间范围没看明白，请明确（如：本月 / 上月 / 近 7 天 / 指定起止日期）"
    private const val UNSUPPORTED_REASON =
        "预算/预测/建议类问题暂不支持（预算属后续阶段），仅支持查账事实"

    private val THIS_MONTH_WORDS = listOf("这个月", "本月", "这月")
    private val LAST_MONTH_WORDS = listOf("上个月", "上月")
    private val TODAY_WORDS = listOf("今天", "今日")
    private val REL_DAYS = listOf(
        "昨天" to -1, "昨日" to -1, "前天" to -2, "明天" to 1, "后天" to 2,
    )
    private val CN_NUM = mapOf(
        "一" to 1, "二" to 2, "两" to 2, "三" to 3, "四" to 4, "五" to 5,
        "六" to 6, "七" to 7, "八" to 8, "九" to 9, "十" to 10,
    )
    private val N_DAYS_RE = Regex("(?:近|最近|过去|这)\\s*([0-9]+|[一二两三四五六七八九十]+)\\s*天")
    private val WEEK_DAYS = listOf(
        "近一周" to 7, "近两周" to 14, "最近一周" to 7, "最近两周" to 14, "这一周" to 7,
    )
    private val ABS_DATE_RE = Regex("(\\d{4})[-/年](\\d{1,2})[-/月](\\d{1,2})[日号]?")
    private val ABS_MONTH_RE = Regex("(\\d{4})[-/年](\\d{1,2})")
    private val BARE_MONTH_RE = Regex("(?<![\\d月])(\\d{1,2})月")
    private val CN_DATE_RE = Regex("(\\d{1,2})月(\\d{1,2})[日号]?")
    private val BARE_DAY_RE = Regex("(?:^|[^\\d])(\\d{1,2})[日号]$")
    private val RANGE_SEPS = listOf("到", "至", "～", "~", "—", "－")
    private val RANGE_PUNCT = Regex("[，。；,!?？]")
    private val TOKEN_PREFIX = Regex("^(从|自)")
    private val TODAY_ALIASES = setOf("今天", "今日", "现在", "至今", "目前")

    fun ask(
        dao: LedgerDao,
        catalog: CategoryCatalog,
        text: String,
        today: LocalDate,
        intentClient: IntentClient,
        trace: Boolean = false,
    ): AskResult {
        val question = text.trim()
        if (question.isEmpty()) return clarify(CLARIFY_EMPTY, null, null)

        val outcome = intentClient.intent(question)
        val (intent, timeType) = when (outcome) {
            is IntentOutcome.Failure -> return AskResult(
                status = "error", intent = null, timeType = null,
                errorCode = outcome.code, error = outcome.message,
            )
            // 模型返回不可解析（非对象）→ 澄清（不猜）。
            is IntentOutcome.BadResponse -> return clarify(CLARIFY_NOT_UNDERSTOOD, null, null)
            is IntentOutcome.Ok -> outcome.intent to outcome.timeType
        }
        if (intent == null) return clarify(CLARIFY_NO_INTENT, null, timeType)
        if (intent == AskIntent.UNSUPPORTED) {
            return AskResult(
                status = "unsupported", intent = AskIntent.UNSUPPORTED, timeType = null,
                reason = UNSUPPORTED_REASON,
            )
        }
        if (timeType == null || timeType == AskTimeType.UNSUPPORTED) {
            return clarify(CLARIFY_NO_TIME, intent, timeType)
        }

        val direction = AskIntent.DIRECTION[intent]
        val spec = resolveTime(question, today, timeType)
            ?: return clarify(CLARIFY_NO_TIME, intent, timeType)
        if (spec.type != timeType) return clarify(CLARIFY_TIME_MISMATCH, intent, timeType)

        val category = resolveCategory(catalog, question, direction)
        category.reason?.let { return clarify(it, intent, timeType) }

        val rows = dao.transactions().filter {
            !it.txDate.isBefore(spec.from) && !it.txDate.isAfter(spec.to)
        }
        val scoped = category.leafIds?.let { ids -> rows.filter { it.categoryId in ids.toSet() } } ?: rows
        val expenseTotal = scoped.filter { it.txType == TxType.EXPENSE }.sumOf { it.amountCents }
        val incomeTotal = scoped.filter { it.txType == TxType.INCOME }.sumOf { it.amountCents }

        val result = AskResult(
            status = "ok",
            intent = intent,
            timeType = timeType,
            periodFrom = spec.from.toString(),
            periodTo = spec.to.toString(),
            categoryName = category.name,
            amountCents = when (intent) {
                AskIntent.EXPENSE_TOTAL -> expenseTotal
                AskIntent.INCOME_TOTAL -> incomeTotal
                AskIntent.BALANCE -> incomeTotal - expenseTotal
                else -> null
            },
            count = if (intent == AskIntent.COUNT) scoped.size else null,
        )
        return if (trace) {
            result.copy(
                trace = AskTrace(
                    intent = intent.wire,
                    timeType = timeType.wire,
                    localType = spec.type.wire,
                    from = spec.from.toString(),
                    to = spec.to.toString(),
                    category = category.name,
                )
            )
        } else {
            result
        }
    }

    // ---------------- 本地确定性时间解析（N / 指定月 / 相对月 / 今天 / 起止端点） ----------------

    internal data class TimeSpec(val type: AskTimeType, val from: LocalDate, val to: LocalDate)

    private data class Candidate(
        val type: AskTimeType,
        val n: Int? = null,
        val yearMonth: Pair<Int, Int>? = null,
    )

    internal fun resolveTime(text: String, today: LocalDate, llmTimeType: AskTimeType): TimeSpec? {
        val candidates = mutableListOf<Candidate>()
        if (THIS_MONTH_WORDS.any { text.contains(it) }) candidates.add(Candidate(AskTimeType.THIS_MONTH))
        if (LAST_MONTH_WORDS.any { text.contains(it) }) candidates.add(Candidate(AskTimeType.LAST_MONTH))
        if (TODAY_WORDS.any { text.contains(it) }) candidates.add(Candidate(AskTimeType.TODAY))
        parseNDays(text)?.let { candidates.add(Candidate(AskTimeType.RECENT_DAYS, n = it)) }
        monthCandidates(text, today).forEach {
            candidates.add(Candidate(AskTimeType.MONTH, yearMonth = it))
        }

        if (llmTimeType == AskTimeType.RANGE) {
            if (candidates.isNotEmpty()) return null // 与其它时间表达混杂 → 澄清
            val range = parseRange(text, today) ?: return null
            return TimeSpec(AskTimeType.RANGE, range.first, minOf(range.second, today))
        }
        if (candidates.isEmpty() || candidates.size > 1) return null
        val candidate = candidates.first()
        return when (candidate.type) {
            AskTimeType.THIS_MONTH -> TimeSpec(
                AskTimeType.THIS_MONTH, LocalDate.of(today.year, today.monthValue, 1), today,
            )
            AskTimeType.LAST_MONTH -> {
                val year = if (today.monthValue > 1) today.year else today.year - 1
                val month = if (today.monthValue > 1) today.monthValue - 1 else 12
                TimeSpec(
                    AskTimeType.LAST_MONTH,
                    LocalDate.of(year, month, 1),
                    minOf(lastDayOf(year, month), today),
                )
            }
            AskTimeType.TODAY -> TimeSpec(AskTimeType.TODAY, today, today)
            AskTimeType.RECENT_DAYS -> {
                val n = candidate.n ?: return null
                TimeSpec(AskTimeType.RECENT_DAYS, today.minusDays((n - 1).toLong()), today)
            }
            AskTimeType.MONTH -> {
                val (year, month) = candidate.yearMonth ?: return null
                // 非法月份（如“13月”）：Web 在此输入上会抛异常（无冻结行为），App 选择澄清而非崩溃。
                val start = runCatching { LocalDate.of(year, month, 1) }.getOrNull() ?: return null
                TimeSpec(AskTimeType.MONTH, start, minOf(lastDayOf(year, month), today))
            }
            else -> null
        }
    }

    internal fun parseNDays(text: String): Int? {
        val match = N_DAYS_RE.find(text)
        if (match != null) {
            val token = match.groupValues[1]
            val n = token.toIntOrNull() ?: CN_NUM[token]
            return if (n != null && n > 0) n else null
        }
        for ((word, days) in WEEK_DAYS) {
            if (text.contains(word)) return days
        }
        return null
    }

    internal fun dateFromToken(token: String, today: LocalDate): LocalDate? {
        val value = token.trim()
        if (value.isEmpty()) return null
        for ((word, delta) in REL_DAYS) {
            if (value.startsWith(word)) return today.plusDays(delta.toLong())
        }
        if (value in TODAY_ALIASES) return today
        ABS_DATE_RE.find(value)?.let { match ->
            return runCatching {
                LocalDate.of(
                    match.groupValues[1].toInt(),
                    match.groupValues[2].toInt(),
                    match.groupValues[3].toInt(),
                )
            }.getOrNull()
        }
        CN_DATE_RE.find(value)?.let { match ->
            return runCatching {
                LocalDate.of(today.year, match.groupValues[1].toInt(), match.groupValues[2].toInt())
            }.getOrNull()
        }
        return null
    }

    internal fun parseRange(text: String, today: LocalDate): Pair<LocalDate, LocalDate>? {
        var index = -1
        var separator = ""
        for (candidate in RANGE_SEPS) {
            val found = text.indexOf(candidate)
            if (found >= 0) {
                index = found
                separator = candidate
                break
            }
        }
        if (index < 0) return null
        var left = text.substring(0, index).trim()
        var right = text.substring(index + separator.length).trim()
        right = RANGE_PUNCT.split(right).firstOrNull().orEmpty()
        left = TOKEN_PREFIX.replace(left, "").trim()
        if (left.isEmpty() || right.isEmpty()) return null
        val start = dateFromToken(left, today)
        var end = dateFromToken(right, today)
        if (end == null) {
            val bareDay = BARE_DAY_RE.find(right)
            if (bareDay != null && start != null) {
                end = runCatching {
                    LocalDate.of(start.year, start.monthValue, bareDay.groupValues[1].toInt())
                }.getOrNull()
            }
        }
        if (start == null || end == null) return null
        if (end.isBefore(start)) return null // 起止颠倒 → 澄清
        return start to end
    }

    internal fun monthCandidates(text: String, today: LocalDate): List<Pair<Int, Int>> {
        val result = mutableListOf<Pair<Int, Int>>()
        for (match in ABS_MONTH_RE.findAll(text)) {
            val rest = text.substring(match.range.last + 1)
            if (Regex("^-\\d{1,2}").find(rest) != null) continue // 完整日期里的年月不算“指定月”
            val year = match.groupValues[1].toInt()
            val month = match.groupValues[2].toInt()
            if (month in 1..12) result.add(year to month)
        }
        if (result.isEmpty()) {
            for (match in BARE_MONTH_RE.findAll(text)) {
                result.add(today.year to match.groupValues[1].toInt())
            }
        }
        return result
    }

    // ---------------- 类目本地解析（映射并校验到当前冻结树） ----------------

    internal data class CategoryResolution(
        val leafIds: List<String>?,
        val name: String?,
        val reason: String?,
    )

    internal fun resolveCategory(
        catalog: CategoryCatalog,
        text: String,
        direction: String?,
    ): CategoryResolution {
        // 节点次序与 Web 一致（每个一级类目随后是其叶子），只影响“多候选/方向冲突”提示文案的排序，
        // 不影响任何统计数字。
        val ordered: List<CategoryNode> =
            catalog.tops.flatMap { top -> listOf(top) + catalog.leavesOf(top.id) }
        val names = LinkedHashMap<String, MutableList<CategoryNode>>()
        for (node in ordered) names.getOrPut(node.name) { mutableListOf() }.add(node)

        val hits = names.filterKeys { it.isNotEmpty() && text.contains(it) }
        if (hits.isEmpty()) return CategoryResolution(null, null, null)

        // 长名覆盖短名（如「红包礼金」覆盖其子串「红包」）；同长度保持原次序（稳定排序）。
        val sorted = hits.entries.sortedByDescending { it.key.length }
        val kept = mutableListOf<Pair<String, List<CategoryNode>>>()
        for (entry in sorted) {
            if (kept.any { (keptName, _) -> keptName != entry.key && entry.key in keptName }) continue
            kept.add(entry.key to entry.value)
        }
        val originalNames = kept.map { it.first }

        var filtered: List<Pair<String, List<CategoryNode>>> = kept
        if (direction == "expense" || direction == "income") {
            filtered = kept
                .map { (name, nodes) -> name to nodes.filter { it.kind.wire == direction } }
                .filter { it.second.isNotEmpty() }
            if (filtered.isEmpty()) {
                val shown = originalNames.take(2).joinToString("、")
                return CategoryResolution(
                    null, null, "“$shown”与本次查询的收支方向不一致，请确认类目",
                )
            }
        }
        if (filtered.size > 1) {
            val shown = filtered.take(2).joinToString("、") { it.first }
            return CategoryResolution(null, null, "“$shown”同时指向多个类目，请明确要查哪一个")
        }

        val (name, nodes) = filtered.first()
        val leafIds = mutableListOf<String>()
        for (node in nodes) {
            if (node.parentId == null) {
                leafIds.addAll(catalog.leavesOf(node.id).map { it.id })
            } else {
                leafIds.add(node.id)
            }
        }
        if (leafIds.isEmpty()) {
            return CategoryResolution(null, null, "类目“$name”没有可统计的叶子类目")
        }
        return CategoryResolution(leafIds, name, null)
    }

    private fun lastDayOf(year: Int, month: Int): LocalDate =
        YearMonth.of(year, month).atEndOfMonth()

    private fun clarify(question: String, intent: AskIntent?, timeType: AskTimeType?): AskResult =
        AskResult(status = "clarify", intent = intent, timeType = timeType, question = question)
}

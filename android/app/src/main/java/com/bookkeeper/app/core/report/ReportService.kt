package com.bookkeeper.app.core.report

import com.bookkeeper.app.core.category.CategoryCatalog
import com.bookkeeper.app.core.model.TransactionRecord
import com.bookkeeper.app.core.model.TxType
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

/**
 * 月度报告 + 异常提醒（Stage 6.4，口径严格对齐 Web `app/services/report.py`）。
 *
 * 金额一律整数分、只做整数累加；占比/环比/月均/倍数为展示衍生值（round）。
 * 默认月 = 最近已完成自然月；部分月统计上界截到 today 且不做环比/异常提醒；
 * 环比仅在上月合计 > 0 时可比；异常提醒仅支出、严格大于、历史不足/基线 0/当月 0 不触发。
 * UI 只展示本服务返回的数字。
 */
object ReportService {

    private val MONTH_PATTERN = Regex("\\d{4}-(0[1-9]|1[0-2])")

    fun monthAdd(year: Int, month: Int, delta: Int): Pair<Int, Int> {
        val total = year * 12 + (month - 1) + delta
        return Math.floorDiv(total, 12) to (Math.floorMod(total, 12) + 1)
    }

    fun monthKey(year: Int, month: Int): String = "%04d-%02d".format(year, month)

    fun defaultMonthKey(today: LocalDate): String {
        val (year, month) = monthAdd(today.year, today.monthValue, -1)
        return monthKey(year, month)
    }

    fun parseMonth(month: String?): Pair<Int, Int> {
        if (month == null || !MONTH_PATTERN.matches(month)) {
            throw IllegalArgumentException("月份格式须为 YYYY-MM")
        }
        return month.substring(0, 4).toInt() to month.substring(5, 7).toInt()
    }

    private fun lastDay(year: Int, month: Int): LocalDate {
        val (y, m) = monthAdd(year, month, 1)
        return LocalDate.of(y, m, 1).minusDays(1)
    }

    /** 年-月元组比较（Kotlin Pair 不可比较）。 */
    private fun monthLess(a: Pair<Int, Int>, b: Pair<Int, Int>): Boolean =
        a.first < b.first || (a.first == b.first && a.second < b.second)

    private fun monthGreater(a: Pair<Int, Int>, b: Pair<Int, Int>): Boolean =
        a.first > b.first || (a.first == b.first && a.second > b.second)

    /** Python `round` 半偶舍入（展示衍生值）。 */
    internal fun pythonRound(value: Double, digits: Int): Double =
        if (value.isNaN() || value.isInfinite()) {
            value
        } else {
            BigDecimal(value).setScale(digits, RoundingMode.HALF_EVEN).toDouble()
        }

    private fun categoryList(
        totals: Map<String, Long>,
        kindTotal: Long,
        catalog: CategoryCatalog,
    ): List<CategoryTotal> {
        if (kindTotal == 0L) return emptyList()
        return totals.map { (topId, amount) ->
            val top = catalog.node(topId) ?: error("一级类目不存在: $topId")
            CategoryTotal(top.id, top.name, amount, pythonRound(amount.toDouble() / kindTotal * 100, 1))
        }.sortedBy { catalog.node(it.id)!!.sortOrder }
    }

    private fun sideComparison(thisCents: Long, lastCents: Long, sideName: String): SideComparison {
        if (lastCents == 0L) {
            return SideComparison(
                thisCents, lastCents, comparable = false, pct = null,
                reason = "上月无${sideName}数据，不可比",
            )
        }
        return SideComparison(
            thisCents, lastCents, comparable = true,
            pct = pythonRound((thisCents - lastCents).toDouble() / lastCents * 100, 2),
            reason = null,
        )
    }

    fun buildMonthlyReport(
        transactions: List<TransactionRecord>,
        catalog: CategoryCatalog,
        month: String? = null,
        today: LocalDate,
    ): MonthlyReport {
        val current = today.year to today.monthValue
        val (year, mon) = parseMonth(month ?: defaultMonthKey(today))
        val target = year to mon
        val status = when {
            monthLess(target, current) -> "completed"
            target == current -> "partial"
            else -> "future"
        }

        val start = LocalDate.of(year, mon, 1)
        val endCandidate = lastDay(year, mon)
        val end = if (endCandidate.isAfter(today)) today else endCandidate

        val inRange = transactions.filter { !it.txDate.isBefore(start) && !it.txDate.isAfter(end) }
        var expenseTotal = 0L
        var incomeTotal = 0L
        val expenseByTop = mutableMapOf<String, Long>()
        val incomeByTop = mutableMapOf<String, Long>()
        for (tx in inRange) {
            val top = catalog.topOf(tx.categoryId) ?: error("类目不属于预置树: ${tx.categoryId}")
            if (tx.txType == TxType.EXPENSE) {
                expenseTotal += tx.amountCents
                expenseByTop[top.id] = (expenseByTop[top.id] ?: 0L) + tx.amountCents
            } else {
                incomeTotal += tx.amountCents
                incomeByTop[top.id] = (incomeByTop[top.id] ?: 0L) + tx.amountCents
            }
        }

        var lastExpense = 0L
        var lastIncome = 0L
        if (status == "completed") {
            val (prevYear, prevMonth) = monthAdd(year, mon, -1)
            val prevStart = LocalDate.of(prevYear, prevMonth, 1)
            val prevEnd = lastDay(prevYear, prevMonth)
            for (tx in transactions) {
                if (tx.txDate.isBefore(prevStart) || tx.txDate.isAfter(prevEnd)) continue
                if (tx.txType == TxType.EXPENSE) lastExpense += tx.amountCents else lastIncome += tx.amountCents
            }
        }

        val (firstYear, firstMonth) = monthAdd(year, mon, -11)
        val trendStart = LocalDate.of(firstYear, firstMonth, 1)
        val trendEnd = if (endCandidate.isAfter(today)) today else endCandidate
        val bucket = mutableMapOf<Pair<Int, Int>, Pair<Long, Long>>()
        for (tx in transactions) {
            if (tx.txDate.isBefore(trendStart) || tx.txDate.isAfter(trendEnd)) continue
            val key = tx.txDate.year to tx.txDate.monthValue
            val existing = bucket[key] ?: (0L to 0L)
            bucket[key] = if (tx.txType == TxType.EXPENSE) {
                (existing.first + tx.amountCents) to existing.second
            } else {
                existing.first to (existing.second + tx.amountCents)
            }
        }
        val trend = mutableListOf<TrendPoint>()
        var cursor = firstYear to firstMonth
        repeat(12) {
            val amounts = bucket[cursor] ?: (0L to 0L)
            trend.add(TrendPoint(monthKey(cursor.first, cursor.second), amounts.first, amounts.second))
            cursor = monthAdd(cursor.first, cursor.second, 1)
        }

        val applicable = status == "completed"
        val reason = when {
            applicable -> null
            status == "partial" -> "目标月为部分月（数据截至今日），不做环比"
            else -> "目标月尚未开始，不做环比"
        }
        return MonthlyReport(
            month = monthKey(year, mon),
            isPartial = status == "partial",
            asOf = if (status == "partial") today.toString() else null,
            expenseTotalCents = expenseTotal,
            incomeTotalCents = incomeTotal,
            expenseByCategory = categoryList(expenseByTop, expenseTotal, catalog),
            incomeByCategory = categoryList(incomeByTop, incomeTotal, catalog),
            trend = trend,
            comparison = Comparison(
                applicable = applicable,
                reason = reason,
                expense = sideComparison(expenseTotal, lastExpense, "支出"),
                income = sideComparison(incomeTotal, lastIncome, "收入"),
            ),
        )
    }

    fun alertMonthlyCategories(
        transactions: List<TransactionRecord>,
        catalog: CategoryCatalog,
        month: String? = null,
        today: LocalDate,
        n: Double = 2.0,
    ): AlertResult {
        val current = today.year to today.monthValue
        val (year, mon) = parseMonth(month ?: defaultMonthKey(today))
        val target = year to mon
        if (n <= 0.0 || n.isNaN()) throw IllegalArgumentException("N 必须为正数")

        fun skip(reason: String) = AlertResult(
            month = monthKey(year, mon),
            isPartial = target == current,
            thresholdN = n,
            evaluated = false,
            reason = reason,
            alerts = emptyList(),
            notes = emptyList(),
        )

        if (monthGreater(target, current)) return skip("目标月尚未开始，不做异常提醒")
        if (target == current) return skip("目标月为部分月（数据截至今日），不做异常提醒")

        val earliest = transactions.minByOrNull { it.txDate }?.txDate
            ?: return skip("账本无交易数据，暂不预警")
        val (baseFirstYear, baseFirstMonth) = monthAdd(year, mon, -3)
        if (monthGreater(earliest.year to earliest.monthValue, baseFirstYear to baseFirstMonth)) {
            return skip("账本历史不足 3 个完整自然月，暂不预警")
        }

        val expenseTops = catalog.tops
            .filter { it.kind.wire == TxType.EXPENSE.wire }
            .sortedBy { it.sortOrder }
        val winStart = LocalDate.of(baseFirstYear, baseFirstMonth, 1)
        val winEnd = lastDay(year, mon)
        val aggregate = mutableMapOf<Pair<Int, Int>, MutableMap<String, Long>>()
        for (tx in transactions) {
            if (tx.txType != TxType.EXPENSE) continue
            if (tx.txDate.isBefore(winStart) || tx.txDate.isAfter(winEnd)) continue
            val top = catalog.topOf(tx.categoryId) ?: continue
            val key = tx.txDate.year to tx.txDate.monthValue
            val bucket = aggregate.getOrPut(key) { mutableMapOf() }
            bucket[top.id] = (bucket[top.id] ?: 0L) + tx.amountCents
        }
        val baseKeys = mutableListOf<Pair<Int, Int>>()
        var cursor = baseFirstYear to baseFirstMonth
        repeat(3) {
            baseKeys.add(cursor)
            cursor = monthAdd(cursor.first, cursor.second, 1)
        }

        val alerts = mutableListOf<AlertItem>()
        val notes = mutableListOf<AlertNote>()
        for (top in expenseTops) {
            val monthAmount = aggregate[target]?.get(top.id) ?: 0L
            if (monthAmount == 0L) continue
            val baseTotal = baseKeys.sumOf { aggregate[it]?.get(top.id) ?: 0L }
            if (baseTotal == 0L) {
                notes.add(AlertNote(top.id, top.name, "该类近 3 月无支出，暂不预警"))
                continue
            }
            if (monthAmount * 3 > n * baseTotal) {
                alerts.add(
                    AlertItem(
                        categoryId = top.id,
                        categoryName = top.name,
                        monthTotalCents = monthAmount,
                        baselineAvg = pythonRound(baseTotal.toDouble() / 3, 2),
                        ratio = pythonRound(monthAmount * 3.0 / baseTotal, 2),
                        n = n,
                    )
                )
            }
        }
        alerts.sortByDescending { it.ratio }

        return AlertResult(
            month = monthKey(year, mon),
            isPartial = false,
            thresholdN = n,
            evaluated = true,
            reason = null,
            alerts = alerts,
            notes = notes,
        )
    }
}

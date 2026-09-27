package com.bookkeeper.app.core.budget

import com.bookkeeper.app.core.category.CategoryCatalog
import com.bookkeeper.app.core.model.TxType
import com.bookkeeper.app.core.report.ReportService
import com.bookkeeper.app.data.db.LedgerDao
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.YearMonth

/**
 * 预算与建议（Stage 6.5，口径严格对齐 Web `app/services/budget.py`）。
 *
 * - 设置：scope ∈ {total, category}；金额整数分且必须 > 0；total 恒 category_id=NULL；
 *   category 必须引用现有 **expense 一级类目**；同 scope 覆盖更新（不新增行）；
 * - 读取：total / categories / orphans（类目被删后 SET NULL → 悬空记录保留并标记，不参与计算）；
 * - 进度：窗口 = 当月 1 日..today；只统计支出；分类含其全部二级叶子；
 *   剩余可负；使用率仅展示（round 1，预算 ≤0 → None）；超支 = 已支出**严格大于**预算；
 * - 建议：服务端确定性构造聚合摘要（不含备注/商户/单笔明细/支付方式），LLM 只出文本、不写库。
 * UI 只展示本服务返回的数字。
 */
object BudgetService {

    fun setBudget(
        dao: LedgerDao,
        catalog: CategoryCatalog,
        scopeType: BudgetScope,
        amountCents: Long,
        categoryId: String? = null,
    ): String {
        if (amountCents <= 0) throw IllegalArgumentException("预算金额必须为大于 0 的整数（分）")
        if (scopeType == BudgetScope.TOTAL) {
            if (categoryId != null) throw IllegalArgumentException("总预算不允许指定类目")
            val existing = dao.findBudget(BudgetScope.TOTAL, null)
            return if (existing == null) {
                dao.insertBudget(BudgetScope.TOTAL, null, amountCents)
            } else {
                dao.updateBudgetAmount(existing.id, amountCents)
                existing.id
            }
        }
        if (categoryId.isNullOrEmpty()) throw IllegalArgumentException("分类预算必须指定一级类目")
        val node = catalog.node(categoryId) ?: throw IllegalArgumentException("类目不存在")
        if (node.parentId != null) throw IllegalArgumentException("分类预算只能设置到一级类目")
        if (node.kind.wire != TxType.EXPENSE.wire) {
            throw IllegalArgumentException("分类预算只能设置到支出一级类目")
        }
        val existing = dao.findBudget(BudgetScope.CATEGORY, categoryId)
        return if (existing == null) {
            dao.insertBudget(BudgetScope.CATEGORY, categoryId, amountCents)
        } else {
            dao.updateBudgetAmount(existing.id, amountCents)
            existing.id
        }
    }

    fun getBudgets(dao: LedgerDao, catalog: CategoryCatalog): Budgets {
        var total: BudgetItem? = null
        val categories = mutableListOf<BudgetItem>()
        val orphans = mutableListOf<BudgetItem>()
        for (row in dao.budgets()) {
            val node = row.categoryId?.let { catalog.node(it) }
            val isTop = node != null && node.parentId == null
            val deleted = row.scopeType == BudgetScope.CATEGORY && !isTop
            val item = BudgetItem(
                id = row.id,
                scopeType = row.scopeType,
                categoryId = row.categoryId,
                categoryName = if (isTop) node!!.name else null,
                amountCents = row.amountCents,
                categoryDeleted = deleted,
            )
            when {
                row.scopeType == BudgetScope.TOTAL -> total = item
                deleted -> orphans.add(item)
                else -> categories.add(item)
            }
        }
        return Budgets(total, categories, orphans)
    }

    fun budgetProgress(dao: LedgerDao, catalog: CategoryCatalog, today: LocalDate): BudgetProgress {
        val start = LocalDate.of(today.year, today.monthValue, 1)
        val budgets = getBudgets(dao, catalog)
        var spentTotal = 0L
        val spentByTop = mutableMapOf<String, Long>()
        for (tx in dao.transactions()) {
            if (tx.txType != TxType.EXPENSE) continue
            if (tx.txDate.isBefore(start) || tx.txDate.isAfter(today)) continue
            spentTotal += tx.amountCents
            val top = catalog.topOf(tx.categoryId) ?: continue
            spentByTop[top.id] = (spentByTop[top.id] ?: 0L) + tx.amountCents
        }

        fun item(
            scopeType: BudgetScope,
            categoryId: String?,
            categoryName: String?,
            budgetCents: Long,
            spentCents: Long,
        ): BudgetProgressItem {
            val remaining = budgetCents - spentCents
            val usage = if (budgetCents > 0) {
                ReportService.pythonRound(spentCents.toDouble() / budgetCents * 100, 1)
            } else {
                null
            }
            val over = spentCents > budgetCents
            val level = when {
                over -> "over"
                usage != null && usage >= 80 -> "near"
                else -> "normal"
            }
            return BudgetProgressItem(
                scopeType, categoryId, categoryName, budgetCents, spentCents, remaining, usage, over, level,
            )
        }

        val totalItem = budgets.total?.let {
            item(BudgetScope.TOTAL, null, null, it.amountCents, spentTotal)
        }
        val categories = budgets.categories.map {
            item(
                BudgetScope.CATEGORY, it.categoryId, it.categoryName,
                it.amountCents, spentByTop[it.categoryId] ?: 0L,
            )
        }
        val orphans = budgets.orphans.map {
            BudgetOrphan(BudgetScope.CATEGORY, null, null, it.amountCents, true)
        }
        return BudgetProgress(
            month = "%04d-%02d".format(today.year, today.monthValue),
            asOf = today.toString(),
            total = totalItem,
            categories = categories,
            orphans = orphans,
        )
    }

    fun buildAdviceSummary(progress: BudgetProgress, topN: Int = 5): AdviceSummary {
        // 排序口径 = Web 冻结口径（先超支、再使用率降序）+ 确定性并列次序（类目名升序）。
        // Web 口径未定义使用率并列时的顺序（其 ORDER BY 在时间戳并列时返回顺序不稳定），
        // 这里补一个确定性规则，保证 Android 侧同一输入多次运行结果一致。
        val ordered = progress.categories
            .sortedWith(
                compareBy<BudgetProgressItem>(
                    { if (it.over) 0 else 1 },
                    { -(it.usagePct ?: -1.0) },
                    { it.categoryName.orEmpty() },
                )
            )
            .take(topN)
        val total = progress.total
        return AdviceSummary(
            month = progress.month,
            asOf = progress.asOf,
            daysLeft = daysLeft(LocalDate.parse(progress.asOf)),
            total = total?.let {
                BudgetTotalSummary(it.budgetCents, it.spentCents, it.remainingCents, it.usagePct, it.over)
            },
            topCategories = ordered.map {
                BudgetCategorySummary(
                    it.categoryName, it.budgetCents, it.spentCents, it.remainingCents,
                    it.usagePct, it.over, it.level,
                )
            },
            topN = topN,
        )
    }

    fun formatAdviceSummaryText(summary: AdviceSummary): String {
        val lines = mutableListOf<String>()
        lines.add("【当月预算摘要】${summary.month}（数据截至 ${summary.asOf}，剩余 ${summary.daysLeft} 天）")
        val total = summary.total
        if (total == null) {
            lines.add("总预算：未设置")
        } else {
            val usage = total.usagePct?.let { "${formatG(it)}%" } ?: "不可计算"
            lines.add(
                "总预算：${yuan(total.budgetCents)} 元 ｜ 已支出：${yuan(total.spentCents)} 元 ｜ " +
                    "剩余：${yuan(total.remainingCents)} 元 ｜ 使用率：$usage" +
                    if (total.over) "（已超支）" else ""
            )
        }
        if (summary.topCategories.isNotEmpty()) {
            lines.add("分类预算（超支优先、使用率从高到低，最多 ${summary.topN} 项）：")
            for (category in summary.topCategories) {
                val usage = category.usagePct?.let { "${formatG(it)}%" } ?: "不可计算"
                lines.add(
                    "- ${category.categoryName}：预算 ${yuan(category.budgetCents)} 元，已支出 " +
                        "${yuan(category.spentCents)} 元，剩余 ${yuan(category.remainingCents)} 元，" +
                        "使用率 $usage" + if (category.over) "（已超支）" else ""
                )
            }
        } else {
            lines.add("分类预算：未设置")
        }
        lines.add("（本摘要不含交易明细、备注、商户与支付方式。）")
        return lines.joinToString("\n")
    }

    fun budgetAdvice(
        dao: LedgerDao,
        catalog: CategoryCatalog,
        today: LocalDate,
        adviceClient: AdviceClient,
    ): BudgetAdviceResult {
        val progress = budgetProgress(dao, catalog, today)
        val summary = buildAdviceSummary(progress)
        if (progress.total == null && progress.categories.isEmpty()) {
            return BudgetAdviceResult(
                status = "empty", advice = null, summary = summary, summaryText = null,
                errorCode = null, error = "尚未设置预算，无法生成调整建议",
            )
        }
        val summaryText = formatAdviceSummaryText(summary)
        return when (val outcome = adviceClient.advise(summaryText)) {
            is AdviceOutcome.BadResponse -> BudgetAdviceResult(
                status = "error", advice = null, summary = summary, summaryText = summaryText,
                errorCode = "bad_response", error = "模型返回无法解析建议",
            )
            is AdviceOutcome.Ok -> {
                if (outcome.advice.isBlank()) {
                    BudgetAdviceResult(
                        status = "error", advice = null, summary = summary, summaryText = summaryText,
                        errorCode = "bad_response", error = "模型返回无法解析建议",
                    )
                } else {
                    BudgetAdviceResult(
                        status = "ok", advice = outcome.advice.trim(), summary = summary,
                        summaryText = summaryText, errorCode = null, error = null,
                    )
                }
            }
            is AdviceOutcome.Failure -> BudgetAdviceResult(
                status = "error", advice = null, summary = summary, summaryText = summaryText,
                errorCode = outcome.code, error = outcome.message,
            )
        }
    }

    private fun daysLeft(today: LocalDate): Int = YearMonth.from(today).lengthOfMonth() - today.dayOfMonth

    /** 分 → 元文本（两位小数，与 Web `_yuan_text` 一致；负值保留符号）。 */
    internal fun yuan(cents: Long): String =
        BigDecimal(cents).movePointLeft(2).setScale(2, RoundingMode.HALF_EVEN).toPlainString()

    /**
     * 对齐 Python `f"{value:g}"`（用于使用率展示文本）：去掉无意义尾零。
     *
     * 用 `BigDecimal.valueOf`（= `Double.toString` 的最短十进制表示）而不是 `BigDecimal(double)`：
     * 后者会展开二进制精确值，把 0.3 打成 0.29999999999999998889…，与 Web 摘要文本不一致。
     * 传入值来自 `ReportService.pythonRound(x, 1)`，量级与有效位数都在 6 位以内，与该格式一致。
     */
    internal fun formatG(value: Double): String =
        BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()
}

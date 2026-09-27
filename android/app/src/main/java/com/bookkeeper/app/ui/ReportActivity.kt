package com.bookkeeper.app.ui

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.bookkeeper.app.R
import com.bookkeeper.app.core.model.TxType
import com.bookkeeper.app.core.report.AlertResult
import com.bookkeeper.app.core.report.MonthlyReport
import com.bookkeeper.app.core.report.ReportService
import com.bookkeeper.app.core.budget.BudgetProgressItem
import com.bookkeeper.app.core.budget.BudgetService
import com.bookkeeper.app.core.money.MoneyText
import com.bookkeeper.app.data.db.LedgerDao
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
import java.time.LocalDate
import java.util.concurrent.Executors

/**
 * Stage 6.4 月报 + 异常提醒页：展示 ReportService 返回的数字（UI 零计算，仅分→元文本格式化）。
 * 默认最近已完成自然月；可输入 YYYY-MM 查看指定月；部分月明示"数据截至今日"。
 */
class ReportActivity : AppCompatActivity() {

    private val executor = Executors.newSingleThreadExecutor()
    private val runAsync: (Runnable) -> Unit = LedgerUiDependencies.asyncRunnerOverride ?: { executor.execute(it) }
    private lateinit var helper: LedgerDatabaseHelper
    private lateinit var dao: LedgerDao

    private lateinit var monthInput: EditText
    private lateinit var statusView: TextView
    private lateinit var totalsView: TextView
    private lateinit var comparisonView: TextView
    private lateinit var expenseCatsView: TextView
    private lateinit var incomeCatsView: TextView
    private lateinit var trendView: TextView
    private lateinit var alertsView: TextView
    private lateinit var budgetCard: View
    private lateinit var budgetUsage: TextView
    private lateinit var budgetPair: TextView
    private lateinit var budgetTrack: FrameLayout
    private lateinit var budgetFill: View
    private lateinit var pieView: PieChartView
    private lateinit var pieLegend: LinearLayout
    private lateinit var trendChart: TrendChartView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Stage 6.7 门禁：启用生物识别锁且未验证时，不进账本页面。
        if (LedgerLockGate.interceptIfLocked(this)) return
        setContentView(R.layout.activity_report)
        // 一级导航（F-012-1）：月报 ｜ 流水 ｜ 记 ｜ 预算 ｜ 我的。
        BottomNav.bind(this, BottomNav.Tab.REPORT)
        helper = LedgerDatabaseHelper(applicationContext)
        dao = LedgerDao(helper)

        monthInput = findViewById(R.id.report_month)
        statusView = findViewById(R.id.report_status)
        totalsView = findViewById(R.id.report_totals)
        comparisonView = findViewById(R.id.report_comparison)
        expenseCatsView = findViewById(R.id.report_expense_cats)
        incomeCatsView = findViewById(R.id.report_income_cats)
        trendView = findViewById(R.id.report_trend)
        alertsView = findViewById(R.id.report_alerts)
        budgetCard = findViewById(R.id.report_budget_card)
        budgetUsage = findViewById(R.id.report_budget_usage)
        budgetPair = findViewById(R.id.report_budget_pair)
        budgetTrack = findViewById(R.id.report_budget_track)
        budgetFill = findViewById(R.id.report_budget_fill)
        pieView = findViewById(R.id.report_pie)
        pieLegend = findViewById(R.id.report_pie_legend)
        trendChart = findViewById(R.id.report_trend_chart)

        findViewById<Button>(R.id.report_view).setOnClickListener { load() }
        load()
    }

    override fun onDestroy() {
        super.onDestroy()
        executor.shutdown()
        // 门禁拦截时 onCreate 提前返回，helper 可能未初始化。
        if (this::helper.isInitialized) helper.close()
    }

    private fun load() {
        val requested = monthInput.text.toString().trim().ifEmpty { null }
        val today = LedgerUiDependencies.todayOverride ?: LocalDate.now()
        statusView.text = getString(R.string.report_loading)
        runAsync {
            val result = runCatching {
                val transactions = dao.transactions()
                val catalog = dao.catalog()
                val report = ReportService.buildMonthlyReport(transactions, catalog, requested, today)
                val alerts = ReportService.alertMonthlyCategories(
                    transactions, catalog, report.month, today, 2.0,
                )
                Triple(
                    report,
                    alerts,
                    // P4：支出 / 预算使用进度条只读现有 BudgetService；未设置总预算时为 null（不推算）。
                    BudgetService.budgetProgress(dao, catalog, today).total,
                )
            }
            runOnUiThread {
                result.fold(
                    onSuccess = { (report, alerts, budgetTotal) -> render(report, alerts, budgetTotal) },
                    onFailure = { statusView.text = getString(R.string.report_error, it.message ?: "") },
                )
            }
        }
    }

    private fun render(report: MonthlyReport, alerts: AlertResult, budgetTotal: BudgetProgressItem?) {
        renderP4Visuals(report, budgetTotal)
        statusView.text = if (report.isPartial) {
            getString(R.string.report_partial, report.month, report.asOf.orEmpty())
        } else {
            getString(R.string.report_month_label, report.month)
        }
        totalsView.text = getString(
            R.string.report_totals, yuan(report.expenseTotalCents), yuan(report.incomeTotalCents),
        )
        comparisonView.text = buildString {
            appendLine(comparisonText(getString(R.string.ai_type_expense), report, expense = true))
            append(comparisonText(getString(R.string.ai_type_income), report, expense = false))
        }
        expenseCatsView.text = categoryText(getString(R.string.report_expense_cats),
            report.expenseByCategory.map { Triple(it.name, it.amountCents, it.sharePct) })
        incomeCatsView.text = categoryText(getString(R.string.report_income_cats),
            report.incomeByCategory.map { Triple(it.name, it.amountCents, it.sharePct) })
        trendView.text = buildString {
            appendLine(getString(R.string.report_trend))
            report.trend.forEach {
                appendLine("${it.month}  ${yuan(it.expenseCents)} ｜ ${yuan(it.incomeCents)}")
            }
        }
        alertsView.text = alertText(alerts)
    }

    private fun comparisonText(label: String, report: MonthlyReport, expense: Boolean): String {
        val comparison = report.comparison
        val side = if (expense) comparison.expense else comparison.income
        if (!comparison.applicable) {
            return getString(R.string.report_comparison_na, label, comparison.reason.orEmpty())
        }
        if (!side.comparable) {
            return getString(R.string.report_comparison_na, label, side.reason.orEmpty())
        }
        return getString(
            R.string.report_comparison, label, yuan(side.thisCents), yuan(side.lastCents),
            (side.pct ?: 0.0),
        )
    }

    private fun categoryText(
        title: String,
        items: List<Triple<String, Long, Double>>,
    ): String = buildString {
        appendLine(title)
        if (items.isEmpty()) {
            appendLine(getString(R.string.report_no_data))
        } else {
            items.forEach { (name, amount, share) ->
                appendLine("$name  ${yuan(amount)}  ${share}%")
            }
        }
    }

    private fun alertText(alerts: AlertResult): String = buildString {
        appendLine(getString(R.string.report_alerts, alerts.thresholdN))
        if (!alerts.evaluated) {
            appendLine(alerts.reason.orEmpty())
            return@buildString
        }
        if (alerts.alerts.isEmpty()) {
            appendLine(getString(R.string.report_no_alert))
        } else {
            alerts.alerts.forEach {
                appendLine(
                    getString(
                        R.string.report_alert_line, it.categoryName, yuan(it.monthTotalCents),
                        it.baselineAvg, it.ratio,
                    )
                )
            }
        }
        alerts.notes.forEach { appendLine("${it.categoryName}：${it.reason}") }
    }

    /**
     * P4 UI 2.0 视觉件（全部零依赖自绘 / 只读服务层数据）：
     * ① 支出 / 预算使用进度条（未设置总预算 → 整块隐藏，不推算；超支用 danger）；
     * ② 支出分类环形饼图 + 图例（`ReportService` 的 `expenseByCategory`）；
     * ③ 近 12 个月收支柱状趋势（`ReportService` 的 `trend`）。
     */
    private fun renderP4Visuals(report: MonthlyReport, budgetTotal: BudgetProgressItem?) {
        if (budgetTotal == null || budgetTotal.budgetCents <= 0) {
            budgetCard.visibility = View.GONE
        } else {
            budgetCard.visibility = View.VISIBLE
            val ratio = (report.expenseTotalCents.toDouble() / budgetTotal.budgetCents).coerceIn(0.0, 1.0)
            val over = report.expenseTotalCents > budgetTotal.budgetCents
            budgetUsage.text = getString(
                R.string.home_month_expense_usage_format,
                BudgetService.formatG(ratio * 100) + "%",
            )
            budgetUsage.setTextColor(color(if (over) R.color.danger else R.color.primary))
            budgetFill.setBackgroundResource(
                if (over) R.drawable.bg_progress_overflow else R.drawable.bg_progress_fill,
            )
            budgetPair.text = getString(
                R.string.home_month_expense_pair_format,
                yuan(report.expenseTotalCents),
                yuan(budgetTotal.budgetCents),
            )
            budgetTrack.post {
                budgetFill.layoutParams = (budgetFill.layoutParams as FrameLayout.LayoutParams).apply {
                    width = (budgetTrack.width * ratio).toInt().coerceAtLeast(0)
                }
                budgetFill.requestLayout()
            }
        }

        val tops = report.expenseByCategory.take(PIE_SLICES)
        pieView.setSlices(tops.map { it.sharePct.toFloat() to it.amountCents })
        pieLegend.removeAllViews()
        if (tops.isEmpty()) {
            pieLegend.addView(legendRow(getString(R.string.report_no_data), null, null))
        } else {
            tops.forEach { top ->
                pieLegend.addView(
                    legendRow(top.name, BudgetService.formatG(top.sharePct) + "%", yuan(top.amountCents)),
                )
            }
        }

        trendChart.setSeries(report.trend.map { it.expenseCents }, report.trend.map { it.incomeCents })
    }

    private fun legendRow(name: String, share: String?, amount: String?): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            setPadding(0, dp(2), 0, dp(2))
        }
        row.addView(TextView(this).apply {
            text = name
            textSize = 12f
            setTextColor(color(R.color.ink))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        if (share != null) {
            row.addView(TextView(this).apply {
                text = share
                textSize = 12f
                setTextColor(color(R.color.muted))
                setPadding(0, 0, dp(8), 0)
            })
        }
        if (amount != null) {
            row.addView(TextView(this).apply {
                text = amount
                textSize = 12f
                setTextColor(color(R.color.ink))
            })
        }
        return row
    }

    private fun color(resId: Int): Int = ContextCompat.getColor(this, resId)

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private companion object {
        /** 饼图与图例最多展示 5 个一级类目（其余归入既有文字明细）。 */
        const val PIE_SLICES = 5
    }

    /** 展示用金额（Amount Spec §13：整数不带 `.00`、千分位、`¥` 后无空格）。 */
    private fun yuan(cents: Long): String = MoneyText.yuan(cents)
}

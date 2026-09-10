package com.bookkeeper.app.ui

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.bookkeeper.app.R
import com.bookkeeper.app.core.model.TxType
import com.bookkeeper.app.core.report.AlertResult
import com.bookkeeper.app.core.report.MonthlyReport
import com.bookkeeper.app.core.report.ReportService
import com.bookkeeper.app.data.db.LedgerDao
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
import java.math.BigDecimal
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Stage 6.7 门禁：启用生物识别锁且未验证时，不进账本页面。
        if (LedgerLockGate.interceptIfLocked(this)) return
        setContentView(R.layout.activity_report)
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
                report to alerts
            }
            runOnUiThread {
                result.fold(
                    onSuccess = { (report, alerts) -> render(report, alerts) },
                    onFailure = { statusView.text = getString(R.string.report_error, it.message ?: "") },
                )
            }
        }
    }

    private fun render(report: MonthlyReport, alerts: AlertResult) {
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

    private fun yuan(cents: Long): String =
        "¥" + BigDecimal(cents).movePointLeft(2).stripTrailingZeros().toPlainString()
}

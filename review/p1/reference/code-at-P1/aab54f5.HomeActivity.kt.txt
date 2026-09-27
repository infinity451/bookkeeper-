package com.bookkeeper.app.ui

import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.bookkeeper.app.R
import com.bookkeeper.app.core.balance.BalanceService
import com.bookkeeper.app.core.budget.BudgetProgress
import com.bookkeeper.app.core.budget.BudgetService
import com.bookkeeper.app.core.category.CategoryCatalog
import com.bookkeeper.app.core.model.TransactionRecord
import com.bookkeeper.app.core.model.TxType
import com.bookkeeper.app.core.transaction.TransactionService
import com.bookkeeper.app.data.db.LedgerDao
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
import java.math.BigDecimal
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.LocalDate
import java.util.Locale
import java.util.concurrent.Executors

/**
 * 首页 V1（Material 3 / Android 原生风格）：
 * 品牌 + 月份 → 个人余额 → 本月预算 → 最近流水 → AI 账单小助手 → 底部导航。
 *
 * 展示纪律：所有数字来自确定性服务层（`BalanceService` / `BudgetService` / `TransactionService`），
 * 本页只做"分→元文本"格式化与进度条宽度，不做任何账务计算；AI 业务逻辑未改动（卡片仅作为入口）。
 */
class HomeActivity : AppCompatActivity() {

    private val executor = Executors.newSingleThreadExecutor()
    private val runAsync: (Runnable) -> Unit =
        LedgerUiDependencies.asyncRunnerOverride ?: { executor.execute(it) }
    private lateinit var helper: LedgerDatabaseHelper
    private lateinit var dao: LedgerDao

    private lateinit var monthLabel: TextView
    private lateinit var balanceView: TextView
    private lateinit var budgetSpentView: TextView
    private lateinit var budgetLeftView: TextView
    private lateinit var budgetFill: View
    private lateinit var budgetTrack: FrameLayout
    private lateinit var budgetLabelView: TextView
    private lateinit var budgetPctView: TextView
    private lateinit var recentRows: LinearLayout
    private lateinit var recentEmpty: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Stage 6.7 门禁：启用生物识别锁且未验证时，不进账本页面。
        if (LedgerLockGate.interceptIfLocked(this)) return
        setContentView(R.layout.activity_home)
        helper = LedgerDatabaseHelper(applicationContext)
        dao = LedgerDao(helper)

        monthLabel = findViewById(R.id.home_month_label)
        balanceView = findViewById(R.id.home_balance)
        budgetSpentView = findViewById(R.id.home_budget_spent)
        budgetLeftView = findViewById(R.id.home_budget_left)
        budgetFill = findViewById(R.id.home_budget_fill)
        budgetTrack = findViewById(R.id.home_budget_track)
        budgetLabelView = findViewById(R.id.home_budget_label)
        budgetPctView = findViewById(R.id.home_budget_pct)
        recentRows = findViewById(R.id.home_recent_rows)
        recentEmpty = findViewById(R.id.home_recent_empty)

        findViewById<View>(R.id.home_month).setOnClickListener { open(ReportActivity::class.java) }
        findViewById<View>(R.id.home_balance_card).setOnClickListener { adjustBalance() }
        findViewById<View>(R.id.home_balance_action).setOnClickListener { adjustBalance() }
        findViewById<View>(R.id.home_budget_card).setOnClickListener { open(BudgetActivity::class.java) }
        findViewById<View>(R.id.home_recent_all).setOnClickListener { open(LedgerListActivity::class.java) }
        findViewById<View>(R.id.home_ai_card).setOnClickListener { open(AiEntryActivity::class.java) }
        // 底部导航（0.1.1 决策 3）：月报 ｜ 流水 ｜【记】｜ 预算 ｜ 我的
        findViewById<View>(R.id.home_nav_report).setOnClickListener { open(ReportActivity::class.java) }
        findViewById<View>(R.id.home_nav_ledger).setOnClickListener { open(LedgerListActivity::class.java) }
        findViewById<View>(R.id.home_nav_record).setOnClickListener { open(AiEntryActivity::class.java) }
        findViewById<View>(R.id.home_nav_budget).setOnClickListener { open(BudgetActivity::class.java) }
        findViewById<View>(R.id.home_nav_profile).setOnClickListener { open(ProfileActivity::class.java) }

        refresh()
    }

    override fun onResume() {
        super.onResume()
        if (this::dao.isInitialized) refresh()
    }

    override fun onDestroy() {
        super.onDestroy()
        executor.shutdown()
        if (this::helper.isInitialized) helper.close()
    }

    private fun open(activity: Class<*>) {
        startActivity(Intent(this, activity))
    }

    private fun refresh() {
        val today = LedgerUiDependencies.todayOverride ?: LocalDate.now()
        runAsync {
            val result = runCatching {
                Triple(
                    BalanceService.currentCents(dao),
                    BudgetService.budgetProgress(dao, dao.catalog(), today),
                    TransactionService.listTransactions(dao, page = 1, pageSize = RECENT_COUNT).items,
                )
            }
            runOnUiThread {
                result.fold(
                    onSuccess = { (balance, progress, recent) ->
                        monthLabel.text = getString(R.string.home_month_format, today.monthValue)
                        renderBalance(balance)
                        renderBudget(progress)
                        renderRecent(recent, dao.catalog())
                    },
                    onFailure = { /* 首页只读展示：读取失败时保持上一次内容，不弹错误打扰 */ },
                )
            }
        }
    }

    private fun renderBalance(cents: Long?) {
        balanceView.text = if (cents == null) {
            getString(R.string.home_balance_unset)
        } else {
            "¥" + money(cents)
        }
    }

    /** 预算卡片：数字与使用率全部来自 `BudgetService`；未设置预算时不做任何推算。 */
    private fun renderBudget(progress: BudgetProgress) {
        val total = progress.total
        if (total == null) {
            budgetSpentView.text = "—"
            budgetLeftView.text = "—"
            budgetLabelView.text = getString(R.string.home_budget_unset)
            budgetPctView.text = ""
            setFillRatio(0.0)
            return
        }
        budgetSpentView.text = "¥" + money(total.spentCents)
        budgetLeftView.text = "¥" + money(total.remainingCents)
        budgetLabelView.text = getString(R.string.home_budget_label_format, "¥" + money(total.budgetCents))
        val usage = total.usagePct
        budgetPctView.text = when {
            total.over -> getString(R.string.home_budget_over)
            // 使用率文本与预算页同一口径（BudgetService 的确定性格式化），首页不另算。
            usage != null -> getString(R.string.home_budget_pct_format, BudgetService.formatG(usage))
            else -> ""
        }
        setFillRatio(((usage ?: 0.0) / 100.0).coerceIn(0.0, 1.0))
    }

    private fun setFillRatio(ratio: Double) {
        budgetTrack.post {
            val width = (budgetTrack.width * ratio).toInt()
            budgetFill.layoutParams = (budgetFill.layoutParams as FrameLayout.LayoutParams).apply {
                this.width = width.coerceAtLeast(0)
            }
            budgetFill.requestLayout()
        }
    }

    /** 最近流水（3～5 条）：按日期分组显示"今天/昨天/日期"，行内展示类目图标、标题、类目与金额。 */
    private fun renderRecent(items: List<TransactionRecord>, catalog: CategoryCatalog) {
        recentRows.removeAllViews()
        recentEmpty.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
        val today = LedgerUiDependencies.todayOverride ?: LocalDate.now()
        var lastHeader: String? = null
        for (transaction in items) {
            val header = dateLabel(transaction.txDate, today)
            if (header != lastHeader) {
                recentRows.addView(sectionHeader(header))
                lastHeader = header
            }
            recentRows.addView(recentRow(transaction, catalog))
        }
    }

    private fun dateLabel(date: LocalDate, today: LocalDate): String = when (date) {
        today -> getString(R.string.home_today)
        today.minusDays(1) -> getString(R.string.home_yesterday)
        else -> "%02d-%02d".format(date.monthValue, date.dayOfMonth)
    }

    private fun sectionHeader(label: String): TextView = TextView(this).apply {
        text = label
        textSize = 12f
        setTextColor(color(R.color.muted))
        setPadding(0, dp(12), 0, dp(4))
    }

    private fun recentRow(transaction: TransactionRecord, catalog: CategoryCatalog): View {
        val top = catalog.topOf(transaction.categoryId)
        val leaf = catalog.node(transaction.categoryId)
        val title = transaction.remark?.takeIf { it.isNotBlank() }
            ?: leaf?.name
            ?: getString(R.string.home_tx_unclassified)
        // 参考图的信息层级：标题行是备注/商户，副标题只放一级类目。
        val subtitle = top?.name ?: getString(R.string.home_tx_unclassified)
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, dp(8))
        }

        val icon = ImageView(this).apply {
            setBackgroundResource(R.drawable.bg_icon_circle)
            setImageResource(iconFor(top?.name, transaction.txType))
            setColorFilter(color(R.color.primary))
            val size = dp(38)
            setPadding(dp(8), dp(8), dp(8), dp(8))
            layoutParams = LinearLayout.LayoutParams(size, size)
        }
        row.addView(icon)

        val texts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                .apply { marginStart = dp(12) }
        }
        texts.addView(TextView(this).apply {
            text = title
            textSize = 15f
            setTextColor(color(R.color.ink))
            setTypeface(typeface, Typeface.BOLD)
        })
        texts.addView(TextView(this).apply {
            text = subtitle
            textSize = 12f
            setTextColor(color(R.color.muted))
        })
        row.addView(texts)

        val amount = TextView(this).apply {
            text = getString(
                if (transaction.txType == TxType.INCOME) R.string.home_amount_income
                else R.string.home_amount_expense,
                money(transaction.amountCents),
            )
            textSize = 15f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(color(if (transaction.txType == TxType.INCOME) R.color.primary else R.color.ink))
        }
        row.addView(amount)
        return row
    }

    private fun iconFor(topName: String?, type: TxType): Int = when {
        type == TxType.INCOME -> R.drawable.ic_cat_income
        topName == "餐饮" -> R.drawable.ic_cat_dining
        topName == "交通出行" -> R.drawable.ic_cat_transport
        topName == "购物消费" -> R.drawable.ic_cat_shopping
        topName == "居住缴费" -> R.drawable.ic_cat_home
        topName == "娱乐休闲" -> R.drawable.ic_cat_fun
        topName == "医疗健康" -> R.drawable.ic_cat_health
        topName == "学习工作" -> R.drawable.ic_cat_study
        topName == "人情往来" -> R.drawable.ic_cat_social
        else -> R.drawable.ic_cat_other
    }

    /** 调整余额（与 AI 记账页同一口径：解析复用冻结 AmountParser，允许 0 与负数）。 */
    private fun adjustBalance() {
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_TEXT or
                InputType.TYPE_NUMBER_FLAG_DECIMAL or InputType.TYPE_NUMBER_FLAG_SIGNED
            hint = getString(R.string.home_balance_hint)
            BalanceService.currentCents(dao)?.let {
                setText(BigDecimal(it).movePointLeft(2).toPlainString())
            }
        }
        android.app.AlertDialog.Builder(this)
            .setTitle(R.string.home_balance_title)
            .setMessage(R.string.home_balance_note)
            .setView(input)
            .setPositiveButton(R.string.manual_save) { _, _ -> applyBalanceInput(input.text.toString()) }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    /** 应用用户输入的余额（供对话框与单测调用）；解析失败不写入任何值。 */
    internal fun applyBalanceInput(text: String): Boolean {
        val cents = BalanceService.parseInput(text) ?: return false
        BalanceService.setManual(dao, cents)
        renderBalance(cents)
        return true
    }

    /**
     * 展示用金额（元，仅显示层；数值仍为服务层整数分）：
     * 千分位 + 整数金额不带小数、有分则保留两位（对齐参考图 ¥8,426.50 / ¥2,184）。
     */
    private fun money(cents: Long): String {
        val yuan = BigDecimal(cents).movePointLeft(2).setScale(2)
        val pattern = if (cents % 100L == 0L) "#,##0" else "#,##0.00"
        return DecimalFormat(pattern, DecimalFormatSymbols(Locale.US)).format(yuan)
    }

    private fun color(resId: Int): Int = androidx.core.content.ContextCompat.getColor(this, resId)

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private companion object {
        /** 首页只展示最近 5 笔（需求：3～5 条）。 */
        const val RECENT_COUNT = 5
    }
}

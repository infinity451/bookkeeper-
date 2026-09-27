package com.bookkeeper.app.ui

import android.app.AlertDialog
import android.content.Intent
import android.content.res.ColorStateList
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
import androidx.core.content.ContextCompat
import com.bookkeeper.app.R
import com.bookkeeper.app.core.balance.BalanceService
import com.bookkeeper.app.core.budget.BudgetProgress
import com.bookkeeper.app.core.budget.BudgetProgressItem
import com.bookkeeper.app.core.budget.BudgetService
import com.bookkeeper.app.core.category.CategoryCatalog
import com.bookkeeper.app.core.model.TransactionRecord
import com.bookkeeper.app.core.model.TxType
import com.bookkeeper.app.core.money.MoneyText
import com.bookkeeper.app.core.report.CategoryTotal
import com.bookkeeper.app.core.report.ReportService
import com.bookkeeper.app.core.transaction.TransactionService
import com.bookkeeper.app.data.db.LedgerDao
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
import com.bookkeeper.app.data.prefs.LocalPrefs
import java.time.LocalDate
import java.util.concurrent.Executors

/**
 * 首页 UI 2.0（Android 0.1.1 · P3）：顶部品牌 + 月份 → 4 个**可独立显隐**的模块
 * （当前余额 / 本月支出 / 预算 / 近期流水）→ 底部导航；4 个模块全部关闭时显示统一空态提示。
 *
 * 数据纪律（本页零业务计算，全部读既有服务层）：
 * - 当前余额 ← `BalanceService`（未设置时明说"未设置"，不推算）；
 * - 本月支出 ← `ReportService` 当月支出合计（v4.1③：独立于预算模块）；
 * - 预算 ← `BudgetService.budgetProgress`（本月预算 / 已用 / 剩余 / 使用率），**只读**；
 *   未设置总预算 → 空态（不与「本月支出」混合推算）；
 * - 近期流水 ← `TransactionService.listTransactions(5)`；
 * - 模块显隐 ← `LocalPrefs`（「我的 → 设置 → 首页显示内容」）：只影响渲染，不改动任何数据、查询与计算。
 *
 * 本轮移除原「AI 账单小助手」卡片（决策 20）；AI 记账统一由底部中央「记」进入。
 */
class HomeActivity : AppCompatActivity() {

    private val executor = Executors.newSingleThreadExecutor()
    private val runAsync: (Runnable) -> Unit =
        LedgerUiDependencies.asyncRunnerOverride ?: { executor.execute(it) }
    private lateinit var helper: LedgerDatabaseHelper
    private lateinit var dao: LedgerDao

    private lateinit var monthLabel: TextView
    private lateinit var balanceBlock: View
    private lateinit var balanceView: TextView
    private lateinit var monthExpenseBlock: View
    private lateinit var monthExpenseView: TextView
    private lateinit var expensePie: PieChartView
    private lateinit var expensePieTotal: TextView
    private lateinit var expenseLegend: LinearLayout
    private lateinit var budgetBlock: View
    private lateinit var budgetSpentView: TextView
    private lateinit var budgetLeftView: TextView
    private lateinit var budgetFill: View
    private lateinit var budgetTrack: FrameLayout
    private lateinit var budgetLabelView: TextView
    private lateinit var budgetPctView: TextView
    private lateinit var budgetCategoriesView: LinearLayout
    private lateinit var recentBlock: View
    private lateinit var recentRows: LinearLayout
    private lateinit var recentEmpty: TextView
    private lateinit var allOffView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Stage 6.7 门禁：启用生物识别锁且未验证时，不进账本页面。
        if (LedgerLockGate.interceptIfLocked(this)) return
        setContentView(R.layout.activity_home)
        helper = LedgerDatabaseHelper(applicationContext)
        dao = LedgerDao(helper)

        monthLabel = findViewById(R.id.home_month_label)
        balanceBlock = findViewById(R.id.home_block_balance)
        balanceView = findViewById(R.id.home_balance)
        monthExpenseBlock = findViewById(R.id.home_block_month_expense)
        monthExpenseView = findViewById(R.id.home_month_expense)
        expensePie = findViewById(R.id.home_expense_pie)
        expensePieTotal = findViewById(R.id.home_expense_pie_total)
        expenseLegend = findViewById(R.id.home_expense_legend)
        budgetBlock = findViewById(R.id.home_block_budget)
        budgetSpentView = findViewById(R.id.home_budget_spent)
        budgetLeftView = findViewById(R.id.home_budget_left)
        budgetFill = findViewById(R.id.home_budget_fill)
        budgetTrack = findViewById(R.id.home_budget_track)
        budgetLabelView = findViewById(R.id.home_budget_label)
        budgetPctView = findViewById(R.id.home_budget_pct)
        budgetCategoriesView = findViewById(R.id.home_budget_categories)
        recentBlock = findViewById(R.id.home_block_recent)
        recentRows = findViewById(R.id.home_recent_rows)
        recentEmpty = findViewById(R.id.home_recent_empty)
        allOffView = findViewById(R.id.home_all_off)

        findViewById<View>(R.id.home_month).setOnClickListener { open(ReportActivity::class.java) }
        balanceBlock.setOnClickListener { adjustBalance() }
        findViewById<View>(R.id.home_balance_action).setOnClickListener { adjustBalance() }
        budgetBlock.setOnClickListener { open(BudgetActivity::class.java) }
        findViewById<View>(R.id.home_recent_all).setOnClickListener { open(LedgerListActivity::class.java) }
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
        // 从「首页显示内容」设置返回后立即生效（无需重启）；余额/支出/预算/流水同步刷新。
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

    /** 首页「本月支出」块的只读快照：当月支出合计 + 一级类目明细（最多 5 项，占比降序）。 */
    private data class MonthExpenseSnapshot(
        val totalCents: Long,
        val categories: List<CategoryTotal>,
    )

    /** 按本机偏好应用 4 个模块的显隐；4 个全部关闭时只显示统一空态提示。 */
    private fun applyModuleVisibility() {
        balanceBlock.visibility = moduleVisibility(LocalPrefs.MODULE_BALANCE)
        monthExpenseBlock.visibility = moduleVisibility(LocalPrefs.MODULE_MONTH_EXPENSE)
        budgetBlock.visibility = moduleVisibility(LocalPrefs.MODULE_BUDGET_PROGRESS)
        recentBlock.visibility = moduleVisibility(LocalPrefs.MODULE_RECENT)
        allOffView.visibility =
            if (LocalPrefs.visibleModuleCount(this) == 0) View.VISIBLE else View.GONE
    }

    private fun moduleVisibility(module: String): Int =
        if (LocalPrefs.homeModuleVisible(this, module)) View.VISIBLE else View.GONE

    private fun refresh() {
        applyModuleVisibility()
        val today = LedgerUiDependencies.todayOverride ?: LocalDate.now()
        monthLabel.text = getString(R.string.home_month_format, today.monthValue)
        renderBalance(BalanceService.currentCents(dao))
        // 预算模块：只读现有 BudgetService（未设置总预算 → 空态；分类预算明细一并取出）。
        val progress = BudgetService.budgetProgress(dao, dao.catalog(), today)
        renderBudget(progress)
        runAsync {
            val result = runCatching {
                val catalog = dao.catalog()
                // 「本月支出」= **当月**（部分月，统计上界 = today）的支出合计。
                // 注意：月报的 month=null 语义是"最近已完成月"，因此这里必须显式传当月 key。
                val currentMonth = ReportService.monthKey(today.year, today.monthValue)
                val report = ReportService.buildMonthlyReport(dao.transactions(), catalog, currentMonth, today)
                Triple(
                    MonthExpenseSnapshot(
                        report.expenseTotalCents,
                        report.expenseByCategory.take(PIE_SLICES),
                    ),
                    TransactionService.listTransactions(dao, page = 1, pageSize = RECENT_COUNT).items,
                    catalog,
                )
            }
            runOnUiThread {
                result.fold(
                    onSuccess = { (monthExpense, recent, catalog) ->
                        renderMonthExpense(monthExpense)
                        renderRecent(recent, catalog)
                    },
                    // 首页只读展示：读取失败时保持上一次内容，不弹错误打扰。
                    onFailure = { },
                )
            }
        }
    }

    private fun renderBalance(cents: Long?) {
        balanceView.text = if (cents == null) {
            getString(R.string.home_balance_unset)
        } else {
            MoneyText.yuan(cents)
        }
    }

    /**
     * 本月支出模块（P4）：合计金额 + 「本月累计（1 日至今）」+ 分类环图 + 最多 5 行图例。
     *
     * 数据全部来自 `ReportService` 的当月报告（`expenseTotalCents` / `expenseByCategory`）；
     * 本模块**不含任何预算语义**（预算进度在「本月预算」模块与预算页表达），不做任何推算。
     */
    private fun renderMonthExpense(expense: MonthExpenseSnapshot) {
        val total = MoneyText.yuan(expense.totalCents)
        monthExpenseView.text = total
        expensePieTotal.text = total
        expensePie.contentDescription = getString(R.string.home_expense_pie_desc)
        // 环图与图例必须同色：按占比降序依次取类目色（浅色 / 深色同源 token）。
        val palette = CATEGORY_PALETTE.map { color(it) }.toIntArray()
        expensePie.setSlices(
            expense.categories.map { it.sharePct.toFloat() to it.amountCents },
            palette,
        )
        expenseLegend.removeAllViews()
        expense.categories.forEachIndexed { index, top ->
            expenseLegend.addView(
                legendRow(
                    colorRes = CATEGORY_PALETTE[index % CATEGORY_PALETTE.size],
                    name = top.name,
                    pct = BudgetService.formatG(top.sharePct),
                    amount = MoneyText.yuan(top.amountCents),
                ),
            )
        }
    }

    /** 图例行：类目色圆点 + `餐饮 34%` + 右对齐金额。 */
    private fun legendRow(colorRes: Int, name: String, pct: String, amount: String): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(4), 0, dp(4))
        }
        row.addView(
            View(this).apply {
                background = ContextCompat.getDrawable(context, R.drawable.bg_dot)
                backgroundTintList = ColorStateList.valueOf(color(colorRes))
                layoutParams = LinearLayout.LayoutParams(dp(9), dp(9))
            },
        )
        row.addView(
            TextView(this).apply {
                text = getString(R.string.home_expense_legend_format, name, pct)
                textSize = 11f
                setTextColor(color(R.color.ink))
                setPadding(dp(8), 0, dp(6), 0)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            },
        )
        row.addView(
            TextView(this).apply {
                text = amount
                textSize = 11f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(color(R.color.ink))
            },
        )
        return row
    }

    /**
     * 预算模块：本月预算 / 已用 / 剩余 / 使用率 + 进度条 + 分类预算明细；
     * 数字与使用率全部来自 `BudgetService`（进度条宽度由使用率换算），未设置总预算时进入空态、不做任何推算。
     */
    private fun renderBudget(progress: BudgetProgress) {
        val total = progress.total
        if (total == null) {
            budgetSpentView.text = "—"
            budgetLeftView.text = "—"
            budgetLabelView.text = getString(R.string.home_budget_unset)
            budgetPctView.text = ""
            setFillRatio(0.0)
        } else {
            budgetSpentView.text = MoneyText.yuan(total.spentCents)
            budgetLeftView.text = MoneyText.yuan(total.remainingCents)
            budgetLabelView.text =
                getString(R.string.home_budget_label_format, MoneyText.yuan(total.budgetCents))
            val usage = total.usagePct
            val pctText =
                usage?.let { getString(R.string.home_budget_pct_format, BudgetService.formatG(it)) }
            budgetPctView.text = when {
                total.over && pctText != null -> getString(R.string.home_budget_over) + " · " + pctText
                total.over -> getString(R.string.home_budget_over)
                pctText != null -> pctText
                else -> ""
            }
            setFillRatio(((usage ?: 0.0) / 100.0).coerceIn(0.0, 1.0))
        }
        renderBudgetCategories(progress.categories)
    }

    /** 分类预算明细（最多 3 行）：只在用户设置了分类预算时显示；无数据整块隐藏，不占位。 */
    private fun renderBudgetCategories(categories: List<BudgetProgressItem>) {
        budgetCategoriesView.removeAllViews()
        val shown = categories.take(CATEGORY_ROWS)
        budgetCategoriesView.visibility = if (shown.isEmpty()) View.GONE else View.VISIBLE
        if (shown.isEmpty()) return
        budgetCategoriesView.addView(TextView(this).apply {
            text = getString(R.string.home_budget_categories_title)
            // 0.1.2 设计基线：卡内小标题 10sp，取 on_primary_container
            textSize = 10f
            setTextColor(color(R.color.on_primary_container))
            setPadding(0, dp(10), 0, dp(2))
        })
        for (item in shown) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(0, dp(4), 0, dp(2))
            }
            val line = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            line.addView(TextView(this).apply {
                text = item.categoryName ?: getString(R.string.home_tx_unclassified)
                // 0.1.2 设计基线：分类预算行 名称 11sp / 金额 10sp（卡内前景色）
                textSize = 11f
                setTextColor(color(R.color.on_primary_container))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            line.addView(TextView(this).apply {
                text = getString(
                    R.string.home_month_expense_pair_format,
                    MoneyText.yuan(item.spentCents),
                    MoneyText.yuan(item.budgetCents),
                )
                textSize = 10f
                setTextColor(
                    color(if (item.over) R.color.danger else R.color.on_primary_container),
                )
            })
            row.addView(line)
            val track = FrameLayout(this)
            track.layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(5),
            ).apply { topMargin = dp(4) }
            track.addView(View(this).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT,
                )
                setBackgroundResource(R.drawable.bg_progress_track)
            })
            val fill = View(this)
            fill.layoutParams = FrameLayout.LayoutParams(dp(0), FrameLayout.LayoutParams.MATCH_PARENT)
            fill.setBackgroundResource(
                if (item.over) R.drawable.bg_progress_overflow else R.drawable.bg_progress_fill,
            )
            track.addView(fill)
            row.addView(track)
            budgetCategoriesView.addView(row)
            setFill(track, fill, ((item.usagePct ?: 0.0) / 100.0).coerceIn(0.0, 1.0))
        }
    }

    private fun setFillRatio(ratio: Double) {
        setFill(budgetTrack, budgetFill, ratio)
    }

    private fun setFill(track: FrameLayout, fill: View, ratio: Double) {
        track.post {
            val width = (track.width * ratio).toInt()
            fill.layoutParams = (fill.layoutParams as FrameLayout.LayoutParams).apply {
                this.width = width.coerceAtLeast(0)
            }
            fill.requestLayout()
        }
    }

    /** 近期流水（3～5 条）：按日期分组显示"今天/昨天/日期"，行内展示类目图标、标题、类目与金额。 */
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
        // 0.1.2 设计基线：日期分组标题 10sp muted
        textSize = 10f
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

        // 0.1.2 设计基线：行首色块按类目着色（餐饮绿 / 交通蓝 / 购物红 / 娱乐紫 / 收入琥珀）
        val visuals = CategoryVisuals.forRow(top?.name, transaction.txType == TxType.INCOME)
        val icon = ImageView(this).apply {
            background = ContextCompat.getDrawable(context, R.drawable.bg_icon_circle)
            backgroundTintList = ColorStateList.valueOf(color(visuals.tileRes))
            setImageResource(iconFor(top?.name, transaction.txType))
            setColorFilter(color(visuals.iconRes))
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
            // 0.1.2 设计基线：行标题 13sp bold / 副标题 11sp muted
            textSize = 13f
            setTextColor(color(R.color.ink))
            setTypeface(typeface, Typeface.BOLD)
        })
        texts.addView(TextView(this).apply {
            text = subtitle
            textSize = 11f
            setTextColor(color(R.color.muted))
        })
        row.addView(texts)

        val amount = TextView(this).apply {
            text = getString(
                if (transaction.txType == TxType.INCOME) R.string.home_amount_income
                else R.string.home_amount_expense,
                MoneyText.number(transaction.amountCents),
            )
            textSize = 13f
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

    /** 调整余额（与「我的」页同一口径：解析复用冻结 AmountParser，允许 0 与负数）。 */
    private fun adjustBalance() {
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_TEXT or
                InputType.TYPE_NUMBER_FLAG_DECIMAL or InputType.TYPE_NUMBER_FLAG_SIGNED
            hint = getString(R.string.home_balance_hint)
            BalanceService.currentCents(dao)?.let {
                setText(MoneyText.input(it))
            }
        }
        AlertDialog.Builder(this)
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

    private fun color(resId: Int): Int = ContextCompat.getColor(this, resId)

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private companion object {
        /** 首页只展示最近 5 笔（需求：3～5 条）。 */
        const val RECENT_COUNT = 5

        /** 首页分类预算明细最多展示 3 行（无数据显示时不占位）。 */
        const val CATEGORY_ROWS = 3

        /** 环图与图例最多展示 5 个一级类目（与月报 `PIE_SLICES` 同口径）。 */
        const val PIE_SLICES = 5

        /** 支出分类环图 / 图例配色（P4 设计口径；浅色与深色同源）。 */
        val CATEGORY_PALETTE = intArrayOf(
            R.color.cat_food,
            R.color.cat_transport,
            R.color.cat_shopping,
            R.color.cat_daily,
            R.color.cat_other,
        )
    }
}

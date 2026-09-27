package com.bookkeeper.app.ui

import android.os.Bundle
import android.content.res.ColorStateList
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.bookkeeper.app.R
import com.bookkeeper.app.core.ai.GatewayConfig
import com.bookkeeper.app.core.ai.HttpGatewayClient
import com.bookkeeper.app.core.budget.AdviceClient
import com.bookkeeper.app.core.budget.BudgetProgress
import com.bookkeeper.app.core.budget.BudgetProgressItem
import com.bookkeeper.app.core.budget.BudgetScope
import com.bookkeeper.app.core.budget.BudgetService
import com.bookkeeper.app.core.budget.GatewayAdviceClient
import com.bookkeeper.app.core.model.CategoryNode
import com.bookkeeper.app.core.model.TxType
import com.bookkeeper.app.core.money.AmountParser
import com.bookkeeper.app.core.money.MoneyText
import com.bookkeeper.app.data.db.LedgerDao
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
import java.time.LocalDate
import java.util.concurrent.Executors

/**
 * Stage 6.5 预算 + 建议页。
 *
 * 数字全部来自 [BudgetService]（UI 零计算，只做分→元文本格式化）：
 * 总/分类预算设置、当月进度（已支出/剩余/使用率/超支）、悬空预算标记；
 * 建议按钮按用户显式点击触发，走既有 Gateway（只发聚合摘要、只回文字、不改账务）。
 */
class BudgetActivity : AppCompatActivity() {

    private val executor = Executors.newSingleThreadExecutor()
    private val runAsync: (Runnable) -> Unit =
        LedgerUiDependencies.asyncRunnerOverride ?: { executor.execute(it) }
    private lateinit var helper: LedgerDatabaseHelper
    private lateinit var dao: LedgerDao
    private lateinit var expenseTops: List<CategoryNode>

    /** 预算建议通道：按构建期模式选择（模式 A 走 Gateway，模式 B 直连用户 Key）；见 `AiProviders`。 */
    private lateinit var adviceClient: AdviceClient

    private lateinit var statusView: TextView
    private lateinit var monthView: TextView
    private lateinit var totalInput: EditText
    private lateinit var categoryInput: EditText
    private lateinit var categorySpinner: Spinner
    private lateinit var progressView: TextView
    private lateinit var categoriesView: LinearLayout
    private lateinit var orphansView: TextView
    private lateinit var adviceView: TextView
    private lateinit var adviceButton: Button
    private lateinit var heroSpentView: TextView
    private lateinit var heroLeftView: TextView
    private lateinit var heroOverView: TextView
    private lateinit var heroTrack: LinearLayout
    private lateinit var heroFill: View
    private lateinit var heroRest: View
    private lateinit var kpiUsedView: TextView
    private lateinit var kpiUsageView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Stage 6.7 门禁：启用生物识别锁且未验证时，不进账本页面。
        if (LedgerLockGate.interceptIfLocked(this)) return
        setContentView(R.layout.activity_budget)
        helper = LedgerDatabaseHelper(applicationContext)
        dao = LedgerDao(helper)
        adviceClient = AiProviders.adviceClient(applicationContext)
        expenseTops = dao.catalog().tops.filter { it.kind.wire == TxType.EXPENSE.wire }

        statusView = findViewById(R.id.budget_status)
        monthView = findViewById(R.id.budget_month)
        totalInput = findViewById(R.id.budget_total_input)
        categoryInput = findViewById(R.id.budget_category_input)
        categorySpinner = findViewById(R.id.budget_category)
        progressView = findViewById(R.id.budget_progress)
        categoriesView = findViewById(R.id.budget_categories)
        orphansView = findViewById(R.id.budget_orphans)
        adviceView = findViewById(R.id.budget_advice_text)
        adviceButton = findViewById(R.id.budget_advice_button)
        heroSpentView = findViewById(R.id.budget_hero_spent)
        heroLeftView = findViewById(R.id.budget_hero_left)
        heroOverView = findViewById(R.id.budget_hero_over)
        heroTrack = findViewById(R.id.budget_hero_track)
        heroFill = findViewById(R.id.budget_hero_fill)
        heroRest = findViewById(R.id.budget_hero_rest)
        kpiUsedView = findViewById(R.id.budget_kpi_used_value)
        kpiUsageView = findViewById(R.id.budget_kpi_usage_value)

        categorySpinner.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            expenseTops.map { it.name },
        )
        findViewById<Button>(R.id.budget_save_total).setOnClickListener { saveTotal() }
        findViewById<Button>(R.id.budget_save_category).setOnClickListener { saveCategory() }
        adviceButton.setOnClickListener { requestAdvice() }
        // 一级导航（月报 ｜ 流水 ｜ 记 ｜ 预算 ｜ 我的）：与首页同一口径 + 底部安全区避让。
        BottomNav.bind(this, BottomNav.Tab.BUDGET)
        refresh()
    }

    override fun onDestroy() {
        super.onDestroy()
        executor.shutdown()
        // 门禁拦截时 onCreate 提前返回，helper 可能未初始化。
        if (this::helper.isInitialized) helper.close()
    }

    private fun saveTotal() {
        val cents = parseAmount(totalInput) ?: return
        runAsync {
            val result = runCatching {
                BudgetService.setBudget(dao, dao.catalog(), BudgetScope.TOTAL, cents, null)
            }
            runOnUiThread {
                result.fold(
                    onSuccess = {
                        statusView.text = getString(R.string.budget_saved)
                        totalInput.setText("")
                        refresh()
                    },
                    onFailure = { statusView.text = it.message ?: getString(R.string.manual_error_save) },
                )
            }
        }
    }

    private fun saveCategory() {
        val top = expenseTops.getOrNull(categorySpinner.selectedItemPosition) ?: return
        val cents = parseAmount(categoryInput) ?: return
        runAsync {
            val result = runCatching {
                BudgetService.setBudget(dao, dao.catalog(), BudgetScope.CATEGORY, cents, top.id)
            }
            runOnUiThread {
                result.fold(
                    onSuccess = {
                        statusView.text = getString(R.string.budget_saved)
                        categoryInput.setText("")
                        refresh()
                    },
                    onFailure = { statusView.text = it.message ?: getString(R.string.manual_error_save) },
                )
            }
        }
    }

    /** 金额输入统一走冻结的确定性解析器（最多两位小数、必须 > 0，不静默舍入）。 */
    private fun parseAmount(input: EditText): Long? = runCatching {
        AmountParser.parse(input.text.toString())
    }.getOrElse {
        statusView.text = it.message
        null
    }

    private fun refresh() {
        statusView.text = getString(R.string.budget_loading)
        val today = LedgerUiDependencies.todayOverride ?: LocalDate.now()
        runAsync {
            val result = runCatching {
                BudgetService.budgetProgress(dao, dao.catalog(), today)
            }
            runOnUiThread {
                result.fold(
                    onSuccess = {
                        render(it)
                        statusView.text = ""
                    },
                    onFailure = { statusView.text = it.message ?: getString(R.string.manual_error_save) },
                )
            }
        }
    }

    private fun render(progress: BudgetProgress) {
        // P4：页头只保留月份 chip（形如 `2026年9月`），数据同样来自 BudgetService。
        val monthParts = progress.month.split("-")
        monthView.text = if (monthParts.size >= 2) {
            getString(
                R.string.budget_month_chip_format,
                monthParts[0].toIntOrNull() ?: 0,
                monthParts[1].toIntOrNull() ?: 0,
            )
        } else {
            progress.month
        }
        val total = progress.total
        // P4 UI 2.0：顶部卡只做「分 → 元文本」展示，数字与超支判定全部来自 BudgetService。
        if (total == null) {
            heroSpentView.text = getString(R.string.home_budget_unset)
            kpiUsedView.text = "—"
            heroLeftView.text = "—"
            kpiUsageView.text = ""
            heroOverView.visibility = View.GONE
            setHeroRatio(0.0, over = false)
            heroTrack.visibility = View.INVISIBLE
            progressView.text = getString(R.string.budget_no_total)
        } else {
            // 大数字 = 本月预算额度；已用 / 剩余 / 使用率走三列 KPI（与设计稿一致）。
            heroSpentView.text = MoneyText.yuan(total.budgetCents)
            kpiUsedView.text = MoneyText.yuan(total.spentCents)
            heroLeftView.text = MoneyText.yuan(total.remainingCents)
            kpiUsageView.text = usage(total.usagePct)
            heroOverView.visibility = if (total.over) View.VISIBLE else View.GONE
            setHeroRatio((total.usagePct ?: 0.0) / 100.0, over = total.over)
            heroTrack.visibility = View.VISIBLE
            // 汇总句在 P4 中由三列 KPI 取代：仅在超支时保留明确提示，其余留空（不重复信息）。
            progressView.text = if (total.over) getString(R.string.budget_over_suffix) else ""
        }

        renderCategories(progress.categories)

        orphansView.text = progress.orphans.joinToString("\n") {
            getString(R.string.budget_orphan_line, MoneyText.yuan(it.budgetCents))
        }
    }

    /** 英雄卡进度条：按服务层使用率设置占比（超支时封顶 100% 并改用危险色）。 */
    private fun setHeroRatio(rawRatio: Double, over: Boolean) {
        val ratio = rawRatio.coerceIn(0.0, 1.0).toFloat()
        (heroFill.layoutParams as LinearLayout.LayoutParams).apply { weight = ratio }
        (heroRest.layoutParams as LinearLayout.LayoutParams).apply { weight = 1f - ratio }
        heroFill.setBackgroundResource(
            if (over) R.drawable.bg_progress_overflow else R.drawable.bg_progress_fill,
        )
        heroFill.requestLayout()
    }

    /**
     * 专项预算：每行一张卡片 = 类目色块 + 图标 + 类目名 + `已用 / 额度` + 环形进度 + 横向进度条。
     *
     * 只渲染**已设置预算**的类别（未设置类别不占位）；无数据时沿用既有空态文案。
     * 数字口径仍与 [R.string.budget_category_line] 一致（UI 零计算，只做分 → 元文本）。
     */
    private fun renderCategories(items: List<BudgetProgressItem>) {
        categoriesView.removeAllViews()
        if (items.isEmpty()) {
            categoriesView.addView(
                TextView(this).apply {
                    text = getString(R.string.budget_no_categories)
                    setTextColor(ContextCompat.getColor(context, R.color.muted))
                    textSize = 13f
                    setPadding(0, dp(6), 0, dp(6))
                },
            )
            return
        }
        items.forEach { item -> categoriesView.addView(categoryRow(item)) }
    }

    private fun categoryRow(item: BudgetProgressItem): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = ContextCompat.getDrawable(context, R.drawable.bg_card)
            setPadding(dp(14), dp(14), dp(14), dp(14))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(8) }
        }
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        // 类目色块 + 图标（P4：餐饮 绿、游戏 紫，其余取中性 surface_variant）
        val tile = dp(40)
        head.addView(
            FrameLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(tile, tile)
                background = ContextCompat.getDrawable(context, R.drawable.bg_tile)
                backgroundTintList = ColorStateList.valueOf(color(tileColorRes(item.categoryName)))
                addView(
                    ImageView(this@BudgetActivity).apply {
                        setImageResource(iconFor(item.categoryName))
                        setColorFilter(color(R.color.primary))
                        val pad = dp(10)
                        setPadding(pad, pad, pad, pad)
                        layoutParams = FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.MATCH_PARENT,
                            FrameLayout.LayoutParams.MATCH_PARENT,
                        )
                    },
                )
            },
        )
        val texts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                .apply { marginStart = dp(12) }
        }
        texts.addView(
            TextView(this).apply {
                text = item.categoryName.orEmpty()
                setTextColor(ContextCompat.getColor(context, R.color.ink))
                textSize = 13f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
            },
        )
        texts.addView(
            TextView(this).apply {
                text = getString(
                    R.string.budget_special_amounts,
                    MoneyText.yuan(item.spentCents),
                    MoneyText.yuan(item.budgetCents),
                )
                setTextColor(ContextCompat.getColor(context, R.color.muted))
                textSize = 11f
                setPadding(0, dp(2), 0, 0)
            },
        )
        head.addView(texts)
        // 环形进度（40dp，自绘 PieChartView）+ 中心百分比
        val ringSize = dp(40)
        head.addView(
            FrameLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(ringSize, ringSize)
                addView(
                    PieChartView(this@BudgetActivity).apply {
                        contentDescription = getString(R.string.budget_ring_desc)
                        setSlices(
                            listOf((item.usagePct ?: 0.0).coerceIn(0.0, 100.0).toFloat() to item.spentCents),
                        )
                        layoutParams = FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.MATCH_PARENT,
                            FrameLayout.LayoutParams.MATCH_PARENT,
                        )
                    },
                )
                addView(
                    TextView(this@BudgetActivity).apply {
                        text = getString(
                            R.string.home_budget_pct_format,
                            // 环中心显示真实使用率（超支时不截断，如 120%）；只有弧长封顶 100%。
                            BudgetService.formatG(item.usagePct ?: 0.0),
                        )
                        textSize = 9f
                        gravity = Gravity.CENTER
                        setTextColor(color(R.color.ink))
                        setTypeface(typeface, android.graphics.Typeface.BOLD)
                        layoutParams = FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.MATCH_PARENT,
                            FrameLayout.LayoutParams.MATCH_PARENT,
                        )
                    },
                )
            },
        )
        row.addView(head)
        // 横向进度条（轨道 + 填充；超支用危险色，封顶 100%）
        val track = FrameLayout(this)
        track.layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(8),
        ).apply { topMargin = dp(10) }
        track.addView(
            View(this).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT,
                )
                setBackgroundResource(R.drawable.bg_progress_track)
            },
        )
        val fill = View(this)
        fill.layoutParams = FrameLayout.LayoutParams(dp(0), FrameLayout.LayoutParams.MATCH_PARENT)
        fill.setBackgroundResource(
            if (item.over) R.drawable.bg_progress_overflow else R.drawable.bg_progress_fill,
        )
        track.addView(fill)
        row.addView(track)
        setFill(track, fill, ((item.usagePct ?: 0.0) / 100.0).coerceIn(0.0, 1.0))
        if (item.over) {
            row.addView(
                TextView(this).apply {
                    text = getString(R.string.budget_over_suffix)
                    setTextColor(ContextCompat.getColor(context, R.color.danger))
                    textSize = 11f
                    setTypeface(typeface, android.graphics.Typeface.BOLD)
                    setPadding(0, dp(6), 0, 0)
                },
            )
        }
        return row
    }

    private fun requestAdvice() {
        adviceButton.isEnabled = false
        adviceView.text = getString(R.string.budget_advice_loading)
        val today = LedgerUiDependencies.todayOverride ?: LocalDate.now()
        runAsync {
            val result = runCatching {
                BudgetService.budgetAdvice(dao, dao.catalog(), today, adviceClient)
            }
            runOnUiThread {
                adviceButton.isEnabled = true
                result.fold(
                    onSuccess = { advice ->
                        adviceView.text = when (advice.status) {
                            "ok" -> getString(R.string.budget_advice_heading) + "\n" +
                                advice.advice.orEmpty()
                            "empty" -> getString(R.string.budget_advice_empty)
                            else -> getString(
                                R.string.budget_advice_error, advice.error ?: advice.errorCode.orEmpty(),
                            )
                        }
                    },
                    onFailure = {
                        adviceView.text =
                            getString(R.string.budget_advice_error, it.message ?: "")
                    },
                )
            }
        }
    }

    /** 进度条填充宽度（FrameLayout 方案：按容器实宽 × 占比，布局完成后设置）。 */
    private fun setFill(track: FrameLayout, fill: View, ratio: Double) {
        track.post {
            val width = (track.width * ratio).toInt()
            fill.layoutParams = (fill.layoutParams as FrameLayout.LayoutParams).apply {
                this.width = width.coerceAtLeast(0)
            }
            fill.requestLayout()
        }
    }

    /** 专项预算行首色块：餐饮 = 绿、游戏（娱乐休闲）= 紫，其余取中性底（P4 设计口径）。 */
    private fun tileColorRes(categoryName: String?): Int = when (categoryName) {
        "餐饮" -> R.color.tile_green
        "娱乐休闲" -> R.color.tile_purple
        else -> R.color.surface_variant
    }

    /** 与首页 / 流水同一套类目图标口径（仅展示用，不参与任何计算）。 */
    private fun iconFor(categoryName: String?): Int = when (categoryName) {
        "餐饮" -> R.drawable.ic_cat_dining
        "交通出行" -> R.drawable.ic_cat_transport
        "购物消费" -> R.drawable.ic_cat_shopping
        "居住缴费" -> R.drawable.ic_cat_home
        "娱乐休闲" -> R.drawable.ic_cat_fun
        "医疗健康" -> R.drawable.ic_cat_health
        "学习工作" -> R.drawable.ic_cat_study
        "人情往来" -> R.drawable.ic_cat_social
        else -> R.drawable.ic_cat_other
    }

    /** 分 → 元文本（Amount Spec；数值仍为服务层整数分）。 */
    private fun yuan(cents: Long): String = MoneyText.yuan(cents)

    private fun usage(pct: Double?): String =
        if (pct == null) getString(R.string.budget_usage_na)
        else getString(R.string.home_budget_pct_format, BudgetService.formatG(pct))

    private fun color(resId: Int): Int = ContextCompat.getColor(this, resId)

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}

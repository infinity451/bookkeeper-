package com.bookkeeper.app.ui

import android.content.Context
import android.view.View
import android.widget.TextView
import com.bookkeeper.app.R
import com.bookkeeper.app.core.balance.BalanceService
import com.bookkeeper.app.core.budget.BudgetScope
import com.bookkeeper.app.core.budget.BudgetService
import com.bookkeeper.app.core.model.PayMethod
import com.bookkeeper.app.core.model.TxType
import com.bookkeeper.app.core.report.ReportService
import com.bookkeeper.app.core.security.LedgerLock
import com.bookkeeper.app.data.db.LedgerDao
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
import com.bookkeeper.app.data.prefs.LocalPrefs
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * 首页 UI 2.0（0.1.1 · P3）验收：
 * 4 个模块（当前余额 / 本月支出 / 预算 / 近期流水）的显隐、口径与空态；AI 卡片移除。
 *
 * 口径纪律：本月支出只来自 `ReportService`；预算只来自 `BudgetService`；两者互不推算。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HomeP3Test {

    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val today: LocalDate = LocalDate.of(2026, 9, 17)

    /** 4 个可显隐模块：本机偏好 key ↔ 首页区块 id（顺序与「首页显示内容」一致）。 */
    private val modules = listOf(
        LocalPrefs.MODULE_BALANCE to R.id.home_block_balance,
        LocalPrefs.MODULE_MONTH_EXPENSE to R.id.home_block_month_expense,
        LocalPrefs.MODULE_BUDGET_PROGRESS to R.id.home_block_budget,
        LocalPrefs.MODULE_RECENT to R.id.home_block_recent,
    )

    @Before
    fun setUp() {
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
        LocalPrefs.clear(context)
        LedgerUiDependencies.asyncRunnerOverride = { it.run() }
        LedgerUiDependencies.todayOverride = today
        LedgerLock.setEnabled(context, false)
        LedgerLock.markUnlocked()
    }

    @After
    fun tearDown() {
        LocalPrefs.clear(context)
        LedgerUiDependencies.asyncRunnerOverride = null
        LedgerUiDependencies.todayOverride = null
        LedgerLock.setEnabled(context, false)
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
    }

    private fun launch() = Robolectric.buildActivity(HomeActivity::class.java).setup()

    private fun withDao(block: (LedgerDao) -> Unit) {
        val helper = LedgerDatabaseHelper(context)
        val dao = LedgerDao(helper)
        block(dao)
        helper.close()
    }

    private fun seedExpense(amountCents: Long, remark: String = "午饭") = withDao { dao ->
        dao.insertTransaction(
            TxType.EXPENSE, amountCents, dao.catalog().leafByPath("餐饮·三餐")!!.id,
            today, remark, PayMethod.WECHAT,
        )
    }

    private fun setTotalBudget(amountCents: Long) = withDao { dao ->
        BudgetService.setBudget(dao, dao.catalog(), BudgetScope.TOTAL, amountCents)
    }

    private fun text(activity: HomeActivity, id: Int): String =
        activity.findViewById<TextView>(id).text.toString()

    private fun visibility(activity: HomeActivity, id: Int): Int =
        activity.findViewById<View>(id).visibility

    // ---------------- 显隐 ----------------

    @Test
    fun fourModulesAreVisibleByDefaultAndEmptyStateIsHidden() {
        val controller = launch()
        val activity = controller.get()
        for ((module, blockId) in modules) {
            assertEquals("默认必须显示：$module", View.VISIBLE, visibility(activity, blockId))
        }
        assertEquals(View.GONE, visibility(activity, R.id.home_all_off))
        controller.pause().stop().destroy()
    }

    @Test
    fun eachModuleCanBeHiddenIndependently() {
        for ((module, blockId) in modules) {
            LocalPrefs.setHomeModuleVisible(context, module, false)
            val controller = launch()
            val activity = controller.get()

            assertEquals("关闭 $module 后该模块应隐藏", View.GONE, visibility(activity, blockId))
            for ((other, otherId) in modules) {
                if (other != module) {
                    assertEquals(
                        "关闭 $module 不应影响 $other",
                        View.VISIBLE,
                        visibility(activity, otherId),
                    )
                }
            }
            assertEquals("仅关闭 1 个模块时不显示全关空态", View.GONE, visibility(activity, R.id.home_all_off))
            controller.pause().stop().destroy()

            LocalPrefs.setHomeModuleVisible(context, module, true)
        }
    }

    @Test
    fun allModulesOffShowUnifiedEmptyState() {
        LocalPrefs.HOME_MODULES.forEach { LocalPrefs.setHomeModuleVisible(context, it, false) }
        val controller = launch()
        val activity = controller.get()

        for ((module, blockId) in modules) {
            assertEquals("全部关闭后 $module 应隐藏", View.GONE, visibility(activity, blockId))
        }
        assertEquals(View.VISIBLE, visibility(activity, R.id.home_all_off))
        val hint = text(activity, R.id.home_all_off)
        assertTrue("空态应指引回设置：$hint", hint.contains("首页显示内容"))
        assertTrue("空态应指引「我的」入口：$hint", hint.contains("我的"))
        // 底部导航仍在，用户不会被困住。
        assertEquals(View.VISIBLE, visibility(activity, R.id.home_nav_record))
        controller.pause().stop().destroy()
    }

    @Test
    fun togglingModulesDoesNotChangeLedgerDataOrNumbers() {
        seedExpense(123_400L)
        setTotalBudget(300_000L)

        val before = numbersFingerprint()
        LocalPrefs.HOME_MODULES.forEach { LocalPrefs.setHomeModuleVisible(context, it, false) }
        val controller = launch()
        controller.get()
        controller.pause().stop().destroy()
        LocalPrefs.HOME_MODULES.forEach { LocalPrefs.setHomeModuleVisible(context, it, true) }

        assertEquals("显隐不得改动账本数据与计算", before, numbersFingerprint())
    }

    /** 账本 + 三个业务口径的指纹（显隐前后必须完全一致）。 */
    private fun numbersFingerprint(): String = withFingerprint { dao ->
        val rows = dao.transactions()
        val report = ReportService.buildMonthlyReport(rows, dao.catalog(), currentMonth(), today)
        val budget = BudgetService.budgetProgress(dao, dao.catalog(), today).total
        listOf(
            rows.size.toString(),
            rows.joinToString(",") { "${it.amountCents}:${it.txDate}:${it.payMethod.wire}" },
            BalanceService.currentCents(dao).toString(),
            report.expenseTotalCents.toString(),
            budget?.let { "${it.budgetCents}:${it.spentCents}:${it.remainingCents}:${it.over}" } ?: "no-budget",
        ).joinToString("|")
    }

    private fun <T> withFingerprint(block: (LedgerDao) -> T): T {
        val helper = LedgerDatabaseHelper(context)
        val dao = LedgerDao(helper)
        val value = block(dao)
        helper.close()
        return value
    }

    /** 当月 key（首页「本月支出」口径：当月部分月，统计上界 = today）。 */
    private fun currentMonth(): String = ReportService.monthKey(today.year, today.monthValue)

    // ---------------- 本月支出（ReportService，独立口径） ----------------

    @Test
    fun monthExpenseComesFromReportServiceAndStaysWhenNoBudgetIsSet() {
        seedExpense(123_400L)

        val expectedCents = withFingerprint { dao ->
            ReportService.buildMonthlyReport(
                dao.transactions(), dao.catalog(), currentMonth(), today,
            ).expenseTotalCents
        }
        assertEquals(123_400L, expectedCents)

        val controller = launch()
        val activity = controller.get()
        assertEquals("本月支出应取 ReportService 当月支出合计", "¥1,234", text(activity, R.id.home_month_expense))
        // 未设置预算：预算模块进入空态，但**不影响**本月支出模块的显示。
        assertEquals("未设置预算", text(activity, R.id.home_budget_label))
        assertEquals("—", text(activity, R.id.home_budget_spent))
        assertEquals("—", text(activity, R.id.home_budget_left))
        assertEquals("", text(activity, R.id.home_budget_pct))
        controller.pause().stop().destroy()
    }

    // ---------------- 预算模块（只读 BudgetService） ----------------

    @Test
    fun budgetModuleShowsBudgetUsedLeftAndUsageFromBudgetService() {
        seedExpense(120_000L)
        setTotalBudget(300_000L)

        val expected = withFingerprint { dao ->
            BudgetService.budgetProgress(dao, dao.catalog(), today).total!!
        }

        val controller = launch()
        val activity = controller.get()
        assertEquals("本月预算", "预算 ¥3,000", text(activity, R.id.home_budget_label))
        assertEquals("已用应与 BudgetService 一致", "¥" + yuan(expected.spentCents), text(activity, R.id.home_budget_spent))
        assertEquals("剩余应与 BudgetService 一致", "¥" + yuan(expected.remainingCents), text(activity, R.id.home_budget_left))
        assertEquals(
            "使用率应与 BudgetService 一致",
            BudgetService.formatG(expected.usagePct!!) + "%",
            text(activity, R.id.home_budget_pct),
        )
        assertFalse("未超支时不得显示超支", text(activity, R.id.home_budget_pct).contains("超支"))
        controller.pause().stop().destroy()
    }

    @Test
    fun budgetOverStateIsExplicitAndStillFromBudgetService() {
        seedExpense(150_000L)
        setTotalBudget(100_000L)

        val expected = withFingerprint { dao ->
            BudgetService.budgetProgress(dao, dao.catalog(), today).total!!
        }
        assertTrue("前置：应处于超预算状态", expected.over)

        val controller = launch()
        val activity = controller.get()
        // Amount Spec §13：负值统一写成 `- ¥520`（不写 `¥-520`）。
        assertEquals(
            "剩余应为负（不截断）",
            "- ¥" + yuan(kotlin.math.abs(expected.remainingCents)),
            text(activity, R.id.home_budget_left),
        )
        assertTrue(
            "超预算应明确提示：${text(activity, R.id.home_budget_pct)}",
            text(activity, R.id.home_budget_pct).contains("超支"),
        )
        controller.pause().stop().destroy()
    }

    // ---------------- AI 卡片移除（决策 20） ----------------

    @Test
    fun homeHasNoAiAssistantCard() {
        val controller = launch()
        val activity = controller.get()
        val texts = collectTexts(activity.findViewById(android.R.id.content))
        assertFalse("首页不应再出现 AI 账单小助手卡片：$texts", texts.any { it.contains("AI 账单小助手") })
        controller.pause().stop().destroy()
    }

    private fun collectTexts(root: View): List<String> {
        val out = mutableListOf<String>()
        fun walk(view: View) {
            if (view is TextView) out.add(view.text.toString())
            if (view is android.view.ViewGroup) {
                for (index in 0 until view.childCount) walk(view.getChildAt(index))
            }
        }
        walk(root)
        return out
    }

    /** 与首页展示层同一格式（千分位、整数不带小数）。 */
    private fun yuan(cents: Long): String {
        val text = java.math.BigDecimal(cents).movePointLeft(2)
            .let { if (cents % 100L == 0L) it.setScale(0) else it }
        return java.text.DecimalFormat(
            if (cents % 100L == 0L) "#,##0" else "#,##0.00",
            java.text.DecimalFormatSymbols(java.util.Locale.US),
        ).format(text)
    }
}

package com.bookkeeper.app.ui

import android.content.Context
import android.graphics.drawable.ColorDrawable
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.bookkeeper.app.R
import com.bookkeeper.app.core.balance.BalanceService
import com.bookkeeper.app.core.budget.BudgetScope
import com.bookkeeper.app.core.budget.BudgetService
import com.bookkeeper.app.core.category.CategoryCatalog
import com.bookkeeper.app.core.classify.BuiltinRuleRepository
import com.bookkeeper.app.core.model.CategoryKind
import com.bookkeeper.app.core.model.PayMethod
import com.bookkeeper.app.core.model.TxType
import com.bookkeeper.app.core.transaction.TransactionService
import com.bookkeeper.app.data.db.LedgerDao
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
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
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * 首页 V1（Material 3 / Android 原生风格）：信息结构、服务层取数、底部导航与深色可读性。
 *
 * 纪律：本测试只断言"首页展示的是服务层给出的数字"，不重算任何账务口径；
 * 期望值一律由 `BalanceService` / `BudgetService` 现场给出，UI 侧只做显示格式化。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HomeV1Test {

    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val today: LocalDate = LocalDate.of(2026, 9, 12)

    @Before
    fun setUp() {
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
        LedgerUiDependencies.asyncRunnerOverride = { it.run() }
        LedgerUiDependencies.todayOverride = today
    }

    @After
    fun tearDown() {
        LedgerUiDependencies.asyncRunnerOverride = null
        LedgerUiDependencies.todayOverride = null
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
    }

    private fun launch() = Robolectric.buildActivity(HomeActivity::class.java).setup()

    private fun textOf(activity: HomeActivity, id: Int): String =
        activity.findViewById<TextView>(id).text.toString()

    /** 递归收集页面上所有可见 TextView 文本（用于"入口是否出现"这类结构断言）。 */
    private fun allTexts(root: View): List<String> {
        val out = mutableListOf<String>()
        fun walk(view: View) {
            if (view is TextView) {
                val value = view.text?.toString().orEmpty()
                if (value.isNotBlank()) out.add(value)
            }
            if (view is ViewGroup) for (i in 0 until view.childCount) walk(view.getChildAt(i))
        }
        walk(root)
        return out
    }

    private fun contentRoot(activity: HomeActivity): View =
        (activity.findViewById<View>(android.R.id.content) as ViewGroup).getChildAt(0)

    private fun dao(): LedgerDao = LedgerDao(LedgerDatabaseHelper(context))

    private fun catalog(): CategoryCatalog = dao().catalog()

    private fun seedExpense(remark: String, amountCents: Long, leaf: String = "外卖") {
        val helper = LedgerDatabaseHelper(context)
        val ledger = LedgerDao(helper)
        val tree = ledger.catalog()
        val target = tree.leafByName("餐饮", leaf)!!
        TransactionService.createTransaction(
            ledger, tree, BuiltinRuleRepository.load(context.assets), emptyList(),
            amountCents = amountCents, txType = TxType.EXPENSE, txDate = today,
            remark = remark, classificationMethod = "manual",
            categoryId = target.id, fallbackCategoryId = target.id,
            payMethod = PayMethod.WECHAT,
        )
        helper.close()
    }

    private fun seedIncome(remark: String, amountCents: Long) {
        val helper = LedgerDatabaseHelper(context)
        val ledger = LedgerDao(helper)
        val tree = ledger.catalog()
        val top = tree.tops.first { it.kind == CategoryKind.INCOME }
        val leaf = tree.leavesOf(top.id).first()
        TransactionService.createTransaction(
            ledger, tree, BuiltinRuleRepository.load(context.assets), emptyList(),
            amountCents = amountCents, txType = TxType.INCOME, txDate = today,
            remark = remark, classificationMethod = "manual",
            categoryId = leaf.id, fallbackCategoryId = leaf.id,
            payMethod = PayMethod.OTHER,
        )
        helper.close()
    }

    @Test
    fun emptyLedgerShowsExplicitUnsetStates() {
        val controller = launch()
        val activity = controller.get()

        assertEquals("顶部月份应来自当前月", "9月", textOf(activity, R.id.home_month_label))
        assertTrue(
            "未设置余额时必须明说未设置：${textOf(activity, R.id.home_balance)}",
            textOf(activity, R.id.home_balance).contains("未设置"),
        )
        assertEquals("未设置预算", textOf(activity, R.id.home_budget_label))
        assertEquals("—", textOf(activity, R.id.home_budget_spent))
        assertEquals("—", textOf(activity, R.id.home_budget_left))
        assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.home_recent_empty).visibility)
        assertEquals(
            "无流水时不应渲染任何流水行",
            0,
            activity.findViewById<ViewGroup>(R.id.home_recent_rows).childCount,
        )

        controller.pause().stop().destroy()
    }

    @Test
    fun balanceBudgetAndRecentComeFromServiceLayer() {
        val ledger = dao()
        val tree = ledger.catalog()
        BudgetService.setBudget(ledger, tree, BudgetScope.TOTAL, 300_000L)
        seedExpense("午饭", 10_000L)
        seedIncome("工资", 5_000_000L)
        // 余额在交易之后设置为 8426.50：首页展示的必须就是服务层当前值（联动口径由余额测试覆盖）。
        BalanceService.setManual(ledger, 842_650L)

        val controller = launch()
        val activity = controller.get()

        // 期望值全部取自服务层，UI 只是显示（含千分位/去尾零的展示格式）。
        val balance = BalanceService.currentCents(dao())
        assertEquals(842_650L, balance)
        assertEquals("¥8,426.50", textOf(activity, R.id.home_balance))

        val total = BudgetService.budgetProgress(dao(), catalog(), today).total!!
        assertEquals(10_000L, total.spentCents)
        assertEquals("¥100", textOf(activity, R.id.home_budget_spent))
        assertEquals("¥2,900", textOf(activity, R.id.home_budget_left))
        assertEquals("预算 ¥3,000", textOf(activity, R.id.home_budget_label))
        assertEquals(BudgetService.formatG(total.usagePct!!) + "%", textOf(activity, R.id.home_budget_pct))
        assertFalse("未超支时不得显示超支", textOf(activity, R.id.home_budget_pct).contains("超支"))

        val rows = allTexts(activity.findViewById(R.id.home_recent_rows))
        assertTrue("最近流水应显示备注/商户：$rows", rows.contains("午饭"))
        assertTrue("最近流水应显示备注/商户：$rows", rows.contains("工资"))
        assertTrue("最近流水应显示一级类目：$rows", rows.contains("餐饮"))
        // Amount Spec §13：符号与 ¥ 之间保留一个空格（`- ¥100` / `+ ¥50,000`）。
        assertTrue("支出应带减号：$rows", rows.contains("- ¥100"))
        assertTrue("收入应带加号：$rows", rows.contains("+ ¥50,000"))
        assertTrue("有流水时不显示空态文案", activity.findViewById<View>(R.id.home_recent_empty).visibility == View.GONE)

        controller.pause().stop().destroy()
    }

    @Test
    fun recentListShowsAtMostFiveRowsAndGroupsByDate() {
        for (index in 1..6) seedExpense("午餐$index", 1_000L * index)
        val controller = launch()
        val activity = controller.get()

        val rows = activity.findViewById<ViewGroup>(R.id.home_recent_rows)
        // 5 笔流水 + 1 个"今天"分组标题
        assertEquals(6, rows.childCount)
        assertTrue(allTexts(activity.findViewById(R.id.home_recent_rows)).contains("今天"))

        controller.pause().stop().destroy()
    }

    @Test
    fun bottomNavigationHasFiveFixedEntriesAndJumps() {
        val controller = launch()
        val activity = controller.get()
        val expected = listOf(
            R.id.home_nav_report to ReportActivity::class.java,
            R.id.home_nav_ledger to LedgerListActivity::class.java,
            R.id.home_nav_record to AiEntryActivity::class.java,
            R.id.home_nav_budget to BudgetActivity::class.java,
            R.id.home_nav_profile to ProfileActivity::class.java,
        )
        for ((id, target) in expected) {
            activity.findViewById<View>(id).performClick()
            assertEquals(
                "底部导航点击应进入对应页面：$id",
                target.name,
                shadowOf(activity).nextStartedActivity?.component?.className,
            )
        }

        val labels = allNavLabels(activity).map { it.text.toString() }
        // 0.1.1 决策 3 / 4：第 5 项由「导入账单」改为「我的」，导入不再出现在底部导航。
        assertEquals(listOf("月报", "流水", "记", "预算", "我的"), labels)
        assertFalse("底部导航不应再出现「导入账单」：$labels", labels.any { it == "导入账单" })
        controller.pause().stop().destroy()
    }

    @Test
    fun homeHasNoAiCardAndNoSeparateAskEntry() {
        seedExpense("午饭", 1_000L)
        val controller = launch()
        val activity = controller.get()

        val texts = allTexts(contentRoot(activity))
        assertFalse("首页不应再出现独立的「查账」入口：$texts", texts.any { it.contains("查账") })
        // 0.1.1 决策 20 / P3：首页移除「AI 账单小助手」卡片，AI 记账只从底部中央「记」进入。
        assertFalse("首页不应再出现 AI 账单小助手卡片：$texts", texts.any { it.contains("AI 账单小助手") })

        activity.findViewById<View>(R.id.home_recent_all).performClick()
        assertEquals(
            "「查看全部」应进入流水（流水即查账）",
            LedgerListActivity::class.java.name,
            shadowOf(activity).nextStartedActivity?.component?.className,
        )
        controller.pause().stop().destroy()
    }

    @Test
    fun adjustBalanceFromHomeWritesThroughServiceAndRefreshes() {
        val controller = launch()
        val activity = controller.get()

        assertTrue(activity.applyBalanceInput("8426.50"))
        assertEquals("¥8,426.50", textOf(activity, R.id.home_balance))
        assertEquals(842_650L, BalanceService.currentCents(dao()))

        assertFalse("超过两位小数的输入不得写入", activity.applyBalanceInput("1.234"))
        assertEquals("非法输入后余额不得变化", "¥8,426.50", textOf(activity, R.id.home_balance))
        assertEquals(842_650L, BalanceService.currentCents(dao()))

        controller.pause().stop().destroy()
    }

    @Test
    @Config(qualifiers = "night")
    fun nightModeHomeStaysReadable() {
        val nightBackground = 0xFF121417.toInt()
        val nightInk = 0xFFE8EAED.toInt()
        val nightMuted = 0xFFA6ADB4.toInt()
        val nightPrimary = 0xFF8FD6AE.toInt()
        val nightBudgetText = 0xFFCFEBD9.toInt()
        // 0.1.2 UI 基线：余额英雄卡改为 **soft 渐变卡**（Penpot 0.1.2），卡内正文取 `on_hero`（深色侧 #E8F5EE）。
        // 测试目标不变：深色下英雄卡内文字必须用卡内前景 token，保证可读。
        val nightOnHero = 0xFFE8F5EE.toInt()
        assertEquals(nightBackground, ContextCompat.getColor(context, R.color.home_background))
        assertEquals(nightBudgetText, ContextCompat.getColor(context, R.color.on_primary_container))

        val controller = launch()
        val activity = controller.get()
        assertEquals("深色：页面背景", nightBackground, (contentRoot(activity).background as ColorDrawable).color)
        assertEquals(
            "深色：主色卡内余额数字",
            nightOnHero,
            activity.findViewById<TextView>(R.id.home_balance).currentTextColor,
        )
        assertEquals(
            "深色：品牌标语",
            nightMuted,
            activity.findViewById<TextView>(R.id.home_tagline).currentTextColor,
        )
        assertEquals(
            "深色：月份 chip 文字",
            nightInk,
            activity.findViewById<TextView>(R.id.home_month_label).currentTextColor,
        )
        assertEquals(
            "深色：调整余额入口（主色卡内胶囊按钮）",
            nightPrimary,
            activity.findViewById<TextView>(R.id.home_balance_action).currentTextColor,
        )
        assertEquals(
            "深色：预算模块数字",
            nightBudgetText,
            activity.findViewById<TextView>(R.id.home_budget_left).currentTextColor,
        )
        assertEquals(
            "深色：底部导航标签",
            nightMuted,
            allNavLabels(activity).first().currentTextColor,
        )
        controller.pause().stop().destroy()
    }

    private fun allNavLabels(activity: HomeActivity): List<TextView> = listOf(
        R.id.home_nav_report, R.id.home_nav_ledger, R.id.home_nav_record,
        R.id.home_nav_budget, R.id.home_nav_profile,
    ).map { activity.findViewById<ViewGroup>(it).getChildAt(1) as TextView }
}

package com.bookkeeper.app.ui

import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.view.View
import android.view.ViewGroup
import com.bookkeeper.app.R
import com.bookkeeper.app.budget.BudgetTestSupport
import com.bookkeeper.app.core.budget.AdviceClient
import com.bookkeeper.app.core.budget.AdviceOutcome
import com.bookkeeper.app.core.budget.BudgetScope
import com.bookkeeper.app.data.db.LedgerDao
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * 6.5 预算 UI 冒烟：页面只展示 BudgetService 的数字（UI 零计算）；
 * 金额输入经冻结解析器落库为整数分；建议按钮走注入通道，发送的摘要不含账本明细。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BudgetUiTest {

    @Before
    fun setUp() {
        val context = RuntimeEnvironment.getApplication()
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
        LedgerUiDependencies.asyncRunnerOverride = { it.run() }
        LedgerUiDependencies.todayOverride = BudgetTestSupport.today()
        LedgerUiDependencies.budgetAdviceClientOverride = null
    }

    @After
    fun tearDown() {
        LedgerUiDependencies.asyncRunnerOverride = null
        LedgerUiDependencies.todayOverride = null
        LedgerUiDependencies.budgetAdviceClientOverride = null
        RuntimeEnvironment.getApplication().deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
    }

    private fun caseIn(arrayName: String, id: String): JSONObject {
        val cases = BudgetTestSupport.golden().getJSONArray(arrayName)
        for (index in 0 until cases.length()) {
            val case = cases.getJSONObject(index)
            if (case.getString("id") == id) return case
        }
        error("金标缺少用例: $arrayName/$id")
    }

    /** 用金标里的事务 + 预算铺好本地库（与跨端一致性用例同一份数据）。 */
    private fun seed(case: JSONObject) {
        val helper = LedgerDatabaseHelper(RuntimeEnvironment.getApplication())
        val dao = LedgerDao(helper)
        val catalog = dao.catalog()
        BudgetTestSupport.seedTransactions(dao, catalog, case.getJSONArray("transactions"))
        BudgetTestSupport.seedBudgets(
            dao, catalog, case.getJSONArray("budgets"), case.getJSONArray("orphans"),
        )
        helper.close()
    }

    /**
     * P4：`budget_categories` 由单个 TextView 变为「逐行卡片容器」，因此这里按子树汇总文本。
     * 断言内容与语义逐字未改（仍是同一批服务层数字 / 文案）。
     */
    private fun text(activity: BudgetActivity, id: Int): String =
        flatten(activity.findViewById<View>(id))

    private fun flatten(view: View): String = when (view) {
        is TextView -> view.text.toString()
        is ViewGroup -> (0 until view.childCount).joinToString("\n") { flatten(view.getChildAt(it)) }
        else -> ""
    }

    @Test
    fun budgetPageShowsServiceNumbers() {
        seed(caseIn("progress_cases", "total_only"))
        val controller = Robolectric.buildActivity(BudgetActivity::class.java).setup()
        val activity = controller.get()

        val month = text(activity, R.id.budget_month)
        // P4（0.1.2 整改）：页头改为月份 chip（`2026年9月`），旧的「月份：…（数据截至 …）」行被三列 KPI 取代。
        assertTrue("月份应来自服务层: $month", month.contains("2026年9月"))
        assertTrue(
            "预算额度应来自服务层",
            text(activity, R.id.budget_hero_spent).contains("¥1,000"),
        )
        assertTrue(
            "已用应来自服务层",
            text(activity, R.id.budget_kpi_used_value).contains("¥10"),
        )
        assertTrue(
            "剩余应来自服务层",
            text(activity, R.id.budget_hero_left).contains("¥990"),
        )
        assertTrue(
            "使用率应来自服务层",
            text(activity, R.id.budget_kpi_usage_value).contains("1%"),
        )
        assertEquals(
            "未超支不应出现超支标记",
            android.view.View.GONE,
            activity.findViewById<TextView>(R.id.budget_hero_over).visibility,
        )
        assertTrue(
            "未设置分类预算应明示",
            text(activity, R.id.budget_categories).contains("未设置分类预算"),
        )
        controller.pause().stop().destroy()
    }

    @Test
    fun budgetPageMarksOverBudgetButNotExactUsage() {
        seed(caseIn("progress_cases", "category_exactly_used"))
        var controller = Robolectric.buildActivity(BudgetActivity::class.java).setup()
        var categories = text(controller.get(), R.id.budget_categories)
        assertTrue("恰好用满应展示 100%: $categories", categories.contains("餐饮") && categories.contains("100%"))
        assertTrue("恰好用满不算超支: $categories", !categories.contains("已超支"))
        controller.pause().stop().destroy()

        RuntimeEnvironment.getApplication().deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
        seed(caseIn("progress_cases", "category_taxi_over"))
        controller = Robolectric.buildActivity(BudgetActivity::class.java).setup()
        categories = text(controller.get(), R.id.budget_categories)
        assertTrue("超支应展示使用率: $categories", categories.contains("交通出行") && categories.contains("120%"))
        assertTrue("超支应明确标记: $categories", categories.contains("已超支"))
        controller.pause().stop().destroy()
    }

    @Test
    fun budgetPageShowsOrphanBudgetAsDeleted() {
        seed(caseIn("progress_cases", "orphan_not_calculated"))
        val controller = Robolectric.buildActivity(BudgetActivity::class.java).setup()
        val orphans = text(controller.get(), R.id.budget_orphans)
        assertTrue("悬空预算应标记类目已删除: $orphans", orphans.contains("类目已删除"))
        // Amount Spec：整数不带 .00（¥3）。
        assertTrue("悬空预算应展示金额: $orphans", orphans.contains("¥3（"))
        val categories = text(controller.get(), R.id.budget_categories)
        assertTrue("悬空预算不参与分类计算: $categories", !categories.contains("¥3"))
        controller.pause().stop().destroy()
    }

    @Test
    fun totalBudgetSavedThroughUiIsStoredAsCents() {
        val controller = Robolectric.buildActivity(BudgetActivity::class.java).setup()
        val activity = controller.get()
        activity.findViewById<EditText>(R.id.budget_total_input).setText("1234.56")
        activity.findViewById<Button>(R.id.budget_save_total).performClick()

        val helper = LedgerDatabaseHelper(RuntimeEnvironment.getApplication())
        val rows = LedgerDao(helper).budgets()
        helper.close()
        assertEquals(1, rows.size)
        assertEquals(123456, rows.single().amountCents)
        assertEquals(BudgetScope.TOTAL, rows.single().scopeType)
        // P4：预算额度落在顶部卡大数字上（Amount Spec：千分位 + 非整数保留两位）。
        assertTrue("保存后应展示新预算", text(activity, R.id.budget_hero_spent).contains("¥1,234.56"))
        controller.pause().stop().destroy()
    }

    @Test
    fun categoryBudgetSavedThroughUiUsesSelectedTopCategory() {
        val controller = Robolectric.buildActivity(BudgetActivity::class.java).setup()
        val activity = controller.get()
        activity.findViewById<EditText>(R.id.budget_category_input).setText("500")
        activity.findViewById<Button>(R.id.budget_save_category).performClick()

        val helper = LedgerDatabaseHelper(RuntimeEnvironment.getApplication())
        val dao = LedgerDao(helper)
        val rows = dao.budgets()
        val catalog = dao.catalog()
        helper.close()
        assertEquals(1, rows.size)
        assertEquals(50000, rows.single().amountCents)
        assertEquals(BudgetScope.CATEGORY, rows.single().scopeType)
        assertEquals(catalog.tops.first { it.kind.wire == "expense" }.id, rows.single().categoryId)
        controller.pause().stop().destroy()
    }

    @Test
    fun invalidAmountIsRejectedWithoutWriting() {
        val controller = Robolectric.buildActivity(BudgetActivity::class.java).setup()
        val activity = controller.get()
        activity.findViewById<EditText>(R.id.budget_total_input).setText("1.234")
        activity.findViewById<Button>(R.id.budget_save_total).performClick()

        val helper = LedgerDatabaseHelper(RuntimeEnvironment.getApplication())
        val rows = LedgerDao(helper).budgets()
        helper.close()
        assertEquals(0, rows.size)
        assertTrue(
            "应提示金额格式错误（超两位小数不走静默舍入）",
            text(activity, R.id.budget_status).contains("两位小数"),
        )
        controller.pause().stop().destroy()
    }

    @Test
    fun adviceButtonUsesGatewayChannelAndShowsText() {
        seed(caseIn("advice_cases", "sensitive_details_excluded"))
        val client = RecordingClient(AdviceOutcome.Ok("建议：本月餐饮接近预算，可减少外卖。"))
        LedgerUiDependencies.budgetAdviceClientOverride = client

        val controller = Robolectric.buildActivity(BudgetActivity::class.java).setup()
        val activity = controller.get()
        activity.findViewById<Button>(R.id.budget_advice_button).performClick()

        val shown = text(activity, R.id.budget_advice_text)
        assertTrue("应展示 LLM 建议文本: $shown", shown.contains("建议：本月餐饮接近预算"))
        assertEquals(1, client.calls)
        val sent = client.lastSummaryText ?: error("未发送摘要")
        assertTrue("应发送聚合摘要: $sent", sent.contains("【当月预算摘要】"))
        for (detail in listOf("美团外卖订单号", "2026090112345678", "楼下早餐摊")) {
            assertTrue("摘要不应含账本明细 $detail", !sent.contains(detail))
        }
        controller.pause().stop().destroy()
    }

    @Test
    fun adviceFailureIsShownAndDoesNotChangeData() {
        val case = caseIn("advice_cases", "ok_total_only")
        seed(case)
        LedgerUiDependencies.budgetAdviceClientOverride =
            RecordingClient(AdviceOutcome.Failure("unavailable", "打桩错误"))

        val controller = Robolectric.buildActivity(BudgetActivity::class.java).setup()
        val activity = controller.get()
        activity.findViewById<Button>(R.id.budget_advice_button).performClick()

        val shown = text(activity, R.id.budget_advice_text)
        assertTrue("应明确报错: $shown", shown.contains("建议不可用") && shown.contains("打桩错误"))
        val helper = LedgerDatabaseHelper(RuntimeEnvironment.getApplication())
        val dao = LedgerDao(helper)
        assertEquals("建议失败不应改预算", 1, dao.budgets().size)
        assertEquals(
            "建议失败不应改交易",
            case.getJSONArray("transactions").length(),
            dao.countTransactions(),
        )
        helper.close()
        controller.pause().stop().destroy()
    }

    @Test
    fun adviceWithoutBudgetsDoesNotCallGateway() {
        val client = RecordingClient(AdviceOutcome.Ok("不应被调用"))
        LedgerUiDependencies.budgetAdviceClientOverride = client
        val controller = Robolectric.buildActivity(BudgetActivity::class.java).setup()
        val activity = controller.get()
        activity.findViewById<Button>(R.id.budget_advice_button).performClick()

        assertEquals(0, client.calls)
        assertTrue(
            "未设置预算应明示而不是让模型猜",
            text(activity, R.id.budget_advice_text).contains("尚未设置预算"),
        )
        controller.pause().stop().destroy()
    }

    /** 说明：这里只做"通道被调用/未被调用"的边界断言，真实网关链路由 6.2 的 live 测试覆盖。 */
    private class RecordingClient(private val outcome: AdviceOutcome) : AdviceClient {
        var calls = 0
            private set
        var lastSummaryText: String? = null
            private set

        override fun advise(summaryText: String): AdviceOutcome {
            calls += 1
            lastSummaryText = summaryText
            return outcome
        }
    }
}

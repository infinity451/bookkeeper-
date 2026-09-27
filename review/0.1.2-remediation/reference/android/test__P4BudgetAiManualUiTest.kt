package com.bookkeeper.app.ui

import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.bookkeeper.app.R
import com.bookkeeper.app.budget.BudgetTestSupport
import com.bookkeeper.app.core.ai.Gateway
import com.bookkeeper.app.core.ai.GatewayResult
import com.bookkeeper.app.core.budget.BudgetScope
import com.bookkeeper.app.core.model.ClassificationSource
import com.bookkeeper.app.core.model.PayMethod
import com.bookkeeper.app.core.model.TxType
import com.bookkeeper.app.data.db.LedgerDao
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
import com.bookkeeper.app.data.prefs.LocalPrefs
import org.json.JSONObject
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
 * Android 0.1.1 P4（UI 2.0）预算 / 手动记账 / AI 记账三页的定向用例。
 *
 * 只验证「渲染与既有契约」：分类进度行与进度条、英雄卡比例、默认支付方式初始值、
 * 编辑回填、AI 页入口集合与隐私文案口径、场景 chips 为纯提示。业务计算仍由既有服务层用例覆盖。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class P4BudgetAiManualUiTest {

    @Before
    fun setUp() {
        val context = RuntimeEnvironment.getApplication()
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
        LocalPrefs.clear(context)
        LedgerUiDependencies.asyncRunnerOverride = { it.run() }
        LedgerUiDependencies.todayOverride = BudgetTestSupport.today()
        LedgerUiDependencies.budgetAdviceClientOverride = null
        AiEntryDependencies.asyncRunnerOverride = { it.run() }
        // AI 页在本文件里只验证渲染与入口契约，不需要真实网关：一律返回失败，避免任何网络访问。
        AiEntryDependencies.gatewayOverride = object : Gateway {
            override fun suggest(text: String, kind: TxType): GatewayResult =
                GatewayResult.Failure("unavailable", "test-stub")
        }
    }

    @After
    fun tearDown() {
        LedgerUiDependencies.asyncRunnerOverride = null
        LedgerUiDependencies.todayOverride = null
        LedgerUiDependencies.budgetAdviceClientOverride = null
        AiEntryDependencies.asyncRunnerOverride = null
        AiEntryDependencies.gatewayOverride = null
        AiEntryDependencies.modeOverride = null
        val context = RuntimeEnvironment.getApplication()
        LocalPrefs.clear(context)
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
    }

    // ---------------- 预算页 ----------------

    @Test
    fun budgetCategoryRowsRenderOneRowPerCategoryWithOverflowBar() {
        seed(caseIn("progress_cases", "category_taxi_over"))
        val controller = Robolectric.buildActivity(BudgetActivity::class.java).setup()
        val activity = controller.get()

        val container = activity.findViewById<LinearLayout>(R.id.budget_categories)
        assertEquals("分类预算有 1 条 → 应渲染 1 行", 1, container.childCount)
        val row = container.getChildAt(0) as LinearLayout
        val head = row.getChildAt(0) as LinearLayout
        // P4：行首为类目色块（FrameLayout）+ 文本列（类目名 / 金额）+ 环形进度。
        assertEquals(android.widget.FrameLayout::class.java, head.getChildAt(0).javaClass)
        val texts = head.getChildAt(1) as LinearLayout
        assertEquals("交通出行", (texts.getChildAt(0) as TextView).text.toString())
        assertTrue(
            "金额行应展示「已用 / 额度」",
            (texts.getChildAt(1) as TextView).text.toString().contains("/"),
        )
        val ring = head.getChildAt(2) as android.widget.FrameLayout
        assertTrue(
            "环形进度应展示真实使用率（超支不截断）",
            ((ring.getChildAt(1) as TextView).text.toString()).contains("120%"),
        )
        val track = row.getChildAt(1) as android.widget.FrameLayout
        val fill = track.getChildAt(1)
        assertEquals(
            "超支进度条应使用危险色",
            ContextCompat.getColor(activity, R.color.danger),
            (fill.background as GradientDrawable).color?.defaultColor,
        )
        assertTrue(
            "超支行应标记已超支",
            (row.getChildAt(2) as TextView).text.toString().contains("已超支"),
        )
        controller.pause().stop().destroy()
    }

    @Test
    fun budgetCategoryEmptyStateIsShownWhenNoCategoryBudget() {
        seed(caseIn("progress_cases", "total_only"))
        val controller = Robolectric.buildActivity(BudgetActivity::class.java).setup()
        val activity = controller.get()

        val container = activity.findViewById<LinearLayout>(R.id.budget_categories)
        assertEquals(1, container.childCount)
        assertTrue(
            "未设置分类预算应显示空态",
            ((container.getChildAt(0) as TextView).text.toString()).contains("未设置分类预算"),
        )
        controller.pause().stop().destroy()
    }

    @Test
    fun budgetHeroShowsSpentLeftAndUsageRatio() {
        seed(caseIn("progress_cases", "total_only"))
        val controller = Robolectric.buildActivity(BudgetActivity::class.java).setup()
        val activity = controller.get()

        assertEquals(
            "顶部卡大数字应为服务层预算额度（Amount Spec：千分位）",
            "¥1,000",
            activity.findViewById<TextView>(R.id.budget_hero_spent).text.toString(),
        )
        assertEquals(
            "「已用」KPI 应为服务层已支出金额",
            "¥10",
            activity.findViewById<TextView>(R.id.budget_kpi_used_value).text.toString(),
        )
        assertTrue(
            "「剩余」KPI 应显示剩余额度",
            activity.findViewById<TextView>(R.id.budget_hero_left).text.toString().contains("¥990"),
        )
        assertEquals(
            View.GONE,
            activity.findViewById<TextView>(R.id.budget_hero_over).visibility,
        )
        val fill = activity.findViewById<View>(R.id.budget_hero_fill)
        assertEquals(
            "1% 使用率 → 0.01 占比",
            0.01f,
            (fill.layoutParams as LinearLayout.LayoutParams).weight,
            0.0005f,
        )
        controller.pause().stop().destroy()
    }

    @Test
    fun budgetHeroMarksOverBudgetWithDangerBar() {
        val context = RuntimeEnvironment.getApplication()
        val helper = LedgerDatabaseHelper(context)
        val dao = LedgerDao(helper)
        val catalog = dao.catalog()
        val leaf = catalog.leafByPath("餐饮·外卖") ?: error("缺少类目 餐饮·外卖")
        dao.insertBudget(BudgetScope.TOTAL, null, 100)
        dao.insertTransaction(
            txType = TxType.EXPENSE,
            amountCents = 200,
            categoryId = leaf.id,
            txDate = BudgetTestSupport.today(),
            remark = null,
            payMethod = PayMethod.CASH,
            classificationSource = ClassificationSource.MANUAL,
        )
        helper.close()

        val controller = Robolectric.buildActivity(BudgetActivity::class.java).setup()
        val activity = controller.get()
        assertEquals(
            View.VISIBLE,
            activity.findViewById<TextView>(R.id.budget_hero_over).visibility,
        )
        val fill = activity.findViewById<View>(R.id.budget_hero_fill)
        assertEquals(
            "超支英雄卡进度条应使用危险色",
            ContextCompat.getColor(activity, R.color.danger),
            (fill.background as GradientDrawable).color?.defaultColor,
        )
        controller.pause().stop().destroy()
    }

    // ---------------- 手动记账 ----------------

    @Test
    fun manualCreateStartsWithDefaultPayMethod() {
        LocalPrefs.setDefaultPayMethod(RuntimeEnvironment.getApplication(), PayMethod.WECHAT)
        val controller = Robolectric.buildActivity(ManualEntryActivity::class.java).setup()
        val spinner = controller.get().findViewById<Spinner>(R.id.manual_pay)
        assertEquals(PayMethod.WECHAT.wire, spinner.selectedItem.toString())
        controller.pause().stop().destroy()
    }

    @Test
    fun manualEditRefillsOriginalPayMethodInsteadOfDefault() {
        val context = RuntimeEnvironment.getApplication()
        LocalPrefs.setDefaultPayMethod(context, PayMethod.CASH)
        val helper = LedgerDatabaseHelper(context)
        val dao = LedgerDao(helper)
        val leaf = dao.catalog().leafByPath("餐饮·外卖") ?: error("缺少类目 餐饮·外卖")
        val id = dao.insertTransaction(
            txType = TxType.EXPENSE,
            amountCents = 1500,
            categoryId = leaf.id,
            txDate = LocalDate.parse("2026-09-01"),
            remark = "某小店",
            payMethod = PayMethod.ALIPAY,
            classificationSource = ClassificationSource.MANUAL,
        )
        helper.close()

        val intent = Intent(context, ManualEntryActivity::class.java)
            .putExtra(ManualEntryActivity.EXTRA_TX_ID, id)
        val controller = Robolectric.buildActivity(ManualEntryActivity::class.java, intent).setup()
        val spinner = controller.get().findViewById<Spinner>(R.id.manual_pay)
        assertEquals(
            "编辑既有流水应按原值回填，不套用默认支付方式",
            PayMethod.ALIPAY.wire,
            spinner.selectedItem.toString(),
        )
        controller.pause().stop().destroy()
    }

    @Test
    fun payMethodContractRemainsTheFrozenFiveValues() {
        assertEquals(
            listOf("现金", "微信", "支付宝", "银行卡", "其他"),
            PayMethod.entries.map { it.wire },
        )
    }

    // ---------------- AI 记账页 ----------------

    @Test
    fun aiPageKeepsOnlyManualLedgerConfirmEntriesAndStaticChips() {
        val controller = Robolectric.buildActivity(AiEntryActivity::class.java).setup()
        val activity = controller.get()
        val labels = descendants(activity.findViewById(android.R.id.content))
            .filterIsInstance<TextView>()
            .map { it.text.toString() }

        for (kept in listOf("流水", "手动选类目", "确认记账")) {
            assertTrue("应保留入口「$kept」：$labels", labels.contains(kept))
        }
        // 0.1.2 整改（F-P5-1）：「月报」「预算」现以**底部一级导航 tab** 存在（与设计一致），
        // 正文/操作区仍不得出现导入 / 数据 / 查账入口。
        assertTrue(
            "底部一级导航应有「月报」tab：$labels",
            activity.findViewById<View>(R.id.app_nav_report).visibility == View.VISIBLE,
        )
        assertTrue(
            "底部一级导航应有「预算」tab：$labels",
            activity.findViewById<View>(R.id.app_nav_budget).visibility == View.VISIBLE,
        )
        for (dropped in listOf("导入", "数据", "查账")) {
            assertFalse("不应再出现「$dropped」入口：$labels", labels.contains(dropped))
        }
        for (chip in listOf("午饭 30 元", "昨天打车 18 元", "工资 8000 元", "超市 88.5 元")) {
            assertTrue("场景 chips 应存在「$chip」：$labels", labels.contains(chip))
        }

        val chipView = descendants(activity.findViewById(android.R.id.content))
            .filterIsInstance<TextView>()
            .first { it.text.toString() == "午饭 30 元" }
        assertFalse("场景 chips 是纯提示，不应可点击", chipView.isClickable)

        val footnote = activity.findViewById<TextView>(R.id.ai_footnote).text.toString()
        assertTrue("隐私文案应保留真实口径：$footnote", footnote.contains("仅在你点击解析时"))
        assertFalse("不得采用「不会上传」措辞：$footnote", footnote.contains("不会上传"))

        controller.pause().stop().destroy()
    }

    @Test
    fun aiPageBackEntryFinishesPageAndKeyHintPointsToMySettings() {
        val controller = Robolectric.buildActivity(AiEntryActivity::class.java).setup()
        val activity = controller.get()
        assertTrue(
            "决策 25：API Key 唯一入口应在「我的 → 设置 → AI 设置」",
            activity.getString(R.string.ai_need_key_detail).contains("我的 → 设置 → AI 设置"),
        )
        activity.findViewById<TextView>(R.id.ai_back).performClick()
        assertTrue("页头返回应结束本页", activity.isFinishing)
        controller.pause().stop().destroy()
    }

    /**
     * 底部三入口：空闲态按既有契约只显示「流水」（手动 / 确认在解析后才出现），
     * 三者同时可见时必须**并排等宽**——防止 UI 2.0 重排后入口被挤掉或整行独大。
     */
    @Test
    fun aiPageBottomEntriesFollowStateContractAndLayOutSideBySide() {
        val controller = Robolectric.buildActivity(AiEntryActivity::class.java).setup()
        val activity = controller.get()
        val ledger = activity.findViewById<Button>(R.id.ai_nav_ledger)
        val manual = activity.findViewById<Button>(R.id.ai_manual)
        val confirm = activity.findViewById<Button>(R.id.ai_confirm)

        assertEquals("流水", ledger.text.toString())
        assertEquals("手动选类目", manual.text.toString())
        assertEquals("确认记账", confirm.text.toString())
        assertEquals("空闲态应显示「流水」入口", View.VISIBLE, ledger.visibility)
        assertEquals("空闲态不应显示「手动选类目」", View.GONE, manual.visibility)
        assertEquals("空闲态不应显示「确认记账」", View.GONE, confirm.visibility)

        // 三者同时可见 = 解析出候选后的真实状态，此时必须并排等宽。
        manual.visibility = View.VISIBLE
        confirm.visibility = View.VISIBLE
        val root = activity.findViewById<View>(android.R.id.content)
        root.measure(
            View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY),
        )
        root.layout(0, 0, 1080, 1920)

        val row = ledger.parent as LinearLayout
        val widths = listOf(ledger, manual, confirm).joinToString { "${it.width}px@${it.left}..${it.right}" }
        assertEquals("三入口应在同一行内等宽并列：$widths", 3, row.childCount)
        for (button in listOf(ledger, manual, confirm)) {
            assertTrue("入口应各占约 1/3 宽（实测 $widths）", button.width in 300..360)
        }
        assertTrue(
            "三入口必须并排（左边界递增）：$widths",
            ledger.left < manual.left && manual.left < confirm.left,
        )
        controller.pause().stop().destroy()
    }

    // ---------------- helpers ----------------

    private fun caseIn(arrayName: String, id: String): JSONObject {
        val cases = BudgetTestSupport.golden().getJSONArray(arrayName)
        for (index in 0 until cases.length()) {
            val case = cases.getJSONObject(index)
            if (case.getString("id") == id) return case
        }
        error("金标缺少用例: $arrayName/$id")
    }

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

    private fun descendants(root: View): List<View> {
        val out = mutableListOf<View>()
        fun walk(view: View) {
            out.add(view)
            if (view is ViewGroup) {
                for (index in 0 until view.childCount) walk(view.getChildAt(index))
            }
        }
        walk(root)
        return out
    }
}

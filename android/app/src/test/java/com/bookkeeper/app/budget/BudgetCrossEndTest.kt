package com.bookkeeper.app.budget

import android.content.Context
import com.bookkeeper.app.core.budget.BudgetScope
import com.bookkeeper.app.core.budget.BudgetService
import com.bookkeeper.app.core.category.CategoryCatalog
import com.bookkeeper.app.core.model.TxType
import com.bookkeeper.app.data.db.LedgerDao
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * Stage 6.5 预算跨端一致性：设置校验 / 悬空读取 / 当月进度 / 建议路径，
 * 逐项与 Web 冻结实现（`app/services/budget.py`）生成的机器金标一致。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BudgetCrossEndTest {

    private lateinit var context: Context
    private lateinit var helper: LedgerDatabaseHelper
    private lateinit var dao: LedgerDao
    private lateinit var catalog: CategoryCatalog

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        reset()
    }

    @After
    fun tearDown() {
        helper.close()
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
    }

    /** 每个用例干净库（学习/预算状态不串场）。 */
    private fun reset() {
        if (this::helper.isInitialized) helper.close()
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
        helper = LedgerDatabaseHelper(context)
        dao = LedgerDao(helper)
        catalog = dao.catalog()
    }

    @Test
    fun setCasesMatchWeb() {
        val cases = BudgetTestSupport.golden().getJSONArray("set_cases")
        for (index in 0 until cases.length()) {
            val case = cases.getJSONObject(index)
            val id = case.getString("id")
            reset()
            val expected = case.getJSONObject("expected")
            val scope = BudgetScope.fromWire(case.getString("scope_type"))!!
            val categoryId = BudgetTestSupport.targetCategoryId(case, catalog)
            val amount = case.getLong("amount_cents")

            if (!expected.getBoolean("ok")) {
                assertThrows("$id 期望被拒", IllegalArgumentException::class.java) {
                    BudgetService.setBudget(dao, catalog, scope, amount, categoryId)
                }
                assertEquals("$id 被拒后不应留下预算行", 0, dao.budgets().size)
                continue
            }

            BudgetService.setBudget(dao, catalog, scope, amount, categoryId)
            val rows = dao.budgets()
            assertEquals("$id 预算行数", expected.optInt("row_count", 1), rows.size)
            val row = rows.single()
            assertEquals("$id 金额（分）", expected.getLong("amount_cents"), row.amountCents)
            val expectedName = if (expected.isNull("category_name")) {
                null
            } else {
                expected.getString("category_name")
            }
            assertEquals("$id 类目名", expectedName, row.categoryId?.let { catalog.node(it)?.name })
        }
    }

    @Test
    fun orphanBudgetsMatchWeb() {
        val case = BudgetTestSupport.golden().getJSONObject("orphan_case")
        BudgetTestSupport.seedBudgets(
            dao, catalog, case.getJSONArray("budgets"), case.getJSONArray("orphans"),
        )
        BudgetTestSupport.assertJsonEquals(
            "orphan_case",
            case.getJSONObject("expected"),
            BudgetTestSupport.canonicalOrder(
                BudgetTestSupport.budgetsToJson(BudgetService.getBudgets(dao, catalog)),
            ),
        )
    }

    @Test
    fun progressCasesMatchWeb() {
        val cases = BudgetTestSupport.golden().getJSONArray("progress_cases")
        for (index in 0 until cases.length()) {
            val case = cases.getJSONObject(index)
            val id = case.getString("id")
            reset()
            BudgetTestSupport.seedTransactions(dao, catalog, case.getJSONArray("transactions"))
            BudgetTestSupport.seedBudgets(
                dao, catalog, case.getJSONArray("budgets"), case.getJSONArray("orphans"),
            )
            val actual = BudgetService.budgetProgress(
                dao, catalog, LocalDate.parse(case.getString("today")),
            )
            BudgetTestSupport.assertJsonEquals(
                "progress $id",
                case.getJSONObject("expected"),
                BudgetTestSupport.canonicalOrder(BudgetTestSupport.progressToJson(actual)),
            )
        }
    }

    @Test
    fun adviceCasesMatchWeb() {
        val cases = BudgetTestSupport.golden().getJSONArray("advice_cases")
        for (index in 0 until cases.length()) {
            val case = cases.getJSONObject(index)
            val id = case.getString("id")
            reset()
            BudgetTestSupport.seedTransactions(dao, catalog, case.getJSONArray("transactions"))
            val budgetJson = case.getJSONArray("budgets")
            val orphanJson = case.getJSONArray("orphans")
            BudgetTestSupport.seedBudgets(dao, catalog, budgetJson, orphanJson)
            val txCount = case.getJSONArray("transactions").length()

            val client = BudgetTestSupport.RecordingAdviceClient(case.getJSONObject("stub"))
            val actual = BudgetService.budgetAdvice(
                dao, catalog, LocalDate.parse(case.getString("today")), client,
            )
            val expected = case.getJSONObject("expected")
            BudgetTestSupport.assertJsonEquals(id, expected, BudgetTestSupport.adviceToJson(actual))
            assertEquals("$id LLM 调用次数", case.getInt("llm_calls"), client.calls)

            // 实际发给网关的文本 = 金标里的聚合摘要文本（不含备注/商户/单笔明细）。
            val expectedText = if (expected.isNull("summary_text")) {
                null
            } else {
                expected.getString("summary_text")
            }
            assertEquals("$id 实际发送摘要", expectedText, client.lastSummaryText)

            // 建议路径只读：不改交易、不改预算。
            assertEquals("$id 交易数不变", txCount, dao.countTransactions())
            assertEquals("$id 预算行数不变", budgetJson.length() + orphanJson.length(), dao.budgets().size)
        }
    }

    /** 建议摘要不得出现账本明细（备注/商户）——用真实备注做反向校验。 */
    @Test
    fun adviceSummaryNeverCarriesLedgerDetails() {
        val case = BudgetTestSupport.golden().getJSONArray("advice_cases")
            .let { array ->
                (0 until array.length())
                    .map { array.getJSONObject(it) }
                    .first { it.getString("id") == "sensitive_details_excluded" }
            }
        BudgetTestSupport.seedTransactions(dao, catalog, case.getJSONArray("transactions"))
        BudgetTestSupport.seedBudgets(
            dao, catalog, case.getJSONArray("budgets"), case.getJSONArray("orphans"),
        )
        val client = BudgetTestSupport.RecordingAdviceClient(case.getJSONObject("stub"))
        BudgetService.budgetAdvice(dao, catalog, LocalDate.parse(case.getString("today")), client)
        val sent = client.lastSummaryText ?: error("建议路径未发送摘要")
        for (detail in listOf("美团外卖订单号", "2026090112345678", "楼下早餐摊")) {
            assertEquals("摘要不应包含明细：$detail", false, sent.contains(detail))
        }
    }

    /** 未设置任何预算 → 不调用 LLM（empty，而不是让模型猜）。 */
    @Test
    fun adviceWithoutBudgetsDoesNotCallLlm() {
        val case = BudgetTestSupport.golden().getJSONArray("advice_cases")
            .let { array ->
                (0 until array.length())
                    .map { array.getJSONObject(it) }
                    .first { it.getString("id") == "empty_no_budget" }
            }
        BudgetTestSupport.seedTransactions(dao, catalog, case.getJSONArray("transactions"))
        val client = BudgetTestSupport.RecordingAdviceClient(case.getJSONObject("stub"))
        val actual = BudgetService.budgetAdvice(
            dao, catalog, LocalDate.parse(case.getString("today")), client,
        )
        assertEquals("empty", actual.status)
        assertEquals(0, client.calls)
        assertEquals(null, actual.summaryText)
        BudgetTestSupport.assertJsonEquals(
            "empty_no_budget", case.getJSONObject("expected"), BudgetTestSupport.adviceToJson(actual),
        )
    }

    /**
     * 使用率并列时 Web 口径未定义次序（其 ORDER BY 并列返回不稳定，见金标 `_meta.ordering_note`）；
     * Android 侧固定为「超支优先 → 使用率降序 → 类目名升序」，保证同一输入结果稳定。
     */
    @Test
    fun adviceOrderIsDeterministicWhenUsageTies() {
        val today = BudgetTestSupport.today()
        val overPath = "餐饮·三餐"
        val tiePaths = listOf("交通出行·打车", "购物消费·日用品")

        BudgetService.setBudget(dao, catalog, BudgetScope.CATEGORY, 100, catalog.topByName("餐饮")!!.id)
        BudgetService.setBudget(dao, catalog, BudgetScope.CATEGORY, 200, catalog.topByName("交通出行")!!.id)
        BudgetService.setBudget(dao, catalog, BudgetScope.CATEGORY, 200, catalog.topByName("购物消费")!!.id)
        for (path in listOf(overPath) + tiePaths) {
            dao.insertTransaction(
                txType = TxType.EXPENSE,
                amountCents = if (path == overPath) 200 else 100,
                categoryId = catalog.leafByPath(path)!!.id,
                txDate = today.withDayOfMonth(1),
                remark = null,
            )
        }

        fun names(): List<String?> = BudgetService.buildAdviceSummary(
            BudgetService.budgetProgress(dao, catalog, today),
        ).topCategories.map { it.categoryName }

        val actual = names()
        assertEquals("超支项应排最前", listOf("餐饮"), actual.take(1))
        assertEquals("并列项按类目名升序（确定性）", listOf("交通出行", "购物消费"), actual.drop(1))
        assertEquals("同一输入重复计算结果一致", actual, names())
    }
}

package com.bookkeeper.app.ai

import com.bookkeeper.app.core.ai.AiEntryController
import com.bookkeeper.app.core.ai.AiNeed
import com.bookkeeper.app.core.ai.AiStatus
import com.bookkeeper.app.core.ai.Gateway
import com.bookkeeper.app.core.ai.GatewayResult
import com.bookkeeper.app.core.classify.BuiltinRuleRepository
import com.bookkeeper.app.core.model.ClassificationSource
import com.bookkeeper.app.core.model.TxType
import com.bookkeeper.app.data.db.LedgerDao
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
import com.bookkeeper.app.data.prefs.DraftStore
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * AI 入口控制器单测（无网络：Gateway 用假实现）。
 *
 * 覆盖：金额/日期只来自本地解析；规则命中不调网关；规则未命中/收入走网关；
 * 金额缺失/日期歧义澄清；网关失败（鉴权/限流/超时/不可用/异常）→ error + 保留草稿；
 * 非法候选丢弃；确认后经确定性核心入账且分类来源正确。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AiEntryControllerTest {

    private lateinit var helper: LedgerDatabaseHelper
    private lateinit var dao: LedgerDao
    private lateinit var draftStore: InMemoryDraftStore
    private var gatewayResult: GatewayResult = GatewayResult.Failure("unavailable", "未设置")
    private var gatewayCalls = 0

    private val gateway = object : Gateway {
        override fun suggest(text: String, kind: TxType): GatewayResult {
            gatewayCalls++
            return gatewayResult
        }
    }

    private val today = LocalDate.of(2026, 9, 7)

    @Before
    fun setUp() {
        val context = RuntimeEnvironment.getApplication()
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
        helper = LedgerDatabaseHelper(context)
        dao = LedgerDao(helper)
        draftStore = InMemoryDraftStore()
        gatewayCalls = 0
    }

    @After
    fun tearDown() {
        helper.close()
        RuntimeEnvironment.getApplication().deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
    }

    private fun controller(): AiEntryController = AiEntryController(
        catalog = dao.catalog(),
        rules = BuiltinRuleRepository.load(RuntimeEnvironment.getApplication().assets),
        gateway = gateway,
        userRulesProvider = { emptyList() },
        draftStore = draftStore,
        today = { today },
    )

    @Test
    fun ruleHitReturnsSuccessAndSkipsGateway() {
        val state = controller().parse("美团外卖 30.5元")
        assertEquals(AiStatus.SUCCESS, state.status)
        assertEquals(3050L, state.amountCents)
        assertEquals(today, state.txDate)
        assertEquals("餐饮·外卖", state.candidates.first().categoryPath)
        assertEquals(ClassificationSource.BUILTIN_RULE, state.candidates.first().source)
        assertEquals(0, gatewayCalls)
    }

    @Test
    fun amountAndDateComeFromLocalParsers() {
        gatewayResult = GatewayResult.Ok("expense", null, null, listOf("餐饮·外卖"))
        val state = controller().parse("某小店 15元 昨天")
        assertEquals(1500L, state.amountCents)
        assertEquals(LocalDate.of(2026, 9, 6), state.txDate)
        assertTrue(gatewayCalls >= 1)
    }

    @Test
    fun ambiguousAmountAsksClarifyAndSkipsGateway() {
        val state = controller().parse("两笔 30.5元 和 20元")
        assertEquals(AiStatus.CONFIRM, state.status)
        assertEquals(AiNeed.AMOUNT, state.need)
        assertNull(state.amountCents)
        assertEquals(0, gatewayCalls)
    }

    @Test
    fun ambiguousDateAsksClarifyButKeepsLocalAmount() {
        val state = controller().parse("周五和朋友吃饭 100元")
        assertEquals(AiStatus.CONFIRM, state.status)
        assertEquals(AiNeed.DATE, state.need)
        assertEquals(10000L, state.amountCents)
        assertNull(state.txDate)
        assertEquals(0, gatewayCalls)
    }

    @Test
    fun ruleMissCallsGatewayAndDropsInvalidSuggestions() {
        gatewayResult = GatewayResult.Ok(
            "expense", "某小店", "买水",
            listOf("餐饮·外卖", "交通出行·打车", "购物消费·日用品", "不存在·叶子"),
        )
        val state = controller().parse("某小店 15元")
        assertEquals(AiStatus.CONFIRM, state.status)
        assertEquals(AiNeed.CATEGORY, state.need)
        assertEquals(1500L, state.amountCents)
        val paths = state.candidates.map { it.categoryPath }
        assertEquals(listOf("餐饮·外卖", "交通出行·打车", "购物消费·日用品"), paths)
        assertEquals(1, gatewayCalls)
    }

    @Test
    fun incomeUsesFallbackPlusValidatedSuggestions() {
        gatewayResult = GatewayResult.Ok("income", null, null, listOf("工资薪酬·工资", "不存在·叶子"))
        val state = controller().parse("收到工资 10000元")
        assertEquals(TxType.INCOME, state.txType)
        val paths = state.candidates.map { it.categoryPath }
        assertTrue(paths.contains("其他收入·其他"))
        assertTrue(paths.contains("工资薪酬·工资"))
        assertFalse(paths.contains("不存在·叶子"))
    }

    @Test
    fun llmDirectionIncomeSwitchesExpenseInputToIncome() {
        gatewayResult = GatewayResult.Ok("income", null, null, listOf("红包礼金·红包"))
        // 本地无收入关键词（默认支出），由 LLM 明确收入语义 → 切换为收入候选。
        val state = controller().parse("和小伙伴 AA 50元")
        assertEquals(TxType.INCOME, state.txType)
    }

    @org.junit.Test
    fun gatewayFailuresReturnErrorAndKeepDraft() {
        for (code in listOf("unauthorized", "rate_limited", "timeout", "unavailable", "gateway_unconfigured")) {
            gatewayResult = GatewayResult.Failure(code, "打桩失败")
            val state = controller().parse("某小店 15元")
            assertEquals(AiStatus.ERROR, state.status)
            assertEquals(code, state.errorCode)
            assertEquals(1500L, state.amountCents)
            assertEquals("某小店 15元", draftStore.load())
        }
    }

    @Test
    fun emptyTextReturnsError() {
        val state = controller().parse("   ")
        assertEquals(AiStatus.ERROR, state.status)
        assertEquals("empty_text", state.errorCode)
    }

    @Test
    fun confirmRuleHitWritesBuiltinSourceAndClearsDraft() {
        val c = controller()
        val state = c.parse("美团外卖 30.5元")
        val chosen = state.candidates.first().categoryId
        val result = c.confirm(state, chosen, dao)
        assertTrue(result.ok)
        val rows = dao.transactions()
        assertEquals(1, rows.size)
        assertEquals(3050L, rows.first().amountCents)
        assertEquals(ClassificationSource.BUILTIN_RULE, rows.first().classificationSource)
        assertNull(draftStore.load())
    }

    @Test
    fun confirmUnclassifiedUsesFallbackLeafAndUnclassifiedSource() {
        val c = controller()
        val state = c.parse("美团外卖 30.5元")
        val result = c.confirm(state, null, dao)
        assertTrue(result.ok)
        val row = dao.transactions().first()
        assertEquals(ClassificationSource.UNCLASSIFIED, row.classificationSource)
        assertEquals("其他·其他", dao.catalog().pathOf(row.categoryId))
    }

    @Test
    fun confirmChosenLlmCandidateWritesManualSource() {
        gatewayResult = GatewayResult.Ok("expense", null, null, listOf("餐饮·外卖"))
        val c = controller()
        val state = c.parse("某小店 15元")
        val chosen = state.candidates.first { it.categoryPath == "餐饮·外卖" }.categoryId
        val result = c.confirm(state, chosen, dao)
        assertTrue(result.ok)
        val row = dao.transactions().first()
        assertEquals(ClassificationSource.MANUAL, row.classificationSource)
        assertEquals("餐饮·外卖", dao.catalog().pathOf(row.categoryId))
    }

    @Test
    fun confirmWithoutAmountIsRejectedAndWritesNothing() {
        val c = controller()
        val state = c.parse("两笔 30.5元 和 20元")
        val result = c.confirm(state, null, dao)
        assertFalse(result.ok)
        assertEquals("missing_amount", result.errorCode)
        assertEquals(0, dao.transactions().size)
    }

    private class InMemoryDraftStore : DraftStore {
        private var text: String? = null
        override fun save(text: String) { this.text = text }
        override fun load(): String? = text
        override fun clear() { text = null }
    }
}

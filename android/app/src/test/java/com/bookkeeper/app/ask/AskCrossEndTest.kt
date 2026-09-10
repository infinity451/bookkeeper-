package com.bookkeeper.app.ask

import android.content.Context
import com.bookkeeper.app.core.ask.AskResult
import com.bookkeeper.app.core.ask.AskService
import com.bookkeeper.app.core.category.CategoryCatalog
import com.bookkeeper.app.core.model.TxType
import com.bookkeeper.app.data.db.LedgerDao
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Stage 6.6 跨端一致性：冻结 10 条主样本 + Q11/Q12 澄清正例 + 时间/类目/四态边界，
 * 逐项与 Web 冻结实现（`app/services/ask.py`）生成的机器金标一致。
 *
 * 同时验证：LLM 只接收问句且只给意图枚举；金额/笔数来自本地查询（与独立计算相等）；
 * 查账不写库（交易数不变）。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AskCrossEndTest {

    private lateinit var context: Context
    private lateinit var helper: LedgerDatabaseHelper
    private lateinit var dao: LedgerDao
    private lateinit var catalog: CategoryCatalog
    private var seeded = 0

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
        helper = LedgerDatabaseHelper(context)
        dao = LedgerDao(helper)
        catalog = dao.catalog()
        AskTestSupport.seedDataset(dao, catalog, AskTestSupport.golden().getJSONObject("_meta").getJSONArray("dataset"))
        seeded = dao.countTransactions()
    }

    @After
    fun tearDown() {
        helper.close()
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
    }

    private fun run(case: JSONObject, trace: Boolean = true): Pair<AskResult, AskTestSupport.RecordingIntentClient> {
        val client = AskTestSupport.RecordingIntentClient(case.getJSONObject("stub"))
        val result = AskService.ask(
            dao, catalog, case.getString("text"), AskTestSupport.today(), client, trace,
        )
        return result to client
    }

    @Test
    fun allCasesMatchWeb() {
        for (case in AskTestSupport.cases()) {
            val (result, _) = run(case)
            AskTestSupport.assertJsonEquals(
                "ask ${case.getString("id")}",
                case.getJSONObject("expected"),
                AskTestSupport.resultToJson(result),
            )
        }
    }

    /** 用冻结判卷口径（ask_eval_runner.judge）核对金标自身成绩：主样本 10/10、澄清正例 5/5。 */
    @Test
    fun frozenEvalJudgementHolds() {
        var mainPass = 0
        var mainTotal = 0
        var clarifyPass = 0
        var clarifyTotal = 0
        for (case in AskTestSupport.cases()) {
            if (!case.has("frozen_expected")) continue
            val (result, _) = run(case)
            val passed = judge(result, case.getJSONObject("frozen_expected"))
            val id = case.getString("id")
            val isClarifyPositive = id == "Q11" || id.startsWith("Q12")
            if (isClarifyPositive) {
                clarifyTotal += 1
                if (passed) clarifyPass += 1
            } else {
                mainTotal += 1
                if (passed) mainPass += 1
            }
        }
        assertEquals("冻结主样本（10 条）", 10, mainTotal)
        assertEquals("冻结主样本应全部通过", 10, mainPass)
        assertEquals("澄清正例（Q11/Q12）", 5, clarifyTotal)
        assertEquals("澄清正例应全部澄清", 5, clarifyPass)
    }

    /** 空文本在调 LLM 之前就澄清（LLM 不参与、也不被浪费调用）。 */
    @Test
    fun emptyTextClarifiesWithoutCallingIntentChannel() {
        val case = AskTestSupport.caseById("B01_empty_text")
        val (result, client) = run(case)
        assertEquals("clarify", result.status)
        assertEquals(0, client.calls)
    }

    /** 通道只拿到用户问句（不含任何账本内容）。 */
    @Test
    fun intentChannelReceivesOnlyTheQuestion() {
        val case = AskTestSupport.caseById("Q05")
        val (_, client) = run(case)
        assertEquals(1, client.calls)
        assertEquals(case.getString("text"), client.lastText)
    }

    /** 金额/笔数来自本地确定性查询：与测试内独立聚合的结果相等（不是模型给的）。 */
    @Test
    fun numbersComeFromLocalQuery() {
        val rows = dao.transactions()
        val thisMonthExpense = rows.filter {
            it.txType == TxType.EXPENSE &&
                !it.txDate.isBefore(java.time.LocalDate.of(2026, 9, 1)) &&
                !it.txDate.isAfter(java.time.LocalDate.of(2026, 9, 5))
        }.sumOf { it.amountCents }
        val thisMonthIncome = rows.filter {
            it.txType == TxType.INCOME &&
                !it.txDate.isBefore(java.time.LocalDate.of(2026, 9, 1)) &&
                !it.txDate.isAfter(java.time.LocalDate.of(2026, 9, 5))
        }.sumOf { it.amountCents }
        val thisMonthCount = rows.count {
            !it.txDate.isBefore(java.time.LocalDate.of(2026, 9, 1)) &&
                !it.txDate.isAfter(java.time.LocalDate.of(2026, 9, 5))
        }

        assertEquals(1000L, thisMonthExpense)
        assertEquals(
            thisMonthExpense,
            run(AskTestSupport.caseById("Q01")).first.amountCents,
        )
        assertEquals(
            thisMonthIncome,
            run(AskTestSupport.caseById("Q03")).first.amountCents,
        )
        assertEquals(
            thisMonthIncome - thisMonthExpense,
            run(AskTestSupport.caseById("Q09")).first.amountCents,
        )
        assertEquals(
            thisMonthCount,
            run(AskTestSupport.caseById("Q08")).first.count,
        )
    }

    /** 查账只读：跑完全部用例后账本行数不变。 */
    @Test
    fun askingNeverWritesToLedger() {
        for (case in AskTestSupport.cases()) run(case)
        assertEquals(seeded, dao.countTransactions())
    }

    /** 非法月份（Web 在此输入上会抛异常、无冻结行为）：App 澄清而不是崩溃。 */
    @Test
    fun invalidMonthClarifiesInsteadOfCrashing() {
        val client = AskTestSupport.RecordingIntentClient(
            JSONObject().put("kind", "ok").put("intent", "expense_total").put("time_type", "month"),
        )
        val result = AskService.ask(
            dao, catalog, "13月支出了多少", AskTestSupport.today(), client, trace = true,
        )
        assertEquals("clarify", result.status)
    }

    /** 冻结判卷口径（与 tests/self/ask_eval_runner.py:judge 等价）。 */
    private fun judge(result: AskResult, expected: JSONObject): Boolean {
        return when (expected.getString("status")) {
            "unsupported" -> result.status == "unsupported"
            "clarify" -> result.status == "clarify"
            else -> {
                if (result.status != "ok") return false
                if (result.intent?.wire != expected.optString("metric")) return false
                if (expected.has("amount_cents") &&
                    result.amountCents != expected.getLong("amount_cents")
                ) {
                    return false
                }
                if (expected.has("count") && result.count != expected.getInt("count")) return false
                if (expected.has("category") &&
                    result.categoryName != expected.getString("category")
                ) {
                    return false
                }
                true
            }
        }
    }

}

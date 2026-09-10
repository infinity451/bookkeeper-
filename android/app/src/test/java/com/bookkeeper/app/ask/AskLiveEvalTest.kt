package com.bookkeeper.app.ask

import com.bookkeeper.app.core.ai.GatewayConfig
import com.bookkeeper.app.core.ai.HttpGatewayClient
import com.bookkeeper.app.core.ask.AskResult
import com.bookkeeper.app.core.ask.AskService
import com.bookkeeper.app.core.ask.GatewayIntentClient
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
import org.junit.Assume

/**
 * 可选的真实链路评测（默认跳过）：App 客户端 → 本机服务器 → DeepSeek。
 *
 * 运行方式（需先启动服务器并设置 GATEWAY_TOKEN）：
 * `./gradlew :app:testDebugUnitTest --tests "*AskLiveEvalTest" \
 *    -Dgateway.live=true -Dgateway.baseUrl=http://127.0.0.1:8012 -Dgateway.token=<token>`
 *
 * 与 Web 的 `tests/self/ask_eval_runner.py` 同口径：意图来自**真实模型**（非打桩），
 * 但 N/日期/范围/类目与数字仍由本地确定性解析 + 本地库查询产生；
 * 判定：冻结主样本 10/10、澄清正例 Q11/Q12 全澄清。只发送用户问句，不发账本内容。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AskLiveEvalTest {

    private lateinit var helper: LedgerDatabaseHelper
    private lateinit var dao: LedgerDao

    @Before
    fun setUp() {
        val context = RuntimeEnvironment.getApplication()
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
        helper = LedgerDatabaseHelper(context)
        dao = LedgerDao(helper)
        AskTestSupport.seedDataset(
            dao, dao.catalog(),
            AskTestSupport.golden().getJSONObject("_meta").getJSONArray("dataset"),
        )
    }

    @After
    fun tearDown() {
        helper.close()
        RuntimeEnvironment.getApplication().deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
    }

    @Test
    fun frozenSamplesThroughRealGateway() {
        Assume.assumeTrue(System.getProperty("gateway.live") == "true")
        val client = GatewayIntentClient(
            HttpGatewayClient(
                GatewayConfig(
                    baseUrl = System.getProperty("gateway.baseUrl").orEmpty(),
                    token = System.getProperty("gateway.token").orEmpty(),
                    readTimeoutMs = 30_000,
                )
            )
        )
        val today = AskTestSupport.today()
        val catalog = dao.catalog()

        var mainPass = 0
        var clarifyPass = 0
        val ids = (1..12).map { "Q%02d".format(it) }
        for (id in ids) {
            val case = AskTestSupport.cases().first { it.getString("id").startsWith(id) }
            val result = AskService.ask(
                dao, catalog, case.getString("text"), today, client, trace = true,
            )
            val passed = judge(result, case.getJSONObject("frozen_expected"))
            if (id == "Q11" || id == "Q12") {
                if (passed) clarifyPass += 1
            } else {
                if (passed) mainPass += 1
            }
            println(
                "LIVE\t$id\t${case.getString("text")}\t${result.status}\t" +
                    "intent=${result.intent?.wire}\tamount=${result.amountCents}\t" +
                    "count=${result.count}\t${if (passed) "PASS" else "FAIL"}"
            )
        }
        println("LIVE-SUMMARY\tmain=$mainPass/10\tclarify=$clarifyPass/2")
        assertEquals("冻结主样本必须全通过", 10, mainPass)
        assertEquals("Q11/Q12 必须澄清", 2, clarifyPass)
    }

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

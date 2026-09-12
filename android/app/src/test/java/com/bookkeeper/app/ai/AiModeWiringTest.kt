package com.bookkeeper.app.ai

import android.content.Context
import com.bookkeeper.app.core.ai.AiMode
import com.bookkeeper.app.core.ai.DirectDeepSeekClient
import com.bookkeeper.app.core.ai.Gateway
import com.bookkeeper.app.core.ai.GatewayResult
import com.bookkeeper.app.core.ai.HttpGatewayClient
import com.bookkeeper.app.core.ai.UserKeyStore
import com.bookkeeper.app.core.ask.GatewayIntentClient
import com.bookkeeper.app.core.ask.IntentClient
import com.bookkeeper.app.core.ask.IntentOutcome
import com.bookkeeper.app.core.budget.AdviceClient
import com.bookkeeper.app.core.budget.AdviceOutcome
import com.bookkeeper.app.core.budget.GatewayAdviceClient
import com.bookkeeper.app.core.model.PayMethod
import com.bookkeeper.app.core.model.TxType
import com.bookkeeper.app.data.db.LedgerDao
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
import com.bookkeeper.app.ui.AiEntryDependencies
import com.bookkeeper.app.ui.AiProviders
import com.bookkeeper.app.ui.LedgerUiDependencies
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * 两种 AI 接入模式**并存且可切换**：模式 A（Gateway，正式方案）与模式 B（用户自带 Key）。
 *
 * 验证点：默认测试包走模式 B；模式 A 的实现与既有测试注入点仍原样可用；
 * 切换模式不影响本地账本。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AiModeWiringTest {

    private val context: Context get() = RuntimeEnvironment.getApplication()

    @Before
    fun setUp() {
        context.getSharedPreferences(UserKeyStore.PREFS_NAME, 0).edit().clear().commit()
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
        AiEntryDependencies.modeOverride = null
        AiEntryDependencies.gatewayOverride = null
        LedgerUiDependencies.budgetAdviceClientOverride = null
        LedgerUiDependencies.askIntentClientOverride = null
    }

    @After
    fun tearDown() {
        AiEntryDependencies.modeOverride = null
        AiEntryDependencies.gatewayOverride = null
        LedgerUiDependencies.budgetAdviceClientOverride = null
        LedgerUiDependencies.askIntentClientOverride = null
        context.getSharedPreferences(UserKeyStore.PREFS_NAME, 0).edit().clear().commit()
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
    }

    @Test
    fun testApkDefaultsToUserKeyMode() {
        assertEquals("本轮真实用户测试包默认模式 B", AiMode.USER_KEY, AiMode.buildDefault())
        assertEquals(AiMode.USER_KEY, AiEntryDependencies.mode())
        assertTrue(AiProviders.isUserKeyMode())
    }

    @Test
    fun modeCanBeSwitchedBackToGatewayByBuildConfigOrOverride() {
        assertEquals(AiMode.GATEWAY, AiMode.fromWire("gateway"))
        assertEquals(AiMode.GATEWAY, AiMode.fromWire("unknown-value"))
        AiEntryDependencies.modeOverride = AiMode.GATEWAY
        assertTrue(AiEntryDependencies.gateway(context) is HttpGatewayClient)
        assertTrue(AiProviders.adviceClient(context) is GatewayAdviceClient)
        assertTrue(AiProviders.intentClient(context) is GatewayIntentClient)
    }

    @Test
    fun userKeyModeBuildsDirectClientAndFailsFastWithoutKey() {
        AiEntryDependencies.modeOverride = AiMode.USER_KEY
        val gateway = AiEntryDependencies.gateway(context)
        assertTrue(gateway is DirectDeepSeekClient)
        val failure = gateway.suggest("午饭 15元", TxType.EXPENSE) as GatewayResult.Failure
        assertEquals("没有 Key 时明确报未配置（不联网）", "unconfigured", failure.code)
        assertTrue(AiProviders.adviceClient(context) is DirectDeepSeekClient)
        assertTrue(AiProviders.intentClient(context) is DirectDeepSeekClient)
    }

    @Test
    fun existingGatewayOverridesStillTakePrecedence() {
        val fakeGateway = object : Gateway {
            override fun suggest(text: String, kind: TxType): GatewayResult =
                GatewayResult.Ok("expense", null, null, listOf("餐饮·外卖"))
        }
        val fakeAdvice = object : AdviceClient {
            override fun advise(summaryText: String): AdviceOutcome = AdviceOutcome.Ok("建议")
        }
        val fakeIntent = object : IntentClient {
            override fun intent(text: String): IntentOutcome =
                IntentOutcome.Ok(com.bookkeeper.app.core.ask.AskIntent.COUNT, null)
        }
        AiEntryDependencies.gatewayOverride = fakeGateway
        LedgerUiDependencies.budgetAdviceClientOverride = fakeAdvice
        LedgerUiDependencies.askIntentClientOverride = fakeIntent

        AiEntryDependencies.modeOverride = AiMode.USER_KEY
        assertSame(fakeGateway, AiEntryDependencies.gateway(context))
        assertSame(fakeAdvice, AiProviders.adviceClient(context))
        assertSame(fakeIntent, AiProviders.intentClient(context))

        AiEntryDependencies.modeOverride = AiMode.GATEWAY
        assertSame(fakeGateway, AiEntryDependencies.gateway(context))
        assertSame(fakeAdvice, AiProviders.adviceClient(context))
        assertSame(fakeIntent, AiProviders.intentClient(context))
    }

    @Test
    fun switchingModeDoesNotTouchTheLedger() {
        val helper = LedgerDatabaseHelper(context)
        val dao = LedgerDao(helper)
        dao.insertTransaction(
            TxType.EXPENSE, 1500, dao.catalog().leafByPath("餐饮·外卖")!!.id,
            LocalDate.of(2026, 9, 12), "某小店", PayMethod.WECHAT,
        )
        val before = dao.transactions().map { "${it.txDate}|${it.amountCents}|${it.remark}" }

        for (mode in listOf(AiMode.USER_KEY, AiMode.GATEWAY, AiMode.USER_KEY)) {
            AiEntryDependencies.modeOverride = mode
            AiEntryDependencies.gateway(context)
            AiProviders.adviceClient(context)
            AiProviders.intentClient(context)
        }

        val after = dao.transactions().map { "${it.txDate}|${it.amountCents}|${it.remark}" }
        assertEquals("切换 AI 模式不得改动本地账本", before, after)
        helper.close()
    }

    @Test
    fun vocabularyScopeMatchesFrozenSeed() {
        val scope = AiProviders.categoryScope(TxType.EXPENSE)
        assertTrue("应包含冻结树叶子路径", scope.contains("餐饮·外卖"))
        assertTrue("不应包含收入类目", !scope.contains("工资薪酬·工资"))
        assertTrue(AiProviders.categoryScope(TxType.INCOME).contains("工资薪酬·工资"))
    }
}

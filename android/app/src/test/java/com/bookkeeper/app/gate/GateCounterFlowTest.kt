package com.bookkeeper.app.gate

import android.content.SharedPreferences
import android.widget.Button
import android.widget.EditText
import com.bookkeeper.app.R
import com.bookkeeper.app.core.ai.Gateway
import com.bookkeeper.app.core.ai.GatewayResult
import com.bookkeeper.app.core.gate.GateCounters
import com.bookkeeper.app.core.model.TxType
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
import com.bookkeeper.app.data.prefs.SharedPreferencesDraftStore
import com.bookkeeper.app.ui.AiEntryActivity
import com.bookkeeper.app.ui.AiEntryDependencies
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Stage 6.8 门禁计数（仅本机 4 个整数）在 AI 入口的实际计法：
 * confirm 卡片展示计入分母、完成保存计入分子、放弃仍留在分母、AI 不可用单列（不进分母）。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GateCounterFlowTest {

    private var gatewayResult: GatewayResult =
        GatewayResult.Ok("expense", "某小店", "买水", listOf("餐饮·外卖"))

    private val context get() = RuntimeEnvironment.getApplication()
    private val prefs: SharedPreferences
        get() = context.getSharedPreferences(GateCounters.PREFS_NAME, 0)

    @Before
    fun setUp() {
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
        context.getSharedPreferences(SharedPreferencesDraftStore.PREFS_NAME, 0).edit().clear().commit()
        prefs.edit().clear().commit()
        AiEntryDependencies.asyncRunnerOverride = { it.run() }
        AiEntryDependencies.gatewayOverride = object : Gateway {
            override fun suggest(text: String, kind: TxType): GatewayResult = gatewayResult
        }
    }

    @After
    fun tearDown() {
        AiEntryDependencies.gatewayOverride = null
        AiEntryDependencies.asyncRunnerOverride = null
        prefs.edit().clear().commit()
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
        context.getSharedPreferences(SharedPreferencesDraftStore.PREFS_NAME, 0).edit().clear().commit()
    }

    private fun snapshot() = GateCounters.snapshot(context)

    @Test
    fun confirmCardShownThenSavedCountsAsNumeratorAndDenominator() {
        val controller = Robolectric.buildActivity(AiEntryActivity::class.java).setup()
        val activity = controller.get()
        activity.findViewById<EditText>(R.id.ai_input).setText("某小店 15元")
        activity.findViewById<Button>(R.id.ai_submit).performClick()

        assertEquals("卡片展示计入分母", 1, snapshot().confirmShown)
        assertEquals("尚未保存", 0, snapshot().confirmSaved)

        activity.findViewById<Button>(R.id.ai_confirm).performClick()
        assertEquals("完成保存计入分子", 1, snapshot().confirmSaved)
        assertEquals("保存不算放弃", 0, snapshot().confirmAbandoned)
        assertEquals(1, snapshot().confirmShown)
        controller.pause().stop().destroy()
        assertEquals("已保存后离开不再计放弃", 0, snapshot().confirmAbandoned)
    }

    @Test
    fun leavingWithoutSavingCountsAsAbandonedButStaysInDenominator() {
        val controller = Robolectric.buildActivity(AiEntryActivity::class.java).setup()
        val activity = controller.get()
        activity.findViewById<EditText>(R.id.ai_input).setText("某小店 15元")
        activity.findViewById<Button>(R.id.ai_submit).performClick()
        assertEquals(1, snapshot().confirmShown)

        controller.pause().stop().destroy()
        assertEquals("未保存就离开 → 放弃单列", 1, snapshot().confirmAbandoned)
        assertEquals("放弃仍留在分母（展示次数不减）", 1, snapshot().confirmShown)
        assertEquals(0, snapshot().confirmSaved)
    }

    @Test
    fun reparseReplacesUnsavedCardAndCountsPreviousAsAbandoned() {
        val controller = Robolectric.buildActivity(AiEntryActivity::class.java).setup()
        val activity = controller.get()
        activity.findViewById<EditText>(R.id.ai_input).setText("某小店 15元")
        activity.findViewById<Button>(R.id.ai_submit).performClick()
        activity.findViewById<EditText>(R.id.ai_input).setText("某小店 18元")
        activity.findViewById<Button>(R.id.ai_submit).performClick()

        assertEquals("两次展示都在分母", 2, snapshot().confirmShown)
        assertEquals("第一张卡未保存被替换 → 放弃", 1, snapshot().confirmAbandoned)
        assertEquals(0, snapshot().confirmSaved)
        controller.pause().stop().destroy()
    }

    @Test
    fun aiErrorIsCountedSeparatelyAndNotInDenominator() {
        gatewayResult = GatewayResult.Failure("unavailable", "网络错误")
        val controller = Robolectric.buildActivity(AiEntryActivity::class.java).setup()
        val activity = controller.get()
        activity.findViewById<EditText>(R.id.ai_input).setText("某小店 15元")
        activity.findViewById<Button>(R.id.ai_submit).performClick()

        assertEquals("AI 不可用单独计数", 1, snapshot().aiError)
        assertEquals("error 态不计入 confirm 分母", 0, snapshot().confirmShown)
        assertEquals(0, snapshot().confirmSaved)
        assertEquals(0, snapshot().confirmAbandoned)
        controller.pause().stop().destroy()
    }
}

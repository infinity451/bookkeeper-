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
    fun backgroundingLockOrRotationDoesNotCountAsAbandoned() {
        val controller = Robolectric.buildActivity(AiEntryActivity::class.java).setup()
        val activity = controller.get()
        activity.findViewById<EditText>(R.id.ai_input).setText("某小店 15元")
        activity.findViewById<Button>(R.id.ai_submit).performClick()
        assertEquals(1, snapshot().confirmShown)

        // 退后台 / 锁屏 / 旋转：只走 onPause+onStop（+重建），不应结算放弃
        controller.pause().stop()
        assertEquals("退后台不得误计放弃", 0, snapshot().confirmAbandoned)
        controller.restart().start().resume()
        assertEquals("返回后仍不算放弃", 0, snapshot().confirmAbandoned)
        assertEquals(1, snapshot().confirmShown)

        // 返回后仍然可以保存 → 计入分子
        activity.findViewById<Button>(R.id.ai_confirm).performClick()
        assertEquals(1, snapshot().confirmSaved)
        assertEquals(0, snapshot().confirmAbandoned)
        assertEquals(1, snapshot().confirmShown)
        controller.pause().stop().destroy()
    }

    @Test
    fun finishingThePageWithUnsavedCardCountsAsAbandoned() {
        val controller = Robolectric.buildActivity(AiEntryActivity::class.java).setup()
        val activity = controller.get()
        activity.findViewById<EditText>(R.id.ai_input).setText("某小店 15元")
        activity.findViewById<Button>(R.id.ai_submit).performClick()
        assertEquals(1, snapshot().confirmShown)

        // 真正离开页面（返回键/离开 App → finish）
        activity.finish()
        controller.pause().stop().destroy()
        assertEquals("未保存就离开页面 → 放弃单列", 1, snapshot().confirmAbandoned)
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

    /** 恒等式：任何时刻 saved + abandoned ≤ shown（每次展示最终最多被结算一次）。 */
    @Test
    fun savedPlusAbandonedNeverExceedsShown() {
        val controller = Robolectric.buildActivity(AiEntryActivity::class.java).setup()
        val activity = controller.get()

        fun submit(text: String) {
            activity.findViewById<EditText>(R.id.ai_input).setText(text)
            activity.findViewById<Button>(R.id.ai_submit).performClick()
        }

        submit("某小店 15元")                     // shown=1
        controller.pause().stop()                  // 退后台：不结算
        controller.restart().start().resume()
        activity.findViewById<Button>(R.id.ai_confirm).performClick()  // saved=1
        submit("某小店 18元")                     // shown=2（上一张已保存，不重复结算）
        submit("某小店 20元")                     // shown=3, 上一张被替换 → abandoned=1
        controller.pause().stop()
        activity.finish()                          // 真正离开 → abandoned=2
        controller.destroy()

        val counters = snapshot()
        assertEquals(3, counters.confirmShown)
        assertEquals(1, counters.confirmSaved)
        assertEquals(2, counters.confirmAbandoned)
        assertEquals(
            "saved + abandoned ≤ shown 必须恒成立",
            true,
            counters.confirmSaved + counters.confirmAbandoned <= counters.confirmShown,
        )
    }
}

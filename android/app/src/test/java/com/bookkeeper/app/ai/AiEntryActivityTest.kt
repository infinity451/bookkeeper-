package com.bookkeeper.app.ai

import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import com.bookkeeper.app.R
import com.bookkeeper.app.core.ai.Gateway
import com.bookkeeper.app.core.ai.GatewayResult
import com.bookkeeper.app.core.ai.AiMode
import com.bookkeeper.app.core.ai.UserKeyStore
import com.bookkeeper.app.core.model.ClassificationSource
import com.bookkeeper.app.core.model.TxType
import com.bookkeeper.app.data.db.LedgerDao
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
import com.bookkeeper.app.data.prefs.SharedPreferencesDraftStore
import com.bookkeeper.app.ui.AiEntryActivity
import com.bookkeeper.app.ui.AiEntryDependencies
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
 * AI 首页 UI 端到端（Robolectric，无真机）：文字输入 → 解析 → 候选 → 确认 → 本地入账；
 * 以及草稿恢复。异步被替换为同步执行，保证确定性。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AiEntryActivityTest {

    private var gatewayResult: GatewayResult =
        GatewayResult.Ok("expense", "某小店", "买水", listOf("餐饮·外卖"))

    @Before
    fun setUp() {
        val context = RuntimeEnvironment.getApplication()
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
        context.getSharedPreferences(SharedPreferencesDraftStore.PREFS_NAME, 0).edit().clear().commit()
        AiEntryDependencies.asyncRunnerOverride = { it.run() }
        AiEntryDependencies.gatewayOverride = object : Gateway {
            override fun suggest(text: String, kind: TxType): GatewayResult = gatewayResult
        }
    }

    @After
    fun tearDown() {
        AiEntryDependencies.modeOverride = null
        AiEntryDependencies.gatewayOverride = null
        AiEntryDependencies.asyncRunnerOverride = null
        val context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences(UserKeyStore.PREFS_NAME, 0).edit().clear().commit()
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
        context.getSharedPreferences(SharedPreferencesDraftStore.PREFS_NAME, 0).edit().clear().commit()
    }

    @Test
    fun parsesThenConfirmsAndWritesToLocalDatabase() {
        val controller = Robolectric.buildActivity(AiEntryActivity::class.java).setup()
        val activity = controller.get()

        activity.findViewById<EditText>(R.id.ai_input).setText("某小店 15元")
        activity.findViewById<Button>(R.id.ai_submit).performClick()

        val candidates = activity.findViewById<LinearLayout>(R.id.ai_candidates)
        val takeout = (0 until candidates.childCount)
            .map { candidates.getChildAt(it) as Button }
            .first { it.text.toString() == "餐饮·外卖" }
        takeout.performClick()
        activity.findViewById<Button>(R.id.ai_confirm).performClick()

        assertEquals("已记账", activity.findViewById<TextView>(R.id.ai_status).text.toString())
        val dao = LedgerDao(LedgerDatabaseHelper(activity.applicationContext))
        val rows = dao.transactions()
        assertEquals(1, rows.size)
        assertEquals(1500L, rows.first().amountCents)
        assertEquals(ClassificationSource.MANUAL, rows.first().classificationSource)
        assertEquals("餐饮·外卖", dao.catalog().pathOf(rows.first().categoryId))
        controller.pause().stop().destroy()
    }

    /** 模式 B：首次使用 AI 且未配置 Key → 明确提示去配置，草稿保留，不联网。 */
    @Test
    fun userKeyModeWithoutKeyShowsConfigHintAndKeepsInput() {
        AiEntryDependencies.modeOverride = AiMode.USER_KEY
        AiEntryDependencies.gatewayOverride = null
        val context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences(UserKeyStore.PREFS_NAME, 0).edit().clear().commit()

        val controller = Robolectric.buildActivity(AiEntryActivity::class.java).setup()
        val activity = controller.get()
        activity.findViewById<EditText>(R.id.ai_input).setText("某小店 15元")
        activity.findViewById<Button>(R.id.ai_submit).performClick()

        assertTrue(
            "应提示去配置 Key",
            activity.findViewById<TextView>(R.id.ai_status).text.toString().contains("还没有配置"),
        )
        assertTrue(
            "应说明 Key 只存在本机",
            activity.findViewById<TextView>(R.id.ai_message).text.toString().contains("只保存在本机"),
        )
        assertEquals(
            "输入内容不得被清空",
            "某小店 15元",
            activity.findViewById<EditText>(R.id.ai_input).text.toString(),
        )
        controller.pause().stop().destroy()
    }

    @Test
    fun restoresDraftOnLaunch() {
        val context = RuntimeEnvironment.getApplication()
        SharedPreferencesDraftStore(context).save("草稿：午饭 30 元")
        val controller = Robolectric.buildActivity(AiEntryActivity::class.java).setup()
        val activity = controller.get()
        assertEquals("草稿：午饭 30 元", activity.findViewById<EditText>(R.id.ai_input).text.toString())
        assertTrue(activity.findViewById<TextView>(R.id.ai_status).text.toString().contains("草稿"))
        controller.pause().stop().destroy()
    }

    @Test
    fun gatewayFailureKeepsDraftAndAllowsManualCategory() {
        gatewayResult = GatewayResult.Failure("unavailable", "网络错误")
        val controller = Robolectric.buildActivity(AiEntryActivity::class.java).setup()
        val activity = controller.get()

        activity.findViewById<EditText>(R.id.ai_input).setText("某小店 15元")
        activity.findViewById<Button>(R.id.ai_submit).performClick()

        assertEquals("AI 暂不可用", activity.findViewById<TextView>(R.id.ai_status).text.toString())
        assertTrue(activity.findViewById<Button>(R.id.ai_manual).visibility == Button.VISIBLE)
        assertEquals("某小店 15元", SharedPreferencesDraftStore(activity.applicationContext).load())
        controller.pause().stop().destroy()
    }
}

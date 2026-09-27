package com.bookkeeper.app.ai

import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.view.View
import android.view.ViewGroup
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
import com.bookkeeper.app.ui.LedgerListActivity
import com.bookkeeper.app.ui.ManualEntryActivity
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
import org.robolectric.Shadows.shadowOf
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

    /**
     * 0.1.1 决策 18 / 24 / v4.1②：AI 记账页只保留「手动记账」「流水」与候选确认链路；
     * 导入 / 月报 / 预算 / 数据 / 查账 五个入口一律不得再出现。
     */
    @Test
    fun aiPageKeepsManualAndLedgerEntriesAndDropsTheRest() {
        val controller = Robolectric.buildActivity(AiEntryActivity::class.java).setup()
        val activity = controller.get()
        val labels = descendants(activity.findViewById(android.R.id.content))
            .filterIsInstance<TextView>()
            .map { it.text.toString() }

        assertTrue("应保留手动记账入口：$labels", labels.contains("手动选类目"))
        assertTrue("应保留流水入口：$labels", labels.contains("流水"))
        assertTrue("应保留候选确认入口：$labels", labels.contains("确认记账"))
        // 0.1.2 整改（F-P5-1）：一级导航接入后，「月报」「预算」以**底部 tab** 形式存在
        // （与设计一致，跳转口径同首页）；正文/操作区仍不得出现导入 / 数据 / 查账入口。
        assertTrue(
            "底部一级导航应有「月报」tab：$labels",
            activity.findViewById<View>(R.id.app_nav_report).visibility == View.VISIBLE,
        )
        assertTrue(
            "底部一级导航应有「预算」tab：$labels",
            activity.findViewById<View>(R.id.app_nav_budget).visibility == View.VISIBLE,
        )
        for (dropped in listOf("导入", "数据", "查账")) {
            assertFalse("AI 记账页不应再出现「$dropped」入口：$labels", labels.contains(dropped))
        }

        activity.findViewById<Button>(R.id.ai_nav_ledger).performClick()
        assertEquals(
            "「流水」入口应进入流水页",
            LedgerListActivity::class.java.name,
            shadowOf(activity).nextStartedActivity?.component?.className,
        )
        controller.pause().stop().destroy()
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

    /**
     * P4 修正：**手动记账必须始终可从「记」页进入**（AI 为主操作，手动记账是可靠的人工兜底），
     * 且原有 AI 链路（解析 / 手动选类目 / 确认记账）不受影响；点击进入既有 ManualEntryActivity。
     */
    @Test
    fun manualEntryIsAlwaysReachableFromRecordPage() {
        val controller = Robolectric.buildActivity(AiEntryActivity::class.java).setup()
        val activity = controller.get()
        val labels = descendants(activity.findViewById(android.R.id.content))
            .filterIsInstance<TextView>()
            .map { it.text.toString() }

        assertTrue("「记」页应存在手动记账入口：$labels", labels.contains("手动记账"))
        assertTrue("AI 主操作（解析）仍在：$labels", labels.contains("解析"))
        assertTrue("AI 候选的手动选类目仍在：$labels", labels.contains("手动选类目"))
        assertTrue("确认记账仍在：$labels", labels.contains("确认记账"))

        activity.findViewById<Button>(R.id.ai_manual_entry).performClick()
        assertEquals(
            "手动记账入口应进入既有手动记账页",
            ManualEntryActivity::class.java.name,
            shadowOf(activity).nextStartedActivity?.component?.className,
        )
        controller.pause().stop().destroy()
    }
}

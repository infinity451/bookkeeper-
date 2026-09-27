package com.bookkeeper.app.ui

import android.app.Activity
import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import com.bookkeeper.app.R
import com.bookkeeper.app.core.ai.AiMode
import com.bookkeeper.app.core.ai.UserKeyStore
import com.bookkeeper.app.core.security.BiometricGate
import com.bookkeeper.app.core.security.BiometricOutcome
import com.bookkeeper.app.core.security.LedgerLock
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * 隐私与安全（0.1.1 决策 24 / 25 之后）：只保留隐私边界 / 数据发送说明 / 生物识别锁 / 门禁计数。
 *
 * 导出 · 从文件恢复 · API Key 三处入口**全部迁出**（单一入口 / 单一落点），本页不得再出现；
 * 锁开关仍必须先通过生物识别验证（Stage 6.7 口径未改）。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SecurityUiTest {

    private val context: Context get() = RuntimeEnvironment.getApplication()

    @Before
    fun setUp() {
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
        context.getSharedPreferences(UserKeyStore.PREFS_NAME, 0).edit().clear().commit()
        AiEntryDependencies.modeOverride = null
        LedgerUiDependencies.asyncRunnerOverride = { it.run() }
        LedgerUiDependencies.biometricGateOverride = null
        LedgerUiDependencies.restoreConfirmOverride = null
        LedgerUiDependencies.backupFileOverride = null
        LedgerLock.setEnabled(context, false)
        LedgerLock.markUnlocked()
    }

    @After
    fun tearDown() {
        AiEntryDependencies.modeOverride = null
        context.getSharedPreferences(UserKeyStore.PREFS_NAME, 0).edit().clear().commit()
        LedgerUiDependencies.asyncRunnerOverride = null
        LedgerUiDependencies.biometricGateOverride = null
        LedgerUiDependencies.backupFileOverride = null
        LedgerUiDependencies.restoreConfirmOverride = null
        LedgerLock.setEnabled(context, false)
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
    }

    private class FakeGate(var outcome: BiometricOutcome = BiometricOutcome.SUCCESS) : BiometricGate {
        override fun isAvailable(context: Context) = true
        override fun authenticate(activity: Activity, onResult: (BiometricOutcome) -> Unit) =
            onResult(outcome)
    }

    private fun text(activity: SecurityActivity, id: Int): String =
        activity.findViewById<TextView>(id).text.toString()

    /** 递归收集页面内全部 View（用于断言"某类控件不存在"）。 */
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

    @Test
    fun privacyBoundaryIsStatedOnPage() {
        val controller = Robolectric.buildActivity(SecurityActivity::class.java).setup()
        val privacy = text(controller.get(), R.id.security_privacy)
        assertTrue("应明示账本只存本机", privacy.contains("只存本机"))
        assertTrue("应明示不做云备份/云同步", privacy.contains("不参与系统云备份"))
        assertTrue("应明示只在主动 AI 请求时发输入文本", privacy.contains("输入文本"))
        controller.pause().stop().destroy()
    }

    @Test
    fun lockToggleRequiresSuccessfulVerification() {
        LedgerUiDependencies.biometricGateOverride = FakeGate(BiometricOutcome.FAILED)
        var controller = Robolectric.buildActivity(SecurityActivity::class.java).setup()
        controller.get().findViewById<Button>(R.id.security_lock).performClick()
        assertFalse("验证失败不得启用锁", LedgerLock.isEnabled(context))
        assertTrue(
            "应提示未通过验证",
            text(controller.get(), R.id.security_status).contains("未通过验证"),
        )
        controller.pause().stop().destroy()

        LedgerUiDependencies.biometricGateOverride = FakeGate(BiometricOutcome.SUCCESS)
        controller = Robolectric.buildActivity(SecurityActivity::class.java).setup()
        controller.get().findViewById<Button>(R.id.security_lock).performClick()
        assertTrue("验证成功才启用锁", LedgerLock.isEnabled(context))
        assertTrue(text(controller.get(), R.id.security_status).contains("已启用生物识别锁"))
        controller.pause().stop().destroy()
    }

    @Test
    fun exportRestoreAndApiKeyEntriesAreGone() {
        AiEntryDependencies.modeOverride = AiMode.USER_KEY
        val controller = Robolectric.buildActivity(SecurityActivity::class.java).setup()
        val activity = controller.get()
        val views = descendants(activity.findViewById(android.R.id.content))

        assertTrue(
            "隐私与安全页不得再出现任何输入框（API Key 已迁到设置）",
            views.filterIsInstance<EditText>().isEmpty(),
        )
        val buttonTexts = views.filterIsInstance<Button>().map { it.text.toString() }
        assertTrue("不得再出现导出 / 恢复按钮：$buttonTexts", buttonTexts.none { it.contains("导出") })
        assertTrue("不得再出现导出 / 恢复按钮：$buttonTexts", buttonTexts.none { it.contains("恢复") })
        // 0.1.1 决策 24：本页也不承载导入入口（导入唯一入口 = 我的 → 导入 / 导出）。
        assertTrue("不得出现导入入口：$buttonTexts", buttonTexts.none { it.contains("导入") })
        assertTrue("锁按钮仍在：$buttonTexts", buttonTexts.any { it.contains("生物识别锁") })

        // 页面用文案指向新落点（避免用户找不到入口）。
        assertTrue(text(activity, R.id.security_import_export_moved).contains("我的 → 导入 / 导出"))
        val allTexts = views.filterIsInstance<TextView>().map { it.text.toString() }
        assertTrue(
            "应说明 API Key 的新落点",
            allTexts.any { it.contains("设置 → AI 设置") },
        )
        controller.pause().stop().destroy()
    }

    @Test
    fun aiModeIsReadOnlyExplanationNotAnEntry() {
        AiEntryDependencies.modeOverride = AiMode.USER_KEY
        var controller = Robolectric.buildActivity(SecurityActivity::class.java).setup()
        assertTrue(
            "模式 B 只读说明",
            text(controller.get(), R.id.security_ai_mode).contains("模式 B"),
        )
        controller.pause().stop().destroy()

        AiEntryDependencies.modeOverride = AiMode.GATEWAY
        controller = Robolectric.buildActivity(SecurityActivity::class.java).setup()
        assertTrue(
            "模式 A 只读说明",
            text(controller.get(), R.id.security_ai_mode).contains("模式 A"),
        )
        controller.pause().stop().destroy()
    }
}

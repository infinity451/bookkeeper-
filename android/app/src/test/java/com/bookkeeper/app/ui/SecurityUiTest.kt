package com.bookkeeper.app.ui

import android.app.Activity
import android.content.Context
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import com.bookkeeper.app.R
import com.bookkeeper.app.core.ai.AiMode
import com.bookkeeper.app.core.ai.UserKeyStore
import com.bookkeeper.app.core.backup.BackupService
import com.bookkeeper.app.core.model.PayMethod
import com.bookkeeper.app.core.model.TxType
import com.bookkeeper.app.core.security.BiometricGate
import com.bookkeeper.app.core.security.BiometricOutcome
import com.bookkeeper.app.core.security.LedgerLock
import com.bookkeeper.app.data.db.LedgerDao
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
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
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate

/**
 * 6.7 数据与安全页冒烟：导出只在点击后产生文件、恢复先确认再合并、
 * 恢复失败不改动账本、生物识别锁开关必须先通过验证。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SecurityUiTest {

    private val context: Context get() = RuntimeEnvironment.getApplication()
    private lateinit var backupFile: File

    @Before
    fun setUp() {
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
        context.getSharedPreferences(UserKeyStore.PREFS_NAME, 0).edit().clear().commit()
        AiEntryDependencies.modeOverride = null
        LedgerUiDependencies.asyncRunnerOverride = { it.run() }
        LedgerUiDependencies.biometricGateOverride = null
        LedgerUiDependencies.restoreConfirmOverride = null
        LedgerLock.setEnabled(context, false)
        LedgerLock.markUnlocked()
        backupFile = File(context.cacheDir, "backup-test.json")
        backupFile.delete()
        LedgerUiDependencies.backupFileOverride = backupFile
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
        backupFile.delete()
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
    }

    private class FakeGate(var outcome: BiometricOutcome = BiometricOutcome.SUCCESS) : BiometricGate {
        override fun isAvailable(context: Context) = true
        override fun authenticate(activity: Activity, onResult: (BiometricOutcome) -> Unit) =
            onResult(outcome)
    }

    private fun seedTransaction(remark: String) {
        val helper = LedgerDatabaseHelper(context)
        val dao = LedgerDao(helper)
        dao.insertTransaction(
            TxType.EXPENSE, 300, dao.catalog().leafByPath("餐饮·三餐")!!.id,
            LocalDate.of(2026, 9, 1), remark, PayMethod.WECHAT,
        )
        helper.close()
    }

    private fun countTransactions(): Int {
        val helper = LedgerDatabaseHelper(context)
        val count = LedgerDao(helper).countTransactions()
        helper.close()
        return count
    }

    private fun text(activity: SecurityActivity, id: Int): String =
        activity.findViewById<TextView>(id).text.toString()

    @Test
    fun exportWritesFileOnlyAfterClick() {
        seedTransaction("早饭")
        val controller = Robolectric.buildActivity(SecurityActivity::class.java).setup()
        val activity = controller.get()
        assertFalse("未点击时不应产生文件", backupFile.exists())

        activity.findViewById<Button>(R.id.security_export).performClick()
        assertTrue("点击后应产生导出文件", backupFile.exists())
        val document = BackupService.parse(backupFile.readText())
        assertEquals(1, document.transactions.size)
        assertTrue(text(activity, R.id.security_status).contains("已导出"))
        controller.pause().stop().destroy()
    }

    @Test
    fun restoreAsksForConfirmationThenMerges() {
        seedTransaction("早饭")
        val controller = Robolectric.buildActivity(SecurityActivity::class.java).setup()
        val activity = controller.get()
        activity.findViewById<Button>(R.id.security_export).performClick()
        val exported = backupFile.readText()
        controller.pause().stop().destroy()

        // 清空库（模拟新库/换机）
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
        assertEquals(0, countTransactions())

        val second = Robolectric.buildActivity(SecurityActivity::class.java).setup()
        val secondActivity = second.get()
        var confirmText: String? = null
        var decision: ((Boolean) -> Unit)? = null
        LedgerUiDependencies.restoreConfirmOverride = { message, callback ->
            confirmText = message
            decision = callback
        }
        secondActivity.findViewById<Button>(R.id.security_restore).performClick()

        assertTrue("恢复前必须给出确认文案", confirmText?.contains("交易 1 笔") == true)
        assertEquals("确认前不得写入任何数据", 0, countTransactions())
        decision!!.invoke(true)

        assertEquals("确认后应恢复数据", 1, countTransactions())
        assertTrue(
            "应展示恢复结果",
            text(secondActivity, R.id.security_status).contains("恢复完成"),
        )
        second.pause().stop().destroy()
        assertTrue(exported.isNotEmpty())
    }

    @Test
    fun canceledRestoreWritesNothing() {
        seedTransaction("早饭")
        val controller = Robolectric.buildActivity(SecurityActivity::class.java).setup()
        controller.get().findViewById<Button>(R.id.security_export).performClick()
        controller.pause().stop().destroy()
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)

        val second = Robolectric.buildActivity(SecurityActivity::class.java).setup()
        var decision: ((Boolean) -> Unit)? = null
        LedgerUiDependencies.restoreConfirmOverride = { _, callback -> decision = callback }
        second.get().findViewById<Button>(R.id.security_restore).performClick()
        decision!!.invoke(false)

        assertEquals(0, countTransactions())
        assertTrue(text(second.get(), R.id.security_status).contains("已取消"))
        second.pause().stop().destroy()
    }

    @Test
    fun failedRestoreKeepsLedgerIntact() {
        seedTransaction("早饭")
        backupFile.writeText("""{"format":"bookkeeper-backup","version":2,"transactions":[]}""")

        val controller = Robolectric.buildActivity(SecurityActivity::class.java).setup()
        controller.get().findViewById<Button>(R.id.security_restore).performClick()
        assertEquals("恢复失败不得改动账本", 1, countTransactions())
        assertTrue(
            "应明确报错",
            text(controller.get(), R.id.security_status).contains("恢复失败"),
        )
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
    fun privacyBoundaryIsStatedOnPage() {
        val controller = Robolectric.buildActivity(SecurityActivity::class.java).setup()
        val privacy = text(controller.get(), R.id.security_privacy)
        assertTrue("应明示账本只存本机", privacy.contains("只存本机"))
        assertTrue("应明示不做云备份/云同步", privacy.contains("不参与系统云备份"))
        assertTrue("应明示只在主动 AI 请求时发输入文本", privacy.contains("输入文本"))
        controller.pause().stop().destroy()
    }

    @Test
    fun userKeyModeShowsKeyEditorAndNeverDisplaysFullKey() {
        AiEntryDependencies.modeOverride = AiMode.USER_KEY
        val controller = Robolectric.buildActivity(SecurityActivity::class.java).setup()
        val activity = controller.get()

        assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.security_ai_key_box).visibility)
        assertTrue("应标明当前是模式 B", text(activity, R.id.security_ai_mode).contains("模式 B"))
        assertTrue(
            "未配置时应提示",
            text(activity, R.id.security_ai_key_status).contains("未配置"),
        )

        activity.findViewById<EditText>(R.id.security_ai_key_input).setText("sk-ui-test-9999")
        activity.findViewById<Button>(R.id.security_ai_key_save).performClick()
        val status = text(activity, R.id.security_ai_key_status)
        assertTrue("应显示已配置", status.contains("已配置"))
        assertTrue("只显示掩码", status.contains("****9999"))
        assertTrue("不得显示完整 Key", !status.contains("sk-ui-test-9999"))
        assertEquals("sk-ui-test-9999", UserKeyStore.load(context))

        activity.findViewById<Button>(R.id.security_ai_key_delete).performClick()
        assertEquals(null, UserKeyStore.load(context))
        assertTrue(text(activity, R.id.security_ai_key_status).contains("未配置"))
        controller.pause().stop().destroy()
    }

    @Test
    fun gatewayModeHidesUserKeyEditor() {
        AiEntryDependencies.modeOverride = AiMode.GATEWAY
        val controller = Robolectric.buildActivity(SecurityActivity::class.java).setup()
        val activity = controller.get()
        assertEquals(View.GONE, activity.findViewById<View>(R.id.security_ai_key_box).visibility)
        assertTrue("应标明当前是模式 A", text(activity, R.id.security_ai_mode).contains("模式 A"))
        controller.pause().stop().destroy()
    }
}

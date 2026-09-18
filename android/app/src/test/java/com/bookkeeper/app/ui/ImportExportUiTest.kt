package com.bookkeeper.app.ui

import android.content.Context
import android.view.View
import android.widget.TextView
import com.bookkeeper.app.R
import com.bookkeeper.app.core.backup.BackupService
import com.bookkeeper.app.core.model.PayMethod
import com.bookkeeper.app.core.model.TxType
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
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate

/**
 * 导入 / 导出页（0.1.1 决策 4 / 24）：**导入账单的唯一入口** + 导出账本 + 从文件恢复（合并）。
 *
 * 导出 / 恢复行为自 `SecurityActivity` 原样迁入（逻辑未改）：导出只在点击后产生文件、
 * 恢复先确认再合并、恢复失败不改动账本。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ImportExportUiTest {

    private val context: Context get() = RuntimeEnvironment.getApplication()
    private lateinit var backupFile: File

    @Before
    fun setUp() {
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
        LedgerUiDependencies.asyncRunnerOverride = { it.run() }
        LedgerUiDependencies.restoreConfirmOverride = null
        LedgerLock.setEnabled(context, false)
        LedgerLock.markUnlocked()
        backupFile = File(context.cacheDir, "import-export-test.json")
        backupFile.delete()
        LedgerUiDependencies.backupFileOverride = backupFile
    }

    @After
    fun tearDown() {
        LedgerUiDependencies.asyncRunnerOverride = null
        LedgerUiDependencies.backupFileOverride = null
        LedgerUiDependencies.restoreConfirmOverride = null
        LedgerLock.setEnabled(context, false)
        backupFile.delete()
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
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

    private fun text(activity: ImportExportActivity, id: Int): String =
        activity.findViewById<TextView>(id).text.toString()

    @Test
    fun importRowIsTheOnlyImportEntryAndOpensImportPage() {
        val controller = Robolectric.buildActivity(ImportExportActivity::class.java).setup()
        val activity = controller.get()
        activity.findViewById<View>(R.id.import_export_import_row).performClick()
        assertEquals(
            "「我的 → 导入 / 导出 → 导入账单」应进入导入页",
            ImportActivity::class.java.name,
            shadowOf(activity).nextStartedActivity?.component?.className,
        )
        controller.pause().stop().destroy()
    }

    @Test
    fun exportWritesFileOnlyAfterClick() {
        seedTransaction("早饭")
        val controller = Robolectric.buildActivity(ImportExportActivity::class.java).setup()
        val activity = controller.get()
        assertFalse("未点击时不应产生文件", backupFile.exists())

        activity.findViewById<View>(R.id.import_export_export).performClick()
        assertTrue("点击后应产生导出文件", backupFile.exists())
        val document = BackupService.parse(backupFile.readText())
        assertEquals(1, document.transactions.size)
        assertTrue(text(activity, R.id.import_export_status).contains("已导出"))
        controller.pause().stop().destroy()
    }

    @Test
    fun restoreAsksForConfirmationThenMerges() {
        seedTransaction("早饭")
        var controller = Robolectric.buildActivity(ImportExportActivity::class.java).setup()
        controller.get().findViewById<View>(R.id.import_export_export).performClick()
        controller.pause().stop().destroy()

        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
        assertEquals(0, countTransactions())

        controller = Robolectric.buildActivity(ImportExportActivity::class.java).setup()
        var confirmText: String? = null
        var decision: ((Boolean) -> Unit)? = null
        LedgerUiDependencies.restoreConfirmOverride = { message, callback ->
            confirmText = message
            decision = callback
        }
        controller.get().findViewById<View>(R.id.import_export_restore).performClick()

        assertTrue("恢复前必须给出确认文案", confirmText?.contains("交易 1 笔") == true)
        assertEquals("确认前不得写入任何数据", 0, countTransactions())
        decision!!.invoke(true)
        assertEquals("确认后应恢复数据", 1, countTransactions())
        assertTrue(
            "应展示恢复结果",
            text(controller.get(), R.id.import_export_status).contains("恢复完成"),
        )
        controller.pause().stop().destroy()
    }

    @Test
    fun canceledRestoreWritesNothing() {
        seedTransaction("早饭")
        var controller = Robolectric.buildActivity(ImportExportActivity::class.java).setup()
        controller.get().findViewById<View>(R.id.import_export_export).performClick()
        controller.pause().stop().destroy()
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)

        controller = Robolectric.buildActivity(ImportExportActivity::class.java).setup()
        var decision: ((Boolean) -> Unit)? = null
        LedgerUiDependencies.restoreConfirmOverride = { _, callback -> decision = callback }
        controller.get().findViewById<View>(R.id.import_export_restore).performClick()
        decision!!.invoke(false)

        assertEquals(0, countTransactions())
        assertTrue(text(controller.get(), R.id.import_export_status).contains("已取消"))
        controller.pause().stop().destroy()
    }

    @Test
    fun failedRestoreKeepsLedgerIntact() {
        seedTransaction("早饭")
        backupFile.writeText("""{"format":"bookkeeper-backup","version":2,"transactions":[]}""")

        val controller = Robolectric.buildActivity(ImportExportActivity::class.java).setup()
        controller.get().findViewById<View>(R.id.import_export_restore).performClick()
        assertEquals("恢复失败不得改动账本", 1, countTransactions())
        assertTrue(
            "应明确报错",
            text(controller.get(), R.id.import_export_status).contains("恢复失败"),
        )
        controller.pause().stop().destroy()
    }
}

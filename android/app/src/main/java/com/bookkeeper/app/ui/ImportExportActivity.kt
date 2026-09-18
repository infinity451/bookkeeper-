package com.bookkeeper.app.ui

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.bookkeeper.app.R
import com.bookkeeper.app.core.backup.BackupService
import com.bookkeeper.app.core.gate.GateCounters
import com.bookkeeper.app.data.db.LedgerDao
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

/**
 * 导入 / 导出（0.1.1 决策 4 / 24）：**导入账单的唯一入口** + 导出账本到文件 + 从文件恢复（合并）。
 *
 * 导出/恢复逻辑自 `SecurityActivity` 原样迁入（决策 24：隐私与安全页不再承载导出 / 恢复）；
 * 边界不变：导出只在用户点击后产生本机文件（系统文件选择器或测试注入路径）；不做系统分享 / 云上传 /
 * 自动备份；恢复前必须确认，失败不改动原账本（服务层单事务保证）。
 */
class ImportExportActivity : AppCompatActivity() {

    private val executor = Executors.newSingleThreadExecutor()
    private val runAsync: (Runnable) -> Unit =
        LedgerUiDependencies.asyncRunnerOverride ?: { executor.execute(it) }

    private lateinit var helper: LedgerDatabaseHelper
    private lateinit var dao: LedgerDao
    private lateinit var statusView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (LedgerLockGate.interceptIfLocked(this)) return
        setContentView(R.layout.activity_import_export)
        helper = LedgerDatabaseHelper(applicationContext)
        dao = LedgerDao(helper)
        findViewById<View>(R.id.page_back).setOnClickListener { finish() }

        val content = findViewById<LinearLayout>(R.id.import_export_rows)

        SettingRows.sectionTitle(this, content, getString(R.string.import_export_group_import))
        val importCard = SettingRows.card(this, content, topMarginDp = 0)
        SettingRows.row(
            this, importCard, getString(R.string.import_export_import),
            getString(R.string.import_export_import_desc),
            id = R.id.import_export_import_row,
            onClick = { startActivity(Intent(this, ImportActivity::class.java)) },
        )

        SettingRows.sectionTitle(this, content, getString(R.string.import_export_group_data))
        val dataCard = SettingRows.card(this, content, topMarginDp = 0)
        SettingRows.row(
            this, dataCard, getString(R.string.security_export),
            id = R.id.import_export_export, onClick = { startExport() },
        )
        SettingRows.row(
            this, dataCard, getString(R.string.security_restore),
            id = R.id.import_export_restore, dividerBefore = true, onClick = { startRestore() },
        )
        SettingRows.note(this, content, getString(R.string.import_export_note))

        statusView = TextView(this).apply {
            id = R.id.import_export_status
            // 状态反馈统一为 UI 2.0 的说明文字口径（12sp muted），位置与既有页面一致。
            textSize = 12f
            setTextColor(ContextCompat.getColor(this@ImportExportActivity, R.color.muted))
            setPadding(
                SettingRows.dp(this@ImportExportActivity, 4),
                SettingRows.dp(this@ImportExportActivity, 12),
                SettingRows.dp(this@ImportExportActivity, 4),
                0,
            )
        }
        content.addView(statusView)
    }

    override fun onDestroy() {
        super.onDestroy()
        executor.shutdown()
        if (this::helper.isInitialized) helper.close()
    }

    // ---------------- 导出 ----------------

    private fun startExport() {
        val injected = LedgerUiDependencies.backupFileOverride
        if (injected != null) {
            writeExport { injected.writeText(it) }
            return
        }
        val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.ROOT).format(Date())
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/json"
            putExtra(Intent.EXTRA_TITLE, "bookkeeper-backup-$stamp.json")
        }
        startActivityForResult(intent, REQUEST_CREATE)
    }

    private fun writeExport(write: (String) -> Unit) {
        statusView.text = getString(R.string.security_status_exporting)
        runAsync {
            val result = runCatching {
                val export = BackupService.export(
                    dao,
                    dao.catalog(),
                    SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT).format(Date()),
                    // 门禁计数（仅 4 个整数）：随用户主动导出一起交给 Reviewer 核对；不做任何上传。
                    GateCounters.snapshot(this).toJson(),
                )
                write(export.json)
                export
            }
            runOnUiThread {
                result.fold(
                    onSuccess = {
                        statusView.text = getString(
                            R.string.security_export_done, it.transactions, it.rules, it.budgets,
                        )
                    },
                    onFailure = {
                        statusView.text = getString(
                            R.string.security_export_failed, it.message ?: "",
                        )
                    },
                )
            }
        }
    }

    // ---------------- 恢复 ----------------

    private fun startRestore() {
        val injected = LedgerUiDependencies.backupFileOverride
        if (injected != null) {
            readBackup { injected.readText() }
            return
        }
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/json"
        }
        startActivityForResult(intent, REQUEST_OPEN)
    }

    private fun readBackup(read: () -> String) {
        statusView.text = getString(R.string.security_status_reading)
        runAsync {
            val result = runCatching {
                val document = BackupService.parse(read())
                document to BackupService.preview(dao, dao.catalog(), document)
            }
            runOnUiThread {
                result.fold(
                    onSuccess = { (document, preview) ->
                        val message = getString(
                            R.string.security_restore_confirm,
                            preview.exportedAt,
                            preview.transactions,
                            preview.duplicateTransactions,
                            preview.unknownCategoryTransactions,
                            preview.rules,
                            preview.unknownCategoryRules,
                            preview.budgets,
                            preview.unknownCategoryBudgets,
                        )
                        val onDecision: (Boolean) -> Unit = { confirmed ->
                            if (confirmed) {
                                applyRestore(document)
                            } else {
                                statusView.text = getString(R.string.security_restore_cancelled)
                            }
                        }
                        // 恢复前必须确认：确认为用户显式动作（真实路径为系统对话框）。
                        val confirm = LedgerUiDependencies.restoreConfirmOverride
                        if (confirm != null) {
                            confirm(message, onDecision)
                        } else {
                            AlertDialog.Builder(this)
                                .setTitle(R.string.security_restore_confirm_title)
                                .setMessage(message)
                                .setPositiveButton(R.string.security_restore_apply) { _, _ ->
                                    onDecision(true)
                                }
                                .setNegativeButton(R.string.security_restore_cancel) { _, _ ->
                                    onDecision(false)
                                }
                                .show()
                        }
                    },
                    onFailure = {
                        statusView.text = getString(
                            R.string.security_restore_failed, it.message ?: "",
                        )
                    },
                )
            }
        }
    }

    private fun applyRestore(document: BackupService.BackupDocument) {
        runAsync {
            val result = runCatching { BackupService.restore(dao, dao.catalog(), document) }
            runOnUiThread {
                result.fold(
                    onSuccess = {
                        statusView.text = getString(
                            R.string.security_restore_done,
                            it.addedTransactions,
                            it.skippedDuplicateTransactions,
                            it.skippedUnknownCategoryTransactions,
                            it.upsertedRules,
                            it.appliedBudgets,
                        )
                    },
                    onFailure = {
                        statusView.text = getString(
                            R.string.security_restore_failed, it.message ?: "",
                        )
                    },
                )
            }
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data
        if (resultCode != Activity.RESULT_OK || uri == null) {
            statusView.text = getString(R.string.security_restore_cancelled)
            return
        }
        when (requestCode) {
            REQUEST_CREATE -> writeExport { text ->
                contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) }
                    ?: throw IllegalStateException("无法写入所选文件")
            }
            REQUEST_OPEN -> readBackup {
                contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
                    ?: throw IllegalStateException("无法读取所选文件")
            }
        }
    }

    companion object {
        private const val REQUEST_CREATE = 7001
        private const val REQUEST_OPEN = 7002
    }
}

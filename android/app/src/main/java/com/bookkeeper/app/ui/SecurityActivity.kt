package com.bookkeeper.app.ui

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.bookkeeper.app.R
import com.bookkeeper.app.core.ai.AiMode
import com.bookkeeper.app.core.ai.UserKeyStore
import com.bookkeeper.app.core.backup.BackupService
import com.bookkeeper.app.core.gate.GateCounters
import com.bookkeeper.app.core.security.BiometricGate
import com.bookkeeper.app.core.security.BiometricOutcome
import com.bookkeeper.app.core.security.LedgerLock
import com.bookkeeper.app.core.security.SystemFingerprintGate
import com.bookkeeper.app.data.db.LedgerDao
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

/**
 * 数据与安全（Stage 6.7）：用户主动导出 / 从备份文件恢复（合并）/ 生物识别锁开关。
 *
 * 边界：导出只在用户点击后产生本地文件（系统文件选择器或测试注入路径）；
 * 不做系统分享、云上传、自动备份；恢复前必须确认，且失败不改动原账本（服务层单事务保证）。
 */
class SecurityActivity : AppCompatActivity() {

    private val executor = Executors.newSingleThreadExecutor()
    private val runAsync: (Runnable) -> Unit =
        LedgerUiDependencies.asyncRunnerOverride ?: { executor.execute(it) }
    private val gate: BiometricGate =
        LedgerUiDependencies.biometricGateOverride ?: SystemFingerprintGate()

    private lateinit var helper: LedgerDatabaseHelper
    private lateinit var dao: LedgerDao
    private lateinit var statusView: TextView
    private lateinit var lockButton: Button
    private lateinit var lockNote: TextView
    private lateinit var gateCountersView: TextView
    private lateinit var aiModeView: TextView
    private lateinit var aiKeyBox: View
    private lateinit var aiKeyInput: EditText
    private lateinit var aiKeyStatus: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (LedgerLockGate.interceptIfLocked(this)) return
        setContentView(R.layout.activity_security)
        helper = LedgerDatabaseHelper(applicationContext)
        dao = LedgerDao(helper)

        statusView = findViewById(R.id.security_status)
        lockButton = findViewById(R.id.security_lock)
        lockNote = findViewById(R.id.security_lock_note)
        gateCountersView = findViewById(R.id.security_gate_counters)
        aiModeView = findViewById(R.id.security_ai_mode)
        aiKeyBox = findViewById(R.id.security_ai_key_box)
        aiKeyInput = findViewById(R.id.security_ai_key_input)
        aiKeyStatus = findViewById(R.id.security_ai_key_status)
        findViewById<Button>(R.id.security_export).setOnClickListener { startExport() }
        findViewById<Button>(R.id.security_restore).setOnClickListener { startRestore() }
        lockButton.setOnClickListener { toggleLock() }
        bindAiKey()
        renderLock()
        renderGateCounters()
        renderAiMode()
    }

    override fun onDestroy() {
        super.onDestroy()
        executor.shutdown()
        helper.close()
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

    // ---------------- 生物识别锁 ----------------

    private fun toggleLock() {
        val enabled = LedgerLock.isEnabled(this)
        if (!enabled && !gate.isAvailable(this)) {
            statusView.text = getString(R.string.security_lock_unavailable)
            return
        }
        gate.authenticate(this) { outcome ->
            runOnUiThread {
                when (outcome) {
                    BiometricOutcome.SUCCESS -> {
                        LedgerLock.setEnabled(this, !enabled)
                        if (!enabled) LedgerLock.markUnlocked()
                        renderLock()
                        statusView.text = getString(
                            if (enabled) R.string.security_lock_disabled
                            else R.string.security_lock_enabled,
                        )
                    }
                    BiometricOutcome.FAILED ->
                        statusView.text = getString(R.string.security_lock_failed)
                    BiometricOutcome.CANCELED ->
                        statusView.text = getString(R.string.security_lock_canceled)
                    BiometricOutcome.UNAVAILABLE ->
                        statusView.text = getString(R.string.security_lock_unavailable)
                    BiometricOutcome.ERROR ->
                        statusView.text = getString(R.string.security_lock_failed)
                }
            }
        }
    }

    private fun renderLock() {
        val enabled = LedgerLock.isEnabled(this)
        lockButton.text = getString(
            if (enabled) R.string.security_lock_disable else R.string.security_lock_enable,
        )
        lockNote.text = getString(
            if (enabled) R.string.security_lock_enabled else R.string.security_lock_note,
        )
    }

    /** 门禁计数展示（只读；仅数量，不含任何账务内容）。 */
    private fun renderGateCounters() {
        val counters = GateCounters.snapshot(this)
        gateCountersView.text = getString(R.string.security_gate_counters_label) + "\n" +
            getString(
                R.string.security_gate_counters_value,
                counters.confirmShown,
                counters.confirmSaved,
                counters.confirmAbandoned,
                counters.aiError,
            )
    }

    /**
     * AI 接入模式的只读展示 + 用户自带 Key 的维护（**仅模式 B 显示**）。
     * Key 只在本机保存与读取：不上传、不经过网关、不进账本、不进导出文件，也不显示完整值。
     */
    private fun bindAiKey() {
        findViewById<Button>(R.id.security_ai_key_save).setOnClickListener {
            UserKeyStore.save(this, aiKeyInput.text.toString())
            aiKeyInput.setText("")
            statusView.text = getString(R.string.security_ai_key_saved)
            renderAiKeyStatus()
        }
        findViewById<Button>(R.id.security_ai_key_delete).setOnClickListener {
            UserKeyStore.clear(this)
            aiKeyInput.setText("")
            statusView.text = getString(R.string.security_ai_key_deleted)
            renderAiKeyStatus()
        }
    }

    private fun renderAiMode() {
        val userKeyMode = AiProviders.mode() == AiMode.USER_KEY
        aiModeView.text = getString(
            if (userKeyMode) R.string.security_ai_mode_user_key
            else R.string.security_ai_mode_gateway,
        )
        aiKeyBox.visibility = if (userKeyMode) View.VISIBLE else View.GONE
        if (userKeyMode) renderAiKeyStatus()
    }

    private fun renderAiKeyStatus() {
        val masked = UserKeyStore.masked(this)
        aiKeyStatus.text = if (masked == null) {
            getString(R.string.security_ai_key_status_none)
        } else {
            getString(R.string.security_ai_key_status_set, masked)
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

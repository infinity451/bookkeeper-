package com.bookkeeper.app.ui

import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.widget.Button
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.bookkeeper.app.R
import com.bookkeeper.app.core.classify.BuiltinRuleRepository
import com.bookkeeper.app.core.classify.UserRuleMatch
import com.bookkeeper.app.core.importing.AlipayParser
import com.bookkeeper.app.core.importing.ImportPreview
import com.bookkeeper.app.core.importing.ImportService
import com.bookkeeper.app.core.importing.WechatParser
import com.bookkeeper.app.core.model.ImportRecord
import com.bookkeeper.app.data.db.LedgerDao
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
import java.io.File
import java.math.BigDecimal
import java.util.concurrent.Executors

/**
 * Stage 6.3 账单导入：选择微信 xlsx / 支付宝 csv → 解析预览（收支/重复/待分类）→ 确认单事务入库 / 取消。
 * 确认前不写任何数据；解析失败给可读错误且零写入；预览数字全部来自 ImportService（UI 零计算）。
 */
class ImportActivity : AppCompatActivity() {

    private val executor = Executors.newSingleThreadExecutor()
    private val runAsync: (Runnable) -> Unit = LedgerUiDependencies.asyncRunnerOverride ?: { executor.execute(it) }
    private lateinit var helper: LedgerDatabaseHelper
    private lateinit var dao: LedgerDao
    private var records: List<ImportRecord> = emptyList()

    private lateinit var fileView: TextView
    private lateinit var summaryView: TextView
    private lateinit var statusView: TextView
    private lateinit var confirmButton: Button
    private lateinit var cancelButton: Button

    private val picker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) handleUri(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Stage 6.7 门禁：启用生物识别锁且未验证时，不进账本页面。
        if (LedgerLockGate.interceptIfLocked(this)) return
        setContentView(R.layout.activity_import)
        helper = LedgerDatabaseHelper(applicationContext)
        dao = LedgerDao(helper)

        fileView = findViewById(R.id.import_file)
        summaryView = findViewById(R.id.import_summary)
        statusView = findViewById(R.id.import_status)
        confirmButton = findViewById(R.id.import_confirm)
        cancelButton = findViewById(R.id.import_cancel)

        findViewById<Button>(R.id.import_pick).setOnClickListener {
            val override = LedgerUiDependencies.importFileOverride
            if (override != null) {
                handleFile(override, LedgerUiDependencies.importPlatformOverride ?: detectPlatform(override.name))
            } else {
                picker.launch(arrayOf("*/*"))
            }
        }
        confirmButton.isEnabled = false
        confirmButton.setOnClickListener { confirmImport() }
        cancelButton.setOnClickListener {
            records = emptyList()
            summaryView.text = ""
            statusView.text = getString(R.string.import_cancelled)
            confirmButton.isEnabled = false
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        executor.shutdown()
        // 门禁拦截时 onCreate 提前返回，helper 可能未初始化。
        if (this::helper.isInitialized) helper.close()
    }

    private fun handleUri(uri: Uri) {
        val name = displayName(uri)
        val platform = detectPlatform(name)
        statusView.text = getString(R.string.import_parsing)
        runAsync {
            val file = File(cacheDir, "import-${System.currentTimeMillis()}.${if (platform == "wechat") "xlsx" else "csv"}")
            val result = runCatching {
                contentResolver.openInputStream(uri)!!.use { input ->
                    file.outputStream().use { output -> input.copyTo(output) }
                }
                parseFile(file, platform)
            }
            runOnUiThread {
                result.fold(
                    onSuccess = { preview(it, name) },
                    onFailure = {
                        records = emptyList()
                        confirmButton.isEnabled = false
                        summaryView.text = ""
                        statusView.text = getString(R.string.import_error, it.message ?: "")
                    },
                )
            }
        }
    }

    private fun handleFile(file: File, platform: String) {
        statusView.text = getString(R.string.import_parsing)
        runAsync {
            val result = runCatching { parseFile(file, platform) }
            runOnUiThread {
                result.fold(
                    onSuccess = { preview(it, file.name) },
                    onFailure = {
                        records = emptyList()
                        confirmButton.isEnabled = false
                        summaryView.text = ""
                        statusView.text = getString(R.string.import_error, it.message ?: "")
                    },
                )
            }
        }
    }

    private fun parseFile(file: File, platform: String): ImportPreview {
        val parsed = if (platform == "wechat") {
            WechatParser.parse(file)
        } else {
            AlipayParser.parseText(AlipayParser.decode(file.readBytes()))
        }
        records = parsed
        val rules = BuiltinRuleRepository.load(assets)
        val userRules = dao.userRules().map { UserRuleMatch(it.merchantToken, it.categoryId) }
        return ImportService.preview(dao.catalog(), rules, userRules, dao.existingTransactions(), parsed)
    }

    private fun preview(preview: ImportPreview, name: String) {
        fileView.text = getString(R.string.import_file, name)
        val lines = listOf(
            getString(R.string.import_total, preview.total),
            getString(R.string.import_expense, preview.expenseN, yuan(preview.expenseSumCents)),
            getString(R.string.import_income, preview.incomeN, yuan(preview.incomeSumCents)),
            getString(R.string.import_duplicate, preview.duplicateN, yuan(preview.duplicateSumCents)),
            getString(R.string.import_pending, preview.pendingN),
        )
        summaryView.text = lines.joinToString("\n")
        statusView.text = getString(R.string.import_ready)
        confirmButton.isEnabled = true
    }

    private fun confirmImport() {
        if (records.isEmpty()) return
        confirmButton.isEnabled = false
        statusView.text = getString(R.string.import_importing)
        runAsync {
            val result = runCatching {
                ImportService.importRecords(
                    dao, dao.catalog(), BuiltinRuleRepository.load(assets),
                    dao.userRules().map { UserRuleMatch(it.merchantToken, it.categoryId) },
                    records, dao.existingTransactions(),
                )
            }
            runOnUiThread {
                result.fold(
                    onSuccess = {
                        statusView.text = getString(R.string.import_done, it.imported, it.skipped)
                        records = emptyList()
                        summaryView.text = ""
                    },
                    onFailure = { statusView.text = getString(R.string.import_error, it.message ?: "") },
                )
            }
        }
    }

    private fun displayName(uri: Uri): String {
        contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index >= 0 && cursor.moveToFirst()) return cursor.getString(index) ?: ""
        }
        return uri.lastPathSegment ?: ""
    }

    private fun detectPlatform(name: String): String {
        val lower = name.lowercase()
        return if (lower.endsWith(".xlsx") || name.contains("微信")) "wechat" else "alipay"
    }

    private fun yuan(cents: Long): String =
        "¥" + BigDecimal(cents).movePointLeft(2).stripTrailingZeros().toPlainString()
}

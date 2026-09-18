package com.bookkeeper.app.ui

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.bookkeeper.app.R
import com.bookkeeper.app.core.category.CategoryCatalog
import com.bookkeeper.app.core.model.TransactionPage
import com.bookkeeper.app.core.model.TransactionRecord
import com.bookkeeper.app.core.model.TxType
import com.bookkeeper.app.core.transaction.TransactionService
import com.bookkeeper.app.data.db.LedgerDao
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
import java.time.LocalDate
import java.util.concurrent.Executors

/** Stage 6.3 流水列表：分页（每页 20）+ 日期闭区间/类目/类型筛选 + 编辑/删除 + 入口按钮。 */
class LedgerListActivity : AppCompatActivity() {

    private val executor = Executors.newSingleThreadExecutor()
    private val runAsync: (Runnable) -> Unit = LedgerUiDependencies.asyncRunnerOverride ?: { executor.execute(it) }
    private lateinit var helper: LedgerDatabaseHelper
    private lateinit var dao: LedgerDao
    private lateinit var catalog: CategoryCatalog

    private lateinit var startInput: EditText
    private lateinit var endInput: EditText
    private lateinit var typeSpinner: Spinner
    private lateinit var categorySpinner: Spinner
    private lateinit var rowsView: LinearLayout
    private lateinit var statusView: TextView
    private lateinit var pageView: TextView
    private var page = 1
    private var lastPage = 1
    private var categoryIds: List<String?> = listOf(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Stage 6.7 门禁：启用生物识别锁且未验证时，不进账本页面。
        if (LedgerLockGate.interceptIfLocked(this)) return
        setContentView(R.layout.activity_ledger_list)
        helper = LedgerDatabaseHelper(applicationContext)
        dao = LedgerDao(helper)
        catalog = dao.catalog()

        startInput = findViewById(R.id.filter_start)
        endInput = findViewById(R.id.filter_end)
        typeSpinner = findViewById(R.id.filter_type)
        categorySpinner = findViewById(R.id.filter_category)
        rowsView = findViewById(R.id.list_rows)
        statusView = findViewById(R.id.list_status)
        pageView = findViewById(R.id.list_page)

        typeSpinner.adapter = ArrayAdapter(
            this, android.R.layout.simple_spinner_dropdown_item,
            listOf(getString(R.string.filter_all), getString(R.string.ai_type_expense), getString(R.string.ai_type_income)),
        )
        val categoryLabels = mutableListOf(getString(R.string.filter_all))
        val ids = mutableListOf<String?>(null)
        for (leaf in catalog.allLeaves) {
            categoryLabels.add(catalog.pathOf(leaf.id) ?: leaf.name)
            ids.add(leaf.id)
        }
        categoryIds = ids
        categorySpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, categoryLabels)

        findViewById<Button>(R.id.filter_apply).setOnClickListener { page = 1; load() }
        findViewById<Button>(R.id.list_prev).setOnClickListener { if (page > 1) { page--; load() } }
        findViewById<Button>(R.id.list_next).setOnClickListener { if (page < lastPage) { page++; load() } }
        findViewById<Button>(R.id.list_add).setOnClickListener {
            startActivity(Intent(this, ManualEntryActivity::class.java))
        }
        // 0.1.1 决策 18 / 24：本页不再提供导入入口（导入唯一入口 = 我的 → 导入 / 导出）；
        // 右上角只承载查账入口（流水搜索本轮不做，见决策 21）。
        findViewById<TextView>(R.id.list_ask).setOnClickListener {
            startActivity(Intent(this, AskActivity::class.java))
        }
    }

    override fun onResume() {
        super.onResume()
        load()
    }

    override fun onDestroy() {
        super.onDestroy()
        executor.shutdown()
        // 门禁拦截时 onCreate 提前返回，helper 可能未初始化。
        if (this::helper.isInitialized) helper.close()
    }

    private fun load() {
        val start = parseDate(startInput.text.toString())
        val end = parseDate(endInput.text.toString())
        val txType = when (typeSpinner.selectedItemPosition) {
            1 -> TxType.EXPENSE
            2 -> TxType.INCOME
            else -> null
        }
        val categoryId = categoryIds.getOrNull(categorySpinner.selectedItemPosition)
        statusView.text = getString(R.string.list_loading)
        runAsync {
            val result = TransactionService.listTransactions(dao, start, end, categoryId, txType, page)
            runOnUiThread { render(result) }
        }
    }

    private fun render(result: TransactionPage) {
        lastPage = result.pages
        page = result.page
        rowsView.removeAllViews()
        statusView.text = getString(R.string.list_summary, result.total, result.page, result.pages)
        pageView.text = "${result.page} / ${result.pages}"
        for (tx in result.items) {
            rowsView.addView(rowView(tx))
        }
        if (result.items.isEmpty()) {
            val empty = TextView(this)
            empty.text = getString(R.string.list_empty)
            rowsView.addView(empty)
        }
    }

    private fun rowView(tx: TransactionRecord): LinearLayout {
        val path = catalog.pathOf(tx.categoryId) ?: "?"
        val typeText = if (tx.txType == TxType.INCOME) getString(R.string.ai_type_income) else getString(R.string.ai_type_expense)
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 16, 0, 16)
        }
        val label = TextView(this)
        label.text = "${tx.txDate} ｜ $typeText ${yuan(tx.amountCents)} ｜ $path ｜ ${tx.remark.orEmpty()}"
        label.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        label.setOnClickListener { openEditor(tx.id) }
        container.addView(label)
        val delete = Button(this)
        delete.text = getString(R.string.list_delete)
        delete.setOnClickListener { confirmDelete(tx.id) }
        container.addView(delete)
        return container
    }

    private fun openEditor(id: String) {
        startActivity(
            Intent(this, ManualEntryActivity::class.java)
                .putExtra(ManualEntryActivity.EXTRA_TX_ID, id)
        )
    }

    private fun confirmDelete(id: String) {
        AlertDialog.Builder(this)
            .setMessage(R.string.list_delete_confirm)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                runAsync {
                    TransactionService.deleteTransaction(dao, id)
                    runOnUiThread { load() }
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun parseDate(text: String): LocalDate? =
        text.trim().takeIf { it.isNotEmpty() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    private fun yuan(cents: Long): String =
        "¥" + java.math.BigDecimal(cents).movePointLeft(2).stripTrailingZeros().toPlainString()
}

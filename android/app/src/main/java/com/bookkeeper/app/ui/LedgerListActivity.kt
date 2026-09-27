package com.bookkeeper.app.ui

import android.app.AlertDialog
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.bookkeeper.app.R
import com.bookkeeper.app.core.category.CategoryCatalog
import com.bookkeeper.app.core.model.TransactionPage
import com.bookkeeper.app.core.model.TransactionRecord
import com.bookkeeper.app.core.model.TxType
import com.bookkeeper.app.core.money.MoneyText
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
        // 一级导航（F-012-1）：月报 ｜ 流水 ｜ 记 ｜ 预算 ｜ 我的。
        BottomNav.bind(this, BottomNav.Tab.LEDGER)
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

    /**
     * P4 UI 2.0 流水卡片：类目图标 + 标题（备注 / 叶子类目）+ 副标题（日期 ｜ 一级类目）+ 金额 + 删除。
     * 卡片整体可点（进编辑页），删除按钮独立；数据与口径全部来自既有 `TransactionService` 分页结果。
     */
    private fun rowView(tx: TransactionRecord): LinearLayout {
        val top = catalog.topOf(tx.categoryId)
        val leaf = catalog.node(tx.categoryId)
        val title = tx.remark?.takeIf { it.isNotBlank() }
            ?: leaf?.name
            ?: getString(R.string.home_tx_unclassified)
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = ContextCompat.getDrawable(context, R.drawable.bg_card)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            isClickable = true
            isFocusable = true
            setOnClickListener { openEditor(tx.id) }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(8) }
        }
        // 0.1.2 设计基线：行首色块按类目着色（与 Home 最近流水同一映射）
        val visuals = CategoryVisuals.forRow(top?.name, tx.txType == TxType.INCOME)
        container.addView(
            ImageView(this).apply {
                background = ContextCompat.getDrawable(context, R.drawable.bg_icon_circle)
                backgroundTintList = ColorStateList.valueOf(color(visuals.tileRes))
                setImageResource(iconFor(top?.name, tx.txType))
                setColorFilter(color(visuals.iconRes))
                val size = dp(38)
                setPadding(dp(8), dp(8), dp(8), dp(8))
                layoutParams = LinearLayout.LayoutParams(size, size)
            },
        )
        val texts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1f,
            ).apply { marginStart = dp(12) }
        }
        texts.addView(
            TextView(this).apply {
                text = title
                // 0.1.2 设计基线：行标题 13sp bold / 副标题 11sp muted
                textSize = 13f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(color(R.color.ink))
            },
        )
        texts.addView(
            TextView(this).apply {
                text = getString(
                    R.string.ledger_row_subtitle,
                    tx.txDate.toString(),
                    top?.name ?: getString(R.string.home_tx_unclassified),
                )
                textSize = 11f
                setTextColor(color(R.color.muted))
            },
        )
        container.addView(texts)
        container.addView(
            TextView(this).apply {
                // Amount Spec §13：交易金额统一带方向（`+ ¥800` / `- ¥28`）。
                text = MoneyText.signed(
                    if (tx.txType == TxType.INCOME) tx.amountCents else -tx.amountCents,
                )
                textSize = 13f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(color(if (tx.txType == TxType.INCOME) R.color.primary else R.color.ink))
            },
        )
        container.addView(
            Button(this).apply {
                text = getString(R.string.list_delete)
                textSize = 12f
                isAllCaps = false
                setTextColor(color(R.color.danger))
                background = ContextCompat.getDrawable(context, R.drawable.bg_button_secondary)
                minimumWidth = 0
                minimumHeight = 0
                setPadding(dp(10), 0, dp(10), 0)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    dp(32),
                ).apply { marginStart = dp(8) }
                setOnClickListener { confirmDelete(tx.id) }
            },
        )
        return container
    }

    private fun color(resId: Int): Int = ContextCompat.getColor(this, resId)

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    /** 与首页同一套类目图标口径（仅展示用，不参与任何计算）。 */
    private fun iconFor(topName: String?, type: TxType): Int = when {
        type == TxType.INCOME -> R.drawable.ic_cat_income
        topName == "餐饮" -> R.drawable.ic_cat_dining
        topName == "交通出行" -> R.drawable.ic_cat_transport
        topName == "购物消费" -> R.drawable.ic_cat_shopping
        topName == "居住缴费" -> R.drawable.ic_cat_home
        topName == "娱乐休闲" -> R.drawable.ic_cat_fun
        topName == "医疗健康" -> R.drawable.ic_cat_health
        topName == "学习工作" -> R.drawable.ic_cat_study
        topName == "人情往来" -> R.drawable.ic_cat_social
        else -> R.drawable.ic_cat_other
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

}

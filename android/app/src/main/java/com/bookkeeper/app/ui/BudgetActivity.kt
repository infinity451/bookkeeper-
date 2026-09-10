package com.bookkeeper.app.ui

import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.bookkeeper.app.R
import com.bookkeeper.app.core.ai.GatewayConfig
import com.bookkeeper.app.core.ai.HttpGatewayClient
import com.bookkeeper.app.core.budget.AdviceClient
import com.bookkeeper.app.core.budget.BudgetProgress
import com.bookkeeper.app.core.budget.BudgetScope
import com.bookkeeper.app.core.budget.BudgetService
import com.bookkeeper.app.core.budget.GatewayAdviceClient
import com.bookkeeper.app.core.model.CategoryNode
import com.bookkeeper.app.core.model.TxType
import com.bookkeeper.app.core.money.AmountParser
import com.bookkeeper.app.data.db.LedgerDao
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
import java.time.LocalDate
import java.util.concurrent.Executors

/**
 * Stage 6.5 预算 + 建议页。
 *
 * 数字全部来自 [BudgetService]（UI 零计算，只做分→元文本格式化）：
 * 总/分类预算设置、当月进度（已支出/剩余/使用率/超支）、悬空预算标记；
 * 建议按钮按用户显式点击触发，走既有 Gateway（只发聚合摘要、只回文字、不改账务）。
 */
class BudgetActivity : AppCompatActivity() {

    private val executor = Executors.newSingleThreadExecutor()
    private val runAsync: (Runnable) -> Unit =
        LedgerUiDependencies.asyncRunnerOverride ?: { executor.execute(it) }
    private lateinit var helper: LedgerDatabaseHelper
    private lateinit var dao: LedgerDao
    private lateinit var expenseTops: List<CategoryNode>

    private val adviceClient: AdviceClient =
        LedgerUiDependencies.budgetAdviceClientOverride ?: GatewayAdviceClient(
            HttpGatewayClient(
                GatewayConfig(
                    AiEntryDependencies.DEFAULT_BASE_URL,
                    AiEntryDependencies.DEFAULT_GATEWAY_TOKEN,
                )
            )
        )

    private lateinit var statusView: TextView
    private lateinit var monthView: TextView
    private lateinit var totalInput: EditText
    private lateinit var categoryInput: EditText
    private lateinit var categorySpinner: Spinner
    private lateinit var progressView: TextView
    private lateinit var categoriesView: TextView
    private lateinit var orphansView: TextView
    private lateinit var adviceView: TextView
    private lateinit var adviceButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Stage 6.7 门禁：启用生物识别锁且未验证时，不进账本页面。
        if (LedgerLockGate.interceptIfLocked(this)) return
        setContentView(R.layout.activity_budget)
        helper = LedgerDatabaseHelper(applicationContext)
        dao = LedgerDao(helper)
        expenseTops = dao.catalog().tops.filter { it.kind.wire == TxType.EXPENSE.wire }

        statusView = findViewById(R.id.budget_status)
        monthView = findViewById(R.id.budget_month)
        totalInput = findViewById(R.id.budget_total_input)
        categoryInput = findViewById(R.id.budget_category_input)
        categorySpinner = findViewById(R.id.budget_category)
        progressView = findViewById(R.id.budget_progress)
        categoriesView = findViewById(R.id.budget_categories)
        orphansView = findViewById(R.id.budget_orphans)
        adviceView = findViewById(R.id.budget_advice_text)
        adviceButton = findViewById(R.id.budget_advice_button)

        categorySpinner.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            expenseTops.map { it.name },
        )
        findViewById<Button>(R.id.budget_save_total).setOnClickListener { saveTotal() }
        findViewById<Button>(R.id.budget_save_category).setOnClickListener { saveCategory() }
        adviceButton.setOnClickListener { requestAdvice() }
        refresh()
    }

    override fun onDestroy() {
        super.onDestroy()
        executor.shutdown()
        // 门禁拦截时 onCreate 提前返回，helper 可能未初始化。
        if (this::helper.isInitialized) helper.close()
    }

    private fun saveTotal() {
        val cents = parseAmount(totalInput) ?: return
        runAsync {
            val result = runCatching {
                BudgetService.setBudget(dao, dao.catalog(), BudgetScope.TOTAL, cents, null)
            }
            runOnUiThread {
                result.fold(
                    onSuccess = {
                        statusView.text = getString(R.string.budget_saved)
                        totalInput.setText("")
                        refresh()
                    },
                    onFailure = { statusView.text = it.message ?: getString(R.string.manual_error_save) },
                )
            }
        }
    }

    private fun saveCategory() {
        val top = expenseTops.getOrNull(categorySpinner.selectedItemPosition) ?: return
        val cents = parseAmount(categoryInput) ?: return
        runAsync {
            val result = runCatching {
                BudgetService.setBudget(dao, dao.catalog(), BudgetScope.CATEGORY, cents, top.id)
            }
            runOnUiThread {
                result.fold(
                    onSuccess = {
                        statusView.text = getString(R.string.budget_saved)
                        categoryInput.setText("")
                        refresh()
                    },
                    onFailure = { statusView.text = it.message ?: getString(R.string.manual_error_save) },
                )
            }
        }
    }

    /** 金额输入统一走冻结的确定性解析器（最多两位小数、必须 > 0，不静默舍入）。 */
    private fun parseAmount(input: EditText): Long? = runCatching {
        AmountParser.parse(input.text.toString())
    }.getOrElse {
        statusView.text = it.message
        null
    }

    private fun refresh() {
        statusView.text = getString(R.string.budget_loading)
        val today = LedgerUiDependencies.todayOverride ?: LocalDate.now()
        runAsync {
            val result = runCatching {
                BudgetService.budgetProgress(dao, dao.catalog(), today)
            }
            runOnUiThread {
                result.fold(
                    onSuccess = {
                        render(it)
                        statusView.text = ""
                    },
                    onFailure = { statusView.text = it.message ?: getString(R.string.manual_error_save) },
                )
            }
        }
    }

    private fun render(progress: BudgetProgress) {
        monthView.text = getString(R.string.budget_month_label, progress.month, progress.asOf)
        val total = progress.total
        progressView.text = if (total == null) {
            getString(R.string.budget_no_total)
        } else {
            getString(
                R.string.budget_total_line,
                yuan(total.budgetCents),
                yuan(total.spentCents),
                yuan(total.remainingCents),
                usage(total.usagePct),
            ) + if (total.over) getString(R.string.budget_over_suffix) else ""
        }

        categoriesView.text = buildString {
            appendLine(getString(R.string.budget_categories_title))
            if (progress.categories.isEmpty()) {
                appendLine(getString(R.string.budget_no_categories))
            } else {
                progress.categories.forEach { item ->
                    append(getString(
                        R.string.budget_category_line,
                        item.categoryName.orEmpty(),
                        yuan(item.budgetCents),
                        yuan(item.spentCents),
                        yuan(item.remainingCents),
                        usage(item.usagePct),
                    ))
                    if (item.over) append(getString(R.string.budget_over_suffix))
                    appendLine()
                }
            }
        }

        orphansView.text = progress.orphans.joinToString("\n") {
            getString(R.string.budget_orphan_line, yuan(it.budgetCents))
        }
    }

    private fun requestAdvice() {
        adviceButton.isEnabled = false
        adviceView.text = getString(R.string.budget_advice_loading)
        val today = LedgerUiDependencies.todayOverride ?: LocalDate.now()
        runAsync {
            val result = runCatching {
                BudgetService.budgetAdvice(dao, dao.catalog(), today, adviceClient)
            }
            runOnUiThread {
                adviceButton.isEnabled = true
                result.fold(
                    onSuccess = { advice ->
                        adviceView.text = when (advice.status) {
                            "ok" -> getString(R.string.budget_advice_heading) + "\n" +
                                advice.advice.orEmpty()
                            "empty" -> getString(R.string.budget_advice_empty)
                            else -> getString(
                                R.string.budget_advice_error, advice.error ?: advice.errorCode.orEmpty(),
                            )
                        }
                    },
                    onFailure = {
                        adviceView.text =
                            getString(R.string.budget_advice_error, it.message ?: "")
                    },
                )
            }
        }
    }

    /** 分 → 元文本（显示用，口径与 Web `_yuan_text` 一致）。 */
    private fun yuan(cents: Long): String = "¥" + BudgetService.yuan(cents)

    private fun usage(pct: Double?): String =
        if (pct == null) getString(R.string.budget_usage_na) else BudgetService.formatG(pct) + "%"
}

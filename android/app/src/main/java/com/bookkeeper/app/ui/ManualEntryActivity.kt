package com.bookkeeper.app.ui

import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.bookkeeper.app.R
import com.bookkeeper.app.core.classify.BuiltinRuleRepository
import com.bookkeeper.app.core.classify.UserRuleMatch
import com.bookkeeper.app.core.model.CategoryNode
import com.bookkeeper.app.core.model.PayMethod
import com.bookkeeper.app.core.model.TxType
import com.bookkeeper.app.core.money.AmountParser
import com.bookkeeper.app.core.money.MoneyText
import com.bookkeeper.app.core.transaction.TransactionService
import com.bookkeeper.app.data.db.LedgerDao
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
import com.bookkeeper.app.data.prefs.LocalPrefs
import java.time.LocalDate
import java.util.concurrent.Executors

/** Stage 6.3 手动记账：新增/编辑（校验与 source 口径由 TransactionService 统一负责）。 */
class ManualEntryActivity : AppCompatActivity() {

    private val executor = Executors.newSingleThreadExecutor()
    private val runAsync: (Runnable) -> Unit = LedgerUiDependencies.asyncRunnerOverride ?: { executor.execute(it) }
    private lateinit var helper: LedgerDatabaseHelper
    private lateinit var dao: LedgerDao
    private var editingId: String? = null
    private var leaves: List<CategoryNode> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Stage 6.7 门禁：启用生物识别锁且未验证时，不进账本页面。
        if (LedgerLockGate.interceptIfLocked(this)) return
        setContentView(R.layout.activity_manual_entry)
        helper = LedgerDatabaseHelper(applicationContext)
        dao = LedgerDao(helper)
        val catalog = dao.catalog()

        editingId = intent.getStringExtra(EXTRA_TX_ID)
        val title = findViewById<TextView>(R.id.manual_title)
        val amountInput = findViewById<EditText>(R.id.manual_amount)
        val dateInput = findViewById<EditText>(R.id.manual_date)
        val remarkInput = findViewById<EditText>(R.id.manual_remark)
        val typeSpinner = findViewById<Spinner>(R.id.manual_type)
        val categorySpinner = findViewById<Spinner>(R.id.manual_category)
        val paySpinner = findViewById<Spinner>(R.id.manual_pay)
        val autoCheck = findViewById<CheckBox>(R.id.manual_auto)
        val status = findViewById<TextView>(R.id.manual_status)
        // P4：页头返回（与系统返回键同为 finish，不新增跳转关系）。
        findViewById<TextView>(R.id.manual_back).setOnClickListener { finish() }

        typeSpinner.adapter = ArrayAdapter(
            this, android.R.layout.simple_spinner_dropdown_item,
            listOf(getString(R.string.ai_type_expense), getString(R.string.ai_type_income)),
        )
        paySpinner.adapter = ArrayAdapter(
            this, android.R.layout.simple_spinner_dropdown_item,
            PayMethod.entries.map { it.wire },
        )
        // 0.1.1 决策 23：新建时支付方式初始选中项 = 本机「默认支付方式」（未设置 → 现金）。
        // 编辑既有流水不套用该设置，按原值回填（见下方编辑分支）。
        if (editingId == null) {
            paySpinner.setSelection(
                PayMethod.entries.indexOf(LocalPrefs.defaultPayMethod(this)).coerceAtLeast(0),
            )
        }
        dateInput.setText(LocalDate.now().toString())

        fun refreshCategories() {
            val kind = if (typeSpinner.selectedItemPosition == 1) TxType.INCOME else TxType.EXPENSE
            leaves = catalog.allLeaves.filter { it.kind.wire == kind.wire }
            categorySpinner.adapter = ArrayAdapter(
                this, android.R.layout.simple_spinner_dropdown_item,
                leaves.map { catalog.pathOf(it.id) ?: it.name },
            )
        }
        refreshCategories()
        typeSpinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: android.view.View?, position: Int, id: Long) {
                refreshCategories()
            }
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
        }

        if (editingId != null) {
            title.text = getString(R.string.manual_title_edit)
            typeSpinner.isEnabled = false
            val tx = dao.transaction(editingId!!)
            if (tx != null) {
                // Amount Spec：整数不带 .00；输入框保持可直接解析的纯数字形态。
                amountInput.setText(MoneyText.input(tx.amountCents))
                dateInput.setText(tx.txDate.toString())
                remarkInput.setText(tx.remark.orEmpty())
                typeSpinner.setSelection(if (tx.txType == TxType.INCOME) 1 else 0)
                refreshCategories()
                val index = leaves.indexOfFirst { it.id == tx.categoryId }
                if (index >= 0) categorySpinner.setSelection(index)
                val payIndex = PayMethod.entries.indexOfFirst { it.wire == tx.payMethod.wire }
                if (payIndex >= 0) paySpinner.setSelection(payIndex)
            }
        }

        findViewById<Button>(R.id.manual_save).setOnClickListener {
            val txType = if (typeSpinner.selectedItemPosition == 1) TxType.INCOME else TxType.EXPENSE
            val category = leaves.getOrNull(categorySpinner.selectedItemPosition)?.id
            val payMethod = if (txType == TxType.INCOME) {
                PayMethod.OTHER
            } else {
                PayMethod.entries.getOrElse(paySpinner.selectedItemPosition) { PayMethod.OTHER }
            }
            val method = if (autoCheck.isChecked) "auto" else "manual"
            val date = runCatching { LocalDate.parse(dateInput.text.toString().trim()) }.getOrNull()
            if (date == null) {
                status.text = getString(R.string.manual_error_date)
                return@setOnClickListener
            }
            val amount = runCatching { AmountParser.parse(amountInput.text.toString()) }.getOrElse {
                status.text = it.message
                return@setOnClickListener
            }
            status.text = getString(R.string.manual_saving)
            runAsync {
                val rules = BuiltinRuleRepository.load(assets)
                val userRules = dao.userRules().map { UserRuleMatch(it.merchantToken, it.categoryId) }
                val result = runCatching {
                    if (editingId == null) {
                        TransactionService.createTransaction(
                            dao, catalog, rules, userRules, amount, txType, date,
                            remarkInput.text.toString().trim().ifEmpty { null },
                            classificationMethod = method, categoryId = category,
                            fallbackCategoryId = category, payMethod = payMethod,
                        )
                    } else {
                        TransactionService.updateTransaction(
                            dao, catalog, rules, userRules, editingId!!, amount, date,
                            remarkInput.text.toString().trim().ifEmpty { null },
                            payMethod = payMethod, classificationMethod = method, categoryId = category,
                        )
                    }
                }
                runOnUiThread {
                    result.fold(
                        onSuccess = {
                            status.text = getString(R.string.manual_saved)
                            finish()
                        },
                        onFailure = { status.text = it.message ?: getString(R.string.manual_error_save) },
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        executor.shutdown()
        // 门禁拦截时 onCreate 提前返回，helper 可能未初始化。
        if (this::helper.isInitialized) helper.close()
    }

    companion object {
        const val EXTRA_TX_ID = "tx_id"
    }
}

package com.bookkeeper.app.ui

import android.app.AlertDialog
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.bookkeeper.app.R
import com.bookkeeper.app.core.ai.AiCandidate
import com.bookkeeper.app.core.ai.AiEntryController
import com.bookkeeper.app.core.ai.AiParseState
import com.bookkeeper.app.core.ai.AiStatus
import com.bookkeeper.app.core.classify.BuiltinRuleRepository
import com.bookkeeper.app.core.classify.UserRuleMatch
import com.bookkeeper.app.core.gate.GateCounters
import com.bookkeeper.app.core.ai.UserKeyStore
import com.bookkeeper.app.core.balance.BalanceService
import com.bookkeeper.app.core.model.TxType
import com.bookkeeper.app.data.db.LedgerDao
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
import com.bookkeeper.app.data.prefs.SharedPreferencesDraftStore
import java.util.concurrent.Executors

/**
 * Stage 6.2 AI 记账入口（文字输入）。
 *
 * 交互：输入一句 → 本地解析金额/日期 +（必要时）网关理解 → 三态卡片 → 确认入账。
 * confirm 卡片 ≤2 步：选类目（或直接用默认/未分类）→ 确认记账。
 * 网关失败：明确报错、保留草稿、可手动选类目继续（不猜分类）。
 * DB/网络均在工作线程执行；仅 SharedPreferences 草稿在主线程读写。
 */
class AiEntryActivity : AppCompatActivity() {

    private val executor = Executors.newSingleThreadExecutor()
    private val runAsync: (Runnable) -> Unit = AiEntryDependencies.asyncRunnerOverride ?: { executor.execute(it) }
    private lateinit var helper: LedgerDatabaseHelper
    private lateinit var dao: LedgerDao
    private lateinit var controller: AiEntryController
    private lateinit var draftStore: SharedPreferencesDraftStore

    private lateinit var input: EditText
    private lateinit var submitButton: Button
    private lateinit var confirmButton: Button
    private lateinit var manualButton: Button
    private lateinit var statusView: TextView
    private lateinit var summaryView: TextView
    private lateinit var messageView: TextView
    private lateinit var candidatesView: LinearLayout
    private lateinit var balanceView: TextView
    private lateinit var balanceAdjustButton: Button

    private var state: AiParseState? = null
    private var selectedCategoryId: String? = null
    private var unclassifiedSelected = false
    /** 当前是否有一张"未保存"的 confirm 卡片（用于门禁计数：展示/保存/放弃）。 */
    private var pendingConfirmCard = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Stage 6.7 门禁：启用生物识别锁且未验证时，不进账本页面。
        if (LedgerLockGate.interceptIfLocked(this)) return
        setContentView(R.layout.activity_ai_entry)

        helper = LedgerDatabaseHelper(applicationContext)
        dao = LedgerDao(helper)
        draftStore = SharedPreferencesDraftStore(applicationContext)
        controller = AiEntryController(
            catalog = dao.catalog(),
            rules = BuiltinRuleRepository.load(assets),
            gateway = AiEntryDependencies.gateway(applicationContext),
            userRulesProvider = {
                dao.userRules().map { UserRuleMatch(it.merchantToken, it.categoryId) }
            },
            draftStore = draftStore,
        )

        input = findViewById(R.id.ai_input)
        submitButton = findViewById(R.id.ai_submit)
        confirmButton = findViewById(R.id.ai_confirm)
        manualButton = findViewById(R.id.ai_manual)
        statusView = findViewById(R.id.ai_status)
        summaryView = findViewById(R.id.ai_summary)
        messageView = findViewById(R.id.ai_message)
        candidatesView = findViewById(R.id.ai_candidates)
        balanceView = findViewById(R.id.ai_balance)
        balanceAdjustButton = findViewById(R.id.ai_balance_adjust)

        submitButton.setOnClickListener { submit() }
        confirmButton.setOnClickListener { confirm() }
        manualButton.setOnClickListener { pickCategoryManually() }
        balanceAdjustButton.setOnClickListener { adjustBalance() }
        findViewById<Button>(R.id.ai_nav_ledger).setOnClickListener {
            startActivity(android.content.Intent(this, LedgerListActivity::class.java))
        }
        findViewById<Button>(R.id.ai_nav_import).setOnClickListener {
            startActivity(android.content.Intent(this, ImportActivity::class.java))
        }
        findViewById<Button>(R.id.ai_nav_report).setOnClickListener {
            startActivity(android.content.Intent(this, ReportActivity::class.java))
        }
        findViewById<Button>(R.id.ai_nav_budget).setOnClickListener {
            startActivity(android.content.Intent(this, BudgetActivity::class.java))
        }
        findViewById<Button>(R.id.ai_nav_ask).setOnClickListener {
            startActivity(android.content.Intent(this, AskActivity::class.java))
        }
        findViewById<Button>(R.id.ai_nav_security).setOnClickListener {
            startActivity(android.content.Intent(this, SecurityActivity::class.java))
        }
        renderIdle()
        renderBalance()
        // 草稿恢复放在 renderIdle 之后，避免状态提示被覆盖（离线不丢输入）。
        draftStore.load()?.takeIf { it.isNotBlank() }?.let {
            input.setText(it)
            statusView.text = getString(R.string.ai_draft_restored)
        }
    }

    override fun onPause() {
        super.onPause()
        // 门禁拦截（未通过生物识别验证）时 onCreate 提前返回，控件尚未初始化。
        if (!this::input.isInitialized || !this::draftStore.isInitialized) return
        val text = input.text.toString()
        if (text.isNotBlank()) draftStore.save(text)
        // 注意：这里**不**结算"放弃"——退后台/锁屏/旋转都会走 onPause，
        // 用户回来仍可能保存；误计会污染门禁计数（见 onDestroy 的结算条件）。
    }

    override fun onResume() {
        super.onResume()
        // 回到首页时刷新余额（其它页面可能增删改过交易）。
        if (this::balanceView.isInitialized) renderBalance()
    }

    override fun onDestroy() {
        super.onDestroy()
        executor.shutdown()
        // 门禁计数：只有**真正离开这个页面**（finish，例如返回键/离开 App）且卡片仍未保存，
        // 才计入"放弃"（仍留在分母内）。普通生命周期切换（退后台/锁屏/旋转/跳转其它页面）
        // 不结算，避免把"回来还能保存"的卡片误记为放弃。
        if (isFinishing && pendingConfirmCard) {
            GateCounters.recordConfirmAbandoned(this)
            pendingConfirmCard = false
        }
        // 门禁拦截时 onCreate 提前返回，helper 可能未初始化。
        if (this::helper.isInitialized) helper.close()
    }

    private fun submit() {
        val text = input.text.toString()
        if (text.isBlank()) {
            statusView.text = getString(R.string.ai_empty_input)
            return
        }
        // 模式 B（用户自带 Key）：首次使用 AI 时若未配置 Key，明确提示去配置（草稿保留，不影响非 AI 功能）。
        if (AiProviders.usesUserKeyDirectly() && !UserKeyStore.hasKey(this)) {
            statusView.text = getString(R.string.ai_need_key)
            messageView.text = getString(R.string.ai_need_key_detail)
            return
        }
        setBusy(true, getString(R.string.ai_parsing))
        runAsync {
            val parsed = controller.parse(text)
            runOnUiThread { render(parsed) }
        }
    }

    private fun confirm() {
        val current = state ?: return
        val chosen = if (unclassifiedSelected) null else selectedCategoryId
        setBusy(true, getString(R.string.ai_saving))
        runAsync {
            val result = controller.confirm(current, chosen, dao)
            runOnUiThread {
                setBusy(false, null)
                if (result.ok) {
                    GateCounters.recordConfirmSaved(this)
                    pendingConfirmCard = false
                    input.setText("")
                    state = null
                    clearCards()
                    statusView.text = getString(R.string.ai_saved)
                    renderBalance()
                } else {
                    messageView.text = result.error ?: getString(R.string.ai_save_failed)
                }
            }
        }
    }

    private fun render(parsed: AiParseState) {
        state = parsed
        setBusy(false, null)
        candidatesView.removeAllViews()
        selectedCategoryId = parsed.candidates
            .firstOrNull { it.isDefault && it.categoryId != null }?.categoryId
        unclassifiedSelected = false

        val amount = parsed.amountCents
        val parts = mutableListOf<String>()
        if (amount != null) parts.add("${getString(R.string.ai_amount_label)} ${yuan(amount)}")
        parsed.txDate?.let { parts.add("${getString(R.string.ai_date_label)} $it") }
        parts.add(if (parsed.txType == TxType.INCOME) getString(R.string.ai_type_income) else getString(R.string.ai_type_expense))
        parsed.dateNote?.let { parts.add(it) }
        summaryView.text = parts.joinToString(" ｜ ")
        messageView.text = parsed.error

        // 门禁计数（只记数量；§4.1 口径）：成功/待确认态展示 confirm 卡片 → 计入分母；
        // 上一张卡未保存就被替换 → 计入"放弃"（仍在分母内）；AI 不可用 → 单独计数（不进分母）。
        if (parsed.status == AiStatus.ERROR) {
            GateCounters.recordAiError(this)
        }
        val cardShown = parsed.status == AiStatus.SUCCESS ||
            (parsed.status == AiStatus.CONFIRM && parsed.need == com.bookkeeper.app.core.ai.AiNeed.CATEGORY)
        if (cardShown) {
            if (pendingConfirmCard) GateCounters.recordConfirmAbandoned(this)
            GateCounters.recordConfirmShown(this)
            pendingConfirmCard = true
        }

        when (parsed.status) {
            AiStatus.SUCCESS -> {
                statusView.text = getString(R.string.ai_status_success)
                renderCandidates(parsed.candidates)
                confirmButton.visibility = Button.VISIBLE
                manualButton.visibility = Button.VISIBLE
            }
            AiStatus.CONFIRM -> {
                statusView.text = getString(R.string.ai_status_confirm)
                if (parsed.need == com.bookkeeper.app.core.ai.AiNeed.CATEGORY) {
                    renderCandidates(parsed.candidates)
                    confirmButton.visibility = Button.VISIBLE
                    manualButton.visibility = Button.VISIBLE
                } else {
                    confirmButton.visibility = Button.GONE
                    manualButton.visibility = Button.GONE
                }
            }
            AiStatus.ERROR -> {
                statusView.text = getString(R.string.ai_status_error)
                // 网关不可用但金额已本地确定 → 仍可手动选类目完成记账（不猜分类）。
                val canManual = amount != null && amount > 0
                confirmButton.visibility = if (canManual) Button.VISIBLE else Button.GONE
                manualButton.visibility = if (canManual) Button.VISIBLE else Button.GONE
            }
        }
        updateConfirmEnabled()
    }

    private fun renderCandidates(candidates: List<AiCandidate>) {
        for (candidate in candidates) {
            candidatesView.addView(candidateButton(candidate))
        }
        // 始终提供显式"未分类"（宁缺勿错；落方向兜底叶子）。
        candidatesView.addView(
            candidateButton(
                AiCandidate(
                    categoryId = null,
                    categoryPath = getString(R.string.ai_unclassified),
                    source = com.bookkeeper.app.core.model.ClassificationSource.UNCLASSIFIED,
                    isDefault = false,
                    isUnclassified = true,
                )
            )
        )
    }

    private fun candidateButton(candidate: AiCandidate): Button {
        val button = Button(this)
        button.text = candidate.categoryPath ?: getString(R.string.ai_unclassified)
        button.isAllCaps = false
        button.tag = candidate
        button.setOnClickListener {
            selectedCategoryId = candidate.categoryId
            unclassifiedSelected = candidate.isUnclassified
            highlight(candidate)
            updateConfirmEnabled()
        }
        return button
    }

    private fun highlight(selected: AiCandidate) {
        for (index in 0 until candidatesView.childCount) {
            val child = candidatesView.getChildAt(index) as? Button ?: continue
            child.alpha = if (child.tag == selected) 1.0f else 0.55f
        }
    }

    private fun updateConfirmEnabled() {
        confirmButton.isEnabled = state?.status == AiStatus.SUCCESS ||
            selectedCategoryId != null || unclassifiedSelected
    }

    private fun pickCategoryManually() {
        val current = state ?: return
        val catalog = dao.catalog()
        val leaves = catalog.allLeaves
            .filter { it.kind.wire == current.txType.wire }
            .map { catalog.pathOf(it.id) ?: it.name }
        AlertDialog.Builder(this)
            .setTitle(R.string.ai_pick_category)
            .setItems(leaves.toTypedArray()) { _, which ->
                selectedCategoryId =
                    catalog.allLeaves.filter { it.kind.wire == current.txType.wire }[which].id
                unclassifiedSelected = false
                messageView.text = getString(R.string.ai_manual_selected, leaves[which])
                updateConfirmEnabled()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun renderIdle() {
        statusView.text = getString(R.string.ai_ready)
        summaryView.text = ""
        messageView.text = ""
        candidatesView.removeAllViews()
        confirmButton.visibility = Button.GONE
        manualButton.visibility = Button.GONE
    }

    /** 首页余额展示（只读展示 + 调整入口；数字来自 BalanceService，UI 不做计算）。 */
    private fun renderBalance() {
        val cents = BalanceService.currentCents(dao)
        balanceView.text = getString(
            R.string.home_balance_label,
            if (cents == null) getString(R.string.home_balance_unset) else yuan(cents),
        )
    }

    /** 调整余额对话框（用户自己维护的当前可用金额）。 */
    private fun adjustBalance() {
        val input = EditText(this).apply {
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL or
                android.text.InputType.TYPE_NUMBER_FLAG_SIGNED
            hint = getString(R.string.home_balance_hint)
            BalanceService.currentCents(dao)?.let {
                setText(java.math.BigDecimal(it).movePointLeft(2).toPlainString())
            }
        }
        android.app.AlertDialog.Builder(this)
            .setTitle(R.string.home_balance_title)
            .setMessage(R.string.home_balance_note)
            .setView(input)
            .setPositiveButton(R.string.manual_save) { _, _ -> applyBalanceInput(input.text.toString()) }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    /**
     * 应用用户输入的余额（供对话框与单测调用）：解析失败给出明确提示，不写入任何值。
     * 解析复用冻结的金额口径（整数分、最多两位小数、无浮点误差），另允许 0 与负数。
     */
    internal fun applyBalanceInput(text: String): Boolean {
        val cents = BalanceService.parseInput(text)
        if (cents == null) {
            messageView.text = getString(R.string.home_balance_invalid)
            return false
        }
        BalanceService.setManual(dao, cents)
        renderBalance()
        statusView.text = getString(R.string.home_balance_saved)
        return true
    }

    private fun clearCards() {
        summaryView.text = ""
        messageView.text = ""
        candidatesView.removeAllViews()
        confirmButton.visibility = Button.GONE
        manualButton.visibility = Button.GONE
    }

    private fun setBusy(busy: Boolean, status: String?) {
        submitButton.isEnabled = !busy
        confirmButton.isEnabled = !busy && (selectedCategoryId != null || unclassifiedSelected)
        if (status != null) statusView.text = status
    }

    private fun yuan(cents: Long): String =
        "¥" + java.math.BigDecimal(cents).movePointLeft(2).stripTrailingZeros().toPlainString()
}

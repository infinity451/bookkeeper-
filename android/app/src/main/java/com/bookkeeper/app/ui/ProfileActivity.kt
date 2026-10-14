package com.bookkeeper.app.ui

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.bookkeeper.app.BuildConfig
import com.bookkeeper.app.R
import com.bookkeeper.app.core.account.AccountSession
import com.bookkeeper.app.core.balance.BalanceService
import com.bookkeeper.app.core.budget.BudgetService
import com.bookkeeper.app.core.money.MoneyText
import com.bookkeeper.app.core.transaction.TransactionService
import com.bookkeeper.app.data.db.LedgerDao
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
import com.bookkeeper.app.data.prefs.LocalPrefs
import java.time.LocalDate
import java.util.concurrent.Executors

/**
 * 我的（一级页，0.1.1 决策 3 / 5）：顶部身份区（默认头像 + 本地昵称）+ 8 个条目 + 底部说明卡。
 *
 * - 8 个条目全部落到真实页面（无死链、无占位）；
 * - 顶部余额卡按 §8-Q10 默认口径保留，数据源与首页一致（`BalanceService` + `BudgetService`），
 *   调整余额沿用既有输入方式（§8-Q9：`AlertDialog` + 输入框，不做自定义数字键盘）；
 * - 本页只做"分 → 元文本"格式化，不做任何账务计算。
 */
class ProfileActivity : AppCompatActivity() {

    private val executor = Executors.newSingleThreadExecutor()
    private val runAsync: (Runnable) -> Unit =
        LedgerUiDependencies.asyncRunnerOverride ?: { executor.execute(it) }
    private lateinit var helper: LedgerDatabaseHelper
    private lateinit var dao: LedgerDao

    private lateinit var nicknameView: TextView
    private lateinit var ledgerLine: TextView
    /** 新增入口行「账号与登录」的右侧状态值（未登录 / 掩码邮箱）；行结构：文字块 / 值 / 箭头。 */
    private var loginRowValue: TextView? = null
    private lateinit var balanceView: TextView
    private lateinit var spentView: TextView
    private lateinit var leftView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (LedgerLockGate.interceptIfLocked(this)) return
        setContentView(R.layout.activity_profile)
        // 一级导航（F-012-1）：月报 ｜ 流水 ｜ 记 ｜ 预算 ｜ 我的。
        BottomNav.bind(this, BottomNav.Tab.PROFILE)
        helper = LedgerDatabaseHelper(applicationContext)
        dao = LedgerDao(helper)

        val content = findViewById<LinearLayout>(R.id.profile_rows)
        buildHeroCard(content)
        buildEntryRows(content)
        // 底部说明卡（§8-Q12：静态说明，不可点、无箭头）。
        SettingRows.note(this, content, getString(R.string.profile_footer), id = R.id.profile_footer)

        refresh()
    }

    override fun onResume() {
        super.onResume()
        // 昵称 / 余额可能在二级页被改动，回到本页即刷新（昵称改动立即生效）。
        if (this::dao.isInitialized) refresh()
    }

    override fun onDestroy() {
        super.onDestroy()
        executor.shutdown()
        if (this::helper.isInitialized) helper.close()
    }

    // ---------------- 顶部英雄卡：身份区 + 余额（P4 UI 2.0） ----------------

    /**
     * 身份区与余额合并为一张**主色渐变英雄卡**（P4 UI 2.0）：身份在最上，余额与其下明细同卡，
     * 权重最高、与首页同一数据源与口径（§8-Q10）。卡内文字一律用 `onHeroPrimary` / `onHeroMuted`
     * （0.1.2 设计基线：soft 渐变英雄卡的 `on_hero` / `on_hero_muted`），
     * 保证浅色与深色两种主题下都可读。
     */
    private fun buildHeroCard(content: LinearLayout) {
        val card = SettingRows.heroCard(this, content, topMarginDp = 4)
        val identity = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            isClickable = true
            isFocusable = true
            setOnClickListener { open(ProfileAccountActivity::class.java) }
        }
        identity.addView(ImageView(this).apply {
            id = R.id.profile_avatar
            setImageResource(R.drawable.ic_avatar_default)
            contentDescription = getString(R.string.profile_row_account)
            layoutParams = LinearLayout.LayoutParams(dp(48), dp(48))
        })
        val texts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                .apply { marginStart = dp(12) }
        }
        nicknameView = TextView(this).apply {
            id = R.id.profile_nickname
            textSize = 17f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(SettingRows.onHeroPrimary(this@ProfileActivity))
        }
        texts.addView(nicknameView)
        texts.addView(TextView(this).apply {
            id = R.id.profile_tagline
            text = getString(R.string.profile_tagline)
            textSize = 12f
            setTextColor(SettingRows.onHeroMuted(this@ProfileActivity))
        })
        ledgerLine = TextView(this).apply {
            textSize = 11f
            setTextColor(SettingRows.onHeroMuted(this@ProfileActivity))
        }
        texts.addView(ledgerLine)
        identity.addView(texts)
        card.addView(identity)

        // 卡内分隔线（主色上的低对比分割，深浅两套主题同源）。
        card.addView(android.view.View(this).apply {
            // 0.1.2 设计基线：英雄卡内分隔线取次要前景色（浅色渐变底上不过重）
            setBackgroundColor(SettingRows.onHeroMuted(this@ProfileActivity))
            alpha = 0.28f
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(1),
            ).apply {
                topMargin = dp(14)
                bottomMargin = dp(12)
            }
        })

        card.addView(TextView(this).apply {
            text = getString(R.string.home_balance_title_plain)
            textSize = 13f
            setTextColor(SettingRows.onHeroMuted(this@ProfileActivity))
        })
        balanceView = TextView(this).apply {
            textSize = 32f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(SettingRows.onHeroPrimary(this@ProfileActivity))
        }
        card.addView(balanceView)

        val pair = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(10), 0, 0)
        }
        spentView = pairLabel(pair, getString(R.string.home_budget_spent_label))
        leftView = pairLabel(pair, getString(R.string.home_budget_left_label))
        card.addView(pair)

        card.addView(TextView(this).apply {
            text = getString(R.string.home_balance_adjust)
            textSize = 13f
            setTypeface(typeface, Typeface.BOLD)
            background = androidx.core.content.ContextCompat.getDrawable(this@ProfileActivity, R.drawable.bg_chip)
            setTextColor(color(R.color.primary))
            setPadding(dp(14), dp(8), dp(14), dp(8))
            isClickable = true
            isFocusable = true
            id = R.id.profile_balance_adjust
            setOnClickListener { adjustBalance() }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(14) }
        })
    }

    private fun pairLabel(parent: LinearLayout, label: String): TextView {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        box.addView(TextView(this).apply {
            text = label
            textSize = 11f
            setTextColor(SettingRows.onHeroMuted(this@ProfileActivity))
        })
        val value = TextView(this).apply {
            textSize = 15f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(SettingRows.onHeroPrimary(this@ProfileActivity))
        }
        box.addView(value)
        parent.addView(box)
        return value
    }

    // ---------------- 条目列表（8 条，顺序按任务书 §2.2） ----------------

    private fun buildEntryRows(content: LinearLayout) {
        val account = SettingRows.card(this, content)
        SettingRows.row(
            this, account, getString(R.string.profile_row_account),
            getString(R.string.profile_row_account_desc),
            id = R.id.profile_row_account, onClick = { open(ProfileAccountActivity::class.java) },
        )
        // Backend Foundation Phase 4（D4）：账号与登录 —— **唯一新增入口**（同卡片内新增一行，
        // 不改动其它行的顺序与语义、不改动页面结构、不改动底部导航）。
        val loginRow = SettingRows.row(
            this, account, getString(R.string.profile_row_login),
            getString(R.string.profile_row_login_desc),
            value = "", // 占位：真实值在 refresh() 中按登录态刷新
            id = R.id.profile_row_login,
            onClick = { open(AccountLoginActivity::class.java) },
            dividerBefore = true,
        )
        loginRowValue = loginRow.getChildAt(1) as? TextView
        SettingRows.row(
            this, account, getString(R.string.profile_row_settings),
            getString(R.string.profile_row_settings_desc),
            id = R.id.profile_row_settings, onClick = { open(SettingsActivity::class.java) },
            dividerBefore = true,
        )
        SettingRows.row(
            this, account, getString(R.string.profile_row_import_export),
            getString(R.string.profile_row_import_export_desc),
            id = R.id.profile_row_import_export, onClick = { open(ImportExportActivity::class.java) },
            dividerBefore = true,
        )
        SettingRows.row(
            this, account, getString(R.string.profile_row_security),
            getString(R.string.profile_row_security_desc),
            id = R.id.profile_row_security, onClick = { open(SecurityActivity::class.java) },
            dividerBefore = true,
        )

        val more = SettingRows.card(this, content)
        SettingRows.row(
            this, more, getString(R.string.profile_row_permissions),
            getString(R.string.profile_row_permissions_desc),
            id = R.id.profile_row_permissions,
            onClick = { openInfo(InfoPageActivity.Kind.PERMISSIONS) },
        )
        SettingRows.row(
            this, more, getString(R.string.profile_row_help),
            getString(R.string.profile_row_help_desc),
            id = R.id.profile_row_help, onClick = { openInfo(InfoPageActivity.Kind.HELP) },
            dividerBefore = true,
        )
        SettingRows.row(
            this, more, getString(R.string.profile_row_version),
            getString(R.string.profile_row_version_desc, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE),
            id = R.id.profile_row_version, onClick = { openInfo(InfoPageActivity.Kind.VERSION) },
            dividerBefore = true,
        )
        SettingRows.row(
            this, more, getString(R.string.profile_row_about),
            getString(R.string.profile_row_about_desc),
            id = R.id.profile_row_about, onClick = { openInfo(InfoPageActivity.Kind.ABOUT) },
            dividerBefore = true,
        )
    }

    // ---------------- 数据刷新 ----------------

    private fun refresh() {
        nicknameView.text = LocalPrefs.nickname(this)
        loginRowValue?.text = AccountSession.maskedEmail(this)
            ?: getString(R.string.profile_login_logged_out)
        val today = LedgerUiDependencies.todayOverride ?: LocalDate.now()
        renderBalance(BalanceService.currentCents(dao))
        val progress = BudgetService.budgetProgress(dao, dao.catalog(), today)
        val total = progress.total
        if (total == null) {
            spentView.text = "—"
            leftView.text = getString(R.string.home_budget_unset)
        } else {
            spentView.text = MoneyText.yuan(total.spentCents)
            leftView.text = MoneyText.yuan(total.remainingCents)
        }
        runAsync {
            val result = runCatching {
                TransactionService.listTransactions(dao, page = 1, pageSize = 1).total to
                    dao.catalog().allLeaves.size
            }
            runOnUiThread {
                result.fold(
                    onSuccess = { (txCount, categoryCount) ->
                        ledgerLine.text = getString(R.string.profile_ledger_line, txCount, categoryCount)
                    },
                    onFailure = { ledgerLine.text = "" },
                )
            }
        }
    }

    private fun renderBalance(cents: Long?) {
        balanceView.text = if (cents == null) {
            getString(R.string.home_balance_unset)
        } else {
            MoneyText.yuan(cents)
        }
    }

    /** 调整余额：沿用既有输入方式（AlertDialog + 输入框，解析复用冻结 `AmountParser` 口径）。 */
    private fun adjustBalance() {
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_TEXT or
                InputType.TYPE_NUMBER_FLAG_DECIMAL or InputType.TYPE_NUMBER_FLAG_SIGNED
            hint = getString(R.string.home_balance_hint)
            BalanceService.currentCents(dao)?.let {
                // Amount Spec：整数不带 .00；输入框保持可直接解析的纯数字形态。
                setText(MoneyText.input(it))
            }
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.home_balance_title)
            .setMessage(R.string.home_balance_note)
            .setView(input)
            .setPositiveButton(R.string.manual_save) { _, _ -> applyBalanceInput(input.text.toString()) }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    /** 应用输入的余额（供对话框与单测调用）；解析失败不写入任何值。 */
    internal fun applyBalanceInput(text: String): Boolean {
        val cents = BalanceService.parseInput(text) ?: return false
        BalanceService.setManual(dao, cents)
        renderBalance(cents)
        return true
    }

    private fun open(activity: Class<*>) {
        startActivity(Intent(this, activity))
    }

    private fun openInfo(kind: InfoPageActivity.Kind) {
        startActivity(InfoPageActivity.intent(this, kind))
    }

    private fun color(resId: Int): Int = ContextCompat.getColor(this, resId)

    private fun dp(value: Int): Int = SettingRows.dp(this, value)
}

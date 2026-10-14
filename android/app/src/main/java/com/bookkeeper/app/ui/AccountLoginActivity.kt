package com.bookkeeper.app.ui

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.bookkeeper.app.R
import com.bookkeeper.app.core.account.AccountSession
import com.bookkeeper.app.core.account.AccountValidation
import com.bookkeeper.app.core.account.LoginResult
import java.util.concurrent.Executors

/**
 * 账号与登录（Backend Foundation Phase 4 / D4 冻结）。
 *
 * 范围（严格）：
 * - **新增页面**：视觉复用既有 UI 2.0 组件与语义色（`SettingRows` 卡片 / 输入框 / 按钮）；
 * - **不触碰**底部导航、既有页面布局、设计系统与既有交互；
 * - **不实现任何账本同步 / 上传**（D3）：登录只保存本机登录态；
 * - **未登录不影响本地记账**：本页只被「我的 → 账号与登录」这一新增入口调用。
 *
 * 交互：未登录 → 邮箱 + 密码 + 登录 + 注册入口；已登录 → 展示掩码邮箱 + 退出登录。
 */
class AccountLoginActivity : AppCompatActivity() {

    private val executor = Executors.newSingleThreadExecutor()
    private val runAsync: (Runnable) -> Unit =
        AccountDependencies.asyncRunnerOverride ?: { executor.execute(it) }

    private lateinit var rows: LinearLayout
    private lateinit var status: TextView
    /** 当前渲染的是否为「已登录」视图（用于 onResume 只在登录态变化时重建，避免清空输入）。 */
    private var showingLoggedIn = false
    private var emailInput: EditText? = null
    private var passwordInput: EditText? = null
    private var submitButton: Button? = null
    private lateinit var registerLauncher: ActivityResultLauncher<Intent>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (LedgerLockGate.interceptIfLocked(this)) return
        setContentView(R.layout.activity_account_login)
        findViewById<View>(R.id.page_back).setOnClickListener { finish() }
        rows = findViewById(R.id.account_login_rows)
        registerLauncher = registerForActivityResult(
            ActivityResultContracts.StartActivityForResult(),
        ) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                applyRegisterSuccess(
                    result.data?.getStringExtra(AccountRegisterActivity.EXTRA_EMAIL).orEmpty(),
                )
            }
        }
        render()
    }

    override fun onResume() {
        super.onResume()
        // 只有登录态真的变化才重建（否则会把用户正在输入的邮箱/密码清空）。
        if (this::rows.isInitialized && AccountSession.isLoggedIn(this) != showingLoggedIn) render()
    }

    override fun onDestroy() {
        super.onDestroy()
        executor.shutdown()
    }

    // ---------------- 渲染 ----------------

    private fun render() {
        rows.removeAllViews()
        emailInput = null
        passwordInput = null
        submitButton = null
        showingLoggedIn = AccountSession.isLoggedIn(this)
        if (showingLoggedIn) renderLoggedIn() else renderForm()
        status = TextView(this).apply {
            id = R.id.account_login_status
            textSize = 12f
            setTextColor(ContextCompat.getColor(this@AccountLoginActivity, R.color.primary))
            setPadding(dp(4), dp(10), dp(4), 0)
        }
        rows.addView(status)
    }

    /** 未登录：登录表单 + 注册入口。 */
    private fun renderForm() {
        val card = SettingRows.card(this, rows, topMarginDp = 4)
        val email = SettingRows.field(
            this,
            R.id.account_login_email,
            getString(R.string.account_login_email_hint),
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
        )
        card.addView(email)
        emailInput = email
        val password = SettingRows.field(
            this,
            R.id.account_login_password,
            getString(R.string.account_login_password_hint),
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD,
        )
        card.addView(password)
        passwordInput = password
        val submit = SettingRows.primaryButton(
            this, R.id.account_login_submit, getString(R.string.account_login_submit),
        ) { submitLogin() }
        card.addView(submit)
        submitButton = submit
        card.addView(
            SettingRows.secondaryButton(
                this, R.id.account_login_go_register, getString(R.string.account_login_go_register),
            ) {
                registerLauncher.launch(Intent(this, AccountRegisterActivity::class.java))
            },
        )
        SettingRows.note(this, rows, getString(R.string.account_login_scope_note))
    }

    /** 已登录：掩码邮箱 + 退出登录。 */
    private fun renderLoggedIn() {
        val card = SettingRows.card(this, rows, topMarginDp = 4)
        SettingRows.row(
            this, card, getString(R.string.account_login_state_label),
            getString(R.string.account_login_state_desc),
            value = AccountSession.maskedEmail(this).orEmpty(),
            id = R.id.account_login_state,
            withChevron = false,
            onClick = null,
        )
        card.addView(
            SettingRows.secondaryButton(
                this, R.id.account_login_logout, getString(R.string.account_login_logout),
            ) { logout() },
        )
        SettingRows.note(this, rows, getString(R.string.account_login_scope_note))
    }

    // ---------------- 行为 ----------------

    private fun submitLogin() {
        val email = emailInput?.text?.toString()?.trim().orEmpty()
        val password = passwordInput?.text?.toString().orEmpty()
        if (email.isEmpty()) {
            status.text = getString(R.string.account_login_empty_email)
            return
        }
        if (!AccountValidation.isEmail(email)) {
            status.text = getString(R.string.account_login_invalid_email)
            return
        }
        if (password.isEmpty()) {
            status.text = getString(R.string.account_login_empty_password)
            return
        }
        setBusy(true)
        status.text = getString(R.string.account_login_busy)
        runAsync {
            val result = AccountDependencies.api().login(email, password)
            runOnUiThread {
                setBusy(false)
                when (result) {
                    is LoginResult.Ok -> {
                        AccountSession.save(
                            this, result.token, result.email, result.expiresInSeconds,
                        )
                        render()
                        status.text = getString(R.string.account_login_success)
                    }
                    is LoginResult.Failure -> status.text = result.message
                }
            }
        }
    }

    /** 注册成功后回填邮箱并提示（供注册页回调与单测调用）。 */
    internal fun applyRegisterSuccess(email: String) {
        if (AccountSession.isLoggedIn(this)) return
        emailInput?.setText(email)
        status.text = getString(R.string.account_login_register_success)
    }

    private fun logout() {
        AccountSession.clear(this)
        render()
        status.text = getString(R.string.account_login_logout_done)
    }

    private fun setBusy(busy: Boolean) {
        submitButton?.isEnabled = !busy
    }

    private fun dp(value: Int): Int = SettingRows.dp(this, value)
}

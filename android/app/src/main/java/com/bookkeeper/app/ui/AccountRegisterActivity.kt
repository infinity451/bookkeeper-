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
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.bookkeeper.app.BuildConfig
import com.bookkeeper.app.R
import com.bookkeeper.app.core.account.AccountValidation
import com.bookkeeper.app.core.account.RegisterResult
import java.util.concurrent.Executors

/**
 * 注册账号（Backend Foundation Phase 4 / D4 冻结）。
 *
 * 邮箱 + 密码（≥8 位，与后端 Pydantic 规则同口径）+ 确认密码；
 * 成功后以 `RESULT_OK` + [EXTRA_EMAIL] 返回登录页（**不**自动登录、**不**产生任何账本数据）。
 */
class AccountRegisterActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_EMAIL = "email"
    }

    private val executor = Executors.newSingleThreadExecutor()
    private val runAsync: (Runnable) -> Unit =
        AccountDependencies.asyncRunnerOverride ?: { executor.execute(it) }

    private lateinit var status: TextView
    private lateinit var emailInput: EditText
    private lateinit var passwordInput: EditText
    private lateinit var confirmInput: EditText
    private lateinit var submitButton: Button
    private var diagnosticPanel: AccountDiagnosticPanel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (LedgerLockGate.interceptIfLocked(this)) return
        setContentView(R.layout.activity_account_register)
        findViewById<View>(R.id.page_back).setOnClickListener { finish() }

        val rows = findViewById<LinearLayout>(R.id.account_register_rows)
        val card = SettingRows.card(this, rows, topMarginDp = 4)
        emailInput = SettingRows.field(
            this,
            R.id.account_register_email,
            getString(R.string.account_login_email_hint),
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
        )
        card.addView(emailInput)
        passwordInput = SettingRows.field(
            this,
            R.id.account_register_password,
            getString(R.string.account_register_password_hint),
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD,
        )
        card.addView(passwordInput)
        confirmInput = SettingRows.field(
            this,
            R.id.account_register_confirm,
            getString(R.string.account_register_confirm_hint),
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD,
        )
        card.addView(confirmInput)
        submitButton = SettingRows.primaryButton(
            this, R.id.account_register_submit, getString(R.string.account_register_submit),
        ) { submitRegister() }
        card.addView(submitButton)
        SettingRows.note(this, rows, getString(R.string.account_register_note))

        status = TextView(this).apply {
            id = R.id.account_register_status
            textSize = 12f
            setTextColor(ContextCompat.getColor(this@AccountRegisterActivity, R.color.primary))
            setPadding(dp(4), dp(10), dp(4), 0)
        }
        rows.addView(status)
        if (BuildConfig.DIAGNOSTIC_MODE) {
            diagnosticPanel = AccountDiagnosticPanel(this, rows)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        executor.shutdown()
    }

    private fun submitRegister() {
        val email = emailInput.text.toString().trim()
        val password = passwordInput.text.toString()
        val confirm = confirmInput.text.toString()
        if (email.isEmpty()) {
            status.text = getString(R.string.account_login_empty_email)
            return
        }
        if (!AccountValidation.isEmail(email)) {
            status.text = getString(R.string.account_login_invalid_email)
            return
        }
        if (!AccountValidation.isPasswordLongEnough(password)) {
            status.text = getString(R.string.account_register_password_short)
            return
        }
        if (password != confirm) {
            status.text = getString(R.string.account_register_password_mismatch)
            return
        }
        setBusy(true)
        status.text = getString(R.string.account_register_busy)
        runAsync {
            val result = AccountDependencies.api().register(email, password)
            runOnUiThread {
                setBusy(false)
                when (result) {
                    is RegisterResult.Ok -> {
                        setResult(
                            Activity.RESULT_OK,
                            Intent().putExtra(EXTRA_EMAIL, result.email),
                        )
                        finish()
                    }
                    is RegisterResult.Failure -> status.text = result.message
                }
                diagnosticPanel?.refresh()
            }
        }
    }

    private fun setBusy(busy: Boolean) {
        submitButton.isEnabled = !busy
    }

    private fun dp(value: Int): Int = SettingRows.dp(this, value)
}

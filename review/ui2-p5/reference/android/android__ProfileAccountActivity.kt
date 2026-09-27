package com.bookkeeper.app.ui

import android.os.Bundle
import android.graphics.Typeface
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.bookkeeper.app.R
import com.bookkeeper.app.core.transaction.TransactionService
import com.bookkeeper.app.data.db.LedgerDao
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
import com.bookkeeper.app.data.prefs.LocalPrefs
import java.util.concurrent.Executors

/**
 * 账号 / 个人信息（0.1.1 决策 22）：默认头像（不可自定义）+ 本地昵称可改 + 本机账本信息 + 数据说明。
 *
 * 明确不做：登录 / 注册 / 服务器账号体系、头像自定义、个人偏好（记账偏好 / 分类设置 —— 决策 22 与 Q11）。
 * 昵称只存本机 SharedPreferences：不进账本、不进导出文件、不上传、不参与任何业务计算。
 */
class ProfileAccountActivity : AppCompatActivity() {

    private val executor = Executors.newSingleThreadExecutor()
    private val runAsync: (Runnable) -> Unit =
        LedgerUiDependencies.asyncRunnerOverride ?: { executor.execute(it) }
    private lateinit var helper: LedgerDatabaseHelper
    private lateinit var dao: LedgerDao

    private lateinit var nicknameValue: TextView
    private lateinit var nicknameInput: EditText
    private lateinit var status: TextView
    private lateinit var ledgerInfo: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (LedgerLockGate.interceptIfLocked(this)) return
        setContentView(R.layout.activity_profile_account)
        helper = LedgerDatabaseHelper(applicationContext)
        dao = LedgerDao(helper)
        findViewById<View>(R.id.page_back).setOnClickListener { finish() }

        val content = findViewById<LinearLayout>(R.id.account_rows)

        // 头像行：默认头像，只读，无选图入口（决策 22）。
        val identity = SettingRows.card(this, content, topMarginDp = 4)
        val avatarRow = SettingRows.row(
            this, identity, getString(R.string.account_avatar_label),
            id = View.NO_ID, withChevron = false,
            onClick = null,
        )
        avatarRow.addView(ImageView(this).apply {
            id = R.id.account_avatar
            setImageResource(R.drawable.ic_avatar_default)
            contentDescription = getString(R.string.account_avatar_label)
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(40))
        })
        SettingRows.row(
            this, identity, getString(R.string.account_nickname_label),
            value = LocalPrefs.nickname(this), id = R.id.account_nickname_value, withChevron = false,
        )

        // 昵称编辑（本地、即时生效、空输入回落默认值）。
        val nicknameCard = SettingRows.card(this, content)
        val editor = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(6), dp(12), dp(6))
        }
        nicknameInput = SettingRows.field(
            this,
            R.id.account_nickname_input,
            getString(R.string.account_nickname_hint, LocalPrefs.DEFAULT_NICKNAME),
            topMarginDp = 0,
        ).apply {
            setText(LocalPrefs.nickname(this@ProfileAccountActivity))
        }
        editor.addView(nicknameInput)
        editor.addView(TextView(this).apply {
            id = R.id.account_nickname_save
            text = getString(R.string.account_nickname_save)
            textSize = 14f
            setTypeface(typeface, Typeface.BOLD)
            background = ContextCompat.getDrawable(this@ProfileAccountActivity, R.drawable.bg_button_primary)
            setTextColor(color(R.color.on_primary))
            gravity = android.view.Gravity.CENTER
            setPadding(dp(14), dp(10), dp(14), dp(10))
            isClickable = true
            isFocusable = true
            setOnClickListener { saveNickname() }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(10) }
        })
        nicknameCard.addView(editor)
        nicknameValue = TextView(this).apply {
            textSize = 11f
            setTextColor(color(R.color.muted))
            setPadding(dp(12), dp(8), dp(12), 0)
        }
        nicknameCard.addView(nicknameValue)
        status = TextView(this).apply {
            id = R.id.account_status
            textSize = 12f
            setTextColor(color(R.color.primary))
            setPadding(dp(12), dp(6), dp(12), dp(4))
        }
        nicknameCard.addView(status)

        // 本机账本信息（只读；不改任何业务数据）。
        val ledgerCard = SettingRows.card(this, content)
        SettingRows.row(
            this, ledgerCard, getString(R.string.account_ledger_title),
            id = View.NO_ID, withChevron = false,
        )
        ledgerInfo = TextView(this).apply {
            id = R.id.account_ledger_info
            textSize = 13f
            setTextColor(color(R.color.ink))
            setPadding(dp(10), dp(6), dp(10), dp(10))
        }
        ledgerCard.addView(ledgerInfo)

        SettingRows.note(this, content, getString(R.string.account_privacy_note))
        render()
    }

    override fun onDestroy() {
        super.onDestroy()
        executor.shutdown()
        if (this::helper.isInitialized) helper.close()
    }

    private fun render() {
        val nickname = LocalPrefs.nickname(this)
        nicknameValue.text = getString(R.string.account_nickname_label) + "：" + nickname
        runAsync {
            val result = runCatching {
                TransactionService.listTransactions(dao, page = 1, pageSize = 1).total to
                    dao.catalog().allLeaves.size
            }
            runOnUiThread {
                result.fold(
                    onSuccess = { (txCount, categoryCount) ->
                        ledgerInfo.text = getString(R.string.account_ledger_line, txCount, categoryCount)
                    },
                    onFailure = { ledgerInfo.text = "" },
                )
            }
        }
    }

    /** 保存昵称（供单测直接调用）：空输入回落默认值，落盘后立即生效。 */
    internal fun saveNickname(): String {
        val saved = LocalPrefs.setNickname(this, nicknameInput.text.toString())
        nicknameInput.setText(saved)
        nicknameValue.text = getString(R.string.account_nickname_label) + "：" + saved
        status.text = getString(R.string.account_nickname_saved)
        return saved
    }

    private fun color(resId: Int): Int = ContextCompat.getColor(this, resId)

    private fun dp(value: Int): Int = SettingRows.dp(this, value)
}

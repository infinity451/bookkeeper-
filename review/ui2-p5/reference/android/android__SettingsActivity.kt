package com.bookkeeper.app.ui

import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioGroup
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.bookkeeper.app.R
import com.bookkeeper.app.core.ai.AiMode
import com.bookkeeper.app.core.ai.UserKeyStore
import com.bookkeeper.app.core.model.PayMethod
import com.bookkeeper.app.data.prefs.LocalPrefs

/**
 * 设置（0.1.1 决策 6 / 23 / 25）：外观 / 记账设置 / AI 设置 / 首页显示内容，四组一组都不能缺。
 *
 * - 「外观」三选一：跟随系统 / 浅色 / 深色，切换即时生效并持久化（只影响 UI 呈现）；
 * - 「记账设置」：默认支付方式（契约固定集 `PayMethod`，默认现金，只影响手动记账新建初始值）；
 * - 「AI 设置」：AI 接入模式（只读）+ **API Key 的唯一落点**（决策 25）；
 * - 「首页显示内容」：进入 4 个模块的显隐页（决策 7）。
 */
class SettingsActivity : AppCompatActivity() {

    private lateinit var status: TextView
    private lateinit var appearanceGroup: RadioGroup
    private lateinit var paySpinner: Spinner
    private lateinit var homeModulesValue: TextView
    private lateinit var aiModeView: TextView
    private lateinit var aiKeyBox: View
    private lateinit var aiKeyInput: EditText
    private lateinit var aiKeyStatus: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (LedgerLockGate.interceptIfLocked(this)) return
        setContentView(R.layout.activity_settings)
        findViewById<View>(R.id.page_back).setOnClickListener { finish() }

        val content = findViewById<LinearLayout>(R.id.settings_rows)
        // 状态行先建：Spinner 挂监听时可能立即回调一次（Android 既有行为），不能依赖后置初始化。
        status = TextView(this).apply {
            id = R.id.settings_status
            textSize = 12f
            setTextColor(color(R.color.primary))
            setPadding(dp(4), dp(10), dp(4), 0)
        }
        buildAppearance(content)
        buildBookkeeping(content)
        buildAi(content)
        buildHomeModules(content)
        content.addView(status)
    }

    override fun onResume() {
        super.onResume()
        // 从「首页显示内容」返回后刷新已显示模块数。
        if (this::homeModulesValue.isInitialized) {
            homeModulesValue.text = getString(
                R.string.settings_home_modules_value,
                LocalPrefs.visibleModuleCount(this), LocalPrefs.HOME_MODULES.size,
            )
        }
    }

    // ---------------- 外观（决策 6） ----------------

    private fun buildAppearance(content: LinearLayout) {
        SettingRows.sectionTitle(this, content, getString(R.string.settings_group_appearance))
        val card = SettingRows.card(this, content, topMarginDp = 0)
        appearanceGroup = RadioGroup(this).apply {
            id = R.id.settings_appearance_group
            orientation = RadioGroup.VERTICAL
        }
        val current = LocalPrefs.appearance(this)
        SettingRows.radioRow(
            this, appearanceGroup, getString(R.string.settings_appearance_system),
            R.id.settings_appearance_system, current == LocalPrefs.APPEARANCE_SYSTEM,
        )
        SettingRows.radioRow(
            this, appearanceGroup, getString(R.string.settings_appearance_light),
            R.id.settings_appearance_light, current == LocalPrefs.APPEARANCE_LIGHT,
        )
        SettingRows.radioRow(
            this, appearanceGroup, getString(R.string.settings_appearance_dark),
            R.id.settings_appearance_dark, current == LocalPrefs.APPEARANCE_DARK,
        )
        card.addView(appearanceGroup)
        SettingRows.note(this, card, getString(R.string.settings_appearance_note))
        // 初始选中态设好后再挂监听，避免启动即触发一次写入。
        appearanceGroup.setOnCheckedChangeListener { _, checkedId ->
            val value = when (checkedId) {
                R.id.settings_appearance_light -> LocalPrefs.APPEARANCE_LIGHT
                R.id.settings_appearance_dark -> LocalPrefs.APPEARANCE_DARK
                else -> LocalPrefs.APPEARANCE_SYSTEM
            }
            applyAppearance(value)
        }
    }

    /** 应用外观（供单测直接调用）：写入本机偏好 + 立即生效。 */
    internal fun applyAppearance(value: String) {
        LocalPrefs.setAppearance(this, value)
        AppearanceSupport.apply(this)
        status.text = getString(R.string.settings_saved_appearance, appearanceLabel(LocalPrefs.appearance(this)))
    }

    private fun appearanceLabel(value: String): String = when (value) {
        LocalPrefs.APPEARANCE_LIGHT -> getString(R.string.settings_appearance_light)
        LocalPrefs.APPEARANCE_DARK -> getString(R.string.settings_appearance_dark)
        else -> getString(R.string.settings_appearance_system)
    }

    // ---------------- 记账设置（决策 23） ----------------

    private fun buildBookkeeping(content: LinearLayout) {
        SettingRows.sectionTitle(this, content, getString(R.string.settings_group_bookkeeping))
        val card = SettingRows.card(this, content, topMarginDp = 0)
        val row = SettingRows.row(
            this, card, getString(R.string.settings_default_pay),
            id = View.NO_ID, withChevron = false,
        )
        paySpinner = Spinner(this).apply {
            id = R.id.settings_default_pay
            adapter = ArrayAdapter(
                this@SettingsActivity, android.R.layout.simple_spinner_dropdown_item,
                PayMethod.entries.map { it.wire },
            )
            // 初始选中 = 本机偏好（契约固定集内；未设置 → 现金）。
            setSelection(PayMethod.entries.indexOf(LocalPrefs.defaultPayMethod(this@SettingsActivity)))
            contentDescription = getString(R.string.settings_default_pay)
        }
        row.addView(paySpinner)
        SettingRows.note(this, card, getString(R.string.settings_default_pay_note))
        paySpinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(
                parent: android.widget.AdapterView<*>?,
                view: View?,
                position: Int,
                id: Long,
            ) {
                val method = PayMethod.entries.getOrElse(position) { LocalPrefs.DEFAULT_PAY_METHOD }
                LocalPrefs.setDefaultPayMethod(this@SettingsActivity, method)
                status.text = getString(R.string.settings_saved_default_pay, method.wire)
            }

            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
        }
    }

    // ---------------- AI 设置（决策 25：API Key 的唯一落点） ----------------

    private fun buildAi(content: LinearLayout) {
        SettingRows.sectionTitle(this, content, getString(R.string.settings_group_ai))
        val card = SettingRows.card(this, content, topMarginDp = 0)
        // AI 接入模式（构建期固定，只读展示）。
        val modeRow = SettingRows.row(
            this, card, getString(R.string.security_ai_mode_label),
            id = View.NO_ID, withChevron = false,
        )
        aiModeView = TextView(this).apply {
            id = R.id.settings_ai_mode
            textSize = 12f
            setTextColor(color(R.color.muted))
        }
        modeRow.addView(aiModeView)

        val keyBox = LinearLayout(this).apply {
            id = R.id.settings_ai_key_box
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(4), dp(12), dp(10))
        }
        keyBox.addView(TextView(this).apply {
            text = getString(R.string.security_ai_key_label)
            textSize = 13f
            setTextColor(color(R.color.ink))
        })
        aiKeyInput = SettingRows.field(
            this,
            R.id.settings_ai_key_input,
            getString(R.string.security_ai_key_hint),
        )
        keyBox.addView(aiKeyInput)
        val buttons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(10), 0, 0)
        }
        buttons.addView(actionButton(R.id.settings_ai_key_save, getString(R.string.security_ai_key_save), primary = true) {
            UserKeyStore.save(this, aiKeyInput.text.toString())
            aiKeyInput.setText("")
            status.text = getString(R.string.security_ai_key_saved)
            renderAiKeyStatus()
        })
        val deleteAction = actionButton(
            R.id.settings_ai_key_delete, getString(R.string.security_ai_key_delete), primary = false,
        ) {
            UserKeyStore.clear(this)
            aiKeyInput.setText("")
            status.text = getString(R.string.security_ai_key_deleted)
            renderAiKeyStatus()
        }
        (deleteAction.layoutParams as LinearLayout.LayoutParams).marginStart = dp(10)
        buttons.addView(deleteAction)
        keyBox.addView(buttons)
        aiKeyStatus = TextView(this).apply {
            id = R.id.settings_ai_key_status
            textSize = 12f
            setTextColor(color(R.color.muted))
        }
        keyBox.addView(aiKeyStatus)
        card.addView(keyBox)
        SettingRows.note(this, card, getString(R.string.security_ai_key_note))
        aiKeyBox = keyBox
        renderAiMode()
    }

    private fun renderAiMode() {
        val userKeyMode = AiProviders.mode() == AiMode.USER_KEY
        aiModeView.text = getString(
            if (userKeyMode) R.string.security_ai_mode_user_key
            else R.string.security_ai_mode_gateway,
        )
        aiKeyBox.visibility = if (userKeyMode) View.VISIBLE else View.GONE
        if (userKeyMode) renderAiKeyStatus()
    }

    private fun renderAiKeyStatus() {
        val masked = UserKeyStore.masked(this)
        aiKeyStatus.text = if (masked == null) {
            getString(R.string.security_ai_key_status_none)
        } else {
            getString(R.string.security_ai_key_status_set, masked)
        }
    }

    // ---------------- 首页显示内容（决策 7） ----------------

    private fun buildHomeModules(content: LinearLayout) {
        SettingRows.sectionTitle(this, content, getString(R.string.settings_group_home))
        val card = SettingRows.card(this, content, topMarginDp = 0)
        val row = SettingRows.row(
            this, card, getString(R.string.home_modules_title),
            id = R.id.settings_home_modules_row,
            onClick = { startActivity(android.content.Intent(this, HomeModulesActivity::class.java)) },
        )
        homeModulesValue = TextView(this).apply {
            text = getString(
                R.string.settings_home_modules_value,
                LocalPrefs.visibleModuleCount(this@SettingsActivity), LocalPrefs.HOME_MODULES.size,
            )
            textSize = 13f
            setTextColor(color(R.color.muted))
        }
        // 右侧值放在箭头之前（row() 已按"值 → 箭头"顺序添加）。
        row.addView(homeModulesValue, row.childCount - 1)
        SettingRows.note(this, card, getString(R.string.settings_home_modules_note))
    }

    /** 卡片内的操作按钮（P4 UI 2.0：主操作走主色底，删除等走次级底）；保持 TextView 类型，单测口径不变。 */
    private fun actionButton(id: Int, label: String, primary: Boolean, onClick: () -> Unit): TextView =
        TextView(this).apply {
            this.id = id
            text = label
            textSize = 14f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            background = ContextCompat.getDrawable(
                this@SettingsActivity,
                if (primary) R.drawable.bg_button_primary else R.drawable.bg_button_secondary,
            )
            setTextColor(color(if (primary) R.color.on_primary else R.color.ink))
            gravity = android.view.Gravity.CENTER
            setPadding(dp(14), dp(10), dp(14), dp(10))
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

    private fun color(resId: Int): Int = ContextCompat.getColor(this, resId)

    private fun dp(value: Int): Int = SettingRows.dp(this, value)
}

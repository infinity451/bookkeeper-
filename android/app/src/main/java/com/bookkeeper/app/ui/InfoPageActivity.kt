package com.bookkeeper.app.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.bookkeeper.app.BuildConfig
import com.bookkeeper.app.R
import com.bookkeeper.app.core.security.BiometricGate
import com.bookkeeper.app.core.security.LedgerLock
import com.bookkeeper.app.core.security.SystemFingerprintGate

/**
 * 通用静态信息页（0.1.1 P1）：权限管理 / 帮助与反馈 / 版本更新 / 关于。
 *
 * 四页共用同一「页头 + 内容容器」结构，正文口径各不相同（无占位）：
 * - 权限管理：只读展示**本机实际权限**（INTERNET / USE_FINGERPRINT / USE_BIOMETRIC；导入导出走系统选择器、
 *   无需存储权限）与生物识别锁状态；不申请、不修改任何权限（决策 13：不做通知监听）。
 * - 帮助与反馈：使用要点 + 内测反馈渠道（**占位常量**，本轮不接后端、不收集任何数据）。
 * - 版本更新：只显示 versionName / versionCode / 构建变体，**不显示「已是最新」**（§8-Q8：无联网检查）。
 * - 关于：品牌、依赖与开源许可、隐私声明入口。
 */
class InfoPageActivity : AppCompatActivity() {

    enum class Kind(val wire: String) {
        PERMISSIONS("permissions"),
        HELP("help"),
        VERSION("version"),
        ABOUT("about"),
        ;

        companion object {
            fun fromWire(value: String?): Kind? = entries.firstOrNull { it.wire == value }
        }
    }

    private val gate: BiometricGate =
        LedgerUiDependencies.biometricGateOverride ?: SystemFingerprintGate()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (LedgerLockGate.interceptIfLocked(this)) return
        val kind = Kind.fromWire(intent.getStringExtra(EXTRA_PAGE)) ?: Kind.ABOUT
        setContentView(R.layout.activity_info_page)
        findViewById<View>(R.id.page_back).setOnClickListener { finish() }
        findViewById<TextView>(R.id.page_title).text = titleOf(kind)

        val content = findViewById<LinearLayout>(R.id.info_content)
        when (kind) {
            Kind.PERMISSIONS -> renderPermissions(content)
            Kind.HELP -> renderHelp(content)
            Kind.VERSION -> renderVersion(content)
            Kind.ABOUT -> renderAbout(content)
        }
    }

    private fun titleOf(kind: Kind): String = getString(
        when (kind) {
            Kind.PERMISSIONS -> R.string.info_permissions_title
            Kind.HELP -> R.string.info_help_title
            Kind.VERSION -> R.string.info_version_title
            Kind.ABOUT -> R.string.info_about_title
        },
    )

    // ---------------- 权限管理（只读） ----------------

    private fun renderPermissions(content: LinearLayout) {
        SettingRows.note(this, content, getString(R.string.info_permissions_note))
        val card = SettingRows.card(this, content, topMarginDp = 0)
        val permissionRows = listOf(
            R.string.info_permission_internet,
            R.string.info_permission_fingerprint,
            R.string.info_permission_biometric,
            R.string.info_permission_storage,
        )
        permissionRows.forEachIndexed { index, res ->
            SettingRows.row(
                this, card, getString(res), id = View.NO_ID, withChevron = false,
                dividerBefore = index > 0,
            )
        }

        val lock = SettingRows.card(this, content)
        val enabled = LedgerLock.isEnabled(this)
        SettingRows.row(
            this, lock, getString(R.string.info_lock_label),
            value = getString(if (enabled) R.string.info_lock_enabled else R.string.info_lock_disabled),
            id = View.NO_ID, withChevron = false,
        )
        SettingRows.row(
            this, lock, getString(R.string.lock_prompt_title),
            value = getString(
                if (gate.isAvailable(this)) R.string.info_lock_available
                else R.string.info_lock_unavailable,
            ),
            id = View.NO_ID, withChevron = false, dividerBefore = true,
        )
    }

    // ---------------- 帮助与反馈 ----------------

    private fun renderHelp(content: LinearLayout) {
        SettingRows.sectionTitle(this, content, getString(R.string.info_help_usage_title))
        val usage = SettingRows.card(this, content, topMarginDp = 0)
        SettingRows.note(this, usage, getString(R.string.info_help_usage_body))

        SettingRows.sectionTitle(this, content, getString(R.string.info_help_channel_title))
        val channel = SettingRows.card(this, content, topMarginDp = 0)
        SettingRows.note(this, channel, getString(R.string.info_help_channel))
    }

    // ---------------- 版本更新（§8-Q8：不显示「已是最新」） ----------------

    private fun renderVersion(content: LinearLayout) {
        val card = SettingRows.card(this, content, topMarginDp = 0)
        SettingRows.row(
            this, card, getString(R.string.info_version_name, BuildConfig.VERSION_NAME),
            id = View.NO_ID, withChevron = false,
        )
        SettingRows.row(
            this, card, getString(R.string.info_version_code, BuildConfig.VERSION_CODE),
            id = View.NO_ID, withChevron = false, dividerBefore = true,
        )
        SettingRows.row(
            this, card,
            getString(
                R.string.info_version_variant,
                if (BuildConfig.DEBUG) "debug" else "release",
                BuildConfig.AI_MODE,
            ),
            id = View.NO_ID, withChevron = false, dividerBefore = true,
        )
        SettingRows.note(this, content, getString(R.string.info_version_note))
    }

    // ---------------- 关于 ----------------

    private fun renderAbout(content: LinearLayout) {
        val brand = SettingRows.card(this, content, topMarginDp = 0)
        SettingRows.row(
            this, brand, getString(R.string.app_name),
            value = BuildConfig.VERSION_NAME, id = View.NO_ID, withChevron = false,
        )
        SettingRows.note(this, brand, getString(R.string.info_about_body))

        SettingRows.sectionTitle(this, content, getString(R.string.info_about_oss_title))
        val oss = SettingRows.card(this, content, topMarginDp = 0)
        SettingRows.note(this, oss, getString(R.string.info_about_oss_body))

        val links = SettingRows.card(this, content)
        SettingRows.row(
            this, links, getString(R.string.info_about_privacy_row),
            id = View.NO_ID, onClick = { startActivity(Intent(this, SecurityActivity::class.java)) },
        )
        SettingRows.row(
            this, links, getString(R.string.info_about_version_row),
            id = View.NO_ID, dividerBefore = true,
            onClick = { startActivity(intent(this, Kind.VERSION)) },
        )
    }

    companion object {
        const val EXTRA_PAGE = "info_page"

        fun intent(context: Context, kind: Kind): Intent =
            Intent(context, InfoPageActivity::class.java).putExtra(EXTRA_PAGE, kind.wire)
    }
}

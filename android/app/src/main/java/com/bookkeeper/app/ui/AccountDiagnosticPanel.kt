package com.bookkeeper.app.ui

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Typeface
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.bookkeeper.app.BuildConfig
import com.bookkeeper.app.R
import com.bookkeeper.app.core.account.NetworkDiagnostics

/**
 * TLS 诊断构建专用面板：显示构建信息、最近一次网络请求摘要和可复制的异常详情。
 * 不包含密码、Token、Authorization、完整请求体；不会自动上传。
 */
class AccountDiagnosticPanel(
    private val activity: Activity,
    parent: LinearLayout,
) {

    private val summary: TextView
    private val report: TextView

    init {
        val card = SettingRows.card(activity, parent, topMarginDp = 12)
        card.addView(TextView(activity).apply {
            text = "TLS 诊断（仅诊断版）"
            textSize = 15f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(ContextCompat.getColor(activity, R.color.ink))
            setPadding(dp(10), dp(6), dp(10), dp(4))
        })
        card.addView(TextView(activity).apply {
            text = "如登录失败，请点“复制诊断信息”并把内容回传。不会自动上传。"
            textSize = 12f
            setTextColor(ContextCompat.getColor(activity, R.color.muted))
            setPadding(dp(10), 0, dp(10), dp(8))
        })

        summary = TextView(activity).apply {
            id = R.id.account_diagnostic_summary
            textSize = 12f
            setTextColor(ContextCompat.getColor(activity, R.color.ink))
            setPadding(dp(10), dp(4), dp(10), dp(10))
            setTextIsSelectable(true)
        }
        card.addView(summary)

        report = TextView(activity).apply {
            id = R.id.account_diagnostic_report
            textSize = 10.5f
            typeface = Typeface.MONOSPACE
            setTextColor(ContextCompat.getColor(activity, R.color.ink))
            setPadding(dp(10), dp(10), dp(10), dp(10))
            background = ContextCompat.getDrawable(activity, R.drawable.bg_field)
            setTextIsSelectable(true)
        }
        card.addView(report)

        card.addView(
            SettingRows.secondaryButton(
                activity,
                R.id.account_diagnostic_copy,
                "复制诊断信息",
                topMarginDp = 10,
            ) { copyReport() },
        )
        card.addView(
            SettingRows.secondaryButton(
                activity,
                R.id.account_diagnostic_clear,
                "清空诊断",
                topMarginDp = 8,
            ) {
                NetworkDiagnostics.clear()
                refresh()
            },
        )
        refresh()
    }

    fun refresh() {
        summary.text = buildString {
            append("版本：")
            append(BuildConfig.VERSION_NAME)
            append(" (")
            append(BuildConfig.VERSION_CODE)
            append(")\n构建标识：")
            append(BuildConfig.DIAGNOSTIC_BUILD_ID.ifBlank { "—" })
            append("\nAPI：")
            append(BuildConfig.BACKEND_BASE_URL)
        }
        report.text = NetworkDiagnostics.formatReport(
            buildId = BuildConfig.DIAGNOSTIC_BUILD_ID,
            versionName = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE,
            apiUrl = BuildConfig.BACKEND_BASE_URL,
        )
    }

    private fun copyReport() {
        val clipboard = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val text = summary.text.toString() + "\n\n" + report.text.toString()
        clipboard.setPrimaryClip(
            ClipData.newPlainText("Bookkeeper TLS 诊断", text),
        )
        Toast.makeText(activity, "诊断信息已复制（未上传）", Toast.LENGTH_SHORT).show()
    }

    private fun dp(value: Int): Int = SettingRows.dp(activity, value)
}

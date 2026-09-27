package com.bookkeeper.app.ui

import android.app.Activity
import android.content.Intent
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.bookkeeper.app.R

/**
 * 一级导航（`月报 ｜ 流水 ｜ 记 ｜ 预算 ｜ 我的`）统一绑定。
 *
 * - 结构复用 `res/layout/view_bottom_nav.xml`（与首页同一套样式与图标）；
 * - 跳转口径与首页完全一致（月报 / 流水 / 记=AI 记账 / 预算 / 我的）；
 * - 同时负责**底部安全区避让**：把系统导航栏高度加到导航栏自身 padding 上，
 *   内容区（导航栏上方的兄弟视图）因此不会被系统栏或导航栏遮挡（F-P5-2）。
 *
 * 首页（`activity_home.xml`）继续使用既有 `home_nav_*` 绑定，不经由本对象，行为不变。
 */
object BottomNav {

    enum class Tab { REPORT, LEDGER, RECORD, BUDGET, PROFILE }

    /** 在 `setContentView` 之后调用：绑定跳转、当前项高亮与底部 Insets。 */
    fun bind(activity: Activity, current: Tab) {
        activity.findViewById<View>(R.id.app_nav_report)?.let {
            it.setOnClickListener { open(activity, ReportActivity::class.java) }
        }
        activity.findViewById<View>(R.id.app_nav_ledger)?.let {
            it.setOnClickListener { open(activity, LedgerListActivity::class.java) }
        }
        activity.findViewById<View>(R.id.app_nav_record)?.let {
            it.setOnClickListener { open(activity, AiEntryActivity::class.java) }
        }
        activity.findViewById<View>(R.id.app_nav_budget)?.let {
            it.setOnClickListener { open(activity, BudgetActivity::class.java) }
        }
        activity.findViewById<View>(R.id.app_nav_profile)?.let {
            it.setOnClickListener { open(activity, ProfileActivity::class.java) }
        }
        highlight(
            activity,
            R.id.app_nav_report_icon,
            R.id.app_nav_report_label,
            current == Tab.REPORT,
        )
        highlight(
            activity,
            R.id.app_nav_ledger_icon,
            R.id.app_nav_ledger_label,
            current == Tab.LEDGER,
        )
        highlight(
            activity,
            R.id.app_nav_budget_icon,
            R.id.app_nav_budget_label,
            current == Tab.BUDGET,
        )
        highlight(
            activity,
            R.id.app_nav_profile_icon,
            R.id.app_nav_profile_label,
            current == Tab.PROFILE,
        )
        activity.findViewById<View>(R.id.app_bottom_nav)?.let { applyBottomInset(it) }
    }

    /**
     * 底部安全区：把系统栏的底部高度加到视图原有 padding 上（幂等，可重复调用）。
     * 非全面屏 / 无系统栏设备上 inset = 0，行为与改造前一致。
     */
    fun applyBottomInset(view: View) {
        val basePaddingBottom = view.getTag(R.id.inset_base_padding) as? Int ?: view.paddingBottom
        view.setTag(R.id.inset_base_padding, basePaddingBottom)
        ViewCompat.setOnApplyWindowInsetsListener(view) { target, insets ->
            val bottom = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom
            target.setPadding(
                target.paddingLeft,
                target.paddingTop,
                target.paddingRight,
                basePaddingBottom + bottom,
            )
            insets
        }
        ViewCompat.requestApplyInsets(view)
    }

    private fun highlight(activity: Activity, iconId: Int, labelId: Int, active: Boolean) {
        val icon = activity.findViewById<ImageView>(iconId)
        val label = activity.findViewById<TextView>(labelId)
        val colorId = if (active) R.color.primary else R.color.muted
        icon?.setColorFilter(ContextCompat.getColor(activity, colorId))
        label?.setTextColor(ContextCompat.getColor(activity, colorId))
    }

    private fun open(activity: Activity, target: Class<*>) {
        activity.startActivity(Intent(activity, target))
    }
}

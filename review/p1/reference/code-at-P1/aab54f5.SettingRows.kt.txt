package com.bookkeeper.app.ui

import android.app.Activity
import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import androidx.appcompat.widget.SwitchCompat
import androidx.core.content.ContextCompat
import com.bookkeeper.app.R

/**
 * 「我的 / 设置 / 首页显示内容 / 导入导出」等页面共用的行组件（0.1.1 P1）。
 *
 * P1 只保证**信息层级、可点击性与状态**（卡片 / 图标 / 卡片化视觉统一由 P4 的 UI 2.0 补齐）；
 * 全部颜色取自语义色 token（浅色 / 深色同源），布局中无硬编码色值。
 */
object SettingRows {

    /** 卡片容器（复用既有 `bg_card`）：后续行都加进这里。 */
    fun card(activity: Activity, parent: LinearLayout, topMarginDp: Int = 12): LinearLayout =
        LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = ContextCompat.getDrawable(activity, R.drawable.bg_card)
            setPadding(dp(activity, 6), dp(activity, 6), dp(activity, 6), dp(activity, 6))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(activity, topMarginDp) }
            parent.addView(this)
        }

    /** 分组标题（卡片外的小标题）。 */
    fun sectionTitle(activity: Activity, parent: LinearLayout, text: String): TextView =
        TextView(activity).apply {
            this.text = text
            textSize = 13f
            setTextColor(ContextCompat.getColor(activity, R.color.muted))
            setPadding(dp(activity, 4), dp(activity, 14), 0, dp(activity, 2))
            parent.addView(this)
        }

    /**
     * 普通行：标题（+ 可选副标题）+ 右侧值 + 箭头。
     * `id` 用于单测定位；`onClick` 非空则可点击（静态说明行传 null）。
     */
    fun row(
        activity: Activity,
        parent: LinearLayout,
        title: String,
        subtitle: String? = null,
        value: String? = null,
        id: Int = View.NO_ID,
        withChevron: Boolean = true,
        onClick: (() -> Unit)? = null,
    ): LinearLayout {
        val row = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(activity, 10), dp(activity, 12), dp(activity, 10), dp(activity, 12))
            if (id != View.NO_ID) this.id = id
            if (onClick != null) {
                isClickable = true
                isFocusable = true
                setOnClickListener { onClick() }
            }
        }

        val texts = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        texts.addView(TextView(activity).apply {
            text = title
            textSize = 15f
            setTextColor(ContextCompat.getColor(activity, R.color.ink))
        })
        if (subtitle != null) {
            texts.addView(TextView(activity).apply {
                text = subtitle
                textSize = 12f
                setTextColor(ContextCompat.getColor(activity, R.color.muted))
            })
        }
        row.addView(texts)

        if (value != null) {
            row.addView(TextView(activity).apply {
                text = value
                textSize = 13f
                setTextColor(ContextCompat.getColor(activity, R.color.muted))
            })
        }
        if (withChevron) {
            row.addView(android.widget.ImageView(activity).apply {
                setImageResource(R.drawable.ic_chevron_right)
                setColorFilter(ContextCompat.getColor(activity, R.color.muted))
                val size = dp(activity, 16)
                layoutParams = LinearLayout.LayoutParams(size, size).apply {
                    marginStart = dp(activity, 6)
                }
            })
        }
        parent.addView(row)
        return row
    }

    /** 开关行（首页显示内容 / 只读开关展示）。返回开关本身便于单测断言与点击。 */
    fun switchRow(
        activity: Activity,
        parent: LinearLayout,
        title: String,
        subtitle: String? = null,
        id: Int = View.NO_ID,
        checked: Boolean,
        onChange: (Boolean) -> Unit,
    ): SwitchCompat {
        // id 给到开关本身（单测直接断言 / 切换开关状态）。
        val row = row(activity, parent, title, subtitle, id = View.NO_ID, withChevron = false)
        // 行的点击也切换开关（整行可点，命中区域更大）。
        val toggle = SwitchCompat(activity).apply {
            if (id != View.NO_ID) this.id = id
            isChecked = checked
            contentDescription = title
            setOnCheckedChangeListener { _, value -> onChange(value) }
        }
        row.isClickable = true
        row.isFocusable = true
        row.setOnClickListener { toggle.toggle() }
        row.addView(toggle)
        return toggle
    }

    /** 单选行（外观三选一）：加入给定 RadioGroup；返回 RadioButton 便于单测断言。 */
    fun radioRow(
        activity: Activity,
        group: RadioGroup,
        title: String,
        id: Int,
        checked: Boolean,
    ): RadioButton {
        val button = RadioButton(activity).apply {
            text = title
            this.id = id
            isChecked = checked
            textSize = 15f
            setTextColor(ContextCompat.getColor(activity, R.color.ink))
            setPadding(dp(activity, 10), dp(activity, 8), dp(activity, 10), dp(activity, 8))
        }
        group.addView(button)
        return button
    }

    /** 静态说明卡 / 说明文字（不可点、无箭头）。 */
    fun note(
        activity: Activity,
        parent: LinearLayout,
        text: String,
        id: Int = View.NO_ID,
    ): TextView =
        TextView(activity).apply {
            if (id != View.NO_ID) this.id = id
            this.text = text
            textSize = 12f
            setTextColor(ContextCompat.getColor(activity, R.color.muted))
            setPadding(dp(activity, 4), dp(activity, 10), dp(activity, 4), dp(activity, 10))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
            parent.addView(this)
        }

    /** 段间距占位（避免每页各自算 margin）。 */
    fun gap(activity: Activity, parent: LinearLayout, heightDp: Int = 8): View =
        View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(activity, heightDp),
            )
            parent.addView(this)
        }

    fun dp(context: Context, value: Int): Int =
        (value * context.resources.displayMetrics.density).toInt()
}

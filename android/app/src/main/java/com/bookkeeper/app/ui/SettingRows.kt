package com.bookkeeper.app.ui

import android.app.Activity
import android.content.Context
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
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
 * P4（UI 2.0）补齐**卡片化视觉**：圆角卡片 / 主色渐变英雄卡 / 行高与分割线 / 字号字阶 / 输入框 / 按钮，
 * 全部颜色取自语义色 token（浅色 / 深色同源，见 `values(-night)/colors.xml`），代码中无硬编码色值。
 *
 * 兼容性：既有调用点（行标题、副标题、右侧值、箭头、开关、单选、说明）语义与 id 均不变，
 * P4 只新增可选参数（`iconRes` / `dividerBefore`）与新组件（`heroCard` / `divider` / `field` / 按钮）。
 */
object SettingRows {

    /** 卡片容器（既有 `bg_card`：18dp 圆角 + surface 底）：后续行都加进这里。 */
    fun card(activity: Activity, parent: LinearLayout, topMarginDp: Int = 12): LinearLayout =
        LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = ContextCompat.getDrawable(activity, R.drawable.bg_card)
            setPadding(dp(activity, 8), dp(activity, 8), dp(activity, 8), dp(activity, 8))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(activity, topMarginDp) }
            parent.addView(this)
        }

    /**
     * 英雄卡（0.1.2 设计基线 `bg_hero`：soft 渐变 + 22dp 圆角）：承载身份区 / 余额等需要强调的内容。
     * 卡内文字请用 [onHeroPrimary] / [onHeroMuted] 取色，保证浅色渐变底上可读。
     */
    fun heroCard(activity: Activity, parent: LinearLayout, topMarginDp: Int = 12): LinearLayout =
        LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = ContextCompat.getDrawable(activity, R.drawable.bg_hero)
            setPadding(dp(activity, 18), dp(activity, 18), dp(activity, 18), dp(activity, 18))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(activity, topMarginDp) }
            parent.addView(this)
        }

    /** 英雄卡主文字色（`on_primary`）。 */
    fun onHeroPrimary(activity: Activity): Int = ContextCompat.getColor(activity, R.color.on_hero)

    /** 英雄卡次要文字色（`on_primary_muted`）。 */
    fun onHeroMuted(activity: Activity): Int = ContextCompat.getColor(activity, R.color.on_hero_muted)

    /** 分组标题（卡片外的小标题）。 */
    fun sectionTitle(activity: Activity, parent: LinearLayout, text: String): TextView =
        TextView(activity).apply {
            this.text = text
            textSize = 13f
            setTextColor(ContextCompat.getColor(activity, R.color.muted))
            setPadding(dp(activity, 4), dp(activity, 18), 0, dp(activity, 6))
            parent.addView(this)
        }

    /**
     * 普通行：可选前置图标 + 标题（+ 可选副标题）+ 右侧值 + 箭头。
     * `id` 用于单测定位；`onClick` 非空则可点击（静态说明行传 null）。
     * `iconRes` 非空时在左侧画一个 32dp 圆形浅底图标（`bg_icon_circle`，图标取主色）。
     */
    fun row(
        activity: Activity,
        parent: LinearLayout,
        title: String,
        subtitle: String? = null,
        value: String? = null,
        id: Int = View.NO_ID,
        /**
         * 右箭头（chevron）显隐。`null` = **自动**：仅当 [onClick] 非空（该行真的可点击）时才绘制，
         * 避免「不可点击的行带装饰性箭头」这类交互语义不一致（N-P5-2）。
         */
        withChevron: Boolean? = null,
        iconRes: Int? = null,
        dividerBefore: Boolean = false,
        onClick: (() -> Unit)? = null,
    ): LinearLayout {
        if (dividerBefore) divider(activity, parent)
        val row = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(activity, 52)
            setPadding(dp(activity, 12), dp(activity, 12), dp(activity, 12), dp(activity, 12))
            if (id != View.NO_ID) this.id = id
            if (onClick != null) {
                isClickable = true
                isFocusable = true
                setOnClickListener { onClick() }
            }
        }

        if (iconRes != null) {
            val box = android.widget.FrameLayout(activity).apply {
                background = ContextCompat.getDrawable(activity, R.drawable.bg_icon_circle)
                val size = dp(activity, 32)
                layoutParams = LinearLayout.LayoutParams(size, size).apply {
                    marginEnd = dp(activity, 12)
                }
            }
            box.addView(android.widget.ImageView(activity).apply {
                setImageResource(iconRes)
                setColorFilter(ContextCompat.getColor(activity, R.color.primary))
                val icon = dp(activity, 18)
                layoutParams = android.widget.FrameLayout.LayoutParams(icon, icon).apply {
                    gravity = Gravity.CENTER
                }
            })
            row.addView(box)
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
        if (withChevron ?: (onClick != null)) {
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

    /** 行与行之间的分割线（`outline`，左侧留出与文字对齐的缩进）。 */
    fun divider(activity: Activity, parent: LinearLayout, insetDp: Int = 12): View =
        View(activity).apply {
            setBackgroundColor(ContextCompat.getColor(activity, R.color.outline))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(activity, 1),
            ).apply { marginStart = dp(activity, insetDp) }
            parent.addView(this)
        }

    /** 输入框（`bg_field` 圆角底 + `ink` 文字 + `muted` hint）：44dp 高，统一到 UI 2.0。 */
    fun field(
        activity: Activity,
        id: Int,
        hint: String,
        inputType: Int = InputType.TYPE_CLASS_TEXT,
        topMarginDp: Int = 8,
    ): EditText =
        EditText(activity).apply {
            this.id = id
            this.hint = hint
            this.inputType = inputType
            background = ContextCompat.getDrawable(activity, R.drawable.bg_field)
            setTextColor(ContextCompat.getColor(activity, R.color.ink))
            setHintTextColor(ContextCompat.getColor(activity, R.color.muted))
            textSize = 14f
            setPadding(dp(activity, 12), 0, dp(activity, 12), 0)
            minimumHeight = dp(activity, 44)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(activity, 44),
            ).apply { topMargin = dp(activity, topMarginDp) }
        }

    /** 主按钮（`bg_button_primary` + `on_primary` 文字），用于页面主操作。 */
    fun primaryButton(
        activity: Activity,
        id: Int,
        label: String,
        topMarginDp: Int = 12,
        onClick: () -> Unit,
    ): Button =
        Button(activity).apply {
            this.id = id
            text = label
            isAllCaps = false
            textSize = 15f
            background = ContextCompat.getDrawable(activity, R.drawable.bg_button_primary)
            setTextColor(ContextCompat.getColor(activity, R.color.on_primary))
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setPadding(dp(activity, 12), 0, dp(activity, 12), 0)
            minimumHeight = dp(activity, 48)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(activity, 48),
            ).apply { topMargin = dp(activity, topMarginDp) }
            setOnClickListener { onClick() }
        }

    /** 次按钮（`bg_button_secondary` + `ink` 文字），用于次要 / 破坏性以外的操作。 */
    fun secondaryButton(
        activity: Activity,
        id: Int,
        label: String,
        topMarginDp: Int = 12,
        onClick: () -> Unit,
    ): Button =
        Button(activity).apply {
            this.id = id
            text = label
            isAllCaps = false
            textSize = 15f
            background = ContextCompat.getDrawable(activity, R.drawable.bg_button_secondary)
            setTextColor(ContextCompat.getColor(activity, R.color.ink))
            setPadding(dp(activity, 12), 0, dp(activity, 12), 0)
            minimumHeight = dp(activity, 48)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(activity, 48),
            ).apply { topMargin = dp(activity, topMarginDp) }
            setOnClickListener { onClick() }
        }

    /** 开关行（首页显示内容 / 只读开关展示）。返回开关本身便于单测断言与点击。 */
    fun switchRow(
        activity: Activity,
        parent: LinearLayout,
        title: String,
        subtitle: String? = null,
        id: Int = View.NO_ID,
        checked: Boolean,
        dividerBefore: Boolean = false,
        onChange: (Boolean) -> Unit,
    ): SwitchCompat {
        // id 给到开关本身（单测直接断言 / 切换开关状态）。
        val row = row(
            activity, parent, title, subtitle,
            id = View.NO_ID, withChevron = false, dividerBefore = dividerBefore,
        )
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

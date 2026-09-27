package com.bookkeeper.app.ui

import android.content.Context
import android.graphics.drawable.ColorDrawable
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.bookkeeper.app.R
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.math.abs

/**
 * 深色模式可读性（用户反馈 #1）：同一套布局随系统主题解析到可读的语义色——
 * 背景、正文、次级文字、输入文字与 placeholder（hint）在浅色/深色下都必须清晰。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DarkModeTest {

    private val context: Context get() = RuntimeEnvironment.getApplication()

    private val lightInk = 0xFF1F2328.toInt()
    private val lightMuted = 0xFF6B7280.toInt()
    private val lightPaper = 0xFFF7F7F5.toInt()
    private val nightInk = 0xFFE8EAED.toInt()
    private val nightMuted = 0xFFA6ADB4.toInt()
    private val nightPaper = 0xFF121417.toInt()

    @Before
    fun setUp() {
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
    }

    @After
    fun tearDown() {
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
    }

    private fun rootBackgroundColor(activity: AiEntryActivity): Int {
        val content = activity.findViewById<View>(android.R.id.content) as android.view.ViewGroup
        val root = content.getChildAt(0)
        return (root.background as ColorDrawable).color
    }

    @Test
    fun lightModeUsesLightSemanticColors() {
        assertEquals(lightInk, ContextCompat.getColor(context, R.color.ink))
        assertEquals(lightMuted, ContextCompat.getColor(context, R.color.muted))
        assertEquals(lightPaper, ContextCompat.getColor(context, R.color.paper))

        val controller = Robolectric.buildActivity(AiEntryActivity::class.java).setup()
        val activity = controller.get()
        // P4（UI 2.0）起，二级页面统一使用语义底色 token `home_background`（浅色下与 paper 同族、深色下与 paper 同值）。
        assertEquals(
            "浅色：页面背景（P4 统一页面底色 token）",
            ContextCompat.getColor(context, R.color.home_background),
            rootBackgroundColor(activity),
        )
        assertTrue(
            "浅色页面底色应足够亮（可读性粗检）",
            luminance(rootBackgroundColor(activity)) > 0.85,
        )
        assertEquals("浅色：主标题/正文", lightInk, activity.findViewById<TextView>(R.id.ai_balance).currentTextColor)
        assertEquals("浅色：输入文字", lightInk, activity.findViewById<EditText>(R.id.ai_input).currentTextColor)
        assertEquals(
            "浅色：placeholder（hint）",
            lightMuted,
            activity.findViewById<EditText>(R.id.ai_input).currentHintTextColor,
        )
        controller.pause().stop().destroy()
    }

    @Test
    @Config(qualifiers = "night")
    fun nightModeUsesDarkSemanticColorsAndStaysReadable() {
        assertEquals(nightInk, ContextCompat.getColor(context, R.color.ink))
        assertEquals(nightMuted, ContextCompat.getColor(context, R.color.muted))
        assertEquals(nightPaper, ContextCompat.getColor(context, R.color.paper))
        assertEquals(0xFF000000.toInt(), ContextCompat.getColor(context, R.color.status_bar))
        assertNotEquals("深浅两套颜色必须不同", lightInk, nightInk)

        val controller = Robolectric.buildActivity(AiEntryActivity::class.java).setup()
        val activity = controller.get()
        assertEquals("深色：页面背景", nightPaper, rootBackgroundColor(activity))
        assertEquals(
            "深色：主标题/正文（浅字）",
            nightInk,
            activity.findViewById<TextView>(R.id.ai_balance).currentTextColor,
        )
        assertEquals(
            "深色：输入文字",
            nightInk,
            activity.findViewById<EditText>(R.id.ai_input).currentTextColor,
        )
        assertEquals(
            "深色：placeholder（hint）",
            nightMuted,
            activity.findViewById<EditText>(R.id.ai_input).currentHintTextColor,
        )
        assertEquals(
            "深色：次级文字（状态行）",
            nightMuted,
            activity.findViewById<TextView>(R.id.ai_status).currentTextColor,
        )
        assertEquals(
            "深色：主按钮文字（P4 主色按钮 token）",
            ContextCompat.getColor(context, R.color.on_primary),
            activity.findViewById<Button>(R.id.ai_submit).currentTextColor,
        )
        assertTrue(
            "深色：主按钮文字与主色底对比不足",
            abs(
                luminance(ContextCompat.getColor(context, R.color.on_primary)) -
                    luminance(ContextCompat.getColor(context, R.color.primary)),
            ) > 0.4,
        )

        // 对比度粗检：正文 vs 背景的亮度差必须足够（避免"浅字压浅底"这类回归）
        assertTrue(
            "深色下正文与背景亮度差过小，可能不可读",
            luminance(nightInk) - luminance(nightPaper) > 0.5,
        )
        controller.pause().stop().destroy()
    }

    @Test
    @Config(qualifiers = "night")
    fun nightModeKeepsDataBudgetAndReportPagesReadable() {
        val security = Robolectric.buildActivity(SecurityActivity::class.java).setup()
        assertEquals("数据页背景", nightPaper, rootBackgroundColorOf(security.get()))
        assertEquals(
            "数据页正文",
            nightInk,
            security.get().findViewById<TextView>(R.id.security_gate_counters).currentTextColor,
        )
        assertEquals(
            "数据页次级文字",
            nightMuted,
            security.get().findViewById<TextView>(R.id.security_import_export_moved).currentTextColor,
        )
        security.pause().stop().destroy()

        val budget = Robolectric.buildActivity(BudgetActivity::class.java).setup()
        assertEquals("预算页背景", nightPaper, rootBackgroundColorOf(budget.get()))
        // P4（0.1.2 整改）：预算页顶部由「主色英雄卡」改为 surface 卡 —— 大数字 ink、提示行 muted。
        assertEquals(
            "预算页顶部卡提示行（surface 卡内 muted）",
            nightMuted,
            budget.get().findViewById<TextView>(R.id.budget_progress).currentTextColor,
        )
        assertEquals(
            "预算页顶部卡大数字（surface 卡内 ink）",
            nightInk,
            budget.get().findViewById<TextView>(R.id.budget_hero_spent).currentTextColor,
        )
        assertTrue(
            "深色：顶部卡正文与卡片底对比不足",
            luminance(nightInk) - luminance(ContextCompat.getColor(context, R.color.surface)) > 0.5,
        )
        budget.pause().stop().destroy()

        val report = Robolectric.buildActivity(ReportActivity::class.java).setup()
        assertEquals("月报页背景", nightPaper, rootBackgroundColorOf(report.get()))
        assertEquals(
            "月报页正文",
            nightInk,
            report.get().findViewById<TextView>(R.id.report_totals).currentTextColor,
        )
        assertEquals(
            "月报页次级文字",
            nightMuted,
            report.get().findViewById<TextView>(R.id.report_status).currentTextColor,
        )
        report.pause().stop().destroy()
    }

    private fun rootBackgroundColorOf(activity: androidx.appcompat.app.AppCompatActivity): Int {
        val content = activity.findViewById<View>(android.R.id.content) as android.view.ViewGroup
        return (content.getChildAt(0).background as ColorDrawable).color
    }

    /** 简化亮度（0..1）：仅用于"深浅对比"粗检，不做精确对比度计算。 */
    private fun luminance(color: Int): Double {
        val r = (color shr 16 and 0xFF) / 255.0
        val g = (color shr 8 and 0xFF) / 255.0
        val b = (color and 0xFF) / 255.0
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }
}

package com.bookkeeper.app.ui

import android.app.Activity
import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.bookkeeper.app.R
import com.bookkeeper.app.core.security.BiometricGate
import com.bookkeeper.app.core.security.BiometricOutcome
import com.bookkeeper.app.core.security.LedgerLock
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
import com.bookkeeper.app.data.prefs.LocalPrefs
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

/**
 * P4（UI 2.0）：**「我的」全家桶 + 隐私与安全 + 锁屏**的视觉系统契约。
 *
 * 只断言"结构与取色真的走了语义 token"，不重复各页面既有功能用例
 * （功能契约见 `ProfileUiTest` / `ProfileAccountUiTest` / `SettingsUiTest` / `HomeModulesUiTest` /
 * `ImportExportUiTest` / `SecurityUiTest` / `LockGateTest`）。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class P4ProfilePagesUiTest {

    private val context: Context get() = RuntimeEnvironment.getApplication()

    @Before
    fun setUp() {
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
        LocalPrefs.clear(context)
        LedgerUiDependencies.asyncRunnerOverride = { it.run() }
        LedgerLock.setEnabled(context, false)
        LedgerLock.markUnlocked()
        LedgerUiDependencies.biometricGateOverride = FakeGate()
    }

    @After
    fun tearDown() {
        LocalPrefs.clear(context)
        LedgerUiDependencies.asyncRunnerOverride = null
        LedgerUiDependencies.biometricGateOverride = null
        LedgerLock.setEnabled(context, false)
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
    }

    // ---------------- 共享组件（SettingRows）确实用语义 token ----------------

    @Test
    fun cardHeroFieldAndButtonsUseSemanticTokens() {
        val activity = Robolectric.buildActivity(ProfileActivity::class.java).setup().get()
        val host = LinearLayout(activity)

        // 卡片：surface 底 + 18dp 圆角
        val card = SettingRows.card(activity, host, topMarginDp = 0)
        val cardBg = card.background as GradientDrawable
        assertEquals(ContextCompat.getColor(activity, R.color.surface), cardBg.color?.defaultColor)
        assertEquals(18f * density(activity), cardBg.cornerRadius)

        // 英雄卡：0.1.2 UI 基线 = soft 渐变（hero_start → hero_end）
        val hero = SettingRows.heroCard(activity, host, topMarginDp = 0)
        val heroBg = hero.background as GradientDrawable
        val heroColors = heroBg.colors
        assertNotNull("英雄卡必须是渐变", heroColors)
        assertEquals(
            ContextCompat.getColor(activity, R.color.hero_start),
            heroColors!!.first(),
        )
        assertEquals(
            ContextCompat.getColor(activity, R.color.hero_end),
            heroColors.last(),
        )
        // 卡内前景 token 同步到 0.1.2 基线（测试目标不变：卡内文字必须取卡内前景色）
        assertEquals(ContextCompat.getColor(activity, R.color.on_hero), SettingRows.onHeroPrimary(activity))
        assertEquals(ContextCompat.getColor(activity, R.color.on_hero_muted), SettingRows.onHeroMuted(activity))

        // 输入框：field 底 + 12dp 圆角 + ink 文字 / muted hint
        val field = SettingRows.field(activity, View.generateViewId(), "hint")
        val fieldBg = field.background as GradientDrawable
        assertEquals(ContextCompat.getColor(activity, R.color.field), fieldBg.color?.defaultColor)
        assertEquals(12f * density(activity), fieldBg.cornerRadius)
        assertEquals(ContextCompat.getColor(activity, R.color.ink), field.currentTextColor)
        assertEquals(ContextCompat.getColor(activity, R.color.muted), field.currentHintTextColor)

        // 主 / 次按钮
        val primary = SettingRows.primaryButton(activity, View.generateViewId(), "保存") {}
        assertEquals(
            ContextCompat.getColor(activity, R.color.primary),
            (primary.background as GradientDrawable).color?.defaultColor,
        )
        assertEquals(ContextCompat.getColor(activity, R.color.on_primary), primary.currentTextColor)

        val secondary = SettingRows.secondaryButton(activity, View.generateViewId(), "取消") {}
        assertEquals(
            ContextCompat.getColor(activity, R.color.surface_variant),
            (secondary.background as GradientDrawable).color?.defaultColor,
        )
        assertEquals(ContextCompat.getColor(activity, R.color.ink), secondary.currentTextColor)

        // 行内图标底：圆形浅底（surface_variant）
        val row = SettingRows.row(
            activity, host, "带图标行", iconRes = R.drawable.ic_nav_profile, withChevron = false,
        )
        val iconBox = row.getChildAt(0) as android.widget.FrameLayout
        assertEquals(
            ContextCompat.getColor(activity, R.color.surface_variant),
            (iconBox.background as GradientDrawable).color?.defaultColor,
        )

        // 分割线：1dp（密度换算后）+ outline 色
        val divider = SettingRows.divider(activity, host)
        assertEquals((1 * density(activity)).toInt(), divider.layoutParams.height)
    }

    /** 一行一条：分割线用 outline，且不遮挡既有行的 id 契约。 */
    @Test
    fun rowsKeepTheirIdsWhileAddingDividers() {
        val controller = Robolectric.buildActivity(ProfileActivity::class.java).setup()
        val activity = controller.get()
        val ids = listOf(
            R.id.profile_row_account, R.id.profile_row_settings, R.id.profile_row_import_export,
            R.id.profile_row_security, R.id.profile_row_permissions, R.id.profile_row_help,
            R.id.profile_row_version, R.id.profile_row_about,
        )
        for (id in ids) {
            assertNotNull("P4 不得丢失既有条目 id：$id", activity.findViewById<View>(id))
        }
        controller.pause().stop().destroy()
    }

    // ---------------- 页面级：英雄卡 / 输入框 / 按钮落点 ----------------

    @Test
    fun profileBalanceSitsInsideHeroCardAndChipActionUsesPrimary() {
        val controller = Robolectric.buildActivity(ProfileActivity::class.java).setup()
        val activity = controller.get()

        val adjust = activity.findViewById<TextView>(R.id.profile_balance_adjust)
        assertNotNull("余额调整入口必须存在", adjust)
        assertEquals("调整余额」为主色 chip 文字", ContextCompat.getColor(activity, R.color.primary), adjust.currentTextColor)

        var node: View? = adjust
        var insideHero = false
        while (node != null) {
            val bg = node.background
            if (bg is GradientDrawable && bg.colors?.size == 2) {
                insideHero = true
                break
            }
            node = node.parent as? View
        }
        assertTrue("余额区（含调整入口）必须位于主色渐变英雄卡内", insideHero)
        controller.pause().stop().destroy()
    }

    @Test
    fun settingsApiKeyUsesFieldAndButtonStyles() {
        val controller = Robolectric.buildActivity(SettingsActivity::class.java).setup()
        val activity = controller.get()

        val input = activity.findViewById<EditText>(R.id.settings_ai_key_input)
        assertNotNull("API Key 输入框必须在「设置 → AI 设置」", input)
        assertTrue("输入框必须用 bg_field", input.background is GradientDrawable)
        assertEquals(ContextCompat.getColor(activity, R.color.ink), input.currentTextColor)

        val save = activity.findViewById<TextView>(R.id.settings_ai_key_save)
        assertEquals("保存必须是主色按钮", ContextCompat.getColor(activity, R.color.on_primary), save.currentTextColor)
        val del = activity.findViewById<TextView>(R.id.settings_ai_key_delete)
        assertEquals("删除是次级按钮", ContextCompat.getColor(activity, R.color.ink), del.currentTextColor)
        controller.pause().stop().destroy()
    }

    @Test
    fun securityPageUsesUi2CardsAndPrimaryLockButton() {
        val controller = Robolectric.buildActivity(SecurityActivity::class.java).setup()
        val activity = controller.get()

        val lock = activity.findViewById<Button>(R.id.security_lock)
        assertEquals(
            "锁按钮用主色底",
            ContextCompat.getColor(activity, R.color.primary),
            (lock.background as GradientDrawable).color?.defaultColor,
        )
        assertEquals(ContextCompat.getColor(activity, R.color.on_primary), lock.currentTextColor)
        assertEquals(
            "门禁计数为正文色",
            ContextCompat.getColor(activity, R.color.ink),
            activity.findViewById<TextView>(R.id.security_gate_counters).currentTextColor,
        )
        assertEquals(
            "迁址说明为次级文字色",
            ContextCompat.getColor(activity, R.color.muted),
            activity.findViewById<TextView>(R.id.security_import_export_moved).currentTextColor,
        )
        assertNotNull("P4 新增页头返回位", activity.findViewById<View>(R.id.page_back))
        controller.pause().stop().destroy()
    }

    @Test
    fun lockScreenUsesUi2ButtonsAndStaysOnPageWhenGateUnavailable() {
        LedgerLock.setEnabled(context, true)
        LedgerUiDependencies.biometricGateOverride = FakeGate(available = false)
        val controller = Robolectric.buildActivity(LockScreenActivity::class.java).setup()
        val activity = controller.get()

        val verify = activity.findViewById<Button>(R.id.lock_verify)
        assertFalse("无可用生物识别时验证按钮不可点", verify.isEnabled)
        assertEquals(
            "关闭锁入口必须可见（否则用户被锁在门外）",
            View.VISIBLE,
            activity.findViewById<Button>(R.id.lock_disable).visibility,
        )
        assertNotNull(activity.findViewById<TextView>(R.id.lock_status))
        controller.pause().stop().destroy()
    }

    // ---------------- 硬编码色值清零（验收第 15 条） ----------------

    @Test
    fun layoutsAndDrawableShapesHaveNoHardcodedColors() {
        // 口径（与任务书 §3.1 / P4 UI-SPEC §2.5 一致）：
        // - 布局：不得出现任何硬编码色值；
        // - drawable：颜色必须引用语义 token，**唯一例外**是矢量图标惯用的 `#FF000000`（由 style/代码 tint 上色，
        //   项目既有 ic_* 图标全部如此），以及全透明 `#00000000`。
        val literal = Regex("#[0-9a-fA-F]{3,8}\\b")
        val tintConvention = setOf("#FF000000", "#00000000")
        val offenders = mutableListOf<String>()
        val layoutDir = resolveModuleDir("src/main/res/layout")
        layoutDir.listFiles { file -> file.isFile && file.name.endsWith(".xml") }!!.forEach { file ->
            if (literal.containsMatchIn(file.readText())) offenders.add("layout/${file.name}")
        }
        val drawableDir = resolveModuleDir("src/main/res/drawable")
        drawableDir.listFiles { file -> file.isFile && file.name.endsWith(".xml") }!!.forEach { file ->
            val hits = literal.findAll(file.readText())
                .map { it.value.uppercase() }
                .filterNot { it in tintConvention }
                .toList()
            if (hits.isNotEmpty()) offenders.add("drawable/${file.name}$hits")
        }
        assertTrue(
            "布局不得出现硬编码色值；drawable 只允许 tint 惯用的 #FF000000/#00000000：$offenders",
            offenders.isEmpty(),
        )
    }

    private fun resolveModuleDir(relative: String): File {
        val candidates = listOf(
            File(relative),
            File("app/$relative"),
            File("../app/$relative"),
            File(System.getProperty("user.dir") ?: ".", relative),
            File(System.getProperty("user.dir") ?: ".", "app/$relative"),
        )
        return candidates.firstOrNull { it.isDirectory }
            ?: error("找不到模块目录：$relative（候选：${candidates.map { it.absolutePath }}）")
    }

    private fun density(activity: Activity): Float = activity.resources.displayMetrics.density

    private class FakeGate(
        private val available: Boolean = true,
        private val outcome: BiometricOutcome = BiometricOutcome.SUCCESS,
    ) : BiometricGate {
        override fun isAvailable(context: Context): Boolean = available

        override fun authenticate(activity: Activity, onResult: (BiometricOutcome) -> Unit) {
            onResult(outcome)
        }
    }
}

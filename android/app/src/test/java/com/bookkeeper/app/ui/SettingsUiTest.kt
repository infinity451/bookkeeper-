package com.bookkeeper.app.ui

import android.content.Context
import android.content.Intent
import android.os.Looper
import android.view.View
import android.widget.EditText
import android.widget.RadioButton
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AppCompatDelegate
import com.bookkeeper.app.R
import com.bookkeeper.app.core.ai.AiMode
import com.bookkeeper.app.core.ai.UserKeyStore
import com.bookkeeper.app.core.model.PayMethod
import com.bookkeeper.app.core.model.TxType
import com.bookkeeper.app.core.security.LedgerLock
import com.bookkeeper.app.data.db.LedgerDao
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
import com.bookkeeper.app.data.prefs.LocalPrefs
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * 设置页（0.1.1 决策 6 / 23 / 25）：外观三选一、默认支付方式、AI 设置（API Key 唯一落点）、首页显示内容入口。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SettingsUiTest {

    private val context: Context get() = RuntimeEnvironment.getApplication()

    @Before
    fun setUp() {
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
        context.getSharedPreferences(UserKeyStore.PREFS_NAME, 0).edit().clear().commit()
        LocalPrefs.clear(context)
        AiEntryDependencies.modeOverride = null
        LedgerUiDependencies.asyncRunnerOverride = { it.run() }
        LedgerLock.setEnabled(context, false)
        LedgerLock.markUnlocked()
    }

    @After
    fun tearDown() {
        // AppCompat 的外观切换会向主线程投递"重建页面"任务（Robolectric 默认暂停 looper），
        // 先清空队列，避免对已销毁页面执行重建。
        shadowOf(Looper.getMainLooper()).idle()
        AiEntryDependencies.modeOverride = null
        LocalPrefs.clear(context)
        context.getSharedPreferences(UserKeyStore.PREFS_NAME, 0).edit().clear().commit()
        LedgerUiDependencies.asyncRunnerOverride = null
        LedgerLock.setEnabled(context, false)
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
    }

    private fun launch() = Robolectric.buildActivity(SettingsActivity::class.java).setup()

    @Test
    fun appearanceHasThreeOptionsAndPersistsWithImmediateEffect() {
        val controller = launch()
        val activity = controller.get()
        // ① 三个选项真实渲染，且默认 = 跟随系统
        assertTrue(activity.findViewById<RadioButton>(R.id.settings_appearance_system).isChecked)
        assertFalse(activity.findViewById<RadioButton>(R.id.settings_appearance_light).isChecked)
        assertFalse(activity.findViewById<RadioButton>(R.id.settings_appearance_dark).isChecked)
        assertEquals(
            "跟随系统",
            activity.findViewById<RadioButton>(R.id.settings_appearance_system).text.toString(),
        )
        assertEquals(
            "浅色",
            activity.findViewById<RadioButton>(R.id.settings_appearance_light).text.toString(),
        )
        assertEquals(
            "深色",
            activity.findViewById<RadioButton>(R.id.settings_appearance_dark).text.toString(),
        )

        // ② 选择 + 即时生效。
        // 说明：AppCompat 的 setDefaultNightMode 会**重建存活页面**（框架行为）；Robolectric 下该重建
        // 与窗口销毁存在框架级竞态。这里先让页面走完真实销毁生命周期，再通过同一视图树上**真实挂载的
        // 监听器**触发选择 —— 本页的契约（写本机偏好 + 立即切换全局外观模式）仍被逐项验证，
        // 页面重建交由 AppCompat（不属被测契约）。
        controller.pause().stop().destroy()
        shadowOf(Looper.getMainLooper()).idle()

        activity.findViewById<RadioButton>(R.id.settings_appearance_light).performClick()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(LocalPrefs.APPEARANCE_LIGHT, LocalPrefs.appearance(context))
        assertEquals(
            "浅色应即时生效",
            AppCompatDelegate.MODE_NIGHT_NO,
            AppCompatDelegate.getDefaultNightMode(),
        )
        activity.findViewById<RadioButton>(R.id.settings_appearance_dark).performClick()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(LocalPrefs.APPEARANCE_DARK, LocalPrefs.appearance(context))
        assertEquals(
            "深色应即时生效",
            AppCompatDelegate.MODE_NIGHT_YES,
            AppCompatDelegate.getDefaultNightMode(),
        )

        // ③ 持久化：重新打开页面按已保存偏好选中（此处不再切换外观，避免重建路径）。
        val reopened = launch()
        assertTrue(
            "重新打开后应选中已保存的深色",
            reopened.get().findViewById<RadioButton>(R.id.settings_appearance_dark).isChecked,
        )
        reopened.pause().stop().destroy()
        shadowOf(Looper.getMainLooper()).idle()

        // ④ 第三个选项同样可切换并即时生效（跟随系统）。
        activity.findViewById<RadioButton>(R.id.settings_appearance_system).performClick()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(LocalPrefs.APPEARANCE_SYSTEM, LocalPrefs.appearance(context))
        assertEquals(
            AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM,
            AppCompatDelegate.getDefaultNightMode(),
        )
    }

    @Test
    fun defaultPayMethodAffectsOnlyNewManualEntryInitialSelection() {
        val helper = LedgerDatabaseHelper(context)
        val dao = LedgerDao(helper)
        dao.insertTransaction(
            TxType.EXPENSE, 500, dao.catalog().leafByPath("餐饮·三餐")!!.id,
            LocalDate.of(2026, 9, 1), "午饭", PayMethod.WECHAT,
        )
        val existingId = dao.transactions().first().id
        helper.close()

        val controller = launch()
        val activity = controller.get()
        val spinner = activity.findViewById<Spinner>(R.id.settings_default_pay)
        assertEquals(
            "未设置时默认选中现金",
            PayMethod.entries.indexOf(PayMethod.CASH),
            spinner.selectedItemPosition,
        )

        spinner.setSelection(PayMethod.entries.indexOf(PayMethod.ALIPAY))
        assertEquals(PayMethod.ALIPAY, LocalPrefs.defaultPayMethod(context))
        assertTrue(
            "应给出保存提示",
            activity.findViewById<TextView>(R.id.settings_status).text.toString().contains("支付宝"),
        )
        controller.pause().stop().destroy()

        // 新建：初始选中项 = 默认支付方式
        val create = Robolectric.buildActivity(ManualEntryActivity::class.java).setup()
        assertEquals(
            "手动记账新建时初始选中项应为设置值",
            PayMethod.entries.indexOf(PayMethod.ALIPAY),
            create.get().findViewById<Spinner>(R.id.manual_pay).selectedItemPosition,
        )
        create.pause().stop().destroy()

        // 编辑既有流水：按原值回填，不被设置覆盖
        val edit = Robolectric.buildActivity(
            ManualEntryActivity::class.java,
            Intent(context, ManualEntryActivity::class.java)
                .putExtra(ManualEntryActivity.EXTRA_TX_ID, existingId),
        ).setup()
        assertEquals(
            "编辑既有流水必须按原值回填",
            PayMethod.entries.indexOf(PayMethod.WECHAT),
            edit.get().findViewById<Spinner>(R.id.manual_pay).selectedItemPosition,
        )
        edit.pause().stop().destroy()
    }

    @Test
    fun aiKeyEntryLivesInSettingsAndNeverShowsFullKey() {
        AiEntryDependencies.modeOverride = AiMode.USER_KEY
        val controller = launch()
        val activity = controller.get()
        assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.settings_ai_key_box).visibility)
        assertTrue(
            "应标明当前是模式 B",
            activity.findViewById<TextView>(R.id.settings_ai_mode).text.toString().contains("模式 B"),
        )
        assertTrue(
            "未配置时应提示",
            activity.findViewById<TextView>(R.id.settings_ai_key_status).text.toString().contains("未配置"),
        )

        activity.findViewById<EditText>(R.id.settings_ai_key_input).setText("sk-settings-test-1234")
        activity.findViewById<TextView>(R.id.settings_ai_key_save).performClick()
        val status = activity.findViewById<TextView>(R.id.settings_ai_key_status).text.toString()
        assertTrue("应显示已配置", status.contains("已配置"))
        assertTrue("只显示掩码", status.contains("****1234"))
        assertFalse("不得显示完整 Key", status.contains("sk-settings-test-1234"))
        assertEquals("sk-settings-test-1234", UserKeyStore.load(context))

        activity.findViewById<TextView>(R.id.settings_ai_key_delete).performClick()
        assertEquals(null, UserKeyStore.load(context))
        assertTrue(
            activity.findViewById<TextView>(R.id.settings_ai_key_status).text.toString().contains("未配置"),
        )
        controller.pause().stop().destroy()
    }

    @Test
    fun gatewayModeHidesKeyEditorAndShowsModeA() {
        AiEntryDependencies.modeOverride = AiMode.GATEWAY
        val controller = launch()
        val activity = controller.get()
        assertEquals(View.GONE, activity.findViewById<View>(R.id.settings_ai_key_box).visibility)
        assertTrue(
            "应标明当前是模式 A",
            activity.findViewById<TextView>(R.id.settings_ai_mode).text.toString().contains("模式 A"),
        )
        controller.pause().stop().destroy()
    }

    @Test
    fun homeModulesRowShowsCountAndOpensModulesPage() {
        LocalPrefs.setHomeModuleVisible(context, LocalPrefs.MODULE_BALANCE, false)
        LocalPrefs.setHomeModuleVisible(context, LocalPrefs.MODULE_RECENT, false)
        val controller = launch()
        val activity = controller.get()

        val row = activity.findViewById<View>(R.id.settings_home_modules_row)
        val rowTexts = collectTexts(row)
        assertTrue("应显示已显示模块数：$rowTexts", rowTexts.any { it.contains("已显示 2/4") })

        row.performClick()
        assertEquals(
            "应进入「首页显示内容」二级页",
            HomeModulesActivity::class.java.name,
            shadowOf(activity).nextStartedActivity?.component?.className,
        )
        controller.pause().stop().destroy()
    }

    private fun collectTexts(root: View): List<String> {
        val out = mutableListOf<String>()
        fun walk(view: View) {
            if (view is TextView) out.add(view.text.toString())
            if (view is android.view.ViewGroup) {
                for (index in 0 until view.childCount) walk(view.getChildAt(index))
            }
        }
        walk(root)
        return out
    }
}

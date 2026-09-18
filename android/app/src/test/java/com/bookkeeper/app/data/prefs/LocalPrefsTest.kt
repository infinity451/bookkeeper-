package com.bookkeeper.app.data.prefs

import android.content.Context
import com.bookkeeper.app.core.model.PayMethod
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * 0.1.1 本机偏好（外观 / 首页模块显隐 / 本地昵称 / 默认支付方式）：
 * 默认值、持久化、非法值回落；全部只存本机 SharedPreferences。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LocalPrefsTest {

    private val context: Context get() = RuntimeEnvironment.getApplication()

    @Before
    fun setUp() {
        LocalPrefs.clear(context)
    }

    @After
    fun tearDown() {
        LocalPrefs.clear(context)
    }

    @Test
    fun defaultsAreSystemAppearanceAllModulesVisibleBookkeeperAndCash() {
        assertEquals(LocalPrefs.APPEARANCE_SYSTEM, LocalPrefs.appearance(context))
        assertEquals(4, LocalPrefs.HOME_MODULES.size)
        LocalPrefs.HOME_MODULES.forEach { module ->
            assertTrue("默认必须全部显示：$module", LocalPrefs.homeModuleVisible(context, module))
        }
        assertEquals(4, LocalPrefs.visibleModuleCount(context))
        assertEquals(LocalPrefs.DEFAULT_NICKNAME, LocalPrefs.nickname(context))
        assertEquals("默认支付方式必须是现金（与手动记账下拉首项一致）", PayMethod.CASH, LocalPrefs.defaultPayMethod(context))
    }

    @Test
    fun appearanceRoundTripsAndIllegalValueIsIgnored() {
        LocalPrefs.setAppearance(context, LocalPrefs.APPEARANCE_DARK)
        assertEquals(LocalPrefs.APPEARANCE_DARK, LocalPrefs.appearance(context))
        LocalPrefs.setAppearance(context, "neon")
        assertEquals("非法外观值必须被忽略（取值恒为三选一）", LocalPrefs.APPEARANCE_DARK, LocalPrefs.appearance(context))
    }

    @Test
    fun homeModulesPersistIndependentlyAndIgnoreUnknownNames() {
        LocalPrefs.setHomeModuleVisible(context, LocalPrefs.MODULE_BALANCE, false)
        assertFalse(LocalPrefs.homeModuleVisible(context, LocalPrefs.MODULE_BALANCE))
        assertTrue(LocalPrefs.homeModuleVisible(context, LocalPrefs.MODULE_MONTH_EXPENSE))
        assertEquals(3, LocalPrefs.visibleModuleCount(context))

        LocalPrefs.setHomeModuleVisible(context, "unknown_module", false)
        assertEquals("未知模块名不得写入", 3, LocalPrefs.visibleModuleCount(context))

        // 允许全部关闭（首页负责显示统一空态提示）。
        LocalPrefs.HOME_MODULES.forEach { LocalPrefs.setHomeModuleVisible(context, it, false) }
        assertEquals(0, LocalPrefs.visibleModuleCount(context))
    }

    @Test
    fun nicknameTrimsAndBlankFallsBackToDefault() {
        assertEquals("我", LocalPrefs.setNickname(context, " 我 "))
        assertEquals("我", LocalPrefs.nickname(context))
        assertEquals(LocalPrefs.DEFAULT_NICKNAME, LocalPrefs.setNickname(context, "   "))
        assertEquals(LocalPrefs.DEFAULT_NICKNAME, LocalPrefs.nickname(context))
    }

    @Test
    fun defaultPayMethodPersistsAndFallsBackOutsideContractSet() {
        LocalPrefs.setDefaultPayMethod(context, PayMethod.ALIPAY)
        assertEquals(PayMethod.ALIPAY, LocalPrefs.defaultPayMethod(context))

        // 手工写入契约枚举之外的值 → 回落到现金（不扩展 PayMethod）。
        context.getSharedPreferences(LocalPrefs.PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString("default_pay_method", "比特币").commit()
        assertEquals(PayMethod.CASH, LocalPrefs.defaultPayMethod(context))
    }

    @Test
    fun clearResetsAllFourPreferences() {
        LocalPrefs.setNickname(context, "测试昵称")
        LocalPrefs.setAppearance(context, LocalPrefs.APPEARANCE_LIGHT)
        LocalPrefs.setDefaultPayMethod(context, PayMethod.BANK_CARD)
        LocalPrefs.setHomeModuleVisible(context, LocalPrefs.MODULE_RECENT, false)

        LocalPrefs.clear(context)

        assertEquals(LocalPrefs.DEFAULT_NICKNAME, LocalPrefs.nickname(context))
        assertEquals(LocalPrefs.APPEARANCE_SYSTEM, LocalPrefs.appearance(context))
        assertEquals(PayMethod.CASH, LocalPrefs.defaultPayMethod(context))
        assertEquals(4, LocalPrefs.visibleModuleCount(context))
    }
}

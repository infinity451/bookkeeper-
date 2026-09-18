package com.bookkeeper.app.data.prefs

import android.content.Context
import com.bookkeeper.app.core.model.PayMethod

/**
 * 本机偏好（Android 0.1.1）：外观 / 首页模块显隐 / 本地昵称 / 默认支付方式。
 *
 * 边界（任务书 §7）：
 * - 只写在 App 私有 SharedPreferences（本机），**不上传、不进账本、不进导出文件**；
 * - 不参与任何业务计算：显隐只影响首页渲染，默认支付方式只影响手动记账新建时的初始选中项；
 * - 不引入账号语义（无登录 / 无注册 / 无唯一标识）；本类不做任何日志输出。
 *
 * 注：本文件是 0.1.1 白名单内**唯一**允许新增的 `data/prefs` 文件（见任务书 v4.1 §4）；
 * 既有 `DraftStore.kt` 与既有偏好行为零改动。
 */
object LocalPrefs {

    /** SharedPreferences 名（公开常量便于测试清理；内容只有这 4 类本机偏好）。 */
    const val PREFS_NAME = "bookkeeper_local_prefs"

    // ---------------- 外观（决策 6：三选一） ----------------

    const val APPEARANCE_SYSTEM = "system"
    const val APPEARANCE_LIGHT = "light"
    const val APPEARANCE_DARK = "dark"

    private val APPEARANCE_VALUES = setOf(APPEARANCE_SYSTEM, APPEARANCE_LIGHT, APPEARANCE_DARK)

    // ---------------- 首页显示内容（决策 7 / 20：4 个模块，默认全开） ----------------

    const val MODULE_BALANCE = "balance"
    const val MODULE_MONTH_EXPENSE = "month_expense"
    const val MODULE_BUDGET_PROGRESS = "budget_progress"
    const val MODULE_RECENT = "recent"

    /** 首页 4 个可显隐模块（顺序即首页渲染顺序；默认全部显示）。 */
    val HOME_MODULES: List<String> = listOf(
        MODULE_BALANCE,
        MODULE_MONTH_EXPENSE,
        MODULE_BUDGET_PROGRESS,
        MODULE_RECENT,
    )

    // ---------------- 本地昵称（决策 22） ----------------

    /** 昵称默认值；空输入按此值处理。只显示在「我的」与「账号 / 个人信息」。 */
    const val DEFAULT_NICKNAME = "Bookkeeper"

    // ---------------- 默认支付方式（决策 23） ----------------

    /** 默认支付方式默认值 = 现金（与手动记账下拉首项一致，保证默认行为不变）。 */
    val DEFAULT_PAY_METHOD: PayMethod = PayMethod.CASH

    private const val KEY_APPEARANCE = "appearance"
    private const val KEY_HOME_MODULE_PREFIX = "home_module_"
    private const val KEY_NICKNAME = "nickname"
    private const val KEY_DEFAULT_PAY = "default_pay_method"

    /** 外观：跟随系统 / 浅色 / 深色；未设置或值非法 → 跟随系统。 */
    fun appearance(context: Context): String =
        prefs(context).getString(KEY_APPEARANCE, null)?.takeIf { it in APPEARANCE_VALUES }
            ?: APPEARANCE_SYSTEM

    /** 写入外观；**非法值忽略**（保持原值），保证取值恒为三选一之一。 */
    fun setAppearance(context: Context, value: String) {
        if (value !in APPEARANCE_VALUES) return
        prefs(context).edit().putString(KEY_APPEARANCE, value).apply()
    }

    /** 首页模块是否显示；未设置 → true（首次安装 / 未设置时 4 个模块全开）。 */
    fun homeModuleVisible(context: Context, module: String): Boolean =
        prefs(context).getBoolean(KEY_HOME_MODULE_PREFIX + module, true)

    /** 写入首页模块显隐；未知模块名忽略。 */
    fun setHomeModuleVisible(context: Context, module: String, visible: Boolean) {
        if (module !in HOME_MODULES) return
        prefs(context).edit().putBoolean(KEY_HOME_MODULE_PREFIX + module, visible).apply()
    }

    /** 当前显示的模块数（纯展示用衍生值，不影响业务）。 */
    fun visibleModuleCount(context: Context): Int =
        HOME_MODULES.count { homeModuleVisible(context, it) }

    /** 本地昵称；空 / 空白 → 默认值。 */
    fun nickname(context: Context): String =
        prefs(context).getString(KEY_NICKNAME, null)?.trim()?.takeIf { it.isNotEmpty() }
            ?: DEFAULT_NICKNAME

    /** 写入昵称并返回**落盘后的值**：空输入按默认值处理（不写入空串）。 */
    fun setNickname(context: Context, raw: String): String {
        val value = raw.trim().ifEmpty { DEFAULT_NICKNAME }
        prefs(context).edit().putString(KEY_NICKNAME, value).apply()
        return value
    }

    /** 默认支付方式：未设置 / 值非法 → 现金。取值恒在契约固定集 `PayMethod` 内。 */
    fun defaultPayMethod(context: Context): PayMethod =
        PayMethod.fromWire(prefs(context).getString(KEY_DEFAULT_PAY, null)) ?: DEFAULT_PAY_METHOD

    fun setDefaultPayMethod(context: Context, method: PayMethod) {
        prefs(context).edit().putString(KEY_DEFAULT_PAY, method.wire).apply()
    }

    /** 清空全部本机偏好（仅测试使用；不触碰账本与其它偏好文件）。 */
    fun clear(context: Context) {
        prefs(context).edit().clear().apply()
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}

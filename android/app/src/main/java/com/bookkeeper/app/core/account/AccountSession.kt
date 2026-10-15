package com.bookkeeper.app.core.account

import android.content.Context

/**
 * 登录态本机存储（Phase 4）。
 *
 * 边界（D3 / D4）：
 * - 只写 App 私有 SharedPreferences（本机），**不上传、不进账本、不进导出文件**；
 * - 只保存 access_token / email / 过期时间，**不保存密码**，不写任何日志；
 * - 未登录或令牌过期 → [isLoggedIn] 为 false，不影响任何本地记账功能（不强制登录）。
 */
object AccountSession {

    /** SharedPreferences 名（公开常量便于测试清理；内容只有本机登录态）。 */
    const val PREFS_NAME = "bookkeeper_account_session"

    private const val KEY_TOKEN = "access_token"
    private const val KEY_EMAIL = "email"
    private const val KEY_EXPIRES_AT = "expires_at_millis"

    /** 测试注入：控制"当前时间"（生产为 null，取系统时间）。 */
    @Volatile
    var nowMillisProvider: (() -> Long)? = null

    /** 保存登录态；[expiresInSeconds] 为后端返回的 `expires_in`（≤0 视为立即过期）。 */
    fun save(context: Context, token: String, email: String, expiresInSeconds: Int) {
        val expiresAt = now() + expiresInSeconds.coerceAtLeast(0) * 1000L
        prefs(context).edit()
            .putString(KEY_TOKEN, token)
            .putString(KEY_EMAIL, AccountValidation.normalizeEmail(email))
            .putLong(KEY_EXPIRES_AT, expiresAt)
            .apply()
    }

    /** 访问令牌；未登录 → null。 */
    fun token(context: Context): String? =
        prefs(context).getString(KEY_TOKEN, null)?.takeIf { it.isNotBlank() }

    /** 登录邮箱；未保存 → null。 */
    fun email(context: Context): String? =
        prefs(context).getString(KEY_EMAIL, null)?.takeIf { it.isNotBlank() }

    /** 令牌过期时间（毫秒时间戳）；未登录 → 0。 */
    fun expiresAtMillis(context: Context): Long = prefs(context).getLong(KEY_EXPIRES_AT, 0L)

    /** 是否处于已登录状态：有令牌且未过期。 */
    fun isLoggedIn(context: Context): Boolean =
        token(context) != null && now() < expiresAtMillis(context)

    /** 展示用掩码邮箱（`a***@example.com`）；未登录 → null。 */
    fun maskedEmail(context: Context): String? =
        email(context)?.takeIf { isLoggedIn(context) }?.let(::maskEmail)

    /** 清除登录态（退出登录只动本机登录态，不影响账本数据）。 */
    fun clear(context: Context) {
        prefs(context).edit().clear().apply()
    }

    private fun now(): Long = nowMillisProvider?.invoke() ?: System.currentTimeMillis()

    /** 掩码规则（公开给页面复用）：`a***@example.com`；无 `@` 时整体隐藏。 */
    fun maskEmail(email: String): String {
        val at = email.indexOf('@')
        return if (at <= 0) "***" else email.substring(0, 1) + "***" + email.substring(at)
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}

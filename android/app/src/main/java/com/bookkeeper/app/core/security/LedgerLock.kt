package com.bookkeeper.app.core.security

import android.content.Context

/**
 * 生物识别锁状态（Stage 6.7）。
 *
 * - 开关持久化在本地 SharedPreferences（**不上云、不参与系统备份**：allowBackup=false）；
 * - 会话解锁标记只存进程内存：App 退到后台/重启后重新要求验证；
 * - 未启用锁时视为已解锁（不影响任何既有功能）；
 * - 不引入账号体系（D4）：锁只保护本机 App 入口。
 */
object LedgerLock {

    private const val PREFS = "bookkeeper_security"
    private const val KEY_ENABLED = "lock_enabled"

    @Volatile
    private var unlockedInSession: Boolean = false

    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_ENABLED, false)

    fun setEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_ENABLED, enabled)
            .apply()
        // 启用后立即要求下一次验证；关闭后视为已解锁。
        unlockedInSession = !enabled
    }

    /** 当前进程会话是否已通过验证（不写盘）。 */
    fun isUnlockedInSession(): Boolean = unlockedInSession

    fun markUnlocked() {
        unlockedInSession = true
    }

    /** 锁上当前会话（App 退到后台/重新进入时调用）。 */
    fun lockNow() {
        unlockedInSession = false
    }

    /** 是否需要弹验证：启用了锁且当前会话未验证。 */
    fun needsUnlock(context: Context): Boolean = isEnabled(context) && !unlockedInSession
}

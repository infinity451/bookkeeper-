package com.bookkeeper.app.ui

import android.app.Activity
import android.content.Intent
import com.bookkeeper.app.core.security.LedgerLock

/**
 * 账本页门禁（Stage 6.7）：启用生物识别锁且当前会话未验证时，
 * 任何账本页面都跳转到锁屏并结束自己——**未通过验证无法进入账本页面**。
 */
object LedgerLockGate {

    /** 返回 true 表示已拦截（调用方应立即 return，不再继续初始化页面）。 */
    fun interceptIfLocked(activity: Activity): Boolean {
        if (!LedgerLock.needsUnlock(activity)) return false
        activity.startActivity(Intent(activity, LockScreenActivity::class.java))
        activity.finish()
        return true
    }
}

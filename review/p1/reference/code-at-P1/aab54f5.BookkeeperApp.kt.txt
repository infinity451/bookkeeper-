package com.bookkeeper.app

import android.app.Activity
import android.app.Application
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import com.bookkeeper.app.core.security.LedgerLock
import com.bookkeeper.app.ui.AppearanceSupport

/**
 * 应用级生命周期钩子（Stage 6.7）：App 退到后台（所有页面停止）即重新上锁。
 *
 * 只做会话锁定，不涉及任何网络/存储上报；账本数据与锁状态始终只在本机。
 */
class BookkeeperApp : Application() {

    override fun onCreate() {
        super.onCreate()
        // 0.1.1 决策 6：「设置 → 外观」（跟随系统 / 浅色 / 深色）在 App 启动时按本机偏好生效。
        AppearanceSupport.apply(this)
        val handler = Handler(Looper.getMainLooper())
        val relock = Runnable { LedgerLock.lockNow() }
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            private var started = 0

            override fun onActivityStarted(activity: Activity) {
                started += 1
                // 页面切换期间会短暂归零，这里取消延迟上锁，避免刚验证完又被锁回去。
                handler.removeCallbacks(relock)
            }

            override fun onActivityStopped(activity: Activity) {
                started -= 1
                if (started <= 0) {
                    started = 0
                    handler.postDelayed(relock, RELOCK_DELAY_MS)
                }
            }

            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
            override fun onActivityResumed(activity: Activity) = Unit
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
    }

    private companion object {
        const val RELOCK_DELAY_MS = 700L
    }
}

package com.bookkeeper.app.ui

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import com.bookkeeper.app.data.prefs.LocalPrefs

/**
 * 「设置 → 外观」的落地：本机偏好（跟随系统 / 浅色 / 深色）→ AppCompat DayNight 模式。
 *
 * 只影响 UI 呈现（复用既有 `Theme.AppCompat.DayNight` + `values-night` 机制，不新增主题引擎），
 * 不进账本、不进导出文件、不影响任何业务计算。
 */
object AppearanceSupport {

    fun delegateMode(value: String): Int = when (value) {
        LocalPrefs.APPEARANCE_LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
        LocalPrefs.APPEARANCE_DARK -> AppCompatDelegate.MODE_NIGHT_YES
        else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
    }

    /** 按本机偏好应用外观（App 启动时与设置页切换外观后调用）。 */
    fun apply(context: Context) {
        AppCompatDelegate.setDefaultNightMode(delegateMode(LocalPrefs.appearance(context)))
    }
}

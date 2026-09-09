package com.bookkeeper.app

import android.widget.TextView
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Stage 6.0 启动验证（headless）：真实启动 MainActivity，断言不崩溃且数据库自检已渲染。
 *
 * 说明：当前环境无 Android 模拟器/真机（未安装 emulator 与系统镜像，避免扩大工具链范围），
 * 因此用 Robolectric 在 JVM 内跑真实 Android 生命周期与 SQLite；真机启动证据按 6.3/6.8 要求补。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MainActivityLaunchTest {

    @Test
    fun activityLaunchesAndRendersDatabaseSelfCheck() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()

        assertNotNull(activity)
        assertFalse("Activity 启动后不应立即结束", activity.isFinishing)

        val status = activity.findViewById<TextView>(R.id.db_status)
        assertNotNull(status)
        val text = status.text.toString()
        assertTrue(
            "启动自检应显示 schema v${LedgerDatabaseHelper.DATABASE_VERSION}，实际: $text",
            text.contains("schema v${LedgerDatabaseHelper.DATABASE_VERSION}"),
        )
        assertTrue("启动自检应显示外键 ON，实际: $text", text.contains("外键 ON"))

        controller.pause().stop().destroy()
    }
}

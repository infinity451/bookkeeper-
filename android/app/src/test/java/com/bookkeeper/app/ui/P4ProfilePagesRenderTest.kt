package com.bookkeeper.app.ui

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import com.bookkeeper.app.core.security.BiometricGate
import com.bookkeeper.app.core.security.BiometricOutcome
import com.bookkeeper.app.core.security.LedgerLock
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
import com.bookkeeper.app.data.prefs.LocalPrefs
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/**
 * P4（UI 2.0）视觉证据：把**root 负责的 8 个页面**在浅色与深色下渲染成 PNG。
 *
 * 覆盖：我的 / 账号·个人信息 / 设置 / 首页显示内容 / 导入·导出 / 关于（信息页）/ 隐私与安全 / 锁屏。
 * 输出目录用 `-Dp4ShotDir=<dir>` 指定（默认 `build/p4-shots`）；浅色与深色各一套。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class P4ProfilePagesRenderTest {

    private val context: Context get() = RuntimeEnvironment.getApplication()

    @Before
    fun setUp() {
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
        LocalPrefs.clear(context)
        LedgerUiDependencies.asyncRunnerOverride = { it.run() }
        LedgerUiDependencies.biometricGateOverride = FakeGate()
        LedgerLock.setEnabled(context, false)
        LedgerLock.markUnlocked()
    }

    @After
    fun tearDown() {
        LedgerUiDependencies.asyncRunnerOverride = null
        LedgerUiDependencies.biometricGateOverride = null
        LedgerLock.setEnabled(context, false)
        LocalPrefs.clear(context)
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
    }

    @Test
    fun renderLightProfilePagesToPng() {
        renderAll("light")
    }

    @Test
    @Config(qualifiers = "night")
    fun renderNightProfilePagesToPng() {
        renderAll("night")
    }

    private fun renderAll(theme: String) {
        val outDir = File(System.getProperty("p4ShotDir") ?: "build/p4-shots").apply { mkdirs() }
        val shots = mutableListOf<File>()
        shots += shot(theme, "01-profile", ProfileActivity::class.java, outDir)
        shots += shot(theme, "02-profile-account", ProfileAccountActivity::class.java, outDir)
        shots += shot(theme, "03-settings", SettingsActivity::class.java, outDir)
        shots += shot(theme, "04-home-modules", HomeModulesActivity::class.java, outDir)
        shots += shot(theme, "05-import-export", ImportExportActivity::class.java, outDir)
        shots += shot(theme, "06-info-about", InfoPageActivity::class.java, outDir)
        shots += shot(theme, "07-security", SecurityActivity::class.java, outDir)

        // 锁屏：仅在"锁已启用"时停留本页（否则会直接进首页），单独处理。
        LedgerLock.setEnabled(context, true)
        shots += shot(theme, "08-lock", LockScreenActivity::class.java, outDir)
        LedgerLock.setEnabled(context, false)

        for (file in shots) {
            assertTrue(
                "应生成非空渲染图（${file.name}）：${file.absolutePath}",
                file.exists() && file.length() > 3_000,
            )
        }
    }

    private fun shot(
        theme: String,
        name: String,
        activityClass: Class<out AppCompatActivity>,
        outDir: File,
    ): File {
        val controller = Robolectric.buildActivity(activityClass).setup()
        val target = File(outDir, "$theme-$name.png")
        val file = render(controller.get().window.decorView, target)
        controller.pause().stop().destroy()
        return file
    }

    private fun render(view: View, target: File): File {
        val width = 1080
        val height = 1920
        view.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY),
        )
        view.layout(0, 0, width, height)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        FileOutputStream(target).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
        return target
    }

    private class FakeGate : BiometricGate {
        override fun isAvailable(context: Context): Boolean = false
        override fun authenticate(activity: Activity, onResult: (BiometricOutcome) -> Unit) =
            onResult(BiometricOutcome.UNAVAILABLE)
    }
}

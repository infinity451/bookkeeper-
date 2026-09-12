package com.bookkeeper.app.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
import org.junit.After
import org.junit.Assert.assertTrue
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
 * 深色模式的**视觉**证据（JVM 渲染）：在 night 限定符下把真实页面画成 PNG。
 *
 * 说明：本机可用设备是 Android 9（API 28），系统级深色主题（API 29+）无法在其上开启，
 * 因此这里用 Robolectric 的 night 限定符 + 原生图形模式渲染真实页面作为视觉证据；
 * 颜色数值断言见 [DarkModeTest]。输出目录可用 `-DdarkShotDir=<dir>` 指定。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "night")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DarkModeRenderTest {

    @After
    fun tearDown() {
        RuntimeEnvironment.getApplication().deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
    }

    @Test
    fun renderNightHomeV1AndSecurityPagesToPng() {
        val outDir = File(System.getProperty("darkShotDir") ?: "build/dark-shots").apply { mkdirs() }

        // 首页 V1（余额/预算/最近流水/AI 助手/底部导航）
        val home = Robolectric.buildActivity(HomeActivity::class.java).setup()
        val homeFile = render(home.get().window.decorView, File(outDir, "night-home-v1.png"))
        home.pause().stop().destroy()

        // AI 记账入口页（Stage 6.2，仍是「记」的落地页）
        val aiEntry = Robolectric.buildActivity(AiEntryActivity::class.java).setup()
        val aiEntryFile = render(aiEntry.get().window.decorView, File(outDir, "night-ai-entry.png"))
        aiEntry.pause().stop().destroy()

        val security = Robolectric.buildActivity(SecurityActivity::class.java).setup()
        val securityFile = render(security.get().window.decorView, File(outDir, "night-security.png"))
        security.pause().stop().destroy()

        val budget = Robolectric.buildActivity(BudgetActivity::class.java).setup()
        val budgetFile = render(budget.get().window.decorView, File(outDir, "night-budget.png"))
        budget.pause().stop().destroy()

        for (file in listOf(homeFile, aiEntryFile, securityFile, budgetFile)) {
            assertTrue("应生成非空渲染图：$file", file.exists() && file.length() > 3_000)
        }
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
}

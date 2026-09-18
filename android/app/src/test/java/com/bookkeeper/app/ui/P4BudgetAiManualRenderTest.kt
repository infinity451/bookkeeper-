package com.bookkeeper.app.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import com.bookkeeper.app.core.ai.Gateway
import com.bookkeeper.app.core.ai.GatewayResult
import com.bookkeeper.app.core.budget.BudgetScope
import com.bookkeeper.app.core.model.ClassificationSource
import com.bookkeeper.app.core.model.PayMethod
import com.bookkeeper.app.core.model.TxType
import com.bookkeeper.app.data.db.LedgerDao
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
import java.time.LocalDate

/**
 * P4（UI 2.0）预算 / 手动记账 / AI 记账三页的**浅色 + 深色**视觉证据（JVM 渲染，Robolectric 原生图形模式）。
 *
 * 输出目录：`-Dp4ShotDir=<dir>`（默认 `build/p4-shots`），下面再分 `light/` 与 `dark/`。
 * 演示数据由本文件注入到本机 SQLite（非真实用户数据），用例结束后删除本地库。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class P4BudgetAiManualRenderTest {

    private val context get() = RuntimeEnvironment.getApplication()

    @Before
    fun setUp() {
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
        LocalPrefs.clear(context)
        LedgerUiDependencies.asyncRunnerOverride = { it.run() }
        LedgerUiDependencies.todayOverride = LocalDate.parse("2026-09-05")
        AiEntryDependencies.asyncRunnerOverride = { it.run() }
        AiEntryDependencies.gatewayOverride = object : Gateway {
            override fun suggest(text: String, kind: TxType): GatewayResult =
                GatewayResult.Failure("unavailable", "render-stub")
        }
        seedDemoData()
    }

    @After
    fun tearDown() {
        LedgerUiDependencies.asyncRunnerOverride = null
        LedgerUiDependencies.todayOverride = null
        AiEntryDependencies.asyncRunnerOverride = null
        AiEntryDependencies.gatewayOverride = null
        LocalPrefs.clear(context)
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
    }

    @Test
    @Config(qualifiers = "")
    fun renderLightShots() = renderAll("light")

    @Test
    @Config(qualifiers = "night")
    fun renderDarkShots() = renderAll("dark")

    private fun renderAll(theme: String) {
        val outDir = File(System.getProperty("p4ShotDir") ?: "build/p4-shots", theme).apply { mkdirs() }
        val files = mutableListOf<File>()

        val budget = Robolectric.buildActivity(BudgetActivity::class.java).setup()
        files += render(budget.get().window.decorView, File(outDir, "$theme-budget.png"))
        budget.pause().stop().destroy()

        val manual = Robolectric.buildActivity(ManualEntryActivity::class.java).setup()
        files += render(manual.get().window.decorView, File(outDir, "$theme-manual-entry.png"))
        manual.pause().stop().destroy()

        val ai = Robolectric.buildActivity(AiEntryActivity::class.java).setup()
        files += render(ai.get().window.decorView, File(outDir, "$theme-ai-entry.png"))
        ai.pause().stop().destroy()

        for (file in files) {
            assertTrue("应生成非空渲染图：$file", file.exists() && file.length() > 3_000)
        }
    }

    /** 演示数据：总预算 + 2 个分类预算 + 2 笔当月支出（含超支行），与 P3 首页取证同一口径。 */
    private fun seedDemoData() {
        val helper = LedgerDatabaseHelper(context)
        val dao = LedgerDao(helper)
        val catalog = dao.catalog()
        val expenseTops = catalog.tops.filter { it.kind.wire == TxType.EXPENSE.wire }
        require(expenseTops.size >= 2) { "类目种子应至少有 2 个支出一级类目" }
        val first = expenseTops[0]
        val second = expenseTops[1]

        dao.insertBudget(BudgetScope.TOTAL, null, 300_000)
        dao.insertBudget(BudgetScope.CATEGORY, first.id, 120_000)
        // 第二条分类预算故意给得很小 → 深色 / 浅色下都能看到「已超支」危险色进度条。
        dao.insertBudget(BudgetScope.CATEGORY, second.id, 5_000)

        dao.insertTransaction(
            txType = TxType.EXPENSE,
            amountCents = 35_000,
            categoryId = catalog.leavesOf(first.id).first().id,
            txDate = LocalDate.parse("2026-09-02"),
            remark = "演示数据：外卖",
            payMethod = PayMethod.WECHAT,
            classificationSource = ClassificationSource.MANUAL,
        )
        dao.insertTransaction(
            txType = TxType.EXPENSE,
            amountCents = 25_000,
            categoryId = catalog.leavesOf(second.id).first().id,
            txDate = LocalDate.parse("2026-09-03"),
            remark = "演示数据：打车",
            payMethod = PayMethod.ALIPAY,
            classificationSource = ClassificationSource.MANUAL,
        )
        helper.close()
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

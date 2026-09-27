package com.bookkeeper.app.ui

import android.content.Context
import android.widget.TextView
import com.bookkeeper.app.R
import com.bookkeeper.app.core.balance.BalanceService
import com.bookkeeper.app.core.category.CategoryCatalog
import com.bookkeeper.app.core.classify.BuiltinRuleRepository
import com.bookkeeper.app.core.model.PayMethod
import com.bookkeeper.app.core.model.TxType
import com.bookkeeper.app.core.transaction.TransactionService
import com.bookkeeper.app.data.db.LedgerDao
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate

/** 首页个人余额（用户反馈 #2）UI：未设置提示、调整入口、调整后刷新、非法输入不写入。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BalanceUiTest {

    private val context: Context get() = RuntimeEnvironment.getApplication()

    @Before
    fun setUp() {
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
        LedgerUiDependencies.asyncRunnerOverride = { it.run() }
        LedgerUiDependencies.todayOverride = LocalDate.of(2026, 9, 12)
    }

    @After
    fun tearDown() {
        LedgerUiDependencies.asyncRunnerOverride = null
        LedgerUiDependencies.todayOverride = null
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
    }

    private fun balanceText(activity: AiEntryActivity): String =
        activity.findViewById<TextView>(R.id.ai_balance).text.toString()

    @Test
    fun homeShowsUnsetThenAdjustsAndRefreshes() {
        val controller = Robolectric.buildActivity(AiEntryActivity::class.java).setup()
        val activity = controller.get()

        assertTrue(
            "首次应明确显示未设置：${balanceText(activity)}",
            balanceText(activity).contains("个人余额") && balanceText(activity).contains("未设置"),
        )

        assertTrue(activity.applyBalanceInput("1234.56"))
        // Amount Spec §13：千分位（¥1,234.56）。
        assertTrue("设置后应显示余额", balanceText(activity).contains("¥1,234.56"))
        assertEquals(123456L, BalanceService.currentCents(LedgerDao(LedgerDatabaseHelper(context))))

        assertFalse("非法输入不得写入", activity.applyBalanceInput("1.234"))
        assertTrue(
            "非法输入应给出提示",
            activity.findViewById<TextView>(R.id.ai_message).text.toString().contains("输入无效"),
        )
        assertTrue("非法输入后余额不变", balanceText(activity).contains("¥1,234.56"))

        // 记一笔支出后回到首页 → 余额必须刷新（联动 + 展示）
        val helper = LedgerDatabaseHelper(context)
        val dao = LedgerDao(helper)
        val catalog: CategoryCatalog = dao.catalog()
        TransactionService.createTransaction(
            dao, catalog, BuiltinRuleRepository.load(context.assets), emptyList(),
            amountCents = 100000, txType = TxType.EXPENSE,
            txDate = LocalDate.of(2026, 9, 12), remark = "大额支出",
            classificationMethod = "manual",
            categoryId = catalog.leafByName("餐饮", "外卖")!!.id,
            fallbackCategoryId = catalog.leafByName("餐饮", "外卖")!!.id,
            payMethod = PayMethod.WECHAT,
        )
        helper.close()
        controller.pause().stop().start().resume()
        assertTrue(
            "回到首页应刷新余额：${balanceText(activity)}",
            balanceText(activity).contains("¥234.56"),
        )
        controller.pause().stop().destroy()
    }

    @Test
    fun negativeAndZeroBalanceCanBeSetFromHome() {
        val controller = Robolectric.buildActivity(AiEntryActivity::class.java).setup()
        val activity = controller.get()
        assertTrue(activity.applyBalanceInput("0"))
        assertTrue(balanceText(activity).contains("¥0"))
        assertTrue(activity.applyBalanceInput("-50"))
        // Amount Spec §13：负值统一写成 `- ¥50`（不写 `¥-50`）。
        assertTrue("负余额应可设置并显示", balanceText(activity).contains("- ¥50"))
        controller.pause().stop().destroy()
    }
}

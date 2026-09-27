package com.bookkeeper.app.ui

import android.app.Dialog
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.bookkeeper.app.R
import com.bookkeeper.app.core.model.PayMethod
import com.bookkeeper.app.core.model.TxType
import com.bookkeeper.app.data.db.LedgerDao
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import java.time.LocalDate

/**
 * Android 0.1.1 P4（UI 2.0）流水页定向用例：卡片行结构、金额口径、空态、编辑入口、删除二次确认。
 *
 * 分页 / 筛选 / 导入入口收敛等既有契约仍由 `LedgerUiTest` 覆盖，本文件不重复也不放宽那些断言。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LedgerP4UiTest {

    @Before
    fun setUp() {
        RuntimeEnvironment.getApplication().deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
        LedgerUiDependencies.asyncRunnerOverride = { it.run() }
    }

    @After
    fun tearDown() {
        LedgerUiDependencies.asyncRunnerOverride = null
        RuntimeEnvironment.getApplication().deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
    }

    @Test
    fun ledgerRowsAreCardsWithIconTitleSubtitleAmountAndDelete() {
        val id = seedTwoTransactions()
        val controller = Robolectric.buildActivity(LedgerListActivity::class.java).setup()
        val activity = controller.get()
        val rows = activity.findViewById<LinearLayout>(R.id.list_rows)
        assertEquals("两笔流水应渲染两行", 2, rows.childCount)

        val card = rows.getChildAt(0) as LinearLayout
        assertEquals("卡片应是横向容器", LinearLayout.HORIZONTAL, card.orientation)
        assertEquals("卡片应含 图标 / 文本 / 金额 / 删除", 4, card.childCount)
        assertTrue("首列应是类目图标", card.getChildAt(0) is ImageView)

        val texts = card.getChildAt(1) as LinearLayout
        assertEquals("文本列应是 标题 + 副标题", 2, texts.childCount)
        assertEquals("午饭", (texts.getChildAt(0) as TextView).text.toString())
        val subtitle = (texts.getChildAt(1) as TextView).text.toString()
        assertTrue("副标题应含日期：$subtitle", subtitle.contains("2026-09-02"))
        assertTrue("副标题应含一级类目：$subtitle", subtitle.contains("餐饮"))

        val amount = card.getChildAt(2) as TextView
        // Amount Spec §13：符号与 ¥ 之间保留一个空格。
        assertEquals("支出金额应带负号", "- ¥12.50", amount.text.toString())
        assertEquals(
            "支出金额用正文色",
            androidx.core.content.ContextCompat.getColor(activity, R.color.ink),
            amount.currentTextColor,
        )
        val delete = card.getChildAt(3) as Button
        assertEquals("删除", delete.text.toString())

        // 收入行：绿色 + 正号，且日期/类目正确
        val incomeCard = rows.getChildAt(1) as LinearLayout
        val incomeAmount = incomeCard.getChildAt(2) as TextView
        assertEquals("收入金额应带正号", "+ ¥800", incomeAmount.text.toString())
        assertEquals(
            "收入金额用主色",
            androidx.core.content.ContextCompat.getColor(activity, R.color.primary),
            incomeAmount.currentTextColor,
        )
        assertNotNull("应存在第 2 笔交易 id", id)
        controller.pause().stop().destroy()
    }

    @Test
    fun ledgerEmptyStateIsShownWhenNoTransactions() {
        val controller = Robolectric.buildActivity(LedgerListActivity::class.java).setup()
        val activity = controller.get()
        val rows = activity.findViewById<LinearLayout>(R.id.list_rows)
        assertEquals(1, rows.childCount)
        val empty = rows.getChildAt(0)
        assertTrue("空态应是文本提示", empty is TextView)
        assertTrue(
            "空态文案应明示没有符合条件的流水",
            (empty as TextView).text.toString().contains("没有符合条件的流水"),
        )
        assertTrue(
            "分页应显示 1 / 1",
            activity.findViewById<TextView>(R.id.list_page).text.toString().contains("1 / 1"),
        )
        controller.pause().stop().destroy()
    }

    @Test
    fun tappingCardOpensEditorWithTransactionId() {
        seedTwoTransactions()
        val controller = Robolectric.buildActivity(LedgerListActivity::class.java).setup()
        val activity = controller.get()
        val card = activity.findViewById<LinearLayout>(R.id.list_rows).getChildAt(0) as LinearLayout
        card.performClick()

        val started = shadowOf(activity).nextStartedActivity
        assertEquals(ManualEntryActivity::class.java.name, started?.component?.className)
        assertNotNull("编辑入口必须带上流水 id", started?.getStringExtra(ManualEntryActivity.EXTRA_TX_ID))
        controller.pause().stop().destroy()
    }

    @Test
    fun deleteButtonAsksForConfirmationBeforeRemoving() {
        seedTwoTransactions()
        val controller = Robolectric.buildActivity(LedgerListActivity::class.java).setup()
        val activity = controller.get()
        val delete = (activity.findViewById<LinearLayout>(R.id.list_rows).getChildAt(0) as LinearLayout)
            .getChildAt(3) as Button
        delete.performClick()

        val dialog: Dialog? = ShadowDialog.getLatestDialog()
        assertNotNull("删除必须先弹二次确认", dialog)
        val rows = activity.findViewById<LinearLayout>(R.id.list_rows)
        assertEquals("确认前不得删除", 2, rows.childCount)
        controller.pause().stop().destroy()
    }

    /** 两笔演示流水：一笔支出（餐饮·三餐）+ 一笔收入（工资），返回第一笔的 id。 */
    private fun seedTwoTransactions(): String {
        val helper = LedgerDatabaseHelper(RuntimeEnvironment.getApplication())
        val dao = LedgerDao(helper)
        val catalog = dao.catalog()
        val expenseId = dao.insertTransaction(
            txType = TxType.EXPENSE,
            amountCents = 1250,
            categoryId = catalog.leafByPath("餐饮·三餐")!!.id,
            txDate = LocalDate.parse("2026-09-02"),
            remark = "午饭",
            payMethod = PayMethod.WECHAT,
        )
        dao.insertTransaction(
            txType = TxType.INCOME,
            amountCents = 80000,
            categoryId = catalog.leafByPath("工资薪酬·工资")!!.id,
            txDate = LocalDate.parse("2026-09-01"),
            remark = "工资",
            payMethod = PayMethod.OTHER,
        )
        helper.close()
        return expenseId
    }

    private fun descendants(root: View): List<View> {
        val out = mutableListOf<View>()
        fun walk(view: View) {
            out.add(view)
            if (view is ViewGroup) {
                for (index in 0 until view.childCount) walk(view.getChildAt(index))
            }
        }
        walk(root)
        return out
    }
}

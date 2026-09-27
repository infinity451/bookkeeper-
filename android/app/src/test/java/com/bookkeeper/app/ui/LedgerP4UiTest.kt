package com.bookkeeper.app.ui

import android.app.Dialog
import android.content.DialogInterface
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import com.bookkeeper.app.R
import com.bookkeeper.app.core.model.PayMethod
import com.bookkeeper.app.core.model.TxType
import com.bookkeeper.app.data.db.LedgerDao
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlertDialog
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

    /**
     * 0.1.2 发布前补齐 · 完整验收链路：
     * 流水行点击 → 编辑页回填（金额 / 日期 / 备注 / 类目 / 支付方式 / 类型锁定）
     * → 修改保存后**原地更新**（同 id、无重复）→ 返回流水页展示更新后的账单。
     */
    @Test
    fun editFromLedgerRefillsAllFieldsSavesInPlaceAndRefreshesList() {
        val id = seedEditableTransaction()

        // ① 流水页：点击卡片 → 打开既有 Manual Entry 编辑模式（携带被点账单 id）
        val ledger = Robolectric.buildActivity(LedgerListActivity::class.java).setup()
        val ledgerActivity = ledger.get()
        val card = ledgerActivity.findViewById<LinearLayout>(R.id.list_rows).getChildAt(0) as LinearLayout
        card.performClick()
        val editIntent = shadowOf(ledgerActivity).nextStartedActivity
        assertEquals(ManualEntryActivity::class.java.name, editIntent?.component?.className)
        assertEquals(
            "编辑入口必须带上被点账单的 id",
            id,
            editIntent?.getStringExtra(ManualEntryActivity.EXTRA_TX_ID),
        )

        // ② 编辑页：按原值回填
        val editor = Robolectric.buildActivity(ManualEntryActivity::class.java, editIntent).setup()
        val editorActivity = editor.get()
        assertEquals(
            "编辑页标题应进入编辑态",
            "编辑一笔",
            editorActivity.findViewById<TextView>(R.id.manual_title).text.toString(),
        )
        assertEquals(
            "金额应回填（Amount Spec：整数不带 .00）",
            "12.5",
            editorActivity.findViewById<EditText>(R.id.manual_amount).text.toString(),
        )
        assertEquals(
            "日期应回填",
            "2026-09-02",
            editorActivity.findViewById<EditText>(R.id.manual_date).text.toString(),
        )
        assertEquals(
            "备注应回填",
            "午饭",
            editorActivity.findViewById<EditText>(R.id.manual_remark).text.toString(),
        )
        val typeSpinner = editorActivity.findViewById<Spinner>(R.id.manual_type)
        assertEquals(
            "收支类型应回填",
            editorActivity.getString(R.string.ai_type_expense),
            typeSpinner.selectedItem.toString(),
        )
        assertTrue("编辑既有账单时类型锁定（不允许改收支方向）", !typeSpinner.isEnabled)
        assertEquals(
            "类目应回填（一级·二级）",
            "餐饮·三餐",
            editorActivity.findViewById<Spinner>(R.id.manual_category).selectedItem.toString(),
        )
        assertEquals(
            "支付方式应回填",
            PayMethod.WECHAT.wire,
            editorActivity.findViewById<Spinner>(R.id.manual_pay).selectedItem.toString(),
        )

        // ③ 修改并保存 → 原账单原地更新（同 id、无重复）
        editorActivity.findViewById<EditText>(R.id.manual_amount).setText("99.99")
        editorActivity.findViewById<EditText>(R.id.manual_remark).setText("晚饭")
        editorActivity.findViewById<Button>(R.id.manual_save).performClick()

        val helper = LedgerDatabaseHelper(RuntimeEnvironment.getApplication())
        val dao = LedgerDao(helper)
        assertEquals("保存编辑不得新增账单", 1, dao.countTransactions())
        val updated = dao.transaction(id)!!
        assertEquals("应更新原账单（id 不变）", id, updated.id)
        assertEquals("金额应更新", 9999L, updated.amountCents)
        assertEquals("备注应更新", "晚饭", updated.remark)
        helper.close()

        // ④ 返回流水页：展示更新后的账单（onResume → load 重新查询）
        ledger.pause().resume()
        val rows = ledgerActivity.findViewById<LinearLayout>(R.id.list_rows)
        assertEquals("仍应只有 1 条账单", 1, rows.childCount)
        val refreshed = rows.getChildAt(0) as LinearLayout
        assertEquals(
            "流水页应展示更新后的备注",
            "晚饭",
            ((refreshed.getChildAt(1) as LinearLayout).getChildAt(0) as TextView).text.toString(),
        )
        assertEquals(
            "流水页应展示更新后的金额",
            "- ¥99.99",
            (refreshed.getChildAt(2) as TextView).text.toString(),
        )
        editor.pause().stop().destroy()
        ledger.pause().stop().destroy()
    }

    /** 删除入口与编辑入口相互独立：点删除只弹二次确认，不触发编辑。 */
    @Test
    fun deleteButtonDoesNotOpenEditorAndStillDeletesAfterConfirm() {
        seedTwoTransactions()
        val controller = Robolectric.buildActivity(LedgerListActivity::class.java).setup()
        val activity = controller.get()
        val rows = activity.findViewById<LinearLayout>(R.id.list_rows)
        val delete = (rows.getChildAt(0) as LinearLayout).getChildAt(3) as Button

        delete.performClick()
        assertNotNull("删除必须先弹二次确认", ShadowDialog.getLatestDialog())
        assertNull("点删除不得同时触发编辑入口", shadowOf(activity).nextStartedActivity)
        assertEquals("确认前不得删除", 2, rows.childCount)

        val dialog = ShadowAlertDialog.getLatestAlertDialog()
        dialog!!.getButton(DialogInterface.BUTTON_POSITIVE).performClick()
        // Robolectric 主线程为 PAUSED Looper：确认删除后需显式 idle，让 runOnUiThread 的 load() 执行
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals("确认后应删除该笔", 1, rows.childCount)
        val verifyHelper = LedgerDatabaseHelper(RuntimeEnvironment.getApplication())
        assertEquals("删除应落库", 1, LedgerDao(verifyHelper).countTransactions())
        verifyHelper.close()
        controller.pause().stop().destroy()
    }

    /** 单笔可编辑流水：支出 12.50 / 餐饮·三餐 / 2026-09-02 / 备注「午饭」/ 微信，返回其 id。 */
    private fun seedEditableTransaction(): String {
        val helper = LedgerDatabaseHelper(RuntimeEnvironment.getApplication())
        val dao = LedgerDao(helper)
        val id = dao.insertTransaction(
            txType = TxType.EXPENSE,
            amountCents = 1250,
            categoryId = dao.catalog().leafByPath("餐饮·三餐")!!.id,
            txDate = LocalDate.parse("2026-09-02"),
            remark = "午饭",
            payMethod = PayMethod.WECHAT,
        )
        helper.close()
        return id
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

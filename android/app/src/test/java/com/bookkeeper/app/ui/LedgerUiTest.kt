package com.bookkeeper.app.ui

import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.view.View
import android.view.ViewGroup
import com.bookkeeper.app.R
import com.bookkeeper.app.core.model.PayMethod
import com.bookkeeper.app.core.model.TxType
import com.bookkeeper.app.data.db.LedgerDao
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
import com.bookkeeper.app.importer.ImportTestSupport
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
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDate

/** 6.3 UI 冒烟：流水列表分页/筛选、手动新增、导入预览与确认入库（异步同步化，无真机）。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LedgerUiTest {

    @Before
    fun setUp() {
        val context = RuntimeEnvironment.getApplication()
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
        LedgerUiDependencies.asyncRunnerOverride = { it.run() }
    }

    @After
    fun tearDown() {
        LedgerUiDependencies.asyncRunnerOverride = null
        LedgerUiDependencies.importFileOverride = null
        LedgerUiDependencies.importPlatformOverride = null
        RuntimeEnvironment.getApplication().deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
    }

    @Test
    fun listPaginatesTwentyPerPage() {
        val helper = LedgerDatabaseHelper(RuntimeEnvironment.getApplication())
        val dao = LedgerDao(helper)
        val leaf = dao.catalog().leafByPath("餐饮·三餐")!!.id
        for (index in 1..25) {
            dao.insertTransaction(
                txType = TxType.EXPENSE, amountCents = 100L + index, categoryId = leaf,
                txDate = LocalDate.of(2026, 3, 1).plusDays(index.toLong()),
                remark = "第${index}笔", payMethod = PayMethod.OTHER,
            )
        }
        helper.close()

        val controller = Robolectric.buildActivity(LedgerListActivity::class.java).setup()
        val activity = controller.get()
        val rows = activity.findViewById<LinearLayout>(R.id.list_rows)
        assertEquals(20, rows.childCount)
        assertTrue(activity.findViewById<TextView>(R.id.list_status).text.toString().contains("25"))

        activity.findViewById<Button>(R.id.list_next).performClick()
        assertEquals(5, rows.childCount)
        controller.pause().stop().destroy()
    }

    @Test
    fun listTypeFilterMatchesCore() {
        val helper = LedgerDatabaseHelper(RuntimeEnvironment.getApplication())
        val dao = LedgerDao(helper)
        val catalog = dao.catalog()
        dao.insertTransaction(TxType.EXPENSE, 300, catalog.leafByPath("餐饮·三餐")!!.id,
            LocalDate.of(2026, 3, 1), "支出", PayMethod.OTHER)
        dao.insertTransaction(TxType.INCOME, 50000, catalog.leafByPath("工资薪酬·工资")!!.id,
            LocalDate.of(2026, 3, 2), "收入", PayMethod.OTHER)
        helper.close()

        val controller = Robolectric.buildActivity(LedgerListActivity::class.java).setup()
        val activity = controller.get()
        val typeSpinner = activity.findViewById<android.widget.Spinner>(R.id.filter_type)
        typeSpinner.setSelection(2) // 收入
        activity.findViewById<Button>(R.id.filter_apply).performClick()
        assertEquals(1, activity.findViewById<LinearLayout>(R.id.list_rows).childCount)
        controller.pause().stop().destroy()
    }

    @Test
    fun manualEntrySavesTransaction() {
        val controller = Robolectric.buildActivity(ManualEntryActivity::class.java).setup()
        val activity = controller.get()
        activity.findViewById<EditText>(R.id.manual_amount).setText("12.34")
        activity.findViewById<EditText>(R.id.manual_date).setText("2026-03-01")
        activity.findViewById<EditText>(R.id.manual_remark).setText("午饭")
        activity.findViewById<Button>(R.id.manual_save).performClick()
        controller.pause().stop().destroy()

        val dao = LedgerDao(LedgerDatabaseHelper(RuntimeEnvironment.getApplication()))
        val rows = dao.transactions()
        assertEquals(1, rows.size)
        assertEquals(1234L, rows.first().amountCents)
        assertEquals("2026-03-01", rows.first().txDate.toString())
    }

    @Test
    fun importPreviewAndConfirmWritesRows() {
        LedgerUiDependencies.importFileOverride =
            ImportTestSupport.fixture("crossend/import/wx_synthetic.xlsx")
        LedgerUiDependencies.importPlatformOverride = "wechat"

        val controller = Robolectric.buildActivity(ImportActivity::class.java).setup()
        val activity = controller.get()
        activity.findViewById<Button>(R.id.import_pick).performClick()
        // 0.1.2 整改（K2）：汇总区由纯文本改为卡片（逐行「标签 / 值」）→ 按子树汇总文本断言。
        val summary = flatten(activity.findViewById<View>(R.id.import_summary))
        assertTrue("预览应包含总行数，实际: $summary", summary.contains("总行数") && summary.contains("5"))
        assertTrue(summary.contains("重复（将跳过）"))

        activity.findViewById<Button>(R.id.import_confirm).performClick()
        assertTrue(activity.findViewById<TextView>(R.id.import_status).text.toString().contains("导入成功"))
        controller.pause().stop().destroy()

        val dao = LedgerDao(LedgerDatabaseHelper(RuntimeEnvironment.getApplication()))
        assertEquals(5, dao.countTransactions())
    }

    @Test
    fun importParseFailureWritesNothing() {
        LedgerUiDependencies.importFileOverride =
            ImportTestSupport.fixture("crossend/import/wx_corrupt.xlsx")
        LedgerUiDependencies.importPlatformOverride = "wechat"

        val controller = Robolectric.buildActivity(ImportActivity::class.java).setup()
        val activity = controller.get()
        activity.findViewById<Button>(R.id.import_pick).performClick()
        assertTrue(activity.findViewById<TextView>(R.id.import_status).text.toString().contains("解析失败"))
        controller.pause().stop().destroy()

        val dao = LedgerDao(LedgerDatabaseHelper(RuntimeEnvironment.getApplication()))
        assertEquals(0, dao.countTransactions())
    }

    /** 0.1.1 决策 18 / 24：流水页删除既有「导入」入口，右上角只承载「查账」入口。 */
    @Test
    fun listDropsImportEntryAndAskChipOpensAskPage() {
        val controller = Robolectric.buildActivity(LedgerListActivity::class.java).setup()
        val activity = controller.get()
        val labels = descendants(activity.findViewById(android.R.id.content))
            .filterIsInstance<TextView>()
            .map { it.text.toString() }

        assertFalse("流水页不得再出现导入入口：$labels", labels.contains("导入"))
        assertTrue("右上角应有查账入口：$labels", labels.contains("查账"))

        activity.findViewById<View>(R.id.list_ask).performClick()
        assertEquals(
            "右上角查账入口应进入查账页",
            AskActivity::class.java.name,
            shadowOf(activity).nextStartedActivity?.component?.className,
        )
        controller.pause().stop().destroy()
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

    /** 子树文本汇总（用于卡片式容器：TextView 取 text，ViewGroup 递归拼接）。 */
    private fun flatten(view: View): String = when (view) {
        is TextView -> view.text.toString()
        is ViewGroup -> (0 until view.childCount).joinToString("\n") { flatten(view.getChildAt(it)) }
        else -> ""
    }
}

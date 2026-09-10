package com.bookkeeper.app.ui

import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import com.bookkeeper.app.R
import com.bookkeeper.app.core.model.PayMethod
import com.bookkeeper.app.core.model.TxType
import com.bookkeeper.app.data.db.LedgerDao
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
import com.bookkeeper.app.importer.ImportTestSupport
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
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
        val summary = activity.findViewById<TextView>(R.id.import_summary).text.toString()
        assertTrue("预览应包含总行数，实际: $summary", summary.contains("总行数：5"))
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
}

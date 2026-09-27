package com.bookkeeper.app.ui

import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import com.bookkeeper.app.R
import com.bookkeeper.app.core.model.PayMethod
import com.bookkeeper.app.core.model.TxType
import com.bookkeeper.app.data.db.LedgerDao
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
import com.bookkeeper.app.report.ReportTestSupport
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate

/** 6.4 月报 UI 冒烟：页面只展示 ReportService 数字；默认月/部分月标记正确。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReportUiTest {

    @Before
    fun setUp() {
        val context = RuntimeEnvironment.getApplication()
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
        LedgerUiDependencies.asyncRunnerOverride = { it.run() }
        LedgerUiDependencies.todayOverride = ReportTestSupport.today()
    }

    @After
    fun tearDown() {
        LedgerUiDependencies.asyncRunnerOverride = null
        LedgerUiDependencies.todayOverride = null
        RuntimeEnvironment.getApplication().deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
    }

    @Test
    fun reportShowsServiceNumbersAndPartialMonth() {
        val helper = LedgerDatabaseHelper(RuntimeEnvironment.getApplication())
        val dao = LedgerDao(helper)
        val catalog = dao.catalog()
        val dataset = ReportTestSupport.golden().getJSONArray("dataset")
        for (index in 0 until dataset.length()) {
            val item = dataset.getJSONObject(index)
            val leaf = catalog.leafByPath(item.getString("category_path"))!!
            dao.insertTransaction(
                txType = TxType.fromWire(item.getString("tx_type"))!!,
                amountCents = item.getLong("amount_cents"),
                categoryId = leaf.id,
                txDate = LocalDate.parse(item.getString("tx_date")),
                remark = if (item.isNull("remark")) null else item.getString("remark"),
                payMethod = PayMethod.OTHER,
            )
        }
        helper.close()

        val controller = Robolectric.buildActivity(ReportActivity::class.java).setup()
        val activity = controller.get()
        assertTrue(
            "状态应显示默认月 2026-08",
            activity.findViewById<TextView>(R.id.report_status).text.toString().contains("2026-08"),
        )
        val totals = activity.findViewById<TextView>(R.id.report_totals).text.toString()
        assertTrue("支出合计应来自服务层: $totals", totals.contains("¥45.01"))
        // Amount Spec §13：千分位（¥1,000）。
        assertTrue("收入合计应来自服务层: $totals", totals.contains("¥1,000"))
        assertTrue(
            "异常提醒应含触发类目",
            activity.findViewById<TextView>(R.id.report_alerts).text.toString().contains("交通出行"),
        )

        activity.findViewById<EditText>(R.id.report_month).setText("2026-09")
        activity.findViewById<Button>(R.id.report_view).performClick()
        val status = activity.findViewById<TextView>(R.id.report_status).text.toString()
        assertTrue("部分月标注: $status", status.contains("部分月"))
        assertTrue("部分月 as_of: $status", status.contains("2026-09-15"))
        assertTrue(
            "部分月支出合计",
            // Amount Spec §13：非整数一律两位小数（¥6.50，不出现 ¥6.5）。
            activity.findViewById<TextView>(R.id.report_totals).text.toString().contains("¥6.50"),
        )
        controller.pause().stop().destroy()
    }
}

package com.bookkeeper.app.report

import com.bookkeeper.app.core.category.CategoryCatalog
import com.bookkeeper.app.core.model.TransactionRecord
import com.bookkeeper.app.core.report.ReportService
import org.json.JSONObject
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 月报 + 异常提醒跨端一致性：合成数据集上逐项与 Web 金标一致（金额分、占比/环比/倍数衍生值）。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReportCrossEndTest {

    private val catalog: CategoryCatalog = CategoryCatalog.fromSeedDeterministic()
    private val today = ReportTestSupport.today()
    private val dataset: List<TransactionRecord> = ReportTestSupport.dataset(catalog)

    @Test
    fun monthlyReportsMatchWeb() {
        val cases = ReportTestSupport.golden().getJSONArray("reports")
        for (index in 0 until cases.length()) {
            val case = cases.getJSONObject(index)
            val id = case.getString("id")
            val month = if (case.isNull("month")) null else case.getString("month")
            if (case.has("error")) {
                assertThrows("$id 期望报错", IllegalArgumentException::class.java) {
                    ReportService.buildMonthlyReport(dataset, catalog, month, today)
                }
                continue
            }
            val actual = ReportService.buildMonthlyReport(dataset, catalog, month, today)
            ReportTestSupport.assertJsonEquals(
                "report $id", case.getJSONObject("expected"), ReportTestSupport.reportToJson(actual),
            )
        }
    }

    @Test
    fun alertsMatchWeb() {
        val cases = ReportTestSupport.golden().getJSONArray("alerts")
        for (index in 0 until cases.length()) {
            val case = cases.getJSONObject(index)
            val id = case.getString("id")
            val month = if (case.isNull("month")) null else case.getString("month")
            val n = case.getDouble("n")
            val actual = ReportService.alertMonthlyCategories(dataset, catalog, month, today, n)
            ReportTestSupport.assertJsonEquals(
                "alerts $id", case.getJSONObject("expected"), ReportTestSupport.alertToJson(actual),
            )
        }
    }

    @Test
    fun alertsOnEmptyLedgerMatchWeb() {
        val case = ReportTestSupport.golden().getJSONObject("alerts_empty")
        val actual = ReportService.alertMonthlyCategories(
            emptyList(), catalog, null, today, case.getDouble("n"),
        )
        ReportTestSupport.assertJsonEquals("alerts empty", case.getJSONObject("expected"),
            ReportTestSupport.alertToJson(actual))
    }

    @Test
    fun invalidThresholdRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            ReportService.alertMonthlyCategories(dataset, catalog, null, today, 0.0)
        }
        assertThrows(IllegalArgumentException::class.java) {
            ReportService.alertMonthlyCategories(dataset, catalog, null, today, -1.0)
        }
    }
}

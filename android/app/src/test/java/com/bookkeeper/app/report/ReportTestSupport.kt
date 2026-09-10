package com.bookkeeper.app.report

import com.bookkeeper.app.core.category.CategoryCatalog
import com.bookkeeper.app.core.model.ClassificationSource
import com.bookkeeper.app.core.model.PayMethod
import com.bookkeeper.app.core.model.TransactionRecord
import com.bookkeeper.app.core.model.TxType
import com.bookkeeper.app.core.report.AlertResult
import com.bookkeeper.app.core.report.MonthlyReport
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

object ReportTestSupport {

    fun golden(): JSONObject {
        val stream = ReportTestSupport::class.java.classLoader!!
            .getResourceAsStream("crossend/report/golden_report.json")
            ?: error("缺少金标 crossend/report/golden_report.json；请先运行 tests/self/stage6_report_export.py")
        return JSONObject(stream.bufferedReader(Charsets.UTF_8).use { it.readText() })
    }

    fun today(): LocalDate = LocalDate.parse(golden().getJSONObject("_meta").getString("today"))

    fun dataset(catalog: CategoryCatalog): List<TransactionRecord> {
        val array = golden().getJSONArray("dataset")
        return (0 until array.length()).map { index ->
            val item = array.getJSONObject(index)
            val path = item.getString("category_path")
            TransactionRecord(
                id = "tx-$index",
                amountCents = item.getLong("amount_cents"),
                txType = TxType.fromWire(item.getString("tx_type"))!!,
                categoryId = catalog.leafByPath(path)?.id ?: error("数据集类目不存在: $path"),
                txDate = LocalDate.parse(item.getString("tx_date")),
                remark = if (item.isNull("remark")) null else item.getString("remark"),
                payMethod = PayMethod.OTHER,
                classificationSource = ClassificationSource.MANUAL,
                createdAtUtc = "2026-01-01 00:00:00",
                updatedAtUtc = "2026-01-01 00:00:00",
            )
        }
    }

    fun reportToJson(report: MonthlyReport): JSONObject = JSONObject().apply {
        put("month", report.month)
        put("is_partial", report.isPartial)
        put("as_of", report.asOf ?: JSONObject.NULL)
        put("expense_total", report.expenseTotalCents)
        put("income_total", report.incomeTotalCents)
        put("expense_by_category", categories(report))
        put("income_by_category", categories(report, income = true))
        put("trend", JSONArray().apply {
            report.trend.forEach { point ->
                put(JSONObject().apply {
                    put("month", point.month); put("expense", point.expenseCents); put("income", point.incomeCents)
                })
            }
        })
        put("comparison", JSONObject().apply {
            put("applicable", report.comparison.applicable)
            put("reason", report.comparison.reason ?: JSONObject.NULL)
            put("expense", side(report.comparison.expense.thisCents, report.comparison.expense))
            put("income", side(report.comparison.income.thisCents, report.comparison.income))
        })
    }

    private fun categories(report: MonthlyReport, income: Boolean = false): JSONArray {
        val items = if (income) report.incomeByCategory else report.expenseByCategory
        return JSONArray().apply {
            items.forEach { item ->
                put(JSONObject().apply {
                    put("id", item.id); put("name", item.name)
                    put("amount", item.amountCents); put("share_pct", item.sharePct)
                })
            }
        }
    }

    private fun side(thisCents: Long, side: com.bookkeeper.app.core.report.SideComparison): JSONObject =
        JSONObject().apply {
            put("this", thisCents)
            put("last", side.lastCents)
            put("comparable", side.comparable)
            put("pct", side.pct ?: JSONObject.NULL)
            put("reason", side.reason ?: JSONObject.NULL)
        }

    fun alertToJson(alert: AlertResult): JSONObject = JSONObject().apply {
        put("month", alert.month)
        put("is_partial", alert.isPartial)
        put("threshold_n", alert.thresholdN)
        put("evaluated", alert.evaluated)
        put("reason", alert.reason ?: JSONObject.NULL)
        put("alerts", JSONArray().apply {
            alert.alerts.forEach { item ->
                put(JSONObject().apply {
                    put("category_id", item.categoryId)
                    put("category_name", item.categoryName)
                    put("month_total", item.monthTotalCents)
                    put("baseline_avg", item.baselineAvg)
                    put("ratio", item.ratio)
                    put("n", item.n)
                })
            }
        })
        put("notes", JSONArray().apply {
            alert.notes.forEach { note ->
                put(JSONObject().apply {
                    put("category_id", note.categoryId)
                    put("category_name", note.categoryName)
                    put("reason", note.reason)
                })
            }
        })
    }

    /** 递归比较（跳过本地 id：跨端 id 不同，只比语义）；数字用容差比较展示衍生值。 */
    fun assertJsonEquals(label: String, expected: Any?, actual: Any?, path: String = "") {
        when (expected) {
            is JSONObject -> {
                val actualObject = actual as? JSONObject ?: error("$label $path 类型不一致")
                val keys = expected.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    if (key == "id" || key == "category_id") continue
                    assertJsonEquals(label, expected.opt(key), actualObject.opt(key), "$path.$key")
                }
            }
            is JSONArray -> {
                val actualArray = actual as? JSONArray ?: error("$label $path 类型不一致")
                if (expected.length() != actualArray.length()) {
                    error("$label $path 长度不一致: ${expected.length()} vs ${actualArray.length()}")
                }
                for (index in 0 until expected.length()) {
                    assertJsonEquals(label, expected.opt(index), actualArray.opt(index), "$path[$index]")
                }
            }
            is Number -> {
                val actualNumber = (actual as? Number)?.toDouble() ?: error("$label $path 非数字: $actual")
                if (kotlin.math.abs(expected.toDouble() - actualNumber) > 1e-6) {
                    error("$label $path 数值不一致: $expected vs $actualNumber")
                }
            }
            else -> {
                val expectedNormalized = if (expected == JSONObject.NULL) null else expected
                val actualNormalized = if (actual == JSONObject.NULL) null else actual
                if (expectedNormalized != actualNormalized) {
                    error("$label $path 不一致: $expectedNormalized vs $actualNormalized")
                }
            }
        }
    }
}

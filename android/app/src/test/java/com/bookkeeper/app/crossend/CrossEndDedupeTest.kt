package com.bookkeeper.app.crossend

import com.bookkeeper.app.core.dedupe.DuplicateDetector
import com.bookkeeper.app.core.model.ExistingTransaction
import com.bookkeeper.app.core.model.ImportRecord
import com.bookkeeper.app.core.model.TxType
import com.bookkeeper.app.data.db.LedgerDao
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * 去重跨端一致性：金额+日期一致且备注归一化相同/互为子串 → 判重；空备注不判；
 * 批内去重先满足金额+日期；与库比较不按收支方向过滤（全部与 Web 金标一致）。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CrossEndDedupeTest {

    private lateinit var helper: LedgerDatabaseHelper

    @Before
    fun setUp() {
        val context = RuntimeEnvironment.getApplication()
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
        helper = LedgerDatabaseHelper(context)
    }

    @After
    fun tearDown() {
        helper.close()
        RuntimeEnvironment.getApplication().deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
    }

    @Test
    fun pureDedupeMatchesWeb() {
        val cases = CrossEndTestSupport.golden().getJSONArray("dedupe")
        for (index in 0 until cases.length()) {
            val case = cases.getJSONObject(index)
            val existing = parseExisting(case.getJSONArray("existing"))
            val records = parseRecords(case.getJSONArray("records"))
            assertFlags(case.getString("id"), case.getJSONArray("flags"), existing, records)
        }
    }

    @Test
    fun databaseBackedDedupeMatchesWeb() {
        val wanted = setOf("same-remark", "inner-duplicate", "cross-type-ignored")
        val cases = CrossEndTestSupport.golden().getJSONArray("dedupe")
        for (index in 0 until cases.length()) {
            val case = cases.getJSONObject(index)
            if (case.getString("id") !in wanted) continue
            // 每个场景使用干净库，避免跨场景污染。
            helper.close()
            RuntimeEnvironment.getApplication().deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
            helper = LedgerDatabaseHelper(RuntimeEnvironment.getApplication())
            val freshDao = LedgerDao(helper)
            val freshCatalog = freshDao.catalog()
            val expenseLeaf = freshCatalog.leafByPath("餐饮·三餐")!!.id
            val incomeLeaf = freshCatalog.leafByPath("工资薪酬·工资")!!.id
            for (item in parseExisting(case.getJSONArray("existing"))) {
                freshDao.insertTransaction(
                    txType = item.txType,
                    amountCents = item.amountCents,
                    categoryId = if (item.txType == TxType.INCOME) incomeLeaf else expenseLeaf,
                    txDate = item.txDate,
                    remark = item.remark,
                )
            }
            val records = parseRecords(case.getJSONArray("records"))
            val actual = DuplicateDetector.markDuplicates(freshDao.existingTransactions(), records)
            assertEquals(
                "DB 去重不一致: ${case.getString("id")}",
                parseFlags(case.getJSONArray("flags")),
                actual,
            )
        }
    }

    private fun assertFlags(
        id: String,
        expectedJson: org.json.JSONArray,
        existing: List<ExistingTransaction>,
        records: List<ImportRecord>,
    ) {
        assertEquals("去重不一致: $id", parseFlags(expectedJson), DuplicateDetector.markDuplicates(existing, records))
    }

    private fun parseFlags(array: org.json.JSONArray): List<Boolean> =
        (0 until array.length()).map { array.getBoolean(it) }

    private fun parseExisting(array: org.json.JSONArray): List<ExistingTransaction> =
        (0 until array.length()).map { index ->
            val item = array.getJSONObject(index)
            ExistingTransaction(
                txDate = LocalDate.parse(item.getString("date")),
                amountCents = item.getLong("amount_cents"),
                txType = TxType.fromWire(item.optString("tx_type", "expense"))!!,
                remark = CrossEndTestSupport.nullableString(item, "remark"),
            )
        }

    private fun parseRecords(array: org.json.JSONArray): List<ImportRecord> =
        (0 until array.length()).map { index ->
            val item = array.getJSONObject(index)
            ImportRecord(
                txDate = LocalDate.parse(item.getString("date")),
                amountCents = item.getLong("amount_cents"),
                txType = TxType.fromWire(item.getString("tx_type"))!!,
                remark = CrossEndTestSupport.nullableString(item, "remark"),
            )
        }
}

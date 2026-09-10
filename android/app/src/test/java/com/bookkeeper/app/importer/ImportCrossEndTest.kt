package com.bookkeeper.app.importer

import com.bookkeeper.app.core.classify.BuiltinRuleRepository
import com.bookkeeper.app.core.importing.AlipayParser
import com.bookkeeper.app.core.importing.ImportService
import com.bookkeeper.app.core.importing.WechatParser
import com.bookkeeper.app.core.model.ImportRecord
import com.bookkeeper.app.core.model.PayMethod
import com.bookkeeper.app.core.model.TxType
import com.bookkeeper.app.data.db.LedgerDao
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Assume
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate

/**
 * 导入跨端一致性：合成 fixture 的解析/预览/去重/入库逐项与 Web 生成金标一致；
 * 导入失败整批回滚；可选的真实账单本地复验（哈希，不落任何真实数据）。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ImportCrossEndTest {

    private lateinit var helper: LedgerDatabaseHelper
    private lateinit var dao: LedgerDao

    @Before
    fun setUp() {
        val context = RuntimeEnvironment.getApplication()
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
        helper = LedgerDatabaseHelper(context)
        dao = LedgerDao(helper)
    }

    @After
    fun tearDown() {
        helper.close()
        RuntimeEnvironment.getApplication().deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
    }

    private fun rules() = BuiltinRuleRepository.load(RuntimeEnvironment.getApplication().assets)

    private fun parseWechat(goldenFile: String): List<ImportRecord> =
        WechatParser.parse(ImportTestSupport.fixture(goldenFile))

    private fun parseAlipay(goldenFile: String): List<ImportRecord> =
        AlipayParser.parse(ImportTestSupport.fixture(goldenFile))

    @Test
    fun wechatParseMatchesWeb() {
        assertRecords("wechat", parseWechat("crossend/import/wx_synthetic.xlsx"))
    }

    @Test
    fun alipayParseMatchesWeb() {
        assertRecords("alipay_utf8", parseAlipay("crossend/import/ali_synthetic.csv"))
        assertRecords("alipay_gbk", parseAlipay("crossend/import/ali_synthetic_gbk.csv"))
    }

    @Test
    fun parseErrorsMatchWeb() {
        assertThrows(IllegalArgumentException::class.java) {
            parseWechat("crossend/import/wx_bad_amount.xlsx")
        }
        assertThrows(IllegalArgumentException::class.java) {
            parseAlipay("crossend/import/ali_bad_amount.csv")
        }
        assertThrows(IllegalArgumentException::class.java) {
            parseWechat("crossend/import/wx_corrupt.xlsx")
        }
        assertThrows(IllegalArgumentException::class.java) {
            parseAlipay("crossend/import/ali_no_header.csv")
        }
    }

    @Test
    fun previewMatchesWeb() {
        val golden = ImportTestSupport.golden("golden_import.json")
        val previewCase = golden.getJSONObject("preview")
        seedExisting(previewCase)
        val records = parseGoldenRecords(previewCase.getJSONArray("records"))
        val preview = ImportService.preview(dao.catalog(), rules(), emptyList(), dao.existingTransactions(), records)
        val expected = previewCase.getJSONObject("expected")
        assertEquals(expected.getInt("total"), preview.total)
        assertEquals(expected.getInt("expense_n"), preview.expenseN)
        assertEquals(expected.getInt("income_n"), preview.incomeN)
        assertEquals(expected.getLong("expense_sum_cents"), preview.expenseSumCents)
        assertEquals(expected.getLong("income_sum_cents"), preview.incomeSumCents)
        assertEquals(expected.getInt("duplicate_n"), preview.duplicateN)
        assertEquals(expected.getLong("duplicate_sum_cents"), preview.duplicateSumCents)
        assertEquals(expected.getInt("pending_n"), preview.pendingN)
        val expectedRows = expected.getJSONArray("rows")
        for (index in 0 until expectedRows.length()) {
            val row = expectedRows.getJSONObject(index)
            val actual = preview.rows[index]
            assertEquals("duplicate[$index]", row.getBoolean("duplicate"), actual.duplicate)
            assertEquals("status[$index]", row.getString("status"), actual.status)
            assertEquals("pending[$index]", row.getBoolean("pending"), actual.pending)
        }
    }

    @Test
    fun importMatchesWeb() {
        val golden = ImportTestSupport.golden("golden_import.json")
        val importCase = golden.getJSONObject("import")
        seedExisting(importCase)
        val records = parseGoldenRecords(importCase.getJSONArray("records"))
        val result = ImportService.importRecords(
            dao, dao.catalog(), rules(), emptyList(), records, dao.existingTransactions(),
        )
        val expected = importCase.getJSONObject("expected")
        assertEquals(expected.getInt("imported"), result.imported)
        assertEquals(expected.getInt("skipped"), result.skipped)
        val expectedTransactions = canonical(expected.getJSONArray("transactions"))
        val actualTransactions = canonicalTransactions()
        assertEquals(expectedTransactions, actualTransactions)
    }

    @Test
    fun importRollsBackOnInvalidAmount() {
        val catalog = dao.catalog()
        val good = ImportRecord(LocalDate.of(2026, 4, 1), 1000, TxType.EXPENSE, "有效一笔", "test")
        val bad = ImportRecord(LocalDate.of(2026, 4, 1), 0, TxType.EXPENSE, "非法金额", "test")
        assertThrows(IllegalArgumentException::class.java) {
            ImportService.importRecords(dao, catalog, rules(), emptyList(), listOf(good, bad), emptyList())
        }
        assertEquals("失败必须整批回滚，不留半批数据", 0, dao.countTransactions())
    }

    @Test
    fun realBillLocalVerificationHashesMatchWeb() {
        Assume.assumeTrue(System.getProperty("import.testdata") == "true")
        val directory = System.getProperty("import.testdata.dir").orEmpty()
        val wxFile = File(directory, "微信支付账单流水文件(20240901-20250831)_20260907200446.xlsx")
        val aliFile = File(directory, "支付宝交易明细(20240901-20250831).csv")
        Assume.assumeTrue(wxFile.exists() && aliFile.exists())

        val wx = WechatParser.parse(wxFile)
        val ali = AlipayParser.parse(aliFile)
        assertEquals(System.getProperty("import.wxCount")!!.toInt(), wx.size)
        assertEquals(System.getProperty("import.aliCount")!!.toInt(), ali.size)
        assertEquals(System.getProperty("import.wxHash"), ImportTestSupport.sha256(ImportTestSupport.canonical(wx)))
        assertEquals(System.getProperty("import.aliHash"), ImportTestSupport.sha256(ImportTestSupport.canonical(ali)))
    }

    private fun assertRecords(key: String, actual: List<ImportRecord>) {
        val expected = ImportTestSupport.golden("golden_import.json")
            .getJSONObject("parse").getJSONObject(key).getJSONArray("records")
        assertEquals("$key 记录数", expected.length(), actual.size)
        for (index in 0 until expected.length()) {
            val want = ImportTestSupport.record(expected.getJSONObject(index))
            val got = actual[index]
            assertEquals("$key[$index] date", want.txDate, got.txDate)
            assertEquals("$key[$index] type", want.txType, got.txType)
            assertEquals("$key[$index] amount", want.amountCents, got.amountCents)
            assertEquals("$key[$index] remark", want.remark, got.remark)
            assertEquals("$key[$index] source", want.source, got.source)
            assertEquals("$key[$index] counterparty", want.counterparty, got.counterparty)
            assertEquals("$key[$index] item", want.item, got.item)
        }
    }

    private fun seedExisting(case: JSONObject) {
        val catalog = dao.catalog()
        val leaf = catalog.leafByPath("餐饮·三餐")!!.id
        val existing = case.getJSONArray("existing")
        for (index in 0 until existing.length()) {
            val item = existing.getJSONObject(index)
            dao.insertTransaction(
                txType = TxType.fromWire(item.getString("tx_type"))!!,
                amountCents = item.getLong("amount_cents"),
                categoryId = leaf,
                txDate = LocalDate.parse(item.getString("tx_date")),
                remark = ImportTestSupport.nullableString(item, "remark"),
                payMethod = PayMethod.OTHER,
            )
        }
    }

    private fun parseGoldenRecords(array: org.json.JSONArray): List<ImportRecord> =
        (0 until array.length()).map { ImportTestSupport.record(array.getJSONObject(it)) }

    private data class TxKey(
        val date: String,
        val amount: Long,
        val type: String,
        val path: String,
        val source: String,
        val remark: String,
    ) {
        fun canonical(): String = listOf(date, type, amount.toString(), path, source, remark).joinToString("|")
    }

    private val txKeyComparator = compareBy<TxKey>(
        { it.date }, { it.amount }, { it.type }, { it.path }, { it.source }, { it.remark },
    )

    private fun canonical(array: org.json.JSONArray): List<String> =
        (0 until array.length()).map { index ->
            val item = array.getJSONObject(index)
            TxKey(
                item.getString("tx_date"),
                item.getLong("amount_cents"),
                item.getString("tx_type"),
                item.getString("category_path"),
                item.getString("source"),
                ImportTestSupport.nullableString(item, "remark").orEmpty(),
            )
        }.sortedWith(txKeyComparator).map { it.canonical() }

    private fun canonicalTransactions(): List<String> {
        val catalog = dao.catalog()
        return dao.transactions().map { tx ->
            TxKey(
                tx.txDate.toString(),
                tx.amountCents,
                tx.txType.wire,
                catalog.pathOf(tx.categoryId).orEmpty(),
                tx.classificationSource.wire,
                tx.remark.orEmpty(),
            )
        }.sortedWith(txKeyComparator).map { it.canonical() }
    }
}

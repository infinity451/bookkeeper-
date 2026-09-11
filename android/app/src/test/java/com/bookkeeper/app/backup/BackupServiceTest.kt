package com.bookkeeper.app.backup

import android.content.Context
import com.bookkeeper.app.core.backup.BackupService
import com.bookkeeper.app.core.budget.BudgetScope
import com.bookkeeper.app.core.budget.BudgetService
import com.bookkeeper.app.core.category.CategoryCatalog
import com.bookkeeper.app.core.model.PayMethod
import com.bookkeeper.app.core.model.TxType
import com.bookkeeper.app.data.db.LedgerDao
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * Stage 6.7 基础导出/恢复：导出可恢复、去重口径、未知类目跳过、失败不改动原账本、空账本可往返。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BackupServiceTest {

    private lateinit var context: Context
    private lateinit var helper: LedgerDatabaseHelper
    private lateinit var dao: LedgerDao
    private lateinit var catalog: CategoryCatalog

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
        reset()
    }

    @After
    fun tearDown() {
        helper.close()
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
    }

    /** 重开数据库（模拟换机/新库）。 */
    private fun reset() {
        if (this::helper.isInitialized) helper.close()
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
        helper = LedgerDatabaseHelper(context)
        dao = LedgerDao(helper)
        catalog = dao.catalog()
    }

    private fun seed() {
        dao.insertTransaction(
            TxType.EXPENSE, 300, catalog.leafByPath("餐饮·三餐")!!.id,
            LocalDate.of(2026, 9, 1), "早饭", PayMethod.WECHAT,
        )
        dao.insertTransaction(
            TxType.EXPENSE, 1200, catalog.leafByPath("交通出行·打车")!!.id,
            LocalDate.of(2026, 9, 2), "打车去机场", PayMethod.ALIPAY,
        )
        dao.insertTransaction(
            TxType.INCOME, 500000, catalog.leafByPath("工资薪酬·工资")!!.id,
            LocalDate.of(2026, 9, 3), null, PayMethod.BANK_CARD,
        )
        dao.upsertUserRule("星巴克", catalog.leafByPath("餐饮·咖啡奶茶")!!.id)
        BudgetService.setBudget(dao, catalog, BudgetScope.TOTAL, 300000, null)
        BudgetService.setBudget(dao, catalog, BudgetScope.CATEGORY, 50000, catalog.topByName("餐饮")!!.id)
    }

    private fun snapshot(): List<String> = dao.transactions().map {
        listOf(
            it.txDate.toString(), it.txType.wire, it.amountCents.toString(),
            catalog.pathOf(it.categoryId), it.remark, it.payMethod.wire, it.classificationSource.wire,
        ).joinToString("|")
    }.sorted()

    @Test
    fun exportThenRestoreIntoFreshLedgerRoundTripsAllData() {
        seed()
        val before = snapshot()
        val json = BackupService.exportJson(dao, catalog, "2026-09-10 10:00:00")

        // 换机/新库：整库重来
        reset()
        assertEquals(0, dao.countTransactions())

        val result = BackupService.restore(dao, catalog, BackupService.parse(json))
        assertEquals(3, result.addedTransactions)
        assertEquals(0, result.skippedDuplicateTransactions)
        assertEquals(1, result.upsertedRules)
        assertEquals(2, result.appliedBudgets)
        assertEquals(before, snapshot())
        assertEquals(1, dao.userRules().size)
        assertEquals("星巴克", dao.userRules().single().merchantToken)
        assertEquals(2, dao.budgets().size)
        assertEquals(50000, dao.budgets().first { it.scopeType == BudgetScope.CATEGORY }.amountCents)
    }

    @Test
    fun exportCarriesNoLocalIds() {
        seed()
        val json = JSONObject(BackupService.exportJson(dao, catalog, "2026-09-10 10:00:00"))
        assertEquals("bookkeeper-backup", json.getString("format"))
        assertEquals(1, json.getInt("version"))
        val transaction = json.getJSONArray("transactions").getJSONObject(0)
        assertFalse("导出不应带本地 id（换机后不同）", transaction.has("id"))
        assertFalse(transaction.has("category_id"))
        assertTrue(transaction.has("category_path"))
    }

    @Test
    fun restoreIsMergeAndDedupesByFrozenRule() {
        seed()
        val json = BackupService.exportJson(dao, catalog, "2026-09-10 10:00:00")
        // 恢复到原库（数据已在）：命中冻结去重口径（金额+日期+备注相同/互为子串）的跳过；
        // 但**空备注永不判重**（冻结口径），无备注的收入会被再追加一笔。
        val second = BackupService.restore(dao, catalog, BackupService.parse(json))
        assertEquals(1, second.addedTransactions)
        assertEquals(2, second.skippedDuplicateTransactions)
        assertEquals(4, dao.countTransactions())
    }

    @Test
    fun restoreSkipsUnknownCategoriesWithoutTouchingOthers() {
        seed()
        val json = JSONObject(BackupService.exportJson(dao, catalog, "2026-09-10 10:00:00"))
        val transactions = json.getJSONArray("transactions")
        val extra = JSONObject()
            .put("tx_date", "2026-09-04")
            .put("tx_type", "expense")
            .put("amount_cents", 999)
            .put("category_path", "不存在的类目·不存在")
            .put("remark", "未知类目")
            .put("pay_method", "其他")
            .put("classification_source", "manual")
        json.put("transactions", transactions.put(extra))

        val preview = BackupService.preview(dao, catalog, BackupService.parse(json.toString()))
        assertEquals(1, preview.unknownCategoryTransactions)
        val result = BackupService.restore(dao, catalog, BackupService.parse(json.toString()))
        // 空备注交易永远不判重（冻结口径），其余 2 笔命中重复
        assertEquals(2, result.skippedDuplicateTransactions)
        assertEquals(1, result.skippedUnknownCategoryTransactions)
        assertEquals(4, dao.countTransactions())
    }

    @Test
    fun emptyLedgerExportsAndRestores() {
        val json = BackupService.exportJson(dao, catalog, "2026-09-10 10:00:00")
        val document = BackupService.parse(json)
        val result = BackupService.restore(dao, catalog, document)
        assertEquals(0, result.addedTransactions)
        assertEquals(0, dao.countTransactions())
    }

    @Test
    fun invalidBackupsAreRejectedBeforeAnyWrite() {
        seed()
        val before = snapshot()
        val cases = listOf(
            "not-json",
            """{"format":"other","version":1,"transactions":[]}""",
            """{"format":"bookkeeper-backup","version":2,"transactions":[]}""",
            """{"format":"bookkeeper-backup","version":1,"transactions":[{"tx_date":"2026-13-01","tx_type":"expense","amount_cents":1,"category_path":"餐饮·三餐"}]}""",
            """{"format":"bookkeeper-backup","version":1,"transactions":[{"tx_date":"2026-09-01","tx_type":"expense","amount_cents":0,"category_path":"餐饮·三餐"}]}""",
            """{"format":"bookkeeper-backup","version":1,"transactions":[{"tx_date":"2026-09-01","tx_type":"transfer","amount_cents":1,"category_path":"餐饮·三餐"}]}""",
            """{"format":"bookkeeper-backup","version":1,"budgets":[{"scope_type":"category","category_path":null,"amount_cents":100}]}""",
        )
        for (text in cases) {
            assertThrows("应拒绝：$text", IllegalArgumentException::class.java) {
                BackupService.parse(text)
            }
        }
        assertEquals("解析失败不应写任何数据", before, snapshot())
    }

    @Test
    fun failureDuringRestoreRollsBackEverything() {
        seed()
        val json = BackupService.exportJson(dao, catalog, "2026-09-10 10:00:00")
        reset()
        val document = BackupService.parse(json)

        val failing = object : BackupService.BackupWriter {
            var count = 0
            override fun insertTransaction(
                transaction: BackupService.BackupTransaction,
                categoryId: String,
            ) {
                count += 1
                if (count == 2) throw IllegalStateException("模拟写入失败")
                dao.insertTransaction(
                    txType = transaction.txType,
                    amountCents = transaction.amountCents,
                    categoryId = categoryId,
                    txDate = transaction.txDate,
                    remark = transaction.remark,
                )
            }

            override fun upsertUserRule(merchantToken: String, categoryId: String) {
                dao.upsertUserRule(merchantToken, categoryId)
            }

            override fun setBudget(
                scopeType: BudgetScope,
                categoryPath: String?,
                amountCents: Long,
            ) = Unit
        }

        assertThrows(IllegalStateException::class.java) {
            BackupService.restore(dao, catalog, document, failing)
        }
        assertEquals("失败必须整批回滚", 0, dao.countTransactions())
        assertEquals(0, dao.userRules().size)
    }

    @Test
    fun orphanBudgetSurvivesExportAndIsSkippedOnRestore() {
        seed()
        // 造一条悬空预算（模拟类目被删后的 SET NULL 记录）
        dao.insertBudget(BudgetScope.CATEGORY, null, 700)
        val json = BackupService.exportJson(dao, catalog, "2026-09-10 10:00:00")
        val preview = BackupService.preview(dao, catalog, BackupService.parse(json))
        assertEquals(1, preview.unknownCategoryBudgets)
        val result = BackupService.restore(dao, catalog, BackupService.parse(json))
        assertEquals(1, result.skippedUnknownCategoryBudgets)
        assertEquals(2, result.appliedBudgets)
    }

    @Test
    fun exportCarriesGateCountersAndRestoreIgnoresThem() {
        seed()
        val counters = JSONObject()
            .put("confirm_shown", 3)
            .put("confirm_saved", 2)
            .put("confirm_abandoned", 1)
            .put("ai_error", 4)
        val json = BackupService.exportJson(dao, catalog, "2026-09-10 10:00:00", counters)
        val exported = JSONObject(json)
        assertEquals(
            setOf("confirm_shown", "confirm_saved", "confirm_abandoned", "ai_error"),
            exported.getJSONObject("gate_counters").keys().asSequence().toSet(),
        )

        reset()
        val result = BackupService.restore(dao, catalog, BackupService.parse(json))
        assertEquals(3, result.addedTransactions)
        // 恢复只处理账务数据：门禁计数是"本机观测值"，不随备份跨设备恢复。
        assertEquals("解析不应把门禁计数当账务数据", 3, dao.countTransactions())
    }
}

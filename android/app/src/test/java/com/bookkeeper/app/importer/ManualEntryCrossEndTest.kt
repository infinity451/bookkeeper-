package com.bookkeeper.app.importer

import com.bookkeeper.app.core.category.CategoryCatalog
import com.bookkeeper.app.core.classify.BuiltinRuleRepository
import com.bookkeeper.app.core.model.ClassificationSource
import com.bookkeeper.app.core.model.TxType
import com.bookkeeper.app.core.transaction.TransactionService
import com.bookkeeper.app.data.db.LedgerDao
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate

/** 手动记账跨端一致性：新增/编辑/列表筛选逐项与 Web 金标一致。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ManualEntryCrossEndTest {

    private lateinit var helper: LedgerDatabaseHelper
    private lateinit var dao: LedgerDao
    private lateinit var catalog: CategoryCatalog

    @Before
    fun setUp() {
        val context = RuntimeEnvironment.getApplication()
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
        helper = LedgerDatabaseHelper(context)
        dao = LedgerDao(helper)
        catalog = dao.catalog()
    }

    @After
    fun tearDown() {
        helper.close()
        RuntimeEnvironment.getApplication().deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
    }

    private fun rules() = BuiltinRuleRepository.load(RuntimeEnvironment.getApplication().assets)

    private fun golden(): JSONObject = ImportTestSupport.golden("golden_manual.json").getJSONObject("manual")

    @Test
    fun createMatchesWeb() {
        val cases = golden().getJSONArray("create")
        for (index in 0 until cases.length()) {
            val case = cases.getJSONObject(index)
            val id = case.getString("id")
            val expected = case.getJSONObject("expected")
            val actual = runCatching {
                when (id) {
                    "manual_leaf" -> TransactionService.createTransaction(
                        dao, catalog, rules(), emptyList(), 1500, TxType.EXPENSE,
                        LocalDate.of(2026, 3, 1), "午饭", categoryId = leaf("餐饮·三餐").id,
                    )
                    "auto_hit" -> TransactionService.createTransaction(
                        dao, catalog, rules(), emptyList(), 3000, TxType.EXPENSE,
                        LocalDate.of(2026, 3, 1), "美团外卖", classificationMethod = "auto",
                    )
                    "auto_miss_with_fallback" -> TransactionService.createTransaction(
                        dao, catalog, rules(), emptyList(), 1000, TxType.EXPENSE,
                        LocalDate.of(2026, 3, 1), "某不知名小店 xyz", classificationMethod = "auto",
                        fallbackCategoryId = leaf("其他·其他").id,
                    )
                    "auto_miss_without_fallback" -> TransactionService.createTransaction(
                        dao, catalog, rules(), emptyList(), 1000, TxType.EXPENSE,
                        LocalDate.of(2026, 3, 1), "某不知名小店 xyz", classificationMethod = "auto",
                    )
                    "income_auto_with_fallback" -> TransactionService.createTransaction(
                        dao, catalog, rules(), emptyList(), 100000, TxType.INCOME,
                        LocalDate.of(2026, 3, 1), "收到工资", classificationMethod = "auto",
                        fallbackCategoryId = leaf("其他收入·其他").id,
                    )
                    "amount_zero" -> TransactionService.createTransaction(
                        dao, catalog, rules(), emptyList(), 0, TxType.EXPENSE,
                        LocalDate.of(2026, 3, 1), "x", categoryId = leaf("餐饮·三餐").id,
                    )
                    "category_non_leaf" -> TransactionService.createTransaction(
                        dao, catalog, rules(), emptyList(), 100, TxType.EXPENSE,
                        LocalDate.of(2026, 3, 1), "x", categoryId = catalog.topByName("餐饮")!!.id,
                    )
                    "category_kind_mismatch" -> TransactionService.createTransaction(
                        dao, catalog, rules(), emptyList(), 100, TxType.EXPENSE,
                        LocalDate.of(2026, 3, 1), "x", categoryId = leaf("工资薪酬·工资").id,
                    )
                    "source_override" -> TransactionService.createTransaction(
                        dao, catalog, rules(), emptyList(), 100, TxType.EXPENSE,
                        LocalDate.of(2026, 3, 1), "x", categoryId = leaf("餐饮·三餐").id,
                        sourceOverride = ClassificationSource.BUILTIN_RULE,
                    )
                    else -> error("未知用例: $id")
                }
            }
            if (expected.getBoolean("ok")) {
                val idValue = actual.getOrThrow()
                val tx = dao.transaction(idValue)!!
                assertEquals("$id category", expected.getString("category_path"), catalog.pathOf(tx.categoryId))
                assertEquals("$id source", expected.getString("source"), tx.classificationSource.wire)
            } else {
                assertTrue("$id 期望失败但成功", actual.isFailure)
            }
        }
    }

    @Test
    fun updateMatchesWeb() {
        val cases = golden().getJSONArray("update")
        for (index in 0 until cases.length()) {
            // 每个用例独立干净库（金标每条用例都基于全新会话），避免 UserRule 跨用例累积。
            resetDatabase()
            val case = cases.getJSONObject(index)
            val id = case.getString("id")
            val expected = case.getJSONObject("expected")
            val txId = TransactionService.createTransaction(
                dao, catalog, rules(), emptyList(), 3000, TxType.EXPENSE,
                LocalDate.of(2026, 3, 1), "美团外卖", classificationMethod = "auto",
            )
            val actual = runCatching {
                when (id) {
                    "edit_amount_only_keeps_source" -> TransactionService.updateTransaction(
                        dao, catalog, rules(), emptyList(), txId, 3500, LocalDate.of(2026, 3, 2), "美团外卖",
                    )
                    "edit_auto_reclassifies" -> TransactionService.updateTransaction(
                        dao, catalog, rules(), emptyList(), txId, 3000, LocalDate.of(2026, 3, 1),
                        "美团外卖", classificationMethod = "auto",
                    )
                    "edit_manual_change_learns" -> TransactionService.updateTransaction(
                        dao, catalog, rules(), emptyList(), txId, 3000, LocalDate.of(2026, 3, 1),
                        "美团外卖", categoryId = leaf("餐饮·三餐").id,
                    )
                    "edit_auto_miss_keeps" -> TransactionService.updateTransaction(
                        dao, catalog, rules(), emptyList(), txId, 3000, LocalDate.of(2026, 3, 1),
                        "某不知名小店 xyz", classificationMethod = "auto",
                    )
                    else -> error("未知用例: $id")
                }
            }
            actual.getOrThrow()
            val tx = dao.transaction(txId)!!
            assertEquals("$id category", expected.getString("category_path"), catalog.pathOf(tx.categoryId))
            assertEquals("$id source", expected.getString("source"), tx.classificationSource.wire)
            val expectedRules = expected.getJSONArray("user_rule")
            val actualRules = dao.userRules()
            assertEquals("$id user_rule 数量", expectedRules.length(), actualRules.size)
            for (ruleIndex in 0 until expectedRules.length()) {
                val expectedRule = expectedRules.getJSONObject(ruleIndex)
                val actualRule = actualRules.first { it.merchantToken == expectedRule.getString("token") }
                assertEquals(
                    "$id user_rule category",
                    expectedRule.getString("category_path"),
                    catalog.pathOf(actualRule.categoryId),
                )
            }
        }
    }

    @Test
    fun listAndFilterMatchWeb() {
        data class Row(
            val amount: Long,
            val type: TxType,
            val date: LocalDate,
            val path: String,
            val source: ClassificationSource,
            val remark: String,
        )

        val dataset = listOf(
            Row(300, TxType.EXPENSE, LocalDate.of(2026, 3, 1), "餐饮·三餐", ClassificationSource.MANUAL, "三餐A"),
            Row(100, TxType.EXPENSE, LocalDate.of(2026, 3, 2), "餐饮·外卖", ClassificationSource.BUILTIN_RULE, "美团外卖"),
            Row(50000, TxType.INCOME, LocalDate.of(2026, 3, 3), "工资薪酬·工资", ClassificationSource.MANUAL, "工资"),
            Row(200, TxType.EXPENSE, LocalDate.of(2026, 3, 4), "餐饮·三餐", ClassificationSource.MANUAL, "三餐B"),
        )
        for (row in dataset) {
            TransactionService.createTransaction(
                dao, catalog, rules(), emptyList(), row.amount, row.type, row.date, row.remark,
                categoryId = leaf(row.path).id, sourceOverride = row.source,
            )
        }
        val cases = golden().getJSONArray("list")
        for (index in 0 until cases.length()) {
            val case = cases.getJSONObject(index)
            val id = case.getString("id")
            val expected = case.getJSONObject("expected")
            val page = when (id) {
                "all" -> TransactionService.listTransactions(dao)
                "date_closed" -> TransactionService.listTransactions(
                    dao, LocalDate.of(2026, 3, 2), LocalDate.of(2026, 3, 3),
                )
                "by_category" -> TransactionService.listTransactions(dao, categoryId = leaf("餐饮·三餐").id)
                "by_type" -> TransactionService.listTransactions(dao, txType = TxType.INCOME)
                "page_2" -> TransactionService.listTransactions(dao, page = 2, pageSize = 2)
                else -> error("未知用例: $id")
            }
            assertEquals("$id total", expected.getInt("total"), page.total)
            assertEquals("$id page", expected.getInt("page"), page.page)
            assertEquals("$id pages", expected.getInt("pages"), page.pages)
            val expectedRows = expected.getJSONArray("rows")
            assertEquals("$id rows", expectedRows.length(), page.items.size)
            for (rowIndex in 0 until expectedRows.length()) {
                val expectedRow = expectedRows.getJSONObject(rowIndex)
                val actual = page.items[rowIndex]
                assertEquals("$id[$rowIndex] amount", expectedRow.getLong("amount_cents"), actual.amountCents)
                assertEquals("$id[$rowIndex] date", expectedRow.getString("tx_date"), actual.txDate.toString())
                assertEquals("$id[$rowIndex] category", expectedRow.getString("category_path"), catalog.pathOf(actual.categoryId))
                assertEquals("$id[$rowIndex] source", expectedRow.getString("source"), actual.classificationSource.wire)
            }
        }
    }

    private fun leaf(path: String) = catalog.leafByPath(path)!!

    private fun resetDatabase() {
        helper.close()
        val context = RuntimeEnvironment.getApplication()
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
        helper = LedgerDatabaseHelper(context)
        dao = LedgerDao(helper)
        catalog = dao.catalog()
    }
}

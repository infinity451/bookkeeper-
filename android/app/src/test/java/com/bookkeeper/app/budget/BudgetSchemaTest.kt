package com.bookkeeper.app.budget

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import com.bookkeeper.app.core.budget.BudgetScope
import com.bookkeeper.app.core.budget.BudgetService
import com.bookkeeper.app.core.model.CategoryKind
import com.bookkeeper.app.data.db.DatabaseHealth
import com.bookkeeper.app.data.db.LedgerDao
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
import com.bookkeeper.app.data.db.LedgerSchema
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Stage 6.5 预算表结构口径：schema v3、`ON DELETE SET NULL` 悬空语义、
 * `UNIQUE(scope_type, category_id)`（SQLite 允许多个 NULL，与原 Web 口径一致）。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BudgetSchemaTest {

    private lateinit var context: Context
    private lateinit var helper: LedgerDatabaseHelper
    private lateinit var dao: LedgerDao

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
        helper = LedgerDatabaseHelper(context)
        dao = LedgerDao(helper)
    }

    @After
    fun tearDown() {
        helper.close()
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
    }

    @Test
    fun schemaVersionIsFourWithBudgetsAndBalanceTables() {
        // Stage 6.8 用户反馈 #2 新增个人余额表 → schema v3 升到 v4（预算表结构未变）。
        assertEquals(4, LedgerSchema.VERSION)
        assertEquals(4, DatabaseHealth.read(helper).schemaVersion)
        assertEquals(0, dao.budgets().size)
        assertEquals("个人余额初始为未设置", null, dao.balanceCents())
    }

    @Test
    fun deletingBudgetedCategoryKeepsOrphanBudget() {
        // 自定义一级支出类目（非系统类目，可删）：预算引用**不**阻止删除（不扩展 Stage 0/1 删除保护）。
        val topId = dao.insertCategory("测试支出", null, 900, CategoryKind.EXPENSE, false)
        BudgetService.setBudget(dao, dao.catalog(), BudgetScope.CATEGORY, 500, topId)

        val deleted = dao.deleteCategory(topId, emptyList())
        assertTrue("预算引用不应阻止删除类目", deleted.ok)
        assertEquals(0, dao.categories().count { it.id == topId })

        val rows = dao.budgets()
        assertEquals("预算记录应保留", 1, rows.size)
        assertEquals("类目删除后应 SET NULL", null, rows.single().categoryId)
        assertEquals(500, rows.single().amountCents)

        val catalog = dao.catalog()
        val budgets = BudgetService.getBudgets(dao, catalog)
        assertEquals(0, budgets.categories.size)
        assertEquals(1, budgets.orphans.size)
        assertTrue("悬空预算应标记类目已删除", budgets.orphans.single().categoryDeleted)

        val progress = BudgetService.budgetProgress(dao, catalog, BudgetTestSupport.today())
        assertEquals("悬空预算不参与正常分类计算", 0, progress.categories.size)
        assertEquals(1, progress.orphans.size)
        assertEquals(500, progress.orphans.single().budgetCents)
    }

    @Test
    fun serviceKeepsTotalBudgetUniqueByUpsert() {
        // total 全局仅 1 条由**服务层**保证（Web 同口径：同 scope 覆盖更新，不新增行）。
        BudgetService.setBudget(dao, dao.catalog(), BudgetScope.TOTAL, 100000, null)
        BudgetService.setBudget(dao, dao.catalog(), BudgetScope.TOTAL, 200000, null)
        val rows = dao.budgets()
        assertEquals(1, rows.size)
        assertEquals(200000, rows.single().amountCents)

        val categoryId = dao.catalog().topByName("餐饮")!!.id
        BudgetService.setBudget(dao, dao.catalog(), BudgetScope.CATEGORY, 500, categoryId)
        BudgetService.setBudget(dao, dao.catalog(), BudgetScope.CATEGORY, 700, categoryId)
        assertEquals(2, dao.budgets().size)
        assertEquals(
            700,
            dao.budgets().first { it.categoryId == categoryId }.amountCents,
        )
    }

    @Test
    fun uniqueConstraintMatchesWebNullSemantics() {
        val categoryId = dao.catalog().topByName("餐饮")!!.id
        dao.insertBudget(BudgetScope.CATEGORY, categoryId, 500)
        assertThrows("同一类目重复设置应被唯一约束拒绝", SQLiteConstraintException::class.java) {
            dao.insertBudget(BudgetScope.CATEGORY, categoryId, 700)
        }

        // SQLite 的 UNIQUE 不约束 NULL（与 Web 实测一致）：DB 级允许多条 total / 多条悬空记录，
        // 语义由服务层保证（total upsert；悬空预算只标记不计算）。
        dao.insertBudget(BudgetScope.TOTAL, null, 100000)
        dao.insertBudget(BudgetScope.TOTAL, null, 200000)
        dao.insertBudget(BudgetScope.CATEGORY, null, 300)
        dao.insertBudget(BudgetScope.CATEGORY, null, 400)
        assertEquals(5, dao.budgets().size)
        val budgets = BudgetService.getBudgets(dao, dao.catalog())
        assertEquals(1, budgets.categories.size)
        assertEquals(2, budgets.orphans.size)
    }

    @Test
    fun budgetAmountMustBePositive() {
        assertThrows(IllegalArgumentException::class.java) {
            BudgetService.setBudget(dao, dao.catalog(), BudgetScope.TOTAL, 0, null)
        }
        assertThrows(IllegalArgumentException::class.java) {
            BudgetService.setBudget(dao, dao.catalog(), BudgetScope.TOTAL, -1, null)
        }
        assertEquals(0, dao.budgets().size)
    }
}

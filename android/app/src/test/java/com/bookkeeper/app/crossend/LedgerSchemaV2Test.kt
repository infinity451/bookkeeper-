package com.bookkeeper.app.crossend

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.bookkeeper.app.core.model.CategoryKind
import com.bookkeeper.app.core.model.TxType
import com.bookkeeper.app.data.db.DatabaseHealth
import com.bookkeeper.app.data.db.LedgerDao
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
import com.bookkeeper.app.data.db.LedgerSchema
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate

/** Stage 6.1 数据库基础：schema v2、seed 幂等、外键、唯一约束、v1→v2 迁移。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LedgerSchemaV2Test {

    private lateinit var context: Context
    private lateinit var helper: LedgerDatabaseHelper

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
        helper = LedgerDatabaseHelper(context)
    }

    @After
    fun tearDown() {
        helper.close()
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
    }

    @Test
    fun schemaVersionIsTwoAndSeedIsComplete() {
        val health = DatabaseHealth.read(helper)
        assertEquals(LedgerSchema.VERSION, health.schemaVersion)
        assertEquals(true, health.foreignKeysEnabled)
        val dao = LedgerDao(helper)
        val catalog = dao.catalog()
        assertEquals(16, catalog.tops.size)
        assertEquals(75, catalog.allLeaves.size)
        assertEquals(91, dao.categories().size)
        // v3 预算表就位
        LedgerSchema.createBudgetsTable(helper.writableDatabase)
        assertEquals(0, dao.budgets().size)
    }

    @Test
    fun seedIsIdempotent() {
        val dao = LedgerDao(helper)
        val before = dao.categories().size
        LedgerSchema.seedCategories(helper.writableDatabase)
        assertEquals(before, dao.categories().size)
    }

    @Test
    fun foreignKeyRejectsUnknownCategory() {
        val dao = LedgerDao(helper)
        assertThrows(SQLiteConstraintException::class.java) {
            dao.insertTransaction(
                txType = TxType.EXPENSE,
                amountCents = 100,
                categoryId = "不存在的类目",
                txDate = LocalDate.of(2026, 1, 1),
                remark = "x",
            )
        }
    }

    @Test
    fun userRuleTokenIsUniqueAndOverwriteUpdatesCategory() {
        val dao = LedgerDao(helper)
        val catalog = dao.catalog()
        val breakfast = catalog.leafByPath("餐饮·三餐")!!.id
        val taxi = catalog.leafByPath("交通出行·打车")!!.id
        val firstId = dao.upsertUserRule("美团", breakfast)
        val secondId = dao.upsertUserRule("美团", taxi)
        assertEquals(firstId, secondId)
        val rules = dao.userRules()
        assertEquals(1, rules.size)
        assertEquals(taxi, rules.first().categoryId)
    }

    @Test
    fun v1DatabaseMigratesToCurrent() {
        helper.close()
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
        V1Helper(context).use { v1 ->
            v1.writableDatabase // 触发 onCreate(v1)
        }
        val upgraded = LedgerDatabaseHelper(context)
        upgraded.use {
            val health = DatabaseHealth.read(it)
            assertEquals(LedgerSchema.VERSION, health.schemaVersion)
            val dao = LedgerDao(it)
            assertEquals(91, dao.categories().size)
            assertNotNull(dao.catalog().leafByPath("餐饮·三餐"))
            assertEquals(0, dao.budgets().size)
        }
    }

    /** 模拟 6.0 的 schema v1（仅 app_meta）。 */
    private class V1Helper(context: Context) :
        SQLiteOpenHelper(context, LedgerDatabaseHelper.DATABASE_NAME, null, 1) {

        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE app_meta (key TEXT PRIMARY KEY NOT NULL, value TEXT NOT NULL, updated_at TEXT NOT NULL)"
            )
            val values = ContentValues().apply {
                put("key", "schema_version")
                put("value", "1")
                put("updated_at", "2026-09-09 00:00:00")
            }
            db.insert("app_meta", null, values)
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
    }
}

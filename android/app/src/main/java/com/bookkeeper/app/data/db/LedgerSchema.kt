package com.bookkeeper.app.data.db

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import com.bookkeeper.app.core.category.CategorySeed
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.UUID

/**
 * Stage 6.1 账本表结构与预置类目 seed（对齐 Stage 1-5 冻结模型语义）。
 *
 * schema v2 新增 categories / transactions / user_rules 三表；
 * 金额 INTEGER（分）、日期 TEXT（YYYY-MM-DD）、时间 TEXT（UTC naive）、枚举 TEXT。
 * 外键由 `LedgerDatabaseHelper.onConfigure` 每连接 PRAGMA foreign_keys=ON 保证。
 * seed 幂等：按 (name, parent_id, kind) / (name, parent_id) 查重后插入。
 */
object LedgerSchema {

    const val VERSION = 4

    fun createLedgerTables(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS categories (
                id TEXT PRIMARY KEY NOT NULL,
                name TEXT NOT NULL,
                parent_id TEXT REFERENCES categories(id),
                sort_order INTEGER NOT NULL,
                kind TEXT NOT NULL,
                is_system INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS transactions (
                id TEXT PRIMARY KEY NOT NULL,
                amount INTEGER NOT NULL,
                tx_type TEXT NOT NULL,
                category_id TEXT NOT NULL REFERENCES categories(id),
                tx_date TEXT NOT NULL,
                remark TEXT,
                pay_method TEXT NOT NULL,
                classification_source TEXT NOT NULL,
                created_at TEXT NOT NULL,
                updated_at TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS ix_transactions_tx_date ON transactions(tx_date)")
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS ix_transactions_category_id ON transactions(category_id)"
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS user_rules (
                id TEXT PRIMARY KEY NOT NULL,
                merchant_token TEXT NOT NULL UNIQUE,
                category_id TEXT NOT NULL REFERENCES categories(id),
                created_at TEXT NOT NULL,
                updated_at TEXT NOT NULL
            )
            """.trimIndent()
        )
    }

    fun seedCategories(db: SQLiteDatabase) {
        CategorySeed.TOPS.forEachIndexed { topIndex, top ->
            val topId = findCategoryId(db, top.name, null, top.kind.wire) ?: run {
                val values = ContentValues().apply {
                    put("id", newId())
                    put("name", top.name)
                    putNull("parent_id")
                    put("sort_order", topIndex)
                    put("kind", top.kind.wire)
                    put("is_system", if (top.isSystem) 1 else 0)
                }
                db.insert("categories", null, values)
                findCategoryId(db, top.name, null, top.kind.wire)!!
            }
            top.leaves.forEachIndexed { leafIndex, leaf ->
                if (findCategoryId(db, leaf.name, topId, top.kind.wire) == null) {
                    val values = ContentValues().apply {
                        put("id", newId())
                        put("name", leaf.name)
                        put("parent_id", topId)
                        put("sort_order", leafIndex)
                        put("kind", top.kind.wire)
                        put("is_system", if (leaf.isSystem) 1 else 0)
                    }
                    db.insert("categories", null, values)
                }
            }
        }
    }

    /**
     * Stage 6.5 预算表（口径对齐 Web `Budget` 模型）：
     * scope_type ∈ {total, category}；category_id 可空且 `ON DELETE SET NULL`（类目删除后记录保留、置 NULL）；
     * amount_cents 整数分；UNIQUE(scope_type, category_id)（SQLite 允许多个 NULL，total 由服务层保证唯一）。
     */
    fun createBudgetsTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS budgets (
                id TEXT PRIMARY KEY NOT NULL,
                scope_type TEXT NOT NULL,
                category_id TEXT REFERENCES categories(id) ON DELETE SET NULL,
                amount_cents INTEGER NOT NULL,
                created_at TEXT NOT NULL,
                updated_at TEXT NOT NULL,
                UNIQUE(scope_type, category_id)
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS ix_budgets_category_id ON budgets(category_id)")
    }

    /**
     * Stage 6.8 个人余额表（用户自己维护的"当前可用金额"，与交易表相互独立）：
     * 固定单行（id='current'），金额为整数分（可为 0 或负数），updated_at 为 UTC 文本。
     * 不存任何账务正文；不参与导出结构之外的任何服务端交互。
     */
    fun createBalanceTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS account_balance (
                id TEXT PRIMARY KEY NOT NULL,
                amount_cents INTEGER NOT NULL,
                updated_at TEXT NOT NULL
            )
            """.trimIndent()
        )
    }

    fun updateSchemaVersion(db: SQLiteDatabase, version: Int) {
        val now = utcNow()
        val values = ContentValues().apply {
            put("value", version.toString())
            put("updated_at", now)
        }
        val updated = db.update("app_meta", values, "key=?", arrayOf("schema_version"))
        if (updated == 0) {
            val insert = ContentValues().apply {
                put("key", "schema_version")
                put("value", version.toString())
                put("updated_at", now)
            }
            db.insert("app_meta", null, insert)
        }
    }

    fun newId(): String = UUID.randomUUID().toString().replace("-", "")

    private fun utcNow(): String =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
            .withZone(ZoneOffset.UTC)
            .format(Instant.now())

    private fun findCategoryId(
        db: SQLiteDatabase,
        name: String,
        parentId: String?,
        kind: String,
    ): String? {
        val selection = if (parentId == null) {
            "name=? AND parent_id IS NULL AND kind=?"
        } else {
            "name=? AND parent_id=? AND kind=?"
        }
        val args = if (parentId == null) arrayOf(name, kind) else arrayOf(name, parentId, kind)
        db.query("categories", arrayOf("id"), selection, args, null, null, null).use { cursor ->
            return if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }
}

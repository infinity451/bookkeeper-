package com.bookkeeper.app.data.db

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * 账本本地数据库入口（Stage 6.0 基础，schema 版本 1）。
 *
 * 职责：创建/升级应用私有目录下的 SQLite 库，并在每个连接上启用外键约束。
 * 不负责：账本四表（categories/transactions/user_rules/budgets）的具体结构与业务规则——
 *        这些在 6.1 按 Stage 1-5 冻结契约创建，本类只提供版本化迁移入口。
 * 关键约束：
 * - 每个连接 PRAGMA foreign_keys=ON（等价 setForeignKeyConstraintsEnabled），删除保护/级联才生效；
 * - 升级必须走显式迁移，未实现即抛错（禁止静默重建/丢数据）；
 * - 数据库文件位于应用私有目录，配合 AndroidManifest allowBackup=false，账本不出设备。
 */
class LedgerDatabaseHelper(context: Context) : SQLiteOpenHelper(
    context,
    DATABASE_NAME,
    null,
    DATABASE_VERSION,
) {

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        // SQLite 默认关闭外键；Stage 1-5 的删除保护依赖外键一致性。
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        // 6.0 只建元数据/健康检查表；账本四表在 6.1 创建。
        db.execSQL(
            """
            CREATE TABLE app_meta (
                key TEXT PRIMARY KEY NOT NULL,
                value TEXT NOT NULL,
                updated_at TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            "INSERT INTO app_meta(key, value, updated_at) VALUES('schema_version', ?, datetime('now'))",
            arrayOf(DATABASE_VERSION.toString()),
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // 迁移入口：6.1 起按版本追加迁移步骤；未实现的迁移必须失败，不能静默丢数据。
        throw IllegalStateException(
            "未实现数据库迁移: $oldVersion -> $newVersion（6.1 起按版本追加迁移步骤）"
        )
    }

    override fun onDowngrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        throw IllegalStateException("数据库版本回退未授权: $oldVersion -> $newVersion")
    }

    companion object {
        /** 本地库文件名（与 Web 侧 data/bookkeeper.db 同名，语义继承，非文件迁移）。 */
        const val DATABASE_NAME = "bookkeeper.db"

        /** schema 版本；6.1 引入账本四表时升到 2 并实现迁移。 */
        const val DATABASE_VERSION = 1
    }
}

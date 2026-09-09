package com.bookkeeper.app.data.db

import android.database.sqlite.SQLiteOpenHelper

/**
 * 本地数据库启动自检结果（Stage 6.0）。
 *
 * 只读取 schema 版本、外键开关、元数据行数，用于证明"骨架可启动 + 数据库基础就绪"；
 * 不参与任何账务计算，也不写账务数据。
 */
data class DatabaseHealth(
    val schemaVersion: Int,
    val foreignKeysEnabled: Boolean,
    val metaRowCount: Int,
) {
    companion object {
        /** 打开可读库并做三项只读检查；异常直接抛出（启动失败必须可见，不静默降级）。 */
        fun read(helper: SQLiteOpenHelper): DatabaseHealth {
            val db = helper.readableDatabase

            val foreignKeysEnabled = db.rawQuery("PRAGMA foreign_keys", null).use { cursor ->
                cursor.moveToFirst() && cursor.getInt(0) == 1
            }

            val schemaVersion = db.rawQuery(
                "SELECT value FROM app_meta WHERE key = 'schema_version'",
                null,
            ).use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0).toIntOrNull() ?: -1 else -1
            }

            val metaRowCount = db.rawQuery("SELECT COUNT(*) FROM app_meta", null).use { cursor ->
                if (cursor.moveToFirst()) cursor.getInt(0) else 0
            }

            return DatabaseHealth(schemaVersion, foreignKeysEnabled, metaRowCount)
        }
    }
}

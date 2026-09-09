package com.bookkeeper.app.data.db

import android.content.Context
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
 * Stage 6.0 数据库基础验证（Robolectric，JVM 内真实打开 Android SQLite）。
 *
 * 覆盖：外键在每个连接上开启、schema 版本写入 app_meta、库文件名、未实现迁移必须失败。
 * 不使用 mock：直接打开真实 SQLite 库并查询 PRAGMA/表内容。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LedgerDatabaseHelperTest {

    private lateinit var context: Context
    private lateinit var helper: LedgerDatabaseHelper

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        helper = LedgerDatabaseHelper(context)
    }

    @After
    fun tearDown() {
        helper.close()
    }

    @Test
    fun foreignKeysAreEnabledOnConnection() {
        val enabled = helper.readableDatabase.rawQuery("PRAGMA foreign_keys", null).use { cursor ->
            cursor.moveToFirst() && cursor.getInt(0) == 1
        }
        assertTrue("每个连接必须 PRAGMA foreign_keys=ON", enabled)
    }

    @Test
    fun schemaVersionIsSeededInAppMeta() {
        val version = helper.readableDatabase.rawQuery(
            "SELECT value FROM app_meta WHERE key = 'schema_version'",
            null,
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            cursor.getString(0)
        }
        assertEquals(LedgerDatabaseHelper.DATABASE_VERSION.toString(), version)
    }

    @Test
    fun databaseFileUsesBookkeeperName() {
        val path = helper.readableDatabase.path
        assertTrue("实际库文件: $path", path != null && path.endsWith("bookkeeper.db"))
    }

    @Test
    fun unimplementedUpgradeFailsInsteadOfSilentlyRecreating() {
        val db = helper.writableDatabase
        assertThrows(IllegalStateException::class.java) {
            helper.onUpgrade(db, LedgerDatabaseHelper.DATABASE_VERSION, LedgerDatabaseHelper.DATABASE_VERSION + 1)
        }
    }
}

package com.bookkeeper.app.ai

import android.content.Context
import com.bookkeeper.app.core.ai.UserKeyStore
import com.bookkeeper.app.core.backup.BackupService
import com.bookkeeper.app.core.model.PayMethod
import com.bookkeeper.app.core.model.TxType
import com.bookkeeper.app.data.db.LedgerDao
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * 模式 B 的用户 Key 安全边界：只在本机、不进账本、不进导出、只在需要时以掩码展示。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UserKeyStoreTest {

    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val key = "sk-unit-test-ABCD1234"

    @Before
    fun setUp() {
        context.getSharedPreferences(UserKeyStore.PREFS_NAME, 0).edit().clear().commit()
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
    }

    @After
    fun tearDown() {
        context.getSharedPreferences(UserKeyStore.PREFS_NAME, 0).edit().clear().commit()
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
    }

    @Test
    fun saveLoadMaskAndClear() {
        assertNull(UserKeyStore.load(context))
        assertFalse(UserKeyStore.hasKey(context))
        UserKeyStore.save(context, "  $key  ")
        assertEquals("应去掉首尾空白", key, UserKeyStore.load(context))
        assertTrue(UserKeyStore.hasKey(context))
        assertEquals("****1234", UserKeyStore.masked(context))
        assertFalse("掩码不得泄露完整 Key", UserKeyStore.masked(context)!!.contains(key))
        UserKeyStore.save(context, "   ")
        assertNull("空白输入等于删除", UserKeyStore.load(context))
        UserKeyStore.save(context, key)
        UserKeyStore.clear(context)
        assertNull(UserKeyStore.load(context))
    }

    @Test
    fun keyIsNeverWrittenIntoTheLedgerDatabase() {
        UserKeyStore.save(context, key)
        val helper = LedgerDatabaseHelper(context)
        val dao = LedgerDao(helper)
        dao.insertTransaction(
            TxType.EXPENSE, 1500, dao.catalog().leafByPath("餐饮·外卖")!!.id,
            LocalDate.of(2026, 9, 12), "某小店", PayMethod.WECHAT,
        )
        helper.close()

        val dbFile = context.getDatabasePath(LedgerDatabaseHelper.DATABASE_NAME)
        val bytes = dbFile.readBytes()
        assertFalse(
            "账本数据库里不得出现用户 Key",
            String(bytes, Charsets.ISO_8859_1).contains(key),
        )
    }

    @Test
    fun keyIsNeverIncludedInExportedBackup() {
        UserKeyStore.save(context, key)
        val helper = LedgerDatabaseHelper(context)
        val dao = LedgerDao(helper)
        dao.insertTransaction(
            TxType.EXPENSE, 1500, dao.catalog().leafByPath("餐饮·外卖")!!.id,
            LocalDate.of(2026, 9, 12), "某小店", PayMethod.WECHAT,
        )
        val json = BackupService.exportJson(dao, dao.catalog(), "2026-09-12 10:00:00")
        helper.close()

        assertFalse("导出文件不得包含 Key", json.contains(key))
        val root = JSONObject(json)
        assertEquals(
            setOf("format", "version", "exported_at", "transactions", "user_rules", "budgets"),
            root.keys().asSequence().toSet(),
        )
    }

    @Test
    fun keyIsNotIncludedInGateCountersOrWalletData() {
        UserKeyStore.save(context, key)
        val counters = com.bookkeeper.app.core.gate.GateCounters.snapshot(context).toJson()
        assertFalse(counters.toString().contains(key))
        assertEquals(
            setOf("confirm_shown", "confirm_saved", "confirm_abandoned", "ai_error"),
            counters.keys().asSequence().toSet(),
        )
    }
}

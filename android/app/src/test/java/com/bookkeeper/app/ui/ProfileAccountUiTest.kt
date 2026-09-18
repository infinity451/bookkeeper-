package com.bookkeeper.app.ui

import android.content.Context
import android.widget.EditText
import com.bookkeeper.app.R
import com.bookkeeper.app.core.model.PayMethod
import com.bookkeeper.app.core.model.TxType
import com.bookkeeper.app.core.security.LedgerLock
import com.bookkeeper.app.data.db.LedgerDao
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
import com.bookkeeper.app.data.prefs.LocalPrefs
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate

/**
 * 账号 / 个人信息（0.1.1 决策 22）：本地昵称可改、空输入回落默认值、持久化、**不进导出文件**；无账号体系。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProfileAccountUiTest {

    private val context: Context get() = RuntimeEnvironment.getApplication()
    private lateinit var backupFile: File

    @Before
    fun setUp() {
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
        LocalPrefs.clear(context)
        LedgerUiDependencies.asyncRunnerOverride = { it.run() }
        LedgerLock.setEnabled(context, false)
        LedgerLock.markUnlocked()
        backupFile = File(context.cacheDir, "profile-account-test.json")
        backupFile.delete()
        LedgerUiDependencies.backupFileOverride = backupFile
    }

    @After
    fun tearDown() {
        LocalPrefs.clear(context)
        LedgerUiDependencies.asyncRunnerOverride = null
        LedgerUiDependencies.backupFileOverride = null
        LedgerLock.setEnabled(context, false)
        backupFile.delete()
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
    }

    @Test
    fun nicknameEditPersistsAndBlankFallsBackToDefault() {
        var controller = Robolectric.buildActivity(ProfileAccountActivity::class.java).setup()
        var activity = controller.get()
        assertEquals(
            "默认昵称",
            LocalPrefs.DEFAULT_NICKNAME,
            activity.findViewById<EditText>(R.id.account_nickname_input).text.toString(),
        )

        activity.findViewById<EditText>(R.id.account_nickname_input).setText("我的新昵称")
        assertEquals("我的新昵称", activity.saveNickname())
        assertEquals("我的新昵称", LocalPrefs.nickname(context))
        controller.pause().stop().destroy()

        // 重建页面（重启等价）：仍为新值
        controller = Robolectric.buildActivity(ProfileAccountActivity::class.java).setup()
        activity = controller.get()
        assertEquals(
            "重启后仍应为新昵称",
            "我的新昵称",
            activity.findViewById<EditText>(R.id.account_nickname_input).text.toString(),
        )

        // 空输入回落到默认值
        activity.findViewById<EditText>(R.id.account_nickname_input).setText("   ")
        assertEquals(LocalPrefs.DEFAULT_NICKNAME, activity.saveNickname())
        assertEquals(LocalPrefs.DEFAULT_NICKNAME, LocalPrefs.nickname(context))
        controller.pause().stop().destroy()
    }

    @Test
    fun nicknameNeverEntersExportFile() {
        LocalPrefs.setNickname(context, "昵称不许导出")
        val helper = LedgerDatabaseHelper(context)
        val dao = LedgerDao(helper)
        dao.insertTransaction(
            TxType.EXPENSE, 300, dao.catalog().leafByPath("餐饮·三餐")!!.id,
            LocalDate.of(2026, 9, 1), "早饭", PayMethod.WECHAT,
        )
        helper.close()

        val controller = Robolectric.buildActivity(ImportExportActivity::class.java).setup()
        controller.get().findViewById<android.view.View>(R.id.import_export_export).performClick()
        controller.pause().stop().destroy()

        assertTrue("导出文件应产生", backupFile.exists())
        val exported = backupFile.readText()
        assertFalse("导出文件不得包含昵称", exported.contains("昵称不许导出"))
        // 也不得包含其它本机偏好的键名。
        assertFalse("导出文件不得包含本机偏好键", exported.contains("default_pay_method"))
        assertFalse("导出文件不得包含本机偏好键", exported.contains("home_module_"))
    }
}

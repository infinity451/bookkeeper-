package com.bookkeeper.app.ui

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import com.bookkeeper.app.R
import com.bookkeeper.app.core.account.AccountSession
import com.bookkeeper.app.core.security.LedgerLock
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
import com.bookkeeper.app.data.prefs.LocalPrefs
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * 「我的」页唯一新增入口（Phase 4 / D4）：
 * - 新增一行「账号与登录」并可跳转登录页；
 * - 右侧值随登录态展示（未登录 / 掩码邮箱）；
 * - 原有 8 个条目**一个都不少**（入口最小化：不改动既有行与页面结构）。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProfileLoginEntryTest {

    private val context: Context get() = RuntimeEnvironment.getApplication()

    @Before
    fun setUp() {
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
        LocalPrefs.clear(context)
        AccountSession.clear(context)
        LedgerUiDependencies.asyncRunnerOverride = { it.run() }
        LedgerLock.setEnabled(context, false)
        LedgerLock.markUnlocked()
    }

    @After
    fun tearDown() {
        LocalPrefs.clear(context)
        AccountSession.clear(context)
        LedgerUiDependencies.asyncRunnerOverride = null
        LedgerLock.setEnabled(context, false)
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
    }

    private fun launch() = Robolectric.buildActivity(ProfileActivity::class.java).setup()

    private fun collectTexts(root: View): List<String> {
        val out = mutableListOf<String>()
        fun walk(view: View) {
            if (view is TextView) out.add(view.text.toString())
            if (view is ViewGroup) {
                for (index in 0 until view.childCount) walk(view.getChildAt(index))
            }
        }
        walk(root)
        return out
    }

    @Test
    fun loginEntryExistsAndOpensLoginPage() {
        val controller = launch()
        val activity = controller.get()

        val row = activity.findViewById<View>(R.id.profile_row_login)
        assertNotNull("「我的」页必须有唯一的账号与登录入口", row)
        row.performClick()
        assertEquals(
            AccountLoginActivity::class.java.name,
            shadowOf(activity).nextStartedActivity?.component?.className,
        )
        controller.pause().stop().destroy()
    }

    @Test
    fun loginEntryShowsLoggedOutStateAndAllEightExistingEntriesRemain() {
        val controller = launch()
        val activity = controller.get()

        assertEquals(
            "未登录",
            collectTexts(activity.findViewById(R.id.profile_row_login)).firstOrNull {
                it == "未登录"
            },
        )
        val existing = listOf(
            R.id.profile_row_account,
            R.id.profile_row_settings,
            R.id.profile_row_import_export,
            R.id.profile_row_security,
            R.id.profile_row_permissions,
            R.id.profile_row_help,
            R.id.profile_row_version,
            R.id.profile_row_about,
        )
        for (id in existing) {
            assertNotNull("既有条目不得因新增入口而缺失：$id", activity.findViewById<View>(id))
        }
        controller.pause().stop().destroy()
    }

    @Test
    fun loginEntryShowsMaskedEmailWhenLoggedIn() {
        AccountSession.save(context, "tok-1", "user@example.com", 3_600)
        val controller = launch()
        val activity = controller.get()

        val texts = collectTexts(activity.findViewById(R.id.profile_row_login))
        assertTrue("已登录时入口显示掩码邮箱：$texts", texts.any { it == "u***@example.com" })
        controller.pause().stop().destroy()
    }
}

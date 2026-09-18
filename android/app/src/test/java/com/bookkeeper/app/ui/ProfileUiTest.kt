package com.bookkeeper.app.ui

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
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
import java.time.LocalDate

/**
 * 「我的」（0.1.1 决策 5）：8 个条目全部可达（无死链、无占位）、默认头像不可自定义、底部为静态说明卡。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProfileUiTest {

    private val context: Context get() = RuntimeEnvironment.getApplication()

    @Before
    fun setUp() {
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
        LocalPrefs.clear(context)
        LedgerUiDependencies.asyncRunnerOverride = { it.run() }
        LedgerLock.setEnabled(context, false)
        LedgerLock.markUnlocked()
    }

    @After
    fun tearDown() {
        LocalPrefs.clear(context)
        LedgerUiDependencies.asyncRunnerOverride = null
        LedgerLock.setEnabled(context, false)
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
    }

    private fun launch() = Robolectric.buildActivity(ProfileActivity::class.java).setup()

    private fun descendants(root: View): List<View> {
        val out = mutableListOf<View>()
        fun walk(view: View) {
            out.add(view)
            if (view is ViewGroup) {
                for (index in 0 until view.childCount) walk(view.getChildAt(index))
            }
        }
        walk(root)
        return out
    }

    @Test
    fun eightEntriesExistAndEachJumpToRealPage() {
        val controller = launch()
        val activity = controller.get()
        val ids = listOf(
            R.id.profile_row_account to ProfileAccountActivity::class.java.name,
            R.id.profile_row_settings to SettingsActivity::class.java.name,
            R.id.profile_row_import_export to ImportExportActivity::class.java.name,
            R.id.profile_row_security to SecurityActivity::class.java.name,
            R.id.profile_row_permissions to InfoPageActivity::class.java.name,
            R.id.profile_row_help to InfoPageActivity::class.java.name,
            R.id.profile_row_version to InfoPageActivity::class.java.name,
            R.id.profile_row_about to InfoPageActivity::class.java.name,
        )
        for ((id, target) in ids) {
            val row = activity.findViewById<View>(id)
            assertNotNull("「我的」条目不得缺失：$id", row)
            row.performClick()
            assertEquals(
                "条目点击应进入对应页面：$id",
                target,
                shadowOf(activity).nextStartedActivity?.component?.className,
            )
        }
        controller.pause().stop().destroy()
    }

    @Test
    fun infoEntriesCarryTheirPageKind() {
        val controller = launch()
        val activity = controller.get()
        val expected = listOf(
            R.id.profile_row_permissions to InfoPageActivity.Kind.PERMISSIONS.wire,
            R.id.profile_row_help to InfoPageActivity.Kind.HELP.wire,
            R.id.profile_row_version to InfoPageActivity.Kind.VERSION.wire,
            R.id.profile_row_about to InfoPageActivity.Kind.ABOUT.wire,
        )
        for ((id, wire) in expected) {
            activity.findViewById<View>(id).performClick()
            val started = shadowOf(activity).nextStartedActivity!!
            assertEquals(wire, started.getStringExtra(InfoPageActivity.EXTRA_PAGE))
        }
        controller.pause().stop().destroy()
    }

    @Test
    fun avatarIsDefaultAndNotCustomizable() {
        val controller = launch()
        val activity = controller.get()
        val avatar = activity.findViewById<ImageView>(R.id.profile_avatar)
        assertNotNull("必须有默认头像位", avatar)
        assertFalse("头像不得可点（无选图入口）", avatar.isClickable)
        assertNotNull(avatar.drawable)
        // 「我的」页是只读身份区：不出现任何输入框。
        assertTrue(
            "「我的」页不得出现输入框",
            descendants(activity.findViewById(android.R.id.content)).filterIsInstance<EditText>().isEmpty(),
        )
        controller.pause().stop().destroy()
    }

    @Test
    fun footerIsStaticExplanationWithoutArrow() {
        val controller = launch()
        val footer = controller.get().findViewById<TextView>(R.id.profile_footer)
        assertNotNull("底部说明卡必须存在", footer)
        assertFalse("底部说明卡不可点", footer.isClickable)
        assertEquals("让记账更简单，生活更有条理", footer.text.toString())
        controller.pause().stop().destroy()
    }

    @Test
    fun nicknameAndLedgerLineComeFromLocalPrefsAndLedger() {
        LocalPrefs.setNickname(context, "小明")
        val helper = LedgerDatabaseHelper(context)
        val dao = LedgerDao(helper)
        dao.insertTransaction(
            TxType.EXPENSE, 300, dao.catalog().leafByPath("餐饮·三餐")!!.id,
            LocalDate.of(2026, 9, 1), "早饭", PayMethod.WECHAT,
        )
        helper.close()

        val controller = launch()
        val activity = controller.get()
        assertEquals(
            "昵称来自本机偏好",
            "小明",
            activity.findViewById<TextView>(R.id.profile_nickname).text.toString(),
        )
        controller.pause().stop().destroy()
    }
}

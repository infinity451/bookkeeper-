package com.bookkeeper.app.ui

import android.app.Activity
import android.content.Context
import android.view.View
import android.widget.EditText
import android.widget.TextView
import com.bookkeeper.app.R
import com.bookkeeper.app.account.FakeAccountApi
import com.bookkeeper.app.core.account.AccountSession
import com.bookkeeper.app.core.account.RegisterResult
import com.bookkeeper.app.core.security.LedgerLock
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
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * 注册页（Phase 4 / D4）：输入校验（邮箱格式 / 密码 ≥8 位 / 两次一致）、
 * 成功后返回 `RESULT_OK` + 邮箱（**不自动登录、不产生任何账本数据**）、失败提示。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AccountRegisterUiTest {

    private val context: Context get() = RuntimeEnvironment.getApplication()
    private lateinit var api: FakeAccountApi

    @Before
    fun setUp() {
        AccountSession.clear(context)
        LedgerLock.setEnabled(context, false)
        LedgerLock.markUnlocked()
        api = FakeAccountApi()
        AccountDependencies.apiOverride = api
        AccountDependencies.asyncRunnerOverride = { it.run() }
    }

    @After
    fun tearDown() {
        AccountDependencies.apiOverride = null
        AccountDependencies.asyncRunnerOverride = null
        AccountSession.clear(context)
        LedgerLock.setEnabled(context, false)
    }

    private fun launch() = Robolectric.buildActivity(AccountRegisterActivity::class.java).setup()

    private fun status(activity: AccountRegisterActivity): String =
        activity.findViewById<TextView>(R.id.account_register_status).text.toString()

    private fun fill(
        activity: AccountRegisterActivity,
        email: String,
        password: String,
        confirm: String,
    ) {
        activity.findViewById<EditText>(R.id.account_register_email).setText(email)
        activity.findViewById<EditText>(R.id.account_register_password).setText(password)
        activity.findViewById<EditText>(R.id.account_register_confirm).setText(confirm)
    }

    private fun click(activity: AccountRegisterActivity, id: Int) {
        activity.findViewById<View>(id).performClick()
    }

    @Test
    fun validationBlocksInvalidEmailShortPasswordAndMismatch() {
        val controller = launch()
        val activity = controller.get()

        fill(activity, "bad-email", "password-123", "password-123")
        click(activity, R.id.account_register_submit)
        assertEquals("邮箱格式不正确", status(activity))

        fill(activity, "user@example.com", "short", "short")
        click(activity, R.id.account_register_submit)
        assertEquals("密码至少 8 位", status(activity))

        fill(activity, "user@example.com", "password-123", "password-456")
        click(activity, R.id.account_register_submit)
        assertEquals("两次输入的密码不一致", status(activity))

        assertTrue("校验不通过不得发起网络请求", api.registerCalls.isEmpty())
        assertFalse(activity.isFinishing)
    }

    @Test
    fun successFinishesWithEmailResultWithoutAutoLogin() {
        api.registerResult = RegisterResult.Ok("user@example.com")
        val controller = launch()
        val activity = controller.get()
        fill(activity, "User@Example.com", "password-123", "password-123")

        click(activity, R.id.account_register_submit)

        assertTrue(activity.isFinishing)
        assertEquals(Activity.RESULT_OK, shadowOf(activity).resultCode)
        assertEquals(
            "user@example.com",
            shadowOf(activity).resultIntent?.getStringExtra(AccountRegisterActivity.EXTRA_EMAIL),
        )
        // 注册不自动登录：登录态仍为空（令牌只能在登录成功后产生）。
        assertFalse(AccountSession.isLoggedIn(context))
    }

    @Test
    fun serverFailureShowsMessageAndKeepsPage() {
        api.registerResult = RegisterResult.Failure("email_taken", "该邮箱已注册")
        val controller = launch()
        val activity = controller.get()
        fill(activity, "user@example.com", "password-123", "password-123")

        click(activity, R.id.account_register_submit)

        assertEquals("该邮箱已注册", status(activity))
        assertFalse(activity.isFinishing)
    }
}

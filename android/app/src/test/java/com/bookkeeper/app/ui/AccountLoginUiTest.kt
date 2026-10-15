package com.bookkeeper.app.ui

import android.content.Context
import android.view.View
import android.widget.EditText
import android.widget.TextView
import com.bookkeeper.app.R
import com.bookkeeper.app.account.FakeAccountApi
import com.bookkeeper.app.core.account.AccountSession
import com.bookkeeper.app.core.account.LoginResult
import com.bookkeeper.app.core.account.MeResult
import com.bookkeeper.app.core.security.LedgerLock
import com.bookkeeper.app.data.db.LedgerDatabaseHelper
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
 * 账号与登录页（Phase 4 / D4）：表单校验、登录成功保存登录态、失败提示、
 * 注册入口跳转、退出登录、注册成功回填。
 *
 * 边界断言：未登录时本地功能不受影响（本页只读写本机登录态，不触碰任何账本数据）。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AccountLoginUiTest {

    private val context: Context get() = RuntimeEnvironment.getApplication()
    private lateinit var api: FakeAccountApi

    @Before
    fun setUp() {
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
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
        context.deleteDatabase(LedgerDatabaseHelper.DATABASE_NAME)
    }

    private fun launch() = Robolectric.buildActivity(AccountLoginActivity::class.java).setup()

    private fun status(activity: AccountLoginActivity): String =
        activity.findViewById<TextView>(R.id.account_login_status).text.toString()

    private fun fill(activity: AccountLoginActivity, email: String, password: String) {
        activity.findViewById<EditText>(R.id.account_login_email).setText(email)
        activity.findViewById<EditText>(R.id.account_login_password).setText(password)
    }

    private fun click(activity: AccountLoginActivity, id: Int) {
        activity.findViewById<View>(id).performClick()
    }

    @Test
    fun formRequiresEmailAndPasswordBeforeCallingServer() {
        val activity = launch().get()

        click(activity, R.id.account_login_submit)
        assertEquals("请输入邮箱", status(activity))

        activity.findViewById<EditText>(R.id.account_login_email).setText("bad-email")
        click(activity, R.id.account_login_submit)
        assertEquals("邮箱格式不正确", status(activity))

        activity.findViewById<EditText>(R.id.account_login_email).setText("user@example.com")
        click(activity, R.id.account_login_submit)
        assertEquals("请输入密码", status(activity))

        assertTrue("校验不通过不得发起网络请求", api.loginCalls.isEmpty())
        assertFalse(AccountSession.isLoggedIn(context))
    }

    @Test
    fun successfulLoginStoresSessionLocallyAndRendersLoggedInState() {
        api.loginResult = LoginResult.Ok("tok-9", "user@example.com", 3_600)
        val activity = launch().get()
        fill(activity, "User@Example.com", "password-123")

        click(activity, R.id.account_login_submit)

        assertTrue(AccountSession.isLoggedIn(context))
        assertEquals("tok-9", AccountSession.token(context))
        assertEquals("user@example.com", AccountSession.email(context))
        assertEquals(
            listOf(FakeAccountApi.Call("User@Example.com", "password-123")),
            api.loginCalls,
        )
        // 已登录视图：出现状态卡与退出按钮，登录表单消失。
        assertNotNull(activity.findViewById<View>(R.id.account_login_state))
        assertNotNull(activity.findViewById<View>(R.id.account_login_logout))
        assertNull(activity.findViewById<View>(R.id.account_login_email))
        assertEquals("登录成功（登录态已保存在本机）", status(activity))
    }

    @Test
    fun failedLoginKeepsFormAndShowsServerMessage() {
        api.loginResult = LoginResult.Failure("invalid_credentials", "邮箱或密码不正确")
        val activity = launch().get()
        fill(activity, "user@example.com", "wrong-password")

        click(activity, R.id.account_login_submit)

        assertFalse(AccountSession.isLoggedIn(context))
        assertEquals("邮箱或密码不正确", status(activity))
        assertNotNull("失败时保留表单", activity.findViewById<View>(R.id.account_login_email))
    }

    @Test
    fun registerEntryOpensRegisterPage() {
        val activity = launch().get()
        click(activity, R.id.account_login_go_register)

        assertEquals(
            AccountRegisterActivity::class.java.name,
            shadowOf(activity).nextStartedActivity?.component?.className,
        )
    }

    @Test
    fun loggedInStateShowsMaskedEmailAndLogoutClearsIt() {
        AccountSession.save(context, "tok-1", "user@example.com", 3_600)
        val activity = launch().get()

        assertNotNull(activity.findViewById<View>(R.id.account_login_logout))
        val stateRow = activity.findViewById<View>(R.id.account_login_state)
        assertTrue(
            "状态卡应展示掩码邮箱",
            collectTexts(stateRow).any { it == "u***@example.com" },
        )

        click(activity, R.id.account_login_logout)

        assertFalse(AccountSession.isLoggedIn(context))
        assertNotNull("退出后回到登录表单", activity.findViewById<View>(R.id.account_login_email))
        assertEquals("已退出登录（只清除本机登录态，不影响账本数据）", status(activity))
    }

    @Test
    fun registerSuccessPrefillsEmailAndShowsHint() {
        val activity = launch().get()

        activity.applyRegisterSuccess("new@example.com")

        assertEquals(
            "new@example.com",
            activity.findViewById<EditText>(R.id.account_login_email).text.toString(),
        )
        assertEquals("注册成功，请登录", status(activity))
    }

    @Test
    fun loggedInStateRefreshesEmailFromBackendUsersMe() {
        AccountSession.save(context, "tok-1", "local@example.com", 3_600)
        api.meResult = MeResult.Ok("user-1", "server@example.com", "active")
        val activity = launch().get()

        assertEquals("登录态校验必须带本机 Token 请求 /users/me", listOf("tok-1"), api.meCalls)
        val texts = collectTexts(activity.findViewById(R.id.account_login_state))
        assertTrue("应以服务端邮箱刷新展示：$texts", texts.any { it == "s***@example.com" })
    }

    @Test
    fun loggedInStateKeepsLocalEmailWhenBackendCheckFails() {
        AccountSession.save(context, "tok-1", "local@example.com", 3_600)
        api.meResult = MeResult.Failure("unavailable", "网络错误")
        val activity = launch().get()

        assertEquals(listOf("tok-1"), api.meCalls)
        val texts = collectTexts(activity.findViewById(R.id.account_login_state))
        assertTrue("校验失败（离线等）时保留本地掩码邮箱：$texts", texts.any { it == "l***@example.com" })
    }

    @Test
    fun resumeKeepsTypedInputWhileStillLoggedOut() {
        val controller = launch()
        val activity = controller.get()
        activity.findViewById<EditText>(R.id.account_login_email).setText("keep@example.com")
        activity.findViewById<EditText>(R.id.account_login_password).setText("password-123")

        controller.pause().resume()

        assertEquals(
            "keep@example.com",
            activity.findViewById<EditText>(R.id.account_login_email).text.toString(),
        )
        assertEquals(
            "password-123",
            activity.findViewById<EditText>(R.id.account_login_password).text.toString(),
        )
    }

    private fun collectTexts(root: View): List<String> {
        val out = mutableListOf<String>()
        fun walk(view: View) {
            if (view is TextView) out.add(view.text.toString())
            if (view is android.view.ViewGroup) {
                for (index in 0 until view.childCount) walk(view.getChildAt(index))
            }
        }
        walk(root)
        return out
    }
}

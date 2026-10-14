package com.bookkeeper.app.account

import android.content.Context
import com.bookkeeper.app.core.account.AccountSession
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

/**
 * 登录态本机存储：保存 / 过期 / 退出 / 掩码。
 * 只落本机 SharedPreferences，不涉及账本、不上传（D3/D4）。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AccountSessionTest {

    private val context: Context get() = RuntimeEnvironment.getApplication()
    private var now = 1_000_000L

    @Before
    fun setUp() {
        now = 1_000_000L
        AccountSession.clear(context)
        AccountSession.nowMillisProvider = { now }
    }

    @After
    fun tearDown() {
        AccountSession.clear(context)
        AccountSession.nowMillisProvider = null
    }

    @Test
    fun saveStoresTokenAndMaskedEmail() {
        AccountSession.save(context, "tok-1", " User@Example.com ", 3_600)

        assertTrue(AccountSession.isLoggedIn(context))
        assertEquals("tok-1", AccountSession.token(context))
        assertEquals("user@example.com", AccountSession.email(context))
        assertEquals("u***@example.com", AccountSession.maskedEmail(context))
        assertEquals(now + 3_600_000L, AccountSession.expiresAtMillis(context))
    }

    @Test
    fun expiredSessionIsNotLoggedInButKeepsToken() {
        AccountSession.save(context, "tok-1", "user@example.com", 60)
        now += 61_000L

        assertFalse(AccountSession.isLoggedIn(context))
        assertNull(AccountSession.maskedEmail(context))
        // 令牌本身不自动删除（仅判定为过期）。
        assertEquals("tok-1", AccountSession.token(context))
    }

    @Test
    fun zeroExpiryIsNotLoggedIn() {
        AccountSession.save(context, "tok-1", "user@example.com", 0)
        assertFalse(AccountSession.isLoggedIn(context))
    }

    @Test
    fun clearRemovesEverything() {
        AccountSession.save(context, "tok-1", "user@example.com", 3_600)
        AccountSession.clear(context)

        assertFalse(AccountSession.isLoggedIn(context))
        assertNull(AccountSession.token(context))
        assertNull(AccountSession.email(context))
        assertNull(AccountSession.maskedEmail(context))
        assertEquals(0L, AccountSession.expiresAtMillis(context))
    }

    @Test
    fun loggedOutByDefault() {
        assertFalse(AccountSession.isLoggedIn(context))
        assertNull(AccountSession.maskedEmail(context))
        assertEquals(0L, AccountSession.expiresAtMillis(context))
    }
}

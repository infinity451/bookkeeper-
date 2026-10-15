package com.bookkeeper.app.account

import com.bookkeeper.app.BuildConfig
import com.bookkeeper.app.core.account.HttpAccountApi
import com.bookkeeper.app.ui.AccountDependencies
import com.bookkeeper.app.ui.AiEntryDependencies
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 地址配置分离（本次部署约束）：
 * - 账号登录 / 注册 / 用户信息 → `-PbackendBaseUrl=`（`BuildConfig.BACKEND_BASE_URL`，端口 8001）；
 * - AI Gateway（Web 侧 `/api/ai`、`/api/gateway` 通道）→ `-PgatewayBaseUrl=`（`GATEWAY_BASE_URL`，端口 8000，行为不变）；
 * - 两条通道各自独立，互不覆盖。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BackendBaseUrlConfigTest {

    @After
    fun tearDown() {
        AccountDependencies.apiOverride = null
    }

    @Test
    fun accountApiIsBuiltOnBackendBaseUrl() {
        val api = AccountDependencies.api()
        assertTrue("默认应为真实 HTTP 实现：$api", api is HttpAccountApi)
        assertEquals(
            "账号请求必须走 Backend Base URL（-PbackendBaseUrl=）",
            BuildConfig.BACKEND_BASE_URL,
            (api as HttpAccountApi).baseUrl,
        )
    }

    @Test
    fun gatewayChannelKeepsItsOwnBaseUrl() {
        // 两条通道分别绑定各自的构建配置，互不影响。
        assertEquals(BuildConfig.GATEWAY_BASE_URL, AiEntryDependencies.DEFAULT_BASE_URL)
        assertEquals(BuildConfig.BACKEND_BASE_URL, AccountDependencies.DEFAULT_BASE_URL)
    }

    @Test
    fun testOverrideStillWins() {
        val fake = FakeAccountApi()
        AccountDependencies.apiOverride = fake
        assertTrue(AccountDependencies.api() === fake)
    }
}

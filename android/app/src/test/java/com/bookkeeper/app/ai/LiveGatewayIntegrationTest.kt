package com.bookkeeper.app.ai

import com.bookkeeper.app.core.ai.GatewayConfig
import com.bookkeeper.app.core.ai.GatewayResult
import com.bookkeeper.app.core.ai.HttpGatewayClient
import com.bookkeeper.app.core.model.TxType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 可选的“真实网关端到端”验证（默认跳过）。
 *
 * 运行方式（需先启动服务器并设置 GATEWAY_TOKEN）：
 * `./gradlew :app:testDebugUnitTest --tests "*LiveGatewayIntegrationTest" \
 *    -Dgateway.live=true -Dgateway.baseUrl=http://127.0.0.1:8012 -Dgateway.token=<token>`
 *
 * 该用例真实调用「App 客户端 → 本机服务器 → DeepSeek」，验证固定 Token 与三态链路；
 * 不发送任何账本内容。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LiveGatewayIntegrationTest {

    private fun client(): HttpGatewayClient = HttpGatewayClient(
        GatewayConfig(
            baseUrl = System.getProperty("gateway.baseUrl").orEmpty(),
            token = System.getProperty("gateway.token").orEmpty(),
            readTimeoutMs = 30_000,
        )
    )

    @Test
    fun liveGatewayReturnsSuggestionsForExpenseText() {
        Assume.assumeTrue(System.getProperty("gateway.live") == "true")
        val result = client().suggest("学校门口便利店买水 3.5 元", TxType.EXPENSE)
        assertTrue("真实网关调用失败: $result", result is GatewayResult.Ok)
        assertTrue((result as GatewayResult.Ok).suggestions.size <= 3)
    }

    @Test
    fun liveGatewayRejectsWrongToken() {
        Assume.assumeTrue(System.getProperty("gateway.live") == "true")
        val wrong = HttpGatewayClient(
            GatewayConfig(System.getProperty("gateway.baseUrl").orEmpty(), "wrong-token", readTimeoutMs = 30_000)
        )
        val result = wrong.suggest("午饭 30 元", TxType.EXPENSE)
        assertEquals("unauthorized", (result as GatewayResult.Failure).code)
    }
}

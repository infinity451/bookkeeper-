package com.bookkeeper.app.ui

import com.bookkeeper.app.BuildConfig
import com.bookkeeper.app.core.ai.Gateway
import com.bookkeeper.app.core.ai.GatewayConfig
import com.bookkeeper.app.core.ai.HttpGatewayClient

/**
 * AI 入口依赖：App 内置固定 Gateway Token（Q1 裁决方案 A）。
 *
 * - Token/BaseUrl 固定内置；DeepSeek key 只在服务器，App 不持有。
 * - `gatewayOverride` 仅供测试注入（生产为 null）。
 * - 真机/内测时 BaseUrl 需指向已部署的现有服务器（当前默认本机开发地址）。
 */
object AiEntryDependencies {

    /**
     * 正式测试（内测）服务器地址与 Gateway Token：由构建参数注入
     * （`-PgatewayBaseUrl=... -PgatewayToken=...` → BuildConfig），源码内不硬编码正式地址。
     * 未注入时为本机开发默认值（仅开发/自动化测试使用）。
     */
    val DEFAULT_BASE_URL: String = BuildConfig.GATEWAY_BASE_URL
    val DEFAULT_GATEWAY_TOKEN: String = BuildConfig.GATEWAY_TOKEN

    @Volatile
    var gatewayOverride: Gateway? = null

    /** 测试注入：把异步执行改为同步执行（生产为 null，走真实后台线程）。 */
    @Volatile
    var asyncRunnerOverride: ((Runnable) -> Unit)? = null

    fun gateway(): Gateway =
        gatewayOverride ?: HttpGatewayClient(GatewayConfig(DEFAULT_BASE_URL, DEFAULT_GATEWAY_TOKEN))
}

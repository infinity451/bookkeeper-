package com.bookkeeper.app.ui

import com.bookkeeper.app.BuildConfig
import com.bookkeeper.app.core.account.AccountApi
import com.bookkeeper.app.core.account.HttpAccountApi

/**
 * 账号接口依赖（Phase 4）。
 *
 * - 与 AI 网关同源（D2/D5：同一台 server，统一 `/api/v1/` 前缀），
 *   地址沿用构建参数 `-PgatewayBaseUrl=` 注入的 `GATEWAY_BASE_URL`，不新增构建参数；
 * - [apiOverride] / [asyncRunnerOverride] 仅供测试注入（生产为 null，走真实后台线程与真实网络）。
 */
object AccountDependencies {

    @Volatile
    var apiOverride: AccountApi? = null

    /** 测试注入：把异步执行改为同步执行（生产为 null，走真实后台线程）。 */
    @Volatile
    var asyncRunnerOverride: ((Runnable) -> Unit)? = null

    fun api(): AccountApi = apiOverride ?: HttpAccountApi(BuildConfig.GATEWAY_BASE_URL)
}

package com.bookkeeper.app.ui

import com.bookkeeper.app.BuildConfig
import com.bookkeeper.app.core.account.AccountApi
import com.bookkeeper.app.core.account.HttpAccountApi

/**
 * 账号接口依赖（Phase 4）。
 *
 * - 使用**独立的后端地址配置**：构建参数 `-PbackendBaseUrl=` → `BuildConfig.BACKEND_BASE_URL`
 *   （Bookkeeper Backend API，端口 8001，统一 `/api/v1/` 前缀）；
 * - 与 AI Gateway 的 `-PgatewayBaseUrl=`（端口 8000）**互不影响**，两条通道各自独立配置；
 * - 默认值 `http://10.0.2.2:8001`：Android 模拟器经 10.0.2.2 访问 Windows 主机
 *   （`127.0.0.1` 只指向模拟器自身，不能用来访问宿主机）；
 * - [apiOverride] / [asyncRunnerOverride] 仅供测试注入（生产为 null，走真实后台线程与真实网络）。
 */
object AccountDependencies {

    /** 后端 API Base URL（构建期注入；默认值见 `app/build.gradle.kts`）。 */
    val DEFAULT_BASE_URL: String = BuildConfig.BACKEND_BASE_URL

    @Volatile
    var apiOverride: AccountApi? = null

    /** 测试注入：把异步执行改为同步执行（生产为 null，走真实后台线程）。 */
    @Volatile
    var asyncRunnerOverride: ((Runnable) -> Unit)? = null

    fun api(): AccountApi = apiOverride ?: HttpAccountApi(DEFAULT_BASE_URL)
}

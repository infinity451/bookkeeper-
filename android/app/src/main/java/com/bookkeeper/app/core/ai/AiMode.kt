package com.bookkeeper.app.core.ai

import com.bookkeeper.app.BuildConfig

/**
 * AI 接入模式（Stage 6.8 临时测试通道）。
 *
 * - [GATEWAY]（模式 A，正式方案，**必须长期保留**）：Android → Bookkeeper Gateway → DeepSeek；
 * - [USER_KEY]（模式 B，临时测试）：Android → 用户自己的 DeepSeek API Key → DeepSeek。
 *
 * 模式在**构建期**由 `-PaiMode=` 决定（写入 `BuildConfig.AI_MODE`），不做用户可见的模式切换 UI。
 * 两条路径的实现**并存**：模式 A 的 Gateway 服务端、客户端、API、Token 方案与测试全部保留，
 * 切回只需改构建参数，无需改代码。
 */
enum class AiMode(val wire: String) {
    GATEWAY("gateway"),
    USER_KEY("user_key"),
    ;

    companion object {
        const val DEFAULT_WIRE: String = "gateway"

        fun fromWire(value: String?): AiMode =
            entries.firstOrNull { it.wire == value } ?: GATEWAY

        /** 当前构建固定的模式（来自 BuildConfig）。 */
        fun buildDefault(): AiMode = fromWire(BuildConfig.AI_MODE)
    }
}

package com.bookkeeper.app.ui

import android.content.Context
import com.bookkeeper.app.core.ai.AiMode
import com.bookkeeper.app.core.ai.GatewayConfig
import com.bookkeeper.app.core.ai.HttpGatewayClient
import com.bookkeeper.app.core.ai.UserKeyStore
import com.bookkeeper.app.core.ai.DirectDeepSeekClient
import com.bookkeeper.app.core.ask.GatewayIntentClient
import com.bookkeeper.app.core.ask.IntentClient
import com.bookkeeper.app.core.budget.GatewayAdviceClient
import com.bookkeeper.app.core.budget.AdviceClient
import com.bookkeeper.app.core.category.CategorySeed
import com.bookkeeper.app.core.model.TxType

/**
 * AI 通道装配（Stage 6.8）：在**同一份代码**里同时保留两条路径，按构建期模式选择。
 *
 * | 能力 | 模式 A（gateway，正式方案，保留） | 模式 B（user_key，临时测试） |
 * |---|---|---|
 * | AI 记账理解 | `HttpGatewayClient` → 本服务 → DeepSeek | `DirectDeepSeekClient` → DeepSeek |
 * | 预算建议 | `GatewayAdviceClient(HttpGatewayClient)` | `DirectDeepSeekClient` |
 * | 查账意图 | `GatewayIntentClient(HttpGatewayClient)` | `DirectDeepSeekClient` |
 *
 * 测试注入点（`gatewayOverride` / `budgetAdviceClientOverride` / `askIntentClientOverride`）优先级最高，
 * 因此**既有测试与既有路径完全不受影响**。
 */
object AiProviders {

    fun mode(): AiMode = AiEntryDependencies.mode()

    fun isUserKeyMode(): Boolean = mode() == AiMode.USER_KEY

    /**
     * 当前是否**真的**会走"用户自带 Key 直连"：模式为 B **且**没有测试注入的网关替代实现。
     * 用于"首次使用 AI 需先配置 Key"的提示判定。
     */
    fun usesUserKeyDirectly(): Boolean =
        AiEntryDependencies.gatewayOverride == null && isUserKeyMode()

    fun gateway(context: Context) = AiEntryDependencies.gateway(context)

    fun adviceClient(context: Context): AdviceClient =
        LedgerUiDependencies.budgetAdviceClientOverride ?: when (mode()) {
            AiMode.GATEWAY -> GatewayAdviceClient(HttpGatewayClient(gatewayConfig()))
            AiMode.USER_KEY -> directClient(context)
        }

    fun intentClient(context: Context): IntentClient =
        LedgerUiDependencies.askIntentClientOverride ?: when (mode()) {
            AiMode.GATEWAY -> GatewayIntentClient(HttpGatewayClient(gatewayConfig()))
            AiMode.USER_KEY -> directClient(context)
        }

    /**
     * 模式 B 的 vocabulary 对齐清单：与服务端 `gateway.build_category_scope` 一致，
     * 从**冻结 seed**按 sort_order 生成"一级·二级"清单（不读数据库、不含用户数据）。
     */
    fun categoryScope(kind: TxType): String =
        CategorySeed.TOPS.filter { it.kind.wire == kind.wire }
            .flatMap { top -> top.leaves.map { leaf -> "${top.name}·${leaf.name}" } }
            .joinToString("、")

    private fun gatewayConfig() = GatewayConfig(
        AiEntryDependencies.DEFAULT_BASE_URL,
        AiEntryDependencies.DEFAULT_GATEWAY_TOKEN,
    )

    private fun directClient(context: Context) = DirectDeepSeekClient(
        keyProvider = { UserKeyStore.load(context) },
        scopeProvider = ::categoryScope,
    )
}

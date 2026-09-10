package com.bookkeeper.app.core.budget

import com.bookkeeper.app.core.ai.GatewayAdviceResult
import com.bookkeeper.app.core.ai.HttpGatewayClient

/** 生产用预算建议通道：App → 现有 Gateway（固定 Token/限流/错误语义）→ DeepSeek。 */
class GatewayAdviceClient(private val client: HttpGatewayClient) : AdviceClient {

    override fun advise(summaryText: String): AdviceOutcome = when (val result = client.budgetAdvice(summaryText)) {
        is GatewayAdviceResult.Ok -> AdviceOutcome.Ok(result.advice)
        is GatewayAdviceResult.Failure -> if (result.code == "bad_response") {
            // 网关/模型没有给出可用建议文本 → 与 Web 口径一致，由服务层统一文案，不降级编建议。
            AdviceOutcome.BadResponse
        } else {
            AdviceOutcome.Failure(result.code, result.message)
        }
    }
}

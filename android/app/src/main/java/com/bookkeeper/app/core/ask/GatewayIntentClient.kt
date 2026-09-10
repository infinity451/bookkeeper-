package com.bookkeeper.app.core.ask

import com.bookkeeper.app.core.ai.GatewayIntentResult
import com.bookkeeper.app.core.ai.HttpGatewayClient

/** 生产用查账意图通道：App → 现有 Gateway（固定 Token/限流/错误语义）→ DeepSeek。 */
class GatewayIntentClient(private val client: HttpGatewayClient) : IntentClient {

    override fun intent(text: String): IntentOutcome = when (val result = client.askIntent(text)) {
        is GatewayIntentResult.Ok -> IntentOutcome.Ok(
            AskIntent.fromWire(result.intent),
            AskTimeType.fromWire(result.timeType),
        )
        is GatewayIntentResult.Failure -> if (result.code == "bad_response") {
            IntentOutcome.BadResponse
        } else {
            IntentOutcome.Failure(result.code, result.message)
        }
    }
}

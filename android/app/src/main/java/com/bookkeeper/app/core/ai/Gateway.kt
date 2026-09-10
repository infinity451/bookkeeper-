package com.bookkeeper.app.core.ai

import com.bookkeeper.app.core.model.TxType

/** AI Gateway 客户端抽象（便于测试注入；生产实现见 HttpGatewayClient）。 */
interface Gateway {
    fun suggest(text: String, kind: TxType): GatewayResult
}

/** 网关调用结果：只含"理解结果"，永不含金额/日期。 */
sealed class GatewayResult {
    data class Ok(
        val direction: String,
        val merchant: String?,
        val scene: String?,
        val suggestions: List<String>,
    ) : GatewayResult()

    /** code ∈ unauthorized / rate_limited / timeout / unavailable / gateway_unconfigured /
     *  llm_unconfigured / bad_response；UI 据此给出可读提示并允许转手动。 */
    data class Failure(val code: String, val message: String) : GatewayResult()
}

/** 预算建议网关结果（只含建议文本；错误码与 Stage 3-5 语义一致）。 */
sealed class GatewayAdviceResult {
    data class Ok(val advice: String) : GatewayAdviceResult()
    data class Failure(val code: String, val message: String) : GatewayAdviceResult()
}

/** 查账意图网关结果（Stage 6.6）：**只含两个枚举字段**（模型越界/缺失 → null，由本地澄清）。 */
sealed class GatewayIntentResult {
    data class Ok(val intent: String?, val timeType: String?) : GatewayIntentResult()
    data class Failure(val code: String, val message: String) : GatewayIntentResult()
}

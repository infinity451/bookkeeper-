package com.bookkeeper.app.core.ai

import com.bookkeeper.app.core.model.TxType
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL

/** 网关连接配置：baseUrl + App 内置固定 Gateway Token（Q1 裁决方案 A）。 */
data class GatewayConfig(
    val baseUrl: String,
    val token: String,
    val connectTimeoutMs: Int = 5_000,
    val readTimeoutMs: Int = 20_000,
)

/**
 * `HttpURLConnection` 实现的 Gateway 客户端（零新增依赖）。
 *
 * 只发送 `{text, kind}` 与 `X-Gateway-Token` 头；**不发送任何账本内容**；
 * 只解析 `direction/merchant/scene/suggestions`（金额/日期字段一律忽略）。
 */
class HttpGatewayClient(private val config: GatewayConfig) : Gateway {

    override fun suggest(text: String, kind: TxType): GatewayResult {
        val connection = try {
            (URL(config.baseUrl.trimEnd('/') + SUGGEST_PATH).openConnection() as HttpURLConnection)
        } catch (error: IOException) {
            return GatewayResult.Failure("unavailable", error.message ?: "网络错误")
        }
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = config.connectTimeoutMs
            connection.readTimeout = config.readTimeoutMs
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            connection.setRequestProperty("X-Gateway-Token", config.token)
            val body = JSONObject().put("text", text).put("kind", kind.wire).toString()
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }

            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()

            if (status == HttpURLConnection.HTTP_UNAUTHORIZED) {
                return GatewayResult.Failure("unauthorized", "Gateway Token 无效")
            }
            if (status == 429) {
                return GatewayResult.Failure("rate_limited", "请求过于频繁，请稍后再试")
            }
            if (status !in 200..299) {
                val errorCode = runCatching { JSONObject(raw).optString("error_code") }.getOrDefault("")
                return when (errorCode) {
                    "gateway_unconfigured" ->
                        GatewayResult.Failure("gateway_unconfigured", "服务器未配置网关凭证")
                    "llm_unconfigured" ->
                        GatewayResult.Failure("llm_unconfigured", "服务器未配置 AI")
                    "timeout" -> GatewayResult.Failure("timeout", "AI 响应超时")
                    "bad_response" -> GatewayResult.Failure("bad_response", "AI 返回无法解析")
                    else -> GatewayResult.Failure("unavailable", "网关不可用（HTTP $status）")
                }
            }

            val json = runCatching { JSONObject(raw) }.getOrElse {
                return GatewayResult.Failure("bad_response", "网关返回不是 JSON")
            }
            if (!json.optBoolean("ok", false)) {
                return GatewayResult.Failure(
                    json.optString("error_code", "bad_response"),
                    json.optString("error", "网关返回错误"),
                )
            }
            val suggestions = json.optJSONArray("suggestions")?.let { array ->
                (0 until array.length()).mapNotNull { index -> array.optString(index, null) }
            }.orEmpty()
            return GatewayResult.Ok(
                direction = json.optString("direction", "unknown"),
                merchant = if (json.isNull("merchant")) null else json.optString("merchant"),
                scene = if (json.isNull("scene")) null else json.optString("scene"),
                suggestions = suggestions,
            )
        } catch (error: SocketTimeoutException) {
            return GatewayResult.Failure("timeout", "AI 响应超时")
        } catch (error: IOException) {
            return GatewayResult.Failure("unavailable", error.message ?: "网络错误")
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        const val SUGGEST_PATH = "/api/gateway/suggest"
        const val BUDGET_ADVICE_PATH = "/api/gateway/budget-advice"
    }

    /**
     * 预算调整建议（Stage 6.5）：只发送服务端构造的**聚合摘要文本**，不发送任何账本明细。
     * 错误码与 `suggest` 一致（unauthorized / rate_limited / timeout / unavailable /
     * gateway_unconfigured / llm_unconfigured / bad_response）。
     */
    fun budgetAdvice(summaryText: String): GatewayAdviceResult {
        val connection = try {
            (URL(config.baseUrl.trimEnd('/') + BUDGET_ADVICE_PATH).openConnection() as HttpURLConnection)
        } catch (error: IOException) {
            return GatewayAdviceResult.Failure("unavailable", error.message ?: "网络错误")
        }
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = config.connectTimeoutMs
            connection.readTimeout = config.readTimeoutMs
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            connection.setRequestProperty("X-Gateway-Token", config.token)
            val body = JSONObject().put("summary_text", summaryText).toString()
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }

            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (status == HttpURLConnection.HTTP_UNAUTHORIZED) {
                return GatewayAdviceResult.Failure("unauthorized", "Gateway Token 无效")
            }
            if (status == 429) {
                return GatewayAdviceResult.Failure("rate_limited", "请求过于频繁，请稍后再试")
            }
            if (status !in 200..299) {
                val errorCode = runCatching { JSONObject(raw).optString("error_code") }.getOrDefault("")
                return when (errorCode) {
                    "gateway_unconfigured" ->
                        GatewayAdviceResult.Failure("gateway_unconfigured", "服务器未配置网关凭证")
                    "llm_unconfigured" -> GatewayAdviceResult.Failure("llm_unconfigured", "服务器未配置 AI")
                    "timeout" -> GatewayAdviceResult.Failure("timeout", "AI 响应超时")
                    "bad_response" -> GatewayAdviceResult.Failure("bad_response", "AI 返回无法解析")
                    else -> GatewayAdviceResult.Failure("unavailable", "网关不可用（HTTP $status）")
                }
            }
            val json = runCatching { JSONObject(raw) }.getOrElse {
                return GatewayAdviceResult.Failure("bad_response", "网关返回不是 JSON")
            }
            if (!json.optBoolean("ok", false)) {
                return GatewayAdviceResult.Failure(
                    json.optString("error_code", "bad_response"),
                    json.optString("error", "网关返回错误"),
                )
            }
            val advice = if (json.isNull("advice")) null else json.optString("advice")
            if (advice.isNullOrBlank()) {
                return GatewayAdviceResult.Failure("bad_response", "网关返回无法解析建议")
            }
            return GatewayAdviceResult.Ok(advice)
        } catch (error: SocketTimeoutException) {
            return GatewayAdviceResult.Failure("timeout", "AI 响应超时")
        } catch (error: IOException) {
            return GatewayAdviceResult.Failure("unavailable", error.message ?: "网络错误")
        } finally {
            connection.disconnect()
        }
    }
}

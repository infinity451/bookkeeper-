package com.bookkeeper.app.core.ai

import com.bookkeeper.app.core.ask.AskIntent
import com.bookkeeper.app.core.ask.AskTimeType
import com.bookkeeper.app.core.ask.IntentClient
import com.bookkeeper.app.core.ask.IntentOutcome
import com.bookkeeper.app.core.budget.AdviceClient
import com.bookkeeper.app.core.budget.AdviceOutcome
import com.bookkeeper.app.core.model.TxType
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL

/**
 * 模式 B（临时测试）：**App 直连 DeepSeek**，用用户自己的 API Key，不经过 Bookkeeper Gateway。
 *
 * - 只发送**用户当前输入的那句话/服务端构造的聚合摘要**，不发送任何账本内容；
 * - Key 只从本机 [UserKeyStore] 读取（由 [keyProvider] 注入），**不进请求体、不写日志、不进导出**；
 * - 仍复用同一套业务边界：LLM 只给"理解结果"，金额/日期/类目/预算数字一律由本地确定性逻辑产生；
 * - 提示词与错误码语义对齐服务端冻结实现（见 [DeepSeekPrompts] 与 [LlmCall]）。
 *
 * 该类**不替代**模式 A：`HttpGatewayClient` / `GatewayAdviceClient` / `GatewayIntentClient` 原样保留，
 * 由构建参数决定用哪一个（见 `ui/AiProviders`）。
 */
class DirectDeepSeekClient(
    private val keyProvider: () -> String?,
    private val scopeProvider: (TxType) -> String = { "" },
    private val baseUrl: String = DEFAULT_BASE_URL,
    private val model: String = DEFAULT_MODEL,
    private val connectTimeoutMs: Int = 5_000,
    private val readTimeoutMs: Int = 20_000,
) : Gateway, AdviceClient, IntentClient {

    // ---------------- 模式 A 的同一接口：AI 记账理解 ----------------

    override fun suggest(text: String, kind: TxType): GatewayResult =
        when (val call = call(DeepSeekPrompts.suggestSystem(scopeProvider(kind)), text)) {
            is LlmCall.Failure -> GatewayResult.Failure(call.code, call.message)
            is LlmCall.Ok -> {
                val json = call.json
                val suggestions = json.optJSONArray("suggestions")?.let { array ->
                    (0 until array.length()).mapNotNull { index ->
                        (array.opt(index) as? String)?.takeIf { it.isNotBlank() }
                    }
                }.orEmpty().take(MAX_SUGGESTIONS)
                val direction = (json.opt("direction") as? String)?.takeIf { it in DIRECTIONS }
                    ?: "unknown"
                GatewayResult.Ok(
                    direction = direction,
                    merchant = (json.opt("merchant") as? String)?.takeIf { it.isNotBlank() },
                    scene = (json.opt("scene") as? String)?.takeIf { it.isNotBlank() },
                    suggestions = suggestions,
                )
            }
        }

    // ---------------- 预算调整建议 ----------------

    override fun advise(summaryText: String): AdviceOutcome =
        when (val call = call(DeepSeekPrompts.BUDGET_ADVICE_SYSTEM, summaryText)) {
            is LlmCall.Failure -> AdviceOutcome.Failure(call.code, call.message)
            is LlmCall.Ok -> {
                // 只接受字符串（与服务端 gateway 的 isinstance(str) 过滤一致，不做类型强转）。
                val advice = call.json.opt("advice") as? String
                if (advice.isNullOrBlank()) AdviceOutcome.BadResponse else AdviceOutcome.Ok(advice.trim())
            }
        }

    // ---------------- 查账意图 ----------------

    override fun intent(text: String): IntentOutcome =
        when (val call = call(DeepSeekPrompts.ASK_INTENT_SYSTEM, text)) {
            is LlmCall.Failure -> IntentOutcome.Failure(call.code, call.message)
            is LlmCall.Ok -> IntentOutcome.Ok(
                intent = AskIntent.fromWire(call.json.opt("intent") as? String),
                timeType = AskTimeType.fromWire(call.json.opt("time_type") as? String),
            )
        }

    // ---------------- HTTP ----------------

    private sealed class LlmCall {
        data class Ok(val json: JSONObject) : LlmCall()
        data class Failure(val code: String, val message: String) : LlmCall()
    }

    private fun call(system: String, user: String): LlmCall {
        val key = keyProvider()?.trim()
        if (key.isNullOrEmpty()) {
            return LlmCall.Failure("unconfigured", "未配置 DeepSeek API Key，请在「数据」页填写")
        }
        val connection = try {
            (URL(baseUrl.trimEnd('/') + CHAT_PATH).openConnection() as HttpURLConnection)
        } catch (error: IOException) {
            return LlmCall.Failure("unavailable", error.message ?: "网络错误")
        }
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = connectTimeoutMs
            connection.readTimeout = readTimeoutMs
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            // Key 只放在请求头（Authorization），绝不进请求体、绝不打印。
            connection.setRequestProperty("Authorization", "Bearer $key")
            val body = JSONObject().apply {
                put("model", model)
                put(
                    "messages",
                    org.json.JSONArray().apply {
                        put(JSONObject().put("role", "system").put("content", system))
                        put(JSONObject().put("role", "user").put("content", user))
                    },
                )
                put("temperature", 0)
                put("response_format", JSONObject().put("type", "json_object"))
            }.toString()
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }

            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            when {
                status == HttpURLConnection.HTTP_UNAUTHORIZED || status == HttpURLConnection.HTTP_FORBIDDEN ->
                    return LlmCall.Failure("unauthorized", "DeepSeek API Key 无效或无权访问")
                status == 402 -> return LlmCall.Failure("unavailable", "DeepSeek 账户余额不足")
                status == 429 -> return LlmCall.Failure("rate_limited", "请求过于频繁，请稍后再试")
                status !in 200..299 -> return LlmCall.Failure("unavailable", "DeepSeek 不可用（HTTP $status）")
            }
            val content = runCatching {
                JSONObject(raw).optJSONArray("choices")?.optJSONObject(0)
                    ?.optJSONObject("message")?.optString("content")
            }.getOrNull()
            if (content.isNullOrBlank()) {
                return LlmCall.Failure("bad_response", "DeepSeek 返回无法解析")
            }
            val json = runCatching { JSONObject(content) }.getOrElse {
                return LlmCall.Failure("bad_response", "DeepSeek 返回不是 JSON")
            }
            return LlmCall.Ok(json)
        } catch (error: SocketTimeoutException) {
            return LlmCall.Failure("timeout", "AI 响应超时")
        } catch (error: IOException) {
            return LlmCall.Failure("unavailable", error.message ?: "网络错误")
        } catch (error: org.json.JSONException) {
            return LlmCall.Failure("bad_response", "DeepSeek 返回无法解析")
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        const val DEFAULT_BASE_URL = "https://api.deepseek.com"
        const val DEFAULT_MODEL = "deepseek-chat"
        const val CHAT_PATH = "/chat/completions"
        private const val MAX_SUGGESTIONS = 3
        private val DIRECTIONS = setOf("expense", "income", "unknown")
    }
}

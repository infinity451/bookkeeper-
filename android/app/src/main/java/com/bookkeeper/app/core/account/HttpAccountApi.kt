package com.bookkeeper.app.core.account

import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL

/**
 * `/api/v1/auth` 的 `HttpURLConnection` 实现（零新增依赖，与 AI 网关客户端同风格）。
 *
 * 边界（D3 / D5）：
 * - 只发送 `{email, password}`，不携带任何账本字段；
 * - 不使用 `X-Gateway-Token`（账号接口用 Bearer Token，网关令牌只属于 AI 转发通道）；
 * - 失败映射为稳定错误码：`email_taken` / `invalid_credentials` / `invalid_input` /
 *   `timeout` / `unavailable` / `bad_response`。
 */
class HttpAccountApi(
    private val baseUrl: String,
    private val connectTimeoutMs: Int = 5_000,
    private val readTimeoutMs: Int = 15_000,
) : AccountApi {

    override fun register(email: String, password: String): RegisterResult =
        when (
            val outcome = post(REGISTER_PATH, AccountValidation.normalizeEmail(email), password)
        ) {
            is HttpOutcome.Success -> RegisterResult.Ok(AccountValidation.normalizeEmail(email))
            is HttpOutcome.Failure -> RegisterResult.Failure(outcome.code, outcome.message)
        }

    override fun login(email: String, password: String): LoginResult =
        when (val outcome = post(LOGIN_PATH, AccountValidation.normalizeEmail(email), password)) {
            is HttpOutcome.Success -> {
                val token = outcome.json.optString("access_token", "")
                if (token.isBlank()) {
                    LoginResult.Failure("bad_response", "服务器未返回登录令牌")
                } else {
                    LoginResult.Ok(
                        token = token,
                        email = AccountValidation.normalizeEmail(email),
                        expiresInSeconds = outcome.json.optInt("expires_in", 0),
                    )
                }
            }
            is HttpOutcome.Failure -> LoginResult.Failure(outcome.code, outcome.message)
        }

    private sealed class HttpOutcome {
        data class Success(val json: JSONObject) : HttpOutcome()
        data class Failure(val code: String, val message: String) : HttpOutcome()
    }

    private fun post(path: String, email: String, password: String): HttpOutcome {
        val connection = try {
            (URL(baseUrl.trimEnd('/') + path).openConnection() as HttpURLConnection)
        } catch (error: IOException) {
            return HttpOutcome.Failure("unavailable", error.message ?: "网络错误")
        }
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = connectTimeoutMs
            connection.readTimeout = readTimeoutMs
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            val body = JSONObject().put("email", email).put("password", password).toString()
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }

            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (status !in 200..299) {
                return failureFor(status, raw)
            }
            val json = runCatching { JSONObject(raw) }.getOrElse {
                return HttpOutcome.Failure("bad_response", "服务器返回不是 JSON")
            }
            return HttpOutcome.Success(json)
        } catch (error: SocketTimeoutException) {
            return HttpOutcome.Failure("timeout", "请求超时，请稍后再试")
        } catch (error: IOException) {
            return HttpOutcome.Failure("unavailable", error.message ?: "网络错误")
        } finally {
            connection.disconnect()
        }
    }

    /** HTTP 错误 → 稳定错误码（与后端 `AuthError.code` / FastAPI detail 对齐）。 */
    private fun failureFor(status: Int, raw: String): HttpOutcome.Failure {
        val detail = runCatching { JSONObject(raw).optString("detail", "") }.getOrDefault("")
        return when {
            status == 409 || detail == "email_taken" ->
                HttpOutcome.Failure("email_taken", "该邮箱已注册")
            status == 401 || detail == "invalid_credentials" ->
                HttpOutcome.Failure("invalid_credentials", "邮箱或密码不正确")
            // 后端 Pydantic 校验失败返回 422（detail 为数组）；客户端已先做同口径校验。
            status == 422 || detail == "invalid_input" ->
                HttpOutcome.Failure("invalid_input", "邮箱格式或密码长度不符合要求")
            status == 404 ->
                HttpOutcome.Failure("unavailable", "服务器未提供账号接口（HTTP 404）")
            else ->
                HttpOutcome.Failure("unavailable", "服务器暂不可用（HTTP $status）")
        }
    }

    companion object {
        const val REGISTER_PATH = "/api/v1/auth/register"
        const val LOGIN_PATH = "/api/v1/auth/login"
    }
}

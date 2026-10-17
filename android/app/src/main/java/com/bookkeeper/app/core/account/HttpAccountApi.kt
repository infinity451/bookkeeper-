package com.bookkeeper.app.core.account

import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import javax.net.ssl.HttpsURLConnection

/**
 * Bookkeeper Backend API（`/api/v1/auth`、`/api/v1/users/me`）的 `HttpURLConnection` 实现
 * （零新增依赖，与 AI 网关客户端同风格）。
 *
 * 边界（D3 / D5）：
 * - 只发送 `{email, password}`，不携带任何账本字段；
 * - 不使用 `X-Gateway-Token`（账号接口用 Bearer Token，网关令牌只属于 AI 转发通道）；
 * - Base URL 来自 `-PbackendBaseUrl=`（端口 8001），与 `-PgatewayBaseUrl=`（端口 8000）相互独立；
 * - 失败映射为稳定错误码：`email_taken` / `invalid_credentials` / `invalid_input` /
 *   `invalid_token` / `timeout` / `unavailable` / `bad_response`。
 */
class HttpAccountApi(
    /** 后端 API Base URL（内部可见：供配置测试断言实际生效的地址）。 */
    internal val baseUrl: String,
    private val connectTimeoutMs: Int = 5_000,
    private val readTimeoutMs: Int = 15_000,
) : AccountApi {

    override fun register(email: String, password: String): RegisterResult =
        when (
            val outcome = post(
                REGISTER_PATH,
                AccountValidation.normalizeEmail(email),
                password,
                operation = "register",
            )
        ) {
            is HttpOutcome.Success -> RegisterResult.Ok(AccountValidation.normalizeEmail(email))
            is HttpOutcome.Failure -> RegisterResult.Failure(outcome.code, outcome.message)
        }

    override fun login(email: String, password: String): LoginResult =
        when (
            val outcome = post(
                LOGIN_PATH,
                AccountValidation.normalizeEmail(email),
                password,
                operation = "login",
            )
        ) {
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

    override fun me(token: String): MeResult =
        when (val outcome = get(ME_PATH, token, operation = "me")) {
            is HttpOutcome.Success -> MeResult.Ok(
                userId = outcome.json.optString("id", ""),
                email = outcome.json.optString("email", ""),
                status = outcome.json.optString("status", ""),
            )
            is HttpOutcome.Failure -> MeResult.Failure(outcome.code, outcome.message)
        }

    private sealed class HttpOutcome {
        data class Success(val json: JSONObject) : HttpOutcome()
        data class Failure(val code: String, val message: String) : HttpOutcome()
    }

    private fun post(
        path: String,
        email: String,
        password: String,
        operation: String,
    ): HttpOutcome {
        val targetUrl = baseUrl.trimEnd('/') + path
        NetworkDiagnostics.begin(operation, "POST", targetUrl)
        val connection = try {
            NetworkDiagnostics.stage("创建连接")
            (URL(targetUrl).openConnection() as HttpURLConnection)
        } catch (error: IOException) {
            NetworkDiagnostics.failure(error)
            return HttpOutcome.Failure("unavailable", error.message ?: "网络错误")
        }
        try {
            NetworkDiagnostics.stage("配置请求")
            connection.requestMethod = "POST"
            connection.connectTimeout = connectTimeoutMs
            connection.readTimeout = readTimeoutMs
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            val body = JSONObject().put("email", email).put("password", password).toString()
            NetworkDiagnostics.stage("写入请求体")
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }

            NetworkDiagnostics.stage("等待响应（TCP/TLS/HTTP）")
            val status = connection.responseCode
            NetworkDiagnostics.httpStatus(status)
            recordTlsInfo(connection)
            NetworkDiagnostics.stage("读取响应体")
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (status !in 200..299) {
                NetworkDiagnostics.finish("HTTP $status")
                return failureFor(status, raw)
            }
            val json = runCatching { JSONObject(raw) }.getOrElse {
                NetworkDiagnostics.finish("BAD_RESPONSE")
                return HttpOutcome.Failure("bad_response", "服务器返回不是 JSON")
            }
            NetworkDiagnostics.success()
            return HttpOutcome.Success(json)
        } catch (error: SocketTimeoutException) {
            NetworkDiagnostics.failure(error)
            return HttpOutcome.Failure("timeout", "请求超时，请稍后再试")
        } catch (error: IOException) {
            NetworkDiagnostics.failure(error)
            return HttpOutcome.Failure("unavailable", error.message ?: "网络错误")
        } finally {
            connection.disconnect()
        }
    }

    /** GET + Bearer Token（当前只用于 `/users/me`）。 */
    private fun get(path: String, token: String, operation: String): HttpOutcome {
        val targetUrl = baseUrl.trimEnd('/') + path
        NetworkDiagnostics.begin(operation, "GET", targetUrl)
        val connection = try {
            NetworkDiagnostics.stage("创建连接")
            (URL(targetUrl).openConnection() as HttpURLConnection)
        } catch (error: IOException) {
            NetworkDiagnostics.failure(error)
            return HttpOutcome.Failure("unavailable", error.message ?: "网络错误")
        }
        try {
            NetworkDiagnostics.stage("配置请求")
            connection.requestMethod = "GET"
            connection.connectTimeout = connectTimeoutMs
            connection.readTimeout = readTimeoutMs
            connection.setRequestProperty("Authorization", "Bearer $token")

            NetworkDiagnostics.stage("等待响应（TCP/TLS/HTTP）")
            val status = connection.responseCode
            NetworkDiagnostics.httpStatus(status)
            recordTlsInfo(connection)
            NetworkDiagnostics.stage("读取响应体")
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (status !in 200..299) {
                NetworkDiagnostics.finish("HTTP $status")
                return failureFor(
                    status, raw,
                    unauthorizedCode = "invalid_token",
                    unauthorizedMessage = "登录状态已失效，请重新登录",
                )
            }
            val json = runCatching { JSONObject(raw) }.getOrElse {
                NetworkDiagnostics.finish("BAD_RESPONSE")
                return HttpOutcome.Failure("bad_response", "服务器返回不是 JSON")
            }
            NetworkDiagnostics.success()
            return HttpOutcome.Success(json)
        } catch (error: SocketTimeoutException) {
            NetworkDiagnostics.failure(error)
            return HttpOutcome.Failure("timeout", "请求超时，请稍后再试")
        } catch (error: IOException) {
            NetworkDiagnostics.failure(error)
            return HttpOutcome.Failure("unavailable", error.message ?: "网络错误")
        } finally {
            connection.disconnect()
        }
    }

    private fun recordTlsInfo(connection: HttpURLConnection) {
        if (connection is HttpsURLConnection) {
            val cipherSuite = runCatching { connection.cipherSuite }.getOrNull()
            val peer = runCatching { connection.peerPrincipal?.name }.getOrNull()
            NetworkDiagnostics.tls(cipherSuite, peer)
        }
    }

    /** HTTP 错误 → 稳定错误码（与后端 `AuthError.code` / FastAPI detail 对齐）。 */
    private fun failureFor(
        status: Int,
        raw: String,
        unauthorizedCode: String = "invalid_credentials",
        unauthorizedMessage: String = "邮箱或密码不正确",
    ): HttpOutcome.Failure {
        val detail = runCatching { JSONObject(raw).optString("detail", "") }.getOrDefault("")
        return when {
            status == 409 || detail == "email_taken" ->
                HttpOutcome.Failure("email_taken", "该邮箱已注册")
            status == 401 || detail == "invalid_credentials" ->
                HttpOutcome.Failure(unauthorizedCode, unauthorizedMessage)
            // 后端 Pydantic 校验失败返回 422（detail 为数组）；客户端已先做同口径校验。
            status == 422 || detail == "invalid_input" ->
                HttpOutcome.Failure("invalid_input", "邮箱格式或密码长度不符合要求")
            // I-7：后端认证接口新增轻量限流（429 + Retry-After），给出可读提示。
            status == 429 || detail == "rate_limited" ->
                HttpOutcome.Failure("rate_limited", "尝试过于频繁，请稍后再试")
            status == 404 ->
                HttpOutcome.Failure("unavailable", "服务器未提供账号接口（HTTP 404）")
            else ->
                HttpOutcome.Failure("unavailable", "服务器暂不可用（HTTP $status）")
        }
    }

    companion object {
        const val REGISTER_PATH = "/api/v1/auth/register"
        const val LOGIN_PATH = "/api/v1/auth/login"
        const val ME_PATH = "/api/v1/users/me"
    }
}

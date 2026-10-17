package com.bookkeeper.app.account

import com.bookkeeper.app.core.account.HttpAccountApi
import com.bookkeeper.app.core.account.LoginResult
import com.bookkeeper.app.core.account.MeResult
import com.bookkeeper.app.core.account.NetworkDiagnostics
import com.bookkeeper.app.core.account.RegisterResult
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.BufferedInputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * 账号客户端行为测试：用本机 HTTP stub（java.net.ServerSocket，零依赖）验证
 * 请求只含 email/password、路径为 `/api/v1/auth`（D5）、不携带网关令牌，
 * 以及 409/401/422/404/坏 JSON/超时 的错误映射。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HttpAccountApiTest {

    @Test
    fun registerSendsOnlyEmailAndPasswordToV1Path() {
        val server = StubHttpServer(
            201,
            """{"id":"u-1","email":"user@example.com","created_at":"2026-10-15T00:00:00"}""",
        )
        val result = server.api().register("  User@Example.com ", "password-123")

        assertTrue(result is RegisterResult.Ok)
        // 结果里的邮箱为归一化（trim + 小写）后的值。
        assertEquals("user@example.com", (result as RegisterResult.Ok).email)
        assertEquals("/api/v1/auth/register", server.lastPath)
        assertEquals("POST", server.lastMethod)
        assertEquals(JSONObject(server.lastBody!!).keys().asSequence().toSet(), setOf("email", "password"))
        // 请求体里的邮箱与后端同口径归一化（trim + 小写）。
        assertEquals("user@example.com", JSONObject(server.lastBody!!).getString("email"))
        // 账号接口不使用网关令牌（网关令牌只属于 AI 转发通道）。
        assertNull(server.lastGatewayToken)
        server.stop()
    }

    @Test
    fun registerMapsEmailTaken() {
        val server = StubHttpServer(409, """{"detail":"email_taken"}""")
        val result = server.api().register("user@example.com", "password-123")
        assertEquals("email_taken", (result as RegisterResult.Failure).code)
        server.stop()
    }

    @Test
    fun loginReadsTokenAndExpiry() {
        val server = StubHttpServer(
            200,
            """{"access_token":"tok-1","token_type":"bearer","expires_in":86400}""",
        )
        val result = server.api().login("User@Example.com", "password-123")

        assertTrue(result is LoginResult.Ok)
        val ok = result as LoginResult.Ok
        assertEquals("tok-1", ok.token)
        assertEquals("user@example.com", ok.email)
        assertEquals(86_400, ok.expiresInSeconds)
        assertEquals("/api/v1/auth/login", server.lastPath)
        server.stop()
    }

    @Test
    fun loginMapsInvalidCredentials() {
        val server = StubHttpServer(401, """{"detail":"invalid_credentials"}""")
        val result = server.api().login("user@example.com", "wrong-password")
        assertEquals("invalid_credentials", (result as LoginResult.Failure).code)
        server.stop()
    }

    @Test
    fun mapsValidationErrorToInvalidInput() {
        val server = StubHttpServer(422, """{"detail":[{"msg":"value is not a valid email"}]}""")
        val result = server.api().register("not-an-email", "password-123")
        assertEquals("invalid_input", (result as RegisterResult.Failure).code)
        server.stop()
    }

    @Test
    fun mapsMissingEndpointToUnavailable() {
        val server = StubHttpServer(404, """{"detail":"Not Found"}""")
        val result = server.api().login("user@example.com", "password-123")
        assertEquals("unavailable", (result as LoginResult.Failure).code)
        server.stop()
    }

    @Test
    fun mapsRateLimited() {
        // 后端认证限流（I-7）返回 429 + detail=rate_limited。
        val server = StubHttpServer(429, """{"detail":"rate_limited"}""")
        val result = server.api().login("user@example.com", "password-123")
        val failure = result as LoginResult.Failure
        assertEquals("rate_limited", failure.code)
        assertEquals("尝试过于频繁，请稍后再试", failure.message)
        server.stop()
    }

    @Test
    fun mapsBadJson() {
        val server = StubHttpServer(200, "not-json")
        val result = server.api().register("user@example.com", "password-123")
        assertEquals("bad_response", (result as RegisterResult.Failure).code)
        server.stop()
    }

    @Test
    fun mapsTimeout() {
        val server = StubHttpServer(200, """{"access_token":"tok"}""", delayMillis = 1_500)
        val result = server.api(readTimeoutMs = 300).login("user@example.com", "password-123")
        assertEquals("timeout", (result as LoginResult.Failure).code)
        server.stop()
    }

    @Test
    fun meSendsBearerTokenToUsersMePath() {
        val server = StubHttpServer(200, """{"id":"u-1","email":"user@example.com","status":"active"}""")
        val result = server.api().me("tok-1")

        assertTrue(result is MeResult.Ok)
        val ok = result as MeResult.Ok
        assertEquals("u-1", ok.userId)
        assertEquals("user@example.com", ok.email)
        assertEquals("active", ok.status)
        assertEquals("/api/v1/users/me", server.lastPath)
        assertEquals("GET", server.lastMethod)
        assertEquals("Bearer tok-1", server.lastAuthorization)
        server.stop()
    }

    @Test
    fun meMapsExpiredOrMissingToken() {
        val server = StubHttpServer(401, """{"detail":"invalid_token"}""")
        val result = server.api().me("stale-token")
        assertEquals("invalid_token", (result as MeResult.Failure).code)
        server.stop()
    }

    @Test
    fun meMapsBadJson() {
        val server = StubHttpServer(200, "not-json")
        val result = server.api().me("tok-1")
        assertEquals("bad_response", (result as MeResult.Failure).code)
        server.stop()
    }

    @Test
    fun failureReportRecordsPathAndStatusWithoutCredentials() {
        NetworkDiagnostics.clear()
        val server = StubHttpServer(401, """{"detail":"invalid_credentials"}""")
        val result = server.api().login("user@example.com", "password-123")

        assertEquals("invalid_credentials", (result as LoginResult.Failure).code)
        val report = NetworkDiagnostics.formatReport(
            buildId = "BK-TLSDIAG-20261017-A",
            versionName = "0.1.2-tlsdiag.1",
            versionCode = 4,
            apiUrl = "https://bookkeeper.windts.com",
        )
        assertTrue(report.contains("/api/v1/auth/login"))
        assertTrue(report.contains("HTTP 401"))
        assertFalse(report.contains("password-123"))
        assertFalse(report.contains("user@example.com"))
        NetworkDiagnostics.clear()
        server.stop()
    }

    /** 极简 HTTP/1.1 stub（仅测试用；不解码 chunked）。 */
    private class StubHttpServer(
        private val status: Int,
        private val body: String,
        private val delayMillis: Long = 0,
    ) {
        private val serverSocket = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
        private val closed = CountDownLatch(1)

        @Volatile
        var lastPath: String? = null
            private set

        @Volatile
        var lastMethod: String? = null
            private set

        @Volatile
        var lastBody: String? = null
            private set

        @Volatile
        var lastGatewayToken: String? = null
            private set

        @Volatile
        var lastAuthorization: String? = null
            private set

        init {
            Thread {
                while (!serverSocket.isClosed) {
                    val socket = try {
                        serverSocket.accept()
                    } catch (_: SocketException) {
                        break
                    }
                    try {
                        handle(socket)
                    } catch (_: Exception) {
                        // 忽略 stub 端异常
                    } finally {
                        runCatching { socket.close() }
                    }
                }
                closed.countDown()
            }.apply {
                isDaemon = true
                start()
            }
        }

        fun api(readTimeoutMs: Int = 5_000): HttpAccountApi = HttpAccountApi(
            "http://127.0.0.1:${serverSocket.localPort}",
            readTimeoutMs = readTimeoutMs,
        )

        fun stop() {
            runCatching { serverSocket.close() }
            closed.await(2, TimeUnit.SECONDS)
        }

        private fun handle(socket: Socket) {
            val input = BufferedInputStream(socket.getInputStream())
            val requestLine = readLine(input) ?: return
            val parts = requestLine.split(" ")
            lastMethod = parts.getOrNull(0)
            lastPath = parts.getOrNull(1)
            val headers = mutableMapOf<String, String>()
            while (true) {
                val line = readLine(input) ?: break
                if (line.isEmpty()) break
                val index = line.indexOf(':')
                if (index > 0) {
                    headers[line.substring(0, index).trim().lowercase()] =
                        line.substring(index + 1).trim()
                }
            }
            lastGatewayToken = headers["x-gateway-token"]
            lastAuthorization = headers["authorization"]
            val length = headers["content-length"]?.toIntOrNull() ?: 0
            val bytes = ByteArray(length)
            var read = 0
            while (read < length) {
                val count = input.read(bytes, read, length - read)
                if (count < 0) break
                read += count
            }
            lastBody = String(bytes, 0, read, Charsets.UTF_8)
            if (delayMillis > 0) Thread.sleep(delayMillis)
            val payload = body.toByteArray(Charsets.UTF_8)
            val response = buildString {
                append("HTTP/1.1 $status OK\r\n")
                append("Content-Type: application/json; charset=utf-8\r\n")
                append("Content-Length: ${payload.size}\r\n")
                append("Connection: close\r\n\r\n")
            }.toByteArray(Charsets.UTF_8)
            socket.getOutputStream().apply {
                write(response)
                write(payload)
                flush()
            }
        }

        private fun readLine(input: BufferedInputStream): String? {
            val builder = StringBuilder()
            while (true) {
                val value = input.read()
                if (value < 0) return if (builder.isEmpty()) null else builder.toString()
                val char = value.toChar()
                if (char == '\n') return builder.toString().trimEnd('\r')
                builder.append(char)
            }
        }
    }
}

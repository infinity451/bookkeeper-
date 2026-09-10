package com.bookkeeper.app.ai

import com.bookkeeper.app.core.ai.GatewayConfig
import com.bookkeeper.app.core.ai.GatewayResult
import com.bookkeeper.app.core.ai.HttpGatewayClient
import com.bookkeeper.app.core.model.TxType
import org.json.JSONObject
import org.junit.Assert.assertEquals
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
 * Gateway 客户端行为测试：用本机 HTTP stub（java.net.ServerSocket，零依赖）验证
 * 固定 Token 头、请求体只含 text/kind，以及 401/429/503/坏 JSON/超时 的错误映射。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HttpGatewayClientTest {

    private lateinit var server: StubHttpServer

    @Test
    fun sendsFixedTokenAndOnlyTextKind() {
        server = StubHttpServer(200, """{"ok":true,"direction":"expense","suggestions":["餐饮·外卖"]}""")
        val result = server.client().suggest("午饭 30 元", TxType.EXPENSE)
        assertTrue(result is GatewayResult.Ok)
        assertEquals("test-token-123", server.lastToken)
        val body = JSONObject(server.lastBody!!)
        assertEquals(setOf("text", "kind"), body.keys().asSequence().toSet())
        assertEquals("午饭 30 元", body.getString("text"))
        assertEquals("expense", body.getString("kind"))
        assertEquals(listOf("餐饮·外卖"), (result as GatewayResult.Ok).suggestions)
        server.stop()
    }

    @Test
    fun mapsUnauthorized() {
        server = StubHttpServer(401, """{"ok":false,"error_code":"unauthorized","error":"bad token"}""")
        val result = server.client().suggest("午饭 30 元", TxType.EXPENSE)
        assertEquals("unauthorized", (result as GatewayResult.Failure).code)
        server.stop()
    }

    @Test
    fun mapsRateLimited() {
        server = StubHttpServer(429, """{"ok":false,"error_code":"rate_limited","error":"too many"}""")
        val result = server.client().suggest("午饭 30 元", TxType.EXPENSE)
        assertEquals("rate_limited", (result as GatewayResult.Failure).code)
        server.stop()
    }

    @Test
    fun mapsGatewayUnconfigured() {
        server = StubHttpServer(503, """{"ok":false,"error_code":"gateway_unconfigured","error":"no token"}""")
        val result = server.client().suggest("午饭 30 元", TxType.EXPENSE)
        assertEquals("gateway_unconfigured", (result as GatewayResult.Failure).code)
        server.stop()
    }

    @Test
    fun mapsBadJson() {
        server = StubHttpServer(200, "not-json")
        val result = server.client().suggest("午饭 30 元", TxType.EXPENSE)
        assertEquals("bad_response", (result as GatewayResult.Failure).code)
        server.stop()
    }

    @Test
    fun mapsTimeout() {
        server = StubHttpServer(200, """{"ok":true,"suggestions":[]}""", delayMillis = 1_500)
        val result = server.client(readTimeoutMs = 300).suggest("午饭 30 元", TxType.EXPENSE)
        assertEquals("timeout", (result as GatewayResult.Failure).code)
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
        var lastToken: String? = null
            private set
        @Volatile
        var lastBody: String? = null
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

        fun client(readTimeoutMs: Int = 5_000): HttpGatewayClient =
            HttpGatewayClient(
                GatewayConfig(
                    baseUrl = "http://127.0.0.1:${serverSocket.localPort}",
                    token = "test-token-123",
                    readTimeoutMs = readTimeoutMs,
                )
            )

        fun stop() {
            runCatching { serverSocket.close() }
            closed.await(2, TimeUnit.SECONDS)
        }

        private fun handle(socket: Socket) {
            val input = BufferedInputStream(socket.getInputStream())
            readLine(input) ?: return
            val headers = mutableMapOf<String, String>()
            while (true) {
                val line = readLine(input) ?: break
                if (line.isEmpty()) break
                val index = line.indexOf(':')
                if (index > 0) {
                    headers[line.substring(0, index).trim().lowercase()] = line.substring(index + 1).trim()
                }
            }
            val length = headers["content-length"]?.toIntOrNull() ?: 0
            val bodyBytes = ByteArray(length)
            var read = 0
            while (read < length) {
                val count = input.read(bodyBytes, read, length - read)
                if (count < 0) break
                read += count
            }
            lastToken = headers["x-gateway-token"]
            lastBody = String(bodyBytes, 0, read, Charsets.UTF_8)
            if (delayMillis > 0) Thread.sleep(delayMillis)
            val reason = when (status) {
                200 -> "OK"
                401 -> "Unauthorized"
                429 -> "Too Many Requests"
                503 -> "Service Unavailable"
                else -> "Error"
            }
            val payload = body.toByteArray(Charsets.UTF_8)
            val response = buildString {
                append("HTTP/1.1 $status $reason\r\n")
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
            val buffer = StringBuilder()
            while (true) {
                val value = input.read()
                if (value < 0) return if (buffer.isEmpty()) null else buffer.toString()
                val char = value.toChar()
                if (char == '\n') return buffer.toString().trimEnd('\r')
                buffer.append(char)
            }
        }
    }
}

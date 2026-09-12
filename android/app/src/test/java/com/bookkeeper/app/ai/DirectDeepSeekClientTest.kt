package com.bookkeeper.app.ai

import com.bookkeeper.app.core.ai.DirectDeepSeekClient
import com.bookkeeper.app.core.ai.DeepSeekPrompts
import com.bookkeeper.app.core.ask.AskIntent
import com.bookkeeper.app.core.ask.AskTimeType
import com.bookkeeper.app.core.ask.IntentOutcome
import com.bookkeeper.app.core.budget.AdviceOutcome
import com.bookkeeper.app.core.ai.GatewayResult
import com.bookkeeper.app.core.model.TxType
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
 * 模式 B（用户自带 Key 直连 DeepSeek）的客户端协议与错误映射测试。
 *
 * 用本机 HTTP stub 冒充 DeepSeek：验证 endpoint、Authorization 头、请求体形状、
 * 以及"**Key 不进请求体**、错误信息不回显 Key、LLM 只回理解结果"这几条硬边界。
 * 不联网、不触碰真实 Key。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DirectDeepSeekClientTest {

    private val servers = mutableListOf<StubDeepSeek>()
    private val testKey = "sk-test-DO-NOT-USE-1234"

    @After
    fun tearDown() {
        servers.forEach { it.stop() }
    }

    private fun client(
        key: String? = "sk-test-DO-NOT-USE-1234",
        scope: String = "",
        readTimeoutMs: Int = 5_000,
    ): DirectDeepSeekClient = DirectDeepSeekClient(
        keyProvider = { key },
        scopeProvider = { scope },
        baseUrl = "http://127.0.0.1:${servers.last().port}",
        readTimeoutMs = readTimeoutMs,
    )

    private fun stub(status: Int = 200, content: String, delayMillis: Long = 0): StubDeepSeek =
        StubDeepSeek(status, content, delayMillis).also { servers.add(it) }

    private fun chatContent(json: String): String =
        """{"choices":[{"message":{"content":${JSONObject.quote(json)}}}]}"""

    @Test
    fun suggestSendsOnlyUserTextAndNeverTheKey() {
        val server = stub(content = chatContent(
            """{"direction":"expense","merchant":"某小店","scene":"买水","suggestions":["餐饮·外卖"],"amount_cents":9999,"tx_date":"2020-01-01"}""",
        ))
        val result = client(scope = "餐饮·外卖、交通出行·打车").suggest("某小店 15元", TxType.EXPENSE)

        assertTrue(result is GatewayResult.Ok)
        val ok = result as GatewayResult.Ok
        assertEquals("expense", ok.direction)
        assertEquals("某小店", ok.merchant)
        assertEquals(listOf("餐饮·外卖"), ok.suggestions)

        assertEquals("/chat/completions", server.lastPath)
        assertEquals("Bearer $testKey", server.lastAuthorization)
        val body = JSONObject(server.lastBody!!)
        assertEquals("deepseek-chat", body.getString("model"))
        assertEquals(0, body.getInt("temperature"))
        assertEquals("json_object", body.getJSONObject("response_format").getString("type"))
        val messages = body.getJSONArray("messages")
        assertEquals(2, messages.length())
        assertEquals("system", messages.getJSONObject(0).getString("role"))
        assertTrue(
            "system 应包含 vocabulary 对齐清单",
            messages.getJSONObject(0).getString("content").contains("餐饮·外卖、交通出行·打车"),
        )
        assertEquals("user", messages.getJSONObject(1).getString("role"))
        assertEquals("某小店 15元", messages.getJSONObject(1).getString("content"))
        assertFalse("Key 绝不能出现在请求体里", server.lastBody!!.contains(testKey))
        assertFalse("请求体不应包含任何账本字段", server.lastBody!!.contains("amount_cents"))
    }

    @Test
    fun suggestWithoutKeyFailsFastWithoutNetwork() {
        stub(content = chatContent("""{"direction":"expense","suggestions":[]}"""))
        val result = client(key = null).suggest("午饭 15元", TxType.EXPENSE)
        assertTrue(result is GatewayResult.Failure)
        assertEquals("unconfigured", (result as GatewayResult.Failure).code)
        assertEquals("未调用网络", null, servers.last().lastBody)
    }

    @Test
    fun mapsAuthRateLimitServerErrorAndBadJson() {
        stub(status = 401, content = """{"error":"invalid key"}""")
        assertEquals(
            "unauthorized",
            (client().suggest("x 1元", TxType.EXPENSE) as GatewayResult.Failure).code,
        )
        stub(status = 429, content = """{"error":"rate"}""")
        assertEquals(
            "rate_limited",
            (client().suggest("x 1元", TxType.EXPENSE) as GatewayResult.Failure).code,
        )
        stub(status = 500, content = """{"error":"boom"}""")
        assertEquals(
            "unavailable",
            (client().suggest("x 1元", TxType.EXPENSE) as GatewayResult.Failure).code,
        )
        stub(content = """{"choices":[{"message":{"content":"not-json"}}]}""")
        assertEquals(
            "bad_response",
            (client().suggest("x 1元", TxType.EXPENSE) as GatewayResult.Failure).code,
        )
    }

    @Test
    fun errorMessagesNeverEchoTheKey() {
        stub(status = 401, content = """{"error":"invalid key"}""")
        val failure = client().suggest("x 1元", TxType.EXPENSE) as GatewayResult.Failure
        assertFalse(failure.message.contains(testKey))
    }

    @Test
    fun mapsTimeout() {
        stub(content = chatContent("""{"direction":"unknown","suggestions":[]}"""), delayMillis = 1_500)
        val result = client(readTimeoutMs = 300).suggest("x 1元", TxType.EXPENSE)
        assertEquals("timeout", (result as GatewayResult.Failure).code)
    }

    @Test
    fun adviceReturnsTextAndRejectsBadShapes() {
        stub(content = chatContent("""{"advice":"建议减少外卖支出。"}"""))
        val ok = client().advise("【当月预算摘要】…")
        assertTrue(ok is AdviceOutcome.Ok)
        assertEquals("建议减少外卖支出。", (ok as AdviceOutcome.Ok).advice)

        stub(content = chatContent("""{"advice":"   "}"""))
        assertEquals(AdviceOutcome.BadResponse, client().advise("摘要"))

        stub(content = chatContent("""{"advice":123}"""))
        assertEquals(AdviceOutcome.BadResponse, client().advise("摘要"))

        stub(content = chatContent("""{"advice":"建议"}"""))
        assertEquals(
            "unconfigured",
            (client(key = null).advise("摘要") as AdviceOutcome.Failure).code,
        )
    }

    @Test
    fun advicePromptKeepsTheReadOnlyConstraints() {
        val server = stub(content = chatContent("""{"advice":"建议"}"""))
        client().advise("【当月预算摘要】总预算：1000.00 元")
        val body = JSONObject(server.lastBody!!)
        val system = body.getJSONArray("messages").getJSONObject(0).getString("content")
        assertTrue(system.contains("不得声称已修改预算"))
        assertEquals(
            "【当月预算摘要】总预算：1000.00 元",
            body.getJSONArray("messages").getJSONObject(1).getString("content"),
        )
    }

    @Test
    fun intentReturnsEnumsOnlyAndInvalidValuesBecomeNull() {
        stub(content = chatContent("""{"intent":"expense_total","time_type":"this_month"}"""))
        val ok = client().intent("这个月花了多少") as IntentOutcome.Ok
        assertEquals(AskIntent.EXPENSE_TOTAL, ok.intent)
        assertEquals(AskTimeType.THIS_MONTH, ok.timeType)

        stub(content = chatContent("""{"intent":"foo","time_type":"every_month"}"""))
        val invalid = client().intent("这个月花了多少") as IntentOutcome.Ok
        assertEquals(null, invalid.intent)
        assertEquals(null, invalid.timeType)

        stub(content = chatContent("""{"intent":"unsupported","time_type":"unsupported"}"""))
        val unsupported = client().intent("我预算还剩多少") as IntentOutcome.Ok
        assertEquals(AskIntent.UNSUPPORTED, unsupported.intent)
        assertEquals(AskTimeType.UNSUPPORTED, unsupported.timeType)
    }

    @Test
    fun askPromptForbidsNumbersAndInstructsUnsupportedFallback() {
        val server = stub(content = chatContent("""{"intent":"count","time_type":"this_month"}"""))
        client().intent("这个月记了几笔")
        val system = JSONObject(server.lastBody!!)
            .getJSONArray("messages").getJSONObject(0).getString("content")
        assertEquals(DeepSeekPrompts.ASK_INTENT_SYSTEM, system)
        assertTrue(system.contains("严禁输出任何数字"))
    }

    /** 极简 HTTP stub（仅测试用）：记录 path / Authorization / body。 */
    private class StubDeepSeek(
        private val status: Int,
        private val body: String,
        private val delayMillis: Long = 0,
    ) {
        private val serverSocket = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
        private val closed = CountDownLatch(1)
        val port: Int get() = serverSocket.localPort

        @Volatile
        var lastPath: String? = null
            private set

        @Volatile
        var lastAuthorization: String? = null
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
                        // ignore
                    } finally {
                        runCatching { socket.close() }
                    }
                }
                closed.countDown()
            }.apply { isDaemon = true }.start()
        }

        fun stop() {
            runCatching { serverSocket.close() }
            closed.await(2, TimeUnit.SECONDS)
        }

        private fun handle(socket: Socket) {
            val input = BufferedInputStream(socket.getInputStream())
            val requestLine = readLine(input) ?: return
            lastPath = requestLine.split(" ").getOrNull(1)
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

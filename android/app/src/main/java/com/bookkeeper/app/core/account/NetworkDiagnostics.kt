package com.bookkeeper.app.core.account

import java.io.PrintWriter
import java.io.StringWriter
import java.net.URI
import java.util.IdentityHashMap

/**
 * 账号网络请求的最小诊断记录器。
 *
 * 只记录请求阶段、接口路径、异常类型/消息/cause/堆栈和可用的 TLS/HTTP 信息。
 * 不记录密码、Token、Authorization、完整请求体或响应体；数据只留在内存中。
 */
object NetworkDiagnostics {

    private const val MAX_CAUSES = 8

    data class Event(
        val elapsedMs: Long,
        val stage: String,
        val detail: String?,
    )

    data class Snapshot(
        val operation: String,
        val method: String,
        val url: String,
        val outcome: String,
        val httpStatus: Int?,
        val tlsCipherSuite: String?,
        val tlsPeer: String?,
        val events: List<Event>,
        val exceptionText: String?,
    )

    private data class State(
        val operation: String,
        val method: String,
        val url: String,
        val startedNanos: Long,
        val events: MutableList<Event> = mutableListOf(),
        var outcome: String = "RUNNING",
        var httpStatus: Int? = null,
        var tlsCipherSuite: String? = null,
        var tlsPeer: String? = null,
        var exceptionText: String? = null,
    )

    private val lock = Any()
    private var current: State? = null

    fun begin(operation: String, method: String, url: String) {
        synchronized(lock) {
            current = State(
                operation = safeText(operation),
                method = safeText(method),
                url = safeUrl(url),
                startedNanos = System.nanoTime(),
            ).also { it.addEvent("开始请求") }
        }
    }

    fun stage(stage: String, detail: String? = null) {
        synchronized(lock) {
            current?.addEvent(stage, detail)
        }
    }

    fun httpStatus(status: Int) {
        synchronized(lock) {
            current?.let {
                it.httpStatus = status
                it.addEvent("收到 HTTP 状态", status.toString())
            }
        }
    }

    fun tls(cipherSuite: String?, peer: String?) {
        synchronized(lock) {
            current?.let {
                it.tlsCipherSuite = cipherSuite?.takeIf(String::isNotBlank)
                it.tlsPeer = peer?.takeIf(String::isNotBlank)
                if (it.tlsCipherSuite != null || it.tlsPeer != null) {
                    it.addEvent(
                        "TLS 信息",
                        listOfNotNull(
                            it.tlsCipherSuite?.let { value -> "cipher=$value" },
                            it.tlsPeer?.let { value -> "peer=$value" },
                        ).joinToString("; "),
                    )
                }
            }
        }
    }

    fun success() {
        synchronized(lock) {
            current?.let {
                it.outcome = "SUCCESS"
                it.addEvent("请求完成", "成功")
            }
        }
    }

    fun finish(outcome: String) {
        synchronized(lock) {
            current?.let {
                it.outcome = safeText(outcome)
                it.addEvent("请求完成", it.outcome)
            }
        }
    }

    fun failure(error: Throwable) {
        synchronized(lock) {
            current?.let {
                it.outcome = "FAILURE"
                it.exceptionText = formatException(error)
                it.addEvent("请求异常", error.javaClass.name)
            }
        }
    }

    fun clear() {
        synchronized(lock) {
            current = null
        }
    }

    fun snapshot(): Snapshot? = synchronized(lock) {
        current?.let {
            Snapshot(
                operation = it.operation,
                method = it.method,
                url = it.url,
                outcome = it.outcome,
                httpStatus = it.httpStatus,
                tlsCipherSuite = it.tlsCipherSuite,
                tlsPeer = it.tlsPeer,
                events = it.events.toList(),
                exceptionText = it.exceptionText,
            )
        }
    }

    fun formatReport(
        buildId: String,
        versionName: String,
        versionCode: Int,
        apiUrl: String,
    ): String {
        val builder = StringBuilder()
        builder.appendLine("Bookkeeper TLS 诊断")
        builder.appendLine("版本: ${safeText(versionName)} ($versionCode)")
        builder.appendLine("构建标识: ${safeText(buildId).ifBlank { "—" }}")
        builder.appendLine("API: ${safeUrl(apiUrl)}")
        builder.appendLine()

        val value = snapshot()
        if (value == null) {
            builder.appendLine("尚无请求记录。")
            builder.appendLine("该报告不含密码、Token、完整请求体；不会自动上传。")
            return builder.toString()
        }

        builder.appendLine("操作: ${value.operation}")
        builder.appendLine("方法: ${value.method}")
        builder.appendLine("目标: ${value.url}")
        builder.appendLine("结果: ${value.outcome}")
        value.httpStatus?.let { builder.appendLine("HTTP: $it") }
        value.tlsCipherSuite?.let { builder.appendLine("TLS cipher: ${safeText(it)}") }
        value.tlsPeer?.let { builder.appendLine("TLS peer: ${safeText(it)}") }
        builder.appendLine()
        builder.appendLine("阶段:")
        value.events.forEach { event ->
            val detail = event.detail?.takeIf(String::isNotBlank)?.let { " — ${safeText(it)}" }.orEmpty()
            builder.appendLine("[${event.elapsedMs} ms] ${safeText(event.stage)}$detail")
        }

        value.exceptionText?.let {
            builder.appendLine()
            builder.appendLine("异常详情:")
            builder.appendLine(it)
        }

        builder.appendLine()
        builder.appendLine("说明: 该报告不含密码、Token、完整请求体；不会自动上传。")
        return builder.toString()
    }

    private fun State.addEvent(stage: String, detail: String? = null) {
        events += Event(
            elapsedMs = (System.nanoTime() - startedNanos) / 1_000_000,
            stage = safeText(stage),
            detail = detail?.let(::safeText),
        )
    }

    private fun formatException(error: Throwable): String {
        val builder = StringBuilder()
        builder.appendLine("类型: ${error.javaClass.name}")
        builder.appendLine("message: ${safeText(error.message ?: "")}")

        val seen = IdentityHashMap<Throwable, Boolean>()
        var cause = error.cause
        var depth = 1
        while (cause != null && depth <= MAX_CAUSES && !seen.containsKey(cause)) {
            seen[cause] = true
            builder.appendLine(
                "cause[$depth]: ${cause.javaClass.name}: ${safeText(cause.message ?: "")}",
            )
            cause = cause.cause
            depth += 1
        }

        val stack = StringWriter()
        error.printStackTrace(PrintWriter(stack))
        builder.appendLine("stack:")
        builder.append(safeText(stack.toString()))
        return builder.toString()
    }

    private fun safeUrl(value: String): String {
        return try {
            val uri = URI(value)
            if (uri.scheme == null || uri.host == null) {
                safeText(value.substringBefore('?'))
            } else {
                val port = if (uri.port > 0) ":${uri.port}" else ""
                "${uri.scheme}://${uri.host}$port${uri.path.orEmpty()}"
            }
        } catch (_: Exception) {
            safeText(value.substringBefore('?'))
        }
    }

    private fun safeText(value: String): String {
        var result = value
        result = result.replace(Regex("(?i)bearer\\s+[^\\s,;]+"), "Bearer <redacted>")
        result = result.replace(
            Regex("(?i)(password|access_token|token)\\s*[:=]\\s*[^\\s,;]+"),
            "$1=<redacted>",
        )
        result = result.replace(
            Regex("(?i)\"password\"\\s*:\\s*\"[^\"]*\""),
            "\"password\":\"<redacted>\"",
        )
        result = result.replace(
            Regex("(?i)\"access_token\"\\s*:\\s*\"[^\"]*\""),
            "\"access_token\":\"<redacted>\"",
        )
        result = result.replace(
            Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}"),
            "<email>",
        )
        return result
    }
}

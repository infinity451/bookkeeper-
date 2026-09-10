package com.bookkeeper.app.ask

import com.bookkeeper.app.core.ask.AskIntent
import com.bookkeeper.app.core.ask.AskResult
import com.bookkeeper.app.core.ask.AskTimeType
import com.bookkeeper.app.core.ask.IntentClient
import com.bookkeeper.app.core.ask.IntentOutcome
import com.bookkeeper.app.core.category.CategoryCatalog
import com.bookkeeper.app.core.model.ClassificationSource
import com.bookkeeper.app.core.model.PayMethod
import com.bookkeeper.app.core.model.TxType
import com.bookkeeper.app.data.db.LedgerDao
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/**
 * Stage 6.6 查账跨端测试支撑。
 *
 * 金标 `crossend/ask/golden_ask.json` 由 `tests/self/stage6_ask_export.py` 只读调用 Web 冻结实现
 * （`app/services/ask.py`，冻结评测库 + today=2026-09-05 + 打桩枚举）生成；
 * 本文件负责：读金标 → 用同一份数据铺本地库 → 把 Android 结果转成与 Web 相同的 JSON 形状。
 */
object AskTestSupport {

    fun golden(): JSONObject {
        val stream = AskTestSupport::class.java.classLoader!!
            .getResourceAsStream("crossend/ask/golden_ask.json")
            ?: error("缺少金标 crossend/ask/golden_ask.json；请先运行 tests/self/stage6_ask_export.py")
        return JSONObject(stream.bufferedReader(Charsets.UTF_8).use { it.readText() })
    }

    fun today(): LocalDate = LocalDate.parse(golden().getJSONObject("_meta").getString("today"))

    /** 与 Web 冻结评测库同一份数据（金标自带 dataset，跨端两侧必须一致）。 */
    fun seedDataset(dao: LedgerDao, catalog: CategoryCatalog, dataset: JSONArray) {
        for (index in 0 until dataset.length()) {
            val item = dataset.getJSONObject(index)
            val path = item.getString("category_path")
            val leaf = catalog.leafByPath(path) ?: error("数据集类目不存在: $path")
            dao.insertTransaction(
                txType = TxType.fromWire(item.getString("tx_type"))!!,
                amountCents = item.getLong("amount_cents"),
                categoryId = leaf.id,
                txDate = LocalDate.parse(item.getString("tx_date")),
                remark = null,
                payMethod = PayMethod.OTHER,
                classificationSource = ClassificationSource.MANUAL,
            )
        }
    }

    fun cases(): List<JSONObject> {
        val array = golden().getJSONArray("cases")
        return (0 until array.length()).map { array.getJSONObject(it) }
    }

    fun caseById(id: String): JSONObject = cases().firstOrNull { it.getString("id") == id }
        ?: error("金标缺少用例: $id")

    /** Android 结果 → Web 相同形状（按状态给出对应字段集合）。 */
    fun resultToJson(result: AskResult): JSONObject = JSONObject().apply {
        put("status", result.status)
        put("kind", result.kind)
        when (result.status) {
            "ok" -> {
                put("intent", result.intent?.wire ?: JSONObject.NULL)
                put("period_from", result.periodFrom ?: JSONObject.NULL)
                put("period_to", result.periodTo ?: JSONObject.NULL)
                put("category_name", result.categoryName ?: JSONObject.NULL)
                put("amount_cents", result.amountCents ?: JSONObject.NULL)
                put("count", result.count ?: JSONObject.NULL)
                result.trace?.let { trace ->
                    put("trace", JSONObject().apply {
                        put("llm", JSONObject().apply {
                            put("intent", trace.intent)
                            put("time_type", trace.timeType)
                        })
                        put("time", JSONObject().apply {
                            put("type", trace.localType)
                            put("from", trace.from)
                            put("to", trace.to)
                        })
                        put("category", trace.category ?: JSONObject.NULL)
                    })
                }
            }
            "clarify" -> {
                put("question", result.question ?: JSONObject.NULL)
                put("intent", result.intent?.wire ?: JSONObject.NULL)
                put("time_type", result.timeType?.wire ?: JSONObject.NULL)
            }
            "unsupported" -> {
                put("reason", result.reason ?: JSONObject.NULL)
                put("intent", result.intent?.wire ?: JSONObject.NULL)
            }
            else -> {
                put("error_code", result.errorCode ?: JSONObject.NULL)
                put("error", result.error ?: JSONObject.NULL)
            }
        }
    }

    /**
     * 意图通道打桩（与金标生成器同语义）：
     * ok → 只给两个枚举（越界值归一为 null，与真实网关一致）；
     * bad → 通道返回不可解析；error → 通道错误（沿用 Stage 3 错误语义）。
     */
    class RecordingIntentClient(private val stub: JSONObject) : IntentClient {

        var calls: Int = 0
            private set

        var lastText: String? = null
            private set

        override fun intent(text: String): IntentOutcome {
            calls += 1
            lastText = text
            return when (stub.getString("kind")) {
                "ok" -> IntentOutcome.Ok(
                    AskIntent.fromWire(if (stub.has("intent")) stub.optString("intent") else null),
                    AskTimeType.fromWire(
                        if (stub.has("time_type")) stub.optString("time_type") else null,
                    ),
                )
                "bad" -> IntentOutcome.BadResponse
                "error" -> IntentOutcome.Failure(
                    stub.getString("code"), "打桩错误: ${stub.getString("code")}",
                )
                else -> error("打桩器未覆盖的 stub: ${stub.getString("kind")}")
            }
        }
    }

    /** 递归比较（数字容差 1e-6；字符串/布尔/null 精确比较）。 */
    fun assertJsonEquals(label: String, expected: Any?, actual: Any?, path: String = "") {
        when (expected) {
            is JSONObject -> {
                val actualObject = actual as? JSONObject ?: error("$label $path 类型不一致")
                val keys = expected.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    assertJsonEquals(label, expected.opt(key), actualObject.opt(key), "$path.$key")
                }
            }
            is JSONArray -> {
                val actualArray = actual as? JSONArray ?: error("$label $path 类型不一致")
                if (expected.length() != actualArray.length()) {
                    error("$label $path 长度不一致: ${expected.length()} vs ${actualArray.length()}")
                }
                for (index in 0 until expected.length()) {
                    assertJsonEquals(label, expected.opt(index), actualArray.opt(index), "$path[$index]")
                }
            }
            is Number -> {
                val actualNumber = (actual as? Number)?.toDouble() ?: error("$label $path 非数字: $actual")
                if (kotlin.math.abs(expected.toDouble() - actualNumber) > 1e-6) {
                    error("$label $path 数值不一致: $expected vs $actualNumber")
                }
            }
            else -> {
                val expectedNormalized = if (expected == JSONObject.NULL) null else expected
                val actualNormalized = if (actual == JSONObject.NULL) null else actual
                if (expectedNormalized != actualNormalized) {
                    error("$label $path 不一致: $expectedNormalized vs $actualNormalized")
                }
            }
        }
    }
}

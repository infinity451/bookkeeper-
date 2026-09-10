package com.bookkeeper.app.budget

import com.bookkeeper.app.core.budget.AdviceClient
import com.bookkeeper.app.core.budget.AdviceOutcome
import com.bookkeeper.app.core.budget.AdviceSummary
import com.bookkeeper.app.core.budget.BudgetAdviceResult
import com.bookkeeper.app.core.budget.BudgetItem
import com.bookkeeper.app.core.budget.BudgetOrphan
import com.bookkeeper.app.core.budget.BudgetProgress
import com.bookkeeper.app.core.budget.BudgetProgressItem
import com.bookkeeper.app.core.budget.BudgetScope
import com.bookkeeper.app.core.budget.Budgets
import com.bookkeeper.app.core.category.CategoryCatalog
import com.bookkeeper.app.core.model.ClassificationSource
import com.bookkeeper.app.core.model.PayMethod
import com.bookkeeper.app.core.model.TxType
import com.bookkeeper.app.data.db.LedgerDao
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/**
 * Stage 6.5 预算跨端一致性测试支撑。
 *
 * 金标 `crossend/budget/golden_budget.json` 由 `tests/self/stage6_budget_export.py`
 * 调用 Web 冻结实现（`app/services/budget.py`）机器生成；本文件只负责：
 * 读金标 → 用 Android 数据层落相同数据 → 把 Android 服务结果转成与 Web 相同的 JSON 形状。
 * 跨端 id 不同，比较时跳过 `id` / `category_id`（其余字段逐项相等，数字按 1e-6 容差）。
 */
object BudgetTestSupport {

    fun golden(): JSONObject {
        val stream = BudgetTestSupport::class.java.classLoader!!
            .getResourceAsStream("crossend/budget/golden_budget.json")
            ?: error("缺少金标 crossend/budget/golden_budget.json；请先运行 tests/self/stage6_budget_export.py")
        return JSONObject(stream.bufferedReader(Charsets.UTF_8).use { it.readText() })
    }

    fun today(): LocalDate = LocalDate.parse(golden().getJSONObject("_meta").getString("today"))

    /** 用 (tx_date, tx_type, amount_cents, category_path, remark) 落交易。 */
    fun seedTransactions(dao: LedgerDao, catalog: CategoryCatalog, items: JSONArray) {
        for (index in 0 until items.length()) {
            val item = items.getJSONObject(index)
            val path = item.getString("category_path")
            val leaf = catalog.leafByPath(path) ?: error("数据集类目不存在: $path")
            dao.insertTransaction(
                txType = TxType.fromWire(item.getString("tx_type"))!!,
                amountCents = item.getLong("amount_cents"),
                categoryId = leaf.id,
                txDate = LocalDate.parse(item.getString("tx_date")),
                remark = if (item.isNull("remark")) null else item.getString("remark"),
                payMethod = PayMethod.OTHER,
                classificationSource = ClassificationSource.MANUAL,
            )
        }
    }

    /**
     * 落预算：`total` 恒 category_id=NULL；`category` 取一级类目；
     * `orphans` 模拟"被引用一级类目已删除"后的悬空记录（category_id=NULL）。
     */
    fun seedBudgets(
        dao: LedgerDao,
        catalog: CategoryCatalog,
        budgets: JSONArray,
        orphans: JSONArray = JSONArray(),
    ) {
        for (index in 0 until budgets.length()) {
            val item = budgets.getJSONObject(index)
            val scope = BudgetScope.fromWire(item.getString("scope_type"))!!
            val categoryId = if (scope == BudgetScope.TOTAL) {
                null
            } else {
                val path = item.getString("category_path")
                catalog.topByName(path)?.id ?: error("预算类目不存在: $path")
            }
            dao.insertBudget(scope, categoryId, item.getLong("amount_cents"))
        }
        for (index in 0 until orphans.length()) {
            dao.insertBudget(
                BudgetScope.CATEGORY, null, orphans.getJSONObject(index).getLong("amount_cents"),
            )
        }
    }

    /** set 用例的类目入参（target ∈ none/top/leaf/income/missing）。 */
    fun targetCategoryId(case: JSONObject, catalog: CategoryCatalog): String? {
        val path = if (case.isNull("category_path")) null else case.getString("category_path")
        return when (val target = case.getString("target")) {
            "none" -> null
            "top", "income" -> catalog.topByName(path!!)?.id ?: error("类目不存在: $path")
            "leaf" -> catalog.leafByPath(path!!)?.id ?: error("类目不存在: $path")
            "missing" -> "不存在的类目"
            else -> error("未知 target: $target")
        }
    }

    fun budgetsToJson(budgets: Budgets): JSONObject = JSONObject().apply {
        put("total", budgetItem(budgets.total))
        put("categories", JSONArray().apply { budgets.categories.forEach { put(budgetItem(it)) } })
        put("orphans", JSONArray().apply { budgets.orphans.forEach { put(budgetItem(it)) } })
    }

    /**
     * 归一 `categories` / `orphans` 的排列顺序（类目名升序、空名最后）。
     *
     * 依据：同 scope 预算的次序**不在冻结口径内**，Web 侧 ORDER BY 在 created_at 并列时
     * 返回顺序不稳定（金标 `_meta.ordering_note` 有实测说明）；金标已按同一规则归一，
     * 这里对 Android 结果做同样归一，成员与数值仍逐项比较。
     */
    fun canonicalOrder(json: JSONObject): JSONObject {
        for (key in listOf("categories", "orphans")) {
            val items = json.optJSONArray(key) ?: continue
            val list = (0 until items.length()).map { items.getJSONObject(it) }
                .sortedWith(compareBy({ it.isNull("category_name") }, { it.optString("category_name") }))
            json.put(key, JSONArray().apply { list.forEach { put(it) } })
        }
        return json
    }

    private fun budgetItem(item: BudgetItem?): Any {
        if (item == null) return JSONObject.NULL
        return JSONObject().apply {
            put("id", item.id)
            put("scope_type", item.scopeType.wire)
            put("category_id", item.categoryId ?: JSONObject.NULL)
            put("category_name", item.categoryName ?: JSONObject.NULL)
            put("amount_cents", item.amountCents)
            put("category_deleted", item.categoryDeleted)
        }
    }

    fun progressToJson(progress: BudgetProgress): JSONObject = JSONObject().apply {
        put("month", progress.month)
        put("as_of", progress.asOf)
        put("total", progressItem(progress.total))
        put("categories", JSONArray().apply { progress.categories.forEach { put(progressItem(it)) } })
        put("orphans", JSONArray().apply { progress.orphans.forEach { put(orphan(it)) } })
    }

    private fun progressItem(item: BudgetProgressItem?): Any {
        if (item == null) return JSONObject.NULL
        return JSONObject().apply {
            put("scope_type", item.scopeType.wire)
            put("category_id", item.categoryId ?: JSONObject.NULL)
            put("category_name", item.categoryName ?: JSONObject.NULL)
            put("budget_cents", item.budgetCents)
            put("spent_cents", item.spentCents)
            put("remaining_cents", item.remainingCents)
            put("usage_pct", item.usagePct ?: JSONObject.NULL)
            put("over", item.over)
            put("level", item.level)
        }
    }

    private fun orphan(item: BudgetOrphan): JSONObject = JSONObject().apply {
        put("scope_type", item.scopeType.wire)
        put("category_id", item.categoryId ?: JSONObject.NULL)
        put("category_name", item.categoryName ?: JSONObject.NULL)
        put("budget_cents", item.budgetCents)
        put("category_deleted", item.categoryDeleted)
    }

    fun adviceToJson(result: BudgetAdviceResult): JSONObject = JSONObject().apply {
        put("status", result.status)
        put("advice", result.advice ?: JSONObject.NULL)
        put("summary", summaryToJson(result.summary))
        put("summary_text", result.summaryText ?: JSONObject.NULL)
        put("error_code", result.errorCode ?: JSONObject.NULL)
        put("error", result.error ?: JSONObject.NULL)
    }

    private fun summaryToJson(summary: AdviceSummary): JSONObject = JSONObject().apply {
        put("month", summary.month)
        put("as_of", summary.asOf)
        put("days_left", summary.daysLeft)
        put("total", summary.total?.let {
            JSONObject().apply {
                put("budget_cents", it.budgetCents)
                put("spent_cents", it.spentCents)
                put("remaining_cents", it.remainingCents)
                put("usage_pct", it.usagePct ?: JSONObject.NULL)
                put("over", it.over)
            }
        } ?: JSONObject.NULL)
        put("top_categories", JSONArray().apply {
            summary.topCategories.forEach { category ->
                put(JSONObject().apply {
                    put("category_name", category.categoryName ?: JSONObject.NULL)
                    put("budget_cents", category.budgetCents)
                    put("spent_cents", category.spentCents)
                    put("remaining_cents", category.remainingCents)
                    put("usage_pct", category.usagePct ?: JSONObject.NULL)
                    put("over", category.over)
                    put("level", category.level)
                })
            }
        })
        put("top_n", summary.topN)
    }

    /**
     * 建议通道打桩：与 Web 金标生成器的 stub 语义一致（ok / error / bad）。
     * 记录调用次数与**实际发送**的摘要文本，用于验证"只发聚合摘要、不调 LLM 时不调用"。
     */
    class RecordingAdviceClient(private val stub: JSONObject) : AdviceClient {

        var calls: Int = 0
            private set

        var lastSummaryText: String? = null
            private set

        override fun advise(summaryText: String): AdviceOutcome {
            calls += 1
            lastSummaryText = summaryText
            return when (stub.getString("kind")) {
                "ok" -> AdviceOutcome.Ok(stub.getString("advice"))
                "error" -> AdviceOutcome.Failure(
                    stub.getString("code"), stub.optString("message", "打桩错误"),
                )
                "bad" -> AdviceOutcome.BadResponse
                else -> error("打桩器未覆盖的 stub: ${stub.getString("kind")}")
            }
        }
    }

    /** 递归比较（跳过本地 id：跨端 id 不同，只比语义）；数字用容差比较衍生值。 */
    fun assertJsonEquals(label: String, expected: Any?, actual: Any?, path: String = "") {
        when (expected) {
            is JSONObject -> {
                val actualObject = actual as? JSONObject ?: error("$label $path 类型不一致")
                val keys = expected.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    if (key == "id" || key == "category_id") continue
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

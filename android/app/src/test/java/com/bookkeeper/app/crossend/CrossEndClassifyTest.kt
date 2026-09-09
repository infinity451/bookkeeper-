package com.bookkeeper.app.crossend

import com.bookkeeper.app.core.classify.Classify
import com.bookkeeper.app.core.classify.UserRuleMatch
import com.bookkeeper.app.core.model.ClassificationResult
import com.bookkeeper.app.core.model.TxType
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 分类跨端一致性：归一化、冻结 50 样本、全规则关键词（344 条）、user_rule 优先级、
 * 未分类/收入契约、detect_merchant 全部与 Web 金标逐项相等。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CrossEndClassifyTest {

    @Test
    fun normalizeMatchesWeb() {
        val cases = CrossEndTestSupport.golden().getJSONArray("normalize")
        for (index in 0 until cases.length()) {
            val case = cases.getJSONObject(index)
            assertEquals(
                "归一化不一致: ${case.getString("input")}",
                case.getString("expected"),
                Classify.normalize(case.getString("input")),
            )
        }
    }

    @Test
    fun classifyCasesMatchWeb() {
        val cases = CrossEndTestSupport.golden().getJSONArray("classify")
        for (index in 0 until cases.length()) {
            val case = cases.getJSONObject(index)
            val remark = case.getString("remark")
            val txType = TxType.fromWire(case.getString("tx_type"))!!
            val actual = run(remark, txType, emptyList())
            assertMatches("classify ${case.getString("id")}: $remark", case, actual)
        }
    }

    @Test
    fun allBuiltinRuleKeywordsMatchWeb() {
        val cases = CrossEndTestSupport.golden().getJSONArray("classify_keywords")
        for (index in 0 until cases.length()) {
            val case = cases.getJSONObject(index)
            val actual = run(case.getString("remark"), TxType.EXPENSE, emptyList())
            assertMatches(
                "keyword ${case.getString("keyword")} (${case.getString("style")})",
                case,
                actual,
            )
        }
    }

    @Test
    fun userRulePriorityAndAmbiguityMatchWeb() {
        val cases = CrossEndTestSupport.golden().getJSONArray("classify_user_rules")
        for (index in 0 until cases.length()) {
            val case = cases.getJSONObject(index)
            val catalog = CrossEndTestSupport.catalog()
            val rules = case.getJSONArray("user_rules")
            val userRules = (0 until rules.length()).map { ruleIndex ->
                val rule = rules.getJSONObject(ruleIndex)
                val leaf = catalog.leafByPath(rule.getString("category_path"))
                    ?: error("user rule 目标类目不存在: ${rule.getString("category_path")}")
                UserRuleMatch(rule.getString("token"), leaf.id)
            }
            val actual = run(case.getString("remark"), TxType.EXPENSE, userRules)
            assertMatches("user_rule ${case.getString("remark")}", case, actual)
        }
    }

    @Test
    fun detectMerchantMatchesWeb() {
        val cases = CrossEndTestSupport.golden().getJSONArray("detect_merchant")
        val rules = CrossEndTestSupport.rules()
        for (index in 0 until cases.length()) {
            val case = cases.getJSONObject(index)
            assertEquals(
                "detect_merchant 不一致: ${case.getString("remark")}",
                CrossEndTestSupport.nullableString(case, "expected"),
                Classify.detectMerchant(rules, case.getString("remark")),
            )
        }
    }

    private fun run(
        remark: String,
        txType: TxType,
        userRules: List<UserRuleMatch>,
    ): ClassificationResult {
        val catalog = CrossEndTestSupport.catalog()
        return Classify.classify(catalog, CrossEndTestSupport.rules(), userRules, remark, 0, txType)
    }

    private fun assertMatches(label: String, case: JSONObject, actual: ClassificationResult) {
        val expected = CrossEndTestSupport.expectedClassification(case)
        val catalog = CrossEndTestSupport.catalog()
        assertEquals("$label category_path", expected.categoryPath, catalog.pathOf(actual.categoryId))
        assertEquals("$label source", expected.source, actual.source.wire)
        assertEquals("$label hit_rule", expected.hitRule, actual.hitRule)
        assertEquals("$label is_unclassified", expected.isUnclassified, actual.isUnclassified)
    }
}

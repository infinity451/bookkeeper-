package com.bookkeeper.app.crossend

import com.bookkeeper.app.core.category.CategoryCatalog
import com.bookkeeper.app.core.classify.BuiltinRule
import com.bookkeeper.app.core.classify.BuiltinRuleRepository
import org.json.JSONObject
import org.robolectric.RuntimeEnvironment
import java.time.LocalDate

/**
 * 跨端一致性测试支撑：加载 Web 生成的金标与冻结规则。
 *
 * 金标由 `tests/self/stage6_crossend_export.py` 从 Web 冻结实现机器生成；
 * `FROZEN_CLASSIFY_SHA256` 为 Stage 1.3 冻结的 `classify.py` 哈希（见冻结基线文档），
 * 用于防止“用被改过的 Web 代码生成金标”。
 */
object CrossEndTestSupport {

    /** Stage 1-5 冻结 Web 源文件哈希（金标必须由这些文件生成）。 */
    val FROZEN_WEB_SOURCE_SHA256: Map<String, String> = mapOf(
        "app/services/amount.py" to "c6cc59c7e43b20cc5e52bc94754cb1803a710907af24a01e21edfd45c7f02dde",
        "app/services/classify.py" to "5f00aa3add0422c5d9d6ecd0567a7c12f1b55978d4760b5ad6ef8f7fc49ab4d7",
        "app/services/category.py" to "cce4d27ca5a6c981eb3942e7dcb6fe0974d1e3dc5def78825ac1709e84c48360",
        "app/services/importing.py" to "2599ec6cb368cd815deb21f9f115844a98db1a82a076f1a6c406574fd0482de7",
        "app/services/llm.py" to "ab5c1c333125f8055253bfe02521c2c24c62eb54dd73b46ddae821a525b36143",
        "app/models.py" to "101c78f66a3d457eea30fd473efdc7c5d675a4be63c06023ab176dd1b989e61f",
        "tests/self/accuracy_data.py" to "5191373d399f9f6d8a6c7fe68813de2bc18f872a21d94b2a3d6dcbbe9c8d292a",
    )

    const val FROZEN_CLASSIFY_SHA256 =
        "5f00aa3add0422c5d9d6ecd0567a7c12f1b55978d4760b5ad6ef8f7fc49ab4d7"

    val TODAY: LocalDate = LocalDate.of(2026, 9, 7)

    fun golden(): JSONObject {
        val stream = CrossEndTestSupport::class.java.classLoader!!
            .getResourceAsStream("crossend/golden.json")
            ?: error("缺少跨端金标 crossend/golden.json；请先运行 tests/self/stage6_crossend_export.py")
        return JSONObject(stream.bufferedReader(Charsets.UTF_8).use { it.readText() })
    }

    fun rules(): List<BuiltinRule> =
        BuiltinRuleRepository.load(RuntimeEnvironment.getApplication().assets)

    fun catalog(): CategoryCatalog = CategoryCatalog.fromSeedDeterministic()

    fun nullableString(json: JSONObject, key: String): String? =
        if (json.isNull(key)) null else json.getString(key)

    data class ExpectedClassification(
        val categoryPath: String?,
        val source: String,
        val hitRule: String?,
        val isUnclassified: Boolean,
    )

    fun expectedClassification(json: JSONObject): ExpectedClassification {
        val expected = json.getJSONObject("expected")
        return ExpectedClassification(
            categoryPath = nullableString(expected, "category_path"),
            source = expected.getString("source"),
            hitRule = nullableString(expected, "hit_rule"),
            isUnclassified = expected.getBoolean("is_unclassified"),
        )
    }
}

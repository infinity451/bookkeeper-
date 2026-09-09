package com.bookkeeper.app.core.classify

import com.bookkeeper.app.core.category.CategoryCatalog
import com.bookkeeper.app.core.model.ClassificationResult
import com.bookkeeper.app.core.model.ClassificationSource
import com.bookkeeper.app.core.model.TxType

/** user_rule 匹配输入（token 唯一；分类结果只依赖 token 与目标类目）。 */
data class UserRuleMatch(
    val merchantToken: String,
    val categoryId: String,
)

/**
 * 规则分类引擎（对齐 Web `app/services/classify.py`）。
 *
 * 优先级：user_rule > builtin_rule；builtin 内更长关键词优先；
 * 同优先级等长关键词命中不同类目 → 未分类（不随机）；收入不处理（契约返回）。
 * 金额参数不参与分类（保留签名，与 Web 一致）。
 */
object Classify {

    fun normalize(text: String?): String = Normalizer.normalize(text)

    fun classify(
        catalog: CategoryCatalog,
        rules: List<BuiltinRule>,
        userRules: List<UserRuleMatch>,
        remark: String?,
        amountCents: Long,
        txType: TxType,
    ): ClassificationResult {
        // 金额为将来扩展预留，当前规则仅基于备注（与 Web docstring 一致）。
        @Suppress("UNUSED_EXPRESSION")
        amountCents

        if (txType == TxType.INCOME) {
            // 契约：引擎不处理收入，is_unclassified=false（语义=引擎未处理）。
            return ClassificationResult(
                categoryId = null,
                hitRule = null,
                source = ClassificationSource.UNCLASSIFIED,
                isUnclassified = false,
            )
        }

        val norm = normalize(remark)
        if (norm.isEmpty()) {
            return unclassified(isUnclassified = true)
        }

        val userMatch = matchUserRule(userRules, norm)
        if (userMatch != null) {
            return ClassificationResult(
                categoryId = userMatch.categoryId,
                hitRule = userMatch.hitRule,
                source = ClassificationSource.USER_RULE,
                isUnclassified = false,
            )
        }

        val builtinMatch = matchBuiltin(catalog, rules, norm)
        if (builtinMatch != null) {
            return ClassificationResult(
                categoryId = builtinMatch.categoryId,
                hitRule = builtinMatch.hitRule,
                source = ClassificationSource.BUILTIN_RULE,
                isUnclassified = false,
            )
        }

        return unclassified(isUnclassified = true)
    }

    /** 从备注识别命中的内置商户（最长关键词；等长歧义返回 null）——防误学判定。 */
    fun detectMerchant(rules: List<BuiltinRule>, remark: String?): String? {
        val norm = normalize(remark)
        if (norm.isEmpty()) return null
        val hits = mutableListOf<Pair<String, String>>() // (normalized keyword, merchant)
        for (rule in rules) {
            for (keyword in rule.keywords) {
                val nk = normalize(keyword)
                if (nk.isNotEmpty() && norm.contains(nk)) hits.add(nk to rule.merchant)
            }
        }
        if (hits.isEmpty()) return null
        val maxLength = hits.maxOf { it.first.length }
        val topMerchants = hits.filter { it.first.length == maxLength }.map { it.second }
        return if (topMerchants.toSet().size == 1) topMerchants.first() else null
    }

    private fun unclassified(isUnclassified: Boolean) = ClassificationResult(
        categoryId = null,
        hitRule = null,
        source = ClassificationSource.UNCLASSIFIED,
        isUnclassified = isUnclassified,
    )

    private fun matchUserRule(
        userRules: List<UserRuleMatch>,
        norm: String,
    ): Match? {
        val matches = userRules.mapNotNull { rule ->
            val token = normalize(rule.merchantToken)
            if (token.isNotEmpty() && norm.contains(token)) Match(token, rule.categoryId) else null
        }
        if (matches.isEmpty()) return null
        return if (matches.map { it.categoryId }.toSet().size == 1) matches.first() else null
    }

    private fun matchBuiltin(
        catalog: CategoryCatalog,
        rules: List<BuiltinRule>,
        norm: String,
    ): Match? {
        val matches = mutableListOf<Match>()
        for (rule in rules) {
            if (rule.categoryPath.size != 2) continue
            val leaf = catalog.leafByName(rule.categoryPath[0], rule.categoryPath[1]) ?: continue
            for (keyword in rule.keywords) {
                val nk = normalize(keyword)
                if (nk.isNotEmpty() && norm.contains(nk)) matches.add(Match(nk, leaf.id))
            }
        }
        if (matches.isEmpty()) return null
        val maxLength = matches.maxOf { it.hitRule.length }
        val top = matches.filter { it.hitRule.length == maxLength }
        return if (top.map { it.categoryId }.toSet().size == 1) top.first() else null
    }

    private data class Match(val hitRule: String, val categoryId: String)
}

package com.bookkeeper.app.core.classify

/** 内置规则（Stage 1.3 冻结；由 `builtin_rules.json` 只读加载，不得手工修改）。 */
data class BuiltinRule(
    val merchant: String,
    val keywords: List<String>,
    val categoryPath: List<String>,
)

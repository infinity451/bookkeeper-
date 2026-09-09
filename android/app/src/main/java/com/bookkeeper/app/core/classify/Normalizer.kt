package com.bookkeeper.app.core.classify

import java.text.Normalizer as JavaNormalizer
import java.util.Locale

/**
 * 备注/关键词归一化（对齐 Web `app/services/classify.py:normalize`）。
 *
 * 步骤：NFKC（全角→半角）→ 去首尾空白 → 英文字母小写 → 常见标点统一为空格 → 连续空白压缩。
 * 该顺序与 Web 一致；跨端测试逐条比对。
 */
object Normalizer {

    // 与 Web 正则 `[,.:;!?()\[\]{}<>…—\-·。、，！？；：()【】《》“”‘’]` 等价。
    private val PUNCTUATION = Regex("[,.:;!?()\\[\\]{}<>…—\\-·。、，！？；：()【】《》“”‘’]")
    // Python `\s` 含 Unicode 空白；Kotlin 加 \p{Z} 覆盖分隔符。
    private val WHITESPACE = Regex("[\\s\\p{Z}]+")

    fun normalize(text: String?): String {
        if (text.isNullOrEmpty()) return ""
        var value = JavaNormalizer.normalize(text, JavaNormalizer.Form.NFKC)
            .trim()
            .lowercase(Locale.ROOT)
        value = PUNCTUATION.replace(value, " ")
        value = WHITESPACE.replace(value, " ")
        return value.trim()
    }
}

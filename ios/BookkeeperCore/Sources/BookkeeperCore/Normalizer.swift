// 备注/关键词归一化（对齐 Web `app/services/classify.py:normalize` 与 Android `core/classify/Normalizer.kt`）。
//
// 步骤顺序与基准**逐字一致**：NFKC（全角→半角）→ 去首尾空白 → 英文字母小写 → 常见标点统一为空格 → 连续空白压缩。
// 顺序即口径：换序会改变结果（例如先去标点再做 NFKC 会把全角标点当普通字符保留）。
// 本文件只实现 `golden.json` 的 `normalize` 分组实际覆盖的行为，不额外扩展输入规则。
import Foundation

public enum Normalizer {

    /// 与 Web 正则 `[,.:;!?()\[\]{}<>…—\-·。、，！？；：()【】《》“”‘’]` 等价的标点集合。
    ///
    /// 注意：NFKC 只把**全角 ASCII 形式**折叠为半角（`，`→`,`、`（）`→`()`），
    /// CJK 标点（`。`、`、`、`【】《》“”‘’`）不会被 NFKC 改写，因此两类都必须留在集合里。
    private static let punctuation: NSRegularExpression = {
        // 固定字面量模式；构造失败属编程错误 → 立即失败，不静默降级为"不做标点归一化"。
        try! NSRegularExpression(pattern: "[,.:;!?()\\[\\]{}<>…—\\-·。、，！？；：()【】《》“”‘’]")
    }()

    /// 与 Android `[\s\p{Z}]+` 等价的空白集合（Java 的 `\s` 不含 Unicode 分隔符，故显式补 `\p{Z}`）。
    private static let whitespace: NSRegularExpression = {
        try! NSRegularExpression(pattern: "[\\s\\p{Z}]+")
    }()

    /// 归一化备注/关键词。`nil` 或空串 → 空串（与 Web `if not text: return ""` 一致）。
    public static func normalize(_ text: String?) -> String {
        guard let text, !text.isEmpty else { return "" }
        var value = text
            // NFKC：全角字母/数字/标点 → 半角。
            .precomposedStringWithCompatibilityMapping
            .trimmingCharacters(in: .whitespacesAndNewlines)
            .lowercased()
        value = replacing(punctuation, in: value, with: " ")
        value = replacing(whitespace, in: value, with: " ")
        return value.trimmingCharacters(in: .whitespacesAndNewlines)
    }

    private static func replacing(_ regex: NSRegularExpression, in text: String, with template: String) -> String {
        regex.stringByReplacingMatches(
            in: text,
            options: [],
            range: NSRange(text.startIndex..<text.endIndex, in: text),
            withTemplate: template
        )
    }
}

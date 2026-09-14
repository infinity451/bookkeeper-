// 自然语言金额确定性解析（对齐 Web `app/services/llm.py:parse_amount_from_text` 与
// Android `core/money/NaturalLanguageAmountParser.kt`）。
//
// 冻结口径：只有出现**恰一个唯一金额**才返回分；无金额 / 歧义 / 超两位小数 / 角分口语 → nil（进澄清，不猜）。
// 金额是本地确定性解析的权威结果，AI 不得生成或修改金额。
// 本文件只做金额抽取，不涉及日期、分类、方向判断。
import Foundation

public enum NaturalLanguageAmountParser {

    /// 金额数字 token：前后不得是数字/小数点（防 `"30.555"` 截出 `"555"`）；
    /// 可选 `¥`/`￥` 前缀；`\p{Nd}` 覆盖全角等 Unicode 十进制数字（与 Android 一致）。
    private static let tokenForm: NSRegularExpression = {
        try! NSRegularExpression(pattern: "(?<![\\p{Nd}.])([¥￥])?(\\p{Nd}+(?:\\.\\p{Nd}{1,2})?)(?!\\p{Nd})")
    }()

    /// 金额单位；**必须锚定 tail 起点**（与 Python `_UNIT_RE.match(tail)` / Android `matchAt(tail, 0)` 一致）。
    /// 分支顺序保持基准原样（`块` 在 `块钱` 之前）：`"30块钱"` 命中的是 `块`。
    private static let unitForm: NSRegularExpression = {
        try! NSRegularExpression(pattern: "\\s*(元|块|块钱|角)")
    }()

    /// 从文本解析唯一金额（分）；无法唯一确定时返回 nil。
    public static func parseAmountFromText(_ text: String) -> Cents? {
        var cents = Set<Cents>()
        let fullRange = NSRange(text.startIndex..<text.endIndex, in: text)

        for match in tokenForm.matches(in: text, options: [], range: fullRange) {
            guard let matchRange = Range(match.range, in: text) else { return nil }
            let prefix = group(match, 1, in: text)
            guard let number = group(match, 2, in: text) else { return nil }

            // tail = 该 token 之后的原文（单位、日期等都在这里面判定）。
            let tail = String(text[matchRange.upperBound...])
            let unit: String?
            let afterUnit: String
            if let unitMatch = unmatchedAtStart(unitForm, in: tail),
               let unitRange = Range(unitMatch.range, in: tail) {
                unit = group(unitMatch, 1, in: tail)
                afterUnit = String(tail[unitRange.upperBound...])
            } else {
                unit = nil
                afterUnit = tail
            }

            // 角分口语：单位后**紧邻** ASCII 数字（如 "30块5"）→ 整句歧义。
            // 空格分隔的独立数字串（如 "30 块 5"、"35元 2026-09-05"）不算歧义。
            if unit != nil, let first = afterUnit.first, isASCIIDigit(first) {
                return nil
            }

            let parts = number.split(separator: ".", maxSplits: 1, omittingEmptySubsequences: false)
            let wholePart = String(parts[0])
            let fractionPart = parts.count > 1 ? String(parts[1]) : ""

            // 裸整数（如 "3个人"）不是金额：既无前缀、又无小数、又无单位 → 跳过。
            if prefix == nil, fractionPart.isEmpty, unit == nil { continue }

            if unit == "角" {
                if !fractionPart.isEmpty { return nil }  // "5角5" 之类：角后带小数 → 不猜
                guard let whole = unicodeDigitsToCents(wholePart),
                      let value = multiplied(whole, by: 10)
                else { return nil }
                cents.insert(value)
            } else {
                // 缺小数位按 0 补足两位（"30元" → 30.00 元）。
                // `padEnd(2, "0")` 的等价实现（正则已保证小数位为 1 或 2 位）。
                let fractionPadded: String = fractionPart.isEmpty ? "00" : String((fractionPart + "0").prefix(2))
                guard let whole = unicodeDigitsToCents(wholePart),
                      let fraction = unicodeDigitsToCents(String(fractionPadded)),
                      let value = multiplied(whole, by: 100, adding: fraction)
                else { return nil }
                cents.insert(value)
            }
        }

        // 恰一个唯一金额才返回（多个不同金额 = 歧义）。
        return cents.count == 1 ? cents.first : nil
    }

    /// 匹配**起点锚定**于字符串开头的模式（Python `re.match` / Kotlin `matchAt(…, 0)` 的等价语义）。
    private static func unmatchedAtStart(_ regex: NSRegularExpression, in text: String) -> NSTextCheckingResult? {
        guard let match = regex.firstMatch(
            in: text,
            options: [],
            range: NSRange(text.startIndex..<text.endIndex, in: text)
        ) else { return nil }
        return match.range.location == 0 ? match : nil
    }

    /// 取第 `index` 个捕获组文本；未参与匹配（`NSNotFound`）→ nil。
    private static func group(_ match: NSTextCheckingResult, _ index: Int, in text: String) -> String? {
        guard index < match.numberOfRanges else { return nil }
        let range = match.range(at: index)
        guard range.location != NSNotFound, let swiftRange = Range(range, in: text) else { return nil }
        return String(text[swiftRange])
    }

    /// Unicode 十进制数字串 → 分值（与 Java `Character.digit(ch, 10)` 等价；非数字即拒绝）。
    private static func unicodeDigitsToCents(_ value: String) -> Cents? {
        var digits = String()
        digits.reserveCapacity(value.count)
        for character in value {
            guard let digit = character.wholeNumberValue, (0...9).contains(digit) else { return nil }
            digits.append(String(digit))
        }
        return Cents(digits)
    }

    /// 整数乘法（溢出即拒绝，不静默回绕）。
    private static func multiplied(_ value: Cents, by multiplier: Cents, adding addend: Cents = 0) -> Cents? {
        let (product, productOverflow) = value.multipliedReportingOverflow(by: multiplier)
        if productOverflow { return nil }
        let (sum, sumOverflow) = product.addingReportingOverflow(addend)
        if sumOverflow { return nil }
        return sum
    }

    /// 仅 ASCII `0`-`9`（与基准 `startswith(tuple("0123456789"))` 一致；全角数字不算"紧邻口语"）。
    private static func isASCIIDigit(_ character: Character) -> Bool {
        character.isASCII && character.isNumber
    }
}

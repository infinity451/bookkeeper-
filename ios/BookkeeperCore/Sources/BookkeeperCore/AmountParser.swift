// 手动/表单金额解析（对齐 Web `app/services/amount.py:parse_amount_to_cents` 与 Android `core/money/AmountParser.kt`）。
//
// 死规矩（跨端冻结口径）：最多两位小数、结果必须 > 0；超位/负号/非法字符**直接拒绝**，不静默舍入、不当成 0。
// 金额一律整数分（`Cents` = Int64），不用浮点做账。
import Foundation

/// 待解析金额的取值形态（对应金标 `value_type`：str/int/double/bool/null）。
///
/// 之所以显式建模而不是直接吃 `Any?`：基准的取值语义来自 Python `str(value or "")`
/// （`None`/`False`/`0`/`0.0`/`""` 一律视为空串，`True` 视为 `"True"`），
/// 用类型把这条语义钉死，避免 Swift 侧各调用点各写一套。
public enum AmountInput: Sendable, Equatable {
    case text(String)
    case integer(Int64)
    case decimal(Double)
    case boolean(Bool)
    case none
}

/// 金额解析失败原因（跨端只比较"接受/拒绝"，不比较文案；文案仅供本端定位）。
public enum AmountParseError: Error, Equatable {
    case empty
    case signed
    case malformed
    case outOfRange
    case notPositive
}

public enum AmountParser {

    /// 全角 → 半角映射（与 Web `_FULL_TO_HALF` 逐字符一致：数字、小数点、逗号、全角空格）。
    private static let fullWidth: [Character] = Array("０１２３４５６７８９．，　")
    private static let halfWidth: [Character] = Array("0123456789., ")

    /// 「非负整数 + 可选最多两位小数」。
    ///
    /// 用 `\A…\z`（而非 `^…$`）做**整串**判定：ICU 的 `$` 允许在结尾换行符之前匹配，
    /// 那样 `"10\n"` 会被当成合法金额；Android 侧 `Regex.matches()` 是整串语义，这里与之对齐。
    /// 数字限定 ASCII `[0-9]`（与 Android `\d` 的默认语义一致；全角数字已在 `normalize` 里折叠）。
    private static let amountForm: NSRegularExpression = {
        try! NSRegularExpression(pattern: "\\A[0-9]+(?:\\.[0-9]{1,2})?\\z")
    }()

    /// 归一化金额文本：全角转半角 → 去首尾空白 → 去千分位逗号。
    public static func normalize(_ text: String) -> String {
        var output = String()
        output.reserveCapacity(text.count)
        for character in text {
            if let index = fullWidth.firstIndex(of: character) {
                output.append(halfWidth[index])
            } else {
                output.append(character)
            }
        }
        return output
            .trimmingCharacters(in: .whitespacesAndNewlines)
            .replacingOccurrences(of: ",", with: "")
    }

    /// 模拟 Python `str(value or "")` 的取值语义（基准与本端必须逐项一致）。
    public static func pythonStringValue(_ value: AmountInput) -> String {
        switch value {
        case .none:
            return ""
        case .text(let text):
            return text.isEmpty ? "" : text
        case .integer(let number):
            return number == 0 ? "" : String(number)
        case .decimal(let number):
            return number == 0 ? "" : String(number)
        case .boolean(let flag):
            return flag ? "True" : ""
        }
    }

    /// 解析金额（元）为整数分；非法输入抛错（不静默舍入、不返回 0）。
    public static func parse(_ value: AmountInput) throws -> Cents {
        let text = normalize(pythonStringValue(value))
        if text.isEmpty { throw AmountParseError.empty }
        if text.hasPrefix("-") || text.hasPrefix("+") || text.contains("+") { throw AmountParseError.signed }
        guard isAmountForm(text) else { throw AmountParseError.malformed }

        let cents: Cents
        if text.contains(".") {
            let parts = text.split(separator: ".", maxSplits: 1, omittingEmptySubsequences: false)
            guard parts.count == 2,
                  let whole = Cents(String(parts[0])),
                  let fraction = fractionalCents(String(parts[1]))
            else { throw AmountParseError.outOfRange }
            cents = try multiply(whole, 100, adding: fraction)
        } else {
            guard let whole = Cents(text) else { throw AmountParseError.outOfRange }
            cents = try multiply(whole, 100, adding: 0)
        }

        if cents <= 0 { throw AmountParseError.notPositive }
        return cents
    }

    /// 小数部分转分：1 位补足 2 位（`"5"` → 50 分），2 位直接用。
    private static func fractionalCents(_ fraction: String) -> Cents? {
        switch fraction.count {
        case 1: return Cents(fraction + "0")
        case 2: return Cents(fraction)
        default: return nil
        }
    }

    /// `whole * multiplier + addend`，溢出即拒绝（与 Android `toLongOrNull()` 的"超范围即失败"语义一致）。
    private static func multiply(_ whole: Cents, _ multiplier: Cents, adding addend: Cents) throws -> Cents {
        let (product, productOverflow) = whole.multipliedReportingOverflow(by: multiplier)
        if productOverflow { throw AmountParseError.outOfRange }
        let (sum, sumOverflow) = product.addingReportingOverflow(addend)
        if sumOverflow { throw AmountParseError.outOfRange }
        return sum
    }

    private static func isAmountForm(_ text: String) -> Bool {
        amountForm.firstMatch(
            in: text,
            options: [],
            range: NSRange(text.startIndex..<text.endIndex, in: text)
        ) != nil
    }
}

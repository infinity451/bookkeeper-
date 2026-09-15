// 日期确定性解析（对齐 Web `app/services/llm.py:parse_date_from_text` 与 Android `core/date/DateParser.kt`）。
//
// 冻结口径（宁缺勿错）：
// - 出现"周几/星期X/礼拜X"且无上下文 → ambiguous（**最先判定**，直接返回）；
// - 显式日期（`yyyy-MM-dd` / `M月D日` / `M/D`）与相对日期（今天/昨天/明天/…）取**去重后的日期集合**；
// - 集合为空 → (nil, false)：调用方按"默认今天"处理；恰好一个 → 返回该日；多个不同日期 → (nil, true) 澄清。
// 本文件只做日期解析，不涉及金额、分类、方向判断。
import Foundation

public enum DateParser {

    /// 周几/星期/礼拜：无"本周/下周"限定即无法唯一确定 → 必须澄清。
    private static let weekdayForm: NSRegularExpression = {
        try! NSRegularExpression(pattern: "周[一二三四五六日天]|星期[一二三四五六日天]|礼拜[一二三四五六日天]")
    }()

    /// 绝对日期 `yyyy-MM-dd`（`\p{Nd}` 覆盖全角等 Unicode 十进制数字，与 Web `\d` / Android 一致）。
    private static let absoluteForm: NSRegularExpression = {
        try! NSRegularExpression(pattern: "(\\p{Nd}{4})-(\\p{Nd}{1,2})-(\\p{Nd}{1,2})")
    }()

    /// 中文/斜线日期 `M月D日`、`M/D`（`日`/`号` 可省略；年份取 `today` 的年份）。
    private static let chineseForm: NSRegularExpression = {
        try! NSRegularExpression(pattern: "(\\p{Nd}{1,2})[月/](\\p{Nd}{1,2})[日号]?")
    }()

    /// 相对日期词 → 相对 `today` 的天数偏移（顺序与 Web dict / Android LinkedHashMap 一致）。
    private static let relativeWords: [(word: String, delta: Int)] = [
        ("今天", 0), ("今日", 0),
        ("昨天", -1), ("昨日", -1),
        ("明天", 1), ("明日", 1),
        ("前天", -2), ("后天", 2),
    ]

    /// 解析文本中的日期。
    ///
    /// - `date == nil && ambiguous == false`：文本没有日期词（调用方默认今天）；
    /// - `date == nil && ambiguous == true`：无法唯一确定（周几无上下文 / 多个不同日期）→ 澄清，不猜。
    public static func parse(_ text: String, today: LocalDate) -> DateParseResult {
        let fullRange = NSRange(text.startIndex..<text.endIndex, in: text)
        if weekdayForm.firstMatch(in: text, options: [], range: fullRange) != nil {
            return DateParseResult(date: nil, ambiguous: true)
        }

        var found = Set<LocalDate>()

        for match in absoluteForm.matches(in: text, options: [], range: fullRange) {
            guard let year = number(match, 1, in: text),
                  let month = number(match, 2, in: text),
                  let day = number(match, 3, in: text)
            else { continue }
            if let date = makeDate(year: year, month: month, day: day) { found.insert(date) }
        }

        for match in chineseForm.matches(in: text, options: [], range: fullRange) {
            guard let month = number(match, 1, in: text),
                  let day = number(match, 2, in: text)
            else { continue }
            if let date = makeDate(year: today.year, month: month, day: day) { found.insert(date) }
        }

        for entry in relativeWords where text.contains(entry.word) {
            found.insert(today.adding(days: entry.delta))
        }

        switch found.count {
        case 0: return DateParseResult(date: nil, ambiguous: false)
        case 1: return DateParseResult(date: found.first, ambiguous: false)
        default: return DateParseResult(date: nil, ambiguous: true)
        }
    }

    /// 严格日期构造：年份 1...9999、月 1...12、日 1...当月天数（含闰年）。
    /// 与 Web `datetime.date(...)` 的有效性口径一致（非法组合返回 nil，不静默纠正成月末）。
    private static func makeDate(year: Int, month: Int, day: Int) -> LocalDate? {
        guard (1...9999).contains(year), (1...12).contains(month) else { return nil }
        let candidate = LocalDate(year: year, month: month, day: day)
        guard day >= 1, day <= candidate.daysInMonth else { return nil }
        return candidate
    }

    /// 取捕获组的 Unicode 十进制数字值；非十进制数字（理论上不会出现）→ nil。
    private static func number(_ match: NSTextCheckingResult, _ index: Int, in text: String) -> Int? {
        guard index < match.numberOfRanges else { return nil }
        let range = match.range(at: index)
        guard range.location != NSNotFound, let swiftRange = Range(range, in: text) else { return nil }
        var digits = String()
        digits.reserveCapacity(text[swiftRange].count)
        for character in text[swiftRange] {
            guard let digit = character.wholeNumberValue, (0...9).contains(digit) else { return nil }
            digits.append(String(digit))
        }
        return Int(digits)
    }
}

// 自然语言查账（口径严格对齐 Web `app/services/ask.py` 与 Android `core/ask/AskService.kt`）。
//
// 链路：问句 → LLM 只给 {intent, time_type} 枚举 → 本地确定性解析 N/日期/起止范围/类目 →
// 本地账本确定性聚合 → 四态结果（ok / clarify / unsupported / error）。
//
// 纪律（冻结口径，不得自行更改）：
// - LLM 输出越界（非法枚举/缺失）→ **澄清**，绝不猜；通道错误（unconfigured/unavailable/timeout/bad_response）→ error；
// - 本地时间解析与 LLM 时间类型**交叉校验**，不一致 → 澄清（不答非所问）；
// - 类目必须落回当前冻结类目树；方向冲突/多候选/跨方向同名 → 澄清（宁缺勿错）；
// - 金额（整数分）与笔数只由本地查询聚合产出；本流程**不写库**；
// - 不支持意图（预算/预测/建议等）→ unsupported（明确拒绝，不编造）。
//
// 与基准的实现差异（仅两条，均不可由冻结样本触发，如实标注）：
// ① 正则里的数字类用 ASCII `[0-9]`（对齐 Android `\d`）；Web 的 Python `\d` 会额外接受 Unicode 数字；
// ② 非法月份（如"13月"）Web 在该输入上会抛异常（无冻结行为），Android 与本实现选择**澄清而非崩溃**。
import Foundation

public enum AskService {

    // 澄清文案（逐字对齐基准，跨端只比较这些字符串）
    static let clarifyEmpty = "请描述你想查的内容，如：本月支出了多少"
    static let clarifyNotUnderstood = "没能理解你想查什么，请换个说法"
    static let clarifyNoIntent = "没能理解你想查什么，请换个说法（如：本月支出了多少）"
    static let clarifyNoTime = "没能确定查询的时间范围，请说明（如：本月 / 上月 / 近 7 天 / 2026-03）"
    static let clarifyTimeMismatch = "时间范围没看明白，请明确（如：本月 / 上月 / 近 7 天 / 指定起止日期）"
    static let unsupportedReason = "预算/预测/建议类问题暂不支持（预算属后续阶段），仅支持查账事实"

    private static let thisMonthWords = ["这个月", "本月", "这月"]
    private static let lastMonthWords = ["上个月", "上月"]
    private static let todayWords = ["今天", "今日"]
    private static let relativeDays: [(word: String, delta: Int)] = [
        ("昨天", -1), ("昨日", -1), ("前天", -2), ("明天", 1), ("后天", 2),
    ]
    private static let chineseNumbers: [String: Int] = [
        "一": 1, "二": 2, "两": 2, "三": 3, "四": 4, "五": 5,
        "六": 6, "七": 7, "八": 8, "九": 9, "十": 10,
    ]
    private static let weekDays: [(word: String, days: Int)] = [
        ("近一周", 7), ("近两周", 14), ("最近一周", 7), ("最近两周", 14), ("这一周", 7),
    ]
    private static let todayAliases: Set<String> = ["今天", "今日", "现在", "至今", "目前"]
    private static let rangeSeparators = ["到", "至", "～", "~", "—", "－"]

    // 正则（数字类一律 ASCII，与 Android 一致）
    private static let nDaysForm = try! NSRegularExpression(
        pattern: "(?:近|最近|过去|这)\\s*([0-9]+|[一二两三四五六七八九十]+)\\s*天"
    )
    private static let absoluteDateForm = try! NSRegularExpression(
        pattern: "([0-9]{4})[-/年]([0-9]{1,2})[-/月]([0-9]{1,2})[日号]?"
    )
    private static let absoluteMonthForm = try! NSRegularExpression(
        pattern: "([0-9]{4})[-/年]([0-9]{1,2})"
    )
    private static let bareMonthForm = try! NSRegularExpression(
        pattern: "(?<![0-9月])([0-9]{1,2})月"
    )
    private static let chineseDateForm = try! NSRegularExpression(
        pattern: "([0-9]{1,2})月([0-9]{1,2})[日号]?"
    )
    private static let bareDayForm = try! NSRegularExpression(
        pattern: "(?:^|[^0-9])([0-9]{1,2})[日号]$"
    )
    private static let rangePunctuationForm = try! NSRegularExpression(pattern: "[，。；,!?？]")
    private static let tokenPrefixForm = try! NSRegularExpression(pattern: "^(从|自)")
    private static let monthFollowedByDayForm = try! NSRegularExpression(pattern: "^-([0-9]{1,2})")

    // MARK: - 主流程

    /// 一句中文查账问句 → 确定性查询结果（**不写库**）。
    ///
    /// - Parameters:
    ///   - text: 用户问句（LLM 只用于识别 {intent, time_type}，越界即澄清）。
    ///   - today: 参考日期（测试注入固定值保证确定性）。
    ///   - intentClient: 意图通道（生产 = Gateway / 用户 Key 直连；测试注入打桩）。
    ///   - trace: 是否附 `trace`（诊断用：LLM 枚举 + 本地时间/类目解析结果）。
    public static func ask(
        dao: LedgerDao,
        catalog: CategoryCatalog,
        text: String,
        today: LocalDate,
        intentClient: AskIntentClient,
        trace: Bool = false
    ) throws -> AskResult {
        let question = text.trimmingCharacters(in: .whitespacesAndNewlines)
        if question.isEmpty { return clarify(clarifyEmpty, intent: nil, timeType: nil) }

        let outcome = intentClient.intent(text: question)
        let intent: AskIntent?
        let timeType: AskTimeType?
        switch outcome {
        case .failure(let code, let message):
            return AskResult(status: "error", intent: nil, timeType: nil, errorCode: code, error: message)
        case .badResponse:
            return clarify(clarifyNotUnderstood, intent: nil, timeType: nil)
        case .ok(let resolvedIntent, let resolvedTimeType):
            intent = resolvedIntent
            timeType = resolvedTimeType
        }

        guard let intent else { return clarify(clarifyNoIntent, intent: nil, timeType: timeType) }
        if intent == .unsupported {
            return AskResult(status: "unsupported", intent: .unsupported, timeType: nil, reason: unsupportedReason)
        }
        guard let timeType, timeType != .unsupported else {
            return clarify(clarifyNoTime, intent: intent, timeType: timeType)
        }

        guard let spec = resolveTime(text: question, today: today, llmTimeType: timeType) else {
            return clarify(clarifyNoTime, intent: intent, timeType: timeType)
        }
        if spec.type != timeType {
            return clarify(clarifyTimeMismatch, intent: intent, timeType: timeType)
        }

        let category = resolveCategory(catalog: catalog, text: question, direction: intent.direction)
        if let reason = category.reason {
            return clarify(reason, intent: intent, timeType: timeType)
        }

        // 账务事实：只由本地查询聚合（金额整数分；不写库）。
        // DAO 读取失败属基础设施错误（不属于四态），向调用方抛出（Android 侧为未受检异常）。
        let rows = try dao.transactions().filter { $0.txDate >= spec.from && $0.txDate <= spec.to }
        let scoped: [TransactionRecord]
        if let leafIds = category.leafIds {
            let allowed = Set(leafIds)
            scoped = rows.filter { allowed.contains($0.categoryId) }
        } else {
            scoped = rows
        }
        let expenseTotal = scoped.filter { $0.txType == .expense }.reduce(Cents(0)) { $0 + $1.amountCents }
        let incomeTotal = scoped.filter { $0.txType == .income }.reduce(Cents(0)) { $0 + $1.amountCents }

        let amountCents: Cents?
        switch intent {
        case .expenseTotal: amountCents = expenseTotal
        case .incomeTotal: amountCents = incomeTotal
        case .balance: amountCents = incomeTotal - expenseTotal
        default: amountCents = nil
        }
        let count = intent == .count ? scoped.count : nil
        let result = AskResult(
            status: "ok",
            intent: intent,
            timeType: timeType,
            periodFrom: spec.from.description,
            periodTo: spec.to.description,
            categoryName: category.name,
            amountCents: amountCents,
            count: count
        )
        if trace {
            return AskResult(
                status: "ok", intent: intent, timeType: timeType,
                periodFrom: spec.from.description, periodTo: spec.to.description,
                categoryName: category.name, amountCents: amountCents, count: count,
                trace: AskTrace(
                    intent: intent.rawValue,
                    timeType: timeType.rawValue,
                    localType: spec.type.rawValue,
                    from: spec.from.description,
                    to: spec.to.description,
                    category: category.name
                )
            )
        }
        return result
    }

    private static func clarify(_ question: String, intent: AskIntent?, timeType: AskTimeType?) -> AskResult {
        AskResult(status: "clarify", intent: intent, timeType: timeType, question: question)
    }

    // MARK: - 本地确定性时间解析

    struct TimeSpec: Equatable {
        let type: AskTimeType
        let from: LocalDate
        let to: LocalDate
    }

    private struct TimeCandidate {
        let type: AskTimeType
        var days: Int?
        var yearMonth: (year: Int, month: Int)?
    }

    /// 本地时间窗口（与 LLM 声明的类型交叉校验；返回 nil → 澄清）。
    static func resolveTime(text: String, today: LocalDate, llmTimeType: AskTimeType) -> TimeSpec? {
        var candidates: [TimeCandidate] = []
        if thisMonthWords.contains(where: { text.contains($0) }) {
            candidates.append(TimeCandidate(type: .thisMonth))
        }
        if lastMonthWords.contains(where: { text.contains($0) }) {
            candidates.append(TimeCandidate(type: .lastMonth))
        }
        if todayWords.contains(where: { text.contains($0) }) {
            candidates.append(TimeCandidate(type: .today))
        }
        if let days = parseNDays(text) {
            candidates.append(TimeCandidate(type: .recentDays, days: days))
        }
        for yearMonth in monthCandidates(text: text, today: today) {
            candidates.append(TimeCandidate(type: .month, yearMonth: yearMonth))
        }

        if llmTimeType == .range {
            if !candidates.isEmpty { return nil }          // 与其它时间表达混杂 → 澄清
            guard let range = parseRange(text: text, today: today) else { return nil }
            let end = range.to > today ? today : range.to  // 上界截到 today
            return TimeSpec(type: .range, from: range.from, to: end)
        }
        guard candidates.count == 1 else { return nil }    // 无 / 多个不同时间表达 → 澄清
        let candidate = candidates[0]

        switch candidate.type {
        case .thisMonth:
            return TimeSpec(type: .thisMonth, from: LocalDate(year: today.year, month: today.month, day: 1), to: today)
        case .lastMonth:
            let year = today.month > 1 ? today.year : today.year - 1
            let month = today.month > 1 ? today.month - 1 : 12
            let end = lastDayOf(year: year, month: month)
            return TimeSpec(type: .lastMonth, from: LocalDate(year: year, month: month, day: 1),
                            to: end > today ? today : end)
        case .today:
            return TimeSpec(type: .today, from: today, to: today)
        case .recentDays:
            guard let days = candidate.days else { return nil }
            return TimeSpec(type: .recentDays, from: today.adding(days: -(days - 1)), to: today)
        case .month:
            guard let yearMonth = candidate.yearMonth else { return nil }
            // 非法月份（如"13月"）→ 澄清（不崩溃）；与 Android 口径一致。
            guard (1...12).contains(yearMonth.month) else { return nil }
            let start = LocalDate(year: yearMonth.year, month: yearMonth.month, day: 1)
            let end = lastDayOf(year: yearMonth.year, month: yearMonth.month)
            return TimeSpec(type: .month, from: start, to: end > today ? today : end)
        default:
            return nil
        }
    }

    /// "近 N 天" 的 N（阿拉伯或常见汉字数字；一周/两周词表）；无/无法确定 → nil（澄清）。
    static func parseNDays(_ text: String) -> Int? {
        if let match = nDaysForm.firstMatch(in: text, range: fullRange(text)),
           let token = group(match, 1, in: text) {
            let value = Int(token) ?? chineseNumbers[token]
            return (value ?? 0) > 0 ? value : nil
        }
        for entry in weekDays where text.contains(entry.word) {
            return entry.days
        }
        return nil
    }

    /// 时间端点 token → 日期：相对日 / 今天类词 / 绝对日期 / 中文 M月D日；不可解析 → nil。
    static func dateFromToken(_ token: String, today: LocalDate) -> LocalDate? {
        let value = token.trimmingCharacters(in: .whitespacesAndNewlines)
        if value.isEmpty { return nil }
        for entry in relativeDays where value.hasPrefix(entry.word) {
            return today.adding(days: entry.delta)
        }
        if todayAliases.contains(value) { return today }
        if let match = absoluteDateForm.firstMatch(in: value, range: fullRange(value)),
           let year = intGroup(match, 1, in: value), let month = intGroup(match, 2, in: value),
           let day = intGroup(match, 3, in: value), isValidDate(year: year, month: month, day: day) {
            return LocalDate(year: year, month: month, day: day)
        }
        if let match = chineseDateForm.firstMatch(in: value, range: fullRange(value)),
           let month = intGroup(match, 1, in: value), let day = intGroup(match, 2, in: value),
           isValidDate(year: today.year, month: month, day: day) {
            return LocalDate(year: today.year, month: month, day: day)
        }
        return nil
    }

    /// 起止端点（`从 A 到 B` / `A 至 B` / `A~B`）：两端都须本地确定、且不颠倒；否则 nil → 澄清。
    static func parseRange(text: String, today: LocalDate) -> (from: LocalDate, to: LocalDate)? {
        var index: String.Index?
        var separator = ""
        for candidate in rangeSeparators {
            if let found = text.range(of: candidate) {
                index = found.lowerBound
                separator = candidate
                break
            }
        }
        guard let index else { return nil }
        var left = String(text[text.startIndex..<index]).trimmingCharacters(in: .whitespacesAndNewlines)
        var right = String(text[text.index(index, offsetBy: separator.count)...])
            .trimmingCharacters(in: .whitespacesAndNewlines)
        if let cut = rangePunctuationForm.firstMatch(in: right, range: fullRange(right)),
           let cutRange = Range(cut.range, in: right) {
            right = String(right[right.startIndex..<cutRange.lowerBound])
        }
        if let prefix = tokenPrefixForm.firstMatch(in: left, range: fullRange(left)),
           let prefixRange = Range(prefix.range, in: left) {
            left = String(left[prefixRange.upperBound...]).trimmingCharacters(in: .whitespacesAndNewlines)
        }
        if left.isEmpty || right.isEmpty { return nil }

        guard let start = dateFromToken(left, today: today) else { return nil }
        var end = dateFromToken(right, today: today)
        if end == nil, let bareDay = bareDayForm.firstMatch(in: right, range: fullRange(right)),
           let day = intGroup(bareDay, 1, in: right),
           isValidDate(year: start.year, month: start.month, day: day) {
            end = LocalDate(year: start.year, month: start.month, day: day)
        }
        guard let resolvedEnd = end else { return nil }
        if resolvedEnd < start { return nil }   // 起止颠倒 → 澄清
        return (start, resolvedEnd)
    }

    /// 指定月候选：绝对 `YYYY[-/年]M`（排除完整日期）优先；否则独立 `M月`（取 today 年）。
    static func monthCandidates(text: String, today: LocalDate) -> [(year: Int, month: Int)] {
        var result: [(year: Int, month: Int)] = []
        for match in absoluteMonthForm.matches(in: text, range: fullRange(text)) {
            guard let matchRange = Range(match.range, in: text) else { continue }
            let rest = String(text[matchRange.upperBound...])
            if monthFollowedByDayForm.firstMatch(in: rest, range: fullRange(rest)) != nil { continue }
            guard let year = intGroup(match, 1, in: text), let month = intGroup(match, 2, in: text) else { continue }
            if (1...12).contains(month) { result.append((year, month)) }
        }
        if result.isEmpty {
            for match in bareMonthForm.matches(in: text, range: fullRange(text)) {
                guard let month = intGroup(match, 1, in: text) else { continue }
                result.append((today.year, month))
            }
        }
        return result
    }

    // MARK: - 类目本地解析（映射并校验到冻结树）

    struct CategoryResolution: Equatable {
        let leafIds: [String]?
        let name: String?
        let reason: String?
    }

    /// 按冻结树匹配原句类目名（本地权威）：长名覆盖短名；方向冲突/多候选 → 澄清。
    static func resolveCategory(catalog: CategoryCatalog, text: String, direction: CategoryKind?) -> CategoryResolution {
        // 节点次序与基准一致（每个一级类目随后是其叶子），只影响"多候选/方向冲突"提示文案的排序。
        var orderedNames: [(name: String, nodes: [CategoryNode])] = []
        for top in catalog.tops {
            for node in [top] + catalog.leavesOf(topId: top.id) {
                if let index = orderedNames.firstIndex(where: { $0.name == node.name }) {
                    orderedNames[index].nodes.append(node)
                } else {
                    orderedNames.append((name: node.name, nodes: [node]))
                }
            }
        }

        let hits = orderedNames.enumerated().filter { !$0.element.name.isEmpty && text.contains($0.element.name) }
        if hits.isEmpty { return CategoryResolution(leafIds: nil, name: nil, reason: nil) }

        // 长名覆盖短名（如「红包礼金」覆盖其子串「红包」）；同长度保持原次序（稳定排序）。
        let sorted = hits.sorted { lhs, rhs in
            lhs.element.name.count == rhs.element.name.count
                ? lhs.offset < rhs.offset
                : lhs.element.name.count > rhs.element.name.count
        }
        var kept: [(name: String, nodes: [CategoryNode])] = []
        for entry in sorted {
            let name = entry.element.name
            // 长名覆盖短名：若已被保留的（更长）名称包含当前名称，则当前命中丢弃。
            if kept.contains(where: { $0.name != name && $0.name.contains(name) }) { continue }
            kept.append(entry.element)
        }
        let originalNames = kept.map { $0.name }

        var filtered = kept
        if let direction {
            filtered = kept
                .map { (name: $0.name, nodes: $0.nodes.filter { $0.kind == direction }) }
                .filter { !$0.nodes.isEmpty }
            if filtered.isEmpty {
                let shown = originalNames.prefix(2).joined(separator: "、")
                return CategoryResolution(leafIds: nil, name: nil,
                                          reason: "“\(shown)”与本次查询的收支方向不一致，请确认类目")
            }
        }
        if filtered.count > 1 {
            let shown = filtered.prefix(2).map { $0.name }.joined(separator: "、")
            return CategoryResolution(leafIds: nil, name: nil,
                                      reason: "“\(shown)”同时指向多个类目，请明确要查哪一个")
        }

        let match = filtered[0]
        var leafIds: [String] = []
        for node in match.nodes {
            if node.parentId == nil {
                leafIds.append(contentsOf: catalog.leavesOf(topId: node.id).map { $0.id })
            } else {
                leafIds.append(node.id)
            }
        }
        if leafIds.isEmpty {
            return CategoryResolution(leafIds: nil, name: nil, reason: "类目“\(match.name)”没有可统计的叶子类目")
        }
        return CategoryResolution(leafIds: leafIds, name: match.name, reason: nil)
    }

    // MARK: - 内部工具

    private static func lastDayOf(year: Int, month: Int) -> LocalDate {
        let nextYear = month == 12 ? year + 1 : year
        let nextMonth = month == 12 ? 1 : month + 1
        return LocalDate(year: nextYear, month: nextMonth, day: 1).adding(days: -1)
    }

    /// 日期有效性（与 Python/Java 的日历一致；非法组合 → false，不静默纠正）。
    private static func isValidDate(year: Int, month: Int, day: Int) -> Bool {
        guard (1...9999).contains(year), (1...12).contains(month), day >= 1 else { return false }
        return day <= LocalDate(year: year, month: month, day: 1).daysInMonth
    }

    private static func fullRange(_ text: String) -> NSRange {
        NSRange(text.startIndex..<text.endIndex, in: text)
    }

    private static func group(_ match: NSTextCheckingResult, _ index: Int, in text: String) -> String? {
        guard index < match.numberOfRanges else { return nil }
        let range = match.range(at: index)
        guard range.location != NSNotFound, let swiftRange = Range(range, in: text) else { return nil }
        return String(text[swiftRange])
    }

    private static func intGroup(_ match: NSTextCheckingResult, _ index: Int, in text: String) -> Int? {
        guard let value = group(match, index, in: text) else { return nil }
        return Int(value)
    }
}

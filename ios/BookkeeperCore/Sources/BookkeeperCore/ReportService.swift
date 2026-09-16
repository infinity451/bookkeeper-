// 月报 + 异常提醒（确定性聚合；口径严格对齐 Web `app/services/report.py` 与 Android `core/report/ReportService.kt`）。
//
// 关键口径（逐条读自基准实现，不得自行更改）：
// - 金额一律整数分，只做整数累加；`share_pct` / `pct` / `baseline_avg` / `ratio` 是**展示衍生值**
//   （round 与 Python/Android 一致：按 double 的精确十进制值做**半偶**舍入）；
// - 默认月 = 最近已完成自然月（当前自然月的上一月；当月永不默认）；
// - 部分月（= 当前自然月）→ `is_partial=true`、`as_of=today`，统计上界截到 today，且不做环比/异常提醒；
// - 环比仅对已完成月计算；单侧"上月合计 > 0"才可比（上月 0/无数据 → comparable=false + 原因）；
// - 趋势 = 近 12 个自然月（含目标月，升序；无交易月记 0），上界同样截到 today；
// - 异常提醒：仅支出**一级**类目、仅已完成月评估、基线 = 前 3 个完整自然月该类合计 / 3、
//   触发判定用整数比较 `当月合计 × 3 > n × 前 3 月合计`（严格大于，无浮点除法误差）；
//   历史不足 3 个完整自然月 / 基线 0 / 当月 0 → 不触发（基线 0 但当月 > 0 → notes 提示，不猜阈值）。
//
// 本服务是月报与提醒数字的**唯一事实来源**：UI 只做分→元文本与图表映射，不自行聚合、求占比/环比/月均/阈值。
import Foundation

/// 月报/提醒的输入错误（文案与 Web `ValueError` / Android `IllegalArgumentException` 同义）。
public enum ReportServiceError: Error, Equatable, CustomStringConvertible {
    /// 月份参数非法（含"年份超出可表示范围"——Web `datetime.date` / Android `LocalDate` 在该情形同样抛错）。
    case invalidMonth
    /// 倍数阈值 N 非正数。
    case invalidThreshold
    /// 交易引用了冻结树外的类目（入库校验不应产生；显式报错而非静默丢弃）。
    case categoryNotInTree(categoryId: String)

    public var description: String {
        switch self {
        case .invalidMonth: return "月份格式须为 YYYY-MM"
        case .invalidThreshold: return "N 必须为正数"
        case .categoryNotInTree(let categoryId): return "类目不属于预置树: \(categoryId)"
        }
    }
}

public enum ReportService {

    /// 异常提醒默认倍数阈值（与 Android `ReportActivity` 调用处一致：2.0）。
    public static let defaultThresholdN: Double = 2.0

    // MARK: - 月份工具（对齐 Web `month_add` / `month_key` / `default_month_key` / `_parse_month`）

    /// 月份平移（delta 可负、可跨年；负值按**向下取整**切分，与 Python `//` / Kotlin `Math.floorDiv` 一致）。
    public static func monthAdd(year: Int, month: Int, delta: Int) -> (year: Int, month: Int) {
        let total = year * 12 + (month - 1) + delta
        let quotient = floorDiv(total, 12)
        return (year: quotient, month: floorMod(total, 12) + 1)
    }

    /// 月份键 `YYYY-MM`（请求参数与趋势序列共用）。
    public static func monthKey(year: Int, month: Int) -> String {
        String(format: "%04d-%02d", year, month)
    }

    /// 最近已完成自然月 = 当前自然月的上一月（当月未完，永不默认）。
    public static func defaultMonthKey(today: LocalDate) -> String {
        let previous = monthAdd(year: today.year, month: today.month, delta: -1)
        return monthKey(year: previous.year, month: previous.month)
    }

    /// 严格校验月份参数 `YYYY-MM`（两位月，ASCII 数字——与 Android 正则 `\d{4}-(0[1-9]|1[0-2])` 同口径）。
    public static func parseMonth(_ month: String?) throws -> (year: Int, month: Int) {
        guard let month = month else { throw ReportServiceError.invalidMonth }
        let characters = Array(month)
        guard characters.count == 7, characters[4] == "-",
              let y0 = characters[0].asciiDigit, let y1 = characters[1].asciiDigit,
              let y2 = characters[2].asciiDigit, let y3 = characters[3].asciiDigit
        else { throw ReportServiceError.invalidMonth }

        let monthValue: Int
        if characters[5] == "0", let digit = characters[6].asciiDigit, (1...9).contains(digit) {
            monthValue = digit                       // 01...09
        } else if characters[5] == "1", let digit = characters[6].asciiDigit, (0...2).contains(digit) {
            monthValue = 10 + digit                  // 10...12
        } else {
            throw ReportServiceError.invalidMonth
        }

        let year = ((y0 * 10 + y1) * 10 + y2) * 10 + y3
        guard (1...9999).contains(year) else { throw ReportServiceError.invalidMonth }
        return (year: year, month: monthValue)
    }

    // MARK: - 月报

    /// 构建一份月度报告（**不落库**；金额单位分）。
    ///
    /// - Parameters:
    ///   - transactions: 账本全部交易（App 侧由 `LedgerDao.transactions()` 提供；口径与 Web 的 SQL 查询等价）。
    ///   - catalog: 冻结类目树（用于"叶子 → 一级"映射与树序排序）。
    ///   - month: `YYYY-MM`；`nil` → 最近已完成自然月。
    ///   - today: 参考日期（测试注入固定值保证确定性）。
    /// - Throws: `ReportServiceError.invalidMonth` / `.categoryNotInTree`。
    public static func buildMonthlyReport(
        transactions: [TransactionRecord],
        catalog: CategoryCatalog,
        month: String? = nil,
        today: LocalDate
    ) throws -> MonthlyReport {
        let parsed = try parseMonth(month ?? defaultMonthKey(today: today))
        let year = parsed.year
        let mon = parsed.month

        let current = YearMonth(year: today.year, month: today.month)
        let target = YearMonth(year: year, month: mon)
        let status: MonthStatus = target < current ? .completed : (target == current ? .partial : .future)

        let start = LocalDate(year: year, month: mon, day: 1)
        let endCandidate = try lastDay(year: year, month: mon)
        // 部分月"数据截至今日"；未来月 → end < start → 区间为空。
        let end = endCandidate > today ? today : endCandidate

        var expenseTotal: Cents = 0
        var incomeTotal: Cents = 0
        var expenseByTop: [String: Cents] = [:]
        var incomeByTop: [String: Cents] = [:]
        for transaction in transactions {
            guard transaction.txDate >= start, transaction.txDate <= end else { continue }
            let top = try topOf(transaction.categoryId, catalog: catalog)
            if transaction.txType == .expense {
                expenseTotal += transaction.amountCents
                expenseByTop[top.id, default: 0] += transaction.amountCents
            } else {
                incomeTotal += transaction.amountCents
                incomeByTop[top.id, default: 0] += transaction.amountCents
            }
        }

        var lastExpense: Cents = 0
        var lastIncome: Cents = 0
        if status == .completed {
            let previous = monthAdd(year: year, month: mon, delta: -1)
            let previousStart = LocalDate(year: previous.year, month: previous.month, day: 1)
            let previousEnd = try lastDay(year: previous.year, month: previous.month)
            for transaction in transactions {
                guard transaction.txDate >= previousStart, transaction.txDate <= previousEnd else { continue }
                if transaction.txType == .expense {
                    lastExpense += transaction.amountCents
                } else {
                    lastIncome += transaction.amountCents
                }
            }
        }

        let trendFirst = monthAdd(year: year, month: mon, delta: -11)
        try requireRepresentable(year: trendFirst.year)
        let trendStart = LocalDate(year: trendFirst.year, month: trendFirst.month, day: 1)
        let trendEnd = endCandidate > today ? today : endCandidate
        var bucket: [YearMonth: (expense: Cents, income: Cents)] = [:]
        for transaction in transactions {
            guard transaction.txDate >= trendStart, transaction.txDate <= trendEnd else { continue }
            let key = YearMonth(year: transaction.txDate.year, month: transaction.txDate.month)
            var amounts = bucket[key] ?? (expense: 0, income: 0)
            if transaction.txType == .expense {
                amounts.expense += transaction.amountCents
            } else {
                amounts.income += transaction.amountCents
            }
            bucket[key] = amounts
        }
        var trend: [TrendPoint] = []
        var cursor = YearMonth(year: trendFirst.year, month: trendFirst.month)
        for _ in 0..<12 {
            let amounts = bucket[cursor] ?? (expense: 0, income: 0)
            trend.append(
                TrendPoint(month: monthKey(year: cursor.year, month: cursor.month),
                           expenseCents: amounts.expense, incomeCents: amounts.income)
            )
            let next = monthAdd(year: cursor.year, month: cursor.month, delta: 1)
            cursor = YearMonth(year: next.year, month: next.month)
        }

        let applicable = status == .completed
        let comparisonReason: String?
        switch status {
        case .completed: comparisonReason = nil
        case .partial: comparisonReason = "目标月为部分月（数据截至今日），不做环比"
        case .future: comparisonReason = "目标月尚未开始，不做环比"
        }

        return MonthlyReport(
            month: monthKey(year: year, month: mon),
            isPartial: status == .partial,
            asOf: status == .partial ? today.description : nil,
            expenseTotalCents: expenseTotal,
            incomeTotalCents: incomeTotal,
            expenseByCategory: try categoryList(totals: expenseByTop, kindTotal: expenseTotal, catalog: catalog),
            incomeByCategory: try categoryList(totals: incomeByTop, kindTotal: incomeTotal, catalog: catalog),
            trend: trend,
            comparison: Comparison(
                applicable: applicable,
                reason: comparisonReason,
                expense: sideComparison(thisTotal: expenseTotal, lastTotal: lastExpense, sideName: "支出"),
                income: sideComparison(thisTotal: incomeTotal, lastTotal: lastIncome, sideName: "收入")
            )
        )
    }

    // MARK: - 异常提醒

    /// 月度异常提醒：支出**一级**类目当月合计 > N × 前 3 个完整自然月月均值 → 提醒。
    ///
    /// - Parameters:
    ///   - month: `YYYY-MM`；`nil` → 最近已完成自然月（与报告同月）。
    ///   - n: 倍数阈值（默认 2.0；非正数抛错）。
    /// - Throws: `ReportServiceError.invalidMonth` / `.invalidThreshold` / `.categoryNotInTree`。
    public static func alertMonthlyCategories(
        transactions: [TransactionRecord],
        catalog: CategoryCatalog,
        month: String? = nil,
        today: LocalDate,
        n: Double = defaultThresholdN
    ) throws -> AlertResult {
        let parsed = try parseMonth(month ?? defaultMonthKey(today: today))
        let year = parsed.year
        let mon = parsed.month
        guard n > 0, !n.isNaN else { throw ReportServiceError.invalidThreshold }

        let current = YearMonth(year: today.year, month: today.month)
        let target = YearMonth(year: year, month: mon)

        func skipped(_ reason: String) -> AlertResult {
            AlertResult(month: monthKey(year: year, month: mon), isPartial: target == current,
                        thresholdN: n, evaluated: false, reason: reason, alerts: [], notes: [])
        }

        if target > current { return skipped("目标月尚未开始，不做异常提醒") }
        if target == current { return skipped("目标月为部分月（数据截至今日），不做异常提醒") }

        // 历史充分性：账本最早交易月须 ≤ 基线首月（= 目标月 − 3）。
        guard let earliest = transactions.map({ $0.txDate }).min() else {
            return skipped("账本无交易数据，暂不预警")
        }
        let baselineFirst = monthAdd(year: year, month: mon, delta: -3)
        try requireRepresentable(year: baselineFirst.year)
        let earliestMonth = YearMonth(year: earliest.year, month: earliest.month)
        let baselineFirstMonth = YearMonth(year: baselineFirst.year, month: baselineFirst.month)
        if earliestMonth > baselineFirstMonth {
            return skipped("账本历史不足 3 个完整自然月，暂不预警")
        }

        let expenseTops = catalog.tops
            .filter { $0.kind == .expense }
            .sorted { $0.sortOrder < $1.sortOrder }
        let windowStart = LocalDate(year: baselineFirst.year, month: baselineFirst.month, day: 1)
        let windowEnd = try lastDay(year: year, month: mon)

        var aggregate: [YearMonth: [String: Cents]] = [:]
        for transaction in transactions {
            guard transaction.txType == .expense else { continue }
            guard transaction.txDate >= windowStart, transaction.txDate <= windowEnd else { continue }
            let top = try topOf(transaction.categoryId, catalog: catalog)
            let key = YearMonth(year: transaction.txDate.year, month: transaction.txDate.month)
            var perMonth = aggregate[key] ?? [:]
            perMonth[top.id, default: 0] += transaction.amountCents
            aggregate[key] = perMonth
        }

        var baselineKeys: [YearMonth] = []
        var cursor = YearMonth(year: baselineFirst.year, month: baselineFirst.month)
        for _ in 0..<3 {
            baselineKeys.append(cursor)
            let next = monthAdd(year: cursor.year, month: cursor.month, delta: 1)
            cursor = YearMonth(year: next.year, month: next.month)
        }

        var alerts: [(item: AlertItem, order: Int)] = []
        var notes: [AlertNote] = []
        for (order, top) in expenseTops.enumerated() {
            let monthAmount = aggregate[target]?[top.id] ?? 0
            if monthAmount == 0 { continue }                       // 当月为 0 → 不报
            let baselineTotal = baselineKeys.reduce(Cents(0)) { $0 + (aggregate[$1]?[top.id] ?? 0) }
            if baselineTotal == 0 {
                notes.append(AlertNote(categoryId: top.id, categoryName: top.name,
                                       reason: "该类近 3 月无支出，暂不预警"))
                continue
            }
            // 严格大于：month × 3 > n × base_total（左侧先做整数乘法再比较，与 Web 的 int×int 精确语义一致）。
            if Double(monthAmount * 3) > n * Double(baselineTotal) {
                alerts.append((
                    item: AlertItem(
                        categoryId: top.id,
                        categoryName: top.name,
                        monthTotalCents: monthAmount,
                        baselineAvg: pythonRound(Double(baselineTotal) / 3, digits: 2),
                        ratio: pythonRound(Double(monthAmount) * 3 / Double(baselineTotal), digits: 2),
                        n: n
                    ),
                    order: order
                ))
            }
        }
        // 最异常在前；ratio 相同则保持一级类目树序（稳定排序，跨端确定性一致）。
        alerts.sort { lhs, rhs in
            lhs.item.ratio == rhs.item.ratio ? lhs.order < rhs.order : lhs.item.ratio > rhs.item.ratio
        }

        return AlertResult(
            month: monthKey(year: year, month: mon),
            isPartial: false,
            thresholdN: n,
            evaluated: true,
            reason: nil,
            alerts: alerts.map { $0.item },
            notes: notes
        )
    }

    // MARK: - 内部：月份与舍入

    /// 报告/提醒内部使用的"年-月"键（可比较）。
    struct YearMonth: Hashable, Comparable {
        let year: Int
        let month: Int

        static func < (lhs: YearMonth, rhs: YearMonth) -> Bool {
            lhs.year != rhs.year ? lhs.year < rhs.year : lhs.month < rhs.month
        }
    }

    enum MonthStatus {
        case completed
        case partial
        case future
    }

    private static func floorDiv(_ value: Int, _ divisor: Int) -> Int {
        let quotient = value / divisor
        return (value % divisor != 0 && ((value < 0) != (divisor < 0))) ? quotient - 1 : quotient
    }

    private static func floorMod(_ value: Int, _ divisor: Int) -> Int {
        let remainder = value % divisor
        return (remainder != 0 && ((remainder < 0) != (divisor < 0))) ? remainder + divisor : remainder
    }

    /// 该自然月最后一天（下月 1 日前移一天）。
    private static func lastDay(year: Int, month: Int) throws -> LocalDate {
        let next = monthAdd(year: year, month: month, delta: 1)
        try requireRepresentable(year: next.year)
        return LocalDate(year: next.year, month: next.month, day: 1).adding(days: -1)
    }

    /// 年份可表示性：Web `datetime.date` / Android `LocalDate` 对 0 或 >9999 的年份都会抛错，
    /// 本服务以同一异常类型表达，保持"跨端都抛错"的可观察行为一致。
    private static func requireRepresentable(year: Int) throws {
        guard (1...9999).contains(year) else { throw ReportServiceError.invalidMonth }
    }

    /// Python `round(value, digits)` 等价实现：按 double 的**精确十进制值**做半偶（banker's）舍入
    /// （与 Android `BigDecimal(double).setScale(digits, HALF_EVEN)` 同口径）。
    static func pythonRound(_ value: Double, digits: Int) -> Double {
        guard value.isFinite else { return value }
        let behavior = NSDecimalNumberHandler(
            roundingMode: .bankers,
            scale: Int16(digits),
            raiseOnExactness: false,
            raiseOnOverflow: false,
            raiseOnUnderflow: false,
            raiseOnDivideByZero: false
        )
        return NSDecimalNumber(value: value).rounding(accordingToBehavior: behavior).doubleValue
    }

    private static func topOf(_ categoryId: String, catalog: CategoryCatalog) throws -> CategoryNode {
        guard let top = catalog.topOf(categoryId) else {
            throw ReportServiceError.categoryNotInTree(categoryId: categoryId)
        }
        return top
    }

    /// 一级类目汇总（按树 sort_order 升序）；该方向合计为 0 时返回空列表（不产出 0% 噪声）。
    private static func categoryList(
        totals: [String: Cents],
        kindTotal: Cents,
        catalog: CategoryCatalog
    ) throws -> [CategoryTotal] {
        guard kindTotal != 0 else { return [] }
        let items: [CategoryTotal] = try totals.map { topId, amount in
            guard let top = catalog.node(topId) else {
                throw ReportServiceError.categoryNotInTree(categoryId: topId)
            }
            return CategoryTotal(
                id: top.id,
                name: top.name,
                amountCents: amount,
                sharePct: pythonRound(Double(amount) / Double(kindTotal) * 100, digits: 1)
            )
        }
        return items.sorted { lhs, rhs in
            (catalog.node(lhs.id)?.sortOrder ?? 0) < (catalog.node(rhs.id)?.sortOrder ?? 0)
        }
    }

    /// 单侧环比：仅当上月合计 > 0 时可比。
    private static func sideComparison(thisTotal: Cents, lastTotal: Cents, sideName: String) -> SideComparison {
        if lastTotal == 0 {
            return SideComparison(thisCents: thisTotal, lastCents: lastTotal, comparable: false,
                                  pct: nil, reason: "上月无\(sideName)数据，不可比")
        }
        return SideComparison(
            thisCents: thisTotal,
            lastCents: lastTotal,
            comparable: true,
            pct: pythonRound(Double(thisTotal - lastTotal) / Double(lastTotal) * 100, digits: 2),
            reason: nil
        )
    }
}

private extension Character {
    /// ASCII 数字（与 Android 正则 `\d` 一致；非 ASCII 十进制数字不参与月份解析）。
    var asciiDigit: Int? {
        guard isASCII, let value = wholeNumberValue, (0...9).contains(value) else { return nil }
        return value
    }
}

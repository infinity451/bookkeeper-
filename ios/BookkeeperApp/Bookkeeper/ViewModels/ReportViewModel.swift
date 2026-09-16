// 月报 + 异常提醒 ViewModel：只做"装载数据 → 调 Core `ReportService` → 发布结果/展示文本"。
//
// 纪律（对齐 IOS-TASKBOOK §iOS-5 与 Android `ReportActivity`）：
// - UI 层零业务计算：本类不自行聚合、不求占比/环比/月均/阈值，所有数字直接来自 `ReportService`；
// - 月份导航（上月/下月/最近已完成月）用 `ReportService.monthAdd` / `monthKey` 的口径，不在 UI 里手算月份；
// - 异常提醒倍数阈值固定为 Core 默认值（2.0，与 Android 调用处一致），UI 不参与判定；
// - 分→元换算与文本格式化仅用于展示（金额真值始终是 Service 返回的整数分）。
import Foundation
import BookkeeperCore

@MainActor
final class ReportViewModel: ObservableObject {

    @Published private(set) var state: ViewState = .idle
    @Published private(set) var report: MonthlyReport?
    @Published private(set) var alerts: AlertResult?
    /// 当前请求的月份键；nil = "最近已完成自然月"（由 Service 解析）。
    private(set) var requestedMonth: String?
    /// 最近一次成功加载的月份键（用于上月/下月导航）。
    private(set) var resolvedMonth: String?

    private let environment: AppEnvironment
    private let todayOverride: LocalDate?

    /// 异常提醒倍数阈值（Core 默认，与 Android `ReportActivity` 一致）。
    static let alertThresholdN = ReportService.defaultThresholdN

    init(environment: AppEnvironment, today: LocalDate? = nil) {
        self.environment = environment
        self.todayOverride = today
    }

    var today: LocalDate { todayOverride ?? DateMapper.today }

    /// 页面首次出现时装载默认月（已装载过则不重复覆盖用户选中的月份）。
    func loadIfNeeded() {
        guard report == nil else { return }
        guard case .idle = state else { return }
        load()
    }

    /// 装载指定月份；`month == nil` → 最近已完成自然月。
    func load(month: String? = nil) {
        state = .loading
        do {
            let today = self.today
            let transactions = try environment.dao.transactions()
            let report = try ReportService.buildMonthlyReport(
                transactions: transactions,
                catalog: environment.catalog,
                month: month,
                today: today
            )
            // 提醒与报告同月（部分月/未来月由 Service 判定为"不评估"）。
            let alerts = try ReportService.alertMonthlyCategories(
                transactions: transactions,
                catalog: environment.catalog,
                month: report.month,
                today: today,
                n: Self.alertThresholdN
            )
            self.report = report
            self.alerts = alerts
            self.requestedMonth = month
            self.resolvedMonth = report.month
            state = transactions.isEmpty ? .empty : .loaded
        } catch {
            report = nil
            alerts = nil
            resolvedMonth = nil
            state = .failure(ErrorPresenter.describe(error))
        }
    }

    /// 回到"最近已完成自然月"。
    func loadDefaultMonth() {
        load(month: nil)
    }

    /// 上一自然月（基于当前已解析月份；月份算术来自 Core `ReportService`）。
    func loadPreviousMonth() {
        guard let target = neighborMonth(delta: -1) else { return }
        load(month: target)
    }

    /// 下一自然月（可进入部分月/未来月；两者由 Service 如实标记并给出不可比原因）。
    func loadNextMonth() {
        guard let target = neighborMonth(delta: 1) else { return }
        load(month: target)
    }

    private func neighborMonth(delta: Int) -> String? {
        let base = resolvedMonth ?? report?.month
        guard let baseMonth = base, let parsed = try? ReportService.parseMonth(baseMonth) else { return nil }
        let moved = ReportService.monthAdd(year: parsed.year, month: parsed.month, delta: delta)
        return ReportService.monthKey(year: moved.year, month: moved.month)
    }

    // MARK: - 展示用格式化（不参与任何业务口径）

    /// 分 → 元（仅用于图表坐标等展示场景；业务真值仍是整数分）。
    static func yuan(_ cents: Cents) -> Double {
        Double(cents) / 100
    }

    /// 分 → "¥x.xx"（复用既有金额展示口径）。
    static func yuanText(_ cents: Cents) -> String {
        "¥" + AmountInputMapper.display(cents: cents)
    }

    /// 展示衍生值（**以分为单位的 Double**，例如 `baselineAvg`）→ "¥x.xx"（仅换算，不改写数值口径）。
    static func derivedCentsText(_ cents: Double) -> String {
        String(format: "¥%.2f", cents / 100)
    }

    var monthTitle: String { report?.month ?? "-" }

    var isPartial: Bool { report?.isPartial == true }

    var partialNote: String? {
        guard let report = report, report.isPartial else { return nil }
        return "部分月：数据截至 \(report.asOf ?? "-")"
    }

    var expenseTotalText: String { Self.yuanText(report?.expenseTotalCents ?? 0) }
    var incomeTotalText: String { Self.yuanText(report?.incomeTotalCents ?? 0) }

    /// 单侧环比展示文本（不可比时直接给基准原因，不产出误导百分比）。
    func comparisonText(applicable: Bool, reason: String?, side: SideComparison?) -> String {
        guard applicable else { return reason ?? "本月不做环比" }
        guard let side = side else { return "-" }
        guard side.comparable, let pct = side.pct else { return side.reason ?? "不可比" }
        // 环比百分比是 round(…, 2) 的展示衍生值：固定两位文本避免 double 尾数外泄，
        // 并**保留原始正负号**（正数带 +、负数带 -、0 不带符号；-0.0 按 0 显示）。
        let sign: String
        if pct > 0 {
            sign = "+"
        } else if pct < 0 {
            sign = "-"
        } else {
            sign = ""
        }
        return "\(sign)\(String(format: "%.2f", abs(pct)))%（上月 \(Self.yuanText(side.lastCents))）"
    }

    /// 占比是 round(…, 1) 的展示衍生值：固定一位文本。
    func shareText(_ pct: Double) -> String { String(format: "%.1f%%", pct) }

    /// 异常倍数 `ratio` 是 round(…, 2) 的展示衍生值：固定两位文本。
    static func ratioText(_ ratio: Double) -> String { String(format: "%.2f", ratio) }

    func trendLine(_ point: TrendPoint) -> String {
        "\(point.month) · 支出 \(Self.yuanText(point.expenseCents)) ｜ 收入 \(Self.yuanText(point.incomeCents))"
    }

    var alertThresholdText: String {
        "异常提醒（仅支出 · 阈值 \(alerts?.thresholdN ?? Self.alertThresholdN)× 前 3 个月月均）"
    }
}

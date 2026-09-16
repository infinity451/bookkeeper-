// 月报 + 异常提醒 App 层测试：VM 只透出 Core `ReportService` 的结果（UI 零业务计算），
// 并覆盖默认月/部分月/未来月/月份导航/空库/非法月等边界。
import XCTest
import BookkeeperCore
@testable import Bookkeeper

final class ReportViewModelTests: XCTestCase {

    private let today = LocalDate(year: 2026, month: 9, day: 15)

    private func date(_ year: Int, _ month: Int, _ day: Int) -> LocalDate {
        LocalDate(year: year, month: month, day: day)
    }

    @discardableResult
    @MainActor
    private func insert(
        _ environment: AppEnvironment,
        _ path: String,
        _ amountCents: Cents,
        _ txType: TxType = .expense,
        _ txDate: LocalDate
    ) throws -> String {
        let leaf = try XCTUnwrap(environment.catalog.leafByPath(path), "预置类目缺失：\(path)")
        return try TransactionService.createTransaction(
            dao: environment.dao, catalog: environment.catalog, rules: environment.rules, userRules: [],
            amountCents: amountCents, txType: txType, txDate: txDate, remark: path,
            classificationMethod: .manual, categoryId: leaf.id
        )
    }

    /// 与 Service 直接结果逐项相等 = "UI 未自行计算"的可验证证据。
    @MainActor
    private func serviceReport(_ environment: AppEnvironment, month: String?) throws -> MonthlyReport {
        try ReportService.buildMonthlyReport(
            transactions: try environment.dao.transactions(), catalog: environment.catalog,
            month: month, today: today
        )
    }

    @MainActor
    private func serviceAlerts(_ environment: AppEnvironment, month: String?) throws -> AlertResult {
        try ReportService.alertMonthlyCategories(
            transactions: try environment.dao.transactions(), catalog: environment.catalog,
            month: month, today: today, n: ReportViewModel.alertThresholdN
        )
    }

    @MainActor
    func testViewModelExposesServiceNumbersForDefaultMonth() throws {
        let environment = try AppEnvironment.inMemory()
        defer { environment.close() }
        try insert(environment, "餐饮·三餐", 2000, .expense, date(2026, 8, 5))
        try insert(environment, "交通出行·打车", 100, .expense, date(2026, 8, 6))
        try insert(environment, "工资薪酬·工资", 100000, .income, date(2026, 8, 20))
        try insert(environment, "餐饮·三餐", 2600, .expense, date(2026, 7, 5))
        try insert(environment, "工资薪酬·工资", 100000, .income, date(2026, 7, 20))

        let model = ReportViewModel(environment: environment, today: today)
        model.load()

        XCTAssertEqual(model.state, .loaded)
        XCTAssertEqual(model.monthTitle, "2026-08", "默认 = 最近已完成自然月")
        XCTAssertFalse(model.isPartial)
        XCTAssertNil(model.partialNote)
        XCTAssertEqual(model.report, try serviceReport(environment, month: nil))
        XCTAssertEqual(model.alerts, try serviceAlerts(environment, month: "2026-08"))
        XCTAssertEqual(model.expenseTotalText, "¥21.00")
        XCTAssertEqual(model.incomeTotalText, "¥1000.00")
    }

    @MainActor
    func testPartialMonthShowsAsOfAndTruncatesFutureDatedRows() throws {
        let environment = try AppEnvironment.inMemory()
        defer { environment.close() }
        try insert(environment, "餐饮·三餐", 600, .expense, date(2026, 9, 5))
        try insert(environment, "交通出行·打车", 50, .expense, date(2026, 9, 6))
        try insert(environment, "餐饮·三餐", 9999, .expense, date(2026, 9, 20))   // 晚于 today → 不入统计

        let model = ReportViewModel(environment: environment, today: today)
        model.load(month: "2026-09")

        XCTAssertEqual(model.monthTitle, "2026-09")
        XCTAssertTrue(model.isPartial)
        XCTAssertEqual(model.partialNote, "部分月：数据截至 2026-09-15")
        XCTAssertEqual(model.report?.expenseTotalCents, 650)
        XCTAssertEqual(model.report?.comparison.applicable, false)
        XCTAssertEqual(model.comparisonText(
            applicable: false,
            reason: model.report?.comparison.reason,
            side: model.report?.comparison.expense
        ), "目标月为部分月（数据截至今日），不做环比")
        XCTAssertEqual(model.alerts?.evaluated, false)
        XCTAssertEqual(model.alerts?.reason, "目标月为部分月（数据截至今日），不做异常提醒")
        XCTAssertEqual(model.report, try serviceReport(environment, month: "2026-09"))
    }

    @MainActor
    func testMonthNavigationUsesServiceArithmetic() throws {
        let environment = try AppEnvironment.inMemory()
        defer { environment.close() }
        try insert(environment, "餐饮·三餐", 800, .expense, date(2026, 6, 5))

        let model = ReportViewModel(environment: environment, today: today)
        model.load()
        XCTAssertEqual(model.monthTitle, "2026-08")

        model.loadPreviousMonth()
        XCTAssertEqual(model.monthTitle, "2026-07")
        model.loadPreviousMonth()
        XCTAssertEqual(model.monthTitle, "2026-06")
        XCTAssertEqual(model.report?.expenseTotalCents, 800)
        model.loadNextMonth()
        XCTAssertEqual(model.monthTitle, "2026-07")
        model.loadNextMonth()
        XCTAssertEqual(model.monthTitle, "2026-08")
        XCTAssertFalse(model.isPartial)
        model.loadNextMonth()
        XCTAssertEqual(model.monthTitle, "2026-09")
        XCTAssertTrue(model.isPartial, "下月可进入部分月，且由 Service 标记")
        model.loadDefaultMonth()
        XCTAssertEqual(model.monthTitle, "2026-08")
        XCTAssertFalse(model.isPartial)
    }

    @MainActor
    func testAlertsComeFromServiceWithFixedThreshold() throws {
        let environment = try AppEnvironment.inMemory()
        defer { environment.close() }
        // 基线：前 3 个完整自然月（2026-05/06/07）餐饮各 1000 分 → 月均 1000 分；n=2 → 阈值 2000 分。
        try insert(environment, "餐饮·三餐", 1000, .expense, date(2026, 5, 5))
        try insert(environment, "餐饮·三餐", 1000, .expense, date(2026, 6, 5))
        try insert(environment, "餐饮·三餐", 1000, .expense, date(2026, 7, 5))
        try insert(environment, "餐饮·三餐", 2001, .expense, date(2026, 8, 5))
        try insert(environment, "购物消费·日用品", 400, .expense, date(2026, 8, 7))

        let model = ReportViewModel(environment: environment, today: today)
        model.load()

        let alerts = try XCTUnwrap(model.alerts)
        XCTAssertEqual(ReportViewModel.alertThresholdN, 2.0)
        XCTAssertTrue(alerts.evaluated)
        XCTAssertEqual(alerts.alerts.map { $0.categoryName }, ["餐饮"])
        XCTAssertEqual(alerts.alerts.first?.monthTotalCents, 2001)
        XCTAssertEqual(try XCTUnwrap(alerts.alerts.first?.baselineAvg), 1000.0, accuracy: 1e-9)
        XCTAssertEqual(try XCTUnwrap(alerts.alerts.first?.ratio), 2.0, accuracy: 1e-9)
        XCTAssertEqual(alerts.notes.map { $0.categoryName }, ["购物消费"])
        XCTAssertEqual(model.alerts, try serviceAlerts(environment, month: "2026-08"))
        XCTAssertTrue(model.alertThresholdText.contains("2.0"))
    }

    @MainActor
    func testEmptyLedgerIsEmptyStateWithZeroNumbers() throws {
        let environment = try AppEnvironment.inMemory()
        defer { environment.close() }
        let model = ReportViewModel(environment: environment, today: today)
        model.load()

        XCTAssertEqual(model.state, .empty, "空库不是失败")
        XCTAssertEqual(model.report?.expenseTotalCents, 0)
        XCTAssertEqual(model.report?.incomeTotalCents, 0)
        XCTAssertEqual(model.report?.trend.count, 12)
        XCTAssertTrue(model.report?.expenseByCategory.isEmpty == true)
        XCTAssertEqual(model.alerts?.evaluated, false)
        XCTAssertEqual(model.alerts?.reason, "账本无交易数据，暂不预警")
    }

    @MainActor
    func testInvalidMonthSurfacesFailureWithoutNumbers() throws {
        let environment = try AppEnvironment.inMemory()
        defer { environment.close() }
        let model = ReportViewModel(environment: environment, today: today)
        model.load(month: "2026-13")

        XCTAssertTrue(model.state.isFailure)
        XCTAssertNil(model.report)
        XCTAssertNil(model.alerts)
        XCTAssertTrue(model.state.message?.contains("月份格式须为 YYYY-MM") == true)
    }

    @MainActor
    func testDisplayHelpersFollowServiceValues() throws {
        let environment = try AppEnvironment.inMemory()
        defer { environment.close() }
        try insert(environment, "餐饮·三餐", 4501, .expense, date(2026, 8, 5))
        try insert(environment, "餐饮·三餐", 2600, .expense, date(2026, 7, 5))

        let model = ReportViewModel(environment: environment, today: today)
        model.load()

        XCTAssertEqual(ReportViewModel.yuanText(4501), "¥45.01")
        XCTAssertEqual(ReportViewModel.derivedCentsText(33.33), "¥0.33")
        XCTAssertEqual(ReportViewModel.yuan(4501), 45.01, accuracy: 1e-9)
        let side = try XCTUnwrap(model.report?.comparison.expense)
        XCTAssertEqual(model.comparisonText(applicable: true, reason: nil, side: side), "+73.12%（上月 ¥26.00）")
        XCTAssertEqual(model.shareText(44.4), "44.4%")
        // 展示衍生值固定小数位：double 尾数不外泄（NSDecimalNumber.doubleValue 可差 1 ULP）。
        XCTAssertEqual(model.shareText(92.30000000000001), "92.3%")
        XCTAssertEqual(ReportViewModel.ratioText(2.0100000000000002), "2.01")
        XCTAssertEqual(model.trendLine(TrendPoint(month: "2026-08", expenseCents: 4501, incomeCents: 100000)),
                       "2026-08 · 支出 ¥45.01 ｜ 收入 ¥1000.00")
    }

    /// P1-1 回归：环比**下落**时必须保留负号（此前用 abs() 后负环比被显示成了正数）。
    @MainActor
    func testComparisonTextKeepsNegativeSign() throws {
        let environment = try AppEnvironment.inMemory()
        defer { environment.close() }
        try insert(environment, "餐饮·三餐", 500, .expense, date(2026, 8, 5))    // 本月
        try insert(environment, "餐饮·三餐", 1000, .expense, date(2026, 7, 5))   // 上月

        let model = ReportViewModel(environment: environment, today: today)
        model.load()

        let side = try XCTUnwrap(model.report?.comparison.expense)
        XCTAssertTrue(side.comparable)
        XCTAssertEqual(try XCTUnwrap(side.pct), -50.0, accuracy: 1e-9, "服务层口径：环比 = (本月-上月)/上月")
        XCTAssertEqual(model.comparisonText(applicable: true, reason: nil, side: side),
                       "-50.00%（上月 ¥10.00）", "负环比必须带负号")

        // 0 环比正常显示（不加正负号）；正环比仍带 +（既有用例已覆盖）
        let flat = SideComparison(thisCents: 100, lastCents: 100, comparable: true, pct: 0.0, reason: nil)
        XCTAssertEqual(model.comparisonText(applicable: true, reason: nil, side: flat), "0.00%（上月 ¥1.00）")
    }
}

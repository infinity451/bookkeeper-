// 月报 + 异常提醒的行为测试（真实 SQLite 内存库 + DAO 全量读取 + Service 聚合）。
//
// 覆盖范围（对齐 IOS-TASKBOOK §iOS-5 的"验收 = 边界与基准一致"）：
// 默认月/已完成月/部分月/未来月/非法月、空库、环比可比性、趋势 12 月含零、占比与舍入、
// 异常提醒的严格大于 / 历史不足 / 基线 0 提示 / 当月 0 不报 / 倍数阈值非法。
// 数字口径一律以 `ReportService` 为唯一事实来源（本测试不自行算任何合计/占比/环比）。
import XCTest
@testable import BookkeeperCore

final class ReportServiceTests: XCTestCase {

    private var store: LedgerStore!
    private var dao: LedgerDao!
    private var catalog: CategoryCatalog!
    private var rules: [BuiltinRule]!

    override func setUpWithError() throws {
        store = try LedgerStore(path: ":memory:")   // 真实 SQLite（内存库），与生产同一 schema/外键/seed
        dao = LedgerDao(store: store)
        catalog = try dao.catalog()
        rules = try BuiltinRuleRepository.load()
    }

    override func tearDownWithError() throws {
        store?.close()
    }

    // MARK: - 辅助

    @discardableResult
    private func insert(
        _ path: String,
        _ amountCents: Cents,
        _ txType: TxType = .expense,
        _ date: LocalDate
    ) throws -> String {
        let leaf = try XCTUnwrap(catalog.leafByPath(path), "预置类目缺失：\(path)")
        return try TransactionService.createTransaction(
            dao: dao, catalog: catalog, rules: rules, userRules: [],
            amountCents: amountCents, txType: txType, txDate: date, remark: path,
            classificationMethod: .manual, categoryId: leaf.id
        )
    }

    /// 从库里读全量交易后交给 Service（App 侧同一条链路）。
    private func report(month: String? = nil, today: LocalDate) throws -> MonthlyReport {
        try ReportService.buildMonthlyReport(
            transactions: try dao.transactions(), catalog: catalog, month: month, today: today
        )
    }

    private func alerts(month: String? = nil, today: LocalDate, n: Double = 2.0) throws -> AlertResult {
        try ReportService.alertMonthlyCategories(
            transactions: try dao.transactions(), catalog: catalog, month: month, today: today, n: n
        )
    }

    private func date(_ year: Int, _ month: Int, _ day: Int) -> LocalDate {
        LocalDate(year: year, month: month, day: day)
    }

    /// 展示衍生值是 double：以 1e-9 容差逐项比较（与跨端金标的 1e-6 容差同思路，避免 ULP 级误判）。
    private func assertClose(
        _ actual: [Double],
        _ expected: [Double],
        file: StaticString = #filePath,
        line: UInt = #line
    ) {
        XCTAssertEqual(actual.count, expected.count, "元素个数不一致", file: file, line: line)
        for (index, pair) in zip(actual, expected).enumerated() {
            XCTAssertEqual(pair.0, pair.1, accuracy: 1e-9, "第 \(index) 项不一致", file: file, line: line)
        }
    }

    // MARK: - 默认月与月份解析

    func testDefaultMonthIsLatestCompletedNaturalMonth() throws {
        XCTAssertEqual(ReportService.defaultMonthKey(today: date(2026, 9, 15)), "2026-08")
        XCTAssertEqual(ReportService.defaultMonthKey(today: date(2026, 9, 30)), "2026-08")
        XCTAssertEqual(ReportService.defaultMonthKey(today: date(2026, 1, 1)), "2025-12")
        XCTAssertEqual(ReportService.defaultMonthKey(today: date(2026, 3, 1)), "2026-02")
    }

    func testMonthArithmeticCrossesYearBoundariesBothWays() throws {
        let forward = ReportService.monthAdd(year: 2026, month: 12, delta: 1)
        XCTAssertEqual(ReportService.monthKey(year: forward.year, month: forward.month), "2027-01")
        let backward = ReportService.monthAdd(year: 2026, month: 1, delta: -1)
        XCTAssertEqual(ReportService.monthKey(year: backward.year, month: backward.month), "2025-12")
        let jump = ReportService.monthAdd(year: 2026, month: 9, delta: -11)
        XCTAssertEqual(ReportService.monthKey(year: jump.year, month: jump.month), "2025-10")
    }

    func testInvalidMonthFormsAreRejected() throws {
        let today = date(2026, 9, 15)
        let invalids = ["2026-1", "2026-13", "2026-00", "26-01", "2026/01", "", "2026-01-01", "2026-1a", "abcd-ef", "0000-01"]
        for invalid in invalids {
            XCTAssertThrowsError(try report(month: invalid, today: today), "非法月份应抛错：\(invalid)") { error in
                XCTAssertEqual("\(error)", "月份格式须为 YYYY-MM")
            }
            XCTAssertThrowsError(try alerts(month: invalid, today: today), "非法月份应抛错：\(invalid)")
        }
        XCTAssertThrowsError(try report(month: "9999-12", today: today), "下月年份超出可表示范围应抛错")
    }

    func testThresholdMustBePositive() throws {
        let today = date(2026, 9, 15)
        XCTAssertThrowsError(try alerts(today: today, n: 0)) { error in
            XCTAssertEqual("\(error)", "N 必须为正数")
        }
        XCTAssertThrowsError(try alerts(today: today, n: -1))
        XCTAssertNoThrow(try alerts(today: today, n: 0.5), "正数阈值合法（参数化保留）")
    }

    // MARK: - 空库

    func testEmptyLedgerProducesZeroReportAndEmptyAlerts() throws {
        let today = date(2026, 9, 15)
        XCTAssertEqual(try dao.transactions().count, 0)

        let report = try report(today: today)
        XCTAssertEqual(report.month, "2026-08", "默认月 = 最近已完成自然月")
        XCTAssertFalse(report.isPartial)
        XCTAssertNil(report.asOf)
        XCTAssertEqual(report.expenseTotalCents, 0)
        XCTAssertEqual(report.incomeTotalCents, 0)
        XCTAssertTrue(report.expenseByCategory.isEmpty, "合计为 0 时不给空结构噪声")
        XCTAssertTrue(report.incomeByCategory.isEmpty)
        XCTAssertEqual(report.trend.count, 12, "趋势恒为 12 个自然月")
        XCTAssertTrue(report.trend.allSatisfy { $0.expenseCents == 0 && $0.incomeCents == 0 }, "空月记 0")
        XCTAssertEqual(report.trend.map { $0.month },
                       ["2025-09", "2025-10", "2025-11", "2025-12", "2026-01", "2026-02",
                        "2026-03", "2026-04", "2026-05", "2026-06", "2026-07", "2026-08"])
        XCTAssertTrue(report.comparison.applicable, "已完成月可做环比判定")
        XCTAssertFalse(report.comparison.expense.comparable)
        XCTAssertNil(report.comparison.expense.pct)
        XCTAssertEqual(report.comparison.expense.reason, "上月无支出数据，不可比")
        XCTAssertEqual(report.comparison.income.reason, "上月无收入数据，不可比")

        let alerts = try alerts(today: today)
        XCTAssertEqual(alerts.month, "2026-08")
        XCTAssertFalse(alerts.evaluated)
        XCTAssertEqual(alerts.reason, "账本无交易数据，暂不预警")
        XCTAssertTrue(alerts.alerts.isEmpty)
        XCTAssertTrue(alerts.notes.isEmpty)
    }

    // MARK: - 部分月（上界截到 today）

    func testPartialMonthTruncatesToTodayAndMarksAsOf() throws {
        let today = date(2026, 9, 15)
        try insert("餐饮·三餐", 600, .expense, date(2026, 9, 5))
        try insert("交通出行·打车", 50, .expense, date(2026, 9, 6))
        try insert("餐饮·三餐", 9999, .expense, date(2026, 9, 20))   // 晚于 today → 不入当月统计

        let report = try report(month: "2026-09", today: today)
        XCTAssertTrue(report.isPartial)
        XCTAssertEqual(report.asOf, "2026-09-15")
        XCTAssertEqual(report.expenseTotalCents, 650, "上界 = today（future 日期不入当月统计）")
        XCTAssertEqual(report.incomeTotalCents, 0)
        XCTAssertEqual(report.expenseByCategory.map { $0.name }, ["餐饮", "交通出行"], "按树序")
        XCTAssertEqual(report.expenseByCategory.map { $0.amountCents }, [600, 50])
        assertClose(report.expenseByCategory.map { $0.sharePct }, [92.3, 7.7])
        XCTAssertFalse(report.comparison.applicable)
        XCTAssertEqual(report.comparison.reason, "目标月为部分月（数据截至今日），不做环比")
        XCTAssertEqual(report.trend.last?.month, "2026-09")
        XCTAssertEqual(report.trend.last?.expenseCents, 650)

        let alertsResult = try alerts(month: "2026-09", today: today)
        XCTAssertTrue(alertsResult.isPartial)
        XCTAssertFalse(alertsResult.evaluated)
        XCTAssertEqual(alertsResult.reason, "目标月为部分月（数据截至今日），不做异常提醒")
    }

    // MARK: - 已完成月：汇总 / 树序 / 占比 / 环比

    func testCompletedMonthAggregatesByTopWithTreeOrderAndRoundedShares() throws {
        let today = date(2026, 9, 15)
        try insert("餐饮·三餐", 2000, .expense, date(2026, 8, 5))
        try insert("交通出行·打车", 100, .expense, date(2026, 8, 6))
        try insert("购物消费·日用品", 400, .expense, date(2026, 8, 7))
        try insert("学习工作·书籍", 2001, .expense, date(2026, 8, 8))
        try insert("工资薪酬·工资", 100000, .income, date(2026, 8, 20))
        try insert("餐饮·三餐", 2600, .expense, date(2026, 7, 5))   // 上月支出合计（环比基数）
        try insert("工资薪酬·工资", 100000, .income, date(2026, 7, 20))

        let report = try report(month: "2026-08", today: today)
        XCTAssertFalse(report.isPartial)
        XCTAssertNil(report.asOf)
        XCTAssertEqual(report.expenseTotalCents, 4501, "一级汇总含其下二级明细金额")
        XCTAssertEqual(report.incomeTotalCents, 100000)
        XCTAssertEqual(report.expenseByCategory.map { $0.name }, ["餐饮", "交通出行", "购物消费", "学习工作"])
        XCTAssertEqual(report.expenseByCategory.map { $0.amountCents }, [2000, 100, 400, 2001])
        assertClose(report.expenseByCategory.map { $0.sharePct }, [44.4, 2.2, 8.9, 44.5])
        XCTAssertEqual(report.incomeByCategory.map { $0.name }, ["工资薪酬"])
        assertClose(report.incomeByCategory.map { $0.sharePct }, [100.0])

        XCTAssertTrue(report.comparison.applicable)
        XCTAssertNil(report.comparison.reason)
        let expenseSide = report.comparison.expense
        XCTAssertEqual(expenseSide.thisCents, 4501)
        XCTAssertEqual(expenseSide.lastCents, 2600)
        XCTAssertTrue(expenseSide.comparable)
        XCTAssertEqual(try XCTUnwrap(expenseSide.pct), 73.12, accuracy: 1e-9)
        XCTAssertNil(expenseSide.reason)
        let incomeSide = report.comparison.income
        XCTAssertTrue(incomeSide.comparable)
        XCTAssertEqual(try XCTUnwrap(incomeSide.pct), 0.0, accuracy: 1e-9)
    }

    func testComparisonIsNotComparableWhenPreviousMonthHasNoSideData() throws {
        let today = date(2026, 9, 15)
        try insert("餐饮·三餐", 800, .expense, date(2026, 8, 3))

        let report = try report(month: "2026-08", today: today)
        XCTAssertFalse(report.comparison.expense.comparable)
        XCTAssertNil(report.comparison.expense.pct)
        XCTAssertEqual(report.comparison.expense.reason, "上月无支出数据，不可比")
        XCTAssertFalse(report.comparison.income.comparable)
        XCTAssertEqual(report.comparison.income.reason, "上月无收入数据，不可比")
    }

    // MARK: - 未来月

    func testFutureMonthReportHasEmptyRangeAndNoComparison() throws {
        let today = date(2026, 9, 15)
        try insert("餐饮·三餐", 600, .expense, date(2026, 9, 5))

        let report = try report(month: "2026-12", today: today)
        XCTAssertEqual(report.month, "2026-12")
        XCTAssertFalse(report.isPartial, "未来月不是部分月")
        XCTAssertNil(report.asOf)
        XCTAssertEqual(report.expenseTotalCents, 0)
        XCTAssertEqual(report.incomeTotalCents, 0)
        XCTAssertTrue(report.expenseByCategory.isEmpty)
        XCTAssertFalse(report.comparison.applicable)
        XCTAssertEqual(report.comparison.reason, "目标月尚未开始，不做环比")
        XCTAssertEqual(report.trend.count, 12)
        XCTAssertEqual(report.trend.first?.month, "2026-01")
        XCTAssertEqual(report.trend.last?.month, "2026-12")
        // 趋势上界同样截到 today：2026-09 的历史数据仍如实展示，2026-10 起为 0。
        XCTAssertEqual(report.trend.first { $0.month == "2026-09" }?.expenseCents, 600)
        XCTAssertEqual(report.trend.first { $0.month == "2026-10" }?.expenseCents, 0)

        let alertsResult = try alerts(month: "2026-12", today: today)
        XCTAssertFalse(alertsResult.isPartial)
        XCTAssertFalse(alertsResult.evaluated)
        XCTAssertEqual(alertsResult.reason, "目标月尚未开始，不做异常提醒")
    }

    func testTrendWindowIsTwelveMonthsEndingAtTargetWithZeros() throws {
        let today = date(2026, 9, 15)
        try insert("餐饮·三餐", 700, .expense, date(2025, 4, 10))
        try insert("工资薪酬·工资", 5000, .income, date(2026, 3, 20))

        let report = try report(month: "2026-03", today: today)
        XCTAssertEqual(report.trend.count, 12)
        XCTAssertEqual(report.trend.first?.month, "2025-04")
        XCTAssertEqual(report.trend.last?.month, "2026-03")
        XCTAssertEqual(report.trend.map { $0.month }, report.trend.map { $0.month }.sorted(), "升序")
        XCTAssertEqual(report.trend.first?.expenseCents, 700)
        XCTAssertEqual(report.trend.last?.incomeCents, 5000)
        XCTAssertEqual(report.trend.first { $0.month == "2026-01" }?.expenseCents, 0)
        XCTAssertEqual(report.trend.first { $0.month == "2025-05" }?.incomeCents, 0)
    }

    // MARK: - 异常提醒（严格大于 / 历史不足 / 基线 0 / 当月 0）

    /// 基线 = 前 3 个完整自然月（2026-05/06/07）餐饮合计 3000 → 月均 1000；n=2 → 阈值 2000。
    private func insertAlertBaseline() throws {
        try insert("餐饮·三餐", 1000, .expense, date(2026, 5, 5))
        try insert("餐饮·三餐", 1000, .expense, date(2026, 6, 5))
        try insert("餐饮·三餐", 1000, .expense, date(2026, 7, 5))
    }

    func testAlertTriggersOnlyWhenStrictlyAboveThreshold() throws {
        let today = date(2026, 9, 15)
        try insertAlertBaseline()
        try insert("餐饮·三餐", 2001, .expense, date(2026, 8, 5))   // 恰好超过 2000 → 触发

        let result = try alerts(month: "2026-08", today: today)
        XCTAssertTrue(result.evaluated)
        XCTAssertNil(result.reason)
        XCTAssertEqual(result.thresholdN, 2.0)
        XCTAssertEqual(result.alerts.count, 1)
        let alert = try XCTUnwrap(result.alerts.first)
        XCTAssertEqual(alert.categoryName, "餐饮")
        XCTAssertEqual(alert.monthTotalCents, 2001)
        XCTAssertEqual(alert.baselineAvg, 1000.0, accuracy: 1e-9)
        XCTAssertEqual(alert.ratio, 2.0, accuracy: 1e-9)   // 2001×3/3000 = 2.001 → round 2 = 2.0
        XCTAssertEqual(alert.n, 2.0)
        XCTAssertTrue(result.notes.isEmpty)
    }

    func testAlertNotTriggeredWhenMonthEqualsThresholdExactly() throws {
        let today = date(2026, 9, 15)
        try insertAlertBaseline()
        try insert("餐饮·三餐", 2000, .expense, date(2026, 8, 5))   // 恰好等于阈值 → 不触发

        let result = try alerts(month: "2026-08", today: today)
        XCTAssertTrue(result.evaluated)
        XCTAssertTrue(result.alerts.isEmpty, "严格大于才触发")
        XCTAssertTrue(result.notes.isEmpty, "基线非 0 且当月 > 0 → 既不报也不提示")
    }

    func testAlertNotTriggeredWhenMonthBelowThreshold() throws {
        let today = date(2026, 9, 15)
        try insertAlertBaseline()
        try insert("餐饮·三餐", 1000, .expense, date(2026, 8, 5))

        let result = try alerts(month: "2026-08", today: today)
        XCTAssertTrue(result.evaluated)
        XCTAssertTrue(result.alerts.isEmpty)
    }

    func testAlertHistoryInsufficientSkipsEvaluation() throws {
        let today = date(2026, 9, 15)
        try insert("餐饮·三餐", 1000, .expense, date(2026, 6, 5))   // 最早交易 2026-06 > 基线首月 2026-05
        try insert("餐饮·三餐", 9000, .expense, date(2026, 8, 5))

        let result = try alerts(month: "2026-08", today: today)
        XCTAssertFalse(result.evaluated)
        XCTAssertEqual(result.reason, "账本历史不足 3 个完整自然月，暂不预警")
        XCTAssertTrue(result.alerts.isEmpty)
        XCTAssertTrue(result.notes.isEmpty)
    }

    func testAlertBaselineZeroProducesNoteAndMonthZeroProducesNothing() throws {
        let today = date(2026, 9, 15)
        try insertAlertBaseline()                                          // 餐饮基线 > 0
        try insert("购物消费·日用品", 400, .expense, date(2026, 8, 7))       // 该类前 3 月无支出 → notes

        let result = try alerts(month: "2026-08", today: today)
        XCTAssertTrue(result.evaluated)
        XCTAssertTrue(result.alerts.isEmpty, "基线为 0 不猜阈值、不报；餐饮当月为 0 也不报")
        XCTAssertEqual(result.notes.count, 1)
        let note = try XCTUnwrap(result.notes.first)
        XCTAssertEqual(note.categoryName, "购物消费")
        XCTAssertEqual(note.reason, "该类近 3 月无支出，暂不预警")
    }

    func testAlertsSortByRatioDescending() throws {
        let today = date(2026, 9, 15)
        try insert("餐饮·三餐", 1000, .expense, date(2026, 5, 5))
        try insert("交通出行·打车", 100, .expense, date(2026, 5, 6))
        try insert("餐饮·三餐", 1000, .expense, date(2026, 6, 5))
        try insert("交通出行·打车", 100, .expense, date(2026, 6, 6))
        try insert("餐饮·三餐", 1000, .expense, date(2026, 7, 5))
        try insert("交通出行·打车", 100, .expense, date(2026, 7, 6))
        try insert("餐饮·三餐", 3000, .expense, date(2026, 8, 5))          // ratio 3.0
        try insert("交通出行·打车", 201, .expense, date(2026, 8, 6))       // 201×3/300 = 2.01 > 2.0

        let result = try alerts(month: "2026-08", today: today)
        XCTAssertEqual(result.alerts.map { $0.categoryName }, ["餐饮", "交通出行"], "最异常在前")
        assertClose(result.alerts.map { $0.ratio }, [3.0, 2.01])
    }

    // MARK: - 舍入（与 Python `round` / Android `BigDecimal HALF_EVEN` 同口径）

    func testPythonRoundMatchesReferenceHalfEven() throws {
        // NSDecimalNumber.doubleValue 可能偏差 1 ULP，故用 1e-12 容差（半偶/半上仍可区分）。
        XCTAssertEqual(ReportService.pythonRound(0.5, digits: 0), 0.0, accuracy: 1e-12)
        XCTAssertEqual(ReportService.pythonRound(1.5, digits: 0), 2.0, accuracy: 1e-12)
        XCTAssertEqual(ReportService.pythonRound(2.5, digits: 0), 2.0, accuracy: 1e-12)
        XCTAssertEqual(ReportService.pythonRound(-2.5, digits: 0), -2.0, accuracy: 1e-12)
        XCTAssertEqual(ReportService.pythonRound(0.375, digits: 2), 0.38, accuracy: 1e-12)
        XCTAssertEqual(ReportService.pythonRound(0.125, digits: 2), 0.12, accuracy: 1e-12)
        XCTAssertEqual(ReportService.pythonRound(0.125, digits: 1), 0.1, accuracy: 1e-12)
        XCTAssertEqual(ReportService.pythonRound(44.44444444444444, digits: 1), 44.4, accuracy: 1e-12)
        XCTAssertEqual(ReportService.pythonRound(73.11538461538461, digits: 2), 73.12, accuracy: 1e-12)
    }

    // MARK: - DAO 全量读取（月报数据入口）

    func testDaoTransactionsReturnsAllRowsNewestFirstWithFullFields() throws {
        try insert("餐饮·三餐", 100, .expense, date(2026, 8, 1))
        try insert("工资薪酬·工资", 5000, .income, date(2026, 9, 1))
        try insert("交通出行·打车", 200, .expense, date(2026, 7, 15))

        let rows = try dao.transactions()
        XCTAssertEqual(rows.count, 3, "全量读取（不受分页/筛选影响）")
        XCTAssertEqual(rows.map { $0.txDate.description }, ["2026-09-01", "2026-08-01", "2026-07-15"])
        XCTAssertEqual(rows.first?.txType, .income)
        XCTAssertEqual(rows.first?.amountCents, 5000)
        XCTAssertEqual(catalog.pathOf(rows.first?.categoryId), "工资薪酬·工资")
        XCTAssertEqual(rows.first?.payMethod, .other)
        XCTAssertEqual(rows.first?.classificationSource, .manual)
    }
}

// 查账服务的行为测试（真实 SQLite 内存库 + 本地确定性解析边界）。
//
// 覆盖范围（对齐 IOS-TASKBOOK §iOS-7「冻结样本 + 澄清正例 + 本地解析边界」）：
// 时间解析（N 天/周、相对月、今天、指定月、起止范围、颠倒/混杂）、类目解析（一级/叶子/长名覆盖/
// 方向冲突/同名跨方向/多候选/无命中）、四态映射（ok/clarify/unsupported/error）、
// 空结果与窗口截断（当月上界到 today、空库 0/0 笔）。
import XCTest
@testable import BookkeeperCore

final class AskServiceTests: XCTestCase {

    private var store: LedgerStore!
    private var dao: LedgerDao!
    private var catalog: CategoryCatalog!
    private var today: LocalDate!

    override func setUpWithError() throws {
        store = try LedgerStore(path: ":memory:")
        dao = LedgerDao(store: store)
        catalog = try dao.catalog()
        today = LocalDate(year: 2026, month: 9, day: 5)
    }

    override func tearDownWithError() throws {
        store?.close()
    }

    // MARK: - 辅助

    private func date(_ year: Int, _ month: Int, _ day: Int) -> LocalDate {
        LocalDate(year: year, month: month, day: day)
    }

    private func stub(_ intent: AskIntent?, _ timeType: AskTimeType?) -> AskIntentClient {
        FixedIntentClient(.ok(intent: intent, timeType: timeType))
    }

    private final class FixedIntentClient: AskIntentClient {
        private let outcome: IntentOutcome
        private(set) var calls = 0

        init(_ outcome: IntentOutcome) {
            self.outcome = outcome
        }

        func intent(text: String) -> IntentOutcome {
            calls += 1
            return outcome
        }
    }

    private func spec(_ text: String, _ llmTimeType: AskTimeType) -> AskService.TimeSpec? {
        AskService.resolveTime(text: text, today: today, llmTimeType: llmTimeType)
    }

    private func ask(_ text: String, _ intent: AskIntent?, _ timeType: AskTimeType?) throws -> AskResult {
        try AskService.ask(dao: dao, catalog: catalog, text: text, today: today,
                           intentClient: stub(intent, timeType))
    }

    @discardableResult
    private func insert(_ path: String, _ amountCents: Cents, _ txType: TxType, _ txDate: LocalDate) throws -> String {
        let leaf = try XCTUnwrap(catalog.leafByPath(path), "预置类目缺失：\(path)")
        return try dao.insertTransaction(txType: txType, amountCents: amountCents, categoryId: leaf.id,
                                         txDate: txDate, remark: nil)
    }

    // MARK: - 时间解析边界

    func testRelativeMonthAndTodayWindows() throws {
        let thisMonth = try XCTUnwrap(spec("这个月花了多少", .thisMonth))
        XCTAssertEqual(thisMonth.type, .thisMonth)
        XCTAssertEqual(thisMonth.from, date(2026, 9, 1))
        XCTAssertEqual(thisMonth.to, today)

        let lastMonth = try XCTUnwrap(spec("上个月支出了多少", .lastMonth))
        XCTAssertEqual(lastMonth.from, date(2026, 8, 1))
        XCTAssertEqual(lastMonth.to, date(2026, 8, 31))

        let todaySpec = try XCTUnwrap(spec("今天支出了多少", .today))
        XCTAssertEqual(todaySpec.from, today)
        XCTAssertEqual(todaySpec.to, today)

        // 1 月查询"上个月" → 跨年到上一年 12 月
        let january = LocalDate(year: 2026, month: 1, day: 10)
        let previous = try XCTUnwrap(AskService.resolveTime(text: "上个月收入多少", today: january, llmTimeType: .lastMonth))
        XCTAssertEqual(previous.from, date(2025, 12, 1))
        XCTAssertEqual(previous.to, date(2025, 12, 31))
    }

    func testRecentDaysWindows() throws {
        let sevenDays = try XCTUnwrap(spec("近 7 天支出多少", .recentDays))
        XCTAssertEqual(sevenDays.from, date(2026, 8, 30), "近 N 天含今天")
        XCTAssertEqual(sevenDays.to, today)

        let threeDays = try XCTUnwrap(spec("近三天支出多少", .recentDays))
        XCTAssertEqual(threeDays.from, date(2026, 9, 3))

        let oneWeek = try XCTUnwrap(spec("近一周支出多少", .recentDays))
        XCTAssertEqual(oneWeek.from, date(2026, 8, 30))
    }

    func testMonthWindowsCapAtToday() throws {
        let explicit = try XCTUnwrap(spec("2026-03 月支出合计", .month))
        XCTAssertEqual(explicit.from, date(2026, 3, 1))
        XCTAssertEqual(explicit.to, date(2026, 3, 31))

        let current = try XCTUnwrap(spec("2026-09 月支出多少", .month))
        XCTAssertEqual(current.to, today, "当前月窗口上界截到 today")

        let bare = try XCTUnwrap(spec("3月支出了多少", .month))
        XCTAssertEqual(bare.from, date(2026, 3, 1), "裸月份取 today 的年份")
    }

    func testRangeWindowsAndRejections() throws {
        let absolute = try XCTUnwrap(spec("从2026-08-01到2026-08-31支出了多少", .range))
        XCTAssertEqual(absolute.from, date(2026, 8, 1))
        XCTAssertEqual(absolute.to, date(2026, 8, 31))

        let bareDay = try XCTUnwrap(spec("从2026-08-01到31日", .range))
        XCTAssertEqual(bareDay.to, date(2026, 8, 31), "右端仅 N 日（句末）→ 沿用左端年月")
        XCTAssertNil(spec("从2026-08-01到31日支出了多少", .range),
                     "右端带其它文字 → 无法本地确定 → 澄清（与金标 B10 一致）")

        let reversed = spec("从2026-09-05到2026-08-01支出了多少", .range)
        XCTAssertNil(reversed, "起止颠倒 → 澄清")

        let mixed = spec("上个月从2026-08-01到2026-08-31支出了多少", .range)
        XCTAssertNil(mixed, "与其它时间表达混杂 → 澄清")

        let toNow = try XCTUnwrap(spec("从2026-08-01到现在", .range))
        XCTAssertEqual(toNow.to, today, "右端为独立的今天类词时可解析")
        XCTAssertNil(spec("从2026-09-01到现在支出了多少", .range),
                     "右端带其它文字 → 澄清（与金标 B11 一致）")
    }

    func testUnresolvableOrAmbiguousTimeWords() throws {
        XCTAssertNil(spec("近几天支出了多少", .recentDays), "无 N → 澄清")
        XCTAssertNil(spec("上月和这个月共花了多少", .thisMonth), "多个时间表达 → 澄清")
        XCTAssertNil(spec("这阵子开销多少", .thisMonth), "无可用时间表达 → 澄清")
        XCTAssertNil(spec("3月和4月各花了多少", .month), "两个不同月份 → 澄清")
        XCTAssertEqual(AskService.parseNDays("近0天支出"), nil, "N 必须 > 0")
        XCTAssertEqual(AskService.parseNDays("近两周支出"), 14)
        XCTAssertEqual(AskService.parseNDays("过去十天支出"), 10, "汉字数字")
    }

    func testDateTokenParsing() throws {
        XCTAssertEqual(AskService.dateFromToken("昨天", today: today), date(2026, 9, 4))
        XCTAssertEqual(AskService.dateFromToken("昨天上午", today: today), date(2026, 9, 4))
        XCTAssertEqual(AskService.dateFromToken("现在", today: today), today)
        XCTAssertEqual(AskService.dateFromToken("至今", today: today), today)
        XCTAssertEqual(AskService.dateFromToken("2026-08-01", today: today), date(2026, 8, 1))
        XCTAssertEqual(AskService.dateFromToken("2026年8月1日", today: today), date(2026, 8, 1))
        XCTAssertEqual(AskService.dateFromToken("8月1日", today: today), date(2026, 8, 1))
        XCTAssertNil(AskService.dateFromToken("2月30日", today: today), "非法日期不猜")
        XCTAssertNil(AskService.dateFromToken("", today: today))
    }

    // MARK: - 类目解析边界

    func testCategoryResolutionTopLeafAndLongNamePrecedence() throws {
        let top = AskService.resolveCategory(catalog: catalog, text: "这个月餐饮花了多少", direction: .expense)
        XCTAssertEqual(top.name, "餐饮")
        XCTAssertEqual(top.reason, nil)
        let mealLeafIds = try XCTUnwrap(top.leafIds).sorted()
        let expectedLeafIds = try XCTUnwrap(catalog.topByName("餐饮")).id
        XCTAssertEqual(mealLeafIds, catalog.leavesOf(topId: expectedLeafIds).map { $0.id }.sorted(),
                       "命中一级 → 其全部叶子")

        let leaf = AskService.resolveCategory(catalog: catalog, text: "这个月三餐花了多少", direction: .expense)
        XCTAssertEqual(leaf.name, "三餐")
        XCTAssertEqual(leaf.leafIds, [try XCTUnwrap(catalog.leafByPath("餐饮·三餐")).id])

        // 长名覆盖短名：「红包礼金」优先于其子串「红包」
        let longName = AskService.resolveCategory(catalog: catalog, text: "这个月红包礼金收入多少", direction: .income)
        XCTAssertEqual(longName.name, "红包礼金")
        XCTAssertEqual(longName.reason, nil, "同名跨方向时按方向取对应节点，不算歧义")
    }

    func testCategoryResolutionClarifiesOnConflictOrAmbiguity() throws {
        let mismatch = AskService.resolveCategory(catalog: catalog, text: "这个月工资支出了多少", direction: .expense)
        XCTAssertNil(mismatch.leafIds)
        XCTAssertEqual(mismatch.reason, "“工资”与本次查询的收支方向不一致，请确认类目",
                       "命中的是叶子名「工资」（与金标 B16 一致）")

        let multiple = AskService.resolveCategory(catalog: catalog, text: "这个月打车和外卖花了多少", direction: .expense)
        XCTAssertNil(multiple.leafIds)
        XCTAssertEqual(multiple.reason, "“外卖、打车”同时指向多个类目，请明确要查哪一个",
                       "并列按树序（与金标 B18 一致）")

        let none = AskService.resolveCategory(catalog: catalog, text: "这个月花了多少", direction: .expense)
        XCTAssertNil(none.leafIds)
        XCTAssertNil(none.reason, "无类目命中 → 全量查询，不澄清")
    }

    // MARK: - 四态与空结果

    func testEmptyLedgerReturnsZeroInsteadOfClarify() throws {
        let expense = try ask("这个月花了多少钱", .expenseTotal, .thisMonth)
        XCTAssertEqual(expense.status, "ok")
        XCTAssertEqual(expense.amountCents, 0)
        XCTAssertEqual(expense.periodFrom, "2026-09-01")
        XCTAssertEqual(expense.periodTo, "2026-09-05")

        let count = try ask("这个月共记了几笔账", .count, .thisMonth)
        XCTAssertEqual(count.count, 0)

        let balance = try ask("这个月结余多少", .balance, .thisMonth)
        XCTAssertEqual(balance.amountCents, 0)
    }

    func testNumbersAreAggregatedFromLocalLedger() throws {
        try insert("餐饮·三餐", 300, .expense, date(2026, 9, 1))
        try insert("餐饮·外卖", 100, .expense, date(2026, 9, 3))
        try insert("交通出行·打车", 600, .expense, date(2026, 9, 4))
        try insert("工资薪酬·工资", 500000, .income, date(2026, 9, 2))
        try insert("餐饮·三餐", 9999, .expense, date(2026, 9, 20))   // 未来 → 不入当月窗口
        try insert("餐饮·三餐", 8888, .expense, date(2026, 8, 30))   // 上月 → 不入本月窗口

        let expense = try ask("这个月花了多少钱", .expenseTotal, .thisMonth)
        XCTAssertEqual(expense.amountCents, 1000)
        let income = try ask("本月收入多少", .incomeTotal, .thisMonth)
        XCTAssertEqual(income.amountCents, 500000)
        let balance = try ask("这个月结余多少", .balance, .thisMonth)
        XCTAssertEqual(balance.amountCents, 499000)
        let count = try ask("这个月共记了几笔账", .count, .thisMonth)
        XCTAssertEqual(count.count, 4)
        let mealOnly = try ask("这个月餐饮花了多少", .expenseTotal, .thisMonth)
        XCTAssertEqual(mealOnly.amountCents, 400, "类目查询只统计该一级类目（含其二级叶子）")
        XCTAssertEqual(mealOnly.categoryName, "餐饮")
        let mealsCount = try ask("这个月餐饮记了几笔", .count, .thisMonth)
        XCTAssertEqual(mealsCount.count, 2)
    }

    func testFourStatesMapping() throws {
        let unsupported = try ask("我预算还剩多少", .unsupported, .unsupported)
        XCTAssertEqual(unsupported.status, "unsupported")
        XCTAssertEqual(unsupported.reason, AskService.unsupportedReason)
        XCTAssertNil(unsupported.amountCents)

        // intent=unsupported 优先于 time_type
        let unsupportedWithTime = try ask("我预算还剩多少", .unsupported, .thisMonth)
        XCTAssertEqual(unsupportedWithTime.status, "unsupported")

        // 时间类型缺失 / unsupported → 澄清
        let missingTime = try ask("这个月花了多少", .expenseTotal, nil)
        XCTAssertEqual(missingTime.status, "clarify")
        XCTAssertEqual(missingTime.question, AskService.clarifyNoTime)
        XCTAssertEqual(missingTime.intent, .expenseTotal)

        // 非法 intent / 非法 time_type → 澄清（枚举归一为 nil）
        let invalidIntent = try AskService.ask(
            dao: dao, catalog: catalog, text: "这个月花了多少", today: today,
            intentClient: FixedIntentClient(.ok(intent: nil, timeType: .thisMonth))
        )
        XCTAssertEqual(invalidIntent.status, "clarify")
        XCTAssertNil(invalidIntent.intent)
        XCTAssertEqual(invalidIntent.timeType, .thisMonth)

        let invalidTime = try AskService.ask(
            dao: dao, catalog: catalog, text: "这个月花了多少", today: today,
            intentClient: FixedIntentClient(.ok(intent: .expenseTotal, timeType: nil))
        )
        XCTAssertEqual(invalidTime.status, "clarify")
        XCTAssertEqual(invalidTime.intent, .expenseTotal)

        // 本地时间与 LLM 时间类型不一致 → 澄清（不答非所问）
        let conflict = try ask("上个月支出了多少", .expenseTotal, .thisMonth)
        XCTAssertEqual(conflict.status, "clarify")
        XCTAssertEqual(conflict.question, AskService.clarifyTimeMismatch)

        // 通道不可解析 → 澄清；通道错误 → error（不降级编数字）
        let badShape = try AskService.ask(dao: dao, catalog: catalog, text: "这个月花了多少", today: today,
                                          intentClient: FixedIntentClient(.badResponse))
        XCTAssertEqual(badShape.status, "clarify")
        XCTAssertEqual(badShape.question, AskService.clarifyNotUnderstood)

        let failure = try AskService.ask(dao: dao, catalog: catalog, text: "这个月花了多少", today: today,
                                         intentClient: FixedIntentClient(.failure(code: "timeout", message: "AI 响应超时")))
        XCTAssertEqual(failure.status, "error")
        XCTAssertEqual(failure.errorCode, "timeout")
        XCTAssertEqual(failure.error, "AI 响应超时")
        XCTAssertNil(failure.amountCents)
    }

    func testEmptyTextClarifiesBeforeCallingChannel() throws {
        let client = FixedIntentClient(.ok(intent: .expenseTotal, timeType: .thisMonth))
        let result = try AskService.ask(dao: dao, catalog: catalog, text: "   ", today: today, intentClient: client)
        XCTAssertEqual(result.status, "clarify")
        XCTAssertEqual(result.question, AskService.clarifyEmpty)
        XCTAssertEqual(client.calls, 0, "空文本不得浪费一次 LLM 调用")
    }

    func testTraceCarriesOnlyLocalResolutionAndEnums() throws {
        try insert("餐饮·三餐", 300, .expense, date(2026, 9, 2))
        let result = try AskService.ask(
            dao: dao, catalog: catalog, text: "这个月餐饮花了多少", today: today,
            intentClient: stub(.expenseTotal, .thisMonth), trace: true
        )
        let trace = try XCTUnwrap(result.trace)
        XCTAssertEqual(trace.intent, "expense_total")
        XCTAssertEqual(trace.timeType, "this_month")
        XCTAssertEqual(trace.localType, "this_month")
        XCTAssertEqual(trace.from, "2026-09-01")
        XCTAssertEqual(trace.to, "2026-09-05")
        XCTAssertEqual(trace.category, "餐饮")
    }
}

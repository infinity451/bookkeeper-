// 预算 + 建议的行为测试（真实 SQLite 内存库 + DAO + Service）。
//
// 覆盖范围（对齐 IOS-TASKBOOK §iOS-6「设置校验/悬空/进度/建议」）：
// 设置矩阵（金额 ≤0 / total 带类目 / 分类缺参 / 类目不存在 / 叶子 / 收入）、同 scope 覆盖更新、
// 悬空预算（类目删除后 SET NULL，只标记不计算）、DB 级唯一约束与 NULL 语义、
// 进度窗口（当月 1 日..today、只算支出）与 level 边界（恰好用满不超支 / +1 分即超支 / 80% near）、
// 建议（未设预算不调用、ok/error/bad_response、摘要不含明细、排序确定性）与展示文本口径。
import XCTest
@testable import BookkeeperCore

final class BudgetServiceTests: XCTestCase {

    private var store: LedgerStore!
    private var dao: LedgerDao!
    private var catalog: CategoryCatalog!

    override func setUpWithError() throws {
        store = try LedgerStore(path: ":memory:")
        dao = LedgerDao(store: store)
        catalog = try dao.catalog()
    }

    override func tearDownWithError() throws {
        store?.close()
    }

    // MARK: - 辅助

    private func date(_ year: Int, _ month: Int, _ day: Int) -> LocalDate {
        LocalDate(year: year, month: month, day: day)
    }

    private func topId(_ name: String) throws -> String {
        try XCTUnwrap(catalog.topByName(name), "预置一级类目缺失：\(name)").id
    }

    @discardableResult
    private func insertExpense(_ path: String, _ amountCents: Cents, _ txDate: LocalDate, remark: String? = nil) throws -> String {
        let leaf = try XCTUnwrap(catalog.leafByPath(path), "预置类目缺失：\(path)")
        return try dao.insertTransaction(txType: .expense, amountCents: amountCents, categoryId: leaf.id,
                                         txDate: txDate, remark: remark)
    }

    @discardableResult
    private func insertIncome(_ path: String, _ amountCents: Cents, _ txDate: LocalDate) throws -> String {
        let leaf = try XCTUnwrap(catalog.leafByPath(path), "预置类目缺失：\(path)")
        return try dao.insertTransaction(txType: .income, amountCents: amountCents, categoryId: leaf.id,
                                         txDate: txDate, remark: nil)
    }

    private func progress(today: LocalDate) throws -> BudgetProgress {
        try BudgetService.budgetProgress(dao: dao, catalog: catalog, today: today)
    }

    private final class StubAdviceClient: BudgetAdviceClient {
        private let outcome: AdviceOutcome
        private(set) var calls = 0
        private(set) var lastSummaryText: String?

        init(_ outcome: AdviceOutcome) {
            self.outcome = outcome
        }

        func advise(summaryText: String) -> AdviceOutcome {
            calls += 1
            lastSummaryText = summaryText
            return outcome
        }
    }

    // MARK: - 设置校验

    func testSetBudgetRejectsInvalidInputsWithoutWriting() throws {
        let mealTop = try topId("餐饮")
        let cases: [(String, BudgetScope, Cents, String?, String)] = [
            ("amount_zero", .total, 0, nil, "预算金额必须为大于 0 的整数（分）"),
            ("amount_negative", .total, -1, nil, "预算金额必须为大于 0 的整数（分）"),
            ("total_with_category", .total, 100, mealTop, "总预算不允许指定类目"),
            ("category_missing_arg", .category, 100, nil, "分类预算必须指定一级类目"),
            ("category_not_found", .category, 100, "不存在的类目", "类目不存在"),
            ("category_leaf", .category, 100, try XCTUnwrap(catalog.leafByPath("餐饮·三餐")).id,
             "分类预算只能设置到一级类目"),
            ("category_income", .category, 100, try topId("工资薪酬"), "分类预算只能设置到支出一级类目"),
        ]

        for (id, scope, amount, categoryId, message) in cases {
            XCTAssertThrowsError(
                try BudgetService.setBudget(dao: dao, catalog: catalog, scopeType: scope,
                                            amountCents: amount, categoryId: categoryId),
                "\(id) 期望被拒"
            ) { error in
                XCTAssertEqual("\(error)", message, "\(id) 错误文案")
            }
        }
        XCTAssertEqual(try dao.budgets().count, 0, "被拒的输入不得留下预算行")
    }

    func testSetBudgetUpsertsSameScopeInsteadOfAddingRows() throws {
        try BudgetService.setBudget(dao: dao, catalog: catalog, scopeType: .total, amountCents: 100000)
        try BudgetService.setBudget(dao: dao, catalog: catalog, scopeType: .total, amountCents: 200000)
        let mealTop = try topId("餐饮")
        try BudgetService.setBudget(dao: dao, catalog: catalog, scopeType: .category, amountCents: 500, categoryId: mealTop)
        try BudgetService.setBudget(dao: dao, catalog: catalog, scopeType: .category, amountCents: 700, categoryId: mealTop)

        let rows = try dao.budgets()
        XCTAssertEqual(rows.count, 2, "total 与每个一级类目各占一行")
        XCTAssertEqual(rows.first { $0.scopeType == .total }?.amountCents, 200000, "同 scope 覆盖更新")
        XCTAssertEqual(rows.first { $0.categoryId == mealTop }?.amountCents, 700)

        let budgets = try BudgetService.getBudgets(dao: dao, catalog: catalog)
        XCTAssertEqual(budgets.total?.amountCents, 200000)
        XCTAssertEqual(budgets.categories.map { $0.categoryName }, ["餐饮"])
        XCTAssertTrue(budgets.orphans.isEmpty)
    }

    func testUnsetBudgetIsNotZeroBudget() throws {
        let budgets = try BudgetService.getBudgets(dao: dao, catalog: catalog)
        XCTAssertNil(budgets.total, "未设置 ≠ 预算为 0")
        XCTAssertTrue(budgets.categories.isEmpty)

        let progress = try progress(today: date(2026, 9, 5))
        XCTAssertNil(progress.total)
        XCTAssertTrue(progress.categories.isEmpty)
        XCTAssertTrue(progress.orphans.isEmpty)
        XCTAssertEqual(progress.month, "2026-09")
        XCTAssertEqual(progress.asOf, "2026-09-05")
    }

    // MARK: - 悬空预算（类目删除 → ON DELETE SET NULL）

    func testDeletingBudgetedCategoryKeepsOrphanBudgetWithoutCalculation() throws {
        let customTop = try dao.insertCategory(name: "测试支出", parentId: nil, sortOrder: 900,
                                              kind: .expense, isSystem: false)
        // 新类目落库后必须用**新目录**（服务按目录校验"必须是现有一级支出类目"）。
        let catalogAfterInsert = try dao.catalog()
        try BudgetService.setBudget(dao: dao, catalog: catalogAfterInsert, scopeType: .category,
                                    amountCents: 500, categoryId: customTop)

        let deleted = try dao.deleteCategory(customTop, rules: try BuiltinRuleRepository.load())
        XCTAssertTrue(deleted.ok, "预算引用不应阻止删除类目（不扩展 Stage 0/1 删除保护）")

        let reloadedCatalog = try dao.catalog()
        let budgets = try BudgetService.getBudgets(dao: dao, catalog: reloadedCatalog)
        XCTAssertTrue(budgets.categories.isEmpty)
        XCTAssertEqual(budgets.orphans.count, 1)
        XCTAssertTrue(try XCTUnwrap(budgets.orphans.first).categoryDeleted)
        XCTAssertEqual(try XCTUnwrap(budgets.orphans.first).amountCents, 500)
        XCTAssertEqual(try dao.budgets().count, 1, "预算记录保留（category_id 变 NULL）")
        XCTAssertNil(try XCTUnwrap(try dao.budgets().first).categoryId)

        let progress = try BudgetService.budgetProgress(dao: dao, catalog: reloadedCatalog, today: date(2026, 9, 5))
        XCTAssertTrue(progress.categories.isEmpty, "悬空预算不参与正常分类计算")
        XCTAssertEqual(progress.orphans.count, 1)
        XCTAssertEqual(progress.orphans.first?.budgetCents, 500)
    }

    func testUniqueConstraintAndNullSemanticsMatchReference() throws {
        let mealTop = try topId("餐饮")
        try dao.insertBudget(scopeType: .category, categoryId: mealTop, amountCents: 500)
        XCTAssertThrowsError(
            try dao.insertBudget(scopeType: .category, categoryId: mealTop, amountCents: 700),
            "同一类目重复插入应被唯一约束拒绝"
        )

        // SQLite 的 UNIQUE 不约束 NULL（与 Web/Android 实测一致）：DB 级允许多条 total / 多条悬空，
        // 语义由服务层保证（total upsert；悬空只标记不计算）。
        try dao.insertBudget(scopeType: .total, categoryId: nil, amountCents: 100000)
        try dao.insertBudget(scopeType: .total, categoryId: nil, amountCents: 200000)
        try dao.insertBudget(scopeType: .category, categoryId: nil, amountCents: 300)
        try dao.insertBudget(scopeType: .category, categoryId: nil, amountCents: 400)
        XCTAssertEqual(try dao.budgets().count, 5)

        let budgets = try BudgetService.getBudgets(dao: dao, catalog: catalog)
        XCTAssertEqual(budgets.categories.count, 1)
        XCTAssertEqual(budgets.orphans.count, 2)
        XCTAssertNotNil(budgets.total, "多条 total 行时取查询顺序中的第一条（服务层不会产生该状态）")
    }

    // MARK: - 当月进度

    func testProgressWindowOnlyCountsCurrentMonthUpToToday() throws {
        let today = date(2026, 9, 5)
        try BudgetService.setBudget(dao: dao, catalog: catalog, scopeType: .total, amountCents: 100000)
        try insertExpense("餐饮·三餐", 300, date(2026, 9, 1))
        try insertExpense("餐饮·外卖", 100, date(2026, 9, 3))
        try insertExpense("交通出行·打车", 600, date(2026, 9, 4))
        try insertExpense("餐饮·三餐", 9999, date(2026, 8, 31))       // 上月 → 不计
        try insertExpense("餐饮·三餐", 8888, date(2026, 9, 20))       // 未来 → 不计
        try insertIncome("工资薪酬·工资", 500000, date(2026, 9, 2))    // 收入 → 不计

        let progress = try progress(today: today)
        let total = try XCTUnwrap(progress.total)
        XCTAssertEqual(total.budgetCents, 100000)
        XCTAssertEqual(total.spentCents, 1000, "只算当月 1 日..today 的支出")
        XCTAssertEqual(total.remainingCents, 99000)
        XCTAssertEqual(try XCTUnwrap(total.usagePct), 1.0, accuracy: 1e-9)
        XCTAssertFalse(total.over)
        XCTAssertEqual(total.level, "normal")
        XCTAssertEqual(progress.month, "2026-09")
        XCTAssertEqual(progress.asOf, "2026-09-05")
    }

    func testCategoryBudgetAggregatesItsLeavesAndLevelBoundaries() throws {
        let today = date(2026, 9, 5)
        let mealTop = try topId("餐饮")
        let taxiTop = try topId("交通出行")
        try BudgetService.setBudget(dao: dao, catalog: catalog, scopeType: .category, amountCents: 400, categoryId: mealTop)
        try BudgetService.setBudget(dao: dao, catalog: catalog, scopeType: .category, amountCents: 100, categoryId: taxiTop)
        try insertExpense("餐饮·三餐", 300, today)
        try insertExpense("餐饮·外卖", 100, today)     // 分类预算含其全部二级叶子 → 恰好 400
        try insertExpense("交通出行·打车", 101, today) // 超出 1 分

        let progress = try progress(today: today)
        let meal = try XCTUnwrap(progress.categories.first { $0.categoryName == "餐饮" })
        XCTAssertEqual(meal.spentCents, 400, "分类预算含其全部二级叶子")
        XCTAssertEqual(meal.remainingCents, 0)
        XCTAssertEqual(try XCTUnwrap(meal.usagePct), 100.0, accuracy: 1e-9)
        XCTAssertFalse(meal.over, "恰好用满不算超支（超支 = 严格大于）")
        XCTAssertEqual(meal.level, "near", "使用率 ≥80% 且未超支 → near")

        let taxi = try XCTUnwrap(progress.categories.first { $0.categoryName == "交通出行" })
        XCTAssertEqual(taxi.spentCents, 101, "+1 分即超支")
        XCTAssertEqual(taxi.remainingCents, -1, "剩余可为负")
        XCTAssertTrue(taxi.over)
        XCTAssertEqual(taxi.level, "over")
    }

    func testProgressNearThresholdAtEightyPercent() throws {
        let today = date(2026, 9, 5)
        let mealTop = try topId("餐饮")
        try BudgetService.setBudget(dao: dao, catalog: catalog, scopeType: .category, amountCents: 500, categoryId: mealTop)
        try insertExpense("餐饮·三餐", 400, today)   // 80.0% → near（不超支）

        let meal = try XCTUnwrap(try progress(today: today).categories.first)
        XCTAssertEqual(try XCTUnwrap(meal.usagePct), 80.0, accuracy: 1e-9)
        XCTAssertFalse(meal.over)
        XCTAssertEqual(meal.level, "near")
    }

    // MARK: - 建议

    func testAdviceIsEmptyWithoutBudgetsAndDoesNotCallClient() throws {
        let client = StubAdviceClient(.ok("不应被调用"))
        let result = try BudgetService.budgetAdvice(dao: dao, catalog: catalog, today: date(2026, 9, 5),
                                                    adviceClient: client)
        XCTAssertEqual(result.status, "empty")
        XCTAssertNil(result.advice)
        XCTAssertNil(result.summaryText)
        XCTAssertEqual(result.error, "尚未设置预算，无法生成调整建议")
        XCTAssertEqual(client.calls, 0, "未设置预算不得调用 LLM")
    }

    func testAdviceMapsChannelOutcomes() throws {
        let today = date(2026, 9, 5)
        try BudgetService.setBudget(dao: dao, catalog: catalog, scopeType: .total, amountCents: 100000)
        try insertExpense("餐饮·三餐", 1000, today)

        let okClient = StubAdviceClient(.ok("  本月餐饮占比较高，可减少外卖。  "))
        let ok = try BudgetService.budgetAdvice(dao: dao, catalog: catalog, today: today, adviceClient: okClient)
        XCTAssertEqual(ok.status, "ok")
        XCTAssertEqual(ok.advice, "本月餐饮占比较高，可减少外卖。", "建议文本去首尾空白、原样展示")
        XCTAssertEqual(okClient.calls, 1)
        XCTAssertEqual(ok.summaryText, okClient.lastSummaryText, "发送给通道的文本 = 返回的摘要文本")
        XCTAssertTrue(try XCTUnwrap(ok.summaryText).hasPrefix("【当月预算摘要】2026-09（数据截至 2026-09-05，剩余 25 天）"))

        let bad = try BudgetService.budgetAdvice(dao: dao, catalog: catalog, today: today,
                                                 adviceClient: StubAdviceClient(.badResponse))
        XCTAssertEqual(bad.status, "error")
        XCTAssertEqual(bad.errorCode, "bad_response")
        XCTAssertEqual(bad.error, "模型返回无法解析建议")

        let blank = try BudgetService.budgetAdvice(dao: dao, catalog: catalog, today: today,
                                                   adviceClient: StubAdviceClient(.ok("   ")))
        XCTAssertEqual(blank.status, "error")
        XCTAssertEqual(blank.errorCode, "bad_response")

        let failure = try BudgetService.budgetAdvice(
            dao: dao, catalog: catalog, today: today,
            adviceClient: StubAdviceClient(.failure(code: "timeout", message: "AI 响应超时"))
        )
        XCTAssertEqual(failure.status, "error")
        XCTAssertEqual(failure.errorCode, "timeout")
        XCTAssertEqual(failure.error, "AI 响应超时")
        XCTAssertFalse(failure.summaryText?.isEmpty ?? true, "失败时仍保留本地摘要文本供排查")
    }

    func testAdviceSummaryCarriesOnlyAggregatesAndIsOrdered() throws {
        let today = date(2026, 9, 5)
        let mealTop = try topId("餐饮")
        let taxiTop = try topId("交通出行")
        let shopTop = try topId("购物消费")
        try BudgetService.setBudget(dao: dao, catalog: catalog, scopeType: .category, amountCents: 100, categoryId: mealTop)
        try BudgetService.setBudget(dao: dao, catalog: catalog, scopeType: .category, amountCents: 200, categoryId: taxiTop)
        try BudgetService.setBudget(dao: dao, catalog: catalog, scopeType: .category, amountCents: 200, categoryId: shopTop)
        try insertExpense("餐饮·三餐", 200, today, remark: "美团外卖订单号 2026090112345678")
        try insertExpense("交通出行·打车", 100, today, remark: "楼下早餐摊")
        try insertExpense("购物消费·日用品", 100, today)

        let progress = try progress(today: today)
        let summary = BudgetService.buildAdviceSummary(progress)
        XCTAssertEqual(summary.daysLeft, 25)
        XCTAssertNil(summary.total, "未设置总预算 → summary.total 为 nil")
        XCTAssertEqual(summary.topCategories.map { $0.categoryName }, ["餐饮", "交通出行", "购物消费"],
                       "超支优先 → 使用率降序 → 类目名升序（并列确定性）")
        XCTAssertEqual(summary.topN, 5)

        let text = BudgetService.formatAdviceSummaryText(summary)
        XCTAssertTrue(text.contains("总预算：未设置"))
        XCTAssertTrue(text.contains("- 餐饮：预算 1.00 元，已支出 2.00 元，剩余 -1.00 元，使用率 200%（已超支）"))
        XCTAssertTrue(text.hasSuffix("（本摘要不含交易明细、备注、商户与支付方式。）"))
        for detail in ["美团外卖订单号", "2026090112345678", "楼下早餐摊"] {
            XCTAssertFalse(text.contains(detail), "摘要不得包含账本明细：\(detail)")
        }
        XCTAssertEqual(BudgetService.buildAdviceSummary(progress).topCategories.map { $0.categoryName },
                       summary.topCategories.map { $0.categoryName }, "同一输入结果稳定")
    }

    func testAdviceTopNLimitsCategoriesKeepingMostSevereFirst() throws {
        let today = date(2026, 9, 5)
        let tops = ["餐饮", "交通出行", "购物消费"]
        for (index, name) in tops.enumerated() {
            try BudgetService.setBudget(dao: dao, catalog: catalog, scopeType: .category,
                                        amountCents: 100, categoryId: try topId(name))
            try insertExpense(catalog.leavesOf(topId: try topId(name)).first.flatMap { catalog.pathOf($0.id) } ?? "",
                              Cents(101 + index), today)
        }

        let summary = BudgetService.buildAdviceSummary(try progress(today: today), topN: 2)
        XCTAssertEqual(summary.topCategories.count, 2, "top_n 截断")
        XCTAssertEqual(summary.topN, 2)
        XCTAssertEqual(summary.topCategories.map { $0.categoryName }, ["购物消费", "交通出行"],
                       "截断发生在排序之后（保留最异常项）")
    }

    // MARK: - 展示文本口径（与 Web `_yuan_text` / `{value:g}` 一致）

    func testMoneyAndPercentTextFollowReferenceFormatting() throws {
        XCTAssertEqual(BudgetService.yuan(cents: 100000), "1000.00")
        XCTAssertEqual(BudgetService.yuan(cents: 5), "0.05")
        XCTAssertEqual(BudgetService.yuan(cents: -100), "-1.00")
        XCTAssertEqual(BudgetService.yuan(cents: 0), "0.00")

        XCTAssertEqual(BudgetService.formatG(1.0), "1")
        XCTAssertEqual(BudgetService.formatG(0.4), "0.4")
        XCTAssertEqual(BudgetService.formatG(80.0), "80")
        XCTAssertEqual(BudgetService.formatG(120.0), "120")
        XCTAssertEqual(BudgetService.formatG(120.5), "120.5")
        XCTAssertEqual(BudgetService.formatG(100.0), "100")
    }

    func testDaysLeftCountsToMonthEndExcludingToday() throws {
        XCTAssertEqual(BudgetService.daysLeft(today: date(2026, 9, 5)), 25)
        XCTAssertEqual(BudgetService.daysLeft(today: date(2026, 9, 30)), 0)
        XCTAssertEqual(BudgetService.daysLeft(today: date(2026, 2, 1)), 27, "2026-02 共 28 天")
        XCTAssertEqual(BudgetService.daysLeft(today: date(2028, 2, 1)), 28, "闰年 2028-02 共 29 天")
    }
}

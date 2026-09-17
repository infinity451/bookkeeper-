// 预算 + 建议跨端一致性：与冻结金标 `crossend/budget/golden_budget.json`（由 Web 冻结实现机器生成）逐项比对。
//
// 与 Android `BudgetCrossEndTest` 同构：
// - 数据集/预算取自金标，类目用"一级·二级"路径或一级名定位冻结树；跨端 id 不同，比较时跳过 `id`/`category_id`；
// - 数值按 1e-6 容差（`usage_pct` 等展示衍生值）；JSON 形状与 Android `BudgetTestSupport` 的投影一一对应；
// - 金标只读引用（不复制、不改写、不重新生成）；缺字段/类型不符一律失败，不静默跳过。
//
// 说明：本文件内含与 `ReportCrossEndTests` 同规则的私有比较器（递归跳过本地 id + 数值容差）。
// 之所以不抽公共文件，是为了避免在 iOS-6 改动 iOS-5 已通过复核的测试文件。
import CoreFoundation
import XCTest
@testable import BookkeeperCore

final class BudgetCrossEndTests: XCTestCase {

    private static let goldenPath = "android/app/src/test/resources/crossend/budget/golden_budget.json"
    private static let numericTolerance = 1e-6

    private var store: LedgerStore!
    private var dao: LedgerDao!
    private var catalog: CategoryCatalog!

    override func setUpWithError() throws {
        try resetEnvironment()
    }

    override func tearDownWithError() throws {
        store?.close()
    }

    /// 每个用例独立干净库（学习/预算状态不串场，与 Android `reset()` 同语义）。
    private func resetEnvironment() throws {
        store?.close()
        store = try LedgerStore(path: ":memory:")
        dao = LedgerDao(store: store)
        catalog = try dao.catalog()
    }

    // MARK: - 金标装载

    private func golden() throws -> [String: Any] {
        let data = try RepoPaths.data(Self.goldenPath)
        return try XCTUnwrap(try JSONSerialization.jsonObject(with: data) as? [String: Any],
                             "缺少预算金标 \(Self.goldenPath)")
    }

    private func goldenToday() throws -> LocalDate {
        let meta = try XCTUnwrap(try golden()["_meta"] as? [String: Any])
        let text = try XCTUnwrap(meta["today"] as? String)
        return try XCTUnwrap(LocalDate(iso: text), "金标 _meta.today 非法：\(text)")
    }

    private func goldenCases(_ key: String, in golden: [String: Any]) throws -> [[String: Any]] {
        try XCTUnwrap(golden[key] as? [[String: Any]], "金标缺少数组分组：\(key)")
    }

    /// 落交易（与 Android `seedTransactions` 同口径：直接插行，不走余额联动）。
    private func seedTransactions(_ items: [[String: Any]]) throws {
        for item in items {
            let path = try XCTUnwrap(item["category_path"] as? String, "交易缺少 category_path")
            guard let leaf = catalog.leafByPath(path) else {
                throw TestError.missingCategory(path)
            }
            let typeText = try XCTUnwrap(item["tx_type"] as? String)
            guard let txType = TxType(rawValue: typeText) else { throw TestError.badValue("tx_type", typeText) }
            let dateText = try XCTUnwrap(item["tx_date"] as? String)
            guard let txDate = LocalDate(iso: dateText) else { throw TestError.badValue("tx_date", dateText) }
            try dao.insertTransaction(
                txType: txType,
                amountCents: (item["amount_cents"] as? NSNumber)?.int64Value ?? 0,
                categoryId: leaf.id,
                txDate: txDate,
                remark: item["remark"] as? String
            )
        }
    }

    /// 落预算：`total` 恒 category_id=NULL；`category` 取一级类目；`orphans` 模拟"被引用一级类目已删除"。
    private func seedBudgets(_ budgets: [[String: Any]], orphans: [[String: Any]] = []) throws {
        for item in budgets {
            let scopeText = try XCTUnwrap(item["scope_type"] as? String)
            guard let scope = BudgetScope.fromWire(scopeText) else { throw TestError.badValue("scope_type", scopeText) }
            let categoryId: String?
            if scope == .total {
                categoryId = nil
            } else {
                let path = try XCTUnwrap(item["category_path"] as? String, "分类预算缺少 category_path")
                guard let top = catalog.topByName(path) else { throw TestError.missingCategory(path) }
                categoryId = top.id
            }
            try dao.insertBudget(scopeType: scope, categoryId: categoryId,
                                 amountCents: (item["amount_cents"] as? NSNumber)?.int64Value ?? 0)
        }
        for orphan in orphans {
            try dao.insertBudget(scopeType: .category, categoryId: nil,
                                 amountCents: (orphan["amount_cents"] as? NSNumber)?.int64Value ?? 0)
        }
    }

    /// set 用例的类目入参（target ∈ none/top/leaf/income/missing）。
    private func targetCategoryId(_ item: [String: Any]) throws -> String? {
        let path = item["category_path"] as? String
        let target = try XCTUnwrap(item["target"] as? String)
        switch target {
        case "none": return nil
        case "top", "income":
            let name = try XCTUnwrap(path)
            guard let top = catalog.topByName(name) else { throw TestError.missingCategory(name) }
            return top.id
        case "leaf":
            let leafPath = try XCTUnwrap(path)
            guard let leaf = catalog.leafByPath(leafPath) else { throw TestError.missingCategory(leafPath) }
            return leaf.id
        case "missing": return "不存在的类目"
        default: throw TestError.badValue("target", target)
        }
    }

    private enum TestError: Error, CustomStringConvertible {
        case missingCategory(String)
        case badValue(String, String)

        var description: String {
            switch self {
            case .missingCategory(let name): return "预置类目不存在：\(name)"
            case .badValue(let field, let value): return "金标字段非法：\(field)=\(value)"
            }
        }
    }

    // MARK: - 结果 → 金标同构 JSON

    private func jsonOrNull(_ value: String?) -> Any {
        value.map { $0 as Any } ?? NSNull()
    }

    private func jsonOrNull(_ value: Double?) -> Any {
        value.map { $0 as Any } ?? NSNull()
    }

    private func budgetItemJSON(_ item: BudgetItem?) -> Any {
        guard let item else { return NSNull() }
        return [
            "id": item.id,
            "scope_type": item.scopeType.rawValue,
            "category_id": jsonOrNull(item.categoryId),
            "category_name": jsonOrNull(item.categoryName),
            "amount_cents": item.amountCents,
            "category_deleted": item.categoryDeleted,
        ] as [String: Any]
    }

    private func budgetsJSON(_ budgets: Budgets) -> [String: Any] {
        [
            "total": budgetItemJSON(budgets.total),
            "categories": budgets.categories.map { budgetItemJSON($0) },
            "orphans": budgets.orphans.map { budgetItemJSON($0) },
        ]
    }

    private func progressItemJSON(_ item: BudgetProgressItem?) -> Any {
        guard let item else { return NSNull() }
        return [
            "scope_type": item.scopeType.rawValue,
            "category_id": jsonOrNull(item.categoryId),
            "category_name": jsonOrNull(item.categoryName),
            "budget_cents": item.budgetCents,
            "spent_cents": item.spentCents,
            "remaining_cents": item.remainingCents,
            "usage_pct": jsonOrNull(item.usagePct),
            "over": item.over,
            "level": item.level,
        ] as [String: Any]
    }

    private func orphanJSON(_ item: BudgetOrphan) -> [String: Any] {
        [
            "scope_type": item.scopeType.rawValue,
            "category_id": jsonOrNull(item.categoryId),
            "category_name": jsonOrNull(item.categoryName),
            "budget_cents": item.budgetCents,
            "category_deleted": item.categoryDeleted,
        ]
    }

    private func progressJSON(_ progress: BudgetProgress) -> [String: Any] {
        [
            "month": progress.month,
            "as_of": progress.asOf,
            "total": progressItemJSON(progress.total),
            "categories": progress.categories.map { progressItemJSON($0) },
            "orphans": progress.orphans.map(orphanJSON),
        ]
    }

    private func summaryJSON(_ summary: AdviceSummary) -> [String: Any] {
        [
            "month": summary.month,
            "as_of": summary.asOf,
            "days_left": summary.daysLeft,
            "total": summary.total.map { total in
                [
                    "budget_cents": total.budgetCents,
                    "spent_cents": total.spentCents,
                    "remaining_cents": total.remainingCents,
                    "usage_pct": jsonOrNull(total.usagePct),
                    "over": total.over,
                ] as [String: Any]
            } ?? NSNull(),
            "top_categories": summary.topCategories.map { category in
                [
                    "category_name": jsonOrNull(category.categoryName),
                    "budget_cents": category.budgetCents,
                    "spent_cents": category.spentCents,
                    "remaining_cents": category.remainingCents,
                    "usage_pct": jsonOrNull(category.usagePct),
                    "over": category.over,
                    "level": category.level,
                ] as [String: Any]
            },
            "top_n": summary.topN,
        ]
    }

    private func adviceJSON(_ result: BudgetAdviceResult) -> [String: Any] {
        [
            "status": result.status,
            "advice": jsonOrNull(result.advice),
            "summary": summaryJSON(result.summary),
            "summary_text": jsonOrNull(result.summaryText),
            "error_code": jsonOrNull(result.errorCode),
            "error": jsonOrNull(result.error),
        ]
    }

    /// 归一 `categories` / `orphans` 次序（类目名升序、空名最后）——与金标 `_meta.ordering_note` 同一规则。
    private func canonicalOrder(_ json: [String: Any]) -> [String: Any] {
        var result = json
        for key in ["categories", "orphans"] {
            guard let items = json[key] as? [[String: Any]] else { continue }
            result[key] = items.sorted { lhs, rhs in
                let lhsName = lhs["category_name"] as? String
                let rhsName = rhs["category_name"] as? String
                switch (lhsName, rhsName) {
                case (nil, nil): return false
                case (nil, _): return false
                case (_, nil): return true
                case (let lhsName?, let rhsName?): return lhsName < rhsName
                }
            }
        }
        return result
    }

    // MARK: - 建议通道打桩（与金标生成器 stub 语义一致：ok / error / bad）

    private final class RecordingAdviceClient: BudgetAdviceClient {
        private let stub: [String: Any]
        private(set) var calls = 0
        private(set) var lastSummaryText: String?

        init(stub: [String: Any]) {
            self.stub = stub
        }

        func advise(summaryText: String) -> AdviceOutcome {
            calls += 1
            lastSummaryText = summaryText
            switch stub["kind"] as? String {
            case "ok":
                return .ok((stub["advice"] as? String) ?? "")
            case "error":
                return .failure(code: (stub["code"] as? String) ?? "unavailable",
                                message: (stub["message"] as? String) ?? "打桩错误")
            case "bad":
                return .badResponse
            default:
                return .badResponse
            }
        }
    }

    // MARK: - 用例

    func testSetCasesMatchWebGolden() throws {
        let golden = try golden()
        let setCases = try goldenCases("set_cases", in: golden)
        XCTAssertEqual(setCases.count, 11, "金标 set_cases 用例数应为 11")

        for item in setCases {
            let id = try XCTUnwrap(item["id"] as? String)
            try resetEnvironment()
            let expected = try XCTUnwrap(item["expected"] as? [String: Any])
            let ok = (expected["ok"] as? NSNumber)?.boolValue ?? false
            let scopeText = try XCTUnwrap(item["scope_type"] as? String)
            let scope = try XCTUnwrap(BudgetScope.fromWire(scopeText))
            let amount = (item["amount_cents"] as? NSNumber)?.int64Value ?? 0
            let categoryId = try targetCategoryId(item)

            if !ok {
                let expectedMessage = try XCTUnwrap(expected["error"] as? String)
                XCTAssertThrowsError(
                    try BudgetService.setBudget(dao: dao, catalog: catalog, scopeType: scope,
                                                amountCents: amount, categoryId: categoryId),
                    "\(id) 期望被拒"
                ) { error in
                    XCTAssertEqual("\(error)", expectedMessage, "\(id) 错误文案须与基准一致")
                }
                XCTAssertEqual(try dao.budgets().count, 0, "\(id) 被拒后不应留下预算行")
                continue
            }

            try BudgetService.setBudget(dao: dao, catalog: catalog, scopeType: scope,
                                        amountCents: amount, categoryId: categoryId)
            let rows = try dao.budgets()
            XCTAssertEqual(rows.count, (expected["row_count"] as? NSNumber)?.intValue ?? 1, "\(id) 预算行数")
            let row = try XCTUnwrap(rows.first)
            XCTAssertEqual(row.amountCents, (expected["amount_cents"] as? NSNumber)?.int64Value ?? 0,
                           "\(id) 金额（分）")
            let expectedName = expected["category_name"] as? String
            XCTAssertEqual(row.categoryId.flatMap { catalog.node($0)?.name }, expectedName, "\(id) 类目名")
        }
    }

    func testOrphanCaseMatchesWebGolden() throws {
        let golden = try golden()
        let item = try XCTUnwrap(golden["orphan_case"] as? [String: Any])
        try seedBudgets(try XCTUnwrap(item["budgets"] as? [[String: Any]]),
                        orphans: try XCTUnwrap(item["orphans"] as? [[String: Any]]))
        let expected = try XCTUnwrap(item["expected"] as? [String: Any])
        let actual = canonicalOrder(budgetsJSON(try BudgetService.getBudgets(dao: dao, catalog: catalog)))

        let outcome = compare(expected: expected, actual: actual, path: "orphan_case")
        XCTAssertGreaterThan(outcome.compared, 0, "未比对任何字段")
        XCTAssertEqual(outcome.mismatches.count, 0, "悬空预算与冻结金标不一致：\n" + outcome.mismatches.joined(separator: "\n"))
    }

    func testProgressCasesMatchWebGolden() throws {
        let golden = try golden()
        let progressCases = try goldenCases("progress_cases", in: golden)
        XCTAssertEqual(progressCases.count, 13, "金标 progress_cases 用例数应为 13")

        for item in progressCases {
            let id = try XCTUnwrap(item["id"] as? String)
            try resetEnvironment()
            try seedTransactions(try XCTUnwrap(item["transactions"] as? [[String: Any]]))
            try seedBudgets(try XCTUnwrap(item["budgets"] as? [[String: Any]]),
                            orphans: try XCTUnwrap(item["orphans"] as? [[String: Any]]))
            let todayText = try XCTUnwrap(item["today"] as? String)
            let today = try XCTUnwrap(LocalDate(iso: todayText))
            let progress = try BudgetService.budgetProgress(dao: dao, catalog: catalog, today: today)
            let expected = try XCTUnwrap(item["expected"] as? [String: Any])
            let actual = canonicalOrder(progressJSON(progress))

            let outcome = compare(expected: expected, actual: actual, path: "progress.\(id)")
            XCTAssertGreaterThan(outcome.compared, 0, "\(id) 未比对任何字段")
            XCTAssertEqual(outcome.mismatches.count, 0,
                           "\(id) 预算进度与冻结金标不一致：\n" + outcome.mismatches.joined(separator: "\n"))
        }
    }

    func testAdviceCasesMatchWebGolden() throws {
        let golden = try golden()
        let adviceCases = try goldenCases("advice_cases", in: golden)
        XCTAssertEqual(adviceCases.count, 10, "金标 advice_cases 用例数应为 10")

        for item in adviceCases {
            let id = try XCTUnwrap(item["id"] as? String)
            try resetEnvironment()
            let transactions = try XCTUnwrap(item["transactions"] as? [[String: Any]])
            let budgetRows = try XCTUnwrap(item["budgets"] as? [[String: Any]])
            let orphanRows = try XCTUnwrap(item["orphans"] as? [[String: Any]])
            try seedTransactions(transactions)
            try seedBudgets(budgetRows, orphans: orphanRows)
            let todayText = try XCTUnwrap(item["today"] as? String)
            let today = try XCTUnwrap(LocalDate(iso: todayText))

            let client = RecordingAdviceClient(stub: try XCTUnwrap(item["stub"] as? [String: Any]))
            let result = try BudgetService.budgetAdvice(dao: dao, catalog: catalog, today: today, adviceClient: client)
            let expected = try XCTUnwrap(item["expected"] as? [String: Any])

            let outcome = compare(expected: expected, actual: adviceJSON(result), path: "advice.\(id)")
            XCTAssertGreaterThan(outcome.compared, 0, "\(id) 未比对任何字段")
            XCTAssertEqual(outcome.mismatches.count, 0,
                           "\(id) 建议结果与冻结金标不一致：\n" + outcome.mismatches.joined(separator: "\n"))

            XCTAssertEqual(client.calls, (item["llm_calls"] as? NSNumber)?.intValue ?? 0, "\(id) LLM 调用次数")
            XCTAssertEqual(client.lastSummaryText, expected["summary_text"] as? String, "\(id) 实际发送的摘要文本")

            // 建议路径只读：不改交易、不改预算。
            XCTAssertEqual(try dao.transactions().count, transactions.count, "\(id) 交易数不变")
            XCTAssertEqual(try dao.budgets().count, budgetRows.count + orphanRows.count, "\(id) 预算行数不变")
        }
    }

    /// 建议摘要不得出现账本明细（备注/商户）——用真实备注做反向校验。
    func testAdviceSummaryNeverCarriesLedgerDetails() throws {
        let golden = try golden()
        let item = try XCTUnwrap(try goldenCases("advice_cases", in: golden)
            .first { ($0["id"] as? String) == "sensitive_details_excluded" })
        try seedTransactions(try XCTUnwrap(item["transactions"] as? [[String: Any]]))
        try seedBudgets(try XCTUnwrap(item["budgets"] as? [[String: Any]]),
                        orphans: try XCTUnwrap(item["orphans"] as? [[String: Any]]))
        let today = try XCTUnwrap(LocalDate(iso: try XCTUnwrap(item["today"] as? String)))
        let client = RecordingAdviceClient(stub: try XCTUnwrap(item["stub"] as? [String: Any]))
        _ = try BudgetService.budgetAdvice(dao: dao, catalog: catalog, today: today, adviceClient: client)
        let sent = try XCTUnwrap(client.lastSummaryText, "建议路径未发送摘要")
        for detail in ["美团外卖订单号", "2026090112345678", "楼下早餐摊"] {
            XCTAssertFalse(sent.contains(detail), "摘要不应包含明细：\(detail)")
        }
    }

    /// 未设置任何预算 → 不调用 LLM（empty，而不是让模型猜）。
    func testAdviceWithoutBudgetsDoesNotCallClient() throws {
        let golden = try golden()
        let item = try XCTUnwrap(try goldenCases("advice_cases", in: golden)
            .first { ($0["id"] as? String) == "empty_no_budget" })
        try seedTransactions(try XCTUnwrap(item["transactions"] as? [[String: Any]]))
        let today = try XCTUnwrap(LocalDate(iso: try XCTUnwrap(item["today"] as? String)))
        let client = RecordingAdviceClient(stub: try XCTUnwrap(item["stub"] as? [String: Any]))
        let result = try BudgetService.budgetAdvice(dao: dao, catalog: catalog, today: today, adviceClient: client)

        XCTAssertEqual(result.status, "empty")
        XCTAssertEqual(client.calls, 0, "未设置预算不得调用 LLM")
        XCTAssertNil(result.summaryText)
        let expected = try XCTUnwrap(item["expected"] as? [String: Any])
        let outcome = compare(expected: expected, actual: adviceJSON(result), path: "advice.empty_no_budget")
        XCTAssertEqual(outcome.mismatches.count, 0,
                       "空预算建议结果与金标不一致：\n" + outcome.mismatches.joined(separator: "\n"))
    }

    /// 使用率并列时 Web 口径未定义次序；本实现固定为「超支优先 → 使用率降序 → 类目名升序」（与 Android 一致）。
    func testAdviceOrderIsDeterministicWhenUsageTies() throws {
        let today = try goldenToday()
        let overPath = "餐饮·三餐"
        let tiePaths = ["交通出行·打车", "购物消费·日用品"]

        try BudgetService.setBudget(dao: dao, catalog: catalog, scopeType: .category, amountCents: 100,
                                    categoryId: try XCTUnwrap(catalog.topByName("餐饮")).id)
        try BudgetService.setBudget(dao: dao, catalog: catalog, scopeType: .category, amountCents: 200,
                                    categoryId: try XCTUnwrap(catalog.topByName("交通出行")).id)
        try BudgetService.setBudget(dao: dao, catalog: catalog, scopeType: .category, amountCents: 200,
                                    categoryId: try XCTUnwrap(catalog.topByName("购物消费")).id)
        for path in [overPath] + tiePaths {
            guard let leaf = catalog.leafByPath(path) else { throw TestError.missingCategory(path) }
            try dao.insertTransaction(
                txType: .expense,
                amountCents: path == overPath ? 200 : 100,
                categoryId: leaf.id,
                txDate: LocalDate(year: today.year, month: today.month, day: 1),
                remark: nil
            )
        }

        func names() throws -> [String] {
            let progress = try BudgetService.budgetProgress(dao: dao, catalog: catalog, today: today)
            return BudgetService.buildAdviceSummary(progress).topCategories.map { $0.categoryName ?? "" }
        }

        let actual = try names()
        XCTAssertEqual(Array(actual.prefix(1)), ["餐饮"], "超支项应排最前")
        XCTAssertEqual(Array(actual.dropFirst()), ["交通出行", "购物消费"], "并列项按类目名升序（确定性）")
        XCTAssertEqual(actual, try names(), "同一输入重复计算结果一致")
    }

    // MARK: - 递归比较（跳过跨端不同的本地 id；数值容差 1e-6）

    private struct ComparisonOutcome {
        var compared = 0
        var mismatches: [String] = []
    }

    private func compare(expected: Any?, actual: Any?, path: String) -> ComparisonOutcome {
        var outcome = ComparisonOutcome()
        collect(expected: expected, actual: actual, path: path, outcome: &outcome)
        return outcome
    }

    private func collect(expected: Any?, actual: Any?, path: String, outcome: inout ComparisonOutcome) {
        if expected is NSNull {
            outcome.compared += 1
            if let actualValue = actual, !(actualValue is NSNull) {
                outcome.mismatches.append("\(path)：期望 null，实际 \(actualValue)")
            }
            return
        }

        if let expectedObject = expected as? [String: Any] {
            guard let actualObject = actual as? [String: Any] else {
                outcome.mismatches.append("\(path)：期望对象，实际 \(String(describing: actual))")
                return
            }
            for key in expectedObject.keys.sorted() where key != "id" && key != "category_id" {
                collect(expected: expectedObject[key], actual: actualObject[key],
                        path: "\(path).\(key)", outcome: &outcome)
            }
            return
        }

        if let expectedArray = expected as? [Any] {
            guard let actualArray = actual as? [Any] else {
                outcome.mismatches.append("\(path)：期望数组，实际 \(String(describing: actual))")
                return
            }
            guard expectedArray.count == actualArray.count else {
                outcome.mismatches.append("\(path)：长度不一致 \(expectedArray.count) vs \(actualArray.count)")
                return
            }
            for index in expectedArray.indices {
                collect(expected: expectedArray[index], actual: actualArray[index],
                        path: "\(path)[\(index)]", outcome: &outcome)
            }
            return
        }

        if let expectedNumber = expected as? NSNumber {
            outcome.compared += 1
            if CFGetTypeID(expectedNumber) == CFBooleanGetTypeID() {
                guard let actualNumber = actual as? NSNumber,
                      CFGetTypeID(actualNumber) == CFBooleanGetTypeID() else {
                    outcome.mismatches.append("\(path)：期望布尔，实际 \(String(describing: actual))")
                    return
                }
                if expectedNumber.boolValue != actualNumber.boolValue {
                    outcome.mismatches.append("\(path)：\(expectedNumber.boolValue) vs \(actualNumber.boolValue)")
                }
            } else {
                guard let actualNumber = actual as? NSNumber,
                      CFGetTypeID(actualNumber) != CFBooleanGetTypeID() else {
                    outcome.mismatches.append("\(path)：期望数字，实际 \(String(describing: actual))")
                    return
                }
                if abs(expectedNumber.doubleValue - actualNumber.doubleValue) > Self.numericTolerance {
                    outcome.mismatches.append("\(path)：\(expectedNumber.doubleValue) vs \(actualNumber.doubleValue)")
                }
            }
            return
        }

        if let expectedString = expected as? String {
            outcome.compared += 1
            guard let actualString = actual as? String, actualString == expectedString else {
                outcome.mismatches.append("\(path)：\(expectedString) vs \(String(describing: actual))")
                return
            }
            return
        }

        outcome.mismatches.append("\(path)：金标类型未支持 \(String(describing: expected))")
    }
}

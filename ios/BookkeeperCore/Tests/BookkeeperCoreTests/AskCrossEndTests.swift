// 自然语言查账跨端一致性：与冻结金标 `crossend/ask/golden_ask.json`（由 Web 冻结实现机器生成）逐项比对。
//
// 与 Android `AskCrossEndTest` 同构：
// - 数据取自金标 `_meta.dataset`；类目用"一级·二级"路径定位冻结树；
// - 45 条用例逐项比对（四态：ok / clarify / unsupported / error；ok 附 trace）；
// - 冻结判卷口径：主样本 10/10、澄清正例（Q11/Q12_*）5/5；
// - 另验证：空文本在调通道之前就澄清、通道只收到问句、金额/笔数来自本地查询、查账不写库。
//
// 说明：本文件内含与 `ReportCrossEndTests` / `BudgetCrossEndTests` 同规则的私有比较器
// （递归 + 数值 1e-6 容差）。不抽公共文件是为了避免在 iOS-7 改动前几阶段已复核的测试文件。
import CoreFoundation
import XCTest
@testable import BookkeeperCore

final class AskCrossEndTests: XCTestCase {

    private static let goldenPath = "android/app/src/test/resources/crossend/ask/golden_ask.json"
    private static let numericTolerance = 1e-6

    private var store: LedgerStore!
    private var dao: LedgerDao!
    private var catalog: CategoryCatalog!
    private var seeded = 0

    override func setUpWithError() throws {
        store = try LedgerStore(path: ":memory:")
        dao = LedgerDao(store: store)
        catalog = try dao.catalog()
        try seedDataset()
        seeded = try dao.transactions().count
    }

    override func tearDownWithError() throws {
        store?.close()
    }

    // MARK: - 金标装载

    private func golden() throws -> [String: Any] {
        let data = try RepoPaths.data(Self.goldenPath)
        return try XCTUnwrap(try JSONSerialization.jsonObject(with: data) as? [String: Any],
                             "缺少查账金标 \(Self.goldenPath)")
    }

    private func goldenMeta() throws -> [String: Any] {
        try XCTUnwrap(try golden()["_meta"] as? [String: Any])
    }

    private func goldenToday() throws -> LocalDate {
        let text = try XCTUnwrap(try goldenMeta()["today"] as? String)
        return try XCTUnwrap(LocalDate(iso: text), "金标 _meta.today 非法：\(text)")
    }

    private func goldenCases() throws -> [[String: Any]] {
        try XCTUnwrap(try golden()["cases"] as? [[String: Any]], "金标缺少 cases")
    }

    private func goldenCase(_ id: String) throws -> [String: Any] {
        try XCTUnwrap(try goldenCases().first { ($0["id"] as? String) == id }, "金标缺少用例：\(id)")
    }

    /// 与 Web 冻结评测库同一份数据（金标自带 dataset，跨端两侧必须一致）。
    private func seedDataset() throws {
        let dataset = try XCTUnwrap(try goldenMeta()["dataset"] as? [[String: Any]])
        for item in dataset {
            let path = try XCTUnwrap(item["category_path"] as? String)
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
                remark: nil
            )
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

    // MARK: - 意图通道打桩（与金标生成器同语义：ok / bad / error）

    private final class RecordingIntentClient: AskIntentClient {
        private let stub: [String: Any]
        private(set) var calls = 0
        private(set) var lastText: String?

        init(stub: [String: Any]) {
            self.stub = stub
        }

        func intent(text: String) -> IntentOutcome {
            calls += 1
            lastText = text
            switch stub["kind"] as? String {
            case "ok":
                // 越界值由 fromWire 归一为 nil（与真实网关一致）。
                return .ok(intent: AskIntent.fromWire(stub["intent"] as? String),
                           timeType: AskTimeType.fromWire(stub["time_type"] as? String))
            case "bad":
                return .badResponse
            case "error":
                let code = (stub["code"] as? String) ?? "unavailable"
                return .failure(code: code, message: "打桩错误: \(code)")
            default:
                return .badResponse
            }
        }
    }

    @discardableResult
    private func run(_ item: [String: Any], trace: Bool = true) throws -> (AskResult, RecordingIntentClient) {
        let client = RecordingIntentClient(stub: try XCTUnwrap(item["stub"] as? [String: Any]))
        let text = try XCTUnwrap(item["text"] as? String)
        let result = try AskService.ask(dao: dao, catalog: catalog, text: text,
                                        today: try goldenToday(), intentClient: client, trace: trace)
        return (result, client)
    }

    // MARK: - 结果 → 金标同构 JSON

    private func jsonOrNull(_ value: String?) -> Any {
        value.map { $0 as Any } ?? NSNull()
    }

    private func jsonOrNull(_ value: Cents?) -> Any {
        value.map { $0 as Any } ?? NSNull()
    }

    private func jsonOrNull(_ value: Int?) -> Any {
        value.map { $0 as Any } ?? NSNull()
    }

    private func resultJSON(_ result: AskResult) -> [String: Any] {
        switch result.status {
        case "ok":
            var json: [String: Any] = [
                "status": result.status,
                "kind": result.kind,
                "intent": jsonOrNull(result.intent?.rawValue),
                "period_from": jsonOrNull(result.periodFrom),
                "period_to": jsonOrNull(result.periodTo),
                "category_name": jsonOrNull(result.categoryName),
                "amount_cents": jsonOrNull(result.amountCents),
                "count": jsonOrNull(result.count),
            ]
            if let trace = result.trace {
                json["trace"] = [
                    "llm": ["intent": trace.intent, "time_type": trace.timeType],
                    "time": ["type": trace.localType, "from": trace.from, "to": trace.to],
                    "category": jsonOrNull(trace.category),
                ] as [String: Any]
            }
            return json
        case "clarify":
            return [
                "status": result.status,
                "kind": result.kind,
                "question": jsonOrNull(result.question),
                "intent": jsonOrNull(result.intent?.rawValue),
                "time_type": jsonOrNull(result.timeType?.rawValue),
            ]
        case "unsupported":
            return [
                "status": result.status,
                "kind": result.kind,
                "reason": jsonOrNull(result.reason),
                "intent": jsonOrNull(result.intent?.rawValue),
            ]
        default:
            return [
                "status": result.status,
                "kind": result.kind,
                "error_code": jsonOrNull(result.errorCode),
                "error": jsonOrNull(result.error),
            ]
        }
    }

    // MARK: - 用例

    func testAllCasesMatchWebGolden() throws {
        let cases = try goldenCases()
        XCTAssertEqual(cases.count, 45, "金标 cases 数应为 45")

        var compared = 0
        var mismatches: [String] = []
        for item in cases {
            let id = try XCTUnwrap(item["id"] as? String)
            let (result, _) = try run(item)
            let expected = try XCTUnwrap(item["expected"] as? [String: Any])
            collect(expected: expected, actual: resultJSON(result), path: "ask.\(id)",
                    mismatches: &mismatches, compared: &compared)
        }

        XCTAssertGreaterThan(compared, 0, "未比对任何用例")
        XCTAssertEqual(mismatches.count, 0, "查账结果与冻结金标不一致：\n" + mismatches.joined(separator: "\n"))
    }

    /// 冻结判卷口径（与 `tests/self/ask_eval_runner.py:judge` 等价）：主样本 10/10、澄清正例 5/5。
    func testFrozenEvalJudgementHolds() throws {
        var mainPass = 0, mainTotal = 0
        var clarifyPass = 0, clarifyTotal = 0
        for item in try goldenCases() {
            guard let frozen = item["frozen_expected"] as? [String: Any] else { continue }
            let id = try XCTUnwrap(item["id"] as? String)
            let (result, _) = try run(item)
            let passed = judge(result, expected: frozen)
            let isClarifyPositive = id == "Q11" || id.hasPrefix("Q12")
            if isClarifyPositive {
                clarifyTotal += 1
                if passed { clarifyPass += 1 }
            } else {
                mainTotal += 1
                if passed { mainPass += 1 }
            }
        }
        XCTAssertEqual(mainTotal, 10, "冻结主样本（10 条）")
        XCTAssertEqual(mainPass, 10, "冻结主样本应全部通过")
        XCTAssertEqual(clarifyTotal, 5, "澄清正例（Q11/Q12_*）")
        XCTAssertEqual(clarifyPass, 5, "澄清正例应全部澄清")
    }

    /// 空文本在调 LLM 之前就澄清（LLM 不参与、也不被浪费调用）。
    func testEmptyTextClarifiesWithoutCallingChannel() throws {
        let (result, client) = try run(try goldenCase("B01_empty_text"))
        XCTAssertEqual(result.status, "clarify")
        XCTAssertEqual(client.calls, 0)
    }

    /// 通道只拿到用户问句（不含任何账本内容）。
    func testIntentChannelReceivesOnlyTheQuestion() throws {
        let item = try goldenCase("Q05")
        let (_, client) = try run(item)
        XCTAssertEqual(client.calls, 1)
        XCTAssertEqual(client.lastText, item["text"] as? String)
    }

    /// 金额/笔数来自本地确定性查询：与测试内独立聚合的结果相等（不是模型给的）。
    func testNumbersComeFromLocalQuery() throws {
        let today = try goldenToday()
        let monthStart = LocalDate(year: today.year, month: today.month, day: 1)
        let rows = try dao.transactions()
        let inThisMonth = rows.filter { $0.txDate >= monthStart && $0.txDate <= today }
        let thisMonthExpense = inThisMonth.filter { $0.txType == .expense }.reduce(Cents(0)) { $0 + $1.amountCents }
        let thisMonthIncome = inThisMonth.filter { $0.txType == .income }.reduce(Cents(0)) { $0 + $1.amountCents }

        XCTAssertEqual(thisMonthExpense, 1000, "冻结数据集本月支出合计")
        XCTAssertEqual(try run(try goldenCase("Q01")).0.amountCents, thisMonthExpense)
        XCTAssertEqual(try run(try goldenCase("Q03")).0.amountCents, thisMonthIncome)
        XCTAssertEqual(try run(try goldenCase("Q09")).0.amountCents, thisMonthIncome - thisMonthExpense)
        XCTAssertEqual(try run(try goldenCase("Q08")).0.count, inThisMonth.count)
    }

    /// 查账只读：跑完全部用例后账本行数不变。
    func testAskingNeverWritesToLedger() throws {
        for item in try goldenCases() { try run(item) }
        XCTAssertEqual(try dao.transactions().count, seeded)
    }

    /// 非法月份（Web 在此输入上会抛异常、无冻结行为）：澄清而不是崩溃。
    func testInvalidMonthClarifiesInsteadOfCrashing() throws {
        let client = RecordingIntentClient(stub: ["kind": "ok", "intent": "expense_total", "time_type": "month"])
        let result = try AskService.ask(dao: dao, catalog: catalog, text: "13月支出了多少",
                                        today: try goldenToday(), intentClient: client, trace: true)
        XCTAssertEqual(result.status, "clarify")
    }

    /// 冻结判卷口径（与 `tests/self/ask_eval_runner.py:judge` 等价）。
    private func judge(_ result: AskResult, expected: [String: Any]) -> Bool {
        switch expected["status"] as? String {
        case "unsupported":
            return result.status == "unsupported"
        case "clarify":
            return result.status == "clarify"
        default:
            guard result.status == "ok" else { return false }
            if result.intent?.rawValue != expected["metric"] as? String { return false }
            if let amount = (expected["amount_cents"] as? NSNumber)?.int64Value, result.amountCents != amount {
                return false
            }
            if let count = (expected["count"] as? NSNumber)?.intValue, result.count != count { return false }
            if let category = expected["category"] as? String, result.categoryName != category { return false }
            return true
        }
    }

    // MARK: - 递归比较（数值容差 1e-6；字符串/布尔/null 精确比较）

    private func collect(expected: Any?, actual: Any?, path: String,
                         mismatches: inout [String], compared: inout Int) {
        if expected is NSNull {
            compared += 1
            if let actualValue = actual, !(actualValue is NSNull) {
                mismatches.append("\(path)：期望 null，实际 \(actualValue)")
            }
            return
        }

        if let expectedObject = expected as? [String: Any] {
            guard let actualObject = actual as? [String: Any] else {
                mismatches.append("\(path)：期望对象，实际 \(String(describing: actual))")
                return
            }
            for key in expectedObject.keys.sorted() {
                collect(expected: expectedObject[key], actual: actualObject[key],
                        path: "\(path).\(key)", mismatches: &mismatches, compared: &compared)
            }
            return
        }

        if let expectedArray = expected as? [Any] {
            guard let actualArray = actual as? [Any] else {
                mismatches.append("\(path)：期望数组，实际 \(String(describing: actual))")
                return
            }
            guard expectedArray.count == actualArray.count else {
                mismatches.append("\(path)：长度不一致 \(expectedArray.count) vs \(actualArray.count)")
                return
            }
            for index in expectedArray.indices {
                collect(expected: expectedArray[index], actual: actualArray[index],
                        path: "\(path)[\(index)]", mismatches: &mismatches, compared: &compared)
            }
            return
        }

        if let expectedNumber = expected as? NSNumber {
            compared += 1
            if CFGetTypeID(expectedNumber) == CFBooleanGetTypeID() {
                guard let actualNumber = actual as? NSNumber,
                      CFGetTypeID(actualNumber) == CFBooleanGetTypeID() else {
                    mismatches.append("\(path)：期望布尔，实际 \(String(describing: actual))")
                    return
                }
                if expectedNumber.boolValue != actualNumber.boolValue {
                    mismatches.append("\(path)：\(expectedNumber.boolValue) vs \(actualNumber.boolValue)")
                }
            } else {
                guard let actualNumber = actual as? NSNumber,
                      CFGetTypeID(actualNumber) != CFBooleanGetTypeID() else {
                    mismatches.append("\(path)：期望数字，实际 \(String(describing: actual))")
                    return
                }
                if abs(expectedNumber.doubleValue - actualNumber.doubleValue) > Self.numericTolerance {
                    mismatches.append("\(path)：\(expectedNumber.doubleValue) vs \(actualNumber.doubleValue)")
                }
            }
            return
        }

        if let expectedString = expected as? String {
            compared += 1
            guard let actualString = actual as? String, actualString == expectedString else {
                mismatches.append("\(path)：\(expectedString) vs \(String(describing: actual))")
                return
            }
            return
        }

        mismatches.append("\(path)：金标类型未支持 \(String(describing: expected))")
    }
}

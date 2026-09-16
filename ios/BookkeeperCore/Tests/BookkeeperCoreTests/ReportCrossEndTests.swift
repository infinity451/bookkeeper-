// 月报 + 异常提醒跨端一致性：与冻结金标 `crossend/report/golden_report.json`（由 Web 冻结实现机器生成）逐项比对。
//
// 与 Android `ReportCrossEndTest` 同构：
// - 数据集取自金标 `dataset`（类目用"一级·二级"路径定位冻结树，跨端 id 不同，故比较时跳过 `id`/`category_id`）；
// - 数值按 1e-6 容差比较（`share_pct`/`pct`/`baseline_avg`/`ratio`/`n` 为展示衍生值）；
// - 金标只读引用（不复制、不改写、不重新生成）；缺字段/类型不符一律失败，不静默跳过。
import CoreFoundation
import XCTest
@testable import BookkeeperCore

final class ReportCrossEndTests: XCTestCase {

    private static let goldenPath = "android/app/src/test/resources/crossend/report/golden_report.json"
    private static let numericTolerance = 1e-6

    private let catalog = CategoryCatalog.fromSeed()

    // MARK: - 金标装载

    private func golden() throws -> [String: Any] {
        let data = try RepoPaths.data(Self.goldenPath)
        return try XCTUnwrap(try JSONSerialization.jsonObject(with: data) as? [String: Any],
                             "缺少月报金标 \(Self.goldenPath)")
    }

    private func goldenToday(_ golden: [String: Any]) throws -> LocalDate {
        let meta = try XCTUnwrap(golden["_meta"] as? [String: Any])
        let text = try XCTUnwrap(meta["today"] as? String)
        return try XCTUnwrap(LocalDate(iso: text), "金标 _meta.today 非法：\(text)")
    }

    /// 金标数据集 → 交易记录（与 Android `ReportTestSupport.dataset` 同一构造口径）。
    private func dataset(_ golden: [String: Any]) throws -> [TransactionRecord] {
        let rows = try XCTUnwrap(golden["dataset"] as? [[String: Any]])
        return try rows.enumerated().map { index, item in
            let path = try XCTUnwrap(item["category_path"] as? String)
            guard let leaf = catalog.leafByPath(path) else {
                throw NSError(domain: "ReportCrossEndTests", code: 1,
                              userInfo: [NSLocalizedDescriptionKey: "金标数据集类目不存在：\(path)"])
            }
            let typeText = try XCTUnwrap(item["tx_type"] as? String)
            guard let txType = TxType(rawValue: typeText) else {
                throw NSError(domain: "ReportCrossEndTests", code: 2,
                              userInfo: [NSLocalizedDescriptionKey: "金标数据集方向非法：\(typeText)"])
            }
            let dateText = try XCTUnwrap(item["tx_date"] as? String)
            guard let txDate = LocalDate(iso: dateText) else {
                throw NSError(domain: "ReportCrossEndTests", code: 3,
                              userInfo: [NSLocalizedDescriptionKey: "金标数据集日期非法：\(dateText)"])
            }
            let amount = (item["amount_cents"] as? NSNumber)?.int64Value ?? 0
            let remark = item["remark"] as? String
            return TransactionRecord(
                id: "tx-\(index)",
                amountCents: amount,
                txType: txType,
                categoryId: leaf.id,
                txDate: txDate,
                remark: remark,
                payMethod: .other,
                classificationSource: .manual,
                createdAtUtc: "2026-01-01 00:00:00",
                updatedAtUtc: "2026-01-01 00:00:00"
            )
        }
    }

    // MARK: - 结果 → 金标同构 JSON

    /// 可空字符串 → JSON 值（nil → NSNull）；避免 `?? NSNull()` 触发 `Any?` 隐式转换警告。
    private func jsonOrNull(_ value: String?) -> Any {
        value.map { $0 as Any } ?? NSNull()
    }

    /// 可空数值 → JSON 值（nil → NSNull）。
    private func jsonOrNull(_ value: Double?) -> Any {
        value.map { $0 as Any } ?? NSNull()
    }

    private func reportJSON(_ report: MonthlyReport) -> [String: Any] {
        [
            "month": report.month,
            "is_partial": report.isPartial,
            "as_of": jsonOrNull(report.asOf),
            "expense_total": report.expenseTotalCents,
            "income_total": report.incomeTotalCents,
            "expense_by_category": report.expenseByCategory.map(categoryJSON),
            "income_by_category": report.incomeByCategory.map(categoryJSON),
            "trend": report.trend.map {
                ["month": $0.month, "expense": $0.expenseCents, "income": $0.incomeCents]
            },
            "comparison": [
                "applicable": report.comparison.applicable,
                "reason": jsonOrNull(report.comparison.reason),
                "expense": sideJSON(report.comparison.expense),
                "income": sideJSON(report.comparison.income),
            ],
        ]
    }

    private func categoryJSON(_ item: CategoryTotal) -> [String: Any] {
        ["id": item.id, "name": item.name, "amount": item.amountCents, "share_pct": item.sharePct]
    }

    private func sideJSON(_ side: SideComparison) -> [String: Any] {
        [
            "this": side.thisCents,
            "last": side.lastCents,
            "comparable": side.comparable,
            "pct": jsonOrNull(side.pct),
            "reason": jsonOrNull(side.reason),
        ]
    }

    private func alertJSON(_ alerts: AlertResult) -> [String: Any] {
        [
            "month": alerts.month,
            "is_partial": alerts.isPartial,
            "threshold_n": alerts.thresholdN,
            "evaluated": alerts.evaluated,
            "reason": jsonOrNull(alerts.reason),
            "alerts": alerts.alerts.map { item in
                [
                    "category_id": item.categoryId,
                    "category_name": item.categoryName,
                    "month_total": item.monthTotalCents,
                    "baseline_avg": item.baselineAvg,
                    "ratio": item.ratio,
                    "n": item.n,
                ] as [String: Any]
            },
            "notes": alerts.notes.map { note in
                [
                    "category_id": note.categoryId,
                    "category_name": note.categoryName,
                    "reason": note.reason,
                ] as [String: Any]
            },
        ]
    }

    // MARK: - 用例

    func testMonthlyReportsMatchWebGolden() throws {
        let golden = try golden()
        let today = try goldenToday(golden)
        let transactions = try dataset(golden)
        let cases = try XCTUnwrap(golden["reports"] as? [[String: Any]])
        XCTAssertEqual(cases.count, 5, "金标 reports 用例数应为 5")

        var compared = 0
        var mismatches: [String] = []
        for testCase in cases {
            let id = try XCTUnwrap(testCase["id"] as? String)
            let month = testCase["month"] as? String
            if testCase["error"] != nil && !(testCase["error"] is NSNull) {
                let expectedMessage = try XCTUnwrap(testCase["error"] as? String)
                XCTAssertThrowsError(
                    try ReportService.buildMonthlyReport(transactions: transactions, catalog: catalog,
                                                         month: month, today: today),
                    "\(id) 期望报错"
                ) { error in
                    XCTAssertEqual("\(error)", expectedMessage, "\(id) 错误文案须与基准一致")
                }
                compared += 1
                continue
            }
            let expected = try XCTUnwrap(testCase["expected"] as? [String: Any])
            let actual = reportJSON(
                try ReportService.buildMonthlyReport(transactions: transactions, catalog: catalog,
                                                     month: month, today: today)
            )
            compare(expected: expected, actual: actual, path: "report.\(id)",
                    mismatches: &mismatches, compared: &compared)
        }

        XCTAssertGreaterThan(compared, 0, "未比对任何月报用例")
        XCTAssertEqual(mismatches.count, 0, "月报与冻结金标不一致：\n" + mismatches.joined(separator: "\n"))
    }

    func testAlertsMatchWebGolden() throws {
        let golden = try golden()
        let today = try goldenToday(golden)
        let transactions = try dataset(golden)
        let cases = try XCTUnwrap(golden["alerts"] as? [[String: Any]])
        XCTAssertEqual(cases.count, 5, "金标 alerts 用例数应为 5")

        var compared = 0
        var mismatches: [String] = []
        for testCase in cases {
            let id = try XCTUnwrap(testCase["id"] as? String)
            let month = testCase["month"] as? String
            let n = try XCTUnwrap((testCase["n"] as? NSNumber)?.doubleValue)
            let expected = try XCTUnwrap(testCase["expected"] as? [String: Any])
            let actual = alertJSON(
                try ReportService.alertMonthlyCategories(transactions: transactions, catalog: catalog,
                                                         month: month, today: today, n: n)
            )
            compare(expected: expected, actual: actual, path: "alerts.\(id)",
                    mismatches: &mismatches, compared: &compared)
        }

        XCTAssertGreaterThan(compared, 0, "未比对任何异常提醒用例")
        XCTAssertEqual(mismatches.count, 0, "异常提醒与冻结金标不一致：\n" + mismatches.joined(separator: "\n"))
    }

    func testAlertsOnEmptyLedgerMatchWebGolden() throws {
        let golden = try golden()
        let today = try goldenToday(golden)
        let alertsEmptyCase = try XCTUnwrap(golden["alerts_empty"] as? [String: Any])
        let month = alertsEmptyCase["month"] as? String
        let n = try XCTUnwrap((alertsEmptyCase["n"] as? NSNumber)?.doubleValue)
        let expected = try XCTUnwrap(alertsEmptyCase["expected"] as? [String: Any])
        let actual = alertJSON(
            try ReportService.alertMonthlyCategories(transactions: [], catalog: catalog,
                                                    month: month, today: today, n: n)
        )

        var compared = 0
        var mismatches: [String] = []
        compare(expected: expected, actual: actual, path: "alerts_empty",
                mismatches: &mismatches, compared: &compared)
        XCTAssertGreaterThan(compared, 0, "未比对空库提醒用例")
        XCTAssertEqual(mismatches.count, 0, "空库提醒与冻结金标不一致：\n" + mismatches.joined(separator: "\n"))
    }

    func testInvalidMonthAndThresholdAreRejectedLikeReference() throws {
        let golden = try golden()
        let today = try goldenToday(golden)
        let transactions = try dataset(golden)

        XCTAssertThrowsError(try ReportService.buildMonthlyReport(
            transactions: transactions, catalog: catalog, month: "2026-13", today: today))
        XCTAssertThrowsError(try ReportService.alertMonthlyCategories(
            transactions: transactions, catalog: catalog, month: "2026-13", today: today))
        XCTAssertThrowsError(try ReportService.alertMonthlyCategories(
            transactions: transactions, catalog: catalog, month: nil, today: today, n: 0))
        XCTAssertThrowsError(try ReportService.alertMonthlyCategories(
            transactions: transactions, catalog: catalog, month: nil, today: today, n: -1))
    }

    // MARK: - 递归比较（跳过跨端不同的本地 id；数值容差 1e-6）

    private func compare(
        expected: Any?,
        actual: Any?,
        path: String,
        mismatches: inout [String],
        compared: inout Int
    ) {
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
            for key in expectedObject.keys.sorted() where key != "id" && key != "category_id" {
                compare(expected: expectedObject[key], actual: actualObject[key], path: "\(path).\(key)",
                        mismatches: &mismatches, compared: &compared)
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
                compare(expected: expectedArray[index], actual: actualArray[index], path: "\(path)[\(index)]",
                        mismatches: &mismatches, compared: &compared)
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

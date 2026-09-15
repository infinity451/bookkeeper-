// 去重跨端一致性：与 Web `app/services/importing.py:mark_duplicates` 逐条相等。
// 对应 Android `CrossEndDedupeTest`，金标分组 `dedupe`(10)。
import XCTest
@testable import BookkeeperCore

final class CrossEndDedupeTests: XCTestCase {

    /// 纯函数口径：金标 10 条逐条比较（不涉及数据库）。
    func testPureDedupeMatchesWeb() throws {
        let group = "dedupe"
        let cases = try GoldenFixtures.cases(group)
        XCTAssertEqual(cases.count, 10, "冻结金标 \(group) 用例数应为 10")

        var comparison = GoldenComparison(group: group)
        for (index, item) in cases.enumerated() {
            let id = try GoldenFixtures.string(item, "id", group: group, index: index)
            let actual = DuplicateDetector.markDuplicates(
                existing: try existingTransactions(item, group: group, index: index),
                records: try importRecords(item, group: group, index: index)
            )
            comparison.expect(
                "\(group)[\(index)] \(id)",
                expected: describe(try flags(item, group: group, index: index)),
                actual: describe(actual)
            )
        }
        comparison.assertAllMatched("去重（\(group)）")
    }

    /// 库侧比较：用**真实 in-memory SQLite**（`LedgerStore` + `LedgerDao`）写入已有交易，
    /// 再通过 `LedgerDao.existingTransactions()` 取出与记录比较；
    /// 与 Android 同口径地覆盖 3 条代表性金标（same-remark / inner-duplicate / cross-type-ignored）。
    func testDatabaseBackedDedupeMatchesWeb() throws {
        let group = "dedupe"
        let wanted: Set<String> = ["same-remark", "inner-duplicate", "cross-type-ignored"]
        let cases = try GoldenFixtures.cases(group)

        var comparison = GoldenComparison(group: group)
        var checked = 0

        for (index, item) in cases.enumerated() {
            let id = try GoldenFixtures.string(item, "id", group: group, index: index)
            guard wanted.contains(id) else { continue }
            checked += 1

            let store = try LedgerStore(path: ":memory:")
            defer { store.close() }
            let dao = LedgerDao(store: store)
            let catalog = try dao.catalog()
            let expenseLeaf = try XCTUnwrap(catalog.leafByPath("餐饮·三餐"), "预置支出叶子缺失")
            let incomeLeaf = try XCTUnwrap(catalog.leafByPath("工资薪酬·工资"), "预置收入叶子缺失")

            // 已有交易按方向落到对应叶子（外键要求类目真实存在；与 Android 一致）。
            for transaction in try existingTransactions(item, group: group, index: index) {
                try dao.insertTransaction(
                    txType: transaction.txType,
                    amountCents: transaction.amountCents,
                    categoryId: transaction.txType == .income ? incomeLeaf.id : expenseLeaf.id,
                    txDate: transaction.txDate,
                    remark: transaction.remark
                )
            }

            let actual = DuplicateDetector.markDuplicates(
                existing: try dao.existingTransactions(),
                records: try importRecords(item, group: group, index: index)
            )
            comparison.expect(
                "\(group)[\(index)] \(id)（真实 SQLite 库侧）",
                expected: describe(try flags(item, group: group, index: index)),
                actual: describe(actual)
            )
        }

        XCTAssertEqual(checked, 3, "库侧去重应覆盖 3 条代表性金标用例（金标改动需同步本测试）")
        comparison.assertAllMatched("库侧去重（\(group)）")
    }

    // MARK: - 金标解析

    private func existingTransactions(_ item: [String: Any], group: String, index: Int) throws -> [ExistingTransaction] {
        try GoldenFixtures.objects(item, "existing", group: group, index: index).map { entry in
            ExistingTransaction(
                txDate: try date(entry, group: group, index: index),
                amountCents: try GoldenFixtures.int64(entry, "amount_cents", group: group, index: index),
                // 金标 `existing` 可省略方向（缺省 expense），与 Android `optString("tx_type", "expense")` 一致。
                txType: try txType(entry, group: group, index: index, required: false),
                remark: try GoldenFixtures.stringOrNull(entry, "remark", group: group, index: index)
            )
        }
    }

    private func importRecords(_ item: [String: Any], group: String, index: Int) throws -> [ImportRecord] {
        try GoldenFixtures.objects(item, "records", group: group, index: index).map { entry in
            ImportRecord(
                txDate: try date(entry, group: group, index: index),
                amountCents: try GoldenFixtures.int64(entry, "amount_cents", group: group, index: index),
                txType: try txType(entry, group: group, index: index, required: true),
                remark: try GoldenFixtures.stringOrNull(entry, "remark", group: group, index: index)
            )
        }
    }

    private func date(_ entry: [String: Any], group: String, index: Int) throws -> LocalDate {
        let text = try GoldenFixtures.string(entry, "date", group: group, index: index)
        guard let value = LocalDate(iso: text) else {
            throw GoldenError.wrongType(group: group, index: index, field: "date",
                                        expected: "yyyy-MM-dd（实际：\(text)）")
        }
        return value
    }

    private func txType(
        _ entry: [String: Any],
        group: String,
        index: Int,
        required: Bool
    ) throws -> TxType {
        if !required, GoldenFixtures.isNull(entry, "tx_type") { return .expense }
        let text = try GoldenFixtures.string(entry, "tx_type", group: group, index: index)
        guard let value = TxType(rawValue: text) else {
            throw GoldenError.wrongType(group: group, index: index, field: "tx_type",
                                        expected: "expense/income（实际：\(text)）")
        }
        return value
    }

    private func flags(_ item: [String: Any], group: String, index: Int) throws -> [Bool] {
        try GoldenFixtures.bools(item, "flags", group: group, index: index)
    }

    /// 两侧共用同一口径：`[dup, new, …]`。
    private func describe(_ flags: [Bool]) -> String {
        "[" + flags.map { $0 ? "dup" : "new" }.joined(separator: ", ") + "]"
    }
}

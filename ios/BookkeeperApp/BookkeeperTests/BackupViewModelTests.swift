// 导出/恢复 App 层测试：VM 只调 Core `BackupService`（UI 零校验、零合并、零计数）。
//
// 覆盖：导出→恢复往返一致；旧格式（无 account_balance）可恢复且不清空余额；非法文件**零写入**；
// 恢复必须"先校验预览、再用户确认"（未预览即确认会被拒绝）；取消确认不写库；恢复为合并口径。
import XCTest
import BookkeeperCore
@testable import Bookkeeper

final class BackupViewModelTests: XCTestCase {

    private let today = LocalDate(year: 2026, month: 9, day: 5)

    @MainActor
    private func seededEnvironment() throws -> AppEnvironment {
        let environment = try AppEnvironment.inMemory()
        try environment.dao.insertTransaction(
            txType: .expense, amountCents: 300,
            categoryId: try XCTUnwrap(environment.catalog.leafByPath("餐饮·三餐")).id,
            txDate: LocalDate(year: 2026, month: 9, day: 1), remark: "早饭", payMethod: .wechat
        )
        try environment.dao.insertTransaction(
            txType: .income, amountCents: 500000,
            categoryId: try XCTUnwrap(environment.catalog.leafByPath("工资薪酬·工资")).id,
            txDate: LocalDate(year: 2026, month: 9, day: 3), remark: nil, payMethod: .bankCard
        )
        try environment.dao.upsertUserRule(
            merchantToken: "星巴克",
            categoryId: try XCTUnwrap(environment.catalog.leafByPath("餐饮·咖啡奶茶")).id
        )
        try BudgetService.setBudget(dao: environment.dao, catalog: environment.catalog,
                                    scopeType: .total, amountCents: 300000)
        try environment.dao.setBalanceCents(123456)
        return environment
    }

    @MainActor
    private func snapshot(_ environment: AppEnvironment) throws -> [String] {
        try environment.dao.transactions().map {
            "\($0.txDate)|\($0.txType.rawValue)|\($0.amountCents)|\(environment.catalog.pathOf($0.categoryId) ?? "")|\($0.remark ?? "<nil>")"
        }.sorted()
    }

    @MainActor
    func testExportThenRestoreRoundTripsThroughViewModel() throws {
        let source = try seededEnvironment()
        defer { source.close() }
        let exportModel = BackupViewModel(environment: source, now: { Date(timeIntervalSince1970: 1_787_000_000) })
        let json = try XCTUnwrap(exportModel.makeExportDocument())
        XCTAssertTrue(exportModel.state.isSuccess)
        XCTAssertEqual(exportModel.lastExport?.transactions, 2)
        XCTAssertEqual(exportModel.lastExport?.rules, 1)
        XCTAssertEqual(exportModel.lastExport?.budgets, 1)
        // 固定注入时间 1_787_000_000（= 2026-08-17T20:53:20Z）→ 文件名用 UTC 日期
        XCTAssertEqual(exportModel.suggestedFileName, "bookkeeper-backup-2026-08-17.json")

        // 换机：新库（空）→ 恢复
        let target = try AppEnvironment.inMemory()
        defer { target.close() }
        let importModel = BackupViewModel(environment: target)
        XCTAssertTrue(importModel.prepareRestore(from: Data(json.utf8)))
        XCTAssertEqual(try target.dao.transactions().count, 0, "校验/预览阶段不得写库")
        XCTAssertNotNil(importModel.pendingPreview)
        XCTAssertTrue(importModel.hasPendingRestore)

        XCTAssertTrue(importModel.confirmRestore())
        XCTAssertTrue(importModel.state.isSuccess)
        XCTAssertEqual(importModel.lastRestore?.addedTransactions, 2)
        XCTAssertEqual(importModel.lastRestore?.upsertedRules, 1)
        XCTAssertNil(importModel.pendingPreview, "确认后清空待确认状态")
        XCTAssertEqual(try snapshot(target), try snapshot(source))
        XCTAssertEqual(try target.dao.balanceCents(), 123456)
        XCTAssertEqual(try target.dao.userRules().first?.merchantToken, "星巴克")
    }

    @MainActor
    func testLegacyFileWithoutBalanceRestoresAndKeepsCurrentBalance() throws {
        let source = try seededEnvironment()
        defer { source.close() }
        let exportModel = BackupViewModel(environment: source)
        let json = try XCTUnwrap(exportModel.makeExportDocument())
        var root = try XCTUnwrap(try JSONSerialization.jsonObject(with: Data(json.utf8)) as? [String: Any])
        root.removeValue(forKey: "account_balance")
        let legacy = String(data: try JSONSerialization.data(withJSONObject: root), encoding: .utf8) ?? ""

        let target = try AppEnvironment.inMemory()
        defer { target.close() }
        try target.dao.setBalanceCents(777)
        let model = BackupViewModel(environment: target)
        XCTAssertTrue(model.prepareRestore(from: Data(legacy.utf8)))
        XCTAssertTrue(model.confirmRestore())
        XCTAssertEqual(try target.dao.transactions().count, 2, "旧格式可正常恢复")
        XCTAssertEqual(try target.dao.balanceCents(), 777, "文件不含余额 → 不清空/不覆盖现有余额")
    }

    @MainActor
    func testInvalidFileIsRejectedWithZeroWrites() throws {
        let environment = try seededEnvironment()
        defer { environment.close() }
        let before = try snapshot(environment)
        let model = BackupViewModel(environment: environment)

        let cases = [
            "not-json",
            #"{"format":"other","version":1,"transactions":[]}"#,
            #"{"format":"bookkeeper-backup","version":3,"transactions":[]}"#,
            #"{"format":"bookkeeper-backup","version":1,"transactions":[{"tx_date":"2026-09-01","tx_type":"expense","amount_cents":0,"category_path":"餐饮·三餐"}]}"#,
        ]
        for text in cases {
            XCTAssertFalse(model.prepareRestore(from: Data(text.utf8)), "非法文件必须被拒：\(text)")
            XCTAssertTrue(model.state.isFailure)
            XCTAssertNil(model.pendingPreview)
            XCTAssertFalse(model.hasPendingRestore)
            XCTAssertFalse(model.confirmRestore(), "未通过校验时确认恢复必须被拒绝")
        }
        XCTAssertEqual(try snapshot(environment), before, "非法文件零写入")
        XCTAssertEqual(try environment.dao.balanceCents(), 123456)
    }

    @MainActor
    func testCancelRestoreKeepsLedgerUnchanged() throws {
        let source = try seededEnvironment()
        defer { source.close() }
        let json = try XCTUnwrap(BackupViewModel(environment: source).makeExportDocument())

        let target = try AppEnvironment.inMemory()
        defer { target.close() }
        let model = BackupViewModel(environment: target)
        XCTAssertTrue(model.prepareRestore(from: Data(json.utf8)))
        model.cancelRestore()
        XCTAssertFalse(model.hasPendingRestore)
        XCTAssertNil(model.pendingPreview)
        XCTAssertEqual(try target.dao.transactions().count, 0, "取消后不写库")
        XCTAssertFalse(model.confirmRestore(), "取消后不能凭旧的预览直接恢复")
    }

    @MainActor
    func testRestoreIsMergeAndDedupesInsteadOfReplacing() throws {
        let environment = try seededEnvironment()
        defer { environment.close() }
        let json = try XCTUnwrap(BackupViewModel(environment: environment).makeExportDocument())
        let model = BackupViewModel(environment: environment)

        XCTAssertTrue(model.prepareRestore(from: Data(json.utf8)))
        XCTAssertEqual(model.pendingPreview?.duplicateTransactions, 1,
                       "预览应如实提示：有备注的那笔将按去重口径跳过")
        XCTAssertTrue(model.confirmRestore())
        // 冻结去重口径：有备注的 1 笔判重跳过 + 空备注的收入永不判重 → 追加 1 笔
        XCTAssertEqual(model.lastRestore?.addedTransactions, 1)
        XCTAssertEqual(model.lastRestore?.skippedDuplicateTransactions, 1)
        XCTAssertEqual(try environment.dao.transactions().count, 3, "合并口径：不删除原账本")
    }

    @MainActor
    func testExportWithoutBalanceOmitsAccountBalanceField() throws {
        let environment = try AppEnvironment.inMemory()
        defer { environment.close() }
        let model = BackupViewModel(environment: environment)
        let json = try XCTUnwrap(model.makeExportDocument())
        XCTAssertFalse(json.contains("account_balance"), "未设置余额 → 导出不含该字段")
        XCTAssertFalse(json.contains("\"id\":"), "导出不含本地 id")
        XCTAssertTrue(json.contains("bookkeeper-backup"))
    }
}

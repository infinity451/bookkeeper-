// 导出 / 恢复行为测试（真实 SQLite 内存库）：与 Android `BackupServiceTest` 同构。
//
// 覆盖（IOS-TASKBOOK §iOS-8 验收）：导出→恢复往返一致；不含本地 id；旧格式（无 account_balance）
// 可恢复且不清空余额；非法文件解析阶段报错且**零写入**；恢复中途失败**整批回滚**；
// 合并口径（不删除原账本）+ 冻结去重；未知类目/悬空预算跳过并计数；空账本往返；导出确定性。
import XCTest
@testable import BookkeeperCore

final class BackupServiceTests: XCTestCase {

    private var store: LedgerStore!
    private var dao: LedgerDao!
    private var catalog: CategoryCatalog!
    private let exportedAt = "2026-09-10 10:00:00"

    override func setUpWithError() throws {
        try resetEnvironment()
    }

    override func tearDownWithError() throws {
        store?.close()
    }

    /// 重开数据库（模拟换机/新库）。
    private func resetEnvironment() throws {
        store?.close()
        store = try LedgerStore(path: ":memory:")
        dao = LedgerDao(store: store)
        catalog = try dao.catalog()
    }

    private func date(_ year: Int, _ month: Int, _ day: Int) -> LocalDate {
        LocalDate(year: year, month: month, day: day)
    }

    private func seed() throws {
        try dao.insertTransaction(txType: .expense, amountCents: 300,
                                  categoryId: try XCTUnwrap(catalog.leafByPath("餐饮·三餐")).id,
                                  txDate: date(2026, 9, 1), remark: "早饭", payMethod: .wechat)
        try dao.insertTransaction(txType: .expense, amountCents: 1200,
                                  categoryId: try XCTUnwrap(catalog.leafByPath("交通出行·打车")).id,
                                  txDate: date(2026, 9, 2), remark: "打车去机场", payMethod: .alipay)
        try dao.insertTransaction(txType: .income, amountCents: 500000,
                                  categoryId: try XCTUnwrap(catalog.leafByPath("工资薪酬·工资")).id,
                                  txDate: date(2026, 9, 3), remark: nil, payMethod: .bankCard)
        try dao.upsertUserRule(merchantToken: "星巴克",
                               categoryId: try XCTUnwrap(catalog.leafByPath("餐饮·咖啡奶茶")).id)
        try BudgetService.setBudget(dao: dao, catalog: catalog, scopeType: .total, amountCents: 300000)
        try BudgetService.setBudget(dao: dao, catalog: catalog, scopeType: .category, amountCents: 50000,
                                    categoryId: try XCTUnwrap(catalog.topByName("餐饮")).id)
        try dao.setBalanceCents(123456)
    }

    /// 语义快照（与 Android 同口径；排序后逐项比较）。
    private func snapshot() throws -> [String] {
        try dao.transactions().map { transaction in
            [
                transaction.txDate.description,
                transaction.txType.rawValue,
                String(transaction.amountCents),
                catalog.pathOf(transaction.categoryId) ?? "",
                transaction.remark ?? "<nil>",
                transaction.payMethod.rawValue,
                transaction.classificationSource.rawValue,
            ].joined(separator: "|")
        }.sorted()
    }

    // MARK: - 往返

    func testExportThenRestoreIntoFreshLedgerRoundTripsAllData() throws {
        try seed()
        let before = try snapshot()
        let json = try BackupService.exportJSON(dao: dao, catalog: catalog, exportedAt: exportedAt)

        try resetEnvironment()                       // 换机/新库
        XCTAssertEqual(try dao.transactions().count, 0)

        let result = try BackupService.restore(dao: dao, catalog: catalog,
                                               document: try BackupService.parse(json))
        XCTAssertEqual(result.addedTransactions, 3)
        XCTAssertEqual(result.skippedDuplicateTransactions, 0)
        XCTAssertEqual(result.upsertedRules, 1)
        XCTAssertEqual(result.appliedBudgets, 2)
        XCTAssertEqual(try snapshot(), before, "导出→恢复必须逐项一致（日期/收支/金额/路径/备注/支付/来源）")
        XCTAssertEqual(try dao.userRules().count, 1)
        XCTAssertEqual(try dao.userRules().first?.merchantToken, "星巴克")
        XCTAssertEqual(try dao.budgets().count, 2)
        XCTAssertEqual(try dao.budgets().first { $0.scopeType == .category }?.amountCents, 50000)
        XCTAssertEqual(try dao.balanceCents(), 123456, "个人余额随导出携带并恢复")
    }

    func testExportCarriesNoLocalIds() throws {
        try seed()
        let json = try BackupService.exportJSON(dao: dao, catalog: catalog, exportedAt: exportedAt)
        let root = try XCTUnwrap(try JSONSerialization.jsonObject(with: Data(json.utf8)) as? [String: Any])
        XCTAssertEqual(root["format"] as? String, "bookkeeper-backup")
        XCTAssertEqual((root["version"] as? NSNumber)?.intValue, 1)

        let transactions = try XCTUnwrap(root["transactions"] as? [[String: Any]])
        let first = try XCTUnwrap(transactions.first)
        XCTAssertNil(first["id"], "导出不得包含本地 id（换机后 id 会变）")
        XCTAssertNil(first["category_id"], "导出不得包含本地类目 id")
        XCTAssertNotNil(first["category_path"], "跨端只认「一级·二级」类目路径")

        // 全文件层面再扫一遍：任何 `id` 字段都不应出现
        let raw = json.replacingOccurrences(of: " ", with: "")
        XCTAssertFalse(raw.contains("\"id\":"), "导出文件不应出现 id 字段")
        XCTAssertFalse(raw.contains("\"category_id\":"), "导出文件不应出现 category_id 字段")
    }

    func testLegacyFileWithoutBalanceRestoresAndKeepsExistingBalance() throws {
        try seed()
        let json = try BackupService.exportJSON(dao: dao, catalog: catalog, exportedAt: exportedAt)
        // 造"旧版本导出"：删掉 account_balance 字段
        var root = try XCTUnwrap(try JSONSerialization.jsonObject(with: Data(json.utf8)) as? [String: Any])
        root.removeValue(forKey: "account_balance")
        let legacy = String(data: try JSONSerialization.data(withJSONObject: root), encoding: .utf8) ?? ""

        try resetEnvironment()
        try dao.setBalanceCents(777)                 // 现有余额
        let result = try BackupService.restore(dao: dao, catalog: catalog,
                                               document: try BackupService.parse(legacy))
        XCTAssertEqual(result.addedTransactions, 3, "旧格式（无余额字段）可正常恢复")
        XCTAssertEqual(try dao.balanceCents(), 777, "文件不含余额 → 不清空/不覆盖现有余额")
    }

    func testRestoreIsMergeAndDedupesByFrozenRule() throws {
        try seed()
        let json = try BackupService.exportJSON(dao: dao, catalog: catalog, exportedAt: exportedAt)
        // 恢复到原库（数据已在）：命中冻结去重口径的 2 笔跳过；空备注永不判重 → 无备注收入再追加 1 笔。
        let second = try BackupService.restore(dao: dao, catalog: catalog,
                                               document: try BackupService.parse(json))
        XCTAssertEqual(second.addedTransactions, 1)
        XCTAssertEqual(second.skippedDuplicateTransactions, 2)
        XCTAssertEqual(try dao.transactions().count, 4, "恢复是合并，不删除原账本")
    }

    func testRestoreSkipsUnknownCategoriesWithoutTouchingOthers() throws {
        try seed()
        var root = try XCTUnwrap(
            try JSONSerialization.jsonObject(with: Data(try BackupService.exportJSON(
                dao: dao, catalog: catalog, exportedAt: exportedAt).utf8)) as? [String: Any]
        )
        var transactions = try XCTUnwrap(root["transactions"] as? [[String: Any]])
        transactions.append([
            "tx_date": "2026-09-04", "tx_type": "expense", "amount_cents": 999,
            "category_path": "不存在的类目·不存在", "remark": "未知类目",
            "pay_method": "其他", "classification_source": "manual",
        ])
        root["transactions"] = transactions
        let json = String(data: try JSONSerialization.data(withJSONObject: root), encoding: .utf8) ?? ""
        let document = try BackupService.parse(json)

        let preview = try BackupService.preview(dao: dao, catalog: catalog, document: document)
        XCTAssertEqual(preview.unknownCategoryTransactions, 1)

        let result = try BackupService.restore(dao: dao, catalog: catalog, document: document)
        XCTAssertEqual(result.skippedDuplicateTransactions, 2)
        XCTAssertEqual(result.skippedUnknownCategoryTransactions, 1)
        XCTAssertEqual(try dao.transactions().count, 4, "未知类目跳过，其余不受影响")
    }

    func testEmptyLedgerExportsAndRestores() throws {
        let json = try BackupService.exportJSON(dao: dao, catalog: catalog, exportedAt: exportedAt)
        let result = try BackupService.restore(dao: dao, catalog: catalog,
                                               document: try BackupService.parse(json))
        XCTAssertEqual(result.addedTransactions, 0)
        XCTAssertEqual(try dao.transactions().count, 0)
        XCTAssertNil(try dao.balanceCents(), "未设置余额 → 导出不含 account_balance")
    }

    // MARK: - 非法输入：解析阶段报错且零写入

    func testInvalidBackupsAreRejectedBeforeAnyWrite() throws {
        try seed()
        let before = try snapshot()
        let cases: [String] = [
            "not-json",
            #"{"format":"other","version":1,"transactions":[]}"#,
            #"{"format":"bookkeeper-backup","version":2,"transactions":[]}"#,
            #"{"format":"bookkeeper-backup","transactions":[]}"#,
            #"{"format":"bookkeeper-backup","version":1,"transactions":[{"tx_date":"2026-13-01","tx_type":"expense","amount_cents":1,"category_path":"餐饮·三餐"}]}"#,
            #"{"format":"bookkeeper-backup","version":1,"transactions":[{"tx_date":"2026-02-30","tx_type":"expense","amount_cents":1,"category_path":"餐饮·三餐"}]}"#,
            #"{"format":"bookkeeper-backup","version":1,"transactions":[{"tx_date":"2026-09-01","tx_type":"expense","amount_cents":0,"category_path":"餐饮·三餐"}]}"#,
            #"{"format":"bookkeeper-backup","version":1,"transactions":[{"tx_date":"2026-09-01","tx_type":"transfer","amount_cents":1,"category_path":"餐饮·三餐"}]}"#,
            #"{"format":"bookkeeper-backup","version":1,"budgets":[{"scope_type":"category","category_path":null,"amount_cents":100}]}"#,
            #"{"format":"bookkeeper-backup","version":1,"account_balance":{"amount_cents":"一百"}}"#,
        ]
        for text in cases {
            XCTAssertThrowsError(try BackupService.parse(text), "应拒绝：\(text)") { error in
                XCTAssertTrue(error is BackupServiceError, "必须是备份校验错误：\(error)")
            }
        }
        XCTAssertEqual(try snapshot(), before, "解析失败不得写任何数据")
        XCTAssertEqual(try dao.balanceCents(), 123456)
    }

    func testFailureDuringRestoreRollsBackEverything() throws {
        try seed()
        let json = try BackupService.exportJSON(dao: dao, catalog: catalog, exportedAt: exportedAt)
        try resetEnvironment()
        try dao.setBalanceCents(500)
        let document = try BackupService.parse(json)

        struct WriteFailure: Error {}
        struct FailingWriter: BackupWriter {
            let dao: LedgerDao
            final class Counter { var inserts = 0 }
            let counter = Counter()

            func insertTransaction(_ transaction: BackupTransaction, categoryId: String) throws {
                counter.inserts += 1
                if counter.inserts == 2 { throw WriteFailure() }
                try dao.insertTransaction(txType: transaction.txType, amountCents: transaction.amountCents,
                                          categoryId: categoryId, txDate: transaction.txDate,
                                          remark: transaction.remark)
            }

            func upsertUserRule(merchantToken: String, categoryId: String) throws {
                try dao.upsertUserRule(merchantToken: merchantToken, categoryId: categoryId)
            }

            func setBudget(scopeType: BudgetScope, categoryPath: String?, amountCents: Cents) throws {}
        }

        XCTAssertThrowsError(
            try BackupService.restore(dao: dao, catalog: catalog, document: document,
                                      writer: FailingWriter(dao: dao))
        )
        XCTAssertEqual(try dao.transactions().count, 0, "失败必须整批回滚（交易）")
        XCTAssertEqual(try dao.userRules().count, 0, "失败必须整批回滚（用户规则）")
        XCTAssertEqual(try dao.balanceCents(), 500, "失败必须整批回滚（余额）")
    }

    // MARK: - 悬空预算 / 确定性

    func testOrphanBudgetSurvivesExportAndIsSkippedOnRestore() throws {
        try seed()
        try dao.insertBudget(scopeType: .category, categoryId: nil, amountCents: 700)   // 悬空预算
        let json = try BackupService.exportJSON(dao: dao, catalog: catalog, exportedAt: exportedAt)

        let root = try XCTUnwrap(try JSONSerialization.jsonObject(with: Data(json.utf8)) as? [String: Any])
        let budgets = try XCTUnwrap(root["budgets"] as? [[String: Any]])
        XCTAssertTrue(budgets.contains { ($0["orphan"] as? NSNumber)?.boolValue == true },
                      "悬空预算导出时保留并标记 orphan=true")

        let document = try BackupService.parse(json)
        let preview = try BackupService.preview(dao: dao, catalog: catalog, document: document)
        XCTAssertEqual(preview.unknownCategoryBudgets, 1)
        let result = try BackupService.restore(dao: dao, catalog: catalog, document: document)
        XCTAssertEqual(result.skippedUnknownCategoryBudgets, 1, "悬空预算恢复时跳过（没有可引用的类目）")
        XCTAssertEqual(result.appliedBudgets, 2)
    }

    func testExportIsDeterministic() throws {
        try seed()
        let first = try BackupService.exportJSON(dao: dao, catalog: catalog, exportedAt: exportedAt)
        let second = try BackupService.exportJSON(dao: dao, catalog: catalog, exportedAt: exportedAt)
        XCTAssertEqual(first, second, "同一账本两次导出必须逐字节一致")
    }

    func testRestoreDoesNotTouchUnknownCategoryRecordsButCountsThem() throws {
        try seed()
        var root = try XCTUnwrap(
            try JSONSerialization.jsonObject(with: Data(try BackupService.exportJSON(
                dao: dao, catalog: catalog, exportedAt: exportedAt).utf8)) as? [String: Any]
        )
        root["user_rules"] = [["merchant_token": "未知商户", "category_path": "不存在·不存在"]]
        root["budgets"] = [
            ["scope_type": "category", "category_path": "不存在", "amount_cents": 100],
            ["scope_type": "total", "category_path": NSNull(), "amount_cents": 999],
        ]
        let json = String(data: try JSONSerialization.data(withJSONObject: root), encoding: .utf8) ?? ""
        let document = try BackupService.parse(json)

        let preview = try BackupService.preview(dao: dao, catalog: catalog, document: document)
        XCTAssertEqual(preview.unknownCategoryRules, 1)
        XCTAssertEqual(preview.unknownCategoryBudgets, 1)

        let result = try BackupService.restore(dao: dao, catalog: catalog, document: document)
        XCTAssertEqual(result.skippedUnknownCategoryRules, 1)
        XCTAssertEqual(result.skippedUnknownCategoryBudgets, 1)
        XCTAssertEqual(result.appliedBudgets, 1, "总预算仍应写入")
        XCTAssertEqual(try dao.budgets().first { $0.scopeType == .total }?.amountCents, 999)
    }
}

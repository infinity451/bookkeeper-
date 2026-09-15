// iOS-2A 手动记账：新增闭环（输入 → 校验 → TransactionService → SQLite）的行为测试。
//
// 其中"金标驱动"部分与 Android `ManualEntryCrossEndTest.createMatchesWeb` 同构：
// 冻结金标 `crossend/import/golden_manual.json` 的 `manual.create`（9 条），
// 成功用例校验**已落库**行的类目路径与分类来源，失败用例要求抛出领域校验错误。
import XCTest
@testable import BookkeeperCore

final class TransactionServiceTests: XCTestCase {

    private enum ScenarioError: Error, CustomStringConvertible {
        case unknownScenario(String)
        case missingCategory(String)
        case rowMissing(String)

        var description: String {
            switch self {
            case .unknownScenario(let id):
                return "未知的记账场景：\(id)（金标新增了本测试未支持的场景）"
            case .missingCategory(let name):
                return "预置类目缺失：\(name)"
            case .rowMissing(let id):
                return "交易写入后读不回：\(id)"
            }
        }
    }

    private var store: LedgerStore!
    private var dao: LedgerDao!
    private var catalog: CategoryCatalog!
    private var builtinRules: [BuiltinRule]!

    override func setUpWithError() throws {
        store = try LedgerStore(path: ":memory:")   // 真实 SQLite（内存库），与生产同一 schema/外键/seed
        dao = LedgerDao(store: store)
        catalog = try dao.catalog()
        builtinRules = try BuiltinRuleRepository.load()
    }

    override func tearDownWithError() throws {
        store?.close()
    }

    // MARK: - 金标驱动（对齐 Android createMatchesWeb）

    func testCreateMatchesFrozenGolden() throws {
        let group = "manual.create"
        // 寻址与 Android 一致：金标分组挂在 `manual` 之下（`manual.create`）。
        let cases = try GoldenFixtures.cases("create", in: "manual", from: GoldenFixtures.manualGoldenPath)
        XCTAssertEqual(cases.count, 9, "冻结金标 golden_manual.manual.create 用例数应为 9")

        var comparison = GoldenComparison(group: group)
        for (index, item) in cases.enumerated() {
            let id = try GoldenFixtures.string(item, "id", group: group, index: index)
            let expected = try GoldenFixtures.object(item, "expected", group: group, index: index)
            let expectedOk = try GoldenFixtures.bool(expected, "ok", group: group, index: index)

            let expectedText: String
            if expectedOk {
                let path = try GoldenFixtures.string(expected, "category_path", group: group, index: index)
                let source = try GoldenFixtures.string(expected, "source", group: group, index: index)
                expectedText = "ok path=\(path) source=\(source)"
            } else {
                expectedText = "error"
            }

            comparison.expect(
                "\(group)[\(index)] \(id)",
                expected: expectedText,
                actual: try createOutcome(id)
            )
        }
        comparison.assertAllMatched("手动记账新增（\(group)）")
    }

    // MARK: - 字段落库与失败不写入

    func testCreatePersistsAllFields() throws {
        let txDate = LocalDate(year: 2026, month: 3, day: 5)
        let id = try TransactionService.createTransaction(
            dao: dao, catalog: catalog, rules: builtinRules, userRules: [],
            amountCents: 1234, txType: .expense, txDate: txDate, remark: "午饭",
            categoryId: try leaf("餐饮·三餐").id, payMethod: .wechat
        )

        let row = try XCTUnwrap(try dao.transaction(id), "新增后应能按 id 读回交易")
        XCTAssertEqual(row.id, id)
        XCTAssertEqual(row.amountCents, 1234)
        XCTAssertEqual(row.txType, .expense)
        XCTAssertEqual(catalog.pathOf(row.categoryId), "餐饮·三餐")
        XCTAssertEqual(row.txDate, txDate)
        XCTAssertEqual(row.remark, "午饭")
        XCTAssertEqual(row.payMethod, .wechat)
        XCTAssertEqual(row.classificationSource, .manual)
        XCTAssertFalse(row.createdAtUtc.isEmpty)
        XCTAssertEqual(row.createdAtUtc, row.updatedAtUtc, "新增时创建/更新时间应一致")
        XCTAssertEqual(try dao.existingTransactions().count, 1)
    }

    func testCreateRejectsInvalidInputsWithoutWriting() throws {
        let before = try dao.existingTransactions().count
        let txDate = LocalDate(year: 2026, month: 3, day: 1)

        XCTAssertThrowsError(
            try TransactionService.createTransaction(
                dao: dao, catalog: catalog, rules: builtinRules, userRules: [],
                amountCents: 0, txType: .expense, txDate: txDate, remark: "x",
                categoryId: try leaf("餐饮·三餐").id
            )
        ) { XCTAssertEqual($0 as? TransactionServiceError, .invalidAmount, "金额为 0 必须拒绝") }

        XCTAssertThrowsError(
            try TransactionService.createTransaction(
                dao: dao, catalog: catalog, rules: builtinRules, userRules: [],
                amountCents: -1, txType: .expense, txDate: txDate, remark: "x",
                categoryId: try leaf("餐饮·三餐").id
            )
        ) { XCTAssertEqual($0 as? TransactionServiceError, .invalidAmount, "负数金额必须拒绝") }

        XCTAssertThrowsError(
            try TransactionService.createTransaction(
                dao: dao, catalog: catalog, rules: builtinRules, userRules: [],
                amountCents: 100, txType: .expense, txDate: txDate, remark: "x"
            )
        ) { XCTAssertEqual($0 as? TransactionServiceError, .categoryRequired, "manual 未选类目必须拒绝") }

        XCTAssertThrowsError(
            try TransactionService.createTransaction(
                dao: dao, catalog: catalog, rules: builtinRules, userRules: [],
                amountCents: 100, txType: .expense, txDate: txDate, remark: "x",
                categoryId: try top("餐饮").id
            )
        ) { XCTAssertEqual($0 as? LedgerValidationError, .notLeaf, "一级类目必须拒绝") }

        XCTAssertThrowsError(
            try TransactionService.createTransaction(
                dao: dao, catalog: catalog, rules: builtinRules, userRules: [],
                amountCents: 100, txType: .expense, txDate: txDate, remark: "x",
                categoryId: try leaf("工资薪酬·工资").id
            )
        ) { XCTAssertEqual($0 as? LedgerValidationError, .kindMismatch, "收入类目配支出方向必须拒绝") }

        XCTAssertThrowsError(
            try TransactionService.createTransaction(
                dao: dao, catalog: catalog, rules: builtinRules, userRules: [],
                amountCents: 100, txType: .expense, txDate: txDate,
                remark: "某不知名小店 xyz", classificationMethod: .auto
            )
        ) { XCTAssertEqual($0 as? TransactionServiceError, .autoClassificationNeedsFallback, "auto 未命中且无兜底必须拒绝") }

        XCTAssertEqual(try dao.existingTransactions().count, before, "失败的记账不得写入任何行")
    }

    func testAutoClassificationPersistsRuleCategoryAndSource() throws {
        let id = try TransactionService.createTransaction(
            dao: dao, catalog: catalog, rules: builtinRules, userRules: [],
            amountCents: 3000, txType: .expense, txDate: LocalDate(year: 2026, month: 3, day: 1),
            remark: "美团外卖", classificationMethod: .auto
        )

        let row = try XCTUnwrap(try dao.transaction(id))
        XCTAssertEqual(catalog.pathOf(row.categoryId), "餐饮·外卖")
        XCTAssertEqual(row.classificationSource, .builtinRule)
        XCTAssertEqual(row.amountCents, 3000)
    }

    func testFallbackLeafMatchesWeb() throws {
        let expense = try TransactionService.fallbackLeaf(catalog: catalog, txType: .expense)
        XCTAssertEqual(catalog.pathOf(expense.id), "其他·其他")

        let income = try TransactionService.fallbackLeaf(catalog: catalog, txType: .income)
        XCTAssertEqual(catalog.pathOf(income.id), "其他收入·其他")
    }

    // MARK: - 金标驱动：编辑（manual.update，4 条）

    func testUpdateMatchesFrozenGolden() throws {
        let group = "manual.update"
        let cases = try GoldenFixtures.cases("update", in: "manual", from: GoldenFixtures.manualGoldenPath)
        XCTAssertEqual(cases.count, 4, "冻结金标 golden_manual.manual.update 用例数应为 4")

        var comparison = GoldenComparison(group: group)
        for (index, item) in cases.enumerated() {
            let id = try GoldenFixtures.string(item, "id", group: group, index: index)
            let expected = try GoldenFixtures.object(item, "expected", group: group, index: index)
            let expectedOk = try GoldenFixtures.bool(expected, "ok", group: group, index: index)
            let expectedRules = try expectedUserRules(expected, group: group, index: index)

            let expectedText: String
            if expectedOk {
                let path = try GoldenFixtures.string(expected, "category_path", group: group, index: index)
                let source = try GoldenFixtures.string(expected, "source", group: group, index: index)
                expectedText = "ok path=\(path) source=\(source) rules=\(expectedRules)"
            } else {
                expectedText = "error"
            }

            comparison.expect(
                "\(group)[\(index)] \(id)",
                expected: expectedText,
                actual: try updateOutcome(id)
            )
        }
        comparison.assertAllMatched("交易编辑（\(group)）")
    }

    // MARK: - 金标驱动：列表与筛选（manual.list，5 条）

    func testListAndFilterMatchFrozenGolden() throws {
        let group = "manual.list"
        let cases = try GoldenFixtures.cases("list", in: "manual", from: GoldenFixtures.manualGoldenPath)
        XCTAssertEqual(cases.count, 5, "冻结金标 golden_manual.manual.list 用例数应为 5")

        // 数据集与 Android `listAndFilterMatchWeb` 一致（用 sourceOverride 造出规则来源行）。
        let dataset: [(amount: Cents, type: TxType, day: Int, path: String, source: ClassificationSource, remark: String)] = [
            (300, .expense, 1, "餐饮·三餐", .manual, "三餐A"),
            (100, .expense, 2, "餐饮·外卖", .builtinRule, "美团外卖"),
            (50000, .income, 3, "工资薪酬·工资", .manual, "工资"),
            (200, .expense, 4, "餐饮·三餐", .manual, "三餐B"),
        ]
        for row in dataset {
            try TransactionService.createTransaction(
                dao: dao, catalog: catalog, rules: builtinRules, userRules: [],
                amountCents: row.amount, txType: row.type,
                txDate: LocalDate(year: 2026, month: 3, day: row.day),
                remark: row.remark, categoryId: try leaf(row.path).id,
                sourceOverride: row.source
            )
        }

        var comparison = GoldenComparison(group: group)
        for (index, item) in cases.enumerated() {
            let id = try GoldenFixtures.string(item, "id", group: group, index: index)
            let expected = try GoldenFixtures.object(item, "expected", group: group, index: index)
            let expectedText = try describeExpectedPage(expected, group: group, index: index)
            let actualText = try describePage(try listPage(id))
            comparison.expect("\(group)[\(index)] \(id)", expected: expectedText, actual: actualText)
        }
        comparison.assertAllMatched("流水列表与筛选（\(group)）")
    }

    // MARK: - 金标场景驱动（与 Android 用例构造逐一对应）

    /// 执行编辑金标场景：每种用例都基于**全新库**（避开 UserRule 跨用例累积，与 Android 一致），
    /// 先建一条 auto 命中"美团外卖"的基准交易，再按用例编辑；随后读回类目/来源与用户规则。
    private func updateOutcome(_ id: String) throws -> String {
        let freshStore = try LedgerStore(path: ":memory:")
        defer { freshStore.close() }
        let freshDao = LedgerDao(store: freshStore)
        let freshCatalog = try freshDao.catalog()
        let baseRules = builtinRules!
        let day = LocalDate(year: 2026, month: 3, day: 1)

        let txId = try TransactionService.createTransaction(
            dao: freshDao, catalog: freshCatalog, rules: baseRules, userRules: [],
            amountCents: 3000, txType: .expense, txDate: day, remark: "美团外卖",
            classificationMethod: .auto
        )
        func leafId(_ path: String) throws -> String {
            guard let node = freshCatalog.leafByPath(path) else { throw ScenarioError.missingCategory(path) }
            return node.id
        }

        switch id {
        case "edit_amount_only_keeps_source":
            try TransactionService.updateTransaction(
                dao: freshDao, catalog: freshCatalog, rules: baseRules, userRules: [], id: txId,
                amountCents: 3500, txDate: LocalDate(year: 2026, month: 3, day: 2), remark: "美团外卖"
            )
        case "edit_auto_reclassifies":
            try TransactionService.updateTransaction(
                dao: freshDao, catalog: freshCatalog, rules: baseRules, userRules: [], id: txId,
                amountCents: 3000, txDate: day, remark: "美团外卖", classificationMethod: .auto
            )
        case "edit_manual_change_learns":
            try TransactionService.updateTransaction(
                dao: freshDao, catalog: freshCatalog, rules: baseRules, userRules: [], id: txId,
                amountCents: 3000, txDate: day, remark: "美团外卖", categoryId: try leafId("餐饮·三餐")
            )
        case "edit_auto_miss_keeps":
            try TransactionService.updateTransaction(
                dao: freshDao, catalog: freshCatalog, rules: baseRules, userRules: [], id: txId,
                amountCents: 3000, txDate: day, remark: "某不知名小店 xyz", classificationMethod: .auto
            )
        default:
            throw ScenarioError.unknownScenario(id)
        }

        guard let row = try freshDao.transaction(txId) else { throw ScenarioError.rowMissing(txId) }
        let path = freshCatalog.pathOf(row.categoryId) ?? "nil"
        var rulesText: [String] = []
        for rule in try freshDao.userRules() {
            rulesText.append("\(rule.merchantToken)→\(freshCatalog.pathOf(rule.categoryId) ?? "nil")")
        }
        return "ok path=\(path) source=\(row.classificationSource.rawValue) rules=[\(rulesText.joined(separator: ", "))]"
    }

    private func expectedUserRules(
        _ expected: [String: Any],
        group: String,
        index: Int
    ) throws -> String {
        let entries = try GoldenFixtures.objects(expected, "user_rule", group: group, index: index)
        let text = try entries.map { entry in
            let token = try GoldenFixtures.string(entry, "token", group: group, index: index)
            let path = try GoldenFixtures.string(entry, "category_path", group: group, index: index)
            return "\(token)→\(path)"
        }
        return "[" + text.joined(separator: ", ") + "]"
    }

    /// 与 Android 一致的金标查询映射。
    private func listPage(_ id: String) throws -> TransactionPage {
        switch id {
        case "all":
            return try TransactionService.listTransactions(dao: dao)
        case "date_closed":
            return try TransactionService.listTransactions(
                dao: dao,
                start: LocalDate(year: 2026, month: 3, day: 2),
                end: LocalDate(year: 2026, month: 3, day: 3)
            )
        case "by_category":
            return try TransactionService.listTransactions(dao: dao, categoryId: try leaf("餐饮·三餐").id)
        case "by_type":
            return try TransactionService.listTransactions(dao: dao, txType: .income)
        case "page_2":
            return try TransactionService.listTransactions(dao: dao, page: 2, pageSize: 2)
        default:
            throw ScenarioError.unknownScenario(id)
        }
    }

    private func describeExpectedPage(
        _ expected: [String: Any],
        group: String,
        index: Int
    ) throws -> String {
        let total = try GoldenFixtures.int64(expected, "total", group: group, index: index)
        let page = try GoldenFixtures.int64(expected, "page", group: group, index: index)
        let pages = try GoldenFixtures.int64(expected, "pages", group: group, index: index)
        let rows = try GoldenFixtures.objects(expected, "rows", group: group, index: index)
        let rowText = try rows.map { row -> String in
            let amount = try GoldenFixtures.int64(row, "amount_cents", group: group, index: index)
            let date = try GoldenFixtures.string(row, "tx_date", group: group, index: index)
            let path = try GoldenFixtures.string(row, "category_path", group: group, index: index)
            let source = try GoldenFixtures.string(row, "source", group: group, index: index)
            return "\(amount)@\(date)/\(path)/\(source)"
        }
        return describePage(total: total, page: page, pages: pages, rows: rowText)
    }

    private func describePage(_ page: TransactionPage) throws -> String {
        let rowText = page.items.map { item -> String in
            let path = catalog.pathOf(item.categoryId) ?? "nil"
            return "\(item.amountCents)@\(item.txDate.description)/\(path)/\(item.classificationSource.rawValue)"
        }
        return describePage(total: Int64(page.total), page: Int64(page.page), pages: Int64(page.pages), rows: rowText)
    }

    private func describePage(total: Int64, page: Int64, pages: Int64, rows: [String]) -> String {
        "total=\(total) page=\(page) pages=\(pages) rows=[\(rows.joined(separator: ", "))]"
    }

    /// 执行金标场景并读回**已落库**的行；只有金标认可的领域校验错误才计为 `error`，
    /// 其它错误（基础设施/预置数据异常）一律 `XCTFail`，避免把非预期失败当成"符合金标"。
    private func createOutcome(_ id: String) throws -> String {
        do {
            let txId = try createScenario(id)
            guard let row = try dao.transaction(txId) else { throw ScenarioError.rowMissing(txId) }
            let path = catalog.pathOf(row.categoryId) ?? "nil"
            return "ok path=\(path) source=\(row.classificationSource.rawValue)"
        } catch let error as TransactionServiceError {
            switch error {
            case .autoClassificationNeedsFallback, .categoryRequired, .invalidAmount:
                return "error"
            case .fallbackCategoryMissing, .transactionNotFound:
                // 这两个错误在"新增"路径上都不应该出现（预置类目异常 / 目标交易不存在）→ 必须显式失败。
                XCTFail("\(id)：抛出 \(error)，非金标期望的校验失败")
                return "error"
            }
        } catch is LedgerValidationError {
            return "error"
        } catch {
            XCTFail("\(id)：抛出非领域错误 \(error)")
            return "error"
        }
    }

    private func createScenario(_ id: String) throws -> String {
        let day = LocalDate(year: 2026, month: 3, day: 1)
        switch id {
        case "manual_leaf":
            return try TransactionService.createTransaction(
                dao: dao, catalog: catalog, rules: builtinRules, userRules: [],
                amountCents: 1500, txType: .expense, txDate: day, remark: "午饭",
                categoryId: try leaf("餐饮·三餐").id
            )
        case "auto_hit":
            return try TransactionService.createTransaction(
                dao: dao, catalog: catalog, rules: builtinRules, userRules: [],
                amountCents: 3000, txType: .expense, txDate: day, remark: "美团外卖",
                classificationMethod: .auto
            )
        case "auto_miss_with_fallback":
            return try TransactionService.createTransaction(
                dao: dao, catalog: catalog, rules: builtinRules, userRules: [],
                amountCents: 1000, txType: .expense, txDate: day, remark: "某不知名小店 xyz",
                classificationMethod: .auto, fallbackCategoryId: try leaf("其他·其他").id
            )
        case "auto_miss_without_fallback":
            return try TransactionService.createTransaction(
                dao: dao, catalog: catalog, rules: builtinRules, userRules: [],
                amountCents: 1000, txType: .expense, txDate: day, remark: "某不知名小店 xyz",
                classificationMethod: .auto
            )
        case "income_auto_with_fallback":
            return try TransactionService.createTransaction(
                dao: dao, catalog: catalog, rules: builtinRules, userRules: [],
                amountCents: 100000, txType: .income, txDate: day, remark: "收到工资",
                classificationMethod: .auto, fallbackCategoryId: try leaf("其他收入·其他").id
            )
        case "amount_zero":
            return try TransactionService.createTransaction(
                dao: dao, catalog: catalog, rules: builtinRules, userRules: [],
                amountCents: 0, txType: .expense, txDate: day, remark: "x",
                categoryId: try leaf("餐饮·三餐").id
            )
        case "category_non_leaf":
            return try TransactionService.createTransaction(
                dao: dao, catalog: catalog, rules: builtinRules, userRules: [],
                amountCents: 100, txType: .expense, txDate: day, remark: "x",
                categoryId: try top("餐饮").id
            )
        case "category_kind_mismatch":
            return try TransactionService.createTransaction(
                dao: dao, catalog: catalog, rules: builtinRules, userRules: [],
                amountCents: 100, txType: .expense, txDate: day, remark: "x",
                categoryId: try leaf("工资薪酬·工资").id
            )
        case "source_override":
            return try TransactionService.createTransaction(
                dao: dao, catalog: catalog, rules: builtinRules, userRules: [],
                amountCents: 100, txType: .expense, txDate: day, remark: "x",
                categoryId: try leaf("餐饮·三餐").id, sourceOverride: .builtinRule
            )
        default:
            throw ScenarioError.unknownScenario(id)
        }
    }

    private func leaf(_ path: String) throws -> CategoryNode {
        guard let node = catalog.leafByPath(path) else { throw ScenarioError.missingCategory(path) }
        return node
    }

    private func top(_ name: String) throws -> CategoryNode {
        guard let node = catalog.topByName(name) else { throw ScenarioError.missingCategory(name) }
        return node
    }
}

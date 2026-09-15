// 个人余额（iOS-2B）：规则行为测试，逐条对齐 Android `BalanceServiceTest`
// （Web 无此功能，故无跨端金标；口径以 Android 已交付实现 + IOS-TASKBOOK 为准）。
//
// 覆盖：未设置不联动 / 手动设置与修正 / 收入增·支出减 / 删除撤销 / 编辑按差额 /
// 零与负余额 / 解析口径 / 重启保持 / 写操作原子性（事务回滚）。
import XCTest
@testable import BookkeeperCore

final class BalanceServiceTests: XCTestCase {

    private var store: LedgerStore!
    private var dao: LedgerDao!
    private var catalog: CategoryCatalog!
    private var rules: [BuiltinRule]!

    private let day = LocalDate(year: 2026, month: 9, day: 12)

    override func setUpWithError() throws {
        store = try LedgerStore(path: ":memory:")
        dao = LedgerDao(store: store)
        catalog = try dao.catalog()
        rules = try BuiltinRuleRepository.load()
    }

    override func tearDownWithError() throws {
        store?.close()
    }

    // MARK: - 1) 首次状态：未设置、不自动联动

    func testFirstUseHasNoBalanceAndNoAutoLink() throws {
        XCTAssertNil(try BalanceService.currentCents(dao: dao), "首次必须是'未设置'而不是 0")
        XCTAssertFalse(try BalanceService.isConfigured(dao: dao))

        try createTx(amount: 1500, type: .expense)
        XCTAssertNil(try BalanceService.currentCents(dao: dao), "未设置余额时记账不得自动联动（不猜基数）")
    }

    func testManualSetIsStoredAndVisible() throws {
        try BalanceService.setManual(dao: dao, amountCents: 100000)
        XCTAssertEqual(try BalanceService.currentCents(dao: dao), 100000)
        XCTAssertTrue(try BalanceService.isConfigured(dao: dao))
    }

    // MARK: - 2)3) 新增支出 / 收入

    func testExpenseDecreasesAndIncomeIncreasesBalance() throws {
        try BalanceService.setManual(dao: dao, amountCents: 100000)
        try createTx(amount: 1500, type: .expense)
        XCTAssertEqual(try BalanceService.currentCents(dao: dao), 98500)
        try createTx(amount: 5000, type: .income)
        XCTAssertEqual(try BalanceService.currentCents(dao: dao), 103500)
    }

    // MARK: - 4) 删除撤销影响

    func testDeletingTransactionsReversesTheirEffect() throws {
        try BalanceService.setManual(dao: dao, amountCents: 100000)
        let expenseId = try createTx(amount: 1500, type: .expense)
        let incomeId = try createTx(amount: 5000, type: .income)
        XCTAssertEqual(try BalanceService.currentCents(dao: dao), 103500)

        XCTAssertTrue(try TransactionService.deleteTransaction(dao: dao, id: expenseId))
        XCTAssertEqual(try BalanceService.currentCents(dao: dao), 105000, "删除支出应加回")
        XCTAssertTrue(try TransactionService.deleteTransaction(dao: dao, id: incomeId))
        XCTAssertEqual(try BalanceService.currentCents(dao: dao), 100000, "删除收入应减回")

        XCTAssertFalse(try TransactionService.deleteTransaction(dao: dao, id: "不存在"))
        XCTAssertEqual(try BalanceService.currentCents(dao: dao), 100000, "删除不存在的交易不得改动余额")
    }

    // MARK: - 5)6) 编辑金额 / 类型口径

    func testEditingAmountAppliesOnlyTheDelta() throws {
        try BalanceService.setManual(dao: dao, amountCents: 100000)
        let id = try createTx(amount: 1500, type: .expense)
        XCTAssertEqual(try BalanceService.currentCents(dao: dao), 98500)

        try editAmount(id: id, amount: 2000)
        XCTAssertEqual(try BalanceService.currentCents(dao: dao), 98000, "多花 500 → 再减 500")
        try editAmount(id: id, amount: 500)
        XCTAssertEqual(try BalanceService.currentCents(dao: dao), 99500, "少花 1500 → 加回 1500")
    }

    func testTypeChangeDeltaIsComputedCorrectlyAndEditKeepsType() throws {
        XCTAssertEqual(
            BalanceService.deltaForEdit(oldType: .expense, oldAmountCents: 1500, newType: .income, newAmountCents: 1500),
            3000
        )
        XCTAssertEqual(
            BalanceService.deltaForEdit(oldType: .income, oldAmountCents: 5000, newType: .expense, newAmountCents: 5000),
            -10000
        )

        try BalanceService.setManual(dao: dao, amountCents: 100000)
        let id = try createTx(amount: 1500, type: .expense)
        try editAmount(id: id, amount: 2000)
        XCTAssertEqual(try dao.transaction(id)?.txType, .expense, "既有编辑口径不允许改收支类型")
    }

    // MARK: - 7)8) 手动修正后继续

    func testManualCorrectionThenContinuesFromNewValue() throws {
        try BalanceService.setManual(dao: dao, amountCents: 50000)
        try createTx(amount: 1000, type: .expense)
        XCTAssertEqual(try BalanceService.currentCents(dao: dao), 49000)

        try BalanceService.setManual(dao: dao, amountCents: 0)
        XCTAssertEqual(try BalanceService.currentCents(dao: dao), 0)
        try createTx(amount: 2500, type: .income)
        XCTAssertEqual(try BalanceService.currentCents(dao: dao), 2500)
        try createTx(amount: 500, type: .expense)
        XCTAssertEqual(try BalanceService.currentCents(dao: dao), 2000)
    }

    func testZeroAndNegativeBalancesAreSupported() throws {
        try BalanceService.setManual(dao: dao, amountCents: 0)
        XCTAssertEqual(try BalanceService.currentCents(dao: dao), 0)
        try BalanceService.setManual(dao: dao, amountCents: -12345)
        XCTAssertEqual(try BalanceService.currentCents(dao: dao), -12345)
        try createTx(amount: 1000, type: .expense)
        XCTAssertEqual(try BalanceService.currentCents(dao: dao), -13345)
    }

    // MARK: - 解析口径（复用冻结金额规则，额外允许负号与 0）

    func testParseInputUsesFrozenAmountRulesAndAllowsSignAndZero() throws {
        XCTAssertEqual(BalanceService.parseInput("12.34"), 1234)
        XCTAssertEqual(BalanceService.parseInput(" 12.34 "), 1234)
        XCTAssertEqual(BalanceService.parseInput("-50"), -5000)
        XCTAssertEqual(BalanceService.parseInput("0"), 0)
        XCTAssertEqual(BalanceService.parseInput("0.00"), 0)
        XCTAssertEqual(BalanceService.parseInput("１０００"), 100000, "全角数字按既有口径归一")
        XCTAssertNil(BalanceService.parseInput("1.234"), "三位小数必须拒绝（不静默四舍五入）")
        XCTAssertNil(BalanceService.parseInput("abc"))
        XCTAssertNil(BalanceService.parseInput(""))
        XCTAssertNil(BalanceService.parseInput("-"))
    }

    // MARK: - 9) 重启保持（真实文件库：关闭后重开）

    func testBalanceSurvivesRestart() throws {
        let directory = FileManager.default.temporaryDirectory
            .appendingPathComponent("bk-balance-\(UUID().uuidString)")
        try FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)
        defer { try? FileManager.default.removeItem(at: directory) }
        let path = directory.appendingPathComponent("bookkeeper.db").path

        let first = try LedgerStore(path: path)
        let firstDao = LedgerDao(store: first)
        let firstCatalog = try firstDao.catalog()
        try BalanceService.setManual(dao: firstDao, amountCents: 123456)
        try createTx(amount: 2000, type: .expense, dao: firstDao, catalog: firstCatalog)
        first.close()

        let second = try LedgerStore(path: path)
        defer { second.close() }
        let secondDao = LedgerDao(store: second)
        XCTAssertEqual(try BalanceService.currentCents(dao: secondDao), 121456, "重开数据库后余额必须保持")
    }

    // MARK: - 清空余额（回到未设置，而不是 0）

    func testClearBalanceReturnsToUnsetStateInsteadOfZero() throws {
        try BalanceService.setManual(dao: dao, amountCents: 5000)
        try createTx(amount: 1000, type: .expense)
        XCTAssertEqual(try BalanceService.currentCents(dao: dao), 4000)

        XCTAssertTrue(try dao.clearBalance(), "清空应删除余额行")
        XCTAssertNil(try BalanceService.currentCents(dao: dao), "清空后必须是'未设置'而不是 0")
        XCTAssertFalse(try BalanceService.isConfigured(dao: dao))

        // 未设置状态下继续记账：不得自动创建余额行（不拿 0 当基数）
        try createTx(amount: 2000, type: .expense)
        XCTAssertNil(try BalanceService.currentCents(dao: dao))
        XCTAssertFalse(try dao.clearBalance(), "没有余额行时清空返回 false（幂等）")
    }

    func testEditAndDeleteNeverMaterializeBalanceWhenUnset() throws {
        let id = try createTx(amount: 1500, type: .expense)
        XCTAssertNil(try BalanceService.currentCents(dao: dao))

        try editAmount(id: id, amount: 2500)
        XCTAssertNil(try BalanceService.currentCents(dao: dao), "未设置时编辑不得凭空造出余额")

        XCTAssertTrue(try TransactionService.deleteTransaction(dao: dao, id: id))
        XCTAssertNil(try BalanceService.currentCents(dao: dao), "未设置时删除不得凭空造出余额")
        XCTAssertFalse(try BalanceService.isConfigured(dao: dao))
    }

    // MARK: - 失败路径不得改动余额

    func testFailedCreateDoesNotChangeBalance() throws {
        try BalanceService.setManual(dao: dao, amountCents: 100000)
        let before = try dao.existingTransactions().count

        // 金额非法
        XCTAssertThrowsError(
            try TransactionService.createTransaction(
                dao: dao, catalog: catalog, rules: rules, userRules: [],
                amountCents: 0, txType: .expense, txDate: day, remark: "x",
                categoryId: try XCTUnwrap(catalog.leafByName(top: "餐饮", leaf: "外卖")).id
            )
        )
        // auto 未命中且无兜底
        XCTAssertThrowsError(
            try TransactionService.createTransaction(
                dao: dao, catalog: catalog, rules: rules, userRules: [],
                amountCents: 1000, txType: .expense, txDate: day,
                remark: "某不知名小店 xyz", classificationMethod: .auto
            )
        )
        // 类目 kind 不一致
        XCTAssertThrowsError(
            try TransactionService.createTransaction(
                dao: dao, catalog: catalog, rules: rules, userRules: [],
                amountCents: 1000, txType: .expense, txDate: day, remark: "x",
                categoryId: try XCTUnwrap(catalog.leafByName(top: "工资薪酬", leaf: "工资")).id
            )
        )

        XCTAssertEqual(try BalanceService.currentCents(dao: dao), 100000, "失败的记账不得改动余额")
        XCTAssertEqual(try dao.existingTransactions().count, before, "失败的记账不得写入交易")
    }

    // MARK: - 交易 + UserRule + 余额在同一事务内联动（学习路径）

    func testLearningEditAdjustsBalanceAndWritesUserRuleInSameTransaction() throws {
        try BalanceService.setManual(dao: dao, amountCents: 100000)
        let id = try TransactionService.createTransaction(
            dao: dao, catalog: catalog, rules: rules, userRules: [],
            amountCents: 3000, txType: .expense, txDate: day, remark: "美团外卖",
            classificationMethod: .auto
        )
        XCTAssertEqual(try dao.transaction(id)?.classificationSource, .builtinRule)
        XCTAssertEqual(try BalanceService.currentCents(dao: dao), 97000)

        // 改选不同类目 → 学习（写 UserRule）+ 来源记 manual + 按差额联动余额
        let target = try XCTUnwrap(catalog.leafByName(top: "餐饮", leaf: "三餐"))
        let outcome = try TransactionService.updateTransaction(
            dao: dao, catalog: catalog, rules: rules, userRules: [], id: id,
            amountCents: 5000, txDate: day, remark: "美团外卖", categoryId: target.id
        )

        XCTAssertEqual(try dao.transaction(id)?.categoryId, target.id)
        XCTAssertEqual(try dao.transaction(id)?.classificationSource, .manual)
        XCTAssertEqual(outcome.learnedToken, "美团")
        let learned = try dao.userRules()
        XCTAssertEqual(learned.count, 1)
        XCTAssertEqual(learned.first?.merchantToken, "美团")
        XCTAssertEqual(learned.first?.categoryId, target.id)
        XCTAssertEqual(try BalanceService.currentCents(dao: dao), 95000, "差额 -2000 应只扣一次")
    }

    // MARK: - 全生命周期不变量：清空交易后余额回到手动设定值

    func testBalanceReconcilesBackToManualValueAfterFullLifecycle() throws {
        try BalanceService.setManual(dao: dao, amountCents: 100000)
        let expenseId = try createTx(amount: 1500, type: .expense)
        let incomeId = try createTx(amount: 5000, type: .income)
        try editAmount(id: expenseId, amount: 2000)
        XCTAssertEqual(try BalanceService.currentCents(dao: dao), 103000)

        XCTAssertTrue(try TransactionService.deleteTransaction(dao: dao, id: incomeId))
        XCTAssertEqual(try BalanceService.currentCents(dao: dao), 98000)
        XCTAssertTrue(try TransactionService.deleteTransaction(dao: dao, id: expenseId))
        XCTAssertEqual(try BalanceService.currentCents(dao: dao), 100000, "删除全部交易后应回到手动设定值")
        XCTAssertEqual(try dao.existingTransactions().count, 0)
    }

    // MARK: - 写操作原子性（同一事务）

    func testFailedWriteRollsBackAtomically() throws {
        try BalanceService.setManual(dao: dao, amountCents: 100000)
        let before = try dao.existingTransactions().count

        // ① 事务内插入后抛错 → 必须整体回滚（交易与余额都不留痕）。
        XCTAssertThrowsError(
            try dao.inTransaction { () throws -> Void in
                _ = try self.dao.insertTransaction(
                    txType: .expense,
                    amountCents: 999,
                    categoryId: self.catalog.leafByName(top: "餐饮", leaf: "三餐")!.id,
                    txDate: self.day,
                    remark: "回滚测试"
                )
                try BalanceService.applyDelta(dao: self.dao, deltaCents: -999)
                throw BalanceServiceTestError.intentional
            }
        ) { XCTAssertEqual($0 as? BalanceServiceTestError, BalanceServiceTestError.intentional) }
        XCTAssertEqual(try dao.existingTransactions().count, before, "回滚后不得留下交易行")
        XCTAssertEqual(try BalanceService.currentCents(dao: dao), 100000, "回滚后余额必须保持不变")

        // ② 编辑失败（类目 kind 不一致）→ 交易与余额都不变。
        let id = try createTx(amount: 1500, type: .expense)
        XCTAssertEqual(try BalanceService.currentCents(dao: dao), 98500)
        let incomeLeaf = try XCTUnwrap(catalog.leafByName(top: "工资薪酬", leaf: "工资"))
        XCTAssertThrowsError(
            try editAmount(id: id, amount: 2000, categoryId: incomeLeaf.id)
        ) { XCTAssertEqual($0 as? LedgerValidationError, .kindMismatch) }
        XCTAssertEqual(try dao.transaction(id)?.amountCents, 1500, "失败的编辑不得改动交易")
        XCTAssertEqual(try BalanceService.currentCents(dao: dao), 98500, "失败的编辑不得改动余额")
    }

    // MARK: - 辅助（与 Android 测试的构造保持一致）

    private enum BalanceServiceTestError: Error, Equatable {
        case intentional
    }

    @discardableResult
    private func createTx(
        amount: Cents,
        type: TxType,
        dao targetDao: LedgerDao? = nil,
        catalog targetCatalog: CategoryCatalog? = nil
    ) throws -> String {
        let useDao = targetDao ?? dao!
        let useCatalog = targetCatalog ?? catalog!
        let node = type == .income
            ? useCatalog.leafByName(top: "工资薪酬", leaf: "工资")
            : useCatalog.leafByName(top: "餐饮", leaf: "外卖")
        return try TransactionService.createTransaction(
            dao: useDao,
            catalog: useCatalog,
            rules: rules,
            userRules: [],
            amountCents: amount,
            txType: type,
            txDate: day,
            remark: nil,
            categoryId: try XCTUnwrap(node).id
        )
    }

    @discardableResult
    private func editAmount(id: String, amount: Cents, categoryId: String? = nil) throws -> UpdateOutcome {
        let current = try XCTUnwrap(try dao.transaction(id))
        return try TransactionService.updateTransaction(
            dao: dao,
            catalog: catalog,
            rules: rules,
            userRules: [],
            id: id,
            amountCents: amount,
            txDate: day,
            remark: current.remark,
            categoryId: categoryId ?? current.categoryId
        )
    }
}

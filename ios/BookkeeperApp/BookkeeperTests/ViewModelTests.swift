// UI 层（ViewModel）测试：只验证"把 Core 能力接对、状态与反馈正确"，不重复 Core 的业务口径。
// 运行在 iOS 模拟器（`xcodebuild test`），使用内存库（真实 schema/外键/seed，且不落磁盘）。
import XCTest
import BookkeeperCore
@testable import Bookkeeper

final class ViewModelTests: XCTestCase {

    // MARK: - 「记」新增

    @MainActor
    func testEntryManualSaveCreatesTransaction() throws {
        let environment = try AppEnvironment.inMemory()
        defer { environment.close() }
        let model = EntryViewModel(environment: environment)

        model.amountText = "12.34"
        model.txType = .expense
        model.selectedLeafId = try XCTUnwrap(environment.catalog.leafByName(top: "餐饮", leaf: "三餐")).id
        model.remark = "午饭"
        model.payMethod = .wechat

        XCTAssertTrue(model.save())
        XCTAssertEqual(model.state, .success("已记一笔"))

        let rows = try environment.dao.existingTransactions()
        XCTAssertEqual(rows.count, 1)
        XCTAssertEqual(rows.first?.amountCents, 1234)
        XCTAssertEqual(rows.first?.remark, "午饭")

        let record = try XCTUnwrap(try environment.dao.listTransactions().items.first)
        XCTAssertEqual(environment.catalog.pathOf(record.categoryId), "餐饮·三餐")
        XCTAssertEqual(record.classificationSource, .manual)
        XCTAssertEqual(record.payMethod, .wechat)
        XCTAssertTrue(model.amountText.isEmpty, "保存成功后表单应被重置")
    }

    @MainActor
    func testEntryRejectsInvalidAmountWithoutWriting() throws {
        let environment = try AppEnvironment.inMemory()
        defer { environment.close() }
        let model = EntryViewModel(environment: environment)

        model.amountText = "1.234"
        model.selectedLeafId = try XCTUnwrap(environment.catalog.leafByName(top: "餐饮", leaf: "三餐")).id
        XCTAssertFalse(model.save())
        XCTAssertTrue(model.state.isFailure)
        XCTAssertEqual(try environment.dao.existingTransactions().count, 0)
    }

    @MainActor
    func testEntryAutoClassificationUsesRulesAndFallback() throws {
        let environment = try AppEnvironment.inMemory()
        defer { environment.close() }
        let model = EntryViewModel(environment: environment)

        // auto 命中内置规则
        model.amountText = "30"
        model.remark = "美团外卖"
        model.classificationMethod = .auto
        XCTAssertTrue(model.save())
        // 注意：列表排序是 `tx_date DESC, id DESC`，同日期的记录按（随机）id 序 → 不能假设"第一条是刚写入的"，
        // 这里按备注定位这一笔（与 Web/Android 的排序口径一致，产品不为此改变）。
        let hit = try XCTUnwrap(
            try environment.dao.listTransactions().items.first { $0.remark == "美团外卖" }
        )
        XCTAssertEqual(environment.catalog.pathOf(hit.categoryId), "餐饮·外卖")
        XCTAssertEqual(hit.classificationSource, .builtinRule)

        // auto 未命中 + 兜底：归「其他·其他」，来源 manual
        model.amountText = "10"
        model.remark = "某不知名小店 xyz"
        model.classificationMethod = .auto
        model.useFallbackOnMiss = true
        XCTAssertTrue(model.save())
        let fallback = try XCTUnwrap(
            try environment.dao.listTransactions().items.first { $0.remark == "某不知名小店 xyz" }
        )
        XCTAssertEqual(environment.catalog.pathOf(fallback.categoryId), "其他·其他")
        XCTAssertEqual(fallback.classificationSource, .manual)

        // auto 未命中 + 不兜底：拒绝且不写入
        model.amountText = "10"
        model.remark = "另一个不知名小店 abc"
        model.classificationMethod = .auto
        model.useFallbackOnMiss = false
        let before = try environment.dao.existingTransactions().count
        XCTAssertFalse(model.save())
        XCTAssertEqual(model.state, .failure("自动分类未命中，请补选类目或确认归'其他'"))
        XCTAssertEqual(try environment.dao.existingTransactions().count, before)
    }

    @MainActor
    func testEntryLeafListFollowsTxType() throws {
        let environment = try AppEnvironment.inMemory()
        defer { environment.close() }
        let model = EntryViewModel(environment: environment)

        model.txType = .expense
        XCTAssertTrue(model.selectableLeaves.allSatisfy { $0.kind == .expense })
        XCTAssertTrue(model.selectableLeaves.contains { model.path(of: $0.id) == "餐饮·三餐" })

        model.txType = .income
        XCTAssertTrue(model.selectableLeaves.allSatisfy { $0.kind == .income })
        XCTAssertTrue(model.selectableLeaves.contains { model.path(of: $0.id) == "工资薪酬·工资" })
    }

    /// P1-1 回归：App 层自动分类必须带上**已学习**的 UserRule（user_rule > builtin_rule）。
    /// 先由"用户手动改类目"触发学习，再记同商户的新交易并选 auto，必须命中 user_rule。
    @MainActor
    func testUserRuleLearnedFromCorrectionIsUsedByAutoEntry() throws {
        let environment = try AppEnvironment.inMemory()
        defer { environment.close() }

        // 1) 自动分类记一笔：命中内置规则 美团外卖 → 餐饮·外卖
        let entry = EntryViewModel(environment: environment)
        entry.amountText = "30"
        entry.remark = "美团外卖"
        entry.classificationMethod = .auto
        XCTAssertTrue(entry.save())
        let first = try XCTUnwrap(
            try environment.dao.listTransactions().items.first { $0.remark == "美团外卖" }
        )
        XCTAssertEqual(environment.catalog.pathOf(first.categoryId), "餐饮·外卖")
        XCTAssertEqual(first.classificationSource, .builtinRule)

        // 2) 用户手动改类目 → 触发纠错学习（UserRule：美团 → 餐饮·三餐）
        let detail = TransactionDetailViewModel(environment: environment, id: first.id)
        detail.load()
        detail.selectedLeafId = try XCTUnwrap(environment.catalog.leafByName(top: "餐饮", leaf: "三餐")).id
        XCTAssertTrue(detail.save())
        let learned = try environment.dao.userRules()
        XCTAssertEqual(learned.count, 1, "改类目应学习一条 UserRule")
        XCTAssertEqual(learned.first?.merchantToken, "美团")

        // 3) 同商户再来一笔 + auto → 必须命中 user_rule（若 App 层漏传 UserRule 会退回 builtin_rule）
        entry.amountText = "50"
        entry.remark = "美团外卖 晚餐"
        entry.classificationMethod = .auto
        XCTAssertTrue(entry.save())
        let second = try XCTUnwrap(
            try environment.dao.listTransactions().items.first { $0.remark == "美团外卖 晚餐" }
        )
        XCTAssertEqual(second.classificationSource, .userRule, "自动分类必须使用已学习的 UserRule")
        XCTAssertEqual(environment.catalog.pathOf(second.categoryId), "餐饮·三餐", "应得到学习后的类目")
    }

    /// P2-1：流水筛选接入日期区间与类目（只透出 Core 既有能力；排序/分页/收支语义不变）。
    @MainActor
    func testLedgerListDateRangeAndCategoryFilters() throws {
        let environment = try AppEnvironment.inMemory()
        defer { environment.close() }
        let mealLeaf = try XCTUnwrap(environment.catalog.leafByName(top: "餐饮", leaf: "三餐")).id
        let deliveryLeaf = try XCTUnwrap(environment.catalog.leafByName(top: "餐饮", leaf: "外卖")).id
        let salaryLeaf = try XCTUnwrap(environment.catalog.leafByName(top: "工资薪酬", leaf: "工资")).id

        func add(_ amount: Cents, _ type: TxType, _ day: Int, _ leaf: String, _ remark: String) throws {
            _ = try TransactionService.createTransaction(
                dao: environment.dao, catalog: environment.catalog, rules: environment.rules, userRules: [],
                amountCents: amount, txType: type,
                txDate: LocalDate(year: 2026, month: 3, day: day), remark: remark, categoryId: leaf
            )
        }
        try add(100, .expense, 1, mealLeaf, "三餐A")
        try add(200, .expense, 2, deliveryLeaf, "外卖B")
        try add(300, .expense, 3, mealLeaf, "三餐C")
        try add(50000, .income, 4, salaryLeaf, "工资")

        let model = LedgerListViewModel(environment: environment)
        model.load()
        XCTAssertEqual(model.total, 4)

        // 日期闭区间（3/2–3/3）
        model.filterStart = DateMapper.date(from: LocalDate(year: 2026, month: 3, day: 2))
        model.filterEnd = DateMapper.date(from: LocalDate(year: 2026, month: 3, day: 3))
        model.applyFilters()
        XCTAssertEqual(model.total, 2)
        XCTAssertEqual(model.items.map { $0.remark ?? "" }, ["三餐C", "外卖B"], "仍是 tx_date DESC 排序")

        // 类目筛选（餐饮·三餐）
        model.filterStart = nil
        model.filterEnd = nil
        model.filterCategoryId = mealLeaf
        model.applyFilters()
        XCTAssertEqual(model.total, 2)
        XCTAssertEqual(Set(model.items.map { $0.remark ?? "" }), ["三餐A", "三餐C"])

        // 与收支筛选叠加 → 无命中
        model.filterTxType = .income
        model.applyFilters()
        XCTAssertEqual(model.total, 0)

        // 清除全部筛选
        model.clearFilters()
        XCTAssertEqual(model.total, 4)
    }

    // MARK: - 「流水」列表 / 分页 / 删除

    @MainActor
    func testLedgerListPagingAndEmptyState() throws {
        let environment = try AppEnvironment.inMemory()
        defer { environment.close() }
        let listModel = LedgerListViewModel(environment: environment, pageSize: 20)

        listModel.load()
        XCTAssertEqual(listModel.state, .empty)
        XCTAssertEqual(listModel.total, 0)
        XCTAssertEqual(listModel.pages, 1)

        // 25 笔（3 月 1..25 日，支出 100 分）
        let leaf = try XCTUnwrap(environment.catalog.leafByName(top: "餐饮", leaf: "三餐")).id
        for day in 1...25 {
            _ = try TransactionService.createTransaction(
                dao: environment.dao, catalog: environment.catalog, rules: environment.rules, userRules: [],
                amountCents: 100, txType: .expense,
                txDate: LocalDate(year: 2026, month: 3, day: day),
                remark: "第\(day)天", categoryId: leaf
            )
        }

        listModel.load()
        XCTAssertEqual(listModel.state, .loaded)
        XCTAssertEqual(listModel.total, 25)
        XCTAssertEqual(listModel.pages, 2)
        XCTAssertEqual(listModel.items.count, 20)
        XCTAssertTrue(listModel.hasNext())

        listModel.goToNextPage()
        XCTAssertEqual(listModel.page, 2)
        XCTAssertEqual(listModel.items.count, 5)
        XCTAssertFalse(listModel.hasNext())
        XCTAssertTrue(listModel.hasPrevious())
    }

    @MainActor
    func testLedgerListFilterAndDelete() throws {
        let environment = try AppEnvironment.inMemory()
        defer { environment.close() }
        let expenseLeaf = try XCTUnwrap(environment.catalog.leafByName(top: "餐饮", leaf: "三餐")).id
        let incomeLeaf = try XCTUnwrap(environment.catalog.leafByName(top: "工资薪酬", leaf: "工资")).id

        _ = try TransactionService.createTransaction(
            dao: environment.dao, catalog: environment.catalog, rules: environment.rules, userRules: [],
            amountCents: 300, txType: .expense, txDate: LocalDate(year: 2026, month: 3, day: 1),
            remark: "三餐A", categoryId: expenseLeaf
        )
        _ = try TransactionService.createTransaction(
            dao: environment.dao, catalog: environment.catalog, rules: environment.rules, userRules: [],
            amountCents: 50000, txType: .income, txDate: LocalDate(year: 2026, month: 3, day: 3),
            remark: "工资", categoryId: incomeLeaf
        )

        let model = LedgerListViewModel(environment: environment)
        model.filterTxType = .income
        model.applyFilters()
        XCTAssertEqual(model.total, 1)
        XCTAssertEqual(model.items.first?.remark, "工资")

        model.clearFilters()
        XCTAssertEqual(model.total, 2)

        let id = try XCTUnwrap(model.items.first).id
        XCTAssertTrue(model.delete(id: id))
        XCTAssertEqual(model.total, 1)
    }

    // MARK: - 首页：余额 + 本月收支

    @MainActor
    func testHomeShowsUnsetBalanceAndMonthTotals() throws {
        let environment = try AppEnvironment.inMemory()
        defer { environment.close() }
        let model = HomeViewModel(environment: environment)
        let today = LocalDate(year: 2026, month: 3, day: 15)

        model.load(today: today)
        XCTAssertFalse(model.isBalanceConfigured)
        XCTAssertEqual(model.balanceDisplay, "未设置")
        XCTAssertEqual(model.state, .empty)

        let expenseLeaf = try XCTUnwrap(environment.catalog.leafByName(top: "餐饮", leaf: "三餐")).id
        let incomeLeaf = try XCTUnwrap(environment.catalog.leafByName(top: "工资薪酬", leaf: "工资")).id
        _ = try TransactionService.createTransaction(
            dao: environment.dao, catalog: environment.catalog, rules: environment.rules, userRules: [],
            amountCents: 1500, txType: .expense, txDate: today, remark: "午饭", categoryId: expenseLeaf
        )
        _ = try TransactionService.createTransaction(
            dao: environment.dao, catalog: environment.catalog, rules: environment.rules, userRules: [],
            amountCents: 5000, txType: .income, txDate: today, remark: "奖金", categoryId: incomeLeaf
        )
        // 上月的一笔不应计入本月
        _ = try TransactionService.createTransaction(
            dao: environment.dao, catalog: environment.catalog, rules: environment.rules, userRules: [],
            amountCents: 9999, txType: .expense,
            txDate: LocalDate(year: 2026, month: 2, day: 28), remark: "上月", categoryId: expenseLeaf
        )

        model.load(today: today)
        XCTAssertEqual(model.state, .loaded)
        XCTAssertEqual(model.monthExpenseCents, 1500)
        XCTAssertEqual(model.monthIncomeCents, 5000)
        XCTAssertEqual(model.monthExpenseDisplay, "¥15.00")
        XCTAssertEqual(model.monthIncomeDisplay, "¥50.00")
        XCTAssertEqual(model.recentItems.count, 2)
    }

    @MainActor
    func testHomeBalanceSetAdjustAndClear() throws {
        let environment = try AppEnvironment.inMemory()
        defer { environment.close() }
        let model = HomeViewModel(environment: environment)
        let today = LocalDate(year: 2026, month: 3, day: 15)

        XCTAssertFalse(model.setBalance(text: "1.234"), "三位小数必须拒绝")
        XCTAssertTrue(model.state.isFailure)
        XCTAssertNil(try BalanceService.currentCents(dao: environment.dao))

        XCTAssertTrue(model.setBalance(text: "-50"))
        XCTAssertEqual(try BalanceService.currentCents(dao: environment.dao), -5000)
        XCTAssertEqual(model.balanceDisplay, "¥-50.00")

        // 余额联动：支出 15.00 → -65.00
        let expenseLeaf = try XCTUnwrap(environment.catalog.leafByName(top: "餐饮", leaf: "三餐")).id
        _ = try TransactionService.createTransaction(
            dao: environment.dao, catalog: environment.catalog, rules: environment.rules, userRules: [],
            amountCents: 1500, txType: .expense, txDate: today, remark: "午饭", categoryId: expenseLeaf
        )
        model.load(today: today)
        XCTAssertEqual(model.balanceCents, -6500)

        model.clearBalance()
        XCTAssertNil(try BalanceService.currentCents(dao: environment.dao))
        XCTAssertEqual(model.balanceDisplay, "未设置")
    }

    // MARK: - 详情：编辑 / 删除（含余额联动）

    @MainActor
    func testDetailEditAmountKeepsCategoryAndSource() throws {
        let environment = try AppEnvironment.inMemory()
        defer { environment.close() }
        try BalanceService.setManual(dao: environment.dao, amountCents: 100000)
        let id = try TransactionService.createTransaction(
            dao: environment.dao, catalog: environment.catalog, rules: environment.rules, userRules: [],
            amountCents: 3000, txType: .expense, txDate: LocalDate(year: 2026, month: 3, day: 1),
            remark: "美团外卖", classificationMethod: .auto
        )
        XCTAssertEqual(try BalanceService.currentCents(dao: environment.dao), 97000)

        let model = TransactionDetailViewModel(environment: environment, id: id)
        model.load()
        XCTAssertEqual(model.categoryPath, "餐饮·外卖")
        XCTAssertEqual(model.sourceDisplay, "builtin_rule")
        XCTAssertEqual(model.amountText, "30.00")

        model.amountText = "35"
        XCTAssertTrue(model.save())
        let record = try XCTUnwrap(try environment.dao.transaction(id))
        XCTAssertEqual(record.amountCents, 3500)
        XCTAssertEqual(environment.catalog.pathOf(record.categoryId), "餐饮·外卖", "仅改金额不得重分类")
        XCTAssertEqual(record.classificationSource, .builtinRule)
        XCTAssertEqual(try BalanceService.currentCents(dao: environment.dao), 96500, "按差额只扣一次")
    }

    @MainActor
    func testDetailCategoryChangeBecomesManualAndLearns() throws {
        let environment = try AppEnvironment.inMemory()
        defer { environment.close() }
        let id = try TransactionService.createTransaction(
            dao: environment.dao, catalog: environment.catalog, rules: environment.rules, userRules: [],
            amountCents: 3000, txType: .expense, txDate: LocalDate(year: 2026, month: 3, day: 1),
            remark: "美团外卖", classificationMethod: .auto
        )
        let target = try XCTUnwrap(environment.catalog.leafByName(top: "餐饮", leaf: "三餐"))

        let model = TransactionDetailViewModel(environment: environment, id: id)
        model.load()
        model.selectedLeafId = target.id
        XCTAssertTrue(model.save())

        let record = try XCTUnwrap(try environment.dao.transaction(id))
        XCTAssertEqual(record.categoryId, target.id)
        XCTAssertEqual(record.classificationSource, .manual)
        let learned = try environment.dao.userRules()
        XCTAssertEqual(learned.count, 1, "原来源为规则命中且能识别商户 → 学习一条 UserRule")
        XCTAssertEqual(learned.first?.merchantToken, "美团")
    }

    @MainActor
    func testDetailDeleteReversesBalance() throws {
        let environment = try AppEnvironment.inMemory()
        defer { environment.close() }
        try BalanceService.setManual(dao: environment.dao, amountCents: 100000)
        let id = try TransactionService.createTransaction(
            dao: environment.dao, catalog: environment.catalog, rules: environment.rules, userRules: [],
            amountCents: 2000, txType: .expense, txDate: LocalDate(year: 2026, month: 3, day: 1),
            remark: "午饭",
            categoryId: try XCTUnwrap(environment.catalog.leafByName(top: "餐饮", leaf: "三餐")).id
        )
        XCTAssertEqual(try BalanceService.currentCents(dao: environment.dao), 98000)

        let model = TransactionDetailViewModel(environment: environment, id: id)
        model.load()
        XCTAssertTrue(model.delete())
        XCTAssertNil(try environment.dao.transaction(id))
        XCTAssertEqual(try BalanceService.currentCents(dao: environment.dao), 100000, "删除应撤销该笔影响")
    }
}

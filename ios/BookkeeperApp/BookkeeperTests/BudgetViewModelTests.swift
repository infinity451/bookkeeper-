// 预算 + 建议 App 层测试：VM 只透出 Core `BudgetService` 的结果（UI 零业务计算），
// 并覆盖设置/覆盖、进度数字一致性、悬空预算、建议（显式触发 / 未设预算不调用 / 通道未配置 / 防重复提交）。
import Foundation
import XCTest
import BookkeeperCore
@testable import Bookkeeper

final class BudgetViewModelTests: XCTestCase {

    private let today = LocalDate(year: 2026, month: 9, day: 5)

    private func date(_ year: Int, _ month: Int, _ day: Int) -> LocalDate {
        LocalDate(year: year, month: month, day: day)
    }

    @discardableResult
    @MainActor
    private func insertExpense(_ environment: AppEnvironment, _ path: String, _ amountCents: Cents,
                               _ txDate: LocalDate, remark: String? = nil) throws -> String {
        let leaf = try XCTUnwrap(environment.catalog.leafByPath(path), "预置类目缺失：\(path)")
        return try environment.dao.insertTransaction(txType: .expense, amountCents: amountCents,
                                                    categoryId: leaf.id, txDate: txDate, remark: remark)
    }

    /// 与 Service 直接结果逐项相等 = "UI 未自行计算"的可验证证据。
    @MainActor
    private func serviceProgress(_ environment: AppEnvironment) throws -> BudgetProgress {
        try BudgetService.budgetProgress(dao: environment.dao, catalog: environment.catalog, today: today)
    }

    private final class StubAdviceClient: BudgetAdviceClient, @unchecked Sendable {
        static let delay: TimeInterval = 0.3
        private let lock = NSLock()
        private var callCount = 0
        private let outcome: AdviceOutcome
        private let delaySeconds: TimeInterval

        var calls: Int {
            lock.lock(); defer { lock.unlock() }
            return callCount
        }

        init(_ outcome: AdviceOutcome, delaySeconds: TimeInterval = 0) {
            self.outcome = outcome
            self.delaySeconds = delaySeconds
        }

        func advise(summaryText: String) -> AdviceOutcome {
            lock.lock()
            callCount += 1
            lock.unlock()
            if delaySeconds > 0 { Thread.sleep(forTimeInterval: delaySeconds) }
            return outcome
        }
    }

    @MainActor
    private func runAdvice(_ model: BudgetViewModel) async {
        if let task = model.requestAdvice() {
            await task.value
        }
    }

    @MainActor
    func testEmptyLedgerHasNoBudgetsAndDoesNotCallAdvice() async throws {
        let environment = try AppEnvironment.inMemory()
        defer { environment.close() }
        let stub = StubAdviceClient(.ok("不应被调用"))
        let model = BudgetViewModel(environment: environment,
                                    keyStore: InMemoryAiKeyStore(key: "sk-test"),
                                    adviceClientOverride: stub, today: today)

        model.load()
        XCTAssertEqual(model.state, .empty)
        XCTAssertNil(model.progress?.total)
        XCTAssertTrue(model.progress?.categories.isEmpty == true)
        XCTAssertFalse(model.hasAnyBudget)

        await runAdvice(model)
        XCTAssertEqual(stub.calls, 0, "未设置预算不得调用 AI")
        XCTAssertEqual(model.advice?.status, "empty")
        XCTAssertEqual(model.advice?.error, "尚未设置预算，无法生成调整建议")
        XCTAssertTrue(model.state.isFailure)
    }

    @MainActor
    func testSaveTotalAndCategoryUpsertThroughService() throws {
        let environment = try AppEnvironment.inMemory()
        defer { environment.close() }
        let model = BudgetViewModel(environment: environment,
                                    keyStore: InMemoryAiKeyStore(key: "sk-test"), today: today)
        model.load()

        model.totalAmountText = "3000"
        XCTAssertTrue(model.saveTotal())
        XCTAssertEqual(model.state, .success("总预算已保存"))
        XCTAssertEqual(model.progress?.total?.budgetCents, 300000)
        XCTAssertTrue(model.totalAmountText.isEmpty, "保存成功后清空输入")

        model.totalAmountText = "2000"
        XCTAssertTrue(model.saveTotal())
        XCTAssertEqual(try environment.dao.budgets().count, 1, "total 覆盖更新不新增行")
        XCTAssertEqual(model.progress?.total?.budgetCents, 200000)

        model.selectedTopId = try XCTUnwrap(environment.catalog.topByName("餐饮")).id
        model.categoryAmountText = "500"
        XCTAssertTrue(model.saveCategory())
        XCTAssertEqual(model.state, .success("分类预算已保存"))
        XCTAssertEqual(model.progress?.categories.map { $0.categoryName }, ["餐饮"])
        XCTAssertEqual(model.progress?.categories.first?.budgetCents, 50000, "输入为元：500 元 = 50000 分")

        model.categoryAmountText = "700"
        XCTAssertTrue(model.saveCategory())
        XCTAssertEqual(try environment.dao.budgets().count, 2, "分类预算覆盖更新不新增行")
        XCTAssertEqual(model.progress?.categories.first?.budgetCents, 70000)
    }

    @MainActor
    func testInvalidAmountAndMissingSelectionSurfaceFailureWithoutWriting() throws {
        let environment = try AppEnvironment.inMemory()
        defer { environment.close() }
        let model = BudgetViewModel(environment: environment,
                                    keyStore: InMemoryAiKeyStore(key: "sk-test"), today: today)
        model.load()

        model.totalAmountText = "1.234"
        XCTAssertFalse(model.saveTotal())
        XCTAssertTrue(model.state.message?.contains("金额格式非法") == true)

        model.totalAmountText = "0"
        XCTAssertFalse(model.saveTotal(), "0 元预算必须被拒（Core 校验）")
        XCTAssertEqual(try environment.dao.budgets().count, 0)

        model.selectedTopId = nil
        model.categoryAmountText = "500"
        XCTAssertFalse(model.saveCategory())
        XCTAssertEqual(model.state.message, "请先选择一级类目")

        model.selectedTopId = try XCTUnwrap(environment.catalog.topByName("餐饮")).id
        model.categoryAmountText = "abc"
        XCTAssertFalse(model.saveCategory())
        XCTAssertTrue(model.state.message?.contains("金额格式非法") == true)
        XCTAssertEqual(try environment.dao.budgets().count, 0)
    }

    @MainActor
    func testProgressNumbersEqualServiceOutput() throws {
        let environment = try AppEnvironment.inMemory()
        defer { environment.close() }
        try insertExpense(environment, "餐饮·三餐", 300, today)
        try insertExpense(environment, "餐饮·外卖", 100, today)
        try insertExpense(environment, "交通出行·打车", 600, today)
        try environment.dao.insertTransaction(
            txType: .expense, amountCents: 9999,
            categoryId: try XCTUnwrap(environment.catalog.leafByPath("餐饮·三餐")).id,
            txDate: date(2026, 9, 20), remark: nil
        )
        _ = try BudgetService.setBudget(dao: environment.dao, catalog: environment.catalog,
                                        scopeType: .total, amountCents: 100000)
        let taxiTop = try XCTUnwrap(environment.catalog.topByName("交通出行")).id
        _ = try BudgetService.setBudget(dao: environment.dao, catalog: environment.catalog,
                                        scopeType: .category, amountCents: 500, categoryId: taxiTop)

        let model = BudgetViewModel(environment: environment,
                                    keyStore: InMemoryAiKeyStore(key: "sk-test"), today: today)
        model.load()

        XCTAssertEqual(model.progress, try serviceProgress(environment), "VM 结果必须与 Service 完全一致")
        XCTAssertEqual(model.progress?.total?.spentCents, 1000, "未来日期不计入当月窗口")
        XCTAssertEqual(model.progress?.categories.first?.spentCents, 600)
        XCTAssertEqual(model.progress?.categories.first?.over, true)
        XCTAssertEqual(model.usageText(model.progress?.categories.first?.usagePct), "120%")
        XCTAssertEqual(model.levelText("over"), "已超支")
        XCTAssertEqual(BudgetViewModel.yuanText(100000), "¥1000.00")
    }

    @MainActor
    func testDeletedCategoryBudgetShowsAsOrphan() throws {
        let environment = try AppEnvironment.inMemory()
        defer { environment.close() }
        let customTop = try environment.dao.insertCategory(name: "测试支出", parentId: nil, sortOrder: 900,
                                                          kind: .expense, isSystem: false)
        try environment.reloadCatalog()   // 服务按目录校验"现有一级支出类目"，新类目需先进目录
        _ = try BudgetService.setBudget(dao: environment.dao, catalog: environment.catalog,
                                        scopeType: .category, amountCents: 500, categoryId: customTop)
        _ = try environment.dao.deleteCategory(customTop, rules: environment.rules)
        try environment.reloadCatalog()   // 删除后再刷新目录（悬空预算只标记、不参与计算）

        let model = BudgetViewModel(environment: environment,
                                    keyStore: InMemoryAiKeyStore(key: "sk-test"), today: today)
        model.load()

        XCTAssertTrue(model.progress?.categories.isEmpty == true)
        XCTAssertEqual(model.budgets.orphans.count, 1)
        XCTAssertEqual(model.budgets.orphans.first?.amountCents, 500)
        XCTAssertTrue(model.budgets.orphans.first?.categoryDeleted == true)
        XCTAssertEqual(model.progress?.orphans.count, 1, "悬空预算不参与计算，只标记")
    }

    @MainActor
    func testAdviceRequiresConfiguredChannel() async throws {
        let environment = try AppEnvironment.inMemory()
        defer { environment.close() }
        _ = try BudgetService.setBudget(dao: environment.dao, catalog: environment.catalog,
                                        scopeType: .total, amountCents: 100000)
        // 默认模式 = 用户 Key，但 Keychain 里没有 Key → 不发起请求，给明确提示。
        let model = BudgetViewModel(environment: environment, keyStore: InMemoryAiKeyStore(), today: today)
        model.load()

        let task = model.requestAdvice()
        XCTAssertNil(task, "未配置通道时不发起请求")
        XCTAssertNil(model.advice)
        XCTAssertTrue(model.state.message?.contains("未配置 AI 通道") == true)
        XCTAssertFalse(model.isRequestingAdvice)
    }

    @MainActor
    func testAdviceRunsOffMainThreadAndGuardsDuplicateSubmit() async throws {
        let environment = try AppEnvironment.inMemory()
        defer { environment.close() }
        _ = try BudgetService.setBudget(dao: environment.dao, catalog: environment.catalog,
                                        scopeType: .total, amountCents: 100000)
        try insertExpense(environment, "餐饮·三餐", 1000, today)

        let stub = StubAdviceClient(.ok("建议：餐饮占比较高，可减少外卖。"), delaySeconds: StubAdviceClient.delay)
        let model = BudgetViewModel(environment: environment,
                                    keyStore: InMemoryAiKeyStore(key: "sk-test"),
                                    adviceClientOverride: stub, today: today)
        model.load()

        let startedAt = Date()
        let task = try XCTUnwrap(model.requestAdvice())
        XCTAssertTrue(model.isRequestingAdvice, "请求开始即进入进行中状态")
        XCTAssertLessThan(Date().timeIntervalSince(startedAt), StubAdviceClient.delay,
                          "requestAdvice 不得同步等待远端")

        var waited = 0
        while stub.calls == 0 && waited < 300 {
            try await Task.sleep(for: .milliseconds(10))
            waited += 1
        }
        XCTAssertNil(model.requestAdvice(), "进行中禁止重复提交")
        XCTAssertEqual(stub.calls, 1)

        await task.value
        XCTAssertFalse(model.isRequestingAdvice)
        XCTAssertEqual(model.advice?.status, "ok")
        XCTAssertEqual(model.advice?.advice, "建议：餐饮占比较高，可减少外卖。")
        XCTAssertTrue(model.advice?.summaryText?.hasPrefix("【当月预算摘要】2026-09") == true)
        XCTAssertEqual(stub.calls, 1, "整个过程中只发起一次请求")
    }

    @MainActor
    func testAdviceFailureSurfacesErrorAndKeepsNoAdvice() async throws {
        let environment = try AppEnvironment.inMemory()
        defer { environment.close() }
        _ = try BudgetService.setBudget(dao: environment.dao, catalog: environment.catalog,
                                        scopeType: .total, amountCents: 100000)
        let model = BudgetViewModel(environment: environment,
                                    keyStore: InMemoryAiKeyStore(key: "sk-test"),
                                    adviceClientOverride: StubAdviceClient(.failure(code: "timeout", message: "AI 响应超时")),
                                    today: today)
        model.load()

        await runAdvice(model)
        XCTAssertEqual(model.advice?.status, "error")
        XCTAssertEqual(model.advice?.errorCode, "timeout")
        XCTAssertNil(model.advice?.advice)
        XCTAssertTrue(model.state.isFailure)
        XCTAssertEqual(model.state.message, "AI 响应超时")
    }
}

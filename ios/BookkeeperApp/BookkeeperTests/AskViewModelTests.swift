// 查账 App 层测试：VM 只透出 Core `AskService` 的四态结果（UI 零计算），
// 覆盖 ok/澄清/不支持/错误、空结果、未配置通道、后台执行与防重复提交。
import Foundation
import XCTest
import BookkeeperCore
@testable import Bookkeeper

final class AskViewModelTests: XCTestCase {

    private let today = LocalDate(year: 2026, month: 9, day: 5)

    private func date(_ year: Int, _ month: Int, _ day: Int) -> LocalDate {
        LocalDate(year: year, month: month, day: day)
    }

    @discardableResult
    @MainActor
    private func insert(_ environment: AppEnvironment, _ path: String, _ amountCents: Cents,
                        _ txType: TxType, _ txDate: LocalDate, remark: String? = nil) throws -> String {
        let leaf = try XCTUnwrap(environment.catalog.leafByPath(path), "预置类目缺失：\(path)")
        return try environment.dao.insertTransaction(txType: txType, amountCents: amountCents,
                                                    categoryId: leaf.id, txDate: txDate, remark: remark)
    }

    private final class StubIntentClient: AskIntentClient, @unchecked Sendable {
        static let delay: TimeInterval = 0.3
        private let lock = NSLock()
        private var callCount = 0
        private let outcome: IntentOutcome
        private let delaySeconds: TimeInterval

        var calls: Int {
            lock.lock(); defer { lock.unlock() }
            return callCount
        }

        init(_ outcome: IntentOutcome, delaySeconds: TimeInterval = 0) {
            self.outcome = outcome
            self.delaySeconds = delaySeconds
        }

        func intent(text: String) -> IntentOutcome {
            lock.lock()
            callCount += 1
            lock.unlock()
            if delaySeconds > 0 { Thread.sleep(forTimeInterval: delaySeconds) }
            return outcome
        }
    }

    @MainActor
    private func runAsk(_ model: AskViewModel) async {
        if let task = model.ask() {
            await task.value
        }
    }

    @MainActor
    private func seededEnvironment() throws -> AppEnvironment {
        let environment = try AppEnvironment.inMemory()
        try insert(environment, "餐饮·三餐", 300, .expense, date(2026, 9, 1))
        try insert(environment, "餐饮·外卖", 100, .expense, date(2026, 9, 3))
        try insert(environment, "交通出行·打车", 600, .expense, date(2026, 9, 4))
        try insert(environment, "工资薪酬·工资", 500000, .income, date(2026, 9, 2))
        return environment
    }

    @MainActor
    func testAnswerAndNumbersComeFromService() async throws {
        let environment = try seededEnvironment()
        defer { environment.close() }
        let model = AskViewModel(environment: environment,
                                 keyStore: InMemoryAiKeyStore(key: "sk-test"),
                                 intentClientOverride: StubIntentClient(.ok(intent: .expenseTotal, timeType: .thisMonth)),
                                 today: today)
        model.text = "这个月花了多少钱"
        await runAsk(model)

        let expected = try AskService.ask(
            dao: environment.dao, catalog: environment.catalog, text: model.text, today: today,
            intentClient: StubIntentClient(.ok(intent: .expenseTotal, timeType: .thisMonth))
        )
        XCTAssertEqual(model.result, expected, "VM 结果必须与 Service 完全一致（不自行聚合）")
        XCTAssertEqual(model.state, .loaded)
        XCTAssertEqual(model.answerText, "支出合计 ¥10.00（2026-09-01 ~ 2026-09-05）")
        XCTAssertNil(model.noticeText)
        XCTAssertFalse(model.isAsking)
    }

    @MainActor
    func testCategoryAndCountAndBalanceAnswers() async throws {
        let environment = try seededEnvironment()
        defer { environment.close() }

        let categoryModel = AskViewModel(environment: environment, keyStore: InMemoryAiKeyStore(key: "sk-test"),
                                         intentClientOverride: StubIntentClient(.ok(intent: .expenseTotal, timeType: .thisMonth)),
                                         today: today)
        categoryModel.text = "这个月餐饮花了多少"
        await runAsk(categoryModel)
        XCTAssertEqual(categoryModel.result?.categoryName, "餐饮")
        XCTAssertEqual(categoryModel.result?.amountCents, 400)
        XCTAssertEqual(categoryModel.answerText, "餐饮 支出合计 ¥4.00（2026-09-01 ~ 2026-09-05）")

        let countModel = AskViewModel(environment: environment, keyStore: InMemoryAiKeyStore(key: "sk-test"),
                                      intentClientOverride: StubIntentClient(.ok(intent: .count, timeType: .thisMonth)),
                                      today: today)
        countModel.text = "这个月共记了几笔账"
        await runAsk(countModel)
        XCTAssertEqual(countModel.result?.count, 4)
        XCTAssertEqual(countModel.answerText, "4 笔（2026-09-01 ~ 2026-09-05）")

        let balanceModel = AskViewModel(environment: environment, keyStore: InMemoryAiKeyStore(key: "sk-test"),
                                        intentClientOverride: StubIntentClient(.ok(intent: .balance, timeType: .thisMonth)),
                                        today: today)
        balanceModel.text = "这个月结余多少"
        await runAsk(balanceModel)
        XCTAssertEqual(balanceModel.result?.amountCents, 499000)
        XCTAssertEqual(balanceModel.answerText, "结余 ¥4990.00（2026-09-01 ~ 2026-09-05）")
    }

    @MainActor
    func testEmptyLedgerAnswersZeroInsteadOfClarifying() async throws {
        let environment = try AppEnvironment.inMemory()
        defer { environment.close() }
        let model = AskViewModel(environment: environment, keyStore: InMemoryAiKeyStore(key: "sk-test"),
                                 intentClientOverride: StubIntentClient(.ok(intent: .expenseTotal, timeType: .thisMonth)),
                                 today: today)
        model.text = "这个月花了多少钱"
        await runAsk(model)

        XCTAssertEqual(model.result?.status, "ok")
        XCTAssertEqual(model.result?.amountCents, 0)
        XCTAssertEqual(model.answerText, "支出合计 ¥0.00（2026-09-01 ~ 2026-09-05）")
        XCTAssertEqual(model.state, .loaded)
    }

    @MainActor
    func testFourStatesAreSurfaced() async throws {
        let environment = try seededEnvironment()
        defer { environment.close() }

        // clarify：问句信息不足 → 展示需要补充的问题
        let clarifyModel = AskViewModel(environment: environment, keyStore: InMemoryAiKeyStore(key: "sk-test"),
                                        intentClientOverride: StubIntentClient(.ok(intent: .expenseTotal, timeType: .recentDays)),
                                        today: today)
        clarifyModel.text = "近几天支出了多少"
        await runAsk(clarifyModel)
        XCTAssertEqual(clarifyModel.result?.status, "clarify")
        XCTAssertEqual(clarifyModel.noticeText, "没能确定查询的时间范围，请说明（如：本月 / 上月 / 近 7 天 / 2026-03）")
        XCTAssertTrue(clarifyModel.state.isFailure)
        XCTAssertNil(clarifyModel.answerText)

        // unsupported：明确拒绝，不编造
        let unsupportedModel = AskViewModel(environment: environment, keyStore: InMemoryAiKeyStore(key: "sk-test"),
                                            intentClientOverride: StubIntentClient(.ok(intent: .unsupported, timeType: .unsupported)),
                                            today: today)
        unsupportedModel.text = "我预算还剩多少"
        await runAsk(unsupportedModel)
        XCTAssertEqual(unsupportedModel.result?.status, "unsupported")
        XCTAssertEqual(unsupportedModel.noticeText, "预算/预测/建议类问题暂不支持（预算属后续阶段），仅支持查账事实")
        XCTAssertNil(unsupportedModel.result?.amountCents)

        // error：通道故障如实透出，不降级编数字
        let errorModel = AskViewModel(environment: environment, keyStore: InMemoryAiKeyStore(key: "sk-test"),
                                      intentClientOverride: StubIntentClient(.failure(code: "timeout", message: "AI 响应超时")),
                                      today: today)
        errorModel.text = "这个月花了多少钱"
        await runAsk(errorModel)
        XCTAssertEqual(errorModel.result?.status, "error")
        XCTAssertEqual(errorModel.noticeText, "AI 响应超时")
        XCTAssertTrue(errorModel.state.isFailure)
    }

    @MainActor
    func testAskRunsOffMainThreadAndGuardsDuplicateSubmit() async throws {
        let environment = try seededEnvironment()
        defer { environment.close() }
        let stub = StubIntentClient(.ok(intent: .expenseTotal, timeType: .thisMonth),
                                   delaySeconds: StubIntentClient.delay)
        let model = AskViewModel(environment: environment, keyStore: InMemoryAiKeyStore(key: "sk-test"),
                                 intentClientOverride: stub, today: today)
        model.text = "这个月花了多少钱"

        let startedAt = Date()
        let task = try XCTUnwrap(model.ask())
        XCTAssertTrue(model.isAsking, "查询开始即进入进行中状态")
        XCTAssertLessThan(Date().timeIntervalSince(startedAt), StubIntentClient.delay, "ask 不得同步等待远端")

        var waited = 0
        while stub.calls == 0 && waited < 300 {
            try await Task.sleep(for: .milliseconds(10))
            waited += 1
        }
        XCTAssertNil(model.ask(), "进行中禁止重复提交")
        XCTAssertEqual(stub.calls, 1)

        await task.value
        XCTAssertFalse(model.isAsking)
        XCTAssertEqual(model.result?.status, "ok")
        XCTAssertEqual(stub.calls, 1, "整个过程中只发起一次请求")
    }

    @MainActor
    func testUnconfiguredChannelShowsPromptWithoutCalling() throws {
        let environment = try seededEnvironment()
        defer { environment.close() }
        // 默认模式 = 用户 Key，但 Keychain 里没有 Key → 不发请求，给明确提示。
        let model = AskViewModel(environment: environment, keyStore: InMemoryAiKeyStore(), today: today)
        model.text = "这个月花了多少钱"
        XCTAssertNil(model.ask())
        XCTAssertNil(model.result)
        XCTAssertTrue(model.state.message?.contains("未配置 AI 通道") == true)
        XCTAssertFalse(model.isAsking)
    }

    @MainActor
    func testAskingNeverWritesToLedger() async throws {
        let environment = try seededEnvironment()
        defer { environment.close() }
        let before = try environment.dao.transactions().count
        let model = AskViewModel(environment: environment, keyStore: InMemoryAiKeyStore(key: "sk-test"),
                                 intentClientOverride: StubIntentClient(.ok(intent: .expenseTotal, timeType: .thisMonth)),
                                 today: today)
        model.text = "这个月花了多少钱"
        await runAsk(model)
        XCTAssertEqual(try environment.dao.transactions().count, before, "查账只读，不写库")
    }
}

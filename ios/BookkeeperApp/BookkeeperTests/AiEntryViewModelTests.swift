// AI 记账 App 层测试：候选 ≠ 入账、确认后才写库、缺 Key/远端失败的状态处理、Key 掩码与删除，
// 以及 P1-A（无日期词→今天 / 歧义→需澄清）与 P1-B（远端调用不阻塞调用方：进行中状态/防重复提交/不落账/最终状态）。
import Foundation
import XCTest
import BookkeeperCore
@testable import Bookkeeper

final class AiEntryViewModelTests: XCTestCase {

    private final class StubClient: AiSuggestionClient {
        var response: AiSuggestionResponse?
        var failure: Error?
        func suggest(text: String, kind: CategoryKind) throws -> AiSuggestionResponse {
            if let failure { throw failure }
            return response ?? AiSuggestionResponse(direction: "unknown", merchant: nil, scene: nil, suggestions: [])
        }
    }

    /// 慢桩：模拟远端延迟（`Thread.sleep` 阻塞的是**执行它的线程**，所以只有把远端调用留在主线程的实现才会被它拖住）。
    /// 只存在于测试代码，不进入产品代码；计数用锁保护（`suggest` 在后台线程执行）。
    private final class SlowStubClient: AiSuggestionClient, @unchecked Sendable {
        static let delay: TimeInterval = 0.3
        private let lock = NSLock()
        private var callCount = 0

        var calls: Int {
            lock.lock()
            defer { lock.unlock() }
            return callCount
        }

        func suggest(text: String, kind: CategoryKind) throws -> AiSuggestionResponse {
            lock.lock()
            callCount += 1
            lock.unlock()
            Thread.sleep(forTimeInterval: Self.delay)
            return AiSuggestionResponse(direction: "expense", merchant: "某小店", scene: nil,
                                        suggestions: ["餐饮·外卖"])
        }
    }

    /// 跑一次解析并等它结束（`analyze` 现在把远端调用放到后台任务，不再同步完成）。
    @MainActor
    private func runAnalyze(_ model: AiEntryViewModel, today: LocalDate = DateMapper.today) async {
        if let task = model.analyze(today: today) {
            await task.value
        }
    }

    @MainActor
    func testKeyMissingPromptsConfiguration() throws {
        let environment = try AppEnvironment.inMemory()
        defer { environment.close() }
        let model = AiEntryViewModel(environment: environment, keyStore: InMemoryAiKeyStore())
        model.text = "美团外卖 30元"
        model.analyze()
        XCTAssertNil(model.parsed)
        XCTAssertTrue(model.state.isFailure)
        XCTAssertEqual(model.maskedKey, "未配置")
    }

    @MainActor
    func testAnalyzeAndConfirmCreatesTransactionOnlyAfterConfirmation() async throws {
        let environment = try AppEnvironment.inMemory()
        defer { environment.close() }
        let model = AiEntryViewModel(environment: environment, keyStore: InMemoryAiKeyStore(key: "sk-test"))
        model.text = "今天美团外卖 30.5 元"
        let today = LocalDate(year: 2026, month: 9, day: 10)
        await runAnalyze(model, today: today)

        XCTAssertEqual(model.parsed?.status, .success)
        XCTAssertEqual(model.parsed?.amountCents, 3050)
        XCTAssertEqual(model.parsed?.txDate, today)
        XCTAssertEqual(model.parsed?.remoteUsed, false, "规则命中不调远端")
        XCTAssertEqual(try environment.dao.existingTransactions().count, 0, "解析阶段不得写库")

        XCTAssertTrue(model.confirm())
        let record = try XCTUnwrap(try environment.dao.listTransactions().items.first)
        XCTAssertEqual(record.amountCents, 3050)
        XCTAssertEqual(record.txDate, today)
        XCTAssertEqual(record.classificationSource, .builtinRule)
        XCTAssertEqual(environment.catalog.pathOf(record.categoryId), "餐饮·外卖")
    }

    @MainActor
    func testConfirmBlockedWhenAmountMissing() async throws {
        let environment = try AppEnvironment.inMemory()
        defer { environment.close() }
        let model = AiEntryViewModel(environment: environment, keyStore: InMemoryAiKeyStore(key: "sk-test"))
        model.text = "在楼下便利店买了东西"
        await runAnalyze(model)

        XCTAssertEqual(model.parsed?.need, .amount)
        XCTAssertFalse(model.confirm())
        XCTAssertEqual(try environment.dao.existingTransactions().count, 0)
    }

    @MainActor
    func testRemoteFailureSurfacesErrorAndDoesNotWrite() async throws {
        let environment = try AppEnvironment.inMemory()
        defer { environment.close() }
        let stub = StubClient()
        stub.failure = AiError(code: .timeout, message: "请求超时")
        let model = AiEntryViewModel(environment: environment,
                                     keyStore: InMemoryAiKeyStore(key: "sk-test"),
                                     clientOverride: stub)
        model.text = "某不知名小店 12元"
        await runAnalyze(model)

        XCTAssertEqual(model.parsed?.status, .error)
        XCTAssertEqual(model.parsed?.errorCode, "timeout")
        XCTAssertTrue(model.state.isFailure)
        XCTAssertEqual(model.parsed?.amountCents, 1200, "本地金额仍保留，用户可改手动记账")
        XCTAssertEqual(try environment.dao.existingTransactions().count, 0)
    }

    /// P1-B：分析在后台执行 —— 慢桩不会同步阻塞调用方（进行中状态、防重复提交、不落账、最终状态）。
    @MainActor
    func testAnalyzeRunsInBackgroundAndGuardsDuplicateSubmit() async throws {
        let environment = try AppEnvironment.inMemory()
        defer { environment.close() }
        let stub = SlowStubClient()
        let model = AiEntryViewModel(environment: environment,
                                     keyStore: InMemoryAiKeyStore(key: "sk-test"),
                                     clientOverride: stub)
        let today = LocalDate(year: 2026, month: 9, day: 10)
        model.text = "某不知名小店 12元"

        let startedAt = Date()
        let task = try XCTUnwrap(model.analyze(today: today))

        XCTAssertTrue(model.isAnalyzing, "分析开始后立即进入进行中状态")
        XCTAssertLessThan(Date().timeIntervalSince(startedAt), SlowStubClient.delay,
                          "analyze 不得同步等待远端（调用方被阻塞）")
        XCTAssertEqual(try environment.dao.existingTransactions().count, 0, "分析过程中不得写库")

        // 等后台线程真的进入远端调用（桩在 sleep 之前计数）——避免"还没开始就断言已调用"的时序假失败。
        var waited = 0
        while stub.calls == 0 && waited < 300 {
            try await Task.sleep(for: .milliseconds(10))
            waited += 1
        }

        // 进行中：重复提交被忽略（不产生第二次请求）、确认被拒绝，且仍不落账
        XCTAssertNil(model.analyze(today: today), "分析进行中禁止重复提交")
        XCTAssertFalse(model.confirm(), "分析进行中禁止确认")
        XCTAssertEqual(stub.calls, 1, "分析进行中只发出一次请求")
        XCTAssertNil(model.parsed, "进行中还没有解析结果")
        XCTAssertEqual(try environment.dao.existingTransactions().count, 0)

        await task.value

        XCTAssertFalse(model.isAnalyzing, "完成后必须回到非进行中状态")
        XCTAssertEqual(model.parsed?.status, .success)
        XCTAssertEqual(model.state, .loaded)
        XCTAssertEqual(model.parsed?.amountCents, 1200)
        XCTAssertEqual(model.parsed?.txDate, today, "无日期词 → 今天")
        XCTAssertEqual(stub.calls, 1, "整个分析过程中只发起一次远端请求")
        XCTAssertEqual(try environment.dao.existingTransactions().count, 0, "解析 ≠ 入账")
    }

    /// P1-A：无日期词 → 用传入的 `today` 落账（旧实现会落 1970-01-01）；日期歧义 → 必须澄清且不得落账。
    @MainActor
    func testDateFallsBackToTodayAndAmbiguityBlocksConfirm() async throws {
        let environment = try AppEnvironment.inMemory()
        defer { environment.close() }
        let model = AiEntryViewModel(environment: environment, keyStore: InMemoryAiKeyStore(key: "sk-test"))
        let today = LocalDate(year: 2026, month: 9, day: 10)

        // 无日期词 → 今天
        model.text = "美团外卖 30元"
        await runAnalyze(model, today: today)
        XCTAssertEqual(model.parsed?.txDate, today, "无日期词 → 默认今天（不得留 nil）")
        XCTAssertEqual(model.parsed?.dateNote, "默认今天（可修改）")
        XCTAssertTrue(model.confirm())
        let row = try XCTUnwrap(try environment.dao.listTransactions().items.first)
        XCTAssertEqual(row.txDate, today, "落账日期必须是今天，不是 1970-01-01")

        // 日期歧义 → need date（txDate 为 nil，确认被拒，不新增交易）
        model.text = "周五和朋友吃饭 100元"
        await runAnalyze(model, today: today)
        XCTAssertEqual(model.parsed?.need, .date)
        XCTAssertNil(model.parsed?.txDate, "歧义日期必须进 need date，不能被默认今天吞掉")
        XCTAssertFalse(model.confirm())
        XCTAssertEqual(try environment.dao.existingTransactions().count, 1, "歧义状态不得新增交易")
    }

    @MainActor
    func testKeySaveClearAndMask() throws {
        let environment = try AppEnvironment.inMemory()
        defer { environment.close() }
        let model = AiEntryViewModel(environment: environment, keyStore: InMemoryAiKeyStore())

        model.keyInput = "sk-abcdefgh"
        XCTAssertTrue(model.saveKey())
        XCTAssertEqual(model.maskedKey, "****efgh")
        XCTAssertTrue(model.hasKey)

        model.clearKey()
        XCTAssertEqual(model.maskedKey, "未配置")
        XCTAssertFalse(model.hasKey)
    }
}

// AI 记账 App 层测试：候选 ≠ 入账、确认后才写库、缺 Key/远端失败的状态处理、Key 掩码与删除。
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
    func testAnalyzeAndConfirmCreatesTransactionOnlyAfterConfirmation() throws {
        let environment = try AppEnvironment.inMemory()
        defer { environment.close() }
        let model = AiEntryViewModel(environment: environment, keyStore: InMemoryAiKeyStore(key: "sk-test"))
        model.text = "今天美团外卖 30.5 元"
        model.analyze()

        XCTAssertEqual(model.parsed?.status, .success)
        XCTAssertEqual(model.parsed?.amountCents, 3050)
        XCTAssertEqual(model.parsed?.remoteUsed, false, "规则命中不调远端")
        XCTAssertEqual(try environment.dao.existingTransactions().count, 0, "解析阶段不得写库")

        XCTAssertTrue(model.confirm())
        let record = try XCTUnwrap(try environment.dao.listTransactions().items.first)
        XCTAssertEqual(record.amountCents, 3050)
        XCTAssertEqual(record.classificationSource, .builtinRule)
        XCTAssertEqual(environment.catalog.pathOf(record.categoryId), "餐饮·外卖")
    }

    @MainActor
    func testConfirmBlockedWhenAmountMissing() throws {
        let environment = try AppEnvironment.inMemory()
        defer { environment.close() }
        let model = AiEntryViewModel(environment: environment, keyStore: InMemoryAiKeyStore(key: "sk-test"))
        model.text = "在楼下便利店买了东西"
        model.analyze()

        XCTAssertEqual(model.parsed?.need, .amount)
        XCTAssertFalse(model.confirm())
        XCTAssertEqual(try environment.dao.existingTransactions().count, 0)
    }

    @MainActor
    func testRemoteFailureSurfacesErrorAndDoesNotWrite() throws {
        let environment = try AppEnvironment.inMemory()
        defer { environment.close() }
        let stub = StubClient()
        stub.failure = AiError(code: .timeout, message: "请求超时")
        let model = AiEntryViewModel(environment: environment,
                                     keyStore: InMemoryAiKeyStore(key: "sk-test"),
                                     clientOverride: stub)
        model.text = "某不知名小店 12元"
        model.analyze()

        XCTAssertEqual(model.parsed?.status, .error)
        XCTAssertEqual(model.parsed?.errorCode, "timeout")
        XCTAssertTrue(model.state.isFailure)
        XCTAssertEqual(model.parsed?.amountCents, 1200, "本地金额仍保留，用户可改手动记账")
        XCTAssertEqual(try environment.dao.existingTransactions().count, 0)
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

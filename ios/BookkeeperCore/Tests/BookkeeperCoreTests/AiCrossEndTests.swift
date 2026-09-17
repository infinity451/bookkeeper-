// AI 记账跨端一致性：prompt 副本逐字对齐服务端、错误码表对齐 gateway.py、本地解析优先、AI 不落库。
import XCTest
@testable import BookkeeperCore

final class AiCrossEndTests: XCTestCase {

    /// 服务端 AI 契约快照（由 `ios/tools/generate_ai_contract.py` 从服务端源码导出，仅供测试校验）。
    /// 不在 Swift 里解析 Python 源码：两侧只做内容相等断言，真源始终是服务端代码。
    private func aiContract() throws -> [String: Any] {
        let data = try RepoPaths.data("ios/BookkeeperCore/Tests/BookkeeperCoreTests/Fixtures/ai_contract.json")
        return try XCTUnwrap(try JSONSerialization.jsonObject(with: data) as? [String: Any],
                             "缺少 AI 契约快照：运行 python ios/tools/generate_ai_contract.py")
    }

    func testSuggestPromptIsVerbatimCopyWithServerSource() throws {
        let contract = try aiContract()
        let template = try XCTUnwrap(contract["system_template"] as? String)
        XCTAssertEqual(AiPrompt.systemTemplate, template, "system prompt 副本必须与服务端逐字一致")

        let hint = try XCTUnwrap(contract["scope_hint"] as? String)
        XCTAssertEqual(AiPrompt.scopeHintPrefix + "{scope}", hint, "vocabulary 提示必须与服务端逐字一致")
        XCTAssertEqual(AiPrompt.system(scope: ""), template)
        XCTAssertEqual(AiPrompt.system(scope: "餐饮·外卖"), template + hint.replacingOccurrences(of: "{scope}", with: "餐饮·外卖"))
    }

    func testIncomeHintsMatchServerSource() throws {
        let hints = try XCTUnwrap(try aiContract()["income_hints"] as? [String])
        XCTAssertEqual(Set(AiDirectionDetector.incomeHints), Set(hints))
        XCTAssertEqual(AiDirectionDetector.detect("今天收到工资"), .income)
        XCTAssertEqual(AiDirectionDetector.detect("美团外卖"), .expense)
    }

    /// 预算建议 prompt（模式 B 直连预算建议通道用）同样必须与服务端冻结实现逐字一致。
    func testBudgetAdvicePromptIsVerbatimCopyWithServerSource() throws {
        let template = try XCTUnwrap(try aiContract()["budget_advice_template"] as? String)
        XCTAssertEqual(AiPrompt.budgetAdviceTemplate, template, "预算建议 system prompt 副本必须与服务端逐字一致")
    }

    /// 查账意图 prompt（模式 B 直连查账意图通道用）同样必须与服务端冻结实现逐字一致。
    func testAskIntentPromptIsVerbatimCopyWithServerSource() throws {
        let template = try XCTUnwrap(try aiContract()["ask_intent_template"] as? String)
        XCTAssertEqual(AiPrompt.askIntentTemplate, template, "查账意图 system prompt 副本必须与服务端逐字一致")
    }

    func testErrorStatusTableMatchesGatewaySource() throws {
        let table = try XCTUnwrap(try aiContract()["error_status"] as? [String: Int])
        XCTAssertFalse(table.isEmpty, "未能从 gateway.py 抽出错误码表")
        for (code, status) in table {
            XCTAssertEqual(AiErrorStatus.table[code], status, "错误码 \(code) 的状态码必须与服务端一致")
            XCTAssertEqual(AiErrorStatus.status(for: code), status)
        }
        XCTAssertEqual(AiErrorStatus.status(for: "unknown_code"), 502, "未知错误码 → 502")
        XCTAssertEqual(AiErrorStatus.status(for: nil), 502)
    }

    func testCategoryScopeMatchesFrozenTree() throws {
        let fixture = try JSONSerialization.jsonObject(
            with: try RepoPaths.data("ios/BookkeeperCore/Tests/BookkeeperCoreTests/Fixtures/category_tree_frozen.json")
        ) as? [String: Any]
        let tops = (fixture?["tops"] as? [[String: Any]]) ?? []
        var expected: [String] = []
        for top in tops where (top["kind"] as? String) == CategoryKind.expense.rawValue {
            let name = (top["name"] as? String) ?? ""
            for leaf in (top["leaves"] as? [[String: Any]]) ?? [] {
                expected.append("\(name)·\((leaf["name"] as? String) ?? "")")
            }
        }
        XCTAssertEqual(AiPrompt.categoryScope(kind: .expense), expected.joined(separator: "、"))
        XCTAssertTrue(AiPrompt.categoryScope(kind: .income).contains("工资薪酬·工资"))
    }

    // MARK: - 本地优先 / 候选校验 / 不落库

    private final class StubClient: AiSuggestionClient {
        var response: AiSuggestionResponse?
        var failure: Error?
        private(set) var calls = 0
        func suggest(text: String, kind: CategoryKind) throws -> AiSuggestionResponse {
            calls += 1
            if let failure { throw failure }
            return response ?? AiSuggestionResponse(direction: "unknown", merchant: nil, scene: nil, suggestions: [])
        }
    }

    private func makeEnvironment() throws -> (LedgerStore, LedgerDao, CategoryCatalog, [BuiltinRule]) {
        let store = try LedgerStore(path: ":memory:")
        let dao = LedgerDao(store: store)
        return (store, dao, try dao.catalog(), try BuiltinRuleRepository.load())
    }

    func testResolveUsesLocalRulesWithoutRemoteAndNeverWrites() throws {
        let (store, dao, catalog, rules) = try makeEnvironment()
        defer { store.close() }
        let client = StubClient()

        let state = AiEntryService.resolve(
            text: "今天美团外卖 30.5 元", today: LocalDate(year: 2026, month: 9, day: 10),
            catalog: catalog, rules: rules, userRules: [], client: client
        )

        XCTAssertEqual(state.status, .success)
        XCTAssertFalse(state.remoteUsed)
        XCTAssertEqual(client.calls, 0, "规则命中不得调用远端")
        XCTAssertEqual(state.amountCents, 3050)
        XCTAssertEqual(state.txType, .expense)
        XCTAssertEqual(catalog.pathOf(state.candidates.first?.categoryId ?? nil), "餐饮·外卖")
        XCTAssertEqual(state.candidates.first?.source, .builtinRule)
        XCTAssertEqual(try dao.existingTransactions().count, 0, "AI 解析绝不写库")
    }

    func testResolveAsksRemoteAndDropsInvalidSuggestions() throws {
        let (store, dao, catalog, rules) = try makeEnvironment()
        defer { store.close() }
        let client = StubClient()
        client.response = AiSuggestionResponse(
            direction: "expense", merchant: "某小店", scene: nil,
            suggestions: ["餐饮·外卖", "不存在的类目", "工资薪酬·工资"]
        )

        let state = AiEntryService.resolve(
            text: "某不知名小店 12元", today: LocalDate(year: 2026, month: 9, day: 10),
            catalog: catalog, rules: rules, userRules: [], client: client
        )

        XCTAssertEqual(client.calls, 1)
        XCTAssertEqual(state.status, .success)
        let paths = state.candidates.compactMap { $0.categoryPath }
        XCTAssertTrue(paths.contains("餐饮·外卖"), "合法建议保留")
        XCTAssertFalse(paths.contains("不存在的类目"), "无法定位的建议必须丢弃")
        XCTAssertFalse(paths.contains("工资薪酬·工资"), "kind 不匹配的建议必须丢弃")
        XCTAssertEqual(state.candidates.filter { $0.source == .manual }.count, 1)
        XCTAssertEqual(try dao.existingTransactions().count, 0)
    }

    func testResolveNeedsAmountAndDateClarification() throws {
        let (store, _, catalog, rules) = try makeEnvironment()
        defer { store.close() }

        let noAmount = AiEntryService.resolve(
            text: "在楼下便利店买了东西", today: LocalDate(year: 2026, month: 9, day: 10),
            catalog: catalog, rules: rules, userRules: [], client: nil
        )
        XCTAssertEqual(noAmount.status, .confirm)
        XCTAssertEqual(noAmount.need, .amount)

        let ambiguous = AiEntryService.resolve(
            text: "周五和朋友吃饭 100元", today: LocalDate(year: 2026, month: 9, day: 10),
            catalog: catalog, rules: rules, userRules: [], client: nil
        )
        XCTAssertEqual(ambiguous.status, .confirm)
        XCTAssertEqual(ambiguous.need, .date)
        XCTAssertNotNil(ambiguous.dateNote)
    }

    func testResolveSurfacesRemoteErrors() throws {
        let (store, _, catalog, rules) = try makeEnvironment()
        defer { store.close() }
        let client = StubClient()
        client.failure = AiError(code: .timeout, message: "请求超时")

        let state = AiEntryService.resolve(
            text: "某不知名小店 12元", today: LocalDate(year: 2026, month: 9, day: 10),
            catalog: catalog, rules: rules, userRules: [], client: client
        )
        XCTAssertEqual(state.status, .error)
        XCTAssertEqual(state.errorCode, "timeout")
        XCTAssertEqual(state.amountCents, 1200, "本地金额仍然保留，用户可改用手动记账")
    }

    func testConfirmWritesThroughCoreWithConfirmedSource() throws {
        let (store, dao, catalog, rules) = try makeEnvironment()
        defer { store.close() }
        let client = StubClient()
        client.response = AiSuggestionResponse(direction: "expense", merchant: nil, scene: nil,
                                               suggestions: ["餐饮·外卖"])
        let state = AiEntryService.resolve(
            text: "某不知名小店 12元", today: LocalDate(year: 2026, month: 9, day: 10),
            catalog: catalog, rules: rules, userRules: [], client: client
        )
        let aiCandidate = try XCTUnwrap(state.candidates.first { $0.source == .manual })

        let result = AiEntryService.confirm(
            state: state, selection: aiCandidate, payMethod: .wechat,
            dao: dao, catalog: catalog, rules: rules, userRules: []
        )
        XCTAssertTrue(result.ok)
        let row = try XCTUnwrap(try result.transactionId.flatMap { try dao.transaction($0) })
        XCTAssertEqual(catalog.pathOf(row.categoryId), "餐饮·外卖")
        XCTAssertEqual(row.classificationSource, .manual, "AI 候选经用户确认 → 来源 manual")
        XCTAssertEqual(row.amountCents, 1200)

        // 未分类候选 → 兜底叶子 + unclassified
        let fallbackCandidate = try XCTUnwrap(state.candidates.first { $0.isUnclassified })
        let result2 = AiEntryService.confirm(
            state: state, selection: fallbackCandidate, payMethod: .other,
            dao: dao, catalog: catalog, rules: rules, userRules: []
        )
        XCTAssertTrue(result2.ok)
        let row2 = try XCTUnwrap(try result2.transactionId.flatMap { try dao.transaction($0) })
        XCTAssertEqual(catalog.pathOf(row2.categoryId), "其他·其他")
        XCTAssertEqual(row2.classificationSource, .unclassified)
    }

    // MARK: - P1-A：无日期词 → 默认今天（对齐 Web `parse_date_from_text` docstring 与 Android `?: today()`）

    /// 无日期词 → `resolve.txDate` = 传入的 `today`（不是 nil；旧实现会把它留成 nil 并在确认时落 1970-01-01）。
    func testResolveDefaultsToTodayWhenTextHasNoDateWord() throws {
        let (store, _, catalog, rules) = try makeEnvironment()
        defer { store.close() }
        let today = LocalDate(year: 2026, month: 9, day: 10)

        let state = AiEntryService.resolve(
            text: "美团外卖 30元", today: today,
            catalog: catalog, rules: rules, userRules: [], client: nil
        )

        XCTAssertEqual(state.status, .success)
        XCTAssertNil(state.need)
        XCTAssertEqual(state.amountCents, 3000)
        XCTAssertEqual(state.txDate, today, "无日期词 → 默认今天（与 Android/Web 口径一致）")
        XCTAssertEqual(state.dateNote, "默认今天（可修改）", "默认今天时须给出可修改提示（对齐 Android）")
    }

    /// 无日期词的记账确认后，**落账日期必须是今天**（旧的 `LocalDate(1970,1,1)` 兜底会在此失败）。
    func testConfirmWritesTodayWhenTextHasNoDateWord() throws {
        let (store, dao, catalog, rules) = try makeEnvironment()
        defer { store.close() }
        let today = LocalDate(year: 2026, month: 9, day: 10)

        let state = AiEntryService.resolve(
            text: "美团外卖 30元", today: today,
            catalog: catalog, rules: rules, userRules: [], client: nil
        )
        let candidate = try XCTUnwrap(state.candidates.first)

        let result = AiEntryService.confirm(
            state: state, selection: candidate, payMethod: .wechat,
            dao: dao, catalog: catalog, rules: rules, userRules: []
        )
        XCTAssertTrue(result.ok)
        let row = try XCTUnwrap(try result.transactionId.flatMap { try dao.transaction($0) })
        XCTAssertEqual(row.txDate, today, "无日期词 → 落账日期为今天")
        XCTAssertNotEqual(row.txDate, LocalDate(year: 1970, month: 1, day: 1), "绝不允许 1970 兜底成为落账日期")
        XCTAssertEqual(row.amountCents, 3000)
    }

    /// 日期歧义（周几无上下文）→ 必须澄清：`need == .date`、`txDate == nil`，且确认不得落账（更不能落 1970）。
    func testAmbiguousDateNeedsClarificationAndNeverWrites() throws {
        let (store, dao, catalog, rules) = try makeEnvironment()
        defer { store.close() }
        let today = LocalDate(year: 2026, month: 9, day: 10)

        let state = AiEntryService.resolve(
            text: "周五和朋友吃饭 100元", today: today,
            catalog: catalog, rules: rules, userRules: [], client: nil
        )

        XCTAssertEqual(state.status, .confirm)
        XCTAssertEqual(state.need, .date)
        XCTAssertNil(state.txDate, "歧义日期不得被『默认今天』吞掉")
        XCTAssertEqual(state.amountCents, 10000)
        XCTAssertNotNil(state.dateNote)

        let selection = try XCTUnwrap(state.candidates.first)
        let result = AiEntryService.confirm(
            state: state, selection: selection, payMethod: .other,
            dao: dao, catalog: catalog, rules: rules, userRules: []
        )
        XCTAssertFalse(result.ok, "日期未确定时确认必须被拒绝")
        XCTAssertEqual(try dao.existingTransactions().count, 0, "歧义状态不得写入任何交易")
    }
}

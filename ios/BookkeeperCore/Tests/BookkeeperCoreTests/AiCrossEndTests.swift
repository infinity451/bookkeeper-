// AI 记账跨端一致性：prompt 副本逐字对齐服务端、错误码表对齐 gateway.py、本地解析优先、AI 不落库。
import XCTest
@testable import BookkeeperCore

final class AiCrossEndTests: XCTestCase {

    /// 扫描 Python 字符串字面量：支持单/双引号（单引号内可含双引号）与相邻字面量隐式拼接。
    private func scanLiterals(_ source: String) -> [String] {
        var out: [String] = []
        let chars = Array(source)
        var i = 0
        while i < chars.count {
            let char = chars[i]
            guard char == "\"" || char == "'" else { i += 1; continue }
            var buffer = ""
            i += 1
            while i < chars.count, chars[i] != char {
                if chars[i] == "\\", i + 1 < chars.count {
                    buffer.append(chars[i + 1] == "n" ? "\n" : chars[i + 1])
                    i += 2
                    continue
                }
                buffer.append(chars[i])
                i += 1
            }
            out.append(buffer)
            i += 1
        }
        return out
    }

    /// 取服务端源码里某个常量的**字面量文本块**（行内 `X = ("a", "b")` 与多行 `X = (` 两种写法）。
    private func literalBlock(_ name: String, in repoPath: String) throws -> String {
        let text = try RepoPaths.text(repoPath)
        let lines = text.components(separatedBy: "\n")
        guard let start = lines.firstIndex(where: { $0.hasPrefix("\(name) = (") }) else {
            throw GoldenError.missingGroup(group: name)
        }
        if lines[start].contains(")") {   // 行内写法
            return scanLiterals(lines[start]).joined()
        }
        var body: [String] = []
        for line in lines[(start + 1)...] where !line.hasPrefix(")") { body.append(line) }
        return scanLiterals(body.joined(separator: "\n")).joined()
    }

    func testSuggestPromptIsVerbatimCopyWithServerSource() throws {
        let template = try literalBlock("_SYSTEM_TEMPLATE", in: "app/services/llm.py")
        XCTAssertEqual(AiPrompt.systemTemplate, template, "system prompt 副本必须与服务端逐字一致")

        let hint = try literalBlock("_SCOPE_HINT", in: "app/services/llm.py")
        XCTAssertEqual(AiPrompt.scopeHintPrefix + "{scope}", hint, "vocabulary 提示必须与服务端逐字一致")
        XCTAssertEqual(AiPrompt.system(scope: ""), template)
        XCTAssertEqual(AiPrompt.system(scope: "餐饮·外卖"), template + hint.replacingOccurrences(of: "{scope}", with: "餐饮·外卖"))
    }

    func testIncomeHintsMatchServerSource() throws {
        let hintLine = try literalBlock("_INCOME_HINT", in: "app/services/llm.py")
        let hints = hintLine.components(separatedBy: ", ")
        XCTAssertEqual(Set(AiDirectionDetector.incomeHints), Set(hints))
        XCTAssertEqual(AiDirectionDetector.detect("今天收到工资"), .income)
        XCTAssertEqual(AiDirectionDetector.detect("美团外卖"), .expense)
    }

    func testErrorStatusTableMatchesGatewaySource() throws {
        let text = try RepoPaths.text("app/services/gateway.py")
        let pattern = "\"([a-z_]+)\":\\s*(\\d+)"
        let regex = try NSRegularExpression(pattern: pattern)
        let matches = regex.matches(in: text, range: NSRange(text.startIndex..<text.endIndex, in: text))
        var table: [String: Int] = [:]
        for match in matches {
            guard let keyRange = Range(match.range(at: 1), in: text),
                  let valueRange = Range(match.range(at: 2), in: text) else { continue }
            let key = String(text[keyRange])
            if AiErrorCode(rawValue: key) != nil, let value = Int(text[valueRange]), table[key] == nil {
                table[key] = value
            }
        }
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
}

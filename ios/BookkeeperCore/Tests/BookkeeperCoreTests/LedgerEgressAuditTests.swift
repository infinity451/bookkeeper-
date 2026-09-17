// iOS-8「账本不出设备」审计：单网络出口清单 + **请求体实测**（用真实字节核对）。
//
// 与 Android 6.7 `NoLedgerLeakTest` 同思路：
// - 源码级清单：生产代码里 `URLSession`/`URLRequest` 只允许出现在 `AiClients.swift`（唯一出口 `AiHTTP.perform`），
//   端点只允许 4 条（2 条 Gateway + 2 条 DeepSeek）；生产代码里不得有任何日志输出调用；
// - 运行时实测：通过 `AiHTTP.transportOverride` 注入传输，记录 6 个客户端**实际发出的请求体字节**，
//   逐项断言字段集合与"不含账本明细"；
// - 导出/恢复路径**零网络调用**（注入的记录器为空）。
import XCTest
@testable import BookkeeperCore

final class LedgerEgressAuditTests: XCTestCase {

    private static let productionRoots = ["ios/BookkeeperCore/Sources", "ios/BookkeeperApp/Bookkeeper"]
    private static let networkFile = "ios/BookkeeperCore/Sources/BookkeeperCore/AiClients.swift"
    /// 允许的出站端点（按"每个客户端一次调用"计数：2 条 Gateway 端点各 1 次 + `chat/completions` 3 次）。
    private static let allowedEndpointCalls = [
        "api/gateway/ask-intent", "api/gateway/budget-advice", "api/gateway/suggest",
        "chat/completions", "chat/completions", "chat/completions",
    ]

    // MARK: - 源码级清单

    /// 唯一网络出口：`URLSession`/`URLRequest` 只允许在 `AiClients.swift`，且端点只有 4 条。
    func testNetworkAccessIsConfinedToTheSingleAiHTTPFunnel() throws {
        let files = try productionSwiftSources()
        XCTAssertGreaterThan(files.count, 10, "应扫描到生产源码（防呆：路径未对上）")

        for file in files where file.relativePath != Self.networkFile {
            XCTAssertFalse(file.text.contains("URLSession"),
                           "\(file.relativePath)：网络访问必须只走 AiClients.swift 的 AiHTTP")
            XCTAssertFalse(file.text.contains("URLRequest("),
                           "\(file.relativePath)：网络访问必须只走 AiClients.swift 的 AiHTTP")
        }

        let network = try XCTUnwrap(files.first { $0.relativePath == Self.networkFile })
        XCTAssertEqual(network.text.components(separatedBy: "AiHTTP.perform").count - 1, 6,
                       "6 个 AI 客户端都必须经由同一个 AiHTTP.perform 出口")
        // 端点必须**精确等于**这 4 条路径（抽取 `appendingPathComponent("…")` 的真实字面量，避免被注释误导）。
        XCTAssertEqual(Self.pathComponentLiterals(in: network.text).sorted(), Self.allowedEndpointCalls,
                       "出站端点集合必须精确等于预期 4 条路径")
        // 除 4 条预期端点外，不允许出现其它主机（例如云同步/上报地址）；且不允许明文 http 出口。
        XCTAssertFalse(network.text.contains("http://"), "不允许明文 http 出口")
        let hosts = Self.hosts(in: network.text)
        XCTAssertEqual(hosts, ["api.deepseek.com"],
                       "除 DeepSeek 官方默认地址外不得出现其它主机字面量（实际：\(hosts)）")
    }

    /// 生产代码不得有任何日志输出调用（请求正文/账务内容不会被打印或上报）。
    func testProductionSourcesContainNoLoggingCalls() throws {
        let forbidden = ["print(", "debugPrint(", "NSLog(", "os_log(", "Logger("]
        for file in try productionSwiftSources() {
            for token in forbidden {
                XCTAssertFalse(file.text.contains(token),
                               "\(file.relativePath)：生产代码不应包含日志输出 \(token)")
            }
        }
    }

    // MARK: - 请求体实测

    /// 6 个 AI 客户端的实际请求体：字段集合精确匹配，且**不含任何账本明细**。
    func testCapturedRequestBodiesOnlyCarryUserInputOrAggregateSummary() throws {
        let recorder = TransportRecorder()
        recorder.install(gatewayResponseJSON: Self.gatewayResponseJSON,
                         deepSeekResponseJSON: Self.deepSeekResponseJSON)
        defer { recorder.uninstall() }

        // 本地账本（含"明细"标记串）：用于反向断言"账本内容不出设备"。
        let environment = try makeLedgerEnvironment()
        defer { environment.store.close() }
        let gatewayConfig = GatewayConfig(baseURL: try XCTUnwrap(URL(string: "https://gw.example.invalid")),
                                         token: "gw-token-123")
        let deepSeekConfig = DeepSeekConfig(baseURL: try XCTUnwrap(URL(string: "https://ds.example.invalid")),
                                            apiKey: "sk-secret-456")

        // 1) AI 记账理解（Gateway）：{"kind","text"}
        let gatewaySuggest = GatewaySuggestionClient(config: gatewayConfig)
        _ = try gatewaySuggest.suggest(text: "用户输入的这句话", kind: .expense)
        // 2) AI 记账理解（用户 Key 直连）：model/messages/temperature/response_format
        let deepSeekSuggest = DeepSeekSuggestionClient(config: deepSeekConfig)
        _ = try deepSeekSuggest.suggest(text: "用户输入的这句话", kind: .expense)
        // 3) 预算建议（Gateway）：{"summary_text"}（本地确定性聚合摘要）
        let summary = BudgetService.formatAdviceSummaryText(
            BudgetService.buildAdviceSummary(
                try BudgetService.budgetProgress(dao: environment.dao, catalog: environment.catalog,
                                                 today: LocalDate(year: 2026, month: 9, day: 5))
            )
        )
        _ = GatewayBudgetAdviceClient(config: gatewayConfig).advise(summaryText: summary)
        // 4) 预算建议（用户 Key 直连）
        _ = DeepSeekBudgetAdviceClient(config: deepSeekConfig).advise(summaryText: summary)
        // 5) 查账意图（Gateway）：{"text"}
        _ = GatewayAskIntentClient(config: gatewayConfig).intent(text: "用户输入的这句话")
        // 6) 查账意图（用户 Key 直连）
        _ = DeepSeekAskIntentClient(config: deepSeekConfig).intent(text: "用户输入的这句话")

        XCTAssertEqual(recorder.requests.count, 6, "六个客户端各发一次请求")

        // 端点精确匹配（不含任何额外出口）
        let urls = recorder.requests.map { $0.url }
        XCTAssertEqual(urls.filter { $0.hasSuffix("/api/gateway/suggest") }.count, 1)
        XCTAssertEqual(urls.filter { $0.hasSuffix("/api/gateway/budget-advice") }.count, 1)
        XCTAssertEqual(urls.filter { $0.hasSuffix("/api/gateway/ask-intent") }.count, 1)
        XCTAssertEqual(urls.filter { $0.hasSuffix("/chat/completions") }.count, 3)

        for request in recorder.requests {
            let body = try XCTUnwrap(try JSONSerialization.jsonObject(with: Data(request.body.utf8)) as? [String: Any],
                                     "请求体必须是 JSON：\(request.url)")
            let keys = Set(body.keys)
            if request.url.hasSuffix("/api/gateway/suggest") {
                XCTAssertEqual(keys, ["text", "kind"], "AI 记账请求体只允许 text/kind")
            } else if request.url.hasSuffix("/api/gateway/budget-advice") {
                XCTAssertEqual(keys, ["summary_text"], "预算建议请求体只允许 summary_text")
            } else if request.url.hasSuffix("/api/gateway/ask-intent") {
                XCTAssertEqual(keys, ["text"], "查账请求体只允许 text（就是用户那句话）")
            } else {
                XCTAssertEqual(keys, ["model", "messages", "temperature", "response_format"],
                               "直连 DeepSeek 的请求体字段固定")
                let messages = try XCTUnwrap(body["messages"] as? [[String: Any]])
                XCTAssertEqual(messages.count, 2, "只允许 system + user 两条消息")
                XCTAssertEqual(messages.compactMap { $0["role"] as? String }, ["system", "user"])
            }

            // 反向断言：账本明细（备注/商户/日期等）绝不出现在任何请求体里
            for secret in ["账本备注-不应外传", "账本商户-不应外传", "美团外卖订单号", "2026090112345678"] {
                XCTAssertFalse(request.body.contains(secret), "请求体不得包含账本明细：\(secret)（\(request.url)）")
            }
            XCTAssertFalse(request.body.contains("\"remark\""), "请求体不得包含备注字段")
            XCTAssertFalse(request.body.contains("\"merchant_token\""), "请求体不得包含商户词字段")
            XCTAssertFalse(request.body.contains("\"tx_date\""), "请求体不得包含交易日期字段")
        }
    }

    /// 凭据只在请求头：请求体里绝不出现 API Key / Gateway Token。
    func testCredentialsStayInHeadersAndNeverAppearInBody() throws {
        let recorder = TransportRecorder()
        recorder.install(gatewayResponseJSON: Self.gatewayResponseJSON,
                         deepSeekResponseJSON: Self.deepSeekResponseJSON)
        defer { recorder.uninstall() }

        let gatewayConfig = GatewayConfig(baseURL: try XCTUnwrap(URL(string: "https://gw.example.invalid")),
                                         token: "gw-token-123")
        let deepSeekConfig = DeepSeekConfig(baseURL: try XCTUnwrap(URL(string: "https://ds.example.invalid")),
                                            apiKey: "sk-secret-456")

        _ = try GatewaySuggestionClient(config: gatewayConfig).suggest(text: "午饭 30 元", kind: .expense)
        _ = try DeepSeekSuggestionClient(config: deepSeekConfig).suggest(text: "午饭 30 元", kind: .expense)
        _ = GatewayAskIntentClient(config: gatewayConfig).intent(text: "本月支出多少")
        _ = DeepSeekAskIntentClient(config: deepSeekConfig).intent(text: "本月支出多少")

        let gatewayRequests = recorder.requests.filter { $0.gatewayToken != nil }
        let deepSeekRequests = recorder.requests.filter { $0.authorization != nil }
        XCTAssertEqual(gatewayRequests.count, 2, "Gateway 请求必须带 X-Gateway-Token 头")
        XCTAssertEqual(deepSeekRequests.count, 2, "直连请求必须带 Authorization 头")
        XCTAssertTrue(gatewayRequests.allSatisfy { $0.gatewayToken == "gw-token-123" })
        XCTAssertTrue(deepSeekRequests.allSatisfy { $0.authorization == "Bearer sk-secret-456" })
        for request in recorder.requests {
            XCTAssertFalse(request.body.contains("gw-token-123"), "Token 不得进请求体")
            XCTAssertFalse(request.body.contains("sk-secret-456"), "API Key 不得进请求体")
        }
    }

    /// 导出 / 恢复路径零网络调用（账本只在本地库与本地文件之间流动）。
    func testExportAndRestorePerformNoNetworkCalls() throws {
        let recorder = TransportRecorder()
        recorder.install(gatewayResponseJSON: Self.gatewayResponseJSON,
                         deepSeekResponseJSON: Self.deepSeekResponseJSON)
        defer { recorder.uninstall() }

        let environment = try makeLedgerEnvironment()
        defer { environment.store.close() }
        let json = try BackupService.exportJSON(dao: environment.dao, catalog: environment.catalog,
                                               exportedAt: "2026-09-10 10:00:00")
        _ = try BackupService.restore(dao: environment.dao, catalog: environment.catalog,
                                      document: try BackupService.parse(json))
        XCTAssertEqual(recorder.requests.count, 0, "导出/恢复不得产生任何网络请求")
    }

    // MARK: - 辅助

    private struct SourceFile {
        let relativePath: String
        let text: String
    }

    /// 源码里出现的 `https://主机` 字面量（去重、排序）。
    private static func hosts(in text: String) -> [String] {
        let pattern = try! NSRegularExpression(pattern: "https://([A-Za-z0-9.\\-]+)")
        let range = NSRange(text.startIndex..<text.endIndex, in: text)
        var found: Set<String> = []
        for match in pattern.matches(in: text, range: range) {
            if let hostRange = Range(match.range(at: 1), in: text) {
                found.insert(String(text[hostRange]))
            }
        }
        return found.sorted()
    }

    /// 抽取 `appendingPathComponent("…")` 的路径字面量（按出现次数返回；用于端点清单核对）。
    private static func pathComponentLiterals(in text: String) -> [String] {
        let pattern = try! NSRegularExpression(pattern: "appendingPathComponent\\(\"([^\"]+)\"\\)")
        let range = NSRange(text.startIndex..<text.endIndex, in: text)
        return pattern.matches(in: text, range: range).compactMap { match in
            guard let literalRange = Range(match.range(at: 1), in: text) else { return nil }
            return String(text[literalRange])
        }
    }

    private func productionSwiftSources() throws -> [SourceFile] {
        var files: [SourceFile] = []
        for root in Self.productionRoots {
            let base = RepoPaths.url(root)
            guard let enumerator = FileManager.default.enumerator(at: base, includingPropertiesForKeys: nil) else {
                continue
            }
            for case let url as URL in enumerator where url.pathExtension == "swift" {
                let relative = url.path.replacingOccurrences(of: RepoPaths.root.path, with: "")
                    .trimmingCharacters(in: CharacterSet(charactersIn: "/\\"))
                    .replacingOccurrences(of: "\\", with: "/")
                files.append(SourceFile(relativePath: relative, text: try String(contentsOf: url, encoding: .utf8)))
            }
        }
        return files
    }

    private struct LedgerEnvironment {
        let store: LedgerStore
        let dao: LedgerDao
        let catalog: CategoryCatalog
    }

    /// 含"明细标记串"的本地账本（用于反向断言：这些内容绝不出现在任何请求体里）。
    private func makeLedgerEnvironment() throws -> LedgerEnvironment {
        let store = try LedgerStore(path: ":memory:")
        let dao = LedgerDao(store: store)
        let catalog = try dao.catalog()
        let leaf = try XCTUnwrap(catalog.leafByPath("餐饮·三餐"))
        try dao.insertTransaction(txType: .expense, amountCents: 987654, categoryId: leaf.id,
                                  txDate: LocalDate(year: 2026, month: 9, day: 2),
                                  remark: "账本备注-不应外传", payMethod: .wechat)
        try dao.upsertUserRule(merchantToken: "账本商户-不应外传",
                               categoryId: try XCTUnwrap(catalog.leafByPath("餐饮·外卖")).id)
        try BudgetService.setBudget(dao: dao, catalog: catalog, scopeType: .total, amountCents: 300000)
        return LedgerEnvironment(store: store, dao: dao, catalog: catalog)
    }

    /// 传输记录器：注入 `AiHTTP` 的唯一出口，记录**真实请求体字节**与鉴权头。
    private final class TransportRecorder {
        struct Recorded {
            let url: String
            let body: String
            let authorization: String?
            let gatewayToken: String?
        }

        private(set) var requests: [Recorded] = []

        func install(gatewayResponseJSON: String, deepSeekResponseJSON: String) {
            AiHTTP.transportOverride = { request, _ in
                self.requests.append(Recorded(
                    url: request.url?.absoluteString ?? "",
                    body: request.httpBody.flatMap { String(data: $0, encoding: .utf8) } ?? "",
                    authorization: request.value(forHTTPHeaderField: "Authorization"),
                    gatewayToken: request.value(forHTTPHeaderField: "X-Gateway-Token")
                ))
                let isGateway = (request.url?.path.contains("gateway") ?? false)
                let payload = isGateway ? gatewayResponseJSON : deepSeekResponseJSON
                let response = HTTPURLResponse(url: request.url ?? URL(string: "https://audit.invalid")!,
                                               statusCode: 200, httpVersion: "HTTP/1.1",
                                               headerFields: ["Content-Type": "application/json"])!
                return (Data(payload.utf8), response)
            }
        }

        func uninstall() {
            AiHTTP.transportOverride = nil
        }
    }

    private static let gatewayResponseJSON = """
    {"ok":true,"direction":"expense","merchant":null,"scene":null,"suggestions":[],
     "advice":"建议","intent":"expense_total","time_type":"this_month"}
    """

    private static let deepSeekResponseJSON = """
    {"choices":[{"message":{"content":"{\\"direction\\":\\"expense\\",\\"advice\\":\\"建议\\",\\"intent\\":\\"expense_total\\",\\"time_type\\":\\"this_month\\"}"}}]}
    """
}

// AI 候选来源客户端（模式 A：Gateway / 模式 B：用户自带 Key 直连 DeepSeek）。
//
// 两条路径都**只返回"理解结果"**（方向/商户/场景/类目建议），不含金额、日期，也不落库；
// 两者共用一个协议，便于测试注入桩、也便于 App 在两种模式间切换。
// 纪律：API Key / Gateway Token 只出现在请求头，绝不写入账本、日志或请求体。
import Foundation

/// 远端返回的理解结果（字段与 Web `gateway_suggest` 的成功响应一致）。
public struct AiSuggestionResponse: Sendable, Equatable {
    public let direction: String      // expense | income | unknown
    public let merchant: String?
    public let scene: String?
    public let suggestions: [String]

    public init(direction: String, merchant: String?, scene: String?, suggestions: [String]) {
        self.direction = direction
        self.merchant = merchant
        self.scene = scene
        self.suggestions = suggestions
    }
}

/// 候选来源（模式 A / 模式 B / 测试桩都实现它）。
public protocol AiSuggestionClient {
    func suggest(text: String, kind: CategoryKind) throws -> AiSuggestionResponse
}

/// Gateway 配置（模式 A）。`token` 为空 = 未配置（对应 `gateway_unconfigured`）。
public struct GatewayConfig: Sendable, Equatable {
    public let baseURL: URL
    public let token: String

    public init(baseURL: URL, token: String) {
        self.baseURL = baseURL
        self.token = token
    }

    public var isConfigured: Bool { !token.isEmpty }
}

/// 用户自带 Key 配置（模式 B）。
public struct DeepSeekConfig: Sendable, Equatable {
    public let baseURL: URL
    public let apiKey: String
    public let model: String
    public let timeoutSeconds: TimeInterval

    public init(baseURL: URL = URL(string: "https://api.deepseek.com")!,
                apiKey: String,
                model: String = "deepseek-chat",
                timeoutSeconds: TimeInterval = 30) {
        self.baseURL = baseURL
        self.apiKey = apiKey
        self.model = model
        self.timeoutSeconds = timeoutSeconds
    }

    public var isConfigured: Bool { !apiKey.isEmpty }
}

/// 模式 A：Gateway 客户端（`POST {base}/api/gateway/suggest`，鉴权头 `X-Gateway-Token`）。
public final class GatewaySuggestionClient: AiSuggestionClient {

    private let config: GatewayConfig
    private let timeoutSeconds: TimeInterval

    public init(config: GatewayConfig, timeoutSeconds: TimeInterval = 30) {
        self.config = config
        self.timeoutSeconds = timeoutSeconds
    }

    public func suggest(text: String, kind: CategoryKind) throws -> AiSuggestionResponse {
        guard config.isConfigured else {
            throw AiError(code: .gatewayUnconfigured, message: "Gateway Token 未配置")
        }
        var request = URLRequest(url: config.baseURL.appendingPathComponent("api/gateway/suggest"))
        request.httpMethod = "POST"
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        request.setValue(config.token, forHTTPHeaderField: "X-Gateway-Token")
        request.httpBody = try JSONSerialization.data(withJSONObject: [
            "text": text, "kind": kind.rawValue,
        ])

        let (data, response) = try AiHTTP.perform(request, timeoutSeconds: timeoutSeconds)
        let payload = (try? JSONSerialization.jsonObject(with: data)) as? [String: Any]
        let ok = (payload?["ok"] as? Bool) ?? false
        guard ok, (200..<300).contains(response.statusCode) else {
            let wireCode = payload?["error_code"] as? String
            let message = (payload?["error"] as? String) ?? "Gateway 返回 HTTP \(response.statusCode)"
            throw AiError(code: AiErrorStatus.errorCode(for: wireCode), message: message)
        }
        return try AiSuggestionResponse.parse(from: payload)
    }
}

/// 模式 B：用户自带 Key 直连 DeepSeek（OpenAI 兼容；prompt 为服务端实现逐字副本）。
public final class DeepSeekSuggestionClient: AiSuggestionClient {

    private let config: DeepSeekConfig

    public init(config: DeepSeekConfig) {
        self.config = config
    }

    public func suggest(text: String, kind: CategoryKind) throws -> AiSuggestionResponse {
        guard config.isConfigured else {
            throw AiError(code: .llmUnconfigured, message: "未配置 DeepSeek API Key")
        }
        var request = URLRequest(url: config.baseURL.appendingPathComponent("chat/completions"))
        request.httpMethod = "POST"
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        request.setValue("Bearer \(config.apiKey)", forHTTPHeaderField: "Authorization")   // Key 只在这里出现
        let system = AiPrompt.system(scope: AiPrompt.categoryScope(kind: kind))
        request.httpBody = try JSONSerialization.data(withJSONObject: [
            "model": config.model,
            "messages": [
                ["role": "system", "content": system],
                ["role": "user", "content": text],
            ],
            "temperature": 0,
            "response_format": ["type": "json_object"],
        ])

        let (data, response) = try AiHTTP.perform(request, timeoutSeconds: config.timeoutSeconds)
        guard (200..<300).contains(response.statusCode) else {
            throw AiError(code: .llmUnavailable, message: "DeepSeek HTTP \(response.statusCode)")
        }
        guard let root = (try? JSONSerialization.jsonObject(with: data)) as? [String: Any],
              let choices = root["choices"] as? [[String: Any]],
              let message = choices.first?["message"] as? [String: Any],
              let content = message["content"] as? String,
              let contentData = content.data(using: .utf8),
              let parsed = (try? JSONSerialization.jsonObject(with: contentData)) as? [String: Any]
        else {
            throw AiError(code: .badResponse, message: "模型返回无法解析")
        }
        return try AiSuggestionResponse.parse(from: parsed)
    }
}

/// 响应解析（两条路径共用口径：只接受字符串建议、至多 3 条；方向非法 → unknown）。
extension AiSuggestionResponse {

    static func parse(from payload: [String: Any]?) throws -> AiSuggestionResponse {
        guard let payload else {
            throw AiError(code: .badResponse, message: "模型返回无法解析")
        }
        let direction = (payload["direction"] as? String).flatMap { value in
            ["expense", "income", "unknown"].contains(value) ? value : nil
        } ?? "unknown"
        let suggestions = ((payload["suggestions"] as? [Any]) ?? [])
            .compactMap { $0 as? String }
            .prefix(3)
        return AiSuggestionResponse(
            direction: direction,
            merchant: payload["merchant"] as? String,
            scene: payload["scene"] as? String,
            suggestions: Array(suggestions)
        )
    }
}

/// 同步 HTTP 封装（超时/网络错误按契约映射为 AI 错误码）。
enum AiHTTP {

    static func perform(_ request: URLRequest, timeoutSeconds: TimeInterval) throws -> (Data, HTTPURLResponse) {
        let semaphore = DispatchSemaphore(value: 0)
        var result: Result<(Data, HTTPURLResponse), Error>?
        var request = request
        request.timeoutInterval = timeoutSeconds

        URLSession.shared.dataTask(with: request) { data, response, error in
            defer { semaphore.signal() }
            if let error {
                let nsError = error as NSError
                if nsError.domain == NSURLErrorDomain, nsError.code == NSURLErrorTimedOut {
                    result = .failure(AiError(code: .timeout, message: "请求超时"))
                } else {
                    result = .failure(AiError(code: .llmUnavailable, message: "网络错误：\(error.localizedDescription)"))
                }
                return
            }
            guard let http = response as? HTTPURLResponse, let data else {
                result = .failure(AiError(code: .badResponse, message: "响应无法解析"))
                return
            }
            result = .success((data, http))
        }.resume()

        guard semaphore.wait(timeout: .now() + timeoutSeconds + 5) == .success else {
            throw AiError(code: .timeout, message: "请求超时")
        }
        guard let result else {
            throw AiError(code: .llmUnavailable, message: "网络错误")
        }
        return try result.get()
    }
}

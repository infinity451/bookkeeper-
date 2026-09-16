// AI 记账的协议模型（对齐 Android `core/ai/AiModels.kt` 与 Web `app/services/gateway.py` 契约）。
//
// 铁律：AI 只产生**候选**；金额/日期一定来自本地确定性解析；任何状态都不直接写库，
// 只有用户确认后才经 `TransactionService` 落账。
import Foundation

/// AI 接入模式（两种并存，可切换；不改变任何业务语义）。
public enum AiMode: String, Sendable, CaseIterable {
    /// 模式 A（正式方案，长期保留）：App → Bookkeeper Gateway → DeepSeek。
    case gateway = "gateway"
    /// 模式 B（临时测试通道）：App → 用户自己的 DeepSeek API Key → DeepSeek（Key 只进 Authorization 头）。
    case userKey = "user_key"

    public static let defaultWire = AiMode.userKey.rawValue

    public static func fromWire(_ value: String?) -> AiMode {
        guard let value, let mode = AiMode(rawValue: value) else { return .userKey }
        return mode
    }
}

/// 三态（与 Stage 3 契约一致：success / confirm / error）。
public enum AiStatus: String, Sendable, Equatable {
    case success
    case confirm
    case error
}

/// 需要用户澄清/补充的项。
public enum AiNeed: String, Sendable, Equatable {
    case amount
    case date
    case category
}

/// 确认卡候选；`categoryId == nil` 表示"未分类"（落对应方向的兜底叶子并记 `unclassified`）。
public struct AiCandidate: Sendable, Equatable {
    public let categoryId: String?
    public let categoryPath: String?
    public let source: ClassificationSource
    public let isDefault: Bool
    public let isUnclassified: Bool

    public init(categoryId: String?, categoryPath: String?, source: ClassificationSource,
                isDefault: Bool, isUnclassified: Bool = false) {
        self.categoryId = categoryId
        self.categoryPath = categoryPath
        self.source = source
        self.isDefault = isDefault
        self.isUnclassified = isUnclassified
    }
}

/// 解析结果：**不落库**。`amountCents`/`txDate` 只来自本地确定性解析；LLM 只提供理解结果。
public struct AiParseState: Sendable, Equatable {
    public let status: AiStatus
    public let need: AiNeed?
    public let txType: TxType
    public let amountCents: Cents?
    public let txDate: LocalDate?
    public let dateNote: String?
    public let remark: String
    public let merchant: String?
    public let candidates: [AiCandidate]
    public let errorCode: String?
    public let error: String?
    /// 是否调用过远端（本地规则命中时不调；便于测试与排查）。
    public let remoteUsed: Bool

    public init(status: AiStatus, need: AiNeed?, txType: TxType, amountCents: Cents?,
                txDate: LocalDate?, dateNote: String?, remark: String, merchant: String?,
                candidates: [AiCandidate], errorCode: String?, error: String?, remoteUsed: Bool) {
        self.status = status
        self.need = need
        self.txType = txType
        self.amountCents = amountCents
        self.txDate = txDate
        self.dateNote = dateNote
        self.remark = remark
        self.merchant = merchant
        self.candidates = candidates
        self.errorCode = errorCode
        self.error = error
        self.remoteUsed = remoteUsed
    }
}

/// 确认后的入账结果（由确定性账务核心写入本地库）。
public struct AiConfirmResult: Sendable, Equatable {
    public let ok: Bool
    public let errorCode: String?
    public let error: String?
    public let transactionId: String?

    public init(ok: Bool, errorCode: String?, error: String?, transactionId: String?) {
        self.ok = ok
        self.errorCode = errorCode
        self.error = error
        self.transactionId = transactionId
    }
}

/// AI 侧错误码（与 Web `app/services/gateway.py` 的错误码集合一致；未知码按 `bad_response`）。
public enum AiErrorCode: String, Sendable, CaseIterable {
    case unauthorized
    case rateLimited = "rate_limited"
    case gatewayUnconfigured = "gateway_unconfigured"
    case llmUnconfigured = "llm_unconfigured"
    case llmUnavailable = "llm_unavailable"
    case timeout
    case badResponse = "bad_response"
    case badRequest = "bad_request"
    case emptyText = "empty_text"
}

public struct AiError: Error, Sendable, Equatable {
    public let code: AiErrorCode
    public let message: String

    public init(code: AiErrorCode, message: String) {
        self.code = code
        self.message = message
    }
}

/// Gateway / LLM 错误码 → HTTP 状态码（**唯一事实依据**：服务端 `gateway.py::_ERROR_STATUS`）。
public enum AiErrorStatus {

    /// 与服务端 `_ERROR_STATUS` 逐项一致；未知错误码 → 502。
    public static let table: [String: Int] = [
        "unauthorized": 401,
        "rate_limited": 429,
        "gateway_unconfigured": 503,
        "llm_unconfigured": 503,
        "llm_unavailable": 503,
        "timeout": 504,
        "bad_response": 502,
        "bad_request": 400,
        "empty_text": 400,
    ]

    public static func status(for code: String?) -> Int {
        table[code ?? ""] ?? 502
    }

    /// 把服务端返回的错误码映射为本端错误码（未知码 → `bad_response`）。
    public static func errorCode(for wire: String?) -> AiErrorCode {
        guard let wire, let code = AiErrorCode(rawValue: wire) else { return .badResponse }
        return code
    }
}

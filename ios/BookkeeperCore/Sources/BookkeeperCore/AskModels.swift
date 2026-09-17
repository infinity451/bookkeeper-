// 自然语言查账的协议模型（字段与 Web `app/services/ask.py` 返回结构、Android `core/ask/AskModels.kt` 一一对应）。
//
// 硬边界：LLM 只输出 {intent, time_type} 两个**枚举**；N/日期/日期范围/类目全部本地确定性解析；
// 金额（整数分）与笔数只由本地查询聚合产生（LLM 不生成、不接触任何账务数字）。
import Foundation

/// 查询意图（冻结枚举）。非法/缺失 → nil（调用方据此澄清，绝不猜）。
public enum AskIntent: String, Sendable, CaseIterable {
    case expenseTotal = "expense_total"
    case incomeTotal = "income_total"
    case balance
    case count
    case unsupported

    public static func fromWire(_ value: String?) -> AskIntent? {
        guard let value else { return nil }
        return AskIntent(rawValue: value)
    }

    /// 意图 → 收支方向（仅 expense_total / income_total 有方向）。
    public var direction: CategoryKind? {
        switch self {
        case .expenseTotal: return .expense
        case .incomeTotal: return .income
        default: return nil
        }
    }
}

/// 时间类型（冻结枚举）；`unsupported` 与 intent=unsupported 配套。
public enum AskTimeType: String, Sendable, CaseIterable {
    case thisMonth = "this_month"
    case lastMonth = "last_month"
    case today
    case recentDays = "recent_days"
    case month
    case range
    case unsupported

    public static func fromWire(_ value: String?) -> AskTimeType? {
        guard let value else { return nil }
        return AskTimeType(rawValue: value)
    }
}

/// 意图通道结果：只含两个枚举（或错误/不可解析）。
public enum IntentOutcome: Sendable, Equatable {
    /// 通道正常返回（枚举越界由 `fromWire` 归一为 nil，调用方据此澄清）。
    case ok(intent: AskIntent?, timeType: AskTimeType?)
    /// 通道返回的不是可用对象（非 JSON/非对象）→ 澄清，不猜。
    case badResponse
    /// 通道错误（沿用 Stage 3 错误码语义）→ error，不降级编数字。
    case failure(code: String, message: String)
}

/// 查账意图通道抽象（生产实现 = Gateway 或用户 Key 直连；测试可注入打桩）。
public protocol AskIntentClient {
    func intent(text: String) -> IntentOutcome
}

/// 诊断信息：LLM 给的枚举 + 本地解析出的时间窗口与类目（不含任何猜测）。
public struct AskTrace: Sendable, Equatable {
    public let intent: String
    public let timeType: String
    public let localType: String
    public let from: String
    public let to: String
    public let category: String?

    public init(intent: String, timeType: String, localType: String, from: String, to: String, category: String?) {
        self.intent = intent
        self.timeType = timeType
        self.localType = localType
        self.from = from
        self.to = to
        self.category = category
    }
}

/// 四态结果（ok / clarify / unsupported / error）。
///
/// `ok`：金额为整数分、`count` 为笔数、period 为闭区间；
/// `clarify`：`question` 为需要用户补充的问题；`unsupported`：`reason`；`error`：`errorCode`/`error`。
public struct AskResult: Sendable, Equatable {
    public let status: String
    public let kind: String
    public let intent: AskIntent?
    public let timeType: AskTimeType?
    public let periodFrom: String?
    public let periodTo: String?
    public let categoryName: String?
    public let amountCents: Cents?
    public let count: Int?
    public let question: String?
    public let reason: String?
    public let errorCode: String?
    public let error: String?
    public let trace: AskTrace?

    public init(status: String, kind: String = "ask", intent: AskIntent?, timeType: AskTimeType?,
                periodFrom: String? = nil, periodTo: String? = nil, categoryName: String? = nil,
                amountCents: Cents? = nil, count: Int? = nil, question: String? = nil,
                reason: String? = nil, errorCode: String? = nil, error: String? = nil,
                trace: AskTrace? = nil) {
        self.status = status
        self.kind = kind
        self.intent = intent
        self.timeType = timeType
        self.periodFrom = periodFrom
        self.periodTo = periodTo
        self.categoryName = categoryName
        self.amountCents = amountCents
        self.count = count
        self.question = question
        self.reason = reason
        self.errorCode = errorCode
        self.error = error
        self.trace = trace
    }
}

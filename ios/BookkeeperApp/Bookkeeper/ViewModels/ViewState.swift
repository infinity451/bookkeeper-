// 统一的加载/空/错误/成功反馈状态（各 ViewModel 共用；只是 UI 状态，不含业务规则）。
import Foundation
import BookkeeperCore   // Cents / LocalDate / 领域错误类型来自 Core

enum ViewState: Equatable {
    case idle
    case loading
    case loaded
    case empty
    case failure(String)
    case success(String)

    var isLoading: Bool { self == .loading }

    var message: String? {
        switch self {
        case .failure(let text), .success(let text): return text
        case .idle, .loading, .loaded, .empty: return nil
        }
    }

    var isFailure: Bool {
        if case .failure = self { return true }
        return false
    }

    var isSuccess: Bool {
        if case .success = self { return true }
        return false
    }
}

/// 金额输入：元 → 分（复用冻结 `AmountParser`，不做浮点、不静默舍入）。
enum AmountInputMapper {

    /// 输入文本 → 分；非法返回 nil（UI 负责提示"最多两位小数、必须大于 0"）。
    static func cents(from text: String) -> Cents? {
        try? AmountParser.parse(.text(text))
    }

    /// 分 → 展示文本（元，保留两位）。
    static func display(cents: Cents) -> String {
        let sign = cents < 0 ? "-" : ""
        let magnitude = cents < 0 ? -cents : cents
        let yuan = magnitude / 100
        let fraction = magnitude % 100
        return "\(sign)\(yuan).\(String(format: "%02d", fraction))"
    }
}

/// 日期映射：Date（选择器）↔ `LocalDate`（Core 的自然日，无时区歧义）。
enum DateMapper {

    static let calendar: Calendar = {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = TimeZone(secondsFromGMT: 0) ?? .current
        return calendar
    }()

    static func localDate(from date: Date) -> LocalDate {
        let parts = calendar.dateComponents([.year, .month, .day], from: date)
        return LocalDate(year: parts.year ?? 1970, month: parts.month ?? 1, day: parts.day ?? 1)
    }

    static func date(from localDate: LocalDate) -> Date {
        var parts = DateComponents()
        parts.year = localDate.year
        parts.month = localDate.month
        parts.day = localDate.day
        return calendar.date(from: parts) ?? Date()
    }

    static var today: LocalDate {
        localDate(from: Date())
    }
}

/// 把 Core 抛出的领域错误翻成用户可读文案（只做文案映射，不改语义；未知错误原样展示以利于排查）。
enum ErrorPresenter {

    static func describe(_ error: Error) -> String {
        switch error {
        case TransactionServiceError.invalidAmount:
            return "金额必须为大于 0 的整数（分）"
        case TransactionServiceError.categoryRequired:
            return "必须选择叶子类目"
        case TransactionServiceError.autoClassificationNeedsFallback:
            return "自动分类未命中，请补选类目或确认归'其他'"
        case TransactionServiceError.transactionNotFound:
            return "交易不存在"
        case TransactionServiceError.fallbackCategoryMissing:
            return "缺少兜底类目（预置数据异常）"
        case LedgerValidationError.categoryNotFound:
            return "类目不存在"
        case LedgerValidationError.notLeaf:
            return "必须选择叶子类目（二级类目）"
        case LedgerValidationError.kindMismatch:
            return "类目类型与交易类型不一致"
        default:
            return "操作失败：\(error)"
        }
    }
}

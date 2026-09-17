// 基础导出/恢复（iOS-8；格式与 Android `core/backup/BackupService` 的 `bookkeeper-backup` v1 一致）。
//
// 边界（与 6.7 / IOS-TASKBOOK §iOS-8 一致）：
// - 只做**本地文件**导出 + 从该文件恢复，用户主动触发；不做系统分享/云上传/自动备份/云同步；
// - 导出文件**不含任何本地 id**（换机后 id 会变，跨端只认"一级·二级"类目路径），也不含设备/账号/网络信息；
// - 恢复是**合并**（不删除、不清空原账本），不做整库替换式恢复。
import Foundation

/// 备份中的一笔交易（无本地 id；类目用路径）。
public struct BackupTransaction: Sendable, Equatable {
    public let txDate: LocalDate
    public let txType: TxType
    public let amountCents: Cents
    public let categoryPath: String
    public let remark: String?
    public let payMethod: PayMethod
    public let classificationSource: ClassificationSource

    public init(txDate: LocalDate, txType: TxType, amountCents: Cents, categoryPath: String,
                remark: String?, payMethod: PayMethod, classificationSource: ClassificationSource) {
        self.txDate = txDate
        self.txType = txType
        self.amountCents = amountCents
        self.categoryPath = categoryPath
        self.remark = remark
        self.payMethod = payMethod
        self.classificationSource = classificationSource
    }
}

/// 备份中的用户纠错规则（商户词 → 叶子类目路径）。
public struct BackupRule: Sendable, Equatable {
    public let merchantToken: String
    public let categoryPath: String

    public init(merchantToken: String, categoryPath: String) {
        self.merchantToken = merchantToken
        self.categoryPath = categoryPath
    }
}

/// 备份中的预算（分类预算的 `categoryPath` 是**一级类目名**；悬空预算 `orphan=true`）。
public struct BackupBudget: Sendable, Equatable {
    public let scopeType: BudgetScope
    public let categoryPath: String?
    public let amountCents: Cents
    public let orphan: Bool

    public init(scopeType: BudgetScope, categoryPath: String?, amountCents: Cents, orphan: Bool = false) {
        self.scopeType = scopeType
        self.categoryPath = categoryPath
        self.amountCents = amountCents
        self.orphan = orphan
    }
}

/// 解析后的备份文档（**解析阶段不写库**）。
public struct BackupDocument: Sendable, Equatable {
    public let exportedAt: String
    public let transactions: [BackupTransaction]
    public let rules: [BackupRule]
    public let budgets: [BackupBudget]
    /// 个人余额（分）；`nil` = 该导出文件不含余额（旧版本导出）→ 恢复时**不改动**现有余额。
    public let balanceCents: Cents?

    public init(exportedAt: String, transactions: [BackupTransaction], rules: [BackupRule],
                budgets: [BackupBudget], balanceCents: Cents?) {
        self.exportedAt = exportedAt
        self.transactions = transactions
        self.rules = rules
        self.budgets = budgets
        self.balanceCents = balanceCents
    }
}

/// 恢复前预览（只读；供用户确认）。
public struct RestorePreview: Sendable, Equatable {
    public let transactions: Int
    public let duplicateTransactions: Int
    public let unknownCategoryTransactions: Int
    public let rules: Int
    public let unknownCategoryRules: Int
    public let budgets: Int
    public let unknownCategoryBudgets: Int
    public let exportedAt: String

    public init(transactions: Int, duplicateTransactions: Int, unknownCategoryTransactions: Int,
                rules: Int, unknownCategoryRules: Int, budgets: Int, unknownCategoryBudgets: Int,
                exportedAt: String) {
        self.transactions = transactions
        self.duplicateTransactions = duplicateTransactions
        self.unknownCategoryTransactions = unknownCategoryTransactions
        self.rules = rules
        self.unknownCategoryRules = unknownCategoryRules
        self.budgets = budgets
        self.unknownCategoryBudgets = unknownCategoryBudgets
        self.exportedAt = exportedAt
    }
}

/// 恢复结果（各项计数；UI 只展示）。
public struct RestoreResult: Sendable, Equatable {
    public let addedTransactions: Int
    public let skippedDuplicateTransactions: Int
    public let skippedUnknownCategoryTransactions: Int
    public let upsertedRules: Int
    public let skippedUnknownCategoryRules: Int
    public let appliedBudgets: Int
    public let skippedUnknownCategoryBudgets: Int

    public init(addedTransactions: Int, skippedDuplicateTransactions: Int,
                skippedUnknownCategoryTransactions: Int, upsertedRules: Int,
                skippedUnknownCategoryRules: Int, appliedBudgets: Int,
                skippedUnknownCategoryBudgets: Int) {
        self.addedTransactions = addedTransactions
        self.skippedDuplicateTransactions = skippedDuplicateTransactions
        self.skippedUnknownCategoryTransactions = skippedUnknownCategoryTransactions
        self.upsertedRules = upsertedRules
        self.skippedUnknownCategoryRules = skippedUnknownCategoryRules
        self.appliedBudgets = appliedBudgets
        self.skippedUnknownCategoryBudgets = skippedUnknownCategoryBudgets
    }
}

/// 导出结果：JSON 文本 + 各类条目数（UI 原样展示）。
public struct BackupExportResult: Sendable, Equatable {
    public let json: String
    public let transactions: Int
    public let rules: Int
    public let budgets: Int

    public init(json: String, transactions: Int, rules: Int, budgets: Int) {
        self.json = json
        self.transactions = transactions
        self.rules = rules
        self.budgets = budgets
    }
}

/// 恢复写入器（默认实现走 DAO / `BudgetService` 既有口径；测试可注入以验证整批回滚）。
public protocol BackupWriter {
    func insertTransaction(_ transaction: BackupTransaction, categoryId: String) throws
    func upsertUserRule(merchantToken: String, categoryId: String) throws
    func setBudget(scopeType: BudgetScope, categoryPath: String?, amountCents: Cents) throws
}

/// 备份文件校验错误（文案与 Android 同义；解析阶段任一非法即抛错且**不写任何数据**）。
public enum BackupServiceError: Error, Equatable, CustomStringConvertible {
    case notJSON
    case formatMismatch
    case versionUnsupported
    case elementNotObject
    case invalidTransactionType(String)
    case invalidTransactionAmount
    case invalidTransactionDate(String)
    case missingCategoryPath
    case invalidRule
    case invalidBudgetScope(String)
    case invalidBudgetAmount
    case totalBudgetWithCategory
    case categoryBudgetWithoutPath
    case invalidBalance

    public var description: String {
        switch self {
        case .notJSON: return "备份文件不是合法 JSON"
        case .formatMismatch: return "备份文件格式不匹配（期望 bookkeeper-backup）"
        case .versionUnsupported: return "备份文件版本不支持（期望 v1）"
        case .elementNotObject: return "备份文件元素必须是对象"
        case .invalidTransactionType(let value): return "交易类型非法：\(value)"
        case .invalidTransactionAmount: return "交易金额必须为大于 0 的整数（分）"
        case .invalidTransactionDate(let value): return "交易日期非法：\(value)"
        case .missingCategoryPath: return "交易缺少类目路径"
        case .invalidRule: return "用户规则缺少 merchant_token 或 category_path"
        case .invalidBudgetScope(let value): return "预算 scope 非法：\(value)"
        case .invalidBudgetAmount: return "预算金额必须为大于 0 的整数（分）"
        case .totalBudgetWithCategory: return "总预算不允许指定类目"
        case .categoryBudgetWithoutPath: return "分类预算必须指定一级类目"
        case .invalidBalance: return "account_balance.amount_cents 必须是整数（分）"
        }
    }
}

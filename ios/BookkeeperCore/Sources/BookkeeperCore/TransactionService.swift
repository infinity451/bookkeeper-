// 确定性账务服务（iOS-2A：手动记账新增 / iOS-2B：流水查询·详情·编辑·删除 + 余额联动）。
//
// 口径严格对齐 Web `app/services/transaction.py`（create/update/list/delete）与
// Android `core/transaction/TransactionService`：
// - `manual`：类目由调用方给出（必填），来源一律 `manual`；
// - `auto`：入库前先跑规则分类；命中（有类目且未标记未分类）→ 用命中类目与来源；
//   未命中 → **必须**由调用方给出兜底类目，否则报错（绝不静默错分类），兜底时来源记 `manual`；
// - `sourceOverride`：调用方显式指定最终来源（枚举由类型保证合法，与 Android 一致）；
// - 校验顺序与基准一致：自动分类/兜底 → 来源覆盖 → 类目必填 → 金额(整数分 > 0) → 叶子/kind 校验 → 入库。
// - 编辑：**默认不重分类**（仅改备注/金额/日期时类目与来源保持不变）；明确 `auto` 才重跑（未命中保留原值）；
//   用户改选类目 → 来源记 `manual`；若原来源为规则命中且能从**原备注**识别商户 → 写/覆盖 UserRule（防误学）；
// - 删除：撤销该笔对余额的影响；
// - 多写操作（交易 + UserRule + 余额）统一走同一事务（`LedgerDao.inTransaction`），失败整体回滚。
import Foundation

/// 记账方式（与 Web/Android 的 `classification_method` 字面量一致）。
public enum ClassificationMethod: String, Sendable, CaseIterable {
    case manual
    case auto
}

public enum TransactionServiceError: Error, Equatable {
    /// `auto` 未命中且未提供兜底类目（对齐基准文案：自动分类未命中，请补选类目或确认归"其他"）。
    case autoClassificationNeedsFallback
    /// 必填类目缺失（manual 未选类目 / auto 命中为空）。
    case categoryRequired
    /// 金额非法（必须是 > 0 的整数分）。
    case invalidAmount
    /// 预置兜底类目缺失（库损坏或类目被删）——宁可报错，不静默挑一个类目。
    case fallbackCategoryMissing(txType: TxType)
    /// 编辑/删除的目标交易不存在。
    case transactionNotFound
}

/// 编辑结果：是否成功 + 本次是否触发了纠错学习（merchant token）。
public struct UpdateOutcome: Sendable, Equatable {
    public let ok: Bool
    public let error: String?
    public let learnedToken: String?

    public init(ok: Bool, error: String?, learnedToken: String?) {
        self.ok = ok
        self.error = error
        self.learnedToken = learnedToken
    }
}

public enum TransactionService {

    /// 兜底类目：支出 → `其他·其他`；收入 → `其他收入·其他`（与 Web `_fallback_leaf` 同口径）。
    public static func fallbackLeaf(catalog: CategoryCatalog, txType: TxType) throws -> CategoryNode {
        let topName = txType == .expense ? "其他" : "其他收入"
        guard let leaf = catalog.leafByName(top: topName, leaf: "其他") else {
            throw TransactionServiceError.fallbackCategoryMissing(txType: txType)
        }
        return leaf
    }

    /// 新增一笔交易（返回新交易 id）。自动分类在入库前完成，`classification_source` 随记录落库。
    @discardableResult
    public static func createTransaction(
        dao: LedgerDao,
        catalog: CategoryCatalog,
        rules: [BuiltinRule],
        userRules: [UserRuleMatch],
        amountCents: Cents,
        txType: TxType,
        txDate: LocalDate,
        remark: String?,
        classificationMethod: ClassificationMethod = .manual,
        categoryId: String? = nil,
        fallbackCategoryId: String? = nil,
        sourceOverride: ClassificationSource? = nil,
        payMethod: PayMethod = .other
    ) throws -> String {
        var effectiveCategoryId = categoryId
        var source: ClassificationSource

        if classificationMethod == .auto {
            let result = Classify.classify(
                catalog: catalog,
                rules: rules,
                userRules: userRules,
                remark: remark,
                amountCents: amountCents,
                txType: txType
            )
            if let hit = result.categoryId, !result.isUnclassified {
                effectiveCategoryId = hit
                source = result.source
            } else {
                guard let fallback = fallbackCategoryId else {
                    throw TransactionServiceError.autoClassificationNeedsFallback
                }
                effectiveCategoryId = fallback
                source = .manual
            }
        } else {
            source = .manual
        }

        if let sourceOverride { source = sourceOverride }

        guard let targetCategoryId = effectiveCategoryId else {
            throw TransactionServiceError.categoryRequired
        }
        guard LedgerValidators.isValidAmount(.integer(amountCents)) else {
            throw TransactionServiceError.invalidAmount
        }

        let leaf = try LedgerValidators.ensureLeaf(catalog: catalog, categoryId: targetCategoryId, txType: txType)
        // 交易写入与余额联动必须是同一事务（对齐 Android `dao.inTransaction`）。
        return try dao.inTransaction {
            let id = try dao.insertTransaction(
                txType: txType,
                amountCents: amountCents,
                categoryId: leaf.id,
                txDate: txDate,
                remark: remark,
                payMethod: payMethod,
                classificationSource: source
            )
            try BalanceService.applyDelta(
                dao: dao,
                deltaCents: BalanceService.signedCents(txType: txType, amountCents: amountCents)
            )
            return id
        }
    }

    /// 编辑一笔交易（对齐 Web `update_transaction` / Android `updateTransaction`）。
    ///
    /// 规则（冻结口径）：
    /// - 默认（`manual`）**不重新分类**：即使改了备注，原类目与来源保持不变；
    /// - 仅当 `manual` 且显式传入**不同**的 `categoryId` → 采用新类目并把来源记 `manual`（用户决定覆盖）；
    ///   此时若原来源是 `builtin_rule`/`user_rule` 且能从**原备注**识别商户，则写入/覆盖 UserRule（防误学）；
    /// - `auto`（明确重跑）：命中则更新类目与来源，**未命中保持原分类**（不静默改变）；
    /// - 收支类型沿用既有口径**不可编辑**；金额按差额联动余额。
    @discardableResult
    public static func updateTransaction(
        dao: LedgerDao,
        catalog: CategoryCatalog,
        rules: [BuiltinRule],
        userRules: [UserRuleMatch],
        id: String,
        amountCents: Cents,
        txDate: LocalDate,
        remark: String?,
        payMethod: PayMethod = .other,
        classificationMethod: ClassificationMethod = .manual,
        categoryId: String? = nil
    ) throws -> UpdateOutcome {
        guard let transaction = try dao.transaction(id) else {
            throw TransactionServiceError.transactionNotFound
        }
        guard LedgerValidators.isValidAmount(.integer(amountCents)) else {
            throw TransactionServiceError.invalidAmount
        }

        var newCategoryId = transaction.categoryId
        var newSource = transaction.classificationSource
        var learnedToken: String?

        if classificationMethod == .auto {
            let result = Classify.classify(
                catalog: catalog,
                rules: rules,
                userRules: userRules,
                remark: remark,
                amountCents: amountCents,
                txType: transaction.txType
            )
            if let hit = result.categoryId, !result.isUnclassified {
                _ = try LedgerValidators.ensureLeaf(catalog: catalog, categoryId: hit, txType: transaction.txType)
                newCategoryId = hit
                newSource = result.source
            }
            // 未命中：保留原类目与来源（不静默改变）。
        } else if let categoryId {
            let leaf = try LedgerValidators.ensureLeaf(catalog: catalog, categoryId: categoryId, txType: transaction.txType)
            if leaf.id != transaction.categoryId {
                let oldSource = transaction.classificationSource
                newCategoryId = leaf.id
                newSource = .manual
                if oldSource == .builtinRule || oldSource == .userRule {
                    // 防误学：仅"原来源确为规则命中"才尝试识别商户；此处 remark 仍是编辑前的原值。
                    learnedToken = Classify.detectMerchant(rules: rules, remark: transaction.remark)
                }
            }
            // 类目未变：仅改备注/金额/日期 → 不重分类、不改来源。
        }

        try dao.inTransaction {
            try dao.updateTransaction(
                id: id,
                amountCents: amountCents,
                txDate: txDate,
                remark: remark,
                payMethod: payMethod,
                categoryId: newCategoryId,
                classificationSource: newSource
            )
            if let learnedToken {
                try dao.upsertUserRule(merchantToken: learnedToken, categoryId: newCategoryId)
            }
            try BalanceService.applyDelta(
                dao: dao,
                deltaCents: BalanceService.deltaForEdit(
                    oldType: transaction.txType,
                    oldAmountCents: transaction.amountCents,
                    newType: transaction.txType,
                    newAmountCents: amountCents
                )
            )
        }
        return UpdateOutcome(ok: true, error: nil, learnedToken: learnedToken)
    }

    /// 删除一笔交易；不存在返回 false（不报错）。删除成功则撤销该笔对余额的影响。
    @discardableResult
    public static func deleteTransaction(dao: LedgerDao, id: String) throws -> Bool {
        guard let existing = try dao.transaction(id) else { return false }
        return try dao.inTransaction {
            let deleted = try dao.deleteTransaction(id)
            if deleted {
                try BalanceService.applyDelta(
                    dao: dao,
                    deltaCents: -BalanceService.signedCents(txType: existing.txType, amountCents: existing.amountCents)
                )
            }
            return deleted
        }
    }

    /// 流水分页查询（日期闭区间 / 类目 / 类型筛选；每页 20；`tx_date DESC, id DESC`）。
    public static func listTransactions(
        dao: LedgerDao,
        start: LocalDate? = nil,
        end: LocalDate? = nil,
        categoryId: String? = nil,
        txType: TxType? = nil,
        page: Int = 1,
        pageSize: Int = 20
    ) throws -> TransactionPage {
        try dao.listTransactions(
            start: start,
            end: end,
            categoryId: categoryId,
            txType: txType,
            page: page,
            pageSize: pageSize
        )
    }

    /// 单笔交易详情；不存在返回 nil。
    public static func getTransaction(dao: LedgerDao, id: String) throws -> TransactionRecord? {
        try dao.transaction(id)
    }
}

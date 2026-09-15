// 确定性账务服务（iOS-2A：手动记账新增）。
//
// 口径严格对齐 Web `app/services/transaction.py:create_transaction` 与
// Android `core/transaction/TransactionService.createTransaction`：
// - `manual`：类目由调用方给出（必填），来源一律 `manual`；
// - `auto`：入库前先跑规则分类；命中（有类目且未标记未分类）→ 用命中类目与来源；
//   未命中 → **必须**由调用方给出兜底类目，否则报错（绝不静默错分类），兜底时来源记 `manual`；
// - `sourceOverride`：调用方显式指定最终来源（枚举由类型保证合法，与 Android 一致）；
// - 校验顺序与基准一致：自动分类/兜底 → 来源覆盖 → 类目必填 → 金额(整数分 > 0) → 叶子/kind 校验 → 入库。
//
// 本批只做"新增"闭环（输入 → 校验 → 服务 → SQLite）。编辑/删除/列表/余额联动属 iOS-2B，未实现。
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
        return try dao.insertTransaction(
            txType: txType,
            amountCents: amountCents,
            categoryId: leaf.id,
            txDate: txDate,
            remark: remark,
            payMethod: payMethod,
            classificationSource: source
        )
    }
}

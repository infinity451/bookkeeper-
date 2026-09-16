// AI 记账编排（本地解析优先 + 远端只给候选 + 用户确认后经确定性核心落账）。
//
// 口径（与 Web/Android 一致，不新增 AI 决策规则）：
// - 金额：`NaturalLanguageAmountParser`（唯一权威，AI 不得生成/修改金额）；
// - 日期：`DateParser`（唯一；歧义 → 必须澄清）；
// - 方向：规则命中优先；否则 `AiDirectionDetector` 启发（仅建议）；
// - 分类：规则命中（builtin_rule/user_rule）直接用；未命中才问远端，**远端建议必须能在冻结树里定位**，
//   定位不到的一律丢弃（宁可未分类，也不错分类）；
// - 任何状态都不写库；只有 `confirm` 才调用 `TransactionService.createTransaction`（走全部确定性校验）。
import Foundation

public enum AiEntryService {

    public static let maxTextLength = 200   // 与 Web `gateway.MAX_TEXT_LENGTH` 同量级约束（超长 → bad_request）

    /// 解析一句话 → 候选状态（**不落库**）。`client` 为 nil 时只用本地规则（不触网）。
    public static func resolve(
        text: String,
        today: LocalDate,
        catalog: CategoryCatalog,
        rules: [BuiltinRule],
        userRules: [UserRuleMatch],
        client: AiSuggestionClient?
    ) -> AiParseState {
        let trimmed = text.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else {
            return AiParseState(status: .error, need: nil, txType: .expense, amountCents: nil,
                                txDate: nil, dateNote: nil, remark: "", merchant: nil, candidates: [],
                                errorCode: AiErrorCode.emptyText.rawValue, error: "text 不能为空", remoteUsed: false)
        }
        guard trimmed.count <= maxTextLength else {
            return AiParseState(status: .error, need: nil, txType: .expense, amountCents: nil,
                                txDate: nil, dateNote: nil, remark: trimmed, merchant: nil, candidates: [],
                                errorCode: AiErrorCode.badRequest.rawValue,
                                error: "text 过长（上限 \(maxTextLength) 字）", remoteUsed: false)
        }

        // 1) 金额与日期：只有本地确定性解析说了算。
        let amountCents = NaturalLanguageAmountParser.parseAmountFromText(trimmed)
        let dateResult = DateParser.parse(trimmed, today: today)

        // 2) 方向与（可能的）规则分类：规则命中时不问远端。
        let expenseClassification = Classify.classify(
            catalog: catalog, rules: rules, userRules: userRules,
            remark: trimmed, amountCents: amountCents ?? 0, txType: .expense
        )
        let ruleHit = expenseClassification.categoryId != nil && !expenseClassification.isUnclassified
        let txType: TxType = ruleHit ? .expense : AiDirectionDetector.detect(trimmed)

        var candidates: [AiCandidate] = []
        if ruleHit, let categoryId = expenseClassification.categoryId {
            candidates.append(
                AiCandidate(categoryId: categoryId, categoryPath: catalog.pathOf(categoryId),
                            source: expenseClassification.source, isDefault: false)
            )
        }

        var merchant: String? = ruleHit ? Classify.detectMerchant(rules: rules, remark: trimmed) : nil
        var errorCode: String?
        var errorMessage: String?
        var remoteUsed = false

        // 3) 未命中且金额已确定 → 问远端要候选（金额都没定就先让用户补金额，避免无谓请求）。
        if !ruleHit, amountCents != nil {
            if let client {
                remoteUsed = true
                do {
                    let response = try client.suggest(text: trimmed, kind: txType.categoryKind)
                    merchant = merchant ?? response.merchant
                    candidates.append(contentsOf: validatedCandidates(response.suggestions, catalog: catalog, kind: txType.categoryKind))
                } catch let aiError as AiError {
                    errorCode = aiError.code.rawValue
                    errorMessage = aiError.message
                } catch {
                    errorCode = AiErrorCode.badResponse.rawValue
                    errorMessage = "AI 调用失败：\(error)"
                }
            }
        }

        // 4) 兜底候选（未分类 → 对应方向的"其他"叶子，由确认时显式记 unclassified）。
        if let fallback = try? TransactionService.fallbackLeaf(catalog: catalog, txType: txType) {
            candidates.append(
                AiCandidate(categoryId: nil, categoryPath: catalog.pathOf(fallback.id),
                            source: .unclassified, isDefault: true, isUnclassified: true)
            )
        }

        // 5) 三态与需要澄清的项。
        let need: AiNeed?
        let status: AiStatus
        if amountCents == nil {
            need = .amount
            status = .confirm
        } else if dateResult.ambiguous {
            need = .date
            status = .confirm
        } else if candidates.isEmpty {
            need = .category
            status = .confirm
        } else if errorCode != nil {
            need = nil
            status = .error
        } else {
            need = nil
            status = .success
        }

        return AiParseState(
            status: status,
            need: need,
            txType: txType,
            amountCents: amountCents,
            // 无日期词 → 默认今天（对齐 Web `parse_date_from_text` docstring 与 Android `dateResult.date ?: today()`）；
            // 日期歧义 → 只给 need date，**不得**回落今天。
            txDate: dateResult.ambiguous ? nil : (dateResult.date ?? today),
            dateNote: dateResult.ambiguous
                ? "日期无法唯一确定，请补充"
                : (dateResult.date == nil ? "默认今天（可修改）" : nil),
            remark: trimmed,
            merchant: merchant,
            candidates: candidates,
            errorCode: errorCode,
            error: errorMessage,
            remoteUsed: remoteUsed
        )
    }

    /// 用户确认 → 交给确定性核心落账（金额/类目/方向等全部走既有校验）。
    ///
    /// `selection.source` 直接作为落库来源（规则命中→对应规则来源；AI 候选→manual；未分类→unclassified），
    /// 与 Web `create_transaction(source_override=...)` 的口径一致。
    public static func confirm(
        state: AiParseState,
        selection: AiCandidate,
        payMethod: PayMethod,
        dao: LedgerDao,
        catalog: CategoryCatalog,
        rules: [BuiltinRule],
        userRules: [UserRuleMatch]
    ) -> AiConfirmResult {
        guard let amountCents = state.amountCents else {
            return AiConfirmResult(ok: false, errorCode: AiNeed.amount.rawValue,
                                   error: "金额未确定，请先补充金额", transactionId: nil)
        }
        // 日期未确定（歧义）→ 必须澄清；**绝不**用占位日期（曾为 1970-01-01）落账（对齐 Android `missing_date`）。
        guard let txDate = state.txDate else {
            return AiConfirmResult(ok: false, errorCode: AiNeed.date.rawValue,
                                   error: "日期未确定，请补充日期后重试", transactionId: nil)
        }
        var fallbackCategoryId: String?
        if selection.categoryId == nil {
            do {
                fallbackCategoryId = try TransactionService.fallbackLeaf(catalog: catalog, txType: state.txType).id
            } catch {
                return AiConfirmResult(ok: false, errorCode: AiErrorCode.badResponse.rawValue,
                                       error: ErrorText.describe(error), transactionId: nil)
            }
        }
        do {
            let id = try TransactionService.createTransaction(
                dao: dao,
                catalog: catalog,
                rules: rules,
                userRules: userRules,
                amountCents: amountCents,
                txType: state.txType,
                txDate: txDate,
                remark: state.remark,
                classificationMethod: .manual,
                categoryId: selection.categoryId ?? fallbackCategoryId,
                sourceOverride: selection.source,
                payMethod: payMethod
            )
            return AiConfirmResult(ok: true, errorCode: nil, error: nil, transactionId: id)
        } catch {
            return AiConfirmResult(ok: false, errorCode: AiErrorCode.badRequest.rawValue,
                                   error: ErrorText.describe(error), transactionId: nil)
        }
    }

    /// 远端建议 → 候选：必须能在冻结树里定位且 kind 匹配，否则丢弃（宁缺勿错）。
    private static func validatedCandidates(
        _ suggestions: [String],
        catalog: CategoryCatalog,
        kind: CategoryKind
    ) -> [AiCandidate] {
        suggestions.compactMap { path in
            guard let leaf = catalog.leafByPath(path), leaf.kind == kind else { return nil }
            return AiCandidate(categoryId: leaf.id, categoryPath: catalog.pathOf(leaf.id),
                               source: .manual, isDefault: false)
        }
    }
}

/// 领域错误的用户可读文案（Core 内共用；App 侧 `ErrorPresenter` 复用同一映射）。
public enum ErrorText {

    public static func describe(_ error: Error) -> String {
        switch error {
        case TransactionServiceError.invalidAmount: return "金额必须为大于 0 的整数（分）"
        case TransactionServiceError.categoryRequired: return "必须选择叶子类目"
        case TransactionServiceError.autoClassificationNeedsFallback: return "自动分类未命中，请补选类目或确认归'其他'"
        case TransactionServiceError.transactionNotFound: return "交易不存在"
        case TransactionServiceError.fallbackCategoryMissing: return "缺少兜底类目（预置数据异常）"
        case LedgerValidationError.categoryNotFound: return "类目不存在"
        case LedgerValidationError.notLeaf: return "必须选择叶子类目（二级类目）"
        case LedgerValidationError.kindMismatch: return "类目类型与交易类型不一致"
        case let aiError as AiError: return aiError.message
        default: return "操作失败：\(error)"
        }
    }
}

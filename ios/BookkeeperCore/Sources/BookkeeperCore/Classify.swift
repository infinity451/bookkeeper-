// 规则分类引擎（对齐 Web `app/services/classify.py` 与 Android `core/classify/Classify.kt`）。
//
// 冻结口径（逐条与基准一致，不新增规则）：
// - 优先级：user_rule > builtin_rule；
// - builtin 内"更长关键词优先"；等长且命中**不同类目** → 未分类（不随机挑一个）；
// - 收入（income）不经规则引擎：source=unclassified、is_unclassified=false（语义 = 引擎未处理收入）；
// - 备注归一化后为空 → unclassified(is_unclassified=true)；
// - 金额不参与分类（参数与 Web/Android 签名一致，为将来扩展预留）。
//
// 说明：user_rule 分支按冻结契约实现（与 Android `Classify.classify` 同签名、同优先级），
// 其金标分组 `classify_user_rules` 属后续批次，故本批未为该分支新增用例。
import Foundation

/// user_rule 匹配输入（token 唯一；分类结果只依赖 token 与目标类目）。
public struct UserRuleMatch: Sendable, Equatable {
    public let merchantToken: String
    public let categoryId: String

    public init(merchantToken: String, categoryId: String) {
        self.merchantToken = merchantToken
        self.categoryId = categoryId
    }
}

public enum Classify {

    /// 与 Web `classify.normalize` 同一实现（归一化只保留一份，避免出现两套判定）。
    public static func normalize(_ text: String?) -> String {
        Normalizer.normalize(text)
    }

    /// 按备注对交易做规则分类（公共契约签名与返回结构与 Web/Android 一致）。
    public static func classify(
        catalog: CategoryCatalog,
        rules: [BuiltinRule],
        userRules: [UserRuleMatch],
        remark: String?,
        amountCents: Cents,
        txType: TxType
    ) -> ClassificationResult {
        // 金额为将来扩展预留：当前规则仅基于备注（Web docstring 的冻结节矩）。
        _ = amountCents

        if txType == .income {
            return unclassified(isUnclassified: false)
        }

        let norm = normalize(remark)
        if norm.isEmpty {
            return unclassified(isUnclassified: true)
        }

        if let match = matchUserRule(userRules, norm: norm) {
            return ClassificationResult(
                categoryId: match.categoryId,
                hitRule: match.hitRule,
                source: .userRule,
                isUnclassified: false
            )
        }

        if let match = matchBuiltin(catalog: catalog, rules: rules, norm: norm) {
            return ClassificationResult(
                categoryId: match.categoryId,
                hitRule: match.hitRule,
                source: .builtinRule,
                isUnclassified: false
            )
        }

        return unclassified(isUnclassified: true)
    }

    /// 从备注识别命中的内置商户名（纠错学习的"可识别商户"判定，防误学）。
    ///
    /// 返回命中关键词中**最长**者对应的 `merchant`；多个等长关键词命中**不同商户** → nil（不猜）；无命中 → nil。
    /// 口径与 Web `classify.detect_merchant` / Android `Classify.detectMerchant` 一致：
    /// 只看"关键词 → merchant"，**不做类目解析**（也不涉及 txType / 金额）。
    public static func detectMerchant(rules: [BuiltinRule], remark: String?) -> String? {
        let norm = normalize(remark)
        if norm.isEmpty { return nil }

        var hits: [(keyword: String, merchant: String)] = []
        for rule in rules {
            for keyword in rule.keywords {
                let normalizedKeyword = normalize(keyword)
                if !normalizedKeyword.isEmpty, norm.contains(normalizedKeyword) {
                    hits.append((normalizedKeyword, rule.merchant))
                }
            }
        }

        guard let longest = hits.map({ keywordLength($0.keyword) }).max() else { return nil }
        let top = hits.filter { keywordLength($0.keyword) == longest }
        let merchants = Set(top.map { $0.merchant })
        return merchants.count == 1 ? top[0].merchant : nil
    }

    // MARK: - 内部

    private struct Match {
        let hitRule: String
        let categoryId: String
    }

    private static func unclassified(isUnclassified: Bool) -> ClassificationResult {
        ClassificationResult(
            categoryId: nil,
            hitRule: nil,
            source: .unclassified,
            isUnclassified: isUnclassified
        )
    }

    /// 用户纠错规则（最高优先级）：命中多条但目标类目不唯一 → 歧义，返回 nil（不随机）。
    private static func matchUserRule(_ userRules: [UserRuleMatch], norm: String) -> Match? {
        var matches: [Match] = []
        for rule in userRules {
            let token = normalize(rule.merchantToken)
            if !token.isEmpty, norm.contains(token) {
                matches.append(Match(hitRule: token, categoryId: rule.categoryId))
            }
        }
        guard !matches.isEmpty else { return nil }
        return uniqueCategory(matches)
    }

    /// 内置规则库：更长关键词优先；等长命中不同类目 → 歧义，返回 nil（不随机）。
    private static func matchBuiltin(catalog: CategoryCatalog, rules: [BuiltinRule], norm: String) -> Match? {
        var matches: [Match] = []
        for rule in rules {
            guard rule.categoryPath.count == 2,
                  let leaf = catalog.leafByName(top: rule.categoryPath[0], leaf: rule.categoryPath[1])
            else { continue }
            for keyword in rule.keywords {
                let normalizedKeyword = normalize(keyword)
                if !normalizedKeyword.isEmpty, norm.contains(normalizedKeyword) {
                    matches.append(Match(hitRule: normalizedKeyword, categoryId: leaf.id))
                }
            }
        }
        guard let longest = matches.map({ keywordLength($0.hitRule) }).max() else { return nil }
        return uniqueCategory(matches.filter { keywordLength($0.hitRule) == longest })
    }

    /// 目标类目唯一才返回（否则视为歧义）。
    private static func uniqueCategory(_ matches: [Match]) -> Match? {
        guard let first = matches.first else { return nil }
        let categoryIds = Set(matches.map { $0.categoryId })
        return categoryIds.count == 1 ? first : nil
    }

    /// 关键词长度口径 = **Unicode 码点数**：冻结基准（Web）用的是 Python `len()`，
    /// 不能用 Swift 的 `String.count`（字形簇）代替，否则组合字符/emoji 的优先级判定会与基准分叉。
    private static func keywordLength(_ keyword: String) -> Int {
        keyword.unicodeScalars.count
    }
}

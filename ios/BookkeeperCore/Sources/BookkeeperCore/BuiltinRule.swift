// 内置规则库（Stage 1.3 冻结）：由包内 `Resources/builtin_rules.json` **只读**加载，不得手工修改。
//
// 该 JSON 由 `tests/self/stage6_crossend_export.py` 从 Web `app/services/classify.py:BUILTIN_RULES`
// 机器生成（携带源文件 SHA-256），与 Android `assets/builtin_rules.json` 为同一份冻结资产
// （由 `FrozenAssetIntegrityTests` 断言字节一致）。
import Foundation

/// 内置规则（字段与 Web `BUILTIN_RULES` 条目一一对应）。
public struct BuiltinRule: Sendable, Equatable {
    public let merchant: String
    public let keywords: [String]
    public let categoryPath: [String]

    public init(merchant: String, keywords: [String], categoryPath: [String]) {
        self.merchant = merchant
        self.keywords = keywords
        self.categoryPath = categoryPath
    }
}

public enum BuiltinRuleError: Error, Equatable {
    case resourceMissing
    case malformed(message: String)
}

public enum BuiltinRuleRepository {

    /// 加载冻结规则库（保持资产内的**原始顺序**：分类的"更长关键词优先/等长歧义"依赖它）。
    /// 资源缺失或字段不符一律抛错——冻结资产不允许"读不到就跳过"。
    public static func load() throws -> [BuiltinRule] {
        let root = try loadRoot()
        guard let rawRules = root["rules"] as? [[String: Any]] else {
            throw BuiltinRuleError.malformed(message: "规则资产缺少 rules 数组")
        }
        return try rawRules.enumerated().map { index, item in
            guard let merchant = item["merchant"] as? String,
                  let keywords = item["keywords"] as? [String],
                  let path = item["category_path"] as? [String]
            else {
                throw BuiltinRuleError.malformed(message: "第 \(index) 条规则字段缺失或类型不符")
            }
            return BuiltinRule(merchant: merchant, keywords: keywords, categoryPath: path)
        }
    }

    /// 规则资产 `_meta.source_sha256`（来源 Web `classify.py` 的哈希，仅供溯源核对）。
    public static func sourceSha256() throws -> String {
        let root = try loadRoot()
        guard let meta = root["_meta"] as? [String: Any],
              let hash = meta["source_sha256"] as? String
        else {
            throw BuiltinRuleError.malformed(message: "规则资产缺少 _meta.source_sha256")
        }
        return hash
    }

    private static func loadRoot() throws -> [String: Any] {
        guard let url = BookkeeperResources.builtinRulesURL else {
            throw BuiltinRuleError.resourceMissing
        }
        let data = try Data(contentsOf: url)
        guard let root = try JSONSerialization.jsonObject(with: data) as? [String: Any] else {
            throw BuiltinRuleError.malformed(message: "规则资产不是 JSON 对象")
        }
        return root
    }
}

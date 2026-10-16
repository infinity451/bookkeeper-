// 跨端金标消费器（测试侧，只读）：按分组读取仓库内冻结的 `golden.json`，提供取值访问与逐条比对留证。
//
// 纪律：
// - 金标是**基准**：只读引用（经 `RepoPaths`，不复制、不改写、不重新生成），失败即报、不放宽断言；
// - 缺分组 / 类型不符 / 缺字段一律**抛错**，不静默跳过（"读不到就当通过"是伪造证据）；
// - 服务 1b 全部分组（normalize / amount_form / amount_nl / date / classify / …），不是一次性脚本。
import Foundation
import XCTest

enum GoldenError: Error, CustomStringConvertible {
    case malformedGolden(path: String)
    case missingGroup(group: String)
    case groupIsNotArray(group: String)
    case missingField(group: String, index: Int, field: String)
    case wrongType(group: String, index: Int, field: String, expected: String)
    case unresolvableReference(group: String, index: Int, field: String, value: String)

    var description: String {
        switch self {
        case .malformedGolden(let path):
            return "金标不是 JSON 对象：\(path)"
        case .missingGroup(let group):
            return "冻结金标缺少分组：\(group)"
        case .groupIsNotArray(let group):
            return "冻结金标分组不是用例数组：\(group)"
        case .missingField(let group, let index, let field):
            return "冻结金标 \(group)[\(index)] 缺少字段：\(field)"
        case .wrongType(let group, let index, let field, let expected):
            return "冻结金标 \(group)[\(index)].\(field) 类型不符，期望：\(expected)"
        case .unresolvableReference(let group, let index, let field, let value):
            return "冻结金标 \(group)[\(index)].\(field) 引用的对象无法定位：\(value)"
        }
    }
}

enum GoldenFixtures {

    /// 主金标（由 Web 冻结实现机器生成，见 `docs/notes/STAGE6-CROSSEND-VALIDATION-BOUNDARY.md`）。
    static let mainGoldenPath = "android/app/src/test/resources/crossend/golden.json"

    /// 手动记账/导入金标（冻结资产，见同一份边界文档）。
    static let manualGoldenPath = "android/app/src/test/resources/crossend/import/golden_manual.json"

    static func mainGolden() throws -> [String: Any] {
        try golden(at: mainGoldenPath)
    }

    /// 读取任意冻结金标文件（只读引用，不复制、不改写）。
    static func golden(at path: String) throws -> [String: Any] {
        let data = try RepoPaths.data(path)
        guard let object = try JSONSerialization.jsonObject(with: data) as? [String: Any] else {
            throw GoldenError.malformedGolden(path: path)
        }
        return object
    }

    /// 读取一个分组（每个用例是一个 JSON 对象）。
    static func cases(_ group: String) throws -> [[String: Any]] {
        try cases(group, from: mainGoldenPath)
    }

    /// 读取指定金标文件里的分组（例如 `golden_manual.json` 的 `create`）。
    static func cases(_ group: String, from path: String) throws -> [[String: Any]] {
        let golden = try golden(at: path)
        return try cases(group, in: golden, qualifiedName: group)
    }

    /// 读取**嵌套**分组（例如 `golden_manual.json` 的 `manual.create`）：
    /// 该金标的分组挂在 `manual` 之下，与 Android `golden("golden_manual.json").getJSONObject("manual")` 同寻址。
    static func cases(_ group: String, in parent: String, from path: String) throws -> [[String: Any]] {
        let golden = try golden(at: path)
        guard let parentObject = golden[parent] as? [String: Any] else {
            throw GoldenError.missingGroup(group: parent)
        }
        return try cases(group, in: parentObject, qualifiedName: "\(parent).\(group)")
    }

    private static func cases(
        _ group: String,
        in container: [String: Any],
        qualifiedName: String
    ) throws -> [[String: Any]] {
        guard let raw = container[group] else { throw GoldenError.missingGroup(group: qualifiedName) }
        guard let list = raw as? [[String: Any]] else {
            throw GoldenError.groupIsNotArray(group: qualifiedName)
        }
        return list
    }

    // MARK: - 取值访问（类型不符即抛错，不做隐式转换）

    static func string(_ item: [String: Any], _ field: String, group: String, index: Int) throws -> String {
        let rawValue = try raw(item, field, group: group, index: index)
        guard let value = rawValue as? String else {
            throw GoldenError.wrongType(group: group, index: index, field: field, expected: "string")
        }
        return value
    }

    static func bool(_ item: [String: Any], _ field: String, group: String, index: Int) throws -> Bool {
        let rawValue = try raw(item, field, group: group, index: index)
        guard let number = rawValue as? NSNumber else {
            throw GoldenError.wrongType(group: group, index: index, field: field, expected: "bool")
        }
        return number.boolValue
    }

    static func double(_ item: [String: Any], _ field: String, group: String, index: Int) throws -> Double {
        let rawValue = try raw(item, field, group: group, index: index)
        guard let number = rawValue as? NSNumber else {
            throw GoldenError.wrongType(group: group, index: index, field: field, expected: "number")
        }
        return number.doubleValue
    }

    static func int64(_ item: [String: Any], _ field: String, group: String, index: Int) throws -> Int64 {
        guard let value = try int64Optional(item, field, group: group, index: index) else {
            throw GoldenError.wrongType(group: group, index: index, field: field, expected: "非 null 整数")
        }
        return value
    }

    /// 可空字符串（金标里 `null` = 该场景无该值，例如 `date` 分组里"无日期/歧义"）。
    static func stringOrNull(_ item: [String: Any], _ field: String, group: String, index: Int) throws -> String? {
        let rawValue = try raw(item, field, group: group, index: index)
        if rawValue is NSNull { return nil }
        guard let value = rawValue as? String else {
            throw GoldenError.wrongType(group: group, index: index, field: field, expected: "string 或 null")
        }
        return value
    }

    /// 嵌套对象（例如 `classify` 分组的 `expected`）。
    static func object(_ item: [String: Any], _ field: String, group: String, index: Int) throws -> [String: Any] {
        let rawValue = try raw(item, field, group: group, index: index)
        guard let value = rawValue as? [String: Any] else {
            throw GoldenError.wrongType(group: group, index: index, field: field, expected: "object")
        }
        return value
    }

    /// 嵌套对象数组（例如 `classify_user_rules` 分组的 `user_rules`）。
    static func objects(_ item: [String: Any], _ field: String, group: String, index: Int) throws -> [[String: Any]] {
        let rawValue = try raw(item, field, group: group, index: index)
        guard let value = rawValue as? [[String: Any]] else {
            throw GoldenError.wrongType(group: group, index: index, field: field, expected: "object 数组")
        }
        return value
    }

    /// 布尔数组（例如 `dedupe` 分组的 `flags`）。
    static func bools(_ item: [String: Any], _ field: String, group: String, index: Int) throws -> [Bool] {
        let rawValue = try raw(item, field, group: group, index: index)
        guard let array = rawValue as? [Any] else {
            throw GoldenError.wrongType(group: group, index: index, field: field, expected: "bool 数组")
        }
        return try array.map { element in
            guard let number = element as? NSNumber else {
                throw GoldenError.wrongType(group: group, index: index, field: field, expected: "bool 数组")
            }
            return number.boolValue
        }
    }

    /// 可空整数（金标里 `null` = 该场景无期望值，例如 `amount_form` 的"应当拒绝"）。
    static func int64Optional(_ item: [String: Any], _ field: String, group: String, index: Int) throws -> Int64? {
        let value = try raw(item, field, group: group, index: index)
        if value is NSNull { return nil }
        guard let number = value as? NSNumber else {
            throw GoldenError.wrongType(group: group, index: index, field: field, expected: "整数或 null")
        }
        return number.int64Value
    }

    static func isNull(_ item: [String: Any], _ field: String) -> Bool {
        guard let value = item[field] else { return true }
        return value is NSNull
    }

    private static func raw(_ item: [String: Any], _ field: String, group: String, index: Int) throws -> Any {
        guard let value = item[field] else {
            throw GoldenError.missingField(group: group, index: index, field: field)
        }
        return value
    }
}

/// 逐条比对收集器：累积全部差异后一次性报告（避免只看到第一条），并确保确实比对过用例。
struct GoldenComparison {

    let group: String
    private var mismatches: [String] = []
    private(set) var compared = 0

    init(group: String) {
        self.group = group
    }

    /// 记录一条"基准 vs iOS 实际"；相等只计数，不等则留证。
    ///
    /// `expected` / `actual` 必须是**同一套口径**的规范化结果（两侧格式必须对称），否则会把"结果一致但措辞不同"
    /// 误判为不一致（1b 第一批 amount_form 曾因此在 27/27 全对的日志下报 `27 != 0`）。
    /// 人类可读的补充说明放 `detail`，只在确实不一致时打印。
    mutating func expect(_ label: String, expected: String, actual: String, detail: String? = nil) {
        compared += 1
        if expected != actual {
            var entry = "- \(label)\n    基准: \(expected)\n    iOS : \(actual)"
            if let detail { entry += "\n    明细: \(detail)" }
            mismatches.append(entry)
        }
    }

    /// 全部用例逐条相等才算通过（不放宽断言、不修基准、不跳过）。
    func assertAllMatched(_ context: String, file: StaticString = #filePath, line: UInt = #line) {
        XCTAssertGreaterThan(compared, 0, "\(context)：未比对任何用例（分组 \(group) 可能为空）", file: file, line: line)
        XCTAssertEqual(
            mismatches.count, 0,
            "\(context)：\(mismatches.count)/\(compared) 条与冻结金标（分组 \(group)）不一致\n"
                + mismatches.joined(separator: "\n"),
            file: file, line: line
        )
    }
}

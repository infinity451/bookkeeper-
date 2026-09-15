// 分类链路的跨端一致性（现有：归一化 normalize、规则分类 classify；后续批次在同一文件追加
// classify_keywords / classify_user_rules / detect_merchant，对应 Android `CrossEndClassifyTest`）。
import XCTest
@testable import BookkeeperCore

final class CrossEndClassifyTests: XCTestCase {

    /// 归一化：`Normalizer.normalize` 与 Web `classify.py:normalize` 逐条相等。
    func testNormalizeMatchesWeb() throws {
        let group = "normalize"
        let cases = try GoldenFixtures.cases(group)
        XCTAssertEqual(cases.count, 5, "冻结金标 \(group) 用例数应为 5")

        var comparison = GoldenComparison(group: group)
        for (index, item) in cases.enumerated() {
            let input = try GoldenFixtures.string(item, "input", group: group, index: index)
            let expected = try GoldenFixtures.string(item, "expected", group: group, index: index)
            let actual = Normalizer.normalize(input)
            comparison.expect(
                "\(group)[\(index)] 输入=\(visible(input))",
                expected: visible(expected),
                actual: visible(actual)
            )
        }
        comparison.assertAllMatched("归一化（\(group)）")
    }

    /// 规则分类：`Classify.classify` 与 Web `classify._classify` 逐条相等
    /// （含收入契约、空备注、规则命中、更长关键词优先、等长歧义→未分类）。
    func testClassifyCasesMatchWeb() throws {
        let group = "classify"
        let cases = try GoldenFixtures.cases(group)
        XCTAssertEqual(cases.count, 92, "冻结金标 \(group) 用例数应为 92")

        let catalog = CategoryCatalog.fromSeed()
        let rules = try BuiltinRuleRepository.load()

        var comparison = GoldenComparison(group: group)
        for (index, item) in cases.enumerated() {
            let id = try GoldenFixtures.string(item, "id", group: group, index: index)
            let remark = try GoldenFixtures.string(item, "remark", group: group, index: index)
            let txTypeWire = try GoldenFixtures.string(item, "tx_type", group: group, index: index)
            let txType = try XCTUnwrap(
                TxType(rawValue: txTypeWire),
                "金标 \(group)[\(index)] tx_type 非法：\(txTypeWire)"
            )

            // 金标该组用例没有 user_rules 字段 → 空用户规则（与 Android `run(..., emptyList())` 一致）。
            let actual = Classify.classify(
                catalog: catalog,
                rules: rules,
                userRules: [],
                remark: remark,
                amountCents: 0,
                txType: txType
            )

            comparison.expect(
                "\(group)[\(index)] \(id) 备注=\(visible(remark)) 类型=\(txTypeWire)",
                expected: try expectedOutcome(item, group: group, index: index),
                actual: actualOutcome(actual, catalog: catalog)
            )
        }
        comparison.assertAllMatched("规则分类（\(group)）")
    }

    /// 全量内置关键词扫描：172 个关键词 × {bare, context} 两种备注，逐条与 Web 金标相等
    /// （覆盖命中、更长关键词优先，以及 category_path / source / hit_rule / is_unclassified 四个字段）。
    func testAllBuiltinRuleKeywordsMatchWeb() throws {
        let group = "classify_keywords"
        let cases = try GoldenFixtures.cases(group)
        XCTAssertEqual(cases.count, 344, "冻结金标 \(group) 用例数应为 344")

        let catalog = CategoryCatalog.fromSeed()
        let rules = try BuiltinRuleRepository.load()

        var comparison = GoldenComparison(group: group)
        for (index, item) in cases.enumerated() {
            let keyword = try GoldenFixtures.string(item, "keyword", group: group, index: index)
            let style = try GoldenFixtures.string(item, "style", group: group, index: index)
            let remark = try GoldenFixtures.string(item, "remark", group: group, index: index)

            let actual = Classify.classify(
                catalog: catalog,
                rules: rules,
                userRules: [],
                remark: remark,
                amountCents: 0,
                txType: .expense
            )

            comparison.expect(
                "\(group)[\(index)] 关键词=\(visible(keyword)) 样式=\(style) 备注=\(visible(remark))",
                expected: try expectedOutcome(item, group: group, index: index),
                actual: actualOutcome(actual, catalog: catalog)
            )
        }
        comparison.assertAllMatched("内置关键词扫描（\(group)）")
    }

    // MARK: - 辅助

    /// 金标 `expected` → 与 iOS 实际**同一口径**的结果字符串（两个分类用例共用，避免两侧口径分叉）。
    private func expectedOutcome(_ item: [String: Any], group: String, index: Int) throws -> String {
        let expected = try GoldenFixtures.object(item, "expected", group: group, index: index)
        let path = try GoldenFixtures.stringOrNull(expected, "category_path", group: group, index: index)
        let source = try GoldenFixtures.string(expected, "source", group: group, index: index)
        let hitRule = try GoldenFixtures.stringOrNull(expected, "hit_rule", group: group, index: index)
        let unclassified = try GoldenFixtures.bool(expected, "is_unclassified", group: group, index: index)
        return outcome(path: path, source: source, hitRule: hitRule, unclassified: unclassified)
    }

    /// iOS 实际结果 → 同一口径字符串（类目一律用路径表达，与金标可比）。
    private func actualOutcome(_ result: ClassificationResult, catalog: CategoryCatalog) -> String {
        outcome(
            path: catalog.pathOf(result.categoryId),
            source: result.source.rawValue,
            hitRule: result.hitRule,
            unclassified: result.isUnclassified
        )
    }

    /// 两侧共用同一口径：类目路径 + 来源 + 命中关键词 + 未分类标志（避免措辞差异被误判）。
    private func outcome(path: String?, source: String, hitRule: String?, unclassified: Bool) -> String {
        "path=\(path ?? "nil") source=\(source) hit=\(hitRule ?? "nil") unclassified=\(unclassified)"
    }

    /// 让空串与前导/尾随空白在失败信息里可见（`「美团 」` 与 `「美团」` 必须能一眼区分）。
    private func visible(_ value: String) -> String {
        value.isEmpty ? "「」(空串)" : "「\(value)」"
    }
}

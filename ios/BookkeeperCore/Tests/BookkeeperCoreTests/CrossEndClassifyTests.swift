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

            let expected = try GoldenFixtures.object(item, "expected", group: group, index: index)
            let expectedPath = try GoldenFixtures.stringOrNull(expected, "category_path", group: group, index: index)
            let expectedSource = try GoldenFixtures.string(expected, "source", group: group, index: index)
            let expectedHitRule = try GoldenFixtures.stringOrNull(expected, "hit_rule", group: group, index: index)
            let expectedUnclassified = try GoldenFixtures.bool(expected, "is_unclassified", group: group, index: index)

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
                expected: outcome(path: expectedPath, source: expectedSource,
                                  hitRule: expectedHitRule, unclassified: expectedUnclassified),
                actual: outcome(path: catalog.pathOf(actual.categoryId), source: actual.source.rawValue,
                                hitRule: actual.hitRule, unclassified: actual.isUnclassified)
            )
        }
        comparison.assertAllMatched("规则分类（\(group)）")
    }

    // MARK: - 辅助

    /// 两侧共用同一口径：类目路径 + 来源 + 命中关键词 + 未分类标志（避免措辞差异被误判）。
    private func outcome(path: String?, source: String, hitRule: String?, unclassified: Bool) -> String {
        "path=\(path ?? "nil") source=\(source) hit=\(hitRule ?? "nil") unclassified=\(unclassified)"
    }

    /// 让空串与前导/尾随空白在失败信息里可见（`「美团 」` 与 `「美团」` 必须能一眼区分）。
    private func visible(_ value: String) -> String {
        value.isEmpty ? "「」(空串)" : "「\(value)」"
    }
}

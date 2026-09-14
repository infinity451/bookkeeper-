// 分类链路的跨端一致性（本批仅归一化；后续批次在同一文件追加 classify / classify_keywords /
// classify_user_rules / detect_merchant，对应 Android `CrossEndClassifyTest`）。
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

    // MARK: - 辅助

    /// 让空串与前导/尾随空白在失败信息里可见（`「美团 」` 与 `「美团」` 必须能一眼区分）。
    private func visible(_ value: String) -> String {
        value.isEmpty ? "「」(空串)" : "「\(value)」"
    }
}

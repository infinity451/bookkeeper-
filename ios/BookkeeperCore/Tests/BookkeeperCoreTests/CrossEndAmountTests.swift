// 金额跨端一致性：表单解析（Web `amount.py`）与自然语言解析（Web `llm.py`）逐条与冻结金标相等。
// 对应 Android `CrossEndAmountTest`，金标分组 `amount_form`(27) 与 `amount_nl`(29)。
import XCTest
@testable import BookkeeperCore

final class CrossEndAmountTests: XCTestCase {

    /// 表单金额：`AmountParser.parse` 与 Web `parse_amount_to_cents` 逐条相等（含全部拒绝路径）。
    func testFormAmountMatchesWeb() throws {
        let group = "amount_form"
        let cases = try GoldenFixtures.cases(group)
        XCTAssertEqual(cases.count, 27, "冻结金标 \(group) 用例数应为 27")

        var comparison = GoldenComparison(group: group)
        for (index, item) in cases.enumerated() {
            let valueType = try GoldenFixtures.string(item, "value_type", group: group, index: index)
            let expectsError = try GoldenFixtures.bool(item, "error", group: group, index: index)
            let expectedCents = try GoldenFixtures.int64Optional(item, "cents", group: group, index: index)
            let input = try amountInput(valueType, item: item, group: group, index: index)
            let label = "\(group)[\(index)] \(valueType)=\(describe(item["value"]))"
            let expectedText = expectsError ? "拒绝" : "\(expectedCents.map { "\($0) 分" } ?? "—")"

            do {
                let actual = try AmountParser.parse(input)
                comparison.expect(label, expected: expectedText, actual: "接受 → \(actual) 分")
            } catch {
                comparison.expect(label, expected: expectedText, actual: "拒绝（\(error)）")
            }
        }
        comparison.assertAllMatched("表单金额（\(group)）")
    }

    /// 自然语言金额：仅"恰一个唯一金额"才返回分，其余一律 nil（澄清，不猜）。
    func testNaturalLanguageAmountMatchesWeb() throws {
        let group = "amount_nl"
        let cases = try GoldenFixtures.cases(group)
        XCTAssertEqual(cases.count, 29, "冻结金标 \(group) 用例数应为 29")

        var comparison = GoldenComparison(group: group)
        for (index, item) in cases.enumerated() {
            let input = try GoldenFixtures.string(item, "input", group: group, index: index)
            let expected = try GoldenFixtures.int64Optional(item, "cents", group: group, index: index)
            let actual = NaturalLanguageAmountParser.parseAmountFromText(input)
            comparison.expect(
                "\(group)[\(index)] 输入=「\(input)」",
                expected: expected.map { "\($0) 分" } ?? "nil（澄清）",
                actual: actual.map { "\($0) 分" } ?? "nil（澄清）"
            )
        }
        comparison.assertAllMatched("自然语言金额（\(group)）")
    }

    // MARK: - 辅助

    private func amountInput(_ type: String, item: [String: Any], group: String, index: Int) throws -> AmountInput {
        switch type {
        case "str":
            return .text(try GoldenFixtures.string(item, "value", group: group, index: index))
        case "int":
            return .integer(try GoldenFixtures.int64(item, "value", group: group, index: index))
        case "double":
            return .decimal(try GoldenFixtures.double(item, "value", group: group, index: index))
        case "bool":
            return .boolean(try GoldenFixtures.bool(item, "value", group: group, index: index))
        case "null":
            return .none
        default:
            throw GoldenError.wrongType(group: group, index: index, field: "value_type",
                                        expected: "str/int/double/bool/null")
        }
    }

    private func describe(_ value: Any?) -> String {
        guard let value, !(value is NSNull) else { return "null" }
        if let text = value as? String { return "「\(text)」" }
        return "\(value)"
    }
}

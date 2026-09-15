// 日期跨端一致性：`DateParser.parse` 与 Web `llm.py:parse_date_from_text` 逐条相等。
// 对应 Android `CrossEndDateTest`，金标分组 `date`(37)；"今天"取自金标 `_meta.today`（不硬编码，避免与基准漂移）。
import XCTest
@testable import BookkeeperCore

final class CrossEndDateTests: XCTestCase {

    func testDateParsingMatchesWeb() throws {
        let group = "date"
        let cases = try GoldenFixtures.cases(group)
        XCTAssertEqual(cases.count, 37, "冻结金标 \(group) 用例数应为 37")

        // 金标由固定"今天"生成；这里读同一来源，保证两侧时间基准一致。
        let golden = try GoldenFixtures.mainGolden()
        let meta = try XCTUnwrap(golden["_meta"] as? [String: Any], "冻结金标缺少 _meta")
        let todayText = try XCTUnwrap(meta["today"] as? String, "冻结金标 _meta.today 缺失")
        let today = try XCTUnwrap(LocalDate(iso: todayText), "冻结金标 _meta.today 非法：\(todayText)")

        var comparison = GoldenComparison(group: group)
        for (index, item) in cases.enumerated() {
            let input = try GoldenFixtures.string(item, "input", group: group, index: index)
            let expectedDateText = try GoldenFixtures.stringOrNull(item, "date", group: group, index: index)
            let expectedAmbiguous = try GoldenFixtures.bool(item, "ambiguous", group: group, index: index)
            let expectedDate = expectedDateText.flatMap { LocalDate(iso: $0) }
            if expectedDateText != nil, expectedDate == nil {
                throw GoldenError.wrongType(group: group, index: index, field: "date", expected: "yyyy-MM-dd 或 null")
            }

            let actual = DateParser.parse(input, today: today)
            comparison.expect(
                "\(group)[\(index)] 输入=\(visible(input))",
                expected: outcome(date: expectedDate, ambiguous: expectedAmbiguous),
                actual: outcome(date: actual.date, ambiguous: actual.ambiguous)
            )
        }
        comparison.assertAllMatched("日期解析（\(group)）")
    }

    // MARK: - 辅助

    /// 两侧共用同一口径：日期 + 歧义标志（避免措辞差异被误判为不一致）。
    private func outcome(date: LocalDate?, ambiguous: Bool) -> String {
        "date=\(date.map { $0.description } ?? "nil") ambiguous=\(ambiguous)"
    }

    private func visible(_ value: String) -> String {
        value.isEmpty ? "「」(空串)" : "「\(value)」"
    }
}

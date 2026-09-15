// UI 层的映射工具测试：金额文本 ↔ 分、日期 ↔ LocalDate（纯函数，口径来自 Core）。
import XCTest
import BookkeeperCore
@testable import Bookkeeper

final class MapperTests: XCTestCase {

    func testAmountMapperUsesFrozenRules() {
        XCTAssertEqual(AmountInputMapper.cents(from: "12.34"), 1234)
        XCTAssertEqual(AmountInputMapper.cents(from: " 10 "), 1000)
        XCTAssertEqual(AmountInputMapper.cents(from: "１，２３４.５"), 123450, "全角与千分位按既有口径处理")
        XCTAssertNil(AmountInputMapper.cents(from: "1.234"))
        XCTAssertNil(AmountInputMapper.cents(from: "0"))
        XCTAssertNil(AmountInputMapper.cents(from: "-5"))
        XCTAssertNil(AmountInputMapper.cents(from: ""))
    }

    func testAmountDisplayFormatsCents() {
        XCTAssertEqual(AmountInputMapper.display(cents: 1234), "12.34")
        XCTAssertEqual(AmountInputMapper.display(cents: 5), "0.05")
        XCTAssertEqual(AmountInputMapper.display(cents: 0), "0.00")
        XCTAssertEqual(AmountInputMapper.display(cents: -5000), "-50.00")
    }

    func testDateMapperRoundTrip() {
        let localDate = LocalDate(year: 2026, month: 3, day: 15)
        let date = DateMapper.date(from: localDate)
        XCTAssertEqual(DateMapper.localDate(from: date), localDate)
        XCTAssertEqual(DateMapper.localDate(from: date).description, "2026-03-15")
    }

    func testErrorPresenterMapsDomainErrors() {
        XCTAssertEqual(
            ErrorPresenter.describe(TransactionServiceError.invalidAmount),
            "金额必须为大于 0 的整数（分）"
        )
        XCTAssertEqual(
            ErrorPresenter.describe(LedgerValidationError.kindMismatch),
            "类目类型与交易类型不一致"
        )
        XCTAssertEqual(
            ErrorPresenter.describe(TransactionServiceError.autoClassificationNeedsFallback),
            "自动分类未命中，请补选类目或确认归'其他'"
        )
    }
}

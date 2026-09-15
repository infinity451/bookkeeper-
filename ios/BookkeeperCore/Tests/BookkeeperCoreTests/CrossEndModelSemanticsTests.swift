// 字段语义跨端一致性：枚举集合、金额形态、叶子类目/kind 校验逐项与 Web 金标相等。
// 对应 Android `CrossEndModelSemanticsTest`，金标分组 `model_semantics`(31)。
import XCTest
@testable import BookkeeperCore

final class CrossEndModelSemanticsTests: XCTestCase {

    private enum SemanticsError: Error, CustomStringConvertible {
        case unknownCheck(String)

        var description: String {
            switch self {
            case .unknownCheck(let check):
                return "未知的 check：\(check)（金标新增了未被本测试支持的检查项）"
            }
        }
    }

    func testModelSemanticsMatchWeb() throws {
        let group = "model_semantics"
        let cases = try GoldenFixtures.cases(group)
        XCTAssertEqual(cases.count, 31, "冻结金标 \(group) 用例数应为 31")

        let catalog = CategoryCatalog.fromSeed()

        var comparison = GoldenComparison(group: group)
        for (index, item) in cases.enumerated() {
            let check = try GoldenFixtures.string(item, "check", group: group, index: index)
            let expected = try GoldenFixtures.string(item, "expected", group: group, index: index)
            let actual = try outcome(check: check, item: item, catalog: catalog, group: group, index: index)
            comparison.expect(
                "\(group)[\(index)] check=\(check) \(label(item))",
                expected: expected,
                actual: actual
            )
        }
        comparison.assertAllMatched("字段语义（\(group)）")
    }

    // MARK: - 辅助

    /// 按检查项求值。未知 check 一律**抛错**（与 Android `error("未知 check")` 一致，不静默跳过用例）。
    private func outcome(
        check: String,
        item: [String: Any],
        catalog: CategoryCatalog,
        group: String,
        index: Int
    ) throws -> String {
        switch check {
        case "pay_method":
            return ok(LedgerValidators.isValidPayMethod(try GoldenFixtures.string(item, "value", group: group, index: index)))
        case "tx_type":
            return ok(LedgerValidators.isValidTxType(try GoldenFixtures.string(item, "value", group: group, index: index)))
        case "classification_source":
            return ok(LedgerValidators.isValidClassificationSource(
                try GoldenFixtures.string(item, "value", group: group, index: index)
            ))
        case "kind":
            return ok(LedgerValidators.isValidKind(try GoldenFixtures.string(item, "value", group: group, index: index)))
        case "amount":
            return ok(LedgerValidators.isValidAmount(try amountValue(item)))
        case "ensure_leaf":
            return try ensureLeafOutcome(item: item, catalog: catalog, group: group, index: index)
        default:
            throw SemanticsError.unknownCheck(check)
        }
    }

    /// 与基准的用例构造一致：带 `·` 的是"一级·二级"路径，否则按一级类目名定位；
    /// 定位不到 → error；定位到后由 `ensureLeaf` 判定（叶子 + kind 一致）。
    private func ensureLeafOutcome(
        item: [String: Any],
        catalog: CategoryCatalog,
        group: String,
        index: Int
    ) throws -> String {
        let path = try GoldenFixtures.string(item, "category_path", group: group, index: index)
        let txTypeWire = try GoldenFixtures.string(item, "tx_type", group: group, index: index)
        let txType = try XCTUnwrap(
            TxType(rawValue: txTypeWire),
            "金标 \(group)[\(index)] tx_type 非法：\(txTypeWire)"
        )
        let node = path.contains("·") ? catalog.leafByPath(path) : catalog.topByName(path)
        guard let node else { return "error" }
        return (try? LedgerValidators.ensureLeaf(catalog: catalog, categoryId: node.id, txType: txType)) != nil ? "ok" : "error"
    }

    /// 金标 `value` → 金额语义形态：只有 **JSON 整数形态** 算整数型（对应基准 `isinstance(amount, int)`），
    /// 小数（`1.5`）、字符串（`"100"`）、布尔、null 一律非整数型。
    /// 判定走 JSON 文本形态（`100` / `1.5` / `"100"` / `true`），不依赖 NSNumber 的内部类型标志。
    private func amountValue(_ item: [String: Any]) throws -> AmountFieldValue {
        guard let raw = item["value"], !(raw is NSNull) else { return .nonInteger }
        guard let data = try? JSONSerialization.data(withJSONObject: raw, options: [.fragmentsAllowed]),
              let text = String(data: data, encoding: .utf8)
        else { return .nonInteger }

        let digits = text.hasPrefix("-") ? text.dropFirst() : Substring(text)
        guard !digits.isEmpty,
              digits.allSatisfy({ $0.isASCII && $0.isNumber }),
              let cents = Cents(text)
        else { return .nonInteger }
        return .integer(cents)
    }

    private func ok(_ value: Bool) -> String {
        value ? "ok" : "error"
    }

    /// 失败信息里能一眼看出该条检查的取值（字符串加引号，避免 `"100"` 与 `100` 混淆）。
    private func label(_ item: [String: Any]) -> String {
        if let value = item["value"], !(value is NSNull) {
            if let text = value as? String { return "value=「\(text)」" }
            return "value=\(value)"
        }
        let path = (item["category_path"] as? String) ?? "?"
        let txType = (item["tx_type"] as? String) ?? "?"
        return "category_path=「\(path)」 tx_type=\(txType)"
    }
}

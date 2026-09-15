// 类目删除保护跨端一致性：与 Web `app/services/category.py:delete_category`
// 及 Android `LedgerDao.deleteCategory` 逐条相等（比较原因分类，不比较中文文案）。
// 对应 Android `CrossEndDeleteProtectionTest`，金标分组 `delete_protection`(7)。
//
// 每条用例使用**独立的全新 in-memory SQLite 库**（真实 schema v4 + 真实外键 + 真实 seed 91 类目）。
import XCTest
@testable import BookkeeperCore

final class CrossEndDeleteProtectionTests: XCTestCase {

    private enum ScenarioError: Error, CustomStringConvertible {
        case unknownScenario(String)
        case missingCategory(String)

        var description: String {
            switch self {
            case .unknownScenario(let id):
                return "未知的删除场景：\(id)（金标新增了本测试未支持的场景）"
            case .missingCategory(let path):
                return "预置类目缺失：\(path)"
            }
        }
    }

    func testDeleteProtectionMatchesWeb() throws {
        let group = "delete_protection"
        let cases = try GoldenFixtures.cases(group)
        XCTAssertEqual(cases.count, 7, "冻结金标 \(group) 用例数应为 7")

        let rules = try BuiltinRuleRepository.load()

        var comparison = GoldenComparison(group: group)
        for (index, item) in cases.enumerated() {
            let scenarioId = try GoldenFixtures.string(item, "id", group: group, index: index)
            let expected = try GoldenFixtures.object(item, "expected", group: group, index: index)
            let expectedOk = try GoldenFixtures.bool(expected, "ok", group: group, index: index)
            let expectedReason = try GoldenFixtures.string(expected, "reason", group: group, index: index)

            // 每个场景独立干净库：不设 setUp 共享状态，避免跨场景污染。
            let store = try LedgerStore(path: ":memory:")
            defer { store.close() }
            let dao = LedgerDao(store: store)
            let catalog = try dao.catalog()

            let targetId = try makeTarget(scenarioId: scenarioId, dao: dao, catalog: catalog)
            let actual = try dao.deleteCategory(targetId, rules: rules)

            comparison.expect(
                "\(group)[\(index)] \(scenarioId)",
                expected: "ok=\(expectedOk) reason=\(expectedReason)",
                actual: "ok=\(actual.ok) reason=\(actual.reason.rawValue)"
            )
        }
        comparison.assertAllMatched("类目删除保护（\(group)）")
    }

    // MARK: - 场景构造（与 Android 测试逐一对应）

    /// 按场景准备库内状态，并返回待删除的类目 id。
    private func makeTarget(scenarioId: String, dao: LedgerDao, catalog: CategoryCatalog) throws -> String {
        switch scenarioId {
        case "is_system":
            return try leaf("其他收入·其他", catalog).id
        case "non_leaf":
            return try top("餐饮", catalog).id
        case "referenced_by_transaction":
            let target = try leaf("餐饮·三餐", catalog)
            try dao.insertTransaction(
                txType: .expense,
                amountCents: 100,
                categoryId: target.id,
                txDate: LocalDate(year: 2026, month: 1, day: 1),
                remark: "x"
            )
            return target.id
        case "referenced_by_user_rule":
            let target = try leaf("餐饮·三餐", catalog)
            try dao.upsertUserRule(merchantToken: "某商户", categoryId: target.id)
            return target.id
        case "referenced_by_builtin_rule":
            return try leaf("餐饮·外卖", catalog).id
        case "unreferenced_leaf":
            let parent = try top("餐饮", catalog)
            return try dao.insertCategory(
                name: "临时子类",
                parentId: parent.id,
                sortOrder: 99,
                kind: .expense,
                isSystem: false
            )
        case "not_found":
            return "不存在"
        default:
            throw ScenarioError.unknownScenario(scenarioId)
        }
    }

    private func leaf(_ path: String, _ catalog: CategoryCatalog) throws -> CategoryNode {
        guard let node = catalog.leafByPath(path) else { throw ScenarioError.missingCategory(path) }
        return node
    }

    private func top(_ name: String, _ catalog: CategoryCatalog) throws -> CategoryNode {
        guard let node = catalog.topByName(name) else { throw ScenarioError.missingCategory(name) }
        return node
    }
}

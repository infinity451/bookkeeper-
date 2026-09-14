// 跨端一致性：类目树（16 一级 + 75 二级 = 91 节点）必须与冻结口径逐项一致。
import XCTest
@testable import BookkeeperCore

final class CategoryTreeCrossEndTests: XCTestCase {

    // MARK: - Fixture（由 ios/tools/generate_ios_contract.py 从冻结源生成）

    private struct Fixture: Decodable {
        struct Provenance: Decodable {
            let web_source_sha256: String
            let android_source_sha256: String
        }
        struct Leaf: Decodable {
            let name: String
            let kind: String
            let isSystem: Bool
            let sortOrder: Int
        }
        struct Top: Decodable {
            let name: String
            let kind: String
            let isSystem: Bool
            let sortOrder: Int
            let leaves: [Leaf]
        }
        struct Counts: Decodable {
            let tops: Int
            let leaves: Int
            let nodes: Int
        }
        let provenance: Provenance
        let tops: [Top]
        let counts: Counts
    }

    private func loadFixture() throws -> Fixture {
        guard let url = Bundle.module.url(
            forResource: "category_tree_frozen",
            withExtension: "json",
            subdirectory: "Fixtures"
        ) else {
            XCTFail("缺少 fixture：Fixtures/category_tree_frozen.json")
            throw NSError(domain: "CategoryTreeCrossEndTests", code: 1)
        }
        return try JSONDecoder().decode(Fixture.self, from: Data(contentsOf: url))
    }

    // MARK: - 断言

    func testFrozenCountsAre16And75And91() throws {
        let fixture = try loadFixture()
        XCTAssertEqual(fixture.counts.tops, 16)
        XCTAssertEqual(fixture.counts.leaves, 75)
        XCTAssertEqual(fixture.counts.nodes, 91)

        XCTAssertEqual(CategorySeed.tops.count, 16)
        XCTAssertEqual(CategorySeed.tops.reduce(0) { $0 + $1.leaves.count }, 75)
        XCTAssertEqual(CategorySeed.nodeCount, 91)
    }

    func testSwiftSeedMatchesFrozenTreeExactly() throws {
        let fixture = try loadFixture()
        XCTAssertEqual(fixture.tops.count, CategorySeed.tops.count, "一级类目数量不一致")

        for (index, expectedTop) in fixture.tops.enumerated() {
            let actualTop = CategorySeed.tops[index]
            XCTAssertEqual(actualTop.name, expectedTop.name, "一级类目顺序/名称不一致（#\(index)）")
            XCTAssertEqual(actualTop.kind.rawValue, expectedTop.kind, "一级 kind 不一致：\(actualTop.name)")
            XCTAssertEqual(actualTop.isSystem, expectedTop.isSystem, "一级 is_system 不一致：\(actualTop.name)")
            XCTAssertEqual(actualTop.leaves.count, expectedTop.leaves.count, "二级数量不一致：\(actualTop.name)")

            for (leafIndex, expectedLeaf) in expectedTop.leaves.enumerated() {
                let actualLeaf = actualTop.leaves[leafIndex]
                XCTAssertEqual(actualLeaf.name, expectedLeaf.name, "二级名称/顺序不一致：\(actualTop.name) #\(leafIndex)")
                XCTAssertEqual(actualLeaf.isSystem, expectedLeaf.isSystem, "二级 is_system 不一致：\(actualTop.name)·\(actualLeaf.name)")
            }
        }
    }

    func testOnlyTwoSystemFallbackLeaves() throws {
        let systemLeaves = CategorySeed.tops.flatMap { top in
            top.leaves.filter { $0.isSystem }.map { "\(top.name)·\($0.name)" }
        }
        XCTAssertEqual(systemLeaves.sorted(), ["其他·其他", "其他收入·其他"])
        XCTAssertTrue(CategorySeed.tops.first { $0.name == "其他" }?.isSystem == true)
        XCTAssertTrue(CategorySeed.tops.first { $0.name == "其他收入" }?.isSystem == true)
    }

    func testTreeHasNoDuplicateNamesAtSameLevel() throws {
        let topNames = CategorySeed.tops.map { $0.name }
        XCTAssertEqual(Set(topNames).count, topNames.count, "一级类目名必须唯一")
        for top in CategorySeed.tops {
            let leafNames = top.leaves.map { $0.name }
            XCTAssertFalse(leafNames.isEmpty, "一级类目不能没有二级：\(top.name)")
            XCTAssertEqual(Set(leafNames).count, leafNames.count, "同一一级下二级名必须唯一：\(top.name)")
        }
    }

    func testFixtureProvenanceMatchesCurrentFrozenSources() throws {
        let fixture = try loadFixture()
        XCTAssertEqual(
            try RepoPaths.sha256HexNormalizedLF(fileAt: "app/services/category.py"),
            fixture.provenance.web_source_sha256,
            "冻结 Web 类目源已变化 → 必须重新生成 iOS 契约（不得手改）"
        )
        XCTAssertEqual(
            try RepoPaths.sha256HexNormalizedLF(fileAt: "android/app/src/main/java/com/bookkeeper/app/core/category/CategorySeed.kt"),
            fixture.provenance.android_source_sha256,
            "Android 类目种子已变化 → 必须重新生成 iOS 契约（不得手改）"
        )
    }

    // MARK: - 目录索引行为（对齐 Android CategoryCatalog）

    func testCatalogIndexBehavesLikeAndroid() {
        let catalog = CategoryCatalog.fromSeed()
        XCTAssertEqual(catalog.tops.count, 16)
        XCTAssertEqual(catalog.allLeaves.count, 75)
        XCTAssertEqual(catalog.nodes.count, 91)

        guard let leaf = catalog.leafByName(top: "餐饮", leaf: "外卖"),
              let top = catalog.topByName("餐饮") else {
            XCTFail("预置类目缺失：餐饮·外卖")
            return
        }
        XCTAssertEqual(catalog.pathOf(leaf.id), "餐饮·外卖")
        XCTAssertEqual(catalog.pathOf(top.id), "餐饮")
        XCTAssertEqual(catalog.topOf(leaf.id)?.id, top.id)
        XCTAssertTrue(catalog.isLeaf(leaf.id))
        XCTAssertFalse(catalog.isLeaf(top.id))
        XCTAssertEqual(catalog.leafByPath("餐饮·外卖")?.id, leaf.id)
        XCTAssertNil(catalog.leafByPath("餐饮"))
        XCTAssertNil(catalog.leafByPath("不存在·外卖"))
        XCTAssertNil(catalog.leafByName(top: "餐饮", leaf: "不存在的二级"))
        XCTAssertNil(catalog.node("不存在"))
        XCTAssertEqual(catalog.leavesOf(topId: top.id).count, 6)
        XCTAssertEqual(catalog.leavesOf(topId: top.id).first?.name, "三餐")
    }
}

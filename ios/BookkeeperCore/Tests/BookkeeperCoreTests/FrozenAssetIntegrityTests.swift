// 冻结资产完整性：iOS 侧不得改写、不得漂移；规则资产必须与 Android 资产字节一致。
import XCTest
@testable import BookkeeperCore

final class FrozenAssetIntegrityTests: XCTestCase {

    func testBundledRulesAssetIsByteIdenticalToFrozenAndroidAsset() throws {
        guard let bundled = Bundle.module.url(forResource: "builtin_rules", withExtension: "json") else {
            XCTFail("包内缺少 builtin_rules.json")
            return
        }
        let bundledData = try Data(contentsOf: bundled)
        let frozenData = try RepoPaths.data(RepoPaths.frozenRulesAsset)
        XCTAssertEqual(
            RepoPaths.sha256Hex(bundledData),
            RepoPaths.sha256Hex(frozenData),
            "iOS 包内规则资产与冻结 Android 资产不一致（必须字节相同）"
        )
    }

    func testRulesAssetHas116FrozenRulesAndSourceHash() throws {
        guard let bundled = Bundle.module.url(forResource: "builtin_rules", withExtension: "json") else {
            XCTFail("包内缺少 builtin_rules.json")
            return
        }
        let object = try JSONSerialization.jsonObject(with: Data(contentsOf: bundled))
        guard let root = object as? [String: Any] else {
            XCTFail("规则资产不是 JSON 对象")
            return
        }
        let rules = root["rules"] as? [Any] ?? []
        XCTAssertEqual(rules.count, 116, "冻结规则条数必须为 116")
        guard let meta = root["_meta"] as? [String: Any] else {
            XCTFail("规则资产缺少 _meta")
            return
        }
        let sourceHash = (meta["source_sha256"] as? String)?.lowercased()
        XCTAssertEqual(
            sourceHash,
            try RepoPaths.sha256HexNormalizedLF(fileAt: "app/services/classify.py"),
            "_meta.source_sha256 应等于冻结 classify.py 的哈希（行尾归一化形式）"
        )
    }

    func testCrossEndGoldensExistAndMainGoldenMatchesRecordedHash() throws {
        for golden in RepoPaths.crossEndGoldens {
            XCTAssertTrue(RepoPaths.exists(golden), "缺少跨端金标：\(golden)")
            let data = try RepoPaths.data(golden)
            XCTAssertNoThrow(try JSONSerialization.jsonObject(with: data), "金标不是合法 JSON：\(golden)")
        }
        let mainGolden = RepoPaths.crossEndGoldens[0]
        let expected = try XCTUnwrap(
            RepoPaths.expectedHash(inBoundaryDocFor: mainGolden),
            "边界文档未记录主金标哈希"
        )
        XCTAssertEqual(try RepoPaths.sha256Hex(fileAt: mainGolden), expected)
    }

    func testFrozenRulesAssetMatchesRecordedHash() throws {
        let expected = try XCTUnwrap(
            RepoPaths.expectedHash(inBoundaryDocFor: RepoPaths.frozenRulesAsset),
            "边界文档未记录规则资产哈希"
        )
        XCTAssertEqual(try RepoPaths.sha256Hex(fileAt: RepoPaths.frozenRulesAsset), expected)
    }
}

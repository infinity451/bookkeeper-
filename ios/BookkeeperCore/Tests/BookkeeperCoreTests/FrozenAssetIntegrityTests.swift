// 冻结资产完整性：iOS 侧不得改写、不得漂移；规则资产必须与 Android 资产字节一致。
import XCTest
@testable import BookkeeperCore

final class FrozenAssetIntegrityTests: XCTestCase {

    func testBundledRulesAssetIsByteIdenticalToFrozenAndroidAsset() throws {
        // 注意：必须用 core 模块的资源访问器 —— 测试 target 的 `Bundle.module` 指向测试 bundle，
        // 读不到 core 的资源（首次 macOS CI 的失败根因）。
        let bundled = try XCTUnwrap(
            BookkeeperResources.builtinRulesURL,
            "core 包内缺少 builtin_rules.json（资源未随包）"
        )
        let bundledData = try Data(contentsOf: bundled)
        let frozenData = try RepoPaths.data(RepoPaths.frozenRulesAsset)
        XCTAssertEqual(
            RepoPaths.sha256Hex(bundledData),
            RepoPaths.sha256Hex(frozenData),
            "iOS 包内规则资产与冻结 Android 资产不一致（必须字节相同）"
        )
    }

    func testRulesAssetHas116FrozenRulesAndSourceHash() throws {
        let bundled = try XCTUnwrap(
            BookkeeperResources.builtinRulesURL,
            "core 包内缺少 builtin_rules.json（资源未随包）"
        )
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

    /// 全部 6 份跨端金标：存在 + 合法 JSON + **与边界文档登记哈希等价**（原样/LF/CRLF 三形态）。
    /// 名称保留（iOS-0 证据文档与归档 CI 日志引用了原名）；自 2026-09-17 起由"仅主金标"扩展为"全部 6 份"。
    func testCrossEndGoldensExistAndMainGoldenMatchesRecordedHash() throws {
        for golden in RepoPaths.crossEndGoldens {
            XCTAssertTrue(RepoPaths.exists(golden), "缺少跨端金标：\(golden)")
            let data = try RepoPaths.data(golden)
            XCTAssertNoThrow(try JSONSerialization.jsonObject(with: data), "金标不是合法 JSON：\(golden)")
            let expected = try XCTUnwrap(
                RepoPaths.expectedHash(inBoundaryDocFor: golden),
                "边界文档未记录金标哈希：\(golden)"
            )
            XCTAssertTrue(
                try RepoPaths.matchesRecordedHash(fileAt: golden, expected: expected),
                "金标内容与录制基线不等价（已按原样/LF/CRLF 三种形态比对）：\(golden)"
            )
        }
    }

    func testFrozenRulesAssetMatchesRecordedHash() throws {
        let expected = try XCTUnwrap(
            RepoPaths.expectedHash(inBoundaryDocFor: RepoPaths.frozenRulesAsset),
            "边界文档未记录规则资产哈希"
        )
        XCTAssertTrue(
            try RepoPaths.matchesRecordedHash(fileAt: RepoPaths.frozenRulesAsset, expected: expected),
            "规则资产内容与录制基线不等价（已按原样/LF/CRLF 三种形态比对）"
        )
    }
}

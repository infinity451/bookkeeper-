// 测试用路径与哈希工具：iOS 金标/冻结资产**只读引用**仓库内既有文件，不复制、不改写。
import CryptoKit
import Foundation

enum RepoPaths {

    /// 仓库根目录（由本文件的编译期路径上溯 5 层：repo/ios/BookkeeperCore/Tests/BookkeeperCoreTests/X.swift）。
    static let root: URL = {
        var url = URL(fileURLWithPath: #filePath)
        for _ in 0..<5 {
            url = url.deletingLastPathComponent()
        }
        return url
    }()

    static func url(_ relativePath: String) -> URL {
        root.appendingPathComponent(relativePath)
    }

    static func exists(_ relativePath: String) -> Bool {
        FileManager.default.fileExists(atPath: url(relativePath).path)
    }

    static func data(_ relativePath: String) throws -> Data {
        try Data(contentsOf: url(relativePath))
    }

    static func text(_ relativePath: String) throws -> String {
        guard let text = String(data: try data(relativePath), encoding: .utf8) else {
            throw NSError(domain: "RepoPaths", code: 1, userInfo: [NSLocalizedDescriptionKey: "非 UTF-8 文本：\(relativePath)"])
        }
        return text
    }

    static func sha256Hex(_ data: Data) -> String {
        SHA256.hash(data: data).map { String(format: "%02x", $0) }.joined()
    }

    static func sha256Hex(fileAt relativePath: String) throws -> String {
        sha256Hex(try data(relativePath))
    }

    /// 行尾无关的哈希（CRLF→LF 后计算）：与 `ios/tools/generate_ios_contract.py` 的溯源规则一致，
    /// 保证 Windows 工作树与 macOS CI 克隆得出相同结论。
    static func sha256HexNormalizedLF(fileAt relativePath: String) throws -> String {
        sha256Hex(normalizedLF(try data(relativePath)))
    }

    /// 内容等价匹配：文件按 **原样 / LF 归一化 / CRLF 归一化** 三种形态各算一次哈希，
    /// 命中任一即视为与录制基线等价。
    ///
    /// 规则与 `ios/tools/verify_frozen_assets.py` **完全一致**（同一件事不许两套判定）：
    /// 冻结基线里文本类记录的是 LF 形态、JSON 资源记录的是 CRLF 形态，而 macOS CI 克隆是 LF、
    /// Windows 工作树是 CRLF —— 只有按"内容等价"判定，两个平台才能得出同一结论。
    /// 真实内容改动会同时改变三种形态 → 仍然失败。
    static func matchesRecordedHash(fileAt relativePath: String, expected: String) throws -> Bool {
        // 注意：局部变量不能叫 `data`，否则会遮蔽本类型的静态方法 `data(_:)`（同名查找风险）。
        let bytes = try data(relativePath)
        let target = expected.lowercased()
        if sha256Hex(bytes) == target { return true }
        let lf = normalizedLF(bytes)
        if sha256Hex(lf) == target { return true }
        if sha256Hex(normalizedCRLF(fromLF: lf)) == target { return true }
        return false
    }

    /// LF 形态 → CRLF 形态（逐字节；仅把 `LF` 展开为 `CRLF`，用不到 Foundation 的字符串 API）。
    static func normalizedCRLF(fromLF data: Data) -> Data {
        var output = [UInt8]()
        output.reserveCapacity(data.count + 16)
        for byte in data {
            if byte == 0x0A { output.append(0x0D) }
            output.append(byte)
        }
        return Data(output)
    }

    /// 把 `CRLF` 归一化为 `LF`（逐字节处理，二进制安全；孤立的 `CR`/`LF` 原样保留）。
    ///
    /// 注：Foundation 的 `Data` 没有 `replacingOccurrences(of:with:)`（该 API 只存在于 `String`/`NSString`），
    /// 因此这里手写字节扫描（首次 CI 构建即因此报错，改为不依赖该 API）。
    static func normalizedLF(_ data: Data) -> Data {
        var output = [UInt8]()
        output.reserveCapacity(data.count)
        var pendingCarriageReturn = false
        for byte in data {
            if pendingCarriageReturn {
                pendingCarriageReturn = false
                if byte == 0x0A {
                    // CRLF → LF
                    output.append(0x0A)
                    continue
                }
                // 孤立 CR → 原样保留 CR
                output.append(0x0D)
            }
            if byte == 0x0D {
                pendingCarriageReturn = true
            } else {
                output.append(byte)
            }
        }
        if pendingCarriageReturn { output.append(0x0D) }
        return Data(output)
    }

    /// 从边界文档里取"`路径`：SHA-256 `哈希`"或表格行（`路径` | `哈希`）形式的期望值。
    static func expectedHash(inBoundaryDocFor path: String) throws -> String? {
        let text = try text("docs/notes/STAGE6-CROSSEND-VALIDATION-BOUNDARY.md")
        let escaped = NSRegularExpression.escapedPattern(for: path)
        // 文档里两种写法都要支持：
        //   1) 表格行：| `路径` | `哈希` |
        //   2) 行内：`路径`：SHA-256\n  `哈希`；   ← 中间可能换行，故用 [\s\S] 限窗匹配
        let patterns = [
            "`\(escaped)`[\\s\\S]{0,200}?`([0-9A-Fa-f]{64})`",
            "`\(escaped)`[\\s\\S]{0,200}?([0-9A-Fa-f]{64})",
        ]
        for pattern in patterns {
            let regex = try NSRegularExpression(pattern: pattern)
            let range = NSRange(text.startIndex..<text.endIndex, in: text)
            if let match = regex.firstMatch(in: text, range: range),
               let hashRange = Range(match.range(at: 1), in: text) {
                return String(text[hashRange]).lowercased()
            }
        }
        return nil
    }

    /// 跨端金标（6 份，全部只读）。
    static let crossEndGoldens: [String] = [
        "android/app/src/test/resources/crossend/golden.json",
        "android/app/src/test/resources/crossend/ask/golden_ask.json",
        "android/app/src/test/resources/crossend/budget/golden_budget.json",
        "android/app/src/test/resources/crossend/import/golden_import.json",
        "android/app/src/test/resources/crossend/import/golden_manual.json",
        "android/app/src/test/resources/crossend/report/golden_report.json",
    ]

    static let frozenRulesAsset = "android/app/src/main/assets/builtin_rules.json"
}

// swift-tools-version:5.9
// Bookkeeper iOS 核心包（纯 Swift，无第三方依赖；iOS 16+ / macOS 13+）。
// - 与 UI 解耦：确定性账务核心、SQLite 数据层、AI 协议、导入导出都可在此测试；
// - 可在没有 Xcode 工程的情况下用 `swift test` 在 macOS 上验证（Codemagic 免费 M2 即用此路径）。
import PackageDescription

let package = Package(
    name: "BookkeeperCore",
    platforms: [
        .iOS(.v16),
        .macOS(.v13),
    ],
    products: [
        .library(name: "BookkeeperCore", targets: ["BookkeeperCore"]),
    ],
    targets: [
        .target(
            name: "BookkeeperCore",
            resources: [
                // 冻结规则资产：**字节级复制**自 android/app/src/main/assets/builtin_rules.json，
                // 由 FrozenAssetIntegrityTests 断言两者字节相等（不允许出现漂移）。
                .copy("Resources/builtin_rules.json"),
            ]
        ),
        .testTarget(
            name: "BookkeeperCoreTests",
            dependencies: ["BookkeeperCore"],
            resources: [
                .copy("Fixtures"),
            ]
        ),
    ]
)

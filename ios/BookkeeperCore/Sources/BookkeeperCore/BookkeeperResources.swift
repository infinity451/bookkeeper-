// 随包资源的统一入口（薄封装，无第三方依赖）。
//
// 为什么需要这个文件（首次 macOS CI 的失败根因之一）：
// SwiftPM 的 `Bundle.module` 是**每个 target 各自**生成的访问器；测试 target
// （`BookkeeperCoreTests`）里的 `Bundle.module` 指向**测试 target 的 bundle**，
// 因此读不到属于 `BookkeeperCore` 的资源（`Resources/builtin_rules.json`）。
// 在 core 模块里暴露访问器后，测试与 App 读到的是**同一份随包资源**。
import Foundation

public enum BookkeeperResources {

    /// 冻结规则资产（116 条，`Resources/builtin_rules.json`，为 Android 冻结资产的字节级副本）。
    /// 缺失时返回 nil —— 调用方必须显式失败，**不做静默兜底**（冻结资产不允许"读不到就跳过"）。
    public static var builtinRulesURL: URL? {
        Bundle.module.url(forResource: "builtin_rules", withExtension: "json")
    }
}

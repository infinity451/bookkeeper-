# Bookkeeper iOS

> 唯一任务来源：`docs/taskbooks/IOS-TASKBOOK.md`（v1.1，已批准冻结）。
> 本目录只放 iOS 侧实现与工具链，**不修改** Android 0.1.0、Web 冻结实现与冻结资产。

## 目录结构

```
ios/
  BookkeeperCore/                 # 纯 Swift 包（无第三方依赖；iOS 16+ / macOS 13+）
    Package.swift                 #   声明资源：Resources/builtin_rules.json（冻结规则资产副本）
    Sources/BookkeeperCore/
      Models.swift                #   数据模型（金额=整数分；日期=LocalDate；枚举 wire 与 Web/Android 一致）
      Categories.generated.swift  #   ← 生成物（禁止手改）：类目树 16 一级 + 75 二级
      CategoryCatalog.swift       #   两级类目索引（口径对齐 Web category.py / Android CategoryCatalog）
      Resources/builtin_rules.json#   冻结规则资产（字节级复制自 android/.../assets/builtin_rules.json）
    Tests/BookkeeperCoreTests/
      Fixtures/category_tree_frozen.json  # ← 生成物：类目树 frozen fixture（含来源哈希）
      CategoryTreeCrossEndTests.swift     #   跨端：类目树逐项一致 + fixture 溯源哈希
      FrozenAssetIntegrityTests.swift     #   跨端：规则资产与金标"零改动"
  BookkeeperApp/                  # SwiftUI App（iOS-0 目标；Xcode 工程待补，见下）
  tools/
    generate_ios_contract.py      # 从**冻结源**生成 iOS 契约（Web ↔ Android 交叉校验后产出）
    verify_frozen_assets.py       # 校验 Stage 1-5 冻结材料与跨端金标哈希未被改动
```

## 本地（macOS / Xcode）如何验证

```bash
# 1) 冻结资产零改动 + 生成物是否过期
python3 ios/tools/verify_frozen_assets.py
python3 ios/tools/generate_ios_contract.py --check

# 2) 核心包编译 + 测试（不需要 Xcode 工程）
cd ios/BookkeeperCore && swift test --parallel
```

## Windows（无 Mac）能做什么、不能做什么

**能**：写 Swift 源码与测试、生成/校验契约（Python 工具）、跑冻结资产校验、准备 CI 配置、文档与证据整理。

**不能**：iOS 编译、XCTest-on-iOS、Simulator、签名、真机 —— 这些**必须在 macOS + Xcode** 上执行。
本机（Windows）无任何 iOS 工具链，因此 iOS-0 的"模拟器启动成功"验收**只能由 CI 产出**，
在此之前不得声称已通过（见 `docs/notes/BLOCKED.md` 与 `PROGRESS.md`「iOS 阶段」）。

## CI（Codemagic，免费 macOS M2）

仓库根目录 `codemagic.yaml` 的 `bookkeeper-ios-core` workflow：

1. 拉取项目 → 打印 Xcode/Swift 版本；
2. `verify_frozen_assets.py`（冻结材料与金标零改动）；
3. `generate_ios_contract.py --check`（生成物未过期）；
4. `swift test --parallel`（核心包真实编译 + 测试）；
5. 若 `ios/BookkeeperApp/Bookkeeper.xcodeproj` 已存在 → `xcodebuild ... test`（模拟器，不签名）；
   否则明确打印 SKIPPED（不伪装成通过）。

**凭据纪律**：本文件与仓库内**不含**任何 Apple Developer Key / DeepSeek API Key / Gateway Token；
将来需要签名或 TestFlight 时，用 Codemagic 的加密环境变量组注入，仓库只引用变量名。

**当前状态**：本仓库尚未配置 git remote，因此 CI 只会在此仓库被推送到 GitHub/GitLab 或
在 Codemagic 侧接入仓库后才会真正运行；在此之前 CI 配置为"已就绪 + 本地静态校验"。

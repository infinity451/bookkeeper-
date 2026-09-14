# iOS-0 证据（工程骨架与基础设施）

> 依据：`IOS-TASKBOOK.md` v1.1 §四「iOS-0 · 工程骨架与基础设施（对应 6.0）」。
> iOS-0 验收 = 工程可构建 + 依赖白名单登记 + 启动自检框架就位；本文件只记录**真实 macOS 产出的证据**，不做推断。
> 证据提交：`34fa2f5`（构建对象）；本文件与 `evidence/ios-0/` 为随后补录。

## 〇、领导裁决与范围（2026-09-14）

**领导裁决（正式生效）**：iOS-0 的**正式范围** = 「Swift 核心包可构建 + macOS CI + XCTest + 冻结资产/跨端校验 + 依赖白名单」。
以下三项**有意顺延到 iOS-1**，**不算 iOS-0 的验收缺口**：
① Xcode App 工程与 SwiftUI；② 模拟器/真机启动；③ SQLite 打开与健康自检（启动自检）。
（原 `IOS-TASKBOOK.md` §四 iOS-0 里的对应表述以该裁决为准；本节即该裁决在证据侧的记录。）

**有意提前实现的 iOS-1 内容（记录，不删除/不回退/不重构）**：
为**建立 iOS 跨端一致性验证通道**，本轮提前落地了以下属于 iOS-1 范围的东西 ——
91 节点类目树（`Categories.generated.swift`）、116 条规则资产副本（`Resources/builtin_rules.json`）、
`Models.swift` / `CategoryCatalog.swift`、以及跨端校验相关代码（`ios/tools/generate_ios_contract.py`、
`ios/tools/verify_frozen_assets.py` 与 `CategoryTreeCrossEndTests` / `FrozenAssetIntegrityTests`）。
**性质 = 有意提前**（不是越界实现产品功能：无 UI、无 SQLite 数据层、无账务服务、无 AI）。

## 一、CI 环境与触发

| 项 | 值 |
|---|---|
| CI | Codemagic（免费 macOS M2） |
| 机器 | **Mac mini M2**（`instance_type: mac_mini_m2`） |
| workflow | `bookkeeper-ios-core`（仓库根 `codemagic.yaml`） |
| 分支 / commit | `master` / **`34fa2f5`** |
| 仓库 | `https://github.com/infinity451/bookkeeper-`（**Private**） |

## 二、步骤结果（第 3 次构建）

| 步骤 | 结果 |
|---|---|
| Toolchain info | PASS |
| Frozen assets unchanged (Stage 1-5 baseline + goldens) | PASS |
| Generated iOS contracts are up to date | PASS |
| **Core (SwiftPM) build + tests** | **PASS** |
| App (SwiftUI) build + tests — requires the Xcode project | SKIPPED（**预期**：Xcode App 工程尚未创建） |

## 三、编译证据

```
Build complete! (16.74s)
```

`BookkeeperCore`（含新增 `BookkeeperResources.swift`）、`BookkeeperCoreTests`、`BookkeeperCorePackageTests` 的编译与链接全部出现在日志中且无 `error:`：

```
[10/15] Emitting module BookkeeperCore
[11/15] Compiling BookkeeperCore BookkeeperResources.swift
[13/15] Compiling BookkeeperCore resource_bundle_accessor.swift
[14/19] Compiling BookkeeperCoreTests CategoryTreeCrossEndTests.swift
[15/19] Compiling BookkeeperCoreTests FrozenAssetIntegrityTests.swift
[16/19] Compiling BookkeeperCoreTests RepoPaths.swift
[21/22] Linking BookkeeperCorePackageTests
```

## 四、测试执行证据（10/10 XCTest）

日志逐条列出 10 个测试**进入执行**（SwiftPM 运行器在开始执行每个测试时打印）：

```
[1/10]  Testing BookkeeperCoreTests.CategoryTreeCrossEndTests/testFixtureProvenanceMatchesCurrentFrozenSources
[2/10]  Testing BookkeeperCoreTests.CategoryTreeCrossEndTests/testCatalogIndexBehavesLikeAndroid
[3/10]  Testing BookkeeperCoreTests.CategoryTreeCrossEndTests/testFrozenCountsAre16And75And91
[4/10]  Testing BookkeeperCoreTests.CategoryTreeCrossEndTests/testTreeHasNoDuplicateNamesAtSameLevel
[5/10]  Testing BookkeeperCoreTests.CategoryTreeCrossEndTests/testOnlyTwoSystemFallbackLeaves
[6/10]  Testing BookkeeperCoreTests.CategoryTreeCrossEndTests/testSwiftSeedMatchesFrozenTreeExactly
[7/10]  Testing BookkeeperCoreTests.FrozenAssetIntegrityTests/testFrozenRulesAssetMatchesRecordedHash
[8/10]  Testing BookkeeperCoreTests.FrozenAssetIntegrityTests/testBundledRulesAssetIsByteIdenticalToFrozenAndroidAsset
[9/10]  Testing BookkeeperCoreTests.FrozenAssetIntegrityTests/testCrossEndGoldensExistAndMainGoldenMatchesRecordedHash
[10/10] Testing BookkeeperCoreTests.FrozenAssetIntegrityTests/testRulesAssetHas116FrozenRulesAndSourceHash
```

判定依据（三点合起来）：

1. **10 条 `Testing` 行**：运行器逐条开始执行（不是"仅列入计划"）。
2. **全步骤日志中 failure / error / XCTAssert / fatal 计数 = 0**（用文本检索实测）。
3. **退出码语义**：该步骤脚本为 `set -e` + 最后一条命令 `swift test --parallel` → **步骤退出码 = `swift test` 退出码**；构建标记为通过即 `swift test` 退出 0。
   **对照证据（证明这条门禁对失败敏感，commit 归属已按实际 CI 顺序更正）**：
   - 第 1 次构建（commit **`eb160ae`**）= **编译失败**（`RepoPaths.swift` 使用了 `Data` 上不存在的 `replacingOccurrences`）；
   - 第 2 次构建（commit **`bacfed3`**）= **4 条测试失败**（`FrozenAssetIntegrityTests` 的两条 bundle 取数 + 两条冻结哈希），**同一个步骤失败**；
   - 第 3 次构建（commit **`34fa2f5`**）= 本文件记录的通过。
   **诚实说明**：第 1、2 次构建的**原始日志未归档**（只存在当时的 CI 页面与本轮转述），因此这两条的 commit 归属以
   「两次 CI 结果 + 相邻 commit 的内容」为据，**不是**从原始日志复算；**可复算的只有第 3 次（日志已归档于本目录）**。

## 五、关于 `✔ Test run with 0 tests in 0 suites passed after 0.001 seconds.`（**不要误读**）

该行是 **swift-testing 框架的空汇总**，同段日志可直接证明它属于另一套框架：

```
◇ Test run started.
↳ Testing Library Version: 1902
↳ Target Platform: arm64e-apple-macos14.0
✔ Test run with 0 tests in 0 suites passed after 0.001 seconds.
```

本项目 10 项测试**全部是 `XCTestCase`**，没有任何 `@Test`（swift-testing）函数，因此 swift-testing 侧必然是 `0 tests in 0 suites`。
**该行不代表 XCTest 未执行，也不代表测试被跳过。**

如实说明一条限制：`swift test --parallel` 模式下**不会**打印经典 XCTest 的 `Executed N tests, with 0 failures` 汇总行（本步骤日志确实没有该行）——
因此本次的"通过"由「`[i/10] Testing` 逐条执行 + 零失败 + 步骤退出码 0（且有失败即失败的对照证据）」共同支撑，而不是靠该汇总行。
（可选改进：CI 增加"打印 XCTest 执行数并断言 N>0"的自证步骤。**本轮未改 CI**，留待后续正式迭代。）

## 六、冻结资产零改动（跨端纪律）

- CI 步骤 `Frozen assets unchanged` PASS：`ios/tools/verify_frozen_assets.py` 在**干净克隆**下 = **入库资产 18 项通过 / 未入库本地输入 5 项 SKIP / 0 失败**
  （SKIP 的是 `testdata/`、`samples/` —— 按 `IOS-TASKBOOK.md` §6.3 已 gitignored、不得入库，CI 上缺失属预期）。
- 本地（Windows 工作树）复跑 = **23 项通过 / 0 失败**。
- CI 步骤 `Generated iOS contracts are up to date` PASS：类目树 16 一级 + 75 二级 = 91，与冻结源一致。
- iOS 包内规则资产 `Resources/builtin_rules.json` 为冻结资产的**字节级副本**（SHA-256 `893027BC…FAA27`），由 `FrozenAssetIntegrityTests` 断言。

## 七、本轮三处修复（iOS-0 期间，均为最小修复）

| commit | 内容 | 性质 |
|---|---|---|
| `8a02e47` | 冻结校验区分"入库资产"与"未入库本地输入"（CI 上后者 SKIP 而非失败）；测试改用 `XCTUnwrap` | CI 环境适配 |
| `eb160ae` | 冻结校验与 iOS 契约溯源改为**行尾无关**（冻结基线是混合行尾：文本 LF 形态、JSON CRLF 形态） | CI 环境适配 |
| `bacfed3` | 修复首次 macOS CI 的唯一编译错误：`Data` 上不存在 `replacingOccurrences`，改为逐字节 CRLF→LF 归一化 | 编译错误（项目代码） |
| `34fa2f5` | 测试取数最小修复：新增 core 资源访问器 `BookkeeperResources`（`Bundle.module` 是 per-target，测试 target 读不到 core 资源）；两条冻结哈希断言改按"内容等价（原样/LF/CRLF）"判定 | 测试取数/判定 |

## 八、边界（**未**验证项，不得声称已通过）

- iOS **应用目标**（SwiftUI + `Bookkeeper.xcodeproj`）尚未创建 → 模拟器启动、真机、签名、TestFlight **均未验证**；
- 因此 iOS-0 的"模拟器/真机启动成功"这一半验收**尚未取得**（CI 中对应步骤显示 SKIPPED）；
- 真机正式测试按任务书后置（`IOS-TASKBOOK.md` §四/§十）。

## 九、证据文件

- `evidence/ios-0/ci-34fa2f5-core-step.log`：第 3 次构建 `Core (SwiftPM) build + tests` 步骤日志
  （**35 个换行符 / 36 行文本，末行无尾随换行** —— 用 `wc -l` 这类按换行计数的工具会得到 **35**；
  含 `[1/10]…[10/10] Testing` 行与 swift-testing 空汇总）；
- 第 1、2 次构建（`eb160ae` 编译失败 / `bacfed3` 4 条测试失败）的**原始日志未归档**，
  过程与修复见对应 commit（`8a02e47` / `eb160ae` / `bacfed3`）的提交说明。

# P0 Git 证据（只读抽取，命令与原始输出）

生成时间：2026-09-22 17:54:55

## 1. P0 相关 commit

### 9e25527
```
9e25527dcaf31edbcf88e7528cf55e0bf73420ba|2026-09-17 23:35:56 +0800|Bookkeeper Dev|Android 0.1.1 v4 任务书入库（执行唯一基线）：新增 ANDROID-0.1.1-TASKBOOK.md 原文（不删不改，范围/验收/测试/不做事项全文）；本轮未改任何代码、未改业务口径、未改任务书内容
```
```
9e25527 Android 0.1.1 v4 任务书入库（执行唯一基线）：新增 ANDROID-0.1.1-TASKBOOK.md 原文（不删不改，范围/验收/测试/不做事项全文）；本轮未改任何代码、未改业务口径、未改任务书内容
 ANDROID-0.1.1-TASKBOOK.md | 342 ++++++++++++++++++++++++++++++++++++++++++++++
 1 file changed, 342 insertions(+)
```

### 4b2de9f
```
4b2de9fa65b7b34a4ad48ea5b8a64fd3837ca809|2026-09-17 23:38:26 +0800|Bookkeeper Dev|Android 0.1.1 P0 开工核查与基线确认：任务书 v4.1（仅 §4 白名单新增 data/prefs/LocalPrefs.kt + §10 记录开工前 5 项决策层确认，不改范围/验收/不做事项）；PROGRESS.md 补记 0.1.0 基线实测（42 类/198/0/0/4，'--rerun-tasks --no-build-cache' 强制真实执行）+ 0.1.0 APK SHA-256 复算一致 + 参考稿与工具链核查 + P0-P5 阶段计划；新增 evidence/android-0.1.1/（目录约定 + 基线日志）；未改任何代码，未提交前任遗留的 BLOCKED.md/Reviewer.md 工作区改动
```
```
4b2de9f Android 0.1.1 P0 开工核查与基线确认：任务书 v4.1（仅 §4 白名单新增 data/prefs/LocalPrefs.kt + §10 记录开工前 5 项决策层确认，不改范围/验收/不做事项）；PROGRESS.md 补记 0.1.0 基线实测（42 类/198/0/0/4，'--rerun-tasks --no-build-cache' 强制真实执行）+ 0.1.0 APK SHA-256 复算一致 + 参考稿与工具链核查 + P0-P5 阶段计划；新增 evidence/android-0.1.1/（目录约定 + 基线日志）；未改任何代码，未提交前任遗留的 BLOCKED.md/Reviewer.md 工作区改动
 ANDROID-0.1.1-TASKBOOK.md                       |  3 +-
 PROGRESS.md                                     | 42 +++++++++++++++
 evidence/android-0.1.1/README.md                | 24 +++++++++
 evidence/android-0.1.1/baseline-0.1.0-tests.log | 68 +++++++++++++++++++++++++
 4 files changed, 136 insertions(+), 1 deletion(-)
```

### 427db10
```
427db1002222d9dd4e4342192977ee6d3cab9e2f|2026-09-13 01:43:58 +0800|Bookkeeper Dev|Stage 6.8 重建 User Key 测试包（基线 commit 8197656，含首页 V1 + 品牌图标 + 深色修复）
```
```
427db10 Stage 6.8 重建 User Key 测试包（基线 commit 8197656，含首页 V1 + 品牌图标 + 深色修复）
 dist/apk-sha256.txt                                |  54 ++++++----
 .../evidence/BuildConfig-userkey-20260913.java.txt |  18 ++++
 dist/evidence/build-userkey-20260913-release.log   |  90 ++++++++++++++++
 dist/evidence/build-userkey-20260913-tests.log     |  71 +++++++++++++
 .../userkey-20260913-01-fresh-home-light.png       | Bin 0 -> 186383 bytes
 dist/evidence/userkey-20260913-02-home-dark.png    | Bin 0 -> 185108 bytes
 dist/evidence/userkey-20260913-03-datapage.png     | Bin 0 -> 359899 bytes
 dist/evidence/userkey-20260913-03-datapage.xml     |   1 +
 .../evidence/userkey-20260913-04-launcher-icon.png | Bin 0 -> 750313 bytes
 dist/evidence/userkey-20260913-badging.txt         | 113 +++++++++++++++++++++
 10 files changed, 329 insertions(+), 18 deletions(-)
```

### 8197656
```
8197656b6646df589bed5baaf499adf049577173|2026-09-13 01:13:51 +0800|Bookkeeper Dev|Stage 6.8 品牌图标接入：Launcher Icon（原生 Adaptive Icon）+ 首页品牌位，只做资源与既有品牌位
```
```
8197656 Stage 6.8 品牌图标接入：Launcher Icon（原生 Adaptive Icon）+ 首页品牌位，只做资源与既有品牌位
 PROGRESS.md                                        |  27 ++
 STAGE6-6.8-BRAND-ICON.md                           |  94 +++++
 android/app/src/main/AndroidManifest.xml           |   2 +
 .../src/main/res/drawable-nodpi/ic_brand_mark.png  | Bin 0 -> 4728 bytes
 android/app/src/main/res/layout/activity_home.xml  |   5 +-
 .../src/main/res/mipmap-anydpi-v26/ic_launcher.xml |   6 +
 .../res/mipmap-anydpi-v26/ic_launcher_round.xml    |   6 +
 .../app/src/main/res/mipmap-hdpi/ic_launcher.png   | Bin 0 -> 2375 bytes
 .../res/mipmap-hdpi/ic_launcher_foreground.png     | Bin 0 -> 4027 bytes
 .../src/main/res/mipmap-hdpi/ic_launcher_round.png | Bin 0 -> 2946 bytes
 .../app/src/main/res/mipmap-mdpi/ic_launcher.png   | Bin 0 -> 1477 bytes
 .../res/mipmap-mdpi/ic_launcher_foreground.png     | Bin 0 -> 2461 bytes
 .../src/main/res/mipmap-mdpi/ic_launcher_round.png | Bin 0 -> 1867 bytes
 .../app/src/main/res/mipmap-xhdpi/ic_launcher.png  | Bin 0 -> 3251 bytes
 .../res/mipmap-xhdpi/ic_launcher_foreground.png    | Bin 0 -> 6133 bytes
 .../main/res/mipmap-xhdpi/ic_launcher_round.png    | Bin 0 -> 3976 bytes
 .../app/src/main/res/mipmap-xxhdpi/ic_launcher.png | Bin 0 -> 5374 bytes
 .../res/mipmap-xxhdpi/ic_launcher_foreground.png   | Bin 0 -> 10719 bytes
 .../main/res/mipmap-xxhdpi/ic_launcher_round.png   | Bin 0 -> 6296 bytes
 .../src/main/res/mipmap-xxxhdpi/ic_launcher.png    | Bin 0 -> 7960 bytes
 .../res/mipmap-xxxhdpi/ic_launcher_foreground.png  | Bin 0 -> 16992 bytes
 .../main/res/mipmap-xxxhdpi/ic_launcher_round.png  | Bin 0 -> 9081 bytes
 android/app/src/main/res/values/colors.xml         |   3 +
 .../java/com/bookkeeper/app/ui/BrandIconTest.kt    |  97 +++++
 bookkeeper.jpeg                                    | Bin 0 -> 1982717 bytes
 .../stage6-6.8/brand-icon/01-light-home-brand.png  | Bin 0 -> 176574 bytes
 .../stage6-6.8/brand-icon/02-dark-home-brand.png   | Bin 0 -> 177456 bytes
 .../stage6-6.8/brand-icon/03-launcher-icon.png     | Bin 0 -> 777848 bytes
 evidence/stage6-6.8/brand-icon/android-tests.log   |  42 +++
 .../stage6-6.8/brand-icon/asset-home-brand-128.png | Bin 0 -> 4728 bytes
 .../brand-icon/asset-launcher-foreground-432.png   | Bin 0 -> 16992 bytes
 .../brand-icon/asset-launcher-legacy-192.png       | Bin 0 -> 7960 bytes
 .../brand-icon/asset-launcher-round-192.png        | Bin 0 -> 9081 bytes
 evidence/stage6-6.8/brand-icon/build-assemble.log  |  52 +++
 .../brand-icon/generate-brand-assets.ps1           | 186 ++++++++++
 evidence/stage6-6.8/brand-icon/logo-crop-white.png | Bin 0 -> 1448840 bytes
 evidence/stage6-6.8/brand-icon/logo-mark-alpha.png | Bin 0 -> 36780 bytes
 ...T-com.bookkeeper.app.MainActivityLaunchTest.xml |   7 +
 ...T-com.bookkeeper.app.ai.AiEntryActivityTest.xml |  10 +
 ...com.bookkeeper.app.ai.AiEntryControllerTest.xml |  19 +
 ...TEST-com.bookkeeper.app.ai.AiModeWiringTest.xml |  12 +
 ....bookkeeper.app.ai.DirectDeepSeekClientTest.xml |  15 +
 ...com.bookkeeper.app.ai.HttpGatewayClientTest.xml |  12 +
 ...ookkeeper.app.ai.LiveGatewayIntegrationTest.xml |  12 +
 ...TEST-com.bookkeeper.app.ai.UserKeyStoreTest.xml |  10 +
 ...TEST-com.bookkeeper.app.ask.AskCrossEndTest.xml |  13 +
 ...TEST-com.bookkeeper.app.ask.AskLiveEvalTest.xml |   9 +
 ...com.bookkeeper.app.backup.BackupServiceTest.xml |  15 +
 ...m.bookkeeper.app.balance.BalanceServiceTest.xml |  20 ++
 ...om.bookkeeper.app.budget.BudgetCrossEndTest.xml |  13 +
 ...-com.bookkeeper.app.budget.BudgetSchemaTest.xml |  11 +
 ....bookkeeper.app.crossend.CrossEndAmountTest.xml |   8 +
 ...eeper.app.crossend.CrossEndCategoryTreeTest.xml |   8 +
 ...ookkeeper.app.crossend.CrossEndClassifyTest.xml |  11 +
 ...om.bookkeeper.app.crossend.CrossEndDateTest.xml |   7 +
 ....bookkeeper.app.crossend.CrossEndDedupeTest.xml |   8 +
 ...r.app.crossend.CrossEndDeleteProtectionTest.xml |   7 +
 ...per.app.crossend.CrossEndModelSemanticsTest.xml |   7 +
 ...bookkeeper.app.crossend.GoldenIntegrityTest.xml |   8 +
 ....bookkeeper.app.crossend.LedgerSchemaV2Test.xml |  11 +
 ...keeper.app.data.db.LedgerDatabaseHelperTest.xml |  10 +
 ...com.bookkeeper.app.gate.GateCounterFlowTest.xml |  12 +
 ...ST-com.bookkeeper.app.gate.GateCountersTest.xml |   9 +
 ....bookkeeper.app.importer.ImportCrossEndTest.xml |  15 +
 ...ookkeeper.app.importer.ImportParserUnitTest.xml |  10 +
 ...keeper.app.importer.ManualEntryCrossEndTest.xml |   9 +
 ...om.bookkeeper.app.report.ReportCrossEndTest.xml |  10 +
 ...ST-com.bookkeeper.app.security.LockGateTest.xml |  59 +++
 ...om.bookkeeper.app.security.NoLedgerLeakTest.xml |  10 +
 .../TEST-com.bookkeeper.app.ui.AskUiTest.xml       |  13 +
 .../TEST-com.bookkeeper.app.ui.BalanceUiTest.xml   |  54 +++
 .../TEST-com.bookkeeper.app.ui.BrandIconTest.xml   |   9 +
 .../TEST-com.bookkeeper.app.ui.BudgetUiTest.xml    | 225 ++++++++++++
 ...ST-com.bookkeeper.app.ui.DarkModeRenderTest.xml |   9 +
 .../TEST-com.bookkeeper.app.ui.DarkModeTest.xml    |   9 +
 .../TEST-com.bookkeeper.app.ui.HomeV1Test.xml      | 211 +++++++++++
 .../TEST-com.bookkeeper.app.ui.LedgerUiTest.xml    | 397 +++++++++++++++++++++
 .../TEST-com.bookkeeper.app.ui.ReportUiTest.xml    |   7 +
 .../TEST-com.bookkeeper.app.ui.SecurityUiTest.xml  |  59 +++
 79 files changed, 1908 insertions(+), 2 deletions(-)
```

## 2. git log 2026-09-17（P0 当日）
```
4b2de9f|2026-09-17 23:38:26 +0800|Android 0.1.1 P0 开工核查与基线确认：任务书 v4.1（仅 §4 白名单新增 data/prefs/LocalPrefs.kt + §10 记录开工前 5 项决策层确认，不改范围/验收/不做事项）；PROGRESS.md 补记 0.1.0 基线实测（42 类/198/0/0/4，'--rerun-tasks --no-build-cache' 强制真实执行）+ 0.1.0 APK SHA-256 复算一致 + 参考稿与工具链核查 + P0-P5 阶段计划；新增 evidence/android-0.1.1/（目录约定 + 基线日志）；未改任何代码，未提交前任遗留的 BLOCKED.md/Reviewer.md 工作区改动
9e25527|2026-09-17 23:35:56 +0800|Android 0.1.1 v4 任务书入库（执行唯一基线）：新增 ANDROID-0.1.1-TASKBOOK.md 原文（不删不改，范围/验收/测试/不做事项全文）；本轮未改任何代码、未改业务口径、未改任务书内容
3f5e0f9|2026-09-17 16:30:54 +0800|iOS CI：新增 Release iOS Device Build → 未签名 IPA 步骤（generic/platform=iOS，CODE_SIGNING_ALLOWED=NO 显式传入，Payload/Bookkeeper.app 打包为标准 ipa 并作为 artifact 输出）；未引入 Apple Team/证书/签名材料，未改动既有测试流程
69478c2|2026-09-17 15:59:48 +0800|iOS-9 裁决记录更新（API Key 测试阶段口径）：撤销用户不配置 API 的表述；明确测试阶段允许用户通过现有 API Key 入口自行填写开发者提供的测试 Key（不硬编码、不写入仓库）；AI 模式用户不可见保留为后续产品方向、API Key 配置入口不再列为当前遗留问题；后续服务端化（Gateway/服务端 AI）就绪后再评估；同步 Reviewer P2-1 结论（产品裁决已变更，当前实现符合测试阶段需求，不再作为 P2）；仅改这 2 份文档
8d2c68d|2026-09-17 15:04:16 +0800|iOS-9 遗留项统一收口：B-3 补齐 5 份子金标 SHA-256 基线（边界文档 §6.1.2）+ FrozenAssetIntegrityTests 改为校验全部 6 份金标（原样/LF/CRLF 三形态）；B-1 账单导入登记为后续独立阶段、B-2 生物识别锁登记为已知能力差异、AI 模式正式记录为用户不可见（现状 UI 差异如实标注）、使用指引本轮不做；5 份金标 JSON 字节未改
7e856b9|2026-09-17 14:44:09 +0800|iOS-9 收口：跨端一致性报告（逐项明细 + 金标消费矩阵 + 哈希零改动证明 + 差异分类；需要修复 0 项、已登记接受 8 项、文档/范围缺口 3 项）+ PROGRESS.md iOS-9 记录；未改任何代码与冻结材料
f441893|2026-09-17 12:55:45 +0800|iOS-8 文档收口：PROGRESS.md 补记 iOS-8 完成事实/提交/CI/审计结论与未解决问题；IOS-8-EVIDENCE.md 补入真实 CI 证据（Core 150/150、App 53/53、build 6aab712bc8d8f482e78c0075）
78c69c6|2026-09-17 12:48:00 +0800|iOS-8 审计测试修复：端点清单改为精确抽取 appendingPathComponent 字面量（原断言误命中文档注释里的路径，见 CI build 6aab6fc69a4678aed7730cc6）
f96520d|2026-09-17 12:38:04 +0800|iOS-8 导出/恢复 + 隐私与安全审计：Core BackupService/BackupModels 对齐 Android bookkeeper-backup v1（不含本地 id、类目用一级·二级路径、可选 account_balance；整体校验→预览→单事务合并、失败整批回滚、未知类目/悬空预算跳过计数）+ BackupWriter 注入点 + App 数据与安全页（系统文件选择器 .fileExporter/.fileImporter，恢复需用户确认）+ 账本不出设备审计（单出口 AiHTTP/AiClients 源码级清单 + 请求体真实字节实测 + 导出恢复零网络 + 零日志）+ IOS-8-EVIDENCE.md
b630c45|2026-09-17 11:47:25 +0800|iOS-7 Review P2 处置：PROGRESS.md 补记 iOS-5/6/7 完成事实、提交与 Reviewer 结论（P2-2）；登记生产通道 bad_response→clarify 为已知跨端与 Web 语义差异（P2-1，领导裁决接受，不改代码）
81a4677|2026-09-17 10:53:47 +0800|iOS-7 查账：Core AskService/AskModels 严格对齐 Web ask.py 与 Android AskService.kt（四态 ok/clarify/unsupported/error；LLM 只给 intent/time_type 枚举且越界即澄清；N/日期/范围/类目全部本地确定性解析并与 LLM 时间类型交叉校验；金额与笔数只由本地账本聚合、不写库；不支持的预算/预测类明确拒绝）+ 查账意图 AI 通道（Gateway/用户 Key，prompt 逐字副本进契约快照）+ 45 条金标跨端测试 + SwiftUI 查账页（UI 零计算）
6f3beba|2026-09-17 09:49:47 +0800|iOS-6 App 测试修复：分类预算输入单位是元（500 元 = 50000 分），修正期望值（见 CI build 6aab45a933a5b743dd2975f8）
49d724d|2026-09-17 09:42:30 +0800|iOS-6 App 测试修复：测试辅助方法标记 @MainActor（AppEnvironment 的 dao/catalog 为 MainActor 隔离，见 CI build 6aab44a4259504239f65073b）
4cbe75f|2026-09-17 09:38:07 +0800|iOS-6 测试修复：新增自定义一级类目后必须用刷新后的目录调用 BudgetService（旧目录快照会按设计报类目不存在，见 CI build 6aab4328418699f6b8b4c793）
cdd14c2|2026-09-17 09:31:47 +0800|iOS-6 预算 + 建议：Core BudgetService/BudgetModels 严格对齐 Web budget.py 与 Android BudgetService.kt（total/分类 upsert 且 total 全局 1 条、仅 expense 一级类目、金额 >0、悬空预算 SET NULL 只标记不计算、进度窗口当月 1 日..today 只算支出且分类含全部叶子、剩余可负、使用率 round 1、超支严格大于、level over/near/normal；建议摘要只含聚合数字、未设预算不调用 LLM、LLM 只回文本不写库）+ DAO 预算四方法 + AI 契约快照补预算建议 prompt（逐字副本）+ 金标跨端测试 + SwiftUI 预算页接入「预算」tab（UI 零业务计算）
```

## 3. 基线 → P0 之间是否改动过 android/ 源码（git diff --stat 427db10..4b2de9f）
```
.gitignore                                         |   14 +
 ANDROID-0.1.1-TASKBOOK.md                          |  343 ++++++
 BACKLOG.md                                         |   33 +
 IOS-0-EVIDENCE.md                                  |  135 +++
 IOS-0-REVIEW-REQUEST.md                            |   51 +
 IOS-8-EVIDENCE.md                                  |   75 ++
 IOS-9-CROSSEND-REPORT.md                           |  147 +++
 IOS-DEPENDENCIES.md                                |   58 +
 IOS-TASKBOOK.md                                    |  404 +++++++
 PROGRESS.md                                        |  349 +++++-
 REVIEW-RULE.md                                     |  405 +++++++
 Reviewer.md                                        |  843 ++++++++++++++
 STAGE6-6.8-AI-MODES.md                             |    4 +
 STAGE6-CROSSEND-VALIDATION-BOUNDARY.md             |   15 +
 android/app/build.gradle.kts                       |    2 +
 codemagic.yaml                                     |  140 +++
 dist/apk-badging.txt                               |   14 +-
 dist/apk-sha256.txt                                |  119 +-
 ...java.txt => BuildConfig-userkey-0.1.0.java.txt} |    0
 .../build-userkey-0.1.0-release-verify.log         |   90 ++
 ...release.log => build-userkey-0.1.0-release.log} |    0
 ...913-tests.log => build-userkey-0.1.0-tests.log} |    0
 ...t.png => userkey-0.1.0-01-fresh-home-light.png} |  Bin
 ...ome-dark.png => userkey-0.1.0-02-home-dark.png} |  Bin
 ...-datapage.png => userkey-0.1.0-03-datapage.png} |  Bin
 ...-datapage.xml => userkey-0.1.0-03-datapage.xml} |    0
 ...icon.png => userkey-0.1.0-04-launcher-icon.png} |  Bin
 ...60913-badging.txt => userkey-0.1.0-badging.txt} |    0
 evidence/android-0.1.1/README.md                   |   24 +
 evidence/android-0.1.1/baseline-0.1.0-tests.log    |   68 ++
 evidence/ios-0/ci-34fa2f5-core-step.log            |   36 +
 .../Bookkeeper.xcodeproj/project.pbxproj           |  514 ++++++++
 .../xcshareddata/xcschemes/Bookkeeper.xcscheme     |   64 +
 ios/BookkeeperApp/Bookkeeper/AiEntryView.swift     |  106 ++
 ios/BookkeeperApp/Bookkeeper/AiKeyStore.swift      |   72 ++
 ios/BookkeeperApp/Bookkeeper/AppEnvironment.swift  |   69 ++
 ios/BookkeeperApp/Bookkeeper/AskView.swift         |   68 ++
 ios/BookkeeperApp/Bookkeeper/BookkeeperApp.swift   |   67 ++
 ios/BookkeeperApp/Bookkeeper/BudgetView.swift      |  151 +++
 ios/BookkeeperApp/Bookkeeper/Components.swift      |   97 ++
 .../Bookkeeper/DataSecurityView.swift              |  132 +++
 ios/BookkeeperApp/Bookkeeper/EntryView.swift       |   77 ++
 ios/BookkeeperApp/Bookkeeper/LedgerListView.swift  |  128 ++
 ios/BookkeeperApp/Bookkeeper/MonthlyHomeView.swift |  140 +++
 ios/BookkeeperApp/Bookkeeper/ReportView.swift      |  184 +++
 ios/BookkeeperApp/Bookkeeper/RootView.swift        |   43 +
 .../Bookkeeper/TransactionDetailView.swift         |   71 ++
 .../Bookkeeper/ViewModels/AiEntryViewModel.swift   |  190 +++
 .../Bookkeeper/ViewModels/AskViewModel.swift       |  161 +++
 .../Bookkeeper/ViewModels/BackupViewModel.swift    |  161 +++
 .../Bookkeeper/ViewModels/BudgetViewModel.swift    |  212 ++++
 .../Bookkeeper/ViewModels/EntryViewModel.swift     |  100 ++
 .../Bookkeeper/ViewModels/HomeViewModel.swift      |  101 ++
 .../ViewModels/LedgerListViewModel.swift           |   92 ++
 .../Bookkeeper/ViewModels/ReportViewModel.swift    |  159 +++
 .../ViewModels/TransactionDetailViewModel.swift    |  113 ++
 .../Bookkeeper/ViewModels/ViewState.swift          |  103 ++
 .../BookkeeperTests/AiEntryViewModelTests.swift    |  203 ++++
 .../BookkeeperTests/AskViewModelTests.swift        |  228 ++++
 .../BookkeeperTests/BackupViewModelTests.swift     |  163 +++
 .../BookkeeperTests/BudgetViewModelTests.swift     |  272 +++++
 .../BookkeeperTests/MapperTests.swift              |   46 +
 .../BookkeeperTests/ReportViewModelTests.swift     |  225 ++++
 .../BookkeeperTests/ViewModelTests.swift           |  409 +++++++
 ios/BookkeeperCore/Package.swift                   |   33 +
 .../Sources/BookkeeperCore/AiClients.swift         |  454 ++++++++
 .../BookkeeperCore/AiDirectionDetector.swift       |   16 +
 .../Sources/BookkeeperCore/AiEntryService.swift    |  213 ++++
 .../Sources/BookkeeperCore/AiModels.swift          |  151 +++
 .../Sources/BookkeeperCore/AiPrompt.swift          |   65 ++
 .../Sources/BookkeeperCore/AmountParser.swift      |  125 ++
 .../Sources/BookkeeperCore/AskModels.swift         |  120 ++
 .../Sources/BookkeeperCore/AskService.swift        |  432 +++++++
 .../Sources/BookkeeperCore/BackupModels.swift      |  182 +++
 .../Sources/BookkeeperCore/BackupService.swift     |  341 ++++++
 .../Sources/BookkeeperCore/BalanceService.swift    |   74 ++
 .../BookkeeperCore/BookkeeperResources.swift       |   17 +
 .../Sources/BookkeeperCore/BudgetModels.swift      |  227 ++++
 .../Sources/BookkeeperCore/BudgetService.swift     |  332 ++++++
 .../Sources/BookkeeperCore/BuiltinRule.swift       |   67 ++
 .../BookkeeperCore/Categories.generated.swift      |  146 +++
 .../Sources/BookkeeperCore/CategoryCatalog.swift   |   99 ++
 .../Sources/BookkeeperCore/Classify.swift          |  158 +++
 .../Sources/BookkeeperCore/DateParser.swift        |   95 ++
 .../Sources/BookkeeperCore/DuplicateDetector.swift |   51 +
 .../Sources/BookkeeperCore/LedgerDao.swift         |  654 +++++++++++
 .../Sources/BookkeeperCore/LedgerSchema.swift      |  151 +++
 .../Sources/BookkeeperCore/LedgerStore.swift       |  334 ++++++
 .../Sources/BookkeeperCore/LedgerValidators.swift  |   65 ++
 .../Sources/BookkeeperCore/Models.swift            |  280 +++++
 .../NaturalLanguageAmountParser.swift              |  123 ++
 .../Sources/BookkeeperCore/Normalizer.swift        |   45 +
 .../Sources/BookkeeperCore/ReportModels.swift      |  155 +++
 .../Sources/BookkeeperCore/ReportService.swift     |  416 +++++++
 .../BookkeeperCore/Resources/builtin_rules.json    | 1226 ++++++++++++++++++++
 .../BookkeeperCore/TransactionService.swift        |  259 +++++
 .../BookkeeperCoreTests/AiCrossEndTests.swift      |  272 +++++
 .../BookkeeperCoreTests/AskCrossEndTests.swift     |  378 ++++++
 .../BookkeeperCoreTests/AskServiceTests.swift      |  308 +++++
 .../BookkeeperCoreTests/BackupServiceTests.swift   |  287 +++++
 .../BookkeeperCoreTests/BalanceServiceTests.swift  |  351 ++++++
 .../BookkeeperCoreTests/BudgetCrossEndTests.swift  |  551 +++++++++
 .../BookkeeperCoreTests/BudgetServiceTests.swift   |  357 ++++++
 .../CategoryTreeCrossEndTests.swift                |  140 +++
 .../BookkeeperCoreTests/CrossEndAmountTests.swift  |   85 ++
 .../CrossEndClassifyTests.swift                    |  208 ++++
 .../BookkeeperCoreTests/CrossEndDateTests.swift    |   49 +
 .../BookkeeperCoreTests/CrossEndDedupeTests.swift  |  136 +++
 .../CrossEndDeleteProtectionTests.swift            |  107 ++
 .../CrossEndModelSemanticsTests.swift              |  120 ++
 .../BookkeeperCoreTests/Fixtures/ai_contract.json  |   37 +
 .../Fixtures/category_tree_frozen.json             |  595 ++++++++++
 .../FrozenAssetIntegrityTests.swift                |   75 ++
 .../Tests/BookkeeperCoreTests/GoldenFixtures.swift |  223 ++++
 .../LedgerEgressAuditTests.swift                   |  289 +++++
 .../BookkeeperCoreTests/LedgerSchemaTests.swift    |  244 ++++
 .../Tests/BookkeeperCoreTests/RepoPaths.swift      |  140 +++
 .../BookkeeperCoreTests/ReportCrossEndTests.swift  |  322 +++++
 .../BookkeeperCoreTests/ReportServiceTests.swift   |  388 +++++++
 .../TransactionServiceTests.swift                  |  461 ++++++++
 ios/README.md                                      |   61 +
 ios/tools/generate_ai_contract.py                  |   94 ++
 ios/tools/generate_ios_contract.py                 |  295 +++++
 ios/tools/generate_xcodeproj.py                    |  617 ++++++++++
 ios/tools/pick_simulator.py                        |   45 +
 ios/tools/verify_frozen_assets.py                  |  167 +++
 ios/tools/verify_schema_parity.py                  |  192 +++
 127 files changed, 22935 insertions(+), 55 deletions(-)
```

## 4. 基线 → P0 之间 android/ 源码差异（仅列路径）
```
android/app/build.gradle.kts
```

## 5. 当前 HEAD / tags / 分支
```
HEAD = 1a272b608697fbdd225415d63d11da46c794b000
1a272b6|2026-09-19 10:20:05 +0800|Android 0.1.1 正式冻结登记（仅文档，追加）：冻结基线 commit 0915bd6 / 0.1.1 / versionCode 2 / dist/bookkeeper-0.1.1.apk / SHA-256 8BD0E5AA…DBBE19
tags = []
branches = [master]
```

## 6. P0 归档日志在仓库中的提交来源
```
4b2de9f|2026-09-17 23:38:26 +0800|Android 0.1.1 P0 开工核查与基线确认：任务书 v4.1（仅 §4 白名单新增 data/prefs/LocalPrefs.kt + §10 记录开工前 5 项决策层确认，不改范围/验收/不做事项）；PROGRESS.md 补记 0.1.0 基线实测（42 类/198/0/0/4，'--rerun-tasks --no-build-cache' 强制真实执行）+ 0.1.0 APK SHA-256 复算一致 + 参考稿与工具链核查 + P0-P5 阶段计划；新增 evidence/android-0.1.1/（目录约定 + 基线日志）；未改任何代码，未提交前任遗留的 BLOCKED.md/Reviewer.md 工作区改动
```
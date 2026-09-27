# P1 测试类计数（从 git 独立复算）

- commit aab54f5 下 ndroid/app/src/test/**/*Test.kt：48 个
- commit 4b2de9f（P0 基线）下同类计数：42 个
- 差值：+6 个测试类

> 说明：该计数为**测试类文件数**。Gradle 报告的 221 tests / 0 failures / 0 errors / 4 skipped 依赖 per-test XML，
> 该 XML 未归档（见 evidence limitations）；但 Reviewer 在 2026-09-18 独立重跑并**由 XML 统计**得同组数字，记录于 eviewer-p1-excerpt.md。

## aab54f5 测试类清单（48）
- android/app/src/test/java/com/bookkeeper/app/MainActivityLaunchTest.kt
- android/app/src/test/java/com/bookkeeper/app/ai/AiEntryActivityTest.kt
- android/app/src/test/java/com/bookkeeper/app/ai/AiEntryControllerTest.kt
- android/app/src/test/java/com/bookkeeper/app/ai/AiModeWiringTest.kt
- android/app/src/test/java/com/bookkeeper/app/ai/DirectDeepSeekClientTest.kt
- android/app/src/test/java/com/bookkeeper/app/ai/HttpGatewayClientTest.kt
- android/app/src/test/java/com/bookkeeper/app/ai/LiveGatewayIntegrationTest.kt
- android/app/src/test/java/com/bookkeeper/app/ai/UserKeyStoreTest.kt
- android/app/src/test/java/com/bookkeeper/app/ask/AskCrossEndTest.kt
- android/app/src/test/java/com/bookkeeper/app/ask/AskLiveEvalTest.kt
- android/app/src/test/java/com/bookkeeper/app/backup/BackupServiceTest.kt
- android/app/src/test/java/com/bookkeeper/app/balance/BalanceServiceTest.kt
- android/app/src/test/java/com/bookkeeper/app/budget/BudgetCrossEndTest.kt
- android/app/src/test/java/com/bookkeeper/app/budget/BudgetSchemaTest.kt
- android/app/src/test/java/com/bookkeeper/app/crossend/CrossEndAmountTest.kt
- android/app/src/test/java/com/bookkeeper/app/crossend/CrossEndCategoryTreeTest.kt
- android/app/src/test/java/com/bookkeeper/app/crossend/CrossEndClassifyTest.kt
- android/app/src/test/java/com/bookkeeper/app/crossend/CrossEndDateTest.kt
- android/app/src/test/java/com/bookkeeper/app/crossend/CrossEndDedupeTest.kt
- android/app/src/test/java/com/bookkeeper/app/crossend/CrossEndDeleteProtectionTest.kt
- android/app/src/test/java/com/bookkeeper/app/crossend/CrossEndModelSemanticsTest.kt
- android/app/src/test/java/com/bookkeeper/app/crossend/GoldenIntegrityTest.kt
- android/app/src/test/java/com/bookkeeper/app/crossend/LedgerSchemaV2Test.kt
- android/app/src/test/java/com/bookkeeper/app/data/db/LedgerDatabaseHelperTest.kt
- android/app/src/test/java/com/bookkeeper/app/data/prefs/LocalPrefsTest.kt
- android/app/src/test/java/com/bookkeeper/app/gate/GateCounterFlowTest.kt
- android/app/src/test/java/com/bookkeeper/app/gate/GateCountersTest.kt
- android/app/src/test/java/com/bookkeeper/app/importer/ImportCrossEndTest.kt
- android/app/src/test/java/com/bookkeeper/app/importer/ImportParserUnitTest.kt
- android/app/src/test/java/com/bookkeeper/app/importer/ManualEntryCrossEndTest.kt
- android/app/src/test/java/com/bookkeeper/app/report/ReportCrossEndTest.kt
- android/app/src/test/java/com/bookkeeper/app/security/LockGateTest.kt
- android/app/src/test/java/com/bookkeeper/app/security/NoLedgerLeakTest.kt
- android/app/src/test/java/com/bookkeeper/app/ui/AskUiTest.kt
- android/app/src/test/java/com/bookkeeper/app/ui/BalanceUiTest.kt
- android/app/src/test/java/com/bookkeeper/app/ui/BrandIconTest.kt
- android/app/src/test/java/com/bookkeeper/app/ui/BudgetUiTest.kt
- android/app/src/test/java/com/bookkeeper/app/ui/DarkModeRenderTest.kt
- android/app/src/test/java/com/bookkeeper/app/ui/DarkModeTest.kt
- android/app/src/test/java/com/bookkeeper/app/ui/HomeModulesUiTest.kt
- android/app/src/test/java/com/bookkeeper/app/ui/HomeV1Test.kt
- android/app/src/test/java/com/bookkeeper/app/ui/ImportExportUiTest.kt
- android/app/src/test/java/com/bookkeeper/app/ui/LedgerUiTest.kt
- android/app/src/test/java/com/bookkeeper/app/ui/ProfileAccountUiTest.kt
- android/app/src/test/java/com/bookkeeper/app/ui/ProfileUiTest.kt
- android/app/src/test/java/com/bookkeeper/app/ui/ReportUiTest.kt
- android/app/src/test/java/com/bookkeeper/app/ui/SecurityUiTest.kt
- android/app/src/test/java/com/bookkeeper/app/ui/SettingsUiTest.kt

## aab54f5 中新增/修改的测试文件
- android/app/src/test/java/com/bookkeeper/app/data/prefs/LocalPrefsTest.kt
- android/app/src/test/java/com/bookkeeper/app/security/NoLedgerLeakTest.kt
- android/app/src/test/java/com/bookkeeper/app/ui/DarkModeTest.kt
- android/app/src/test/java/com/bookkeeper/app/ui/HomeModulesUiTest.kt
- android/app/src/test/java/com/bookkeeper/app/ui/HomeV1Test.kt
- android/app/src/test/java/com/bookkeeper/app/ui/ImportExportUiTest.kt
- android/app/src/test/java/com/bookkeeper/app/ui/ProfileAccountUiTest.kt
- android/app/src/test/java/com/bookkeeper/app/ui/ProfileUiTest.kt
- android/app/src/test/java/com/bookkeeper/app/ui/SecurityUiTest.kt
- android/app/src/test/java/com/bookkeeper/app/ui/SettingsUiTest.kt
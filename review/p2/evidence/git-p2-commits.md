# P2 Git 证据（只读抽取）

生成时间：2026-09-22 19:45:36

## 1. P2 相关 commit（元数据 + 统计）

### 3fc08b4
```
3fc08b4200fe556a160038e75f3861de795d567a|2026-09-18 13:03:10 +0800|Bookkeeper Dev|Android 0.1.1 P1 文档收口：任务书 v4.2 追认 BookkeeperApp.kt 2 行外观接线 + PROGRESS 记录 P1 Reviewer 结论
```
```
3fc08b4 Android 0.1.1 P1 文档收口：任务书 v4.2 追认 BookkeeperApp.kt 2 行外观接线 + PROGRESS 记录 P1 Reviewer 结论
 ANDROID-0.1.1-TASKBOOK.md |  2 ++
 PROGRESS.md               | 11 +++++++++++
 2 files changed, 13 insertions(+)
```

### b2ea857
```
b2ea857ffbb10f44e5d9f911101298e89fcda01f|2026-09-18 14:20:49 +0800|Bookkeeper Dev|Android 0.1.1 P2 入口收敛：流水页删导入并加右上角查账、AI 记账页删 5 个跳转
```
```
b2ea857 Android 0.1.1 P2 入口收敛：流水页删导入并加右上角查账、AI 记账页删 5 个跳转
 PROGRESS.md                                        | 46 +++++++++++++++
 .../java/com/bookkeeper/app/ui/AiEntryActivity.kt  | 18 +-----
 .../com/bookkeeper/app/ui/LedgerListActivity.kt    |  6 +-
 .../app/src/main/res/layout/activity_ai_entry.xml  | 47 +--------------
 .../src/main/res/layout/activity_ledger_list.xml   | 44 +++++++++-----
 android/app/src/main/res/values/strings.xml        |  3 -
 .../com/bookkeeper/app/ai/AiEntryActivityTest.kt   | 45 ++++++++++++++
 .../java/com/bookkeeper/app/ui/LedgerUiTest.kt     | 37 ++++++++++++
 .../java/com/bookkeeper/app/ui/SecurityUiTest.kt   |  2 +
 evidence/android-0.1.1/tests-0.1.1-p2.log          | 68 ++++++++++++++++++++++
 10 files changed, 237 insertions(+), 79 deletions(-)
```

### 7683034
```
76830341aaedfa6b5e233117df818a678926af46|2026-09-18 18:43:10 +0800|Bookkeeper Dev|Android 0.1.1 P3 首页完整 UI 重构：4 个可独立显隐模块（余额/本月支出/预算/近期流水）+ 移除 AI 卡片
```
```
7683034 Android 0.1.1 P3 首页完整 UI 重构：4 个可独立显隐模块（余额/本月支出/预算/近期流水）+ 移除 AI 卡片
 PROGRESS.md                                        |  64 +++++
 .../java/com/bookkeeper/app/ui/HomeActivity.kt     | 101 +++++--
 android/app/src/main/res/layout/activity_home.xml  | 222 +++++++++-------
 android/app/src/main/res/values/strings.xml        |   9 +-
 .../test/java/com/bookkeeper/app/ui/HomeP3Test.kt  | 292 +++++++++++++++++++++
 .../test/java/com/bookkeeper/app/ui/HomeV1Test.kt  |  11 +-
 .../java/com/bookkeeper/app/ui/SettingsUiTest.kt   |  25 +-
 .../p3-home/01-light-home-modules.png              | Bin 0 -> 183884 bytes
 .../android-0.1.1/p3-home/02-light-home-recent.png | Bin 0 -> 186093 bytes
 .../android-0.1.1/p3-home/03-dark-home-modules.png | Bin 0 -> 179180 bytes
 .../android-0.1.1/p3-home/04-dark-home-recent.png  | Bin 0 -> 185604 bytes
 .../android-0.1.1/p3-home/05-dark-home-all-off.png | Bin 0 -> 105103 bytes
 .../p3-home/06-light-home-all-off.png              | Bin 0 -> 105206 bytes
 .../p3-home/07-light-home-partial.png              | Bin 0 -> 143086 bytes
 .../p3-home/08-light-home-over-budget.png          | Bin 0 -> 183861 bytes
 .../android-0.1.1/p3-home/09-jvm-night-home.png    | Bin 0 -> 51230 bytes
 .../p3-home/10-light-home-budget-unset.png         | Bin 0 -> 170524 bytes
 evidence/android-0.1.1/p3-home/README.md           |  53 ++++
 evidence/android-0.1.1/release-build-0.1.1-p3.log  |  89 +++++++
 evidence/android-0.1.1/tests-0.1.1-p3-rerun.log    |  68 +++++
 evidence/android-0.1.1/tests-0.1.1-p3.log          |  68 +++++
 21 files changed, 860 insertions(+), 142 deletions(-)
```

## 2. P2 提交的逐文件增删行数（numstat）
```
46	0	PROGRESS.md
3	15	android/app/src/main/java/com/bookkeeper/app/ui/AiEntryActivity.kt
4	2	android/app/src/main/java/com/bookkeeper/app/ui/LedgerListActivity.kt
1	46	android/app/src/main/res/layout/activity_ai_entry.xml
31	13	android/app/src/main/res/layout/activity_ledger_list.xml
0	3	android/app/src/main/res/values/strings.xml
45	0	android/app/src/test/java/com/bookkeeper/app/ai/AiEntryActivityTest.kt
37	0	android/app/src/test/java/com/bookkeeper/app/ui/LedgerUiTest.kt
2	0	android/app/src/test/java/com/bookkeeper/app/ui/SecurityUiTest.kt
68	0	evidence/android-0.1.1/tests-0.1.1-p2.log
```

## 3. P1 收口 → P2 之间的全部提交
```
b2ea857|2026-09-18 14:20:49 +0800|Android 0.1.1 P2 入口收敛：流水页删导入并加右上角查账、AI 记账页删 5 个跳转
```

## 4. 禁改区域是否出现在 P2 diff（core / data / assets / build.gradle.kts / Manifest / Web / iOS）
```
(空：均未出现)
```

## 5. SecurityActivity / 其布局是否出现在 P2 diff
```
(空：未改动)
```

## 6. 被删字符串在 P2 提交前的引用数（删除前仅被自身定义引用）
```
list_import : 命中 0 行
nav_import : 命中 0 行
nav_security : 命中 0 行
```

## 7. P2 归档测试日志的血缘
```
ADD b2ea857|2026-09-18 14:20:49 +0800|Android 0.1.1 P2 入口收敛：流水页删导入并加右上角查账、AI 记账页删 5 个跳转
later modifications = []
work blob = ddb66c3ddc9ab696fff8e240827fc1583ccca748
b2ea857   = ddb66c3ddc9ab696fff8e240827fc1583ccca748
```

## 8. 当前 HEAD / branch / tags
```
HEAD = 1a272b608697fbdd225415d63d11da46c794b000
1a272b6|2026-09-19 10:20:05 +0800|Android 0.1.1 正式冻结登记（仅文档，追加）：冻结基线 commit 0915bd6 / 0.1.1 / versionCode 2 / dist/bookkeeper-0.1.1.apk / SHA-256 8BD0E5AA…DBBE19
branch = master
tags = []
```
# P1 Git 证据（只读抽取）

生成时间：2026-09-22 18:43:51

## 1. P1 相关 commit（元数据 + 统计）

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

### aab54f5
```
aab54f53401c8cbcba0c02b3b64464bbb137f2ab|2026-09-18 10:28:47 +0800|Bookkeeper Dev|Android 0.1.1 P1：本机偏好 + 「我的」及二级页面 + 底部导航 + 版本号
```
```
aab54f5 Android 0.1.1 P1：本机偏好 + 「我的」及二级页面 + 底部导航 + 版本号
 PROGRESS.md                                        |  79 +++++
 android/app/build.gradle.kts                       |   8 +-
 android/app/src/main/AndroidManifest.xml           |  19 ++
 .../main/java/com/bookkeeper/app/BookkeeperApp.kt  |   3 +
 .../com/bookkeeper/app/data/prefs/LocalPrefs.kt    | 112 ++++++++
 .../com/bookkeeper/app/ui/AppearanceSupport.kt     |  25 ++
 .../java/com/bookkeeper/app/ui/HomeActivity.kt     |   4 +-
 .../com/bookkeeper/app/ui/HomeModulesActivity.kt   |  82 ++++++
 .../com/bookkeeper/app/ui/ImportExportActivity.kt  | 251 ++++++++++++++++
 .../java/com/bookkeeper/app/ui/InfoPageActivity.kt | 167 +++++++++++
 .../com/bookkeeper/app/ui/ManualEntryActivity.kt   |   8 +
 .../bookkeeper/app/ui/ProfileAccountActivity.kt    | 157 ++++++++++
 .../java/com/bookkeeper/app/ui/ProfileActivity.kt  | 320 +++++++++++++++++++++
 .../java/com/bookkeeper/app/ui/SecurityActivity.kt | 242 +---------------
 .../main/java/com/bookkeeper/app/ui/SettingRows.kt | 189 ++++++++++++
 .../java/com/bookkeeper/app/ui/SettingsActivity.kt | 270 +++++++++++++++++
 .../src/main/res/drawable/ic_avatar_default.xml    |  20 ++
 .../app/src/main/res/drawable/ic_nav_profile.xml   |   8 +
 android/app/src/main/res/layout/activity_home.xml  |  10 +-
 .../src/main/res/layout/activity_home_modules.xml  |  31 ++
 .../src/main/res/layout/activity_import_export.xml |  31 ++
 .../app/src/main/res/layout/activity_info_page.xml |  33 +++
 .../app/src/main/res/layout/activity_profile.xml   |  27 ++
 .../main/res/layout/activity_profile_account.xml   |  31 ++
 .../app/src/main/res/layout/activity_security.xml  |  81 +-----
 .../app/src/main/res/layout/activity_settings.xml  |  31 ++
 android/app/src/main/res/values/ids.xml            |  59 ++++
 android/app/src/main/res/values/strings.xml        | 111 ++++++-
 android/app/src/main/res/values/themes.xml         |  45 +++
 .../bookkeeper/app/data/prefs/LocalPrefsTest.kt    | 104 +++++++
 .../bookkeeper/app/security/NoLedgerLeakTest.kt    |   5 +-
 .../java/com/bookkeeper/app/ui/DarkModeTest.kt     |   2 +-
 .../com/bookkeeper/app/ui/HomeModulesUiTest.kt     | 143 +++++++++
 .../test/java/com/bookkeeper/app/ui/HomeV1Test.kt  |   8 +-
 .../com/bookkeeper/app/ui/ImportExportUiTest.kt    | 174 +++++++++++
 .../com/bookkeeper/app/ui/ProfileAccountUiTest.kt  | 111 +++++++
 .../java/com/bookkeeper/app/ui/ProfileUiTest.kt    | 162 +++++++++++
 .../java/com/bookkeeper/app/ui/SecurityUiTest.kt   | 191 ++++--------
 .../java/com/bookkeeper/app/ui/SettingsUiTest.kt   | 239 +++++++++++++++
 evidence/android-0.1.1/tests-0.1.1-p1.log          |  68 +++++
 40 files changed, 3200 insertions(+), 461 deletions(-)
```

### 82ac503
```
82ac50300858066dea0505b4a16721965f4274aa|2026-09-18 10:48:18 +0800|Bookkeeper Dev|PROGRESS.md 结构修正：Android 0.1.1（P0/P1）原本被排在「## iOS 阶段」H2 之下，现整块移入 Android 区域并新增 H2「## Android 阶段（迭代中：Android 0.1.1，2026-09-17 起）」，置于「## iOS 阶段」之前
```
```
82ac503 PROGRESS.md 结构修正：Android 0.1.1（P0/P1）原本被排在「## iOS 阶段」H2 之下，现整块移入 Android 区域并新增 H2「## Android 阶段（迭代中：Android 0.1.1，2026-09-17 起）」，置于「## iOS 阶段」之前
 PROGRESS.md | 244 ++++++++++++++++++++++++++++++------------------------------
 1 file changed, 123 insertions(+), 121 deletions(-)
```

### cf0220c
```
cf0220c83e4de5cc1f48c40e0740495add880a14|2026-09-18 12:56:10 +0800|Bookkeeper Dev|PROGRESS.md 结构整理：改为「一、Web 端整体开发 / 二、Android 版本开发 / 三、iOS 版本开发 / 四、Android 版本迭代」四条主线
```
```
cf0220c PROGRESS.md 结构整理：改为「一、Web 端整体开发 / 二、Android 版本开发 / 三、iOS 版本开发 / 四、Android 版本迭代」四条主线
 PROGRESS.md | 400 +++++++++++++++++++++++++++++++-----------------------------
 1 file changed, 210 insertions(+), 190 deletions(-)
```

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

## 2. P0 收口 → P1 收口 之间的全部提交
```
3fc08b4|2026-09-18 13:03:10 +0800|Android 0.1.1 P1 文档收口：任务书 v4.2 追认 BookkeeperApp.kt 2 行外观接线 + PROGRESS 记录 P1 Reviewer 结论
cf0220c|2026-09-18 12:56:10 +0800|PROGRESS.md 结构整理：改为「一、Web 端整体开发 / 二、Android 版本开发 / 三、iOS 版本开发 / 四、Android 版本迭代」四条主线
82ac503|2026-09-18 10:48:18 +0800|PROGRESS.md 结构修正：Android 0.1.1（P0/P1）原本被排在「## iOS 阶段」H2 之下，现整块移入 Android 区域并新增 H2「## Android 阶段（迭代中：Android 0.1.1，2026-09-17 起）」，置于「## iOS 阶段」之前
aab54f5|2026-09-18 10:28:47 +0800|Android 0.1.1 P1：本机偏好 + 「我的」及二级页面 + 底部导航 + 版本号
```

## 3. P1 提交 aab54f5 的完整文件清单（含每文件增删行数）
```
79	0	PROGRESS.md
4	4	android/app/build.gradle.kts
19	0	android/app/src/main/AndroidManifest.xml
3	0	android/app/src/main/java/com/bookkeeper/app/BookkeeperApp.kt
112	0	android/app/src/main/java/com/bookkeeper/app/data/prefs/LocalPrefs.kt
25	0	android/app/src/main/java/com/bookkeeper/app/ui/AppearanceSupport.kt
2	2	android/app/src/main/java/com/bookkeeper/app/ui/HomeActivity.kt
82	0	android/app/src/main/java/com/bookkeeper/app/ui/HomeModulesActivity.kt
251	0	android/app/src/main/java/com/bookkeeper/app/ui/ImportExportActivity.kt
167	0	android/app/src/main/java/com/bookkeeper/app/ui/InfoPageActivity.kt
8	0	android/app/src/main/java/com/bookkeeper/app/ui/ManualEntryActivity.kt
157	0	android/app/src/main/java/com/bookkeeper/app/ui/ProfileAccountActivity.kt
320	0	android/app/src/main/java/com/bookkeeper/app/ui/ProfileActivity.kt
7	235	android/app/src/main/java/com/bookkeeper/app/ui/SecurityActivity.kt
189	0	android/app/src/main/java/com/bookkeeper/app/ui/SettingRows.kt
270	0	android/app/src/main/java/com/bookkeeper/app/ui/SettingsActivity.kt
20	0	android/app/src/main/res/drawable/ic_avatar_default.xml
8	0	android/app/src/main/res/drawable/ic_nav_profile.xml
5	5	android/app/src/main/res/layout/activity_home.xml
31	0	android/app/src/main/res/layout/activity_home_modules.xml
31	0	android/app/src/main/res/layout/activity_import_export.xml
33	0	android/app/src/main/res/layout/activity_info_page.xml
27	0	android/app/src/main/res/layout/activity_profile.xml
31	0	android/app/src/main/res/layout/activity_profile_account.xml
13	68	android/app/src/main/res/layout/activity_security.xml
31	0	android/app/src/main/res/layout/activity_settings.xml
59	0	android/app/src/main/res/values/ids.xml
110	1	android/app/src/main/res/values/strings.xml
45	0	android/app/src/main/res/values/themes.xml
104	0	android/app/src/test/java/com/bookkeeper/app/data/prefs/LocalPrefsTest.kt
3	2	android/app/src/test/java/com/bookkeeper/app/security/NoLedgerLeakTest.kt
1	1	android/app/src/test/java/com/bookkeeper/app/ui/DarkModeTest.kt
143	0	android/app/src/test/java/com/bookkeeper/app/ui/HomeModulesUiTest.kt
5	3	android/app/src/test/java/com/bookkeeper/app/ui/HomeV1Test.kt
174	0	android/app/src/test/java/com/bookkeeper/app/ui/ImportExportUiTest.kt
111	0	android/app/src/test/java/com/bookkeeper/app/ui/ProfileAccountUiTest.kt
162	0	android/app/src/test/java/com/bookkeeper/app/ui/ProfileUiTest.kt
51	140	android/app/src/test/java/com/bookkeeper/app/ui/SecurityUiTest.kt
239	0	android/app/src/test/java/com/bookkeeper/app/ui/SettingsUiTest.kt
68	0	evidence/android-0.1.1/tests-0.1.1-p1.log
```

## 4. core/**、data/db/**、DraftStore.kt 在 P1 提交中是否被改动
```
(空：P1 提交未触碰 core/**、data/db/**、DraftStore.kt)
```

## 5. Activity 声明数量：P0 收口 vs P1
```
4b2de9f : <activity> 出现次数 = 11
aab54f5 : <activity> 出现次数 = 17
```

## 6. 版本号（P1 提交）
```
// 当前版本 0.1.1（0.1.1 任务书 v4.1 §5-18：versionCode 1 → 2、versionName 0.1.0 → 0.1.1）。
versionCode = 2
versionName = "0.1.1"
```

## 7. P1 归档测试日志的来源与完整性
```
ADD aab54f5|2026-09-18 10:28:47 +0800|Android 0.1.1 P1：本机偏好 + 「我的」及二级页面 + 底部导航 + 版本号
later modifications = []
working-tree blob = 02fbbd92b69165da135c7173b68bb3d0c603f86f
aab54f5 blob      = 02fbbd92b69165da135c7173b68bb3d0c603f86f
```

## 8. 当前 HEAD / branch / tags
```
HEAD = 1a272b608697fbdd225415d63d11da46c794b000
1a272b6|2026-09-19 10:20:05 +0800|Android 0.1.1 正式冻结登记（仅文档，追加）：冻结基线 commit 0915bd6 / 0.1.1 / versionCode 2 / dist/bookkeeper-0.1.1.apk / SHA-256 8BD0E5AA…DBBE19
branch = master
tags = []
```
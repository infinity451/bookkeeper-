# P1 Freeze Record

- Freeze 时间：2026-09-22 19:14:54 +08:00
- 仓库：D:\Learn\bookkeeper
- 当前 Git HEAD：`1a272b608697fbdd225415d63d11da46c794b000`（`1a272b6|2026-09-19 10:20:05 +0800|Android 0.1.1 正式冻结登记（仅文档，追加）：冻结基线 commit 0915bd6 / 0.1.1 / versionCode 2 / dist/bookkeeper-0.1.1.apk / SHA-256 8BD0E5AA…DBBE19`）
- 当前分支 / tags：`master` / tags = []

## P1 对应历史 commit / 范围

| 项 | 值 |
|---|---|
| P1 起点（前序阶段） | `4b2de9f`（P0 收口，2026-09-17 23:38:26 +0800） |
| **P1 实现提交** | `aab54f5`（2026-09-18 10:28:47 +0800）—— 40 文件 / +3200 / −461 |
| P1 期间文档提交 | `82ac503`（10:48:18，PROGRESS 结构修正）、`cf0220c`（12:56:10，四主线结构） |
| **P1 收口提交** | `3fc08b4`（2026-09-18 13:03:10 +0800）—— 任务书 v4.2 追认 + PROGRESS 记录 Reviewer 结论 |
| P1 执行基线 | 任务书 v4.1；基线版本 Android 0.1.0 |
| 第三方结论 | Reviewer 2026-09-18：**Conditional Pass**（无 P0/P1；1×P2-1；5×P3）⇒ 追认后 **P1 关闭** |
| P1 之后最近的变更 | `3b9fab5`（P4，2026-09-18 23:54）重写 `ProfileActivity.kt` |

## Bundle 规模

- 文件总数（含 2 个自引用文件）：35
- 纳入清单：33（`reference/` 26 ／ `evidence/` 6 ／ 根文档 1）
- 排除（自引用）：P1-MANIFEST.json、P1-FREEZE.md

## 完整性校验

- **聚合 SHA-256**（排序规则：相对路径 **Ordinal 升序**，拼接 `path:sha256`）：`0934F11C2F41018CDDB04B1C796D0968D96E741D527D1A21E96DA1C4E757E78A`
- 逐文件 SHA-256 见 `P1-MANIFEST.json`（内容一致，字段名 `aggregateSha256` / `sha256`）。
- 排序口径说明：P0 Bundle 的聚合值按生成脚本的 **FullName 文化序** 计算，与本 Bundle 的 Ordinal 径序**不可直接比较**；完整性一律以**逐文件 SHA-256** 为准。

| 相对路径 | 类型 | 来源 | 大小(bytes) | SHA-256(前 16) |
|---|---|---|---|---|
| `P1-REVIEW-BUNDLE.md` | entry-doc | authored in this task | 25245 | `23020EF167172FA1` |
| `evidence/git-p1-commits.md` | git-evidence | generated in this task (read-only git commands) | 11115 | `F316E954101D708F` |
| `evidence/p1-recompute-2026-09-22.md` | recompute | generated in this task (version / manifest / log / P0-bundle integrity) | 5339 | `9A3DCF0FB8ABED69` |
| `evidence/p1-section-vs-current.md` | diff-evidence | generated in this task (byte compare of P1 section) | 538 | `C0F3B8DCC6953E68` |
| `evidence/p1-test-classes-at-aab54f5.md` | recompute | generated in this task (git ls-tree at aab54f5 / 4b2de9f) | 4828 | `9FCB100C22C6BB74` |
| `evidence/reviewer-p1-excerpt.md` | third-party-review | extracted verbatim from repo Reviewer.md (lines 3245-3361) | 11186 | `259AF0F950437945` |
| `evidence/tests-0.1.1-p1.log` | test-log(P1) | byte copy of repo evidence/android-0.1.1/tests-0.1.1-p1.log (introduced by aab54f5) | 4633 | `E7303753F71AED47` |
| `reference/ANDROID-0.1.1-TASKBOOK.v4.1-at-P1-start.md` | frozen-taskbook | git show 4b2de9f:ANDROID-0.1.1-TASKBOOK.md | 31672 | `AB0B63460D63A836` |
| `reference/ANDROID-0.1.1-TASKBOOK.v4.2-at-P1-closeout.md` | frozen-taskbook(closeout) | git show 3fc08b4:ANDROID-0.1.1-TASKBOOK.md | 32966 | `FDB8C537C9453DF0` |
| `reference/PROGRESS-p1-section.at-closeout.md` | progress-p1-section | extracted from git 3fc08b4:PROGRESS.md | 9848 | `5884C2C776951D1E` |
| `reference/PROGRESS-p1-section.current.md` | progress-p1-section-current | extracted from working-tree PROGRESS.md | 9848 | `5884C2C776951D1E` |
| `reference/PROGRESS.at-P1-closeout.full.md` | progress-at-P1 | git show 3fc08b4:PROGRESS.md | 140663 | `FDC02C319E265D9F` |
| `reference/REVIEW-RULE.md` | project-rule | copy of repo REVIEW-RULE.md (unchanged since P0) | 12495 | `B50CE646722677FE` |
| `reference/android-AndroidManifest.at-P1-aab54f5.txt` | manifest | git show aab54f5:android/app/src/main/AndroidManifest.xml | 4015 | `47EDF4FAE0F5EE08` |
| `reference/android-app-build.gradle.kts.at-P1-aab54f5.txt` | build-config | git show aab54f5:android/app/build.gradle.kts | 5318 | `EA6CC005C286CA17` |
| `reference/code-at-P1/aab54f5.AppearanceSupport.kt.txt` | code-at-P1 | git show aab54f5: <AppearanceSupport.kt> | 1025 | `F5ACFC292380CA2D` |
| `reference/code-at-P1/aab54f5.BookkeeperApp.kt.txt` | code-at-P1 | git show aab54f5: <BookkeeperApp.kt> | 2069 | `4179FF9C203C67AB` |
| `reference/code-at-P1/aab54f5.HomeActivity.kt.txt` | code-at-P1 | git show aab54f5: <HomeActivity.kt> | 14322 | `DE00964D254E52D2` |
| `reference/code-at-P1/aab54f5.HomeModulesActivity.kt.txt` | code-at-P1 | git show aab54f5: <HomeModulesActivity.kt> | 3471 | `42DD12B18E8EAF13` |
| `reference/code-at-P1/aab54f5.ImportExportActivity.kt.txt` | code-at-P1 | git show aab54f5: <ImportExportActivity.kt> | 10786 | `5929A9FDE7459DAC` |
| `reference/code-at-P1/aab54f5.InfoPageActivity.kt.txt` | code-at-P1 | git show aab54f5: <InfoPageActivity.kt> | 7166 | `E89FD477D3FCA884` |
| `reference/code-at-P1/aab54f5.LocalPrefs.kt.txt` | code-at-P1 | git show aab54f5: <LocalPrefs.kt> | 5214 | `F18464544AE7A55B` |
| `reference/code-at-P1/aab54f5.ManualEntryActivity.kt.txt` | code-at-P1 | git show aab54f5: <ManualEntryActivity.kt> | 8207 | `C850ECC2A864159D` |
| `reference/code-at-P1/aab54f5.ProfileAccountActivity.kt.txt` | code-at-P1 | git show aab54f5: <ProfileAccountActivity.kt> | 6684 | `94EC1238398278AC` |
| `reference/code-at-P1/aab54f5.ProfileActivity.kt.txt` | code-at-P1 | git show aab54f5: <ProfileActivity.kt> | 13211 | `AD8C1E28574080F3` |
| `reference/code-at-P1/aab54f5.SecurityActivity.kt.txt` | code-at-P1 | git show aab54f5: <SecurityActivity.kt> | 4844 | `CF33A565308D6F8A` |
| `reference/code-at-P1/aab54f5.SettingRows.kt.txt` | code-at-P1 | git show aab54f5: <SettingRows.kt> | 7390 | `3E186F3112F491D6` |
| `reference/code-at-P1/aab54f5.SettingsActivity.kt.txt` | code-at-P1 | git show aab54f5: <SettingsActivity.kt> | 12057 | `96E800A40E56242F` |
| `reference/layouts-at-P1/aab54f5.activity_home.xml.txt` | layout-at-P1 | git show aab54f5: res/layout/activity_home.xml | 18453 | `F8B294C31D95ED50` |
| `reference/layouts-at-P1/aab54f5.activity_import_export.xml.txt` | layout-at-P1 | git show aab54f5: res/layout/activity_import_export.xml | 1071 | `8E1F350E2A94E336` |
| `reference/layouts-at-P1/aab54f5.activity_profile.xml.txt` | layout-at-P1 | git show aab54f5: res/layout/activity_profile.xml | 979 | `707D5516B06AE786` |
| `reference/layouts-at-P1/aab54f5.activity_security.xml.txt` | layout-at-P1 | git show aab54f5: res/layout/activity_security.xml | 3976 | `656B6D0D048ACD12` |
| `reference/layouts-at-P1/aab54f5.activity_settings.xml.txt` | layout-at-P1 | git show aab54f5: res/layout/activity_settings.xml | 1044 | `08140767DA02A306` |

## 已确认项

1. P1 实现提交 `aab54f5` 存在且范围明确（40 文件 / +3200 / −461），含 10 个新页面与 13 个测试文件改动。
2. 版本号实测 `versionCode = 2` / `versionName = "0.1.1"`。
3. Manifest `<activity>` 数 11 → 17（+6），`exported="false"` 16 个，与 P1 记录一致。
4. 测试**类文件数** 42 → 48（+6），与 P1 记录「48 个测试类」一致（用例数 221 见「无法确认项」）。
5. P1 未触碰 `core/**`、`data/db/**`、`DraftStore.kt`、Web、iOS。
6. P1 归档测试日志由 `aab54f5` 引入、此后未修改；工作区 blob 与 P1 blob 相同。
7. P1 记录（PROGRESS P1 节）自收口以来**正文逐字未变**。
8. P1 有**第三方 Reviewer 结论**（Conditional Pass）并记录了独立重跑与 XML 统计方法。
9. P2-1 已由决策层裁决追认（任务书 v4.2），**P1 正式关闭**。
10. **P0 Bundle 未发生变化**（19 文件逐文件 SHA-256 全部一致，0 missing / 0 changed）。

## 无法确认项

1. P1 的 `221 tests / 0 failures / 0 errors / 4 skipped`：**原始 per-test XML 未归档**，只能引用 Reviewer 的 XML 统计记录。
2. 4 个 skipped 用例在 P1 状态的逐项名单。
3. P1 阶段无**视觉 / 真机**证据（按计划属 P5）。
4. 冻结资产校验脚本（`ios/tools/verify_frozen_assets.py`）在 P1 是否运行且全绿 —— 无执行证据。
5. P1 是否已推送至远端（Reviewer 记录当时 `origin/master = 3f5e0f9`）。
6. P1 当时本机环境（内存 / `JAVA_HOME` / 必需 Gradle 参数）不可复现。

## 已知问题（P1 当时，本 Freeze 未修复）

1. **P2-1**（已按裁决关闭的历史问题）：`BookkeeperApp.kt` 2 行越出任务书 v4.1 白名单；决策层 2026-09-18 **追认不回退**，以 v4.2 补登记 ⇒ P2-1 关闭、P1 关闭。
2. **P3-1** 四张信息页共用 `activity_info_page.xml`（建议 P4 拆分）。
3. **P3-2** 帮助与反馈「反馈渠道」为占位常量。
4. **P3-3** 导入入口收敛只完成一半（流水页「导入」与 AI 页 导入/月报/预算/数据/查账 跳转待 P2）。
5. **P3-4** 「我的」余额卡与首页「本月支出」模块的口径复核待 P3。
6. **P3-5** 本批未推送（`origin/master` 仍为 `3f5e0f9`）。
7. **P1 未做视觉重构 / 未做真机走查**（按计划属 P3/P4/P5）。
8. **环境类**：需固定 `-Pkotlin.compiler.execution.strategy=in-process` 等参数；Reviewer 首次复跑因 `JAVA_HOME` 失效而失败（非项目缺陷）。

---

**本次 Freeze 仅冻结 P1 Review 证据，不代表 P1 已通过 Reviewer 或 Owner 验收。**
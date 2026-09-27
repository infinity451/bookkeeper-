# P2 Freeze Record

- Freeze 时间：2026-09-22 20:05:54 +08:00
- 仓库：D:\Learn\bookkeeper
- 当前 Git HEAD：`1a272b608697fbdd225415d63d11da46c794b000`（`1a272b6|2026-09-19 10:20:05 +0800|Android 0.1.1 正式冻结登记（仅文档，追加）：冻结基线 commit 0915bd6 / 0.1.1 / versionCode 2 / dist/bookkeeper-0.1.1.apk / SHA-256 8BD0E5AA…DBBE19`）
- 当前分支 / tags：`master` / tags = []

## P2 对应历史 commit / 范围

| 项 | 值 |
|---|---|
| P2 起点（前序阶段） | `3fc08b4`（P1 收口，2026-09-18 13:03:10 +0800） |
| **P2 提交（实现 + 收口同一提交）** | `b2ea857`（2026-09-18 14:20:49 +0800）—— 10 文件 / +237 / −79 |
| P2 执行基线 | 任务书 **v4.2**（`3fc08b4` 版本；P2 期间未改动）；版本 Android 0.1.1（versionCode 2） |
| P2 之后（下一阶段起点） | `7683034`（P3 首页完整 UI 重构，2026-09-18 18:43:10） |
| 第三方结论 | Reviewer 2026-09-18：**Pass**（无 P0/P1/P2；4×P3）；独立重跑 `BUILD SUCCESSFUL in 3m 37s`、XML 统计 48 类 / 223 / 0 / 0 / 4 |

## Bundle 规模

- 文件总数（含 2 个自引用文件）：25
- 纳入清单：23（`reference/` 16 ／ `evidence/` 6 ／ 根文档 1）
- 排除（自引用）：P2-MANIFEST.json、P2-FREEZE.md

## 完整性校验

- **聚合 SHA-256**（排序规则：相对路径 **Ordinal 升序**，拼接 `path:sha256`）：`014BC162D2972B615D2192FF30C431AD8A3901C4FA0E28F0C3A47A01D12311CB`
- 逐文件 SHA-256 见 `P2-MANIFEST.json`（字段 `aggregateSha256` / `sha256`）。
- 跨 Bundle 说明：P0 / P1 / P2 三个 Freeze 的聚合值排序口径可能不同（P0 为 FullName 文化序，P1/P2 为 Ordinal 径序） → **跨 Bundle 完整性一律以逐文件 SHA-256 判定**。

| 相对路径 | 类型 | 来源 | 大小(bytes) | SHA-256(前 16) |
|---|---|---|---|---|
| `P2-REVIEW-BUNDLE.md` | entry-doc | authored in this task | 20447 | `3FD3E13EDE633FB7` |
| `evidence/git-p2-commits.md` | git-evidence | generated in this task (read-only git commands) | 5514 | `70B2D2086775810A` |
| `evidence/p2-recompute-2026-09-22.md` | recompute | generated in this task (scope / forbidden dirs / log lineage / P0-P1 bundle integrity) | 6343 | `AE6B2055BE03D430` |
| `evidence/p2-section-vs-current.md` | diff-evidence | generated in this task (byte compare of P2 section) | 417 | `CE6432C37F70EC24` |
| `evidence/p2-test-method-counts.md` | recompute | generated in this task (@Test counts at P0/P1/P2) | 807 | `DE3B5090A407DFBF` |
| `evidence/reviewer-p2-excerpt.md` | third-party-review(snapshot) | time-point snapshot extracted from repo Reviewer.md (lines 3490-3586) | 8390 | `2D5998CCB784AD2D` |
| `evidence/tests-0.1.1-p2.log` | test-log(P2) | byte copy of repo evidence/android-0.1.1/tests-0.1.1-p2.log (introduced by b2ea857) | 4633 | `A7BD5F5D6F932EF7` |
| `reference/ANDROID-0.1.1-TASKBOOK.v4.2-at-P2-start.md` | frozen-taskbook | git show 3fc08b4:ANDROID-0.1.1-TASKBOOK.md | 32966 | `FDB8C537C9453DF0` |
| `reference/PROGRESS-p2-section.at-P2.md` | progress-p2-section | extracted from git b2ea857:PROGRESS.md | 4287 | `4DE4C954A08EC436` |
| `reference/PROGRESS-p2-section.current.md` | progress-p2-section-current | extracted from working-tree PROGRESS.md | 4287 | `4DE4C954A08EC436` |
| `reference/PROGRESS.at-P2.full.md` | progress-at-P2 | git show b2ea857:PROGRESS.md | 144997 | `8010F5E28C3C59D5` |
| `reference/REVIEW-RULE.md` | project-rule | copy of repo REVIEW-RULE.md (unchanged since P0) | 12495 | `B50CE646722677FE` |
| `reference/android-app-build.gradle.kts.at-P2-b2ea857.txt` | build-config | git show b2ea857:android/app/build.gradle.kts | 5318 | `EA6CC005C286CA17` |
| `reference/android-strings.xml.at-P2-b2ea857.txt` | strings | git show b2ea857:android/app/src/main/res/values/strings.xml | 27705 | `03F43B65FDA55125` |
| `reference/code-at-P2/b2ea857.AiEntryActivity.kt.txt` | code-at-P2 | git show b2ea857: <AiEntryActivity.kt> | 16932 | `A3011587A3F53223` |
| `reference/code-at-P2/b2ea857.AiEntryActivityTest.kt.txt` | code-at-P2 | git show b2ea857: <AiEntryActivityTest.kt> | 8484 | `277D98833220AFE4` |
| `reference/code-at-P2/b2ea857.LedgerListActivity.kt.txt` | code-at-P2 | git show b2ea857: <LedgerListActivity.kt> | 7672 | `A165B5EB8DA1D638` |
| `reference/code-at-P2/b2ea857.LedgerUiTest.kt.txt` | code-at-P2 | git show b2ea857: <LedgerUiTest.kt> | 7912 | `6AC497CE5331DE63` |
| `reference/code-at-P2/b2ea857.SecurityActivity.kt.txt` | code-at-P2 | git show b2ea857: <SecurityActivity.kt> | 4844 | `CF33A565308D6F8A` |
| `reference/code-at-P2/b2ea857.SecurityUiTest.kt.txt` | code-at-P2 | git show b2ea857: <SecurityUiTest.kt> | 7510 | `A61196BAA1D5346D` |
| `reference/layouts-at-P2/b2ea857.activity_ai_entry.xml.txt` | layout-at-P2 | git show b2ea857: res/layout/activity_ai_entry.xml | 5488 | `E441BF390E0BF12A` |
| `reference/layouts-at-P2/b2ea857.activity_ledger_list.xml.txt` | layout-at-P2 | git show b2ea857: res/layout/activity_ledger_list.xml | 5524 | `269929E1A5263E30` |
| `reference/layouts-at-P2/b2ea857.activity_security.xml.txt` | layout-at-P2 | git show b2ea857: res/layout/activity_security.xml | 3976 | `656B6D0D048ACD12` |

## 已确认项

1. P2 提交 `b2ea857` 存在，范围 = 10 文件 / +237 / −79（3 个 ui 代码 + 2 布局 + strings + 3 测试 + PROGRESS + evidence）。
2. P2 未触碰 `core/**`、`data/**`、`assets/`、`build.gradle.kts`、`AndroidManifest.xml`、Web、iOS。
3. `SecurityActivity` 与其布局**不在 P2 diff 中**（与记录「未做任何改动」一致）。
4. 版本号在 P2 内为 `versionCode = 2` / `versionName = 0.1.1`。
5. 任务书在 P2 期间未改动（执行基线 = v4.2 @3fc08b4）。
6. P2 归档测试日志由 `b2ea857` 引入、此后未修改；工作区 blob 与 P2 blob 相同。
7. P2 记录（PROGRESS P2 节）自提交以来**正文逐字未变**。
8. 独立复算测试方法数 **220 → 222（+2）**，与「P1 221 → P2 223（+2）」方向与幅度一致。
9. P2 有**第三方 Reviewer 结论 = Pass**（无 P0/P1/P2），并记录机读复核与独立重跑方法。
10. **P0 / P1 Bundle 均未发生变化**（逐文件 SHA-256 全部一致）。

## 无法确认项

1. P2 的 `223 tests / 0 failures / 0 errors / 4 skipped`：**原始 per-test XML 未归档**，只能引用 Reviewer 的 XML 统计记录。
2. `@Test` 计数与 XML 用例数相差 1 的原因（P0/P1/P2 均差 1；差值一致但来源未确认）。
3. 4 个 skipped 用例在 P2 状态的逐项名单。
4. P2 阶段的视觉 / 真机表现（P2 未做视觉取证，Reviewer 亦未做人工走查）。
5. 冻结资产校验脚本在 P2 是否运行且全绿 —— 无执行证据。
6. P2 是否已推送至远端（Reviewer 记录当时 `origin/master = 3f5e0f9`）。

## 已知问题（P2 当时，本 Freeze 未修复）

1. **P3-1** AI 页「手动记账」形态：页内 `ai_manual`（手动选类目），非 `ManualEntryActivity` 导航入口；P2 前后均无该跳转（`ai_nav_manual` 计数 0/0）→ 既有形态，非本批删除。
2. **P3-2** 查账入口视觉：复用既有 `bg_chip`、无硬编码色值；卡片化/字阶留 P4。
3. **P3-3** 本批仍未推送（`origin/master` = `3f5e0f9`）。
4. **P3-4** 文档口径延续：`3fc08b4` 已把 P1 的 P2-1 以任务书 v4.2 追认关闭（不需回退代码）。
5. **P2 无视觉重构**（只做入口收敛）；UI 2.0 视觉留 P3/P4。
6. **未做真机/模拟器人工走查**（按 P5 计划）。
7. **环境类**：需 `-Pkotlin.compiler.execution.strategy=in-process` 等参数；P1 阶段曾出现 `JAVA_HOME` 失效。
8. **本次取证新发现的事实差异**：`@Test` 注解数（222）比 XML 报告用例数（223）少 1 —— 登记为事实，来源未确认，未做推断。

---

**本次 Freeze 仅冻结 P2 Review 证据，不代表 P2 已通过 Reviewer 或 Owner 验收。**
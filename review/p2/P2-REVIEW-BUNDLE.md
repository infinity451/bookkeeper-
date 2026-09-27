# Bookkeeper · P2 Retrospective Review Bundle

> **性质**：对**已完成的 P2 阶段**做回溯取证与冻结，供独立 Reviewer 使用。
> **本任务只做：确定范围 → 整理证据 → 校验 → Freeze**；不修复 P2 问题、不进入 P3。
> 生成时间：2026-09-22 ｜ 仓库：`D:\Learn\bookkeeper` ｜ 冻结时 HEAD：`1a272b608697fbdd225415d63d11da46c794b000`

**路径约定**：`reference/…` 与 `evidence/…` 指**本 Bundle 内部**；前缀 `repo:` 指**仓库根目录**下的路径。

---

## 0. 使用须知

1. **不得用当前状态冒充 P2 状态**：本 Bundle 中「P2 当时」的文件均取自 **git commit `b2ea857`**（P2 提交）；当前工作区同名文件可能已被 **P3/P4** 改写（已逐项标注，见 §B4）。
2. **P2 是三个阶段中唯一得到 Reviewer「Pass」结论的阶段**（无 P0/P1/P2）；该结论为**第三方记录**，本 Bundle 只做取证与冻结。
3. `repo:Reviewer.md` 是**活文档**（正被外部 Reviewer 进程持续写入）——本 Bundle 冻结的是其 P2 条目的**时间点快照**，Freeze 不覆盖该文件本身。
4. 证据优先级（`REVIEW-RULE.md`）：Owner 决定 → 冻结任务书 → 冻结基线/Gold/Boundary → 实际代码/测试/Git/构建 → PROGRESS → Executor 说明 → Reviewer 推测。

---

## A. P2 Scope

### A1. P2 的正式目标与范围

**来源**：`repo:PROGRESS.md` 的 P2 节（提交 `b2ea857` 引入，与当前工作区**正文逐字一致**，见 `evidence/p2-section-vs-current.md`）。
原文首句：

> 「**范围**（任务书 v4.2 决策 18 / 24 / 25 与 v4.1②③；P2 只做入口收敛，**不提前做首页与全局 UI 2.0**）」

| # | P2 交付项 | 依据 |
|---|---|---|
| 1 | **流水页删导入**（决策 24）：`activity_ledger_list.xml` 删除「导入」按钮 `list_import` 与 `LedgerListActivity` 对应跳转；本页不再提供任何导入入口 | 决策 24 |
| 2 | **流水页右上角新增「查账」入口**（决策 18）：标题行改为「标题 + 右上角查账 chip」（新 id `list_ask`，复用既有 `bg_chip`，无硬编码色值）→ 进 `AskActivity`；**不加搜索框**（决策 21 流水搜索不做） | 决策 18 / 21 |
| 3 | **AI 记账页入口收敛**：删除 `ai_nav_import` / `ai_nav_report` / `ai_nav_budget` / `ai_nav_security` / `ai_nav_ask` **五个**入口整行按钮阵 + `AiEntryActivity` 五处跳转接线；**保留**「手动选类目」「流水」与 AI 候选确认链路（行为零改动） | 决策 18 / 24 + v4.1② |
| 4 | **导入唯一入口保持**（决策 4 / 24）：App 内唯一导入入口仍为「我的 → 导入 / 导出 → 导入账单」；底部导航、AI 页、流水页均无导入入口（本阶段删除最后两处） | 决策 4 / 24 |
| 5 | **隐私与安全定位不变**（决策 25）：`SecurityActivity` **未做任何改动**，未恢复导入/导出/恢复/API Key | 决策 25 |
| 6 | **顺带清理同口径失效文案**：删除已无引用的 `list_import`、`nav_import`、`nav_security`；**保留**仍被底部导航使用的 `nav_report` / `nav_budget` | 与 P1 删 `nav_import_label` 同口径 |

### A2. P2 的边界（明确不做）

P2 记录「**未做（如实）**」原文：

> 「未改 `core/**`、`data/db/**`、`data/prefs/**`（含 `DraftStore.kt`）、冻结资产、Web、iOS；未改 `SecurityActivity`；未新增 / 删除任何依赖；未做首页重构、月报自绘图表、全局 UI 2.0（属 P3 / P4）；未触碰流水搜索、待确认账单、通知监听等不做事项。」

并如实标注「本轮只做入口收敛，不做视觉重构」；流水页「新增」（`list_add`）入口**保留**。

### A3. P2 的验收要求

| 层级 | 内容 | 证据 |
|---|---|---|
| 任务书侧 | 任务书 **v4.2** 的决策 18 / 21 / 24 / 25 与 v4.1 的 ②③ 澄清；§5 验收标准为整版 20 条（其中导航第 1 条、导入唯一入口第 10 条、查账可达第 11 条、AI 页入口收敛第 12 条与 P2 直接相关） | `reference/ANDROID-0.1.1-TASKBOOK.v4.2-at-P2-start.md` |
| 阶段侧 | **第三方 Reviewer 逐项核对 ①–⑪**（含机读检查：`ai_nav_*` 残留 0、`ImportActivity` 全仓唯一调用点、被删字符串引用数 0、`SecurityActivity` 不在 diff），并**本机强制重跑全量单测** | `evidence/reviewer-p2-excerpt.md` |
| 结论 | **Pass**（无 P0/P1/P2；4 条 P3 记录项）→ 允许进入 P3 | 同上 |

> P2 与 P1 的关键差别：**P1 = Conditional Pass（1×P2）**；**P2 = Pass（无 P0/P1/P2）**。

### A4. P2 的实际产物

| 产物 | 内容 | 证据 |
|---|---|---|
| 代码 | `b2ea857`：**10 个文件、+237 / −79**；其中 `AiEntryActivity.kt`（+3/−15）、`LedgerListActivity.kt`（+4/−2）、`activity_ai_entry.xml`（+1/−46）、`activity_ledger_list.xml`（+31/−13）、`values/strings.xml`（−3） | `evidence/git-p2-commits.md`；`evidence/p2-recompute-2026-09-22.md` §1 |
| 测试 | 新增 2 个用例：`LedgerUiTest.listDropsImportEntryAndAskChipOpensAskPage`（+37）、`AiEntryActivityTest.aiPageKeepsManualAndLedgerEntriesAndDropsTheRest`（+45）；`SecurityUiTest` 新增 1 条断言（+2 行） | 同上 |
| 测试日志 | `repo:evidence/android-0.1.1/tests-0.1.1-p2.log`（68 行，由 `b2ea857` 引入，**此后未修改**；本次字节复制归档） | `evidence/tests-0.1.1-p2.log` |
| 文档 | `PROGRESS.md` P2 记录（+46 行） | `reference/PROGRESS-p2-section.at-P2.md` |

### A5. P2 的基线与收口 commit

| 项 | 值 | 证据 |
|---|---|---|
| 前序阶段（P2 起点） | **P1 收口 `3fc08b4`**（2026-09-18 13:03:10） | `evidence/git-p2-commits.md` |
| 执行任务书 | **v4.2**（`3fc08b4` 版本；**P2 期间未改动**，见 `evidence/p2-recompute-2026-09-22.md` §2） | `reference/ANDROID-0.1.1-TASKBOOK.v4.2-at-P2-start.md` |
| 版本基线 | Android **0.1.1**（`versionCode 2` / `versionName "0.1.1"`，P2 **未改**） | `reference/android-app-build.gradle.kts.at-P2-b2ea857.txt` |
| **P2 提交（收口）** | **`b2ea857`**（2026-09-18 14:20:49 +0800）—— hmm，见下方更正 | `evidence/git-p2-commits.md` |
| 下一阶段起点 | `7683034`（P3 首页重构，2026-09-18 18:43:10） | 同上 |

> 更正：P2 为**单提交阶段**，`b2ea857` 同时是 P2 的**实现提交与收口提交**（该提交内即含 PROGRESS 记录与 evidence 日志）；其后 `cba38dd`（P3 稳定性修复）、`7683034`（P3）均属 P3。

---

## B. Historical State

### B1. 时间线（客观事实）

| 时间（+0800） | 事件 | 证据 |
|---|---|---|
| 2026-09-18 13:03:10 | P1 收口 `3fc08b4`（任务书 v4.2；**P2 起点**） | `evidence/git-p2-commits.md` |
| **2026-09-18 14:06:21** | `repo:evidence/android-0.1.1/tests-0.1.1-p2.log` 写入磁盘（mtime） | `evidence/p2-recompute-2026-09-22.md` §4 |
| **2026-09-18 14:20:49** | commit `b2ea857`：**P2 入口收敛**（10 文件 / +237 / −79） | `evidence/git-p2-commits.md` |
| 2026-09-18（当日） | **Reviewer 出具 P2 评审：Pass**（无 P0/P1/P2；4×P3），并**独立重跑全量单测**（`BUILD SUCCESSFUL in 3m 37s`，由 XML 统计 48 类 / 223 / 0 / 0 / 4） | `evidence/reviewer-p2-excerpt.md` |
| 2026-09-18 18:43:10 | commit `7683034`：**P3** 首页完整 UI 重构（P2 之后） | `evidence/p2-recompute-2026-09-22.md` §7 |
| 2026-09-18 20:31 / 23:54 | `cba38dd`（P3 稳定性修复）、`3b9fab5`（P4） | 同上 |

### B2. 能确认什么（有直接证据）

| # | 可确认事实 | 证据 |
|---|---|---|
| C1 | P2 提交 = `b2ea857`（2026-09-18 14:20:49），**10 文件 / +237 / −79** | `evidence/git-p2-commits.md` |
| C2 | P2 改动面**仅** `ui/AiEntryActivity.kt`、`ui/LedgerListActivity.kt`、2 个布局、`values/strings.xml`、3 个测试文件、`PROGRESS.md`、evidence 日志 | `evidence/p2-recompute-2026-09-22.md` §1 |
| C3 | P2 **未触碰** `core/**`、`data/**`、`assets/`、`build.gradle.kts`、`AndroidManifest.xml`、Web（`app/`、`tests/`）、iOS（`ios/`）（`git show --name-only` 为空） | 同上 §3 |
| C4 | **`SecurityActivity` 与其布局不在 P2 diff 中** —— 与 P2 记录「未做任何改动」一致 | 同上 §3 |
| C5 | 版本号在 P2 内为 `versionCode = 2` / `versionName = "0.1.1"`（P2 仅删 3 条字符串，未改版本） | 同上 §1 |
| C6 | 任务书在 P2 期间**未改动**（`git diff 3fc08b4..b2ea857 -- ANDROID-0.1.1-TASKBOOK.md` 为空） | 同上 §2 |
| C7 | P2 归档测试日志由 `b2ea857` 引入、**此后无修改提交**；工作区 blob 与 P2 blob **相同** | 同上 §4 |
| C8 | **P2 记录未被改写**：`b2ea857` 的 P2 节与当前工作区 P2 节**正文逐字一致** | `evidence/p2-section-vs-current.md` |
| C9 | **测试方法数独立复算 +2**：`@Test` 注解数 P1 `aab54f5` = **220** → P2 `b2ea857` = **222**（与「+2 用例」方向与幅度一致） | `evidence/p2-test-method-counts.md` |
| C10 | **第三方 Reviewer 结论为 Pass**：机读复核项包含 `ai_nav_*` 残留 0、`ImportActivity` 全仓唯一调用点 = `ImportExportActivity`、被删 3 条字符串引用数 0、`SecurityActivity` 不在 diff；并记录独立重跑与 XML 统计 | `evidence/reviewer-p2-excerpt.md` |
| C11 | **P0 / P1 Bundle 均未发生变化**（逐文件 SHA-256 全部一致） | `evidence/p2-recompute-2026-09-22.md` §6 |

### B3. Reviewer 的独立验证（第三方记录要点）

原文见 `evidence/reviewer-p2-excerpt.md`，关键方法与结论：

- 逐项核对 ①–⑪；两条新用例做了「视图树文案存在/不存在」+ **`performClick()` 后 `nextStartedActivity` 目标断言**（跳转级证据）。
- 机读检查：`ai_nav_*` 布局/代码残留 = 0；`ImportActivity::class.java` 全仓唯一调用点 = `ImportExportActivity`；被删字符串删除前引用数 = 0（无悬空资源）；仍被底部导航使用的 `nav_report`/`nav_budget` 未删。
- 「未提前进入 P3/P4」：本批仅 3 个 `ui/**` + 1 个 `values/strings.xml` + 3 个测试 + PROGRESS + evidence；`HomeActivity` / `ReportActivity` / themes / 全局 UI 文件未触碰；diff 中无图表/Canvas 代码。
- **本机强制重跑**（先清结果目录）：`BUILD SUCCESSFUL in 3m 37s`、`29 actionable tasks: 29 executed`、退出码 0，并由 **XML 独立统计** = 48 类 / **223** / 0 / 0 / 4（与 P1 的 221 相比 +2）。
- 如实标注：**未做真机/模拟器人工走查**（按 P5 计划）；未推送状态见 P3-3。

### B4. 当前状态 ≠ P2（提示）

| 文件 | P2 之后是否被改动 | 说明 |
|---|---|---|
| `ui/AiEntryActivity.kt` / `activity_ai_entry.xml` | **是**（P4 `3b9fab5` 等） | 当前文件不代表 P2 状态；本 Bundle 的 `reference/` 使用 `git show b2ea857:` |
| `ui/LedgerListActivity.kt` / `activity_ledger_list.xml` | **是**（P4 `3b9fab5`） | 同上 |
| `values/strings.xml` | **是**（P3/P4 增加文案） | 同上 |
| `repo:evidence/android-0.1.1/tests-0.1.1-p2.log` | **否** | 与 P2 提交一致（blob 相同） |

### B5. 不能确认什么

| # | 无法确认项 | 原因 |
|---|---|---|
| N1 | P2 的 **223 tests / 0 failures / 0 errors / 4 skipped** 的**原始 XML** | 归档日志无计数行，per-test XML 未入库（§E-L1）；只有 Reviewer 的 XML 统计记录 |
| N2 | `@Test` 注解数与 XML 用例数**相差 1** 的原因 | 独立复算得 220（P1）/222（P2），比 XML 报告的 221/223 各少 1；差值方向一致（+2），但**差 1 的来源未确认**（参数化/嵌套/继承等均属推测） |
| N3 | 4 个 skipped 用例的逐项名单（P2 状态） | 同 N1 |
| N4 | P2 阶段的**视觉/真机**表现（查账 chip 的实际观感等） | P2 明确只做入口收敛、Reviewer 亦未做人工走查；视觉取证按计划属 P5 |
| N5 | 冻结资产校验脚本在 P2 是否运行并全绿 | P2 记录与归档中无该脚本的 P2 运行日志（§E-L4） |
| N6 | P2 是否已推送 | Reviewer 记录当时 `origin/master` 仍为 `3f5e0f9`（本地提交）；本 Bundle 未查询远端 |

---

## C. Evidence Map（P2 要求 → 证据 → 文件位置）

| # | P2 要求 | 证据 | 文件位置 | 状态 |
|---|---|---|---|---|
| R1 | 流水页删除导入入口 | P2 当时布局/代码（`list_import` 已从布局移除）+ Reviewer ①（含点击目标断言） | `reference/layouts-at-P2/b2ea857.activity_ledger_list.xml.txt`、`reference/code-at-P2/b2ea857.LedgerListActivity.kt.txt`；`evidence/reviewer-p2-excerpt.md` | ✅ 已确认 |
| R2 | 流水页新增右上角「查账」入口 → `AskActivity` | 同上（新 id `list_ask`）+ Reviewer ① 的 `nextStartedActivity == AskActivity` | 同上；`evidence/git-p2-commits.md`（numstat +31/−13） | ✅ 已确认 |
| R3 | AI 记账页删除 5 个入口、保留 3 项 | P2 当时 `activity_ai_entry.xml`（−46 行）/`AiEntryActivity.kt`（−15 行）+ Reviewer ②③ | `reference/layouts-at-P2/…`、`reference/code-at-P2/…` | ✅ 已确认 |
| R4 | 导入唯一入口保持 | Reviewer ④ 机读（`ImportActivity` 全仓唯一调用点 = `ImportExportActivity`） | `evidence/reviewer-p2-excerpt.md` | ✅ 已确认（第三方机读） |
| R5 | `SecurityActivity` 未改动 | `git show --name-only b2ea857 -- …SecurityActivity.kt …/activity_security.xml` 为空 + Reviewer ⑤ | `evidence/p2-recompute-2026-09-22.md` §3 | ✅ 已确认 |
| R6 | 删除 3 条无引用字符串、保留仍在用的文案 | P2 当时 `strings.xml`（−3）+ Reviewer ⑥ 机读引用数 0 | `reference/android-strings.xml.at-P2-b2ea857.txt` | ✅ 已确认 |
| R7 | 未提前进入 P3/P4（无首页/图表/全局 UI 改动） | P2 提交文件清单 + Reviewer ⑦ | `evidence/git-p2-commits.md`；`evidence/reviewer-p2-excerpt.md` | ✅ 已确认 |
| R8 | 禁改目录零变更 | `git show --name-only` 对 core/data/assets/build/Manifest/Web/iOS 为空 + Reviewer ⑧ | `evidence/p2-recompute-2026-09-22.md` §3 | ✅ 已确认 |
| R9 | 测试不下降（P1 221 → P2 223） | 归档日志（`BUILD SUCCESSFUL in 2m 27s`）+ **`@Test` 独立复算 220→222** + Reviewer 的 XML 统计 223 | `evidence/tests-0.1.1-p2.log`；`evidence/p2-test-method-counts.md`；`evidence/reviewer-p2-excerpt.md` | ⚠️ 部分确认（方向与幅度一致；绝对用例数依赖 Reviewer 记录） |
| R10 | PROGRESS 记录真实、未提前记录 P3/P4 | Reviewer ⑪ + 本节 §B2-C8（记录未被改写） | `evidence/reviewer-p2-excerpt.md`；`evidence/p2-section-vs-current.md` | ✅ 已确认 |
| R11 | Reviewer 结论 Pass | Reviewer.md P2 条目（时间点快照） | `evidence/reviewer-p2-excerpt.md` | ✅ 已确认（第三方记录） |

---

## D. Known Issues（P2 当时已知、**本 Bundle 未修复**）

| # | 问题 | P2 当时状态 | 当前状态 |
|---|---|---|---|
| D1 | **P3-1 AI 页「手动记账」形态**：该页的「手动」是页内 `ai_manual`（**手动选类目**），**不是**跳转 `ManualEntryActivity` 表单的入口；Reviewer 机读确认 P2 前后该页**均无** `ManualEntryActivity` 跳转（`ai_nav_manual` 计数 0/0）→ **非本批删除**，属既有形态 | 记录（Reviewer「不建议本批处理」） | **未处理**（P4 可评估） |
| D2 | **P3-2 查账入口的视觉**：用既有 `bg_chip` 呈现、无硬编码色值；卡片化/字号字阶留待 P4 | 记录 | **未处理**（P4 范围） |
| D3 | **P3-3 本批仍未推送**：`origin/master` = `3f5e0f9`，P0/P1/P2 均仅存在本地 | Reviewer 记录（非缺陷） | **未处理**（本 Bundle 未查远端） |
| D4 | **P3-4 文档口径延续**：`3fc08b4` 已把 P1 的 P2-1 以任务书 v4.2「追认 2 行外观接线」关闭，不需回退代码 | Reviewer 确认代码未被改动 | **已关闭（历史事实）** |
| D5 | **P2 无视觉重构**：只做入口收敛；UI 2.0 视觉（首页/其余页面）留 P3/P4 | 执行者与 Reviewer 均如实标注 | **未处理**（按计划） |
| D6 | **未做真机/模拟器人工走查** | Reviewer 如实标注（按 P5 计划） | **未处理** |
| D7 | **环境类**：本机需 `-Pkotlin.compiler.execution.strategy=in-process` 等参数；P1 阶段曾出现 `JAVA_HOME` 失效导致复跑失败 | 规避后成功（非项目缺陷） | **未根本解决** |
| D8 | **`@Test` 注解数与 XML 用例数相差 1**（P2 独立复算 222 vs 报告 223） | 本次取证新发现的事实差异（**非已知缺陷**，来源未确认） | **未处理**（B5-N2 已登记；未做推断） |

---

## E. Evidence Limitations（历史证据缺口）

| # | 限制 | 影响 | 本 Bundle 的处理 |
|---|---|---|---|
| **L1** | **P2 的 per-test XML 未归档**：日志（68 行）只有 Gradle 控制台输出，无「48 / 223 / 0 / 0 / 4」计数行 | 绝对用例数无法从归档原始复算 | 归档日志 + 独立 `@Test` 计数（+2 方向一致）+ Reviewer 的 XML 统计记录，三者并列标注强度差异 |
| **L2** | P2 **没有阶段专属验收条款**（任务书 §5 为整版验收） | 「P2 是否达验收」依赖 Reviewer 结论 | 已记录 Reviewer **Pass**（无 P0/P1/P2） |
| **L3** | **P2 未推送**（`origin/master = 3f5e0f9`） | 远端无 P2 证据 | 记录为事实；未做网络操作 |
| **L4** | **冻结资产校验脚本在 P2 无执行证据** | 无法确认 P2 期间该校验是否运行/全绿 | 记录为「无法确认」；不做推断 |
| **L5** | **P2 归档目录当前 ≠ P2 状态**：`repo:evidence/android-0.1.1/` 在 P2 之后新增了 P3/P4/P5 的截图与日志 | 直接取当前目录会失真 | 明确 P2 新增归档仅 1 个文件（`tests-0.1.1-p2.log`） |
| **L6** | **P2 交付代码已被 P4 改写** | 当前工作区不代表 P2 | `reference/code-at-P2/`、`reference/layouts-at-P2/` 全部取自 `git show b2ea857:` |
| **L7** | **P2 阶段无视觉/真机证据** | 无法判断实际观感 | 记录为限制 |
| **L8** | **`repo:Reviewer.md` 是活文档**：正被外部 Reviewer 进程持续写入（本任务期间观察到追加其它阶段内容，行号整体下移） | 直接引用行号会失效 | 冻结**时间点快照**（本次抽取行 3490–3586），并在快照头部登记抽取时的 mtime / size / SHA-256；Freeze 不覆盖该活文档 |
| **L9** | **Bundle 聚合哈希口径**：P0 Freeze 用 FullName 文化序、P1 Freeze 用相对路径 Ordinal 序 | 跨 Bundle 聚合值不可直接比较 | 本 Bundle 沿用 **Ordinal 序**并在 Freeze 注明；**跨 Bundle 完整性一律以逐文件 SHA-256 判定**（P0/P1 本次均 0 changed） |

---

## F. Bundle 目录结构

```text
review/p2/
├── P2-REVIEW-BUNDLE.md          ← 本文件（Reviewer 入口）
├── P2-MANIFEST.json             ← 文件清单（路径 / 类型 / 来源 commit / 大小 / SHA-256）
├── P2-FREEZE.md                 ← 本次冻结记录（含 Ordinal 聚合哈希）
├── reference/
│   ├── ANDROID-0.1.1-TASKBOOK.v4.2-at-P2-start.md    ← P2 执行基线（git 3fc08b4，P2 期间未改）
│   ├── REVIEW-RULE.md                                 ← 项目评审规则
│   ├── PROGRESS.at-P2.full.md                         ← P2 提交时的 PROGRESS 全文
│   ├── PROGRESS-p2-section.at-P2.md                   ← P2 节（提交时）
│   ├── PROGRESS-p2-section.current.md                 ← P2 节（当前，用于逐字比对）
│   ├── android-app-build.gradle.kts.at-P2-b2ea857.txt ← 版本号证据（0.1.1 / 2）
│   ├── android-strings.xml.at-P2-b2ea857.txt          ← 字符串删除/保留证据
│   ├── code-at-P2/                                    ← P2 当时代码（3 个主代码 + 3 个测试文件）
│   └── layouts-at-P2/                                 ← P2 当时布局（3 个 XML）
└── evidence/
    ├── tests-0.1.1-p2.log              ← P2 归档测试日志（字节复制）
    ├── reviewer-p2-excerpt.md          ← Reviewer.md 的 P2 条目时间点快照
    ├── git-p2-commits.md               ← commit 元数据 / numstat / 禁改路径 / 日志血缘
    ├── p2-section-vs-current.md        ← P2 记录是否被改写
    ├── p2-test-method-counts.md        ← P0/P1/P2 的 @Test 计数独立复算
    └── p2-recompute-2026-09-22.md      ← 本次复核（范围/禁改区域/日志/P0-P1 Bundle 完整性/后续变化）
```

# Bookkeeper · P2 阶段独立审查报告

> **审查对象**：`Android 0.1.1` 阶段 **P2「入口收敛」**。
> **审查基线**：仓库 HEAD `1a272b608697fbdd225415d63d11da46c794b000`；P2 Bundle 冻结 2026-09-22 20:05。
> **审查时间**：2026-09-22 20:15 起。**审查者**：独立 Reviewer（无历史会话上下文）。
>
> **本报告给出审查结论，不给出 PASS / CLOSED。** 是否接受 P2 由 Owner 决定。
> **未修改** `PROGRESS.md`、`Reviewer.md`、Android、Taskbook、Penpot 或任何冻结 Bundle。
> 本报告**未**改动 P0 / P1 Bundle，亦**未**改动任何历史审查记录。

---

## 1. Review Scope

### 1.1 实际检查的材料

| 类别 | 材料 |
|---|---|
| 项目规则 | `review/p2/reference/REVIEW-RULE.md` |
| P2 Bundle | `P2-REVIEW-BUNDLE.md`、`P2-MANIFEST.json`、`P2-FREEZE.md` |
| Bundle evidence | `git-p2-commits.md`、`p2-recompute-2026-09-22.md`、`p2-section-vs-current.md`、`p2-test-method-counts.md`、`reviewer-p2-excerpt.md`、`tests-0.1.1-p2.log` |
| Bundle reference | 任务书 v4.2（P2 起点）、`build.gradle.kts`@P2、`strings.xml`@P2、`code-at-P2/`（3 主代码 + 3 测试）、`layouts-at-P2/`（3 XML）、P2 节 at-P2 / current |
| 仓库原始来源 | `git show/diff/log/ls-tree/grep`（`3fc08b4` / `aab54f5` / `b2ea857` / `HEAD`）、`Reviewer.md`、`PROGRESS.md`、`evidence/android-0.1.1/` |
| 前序审查 | 本次会话已完成的 P0、P1 独立审查（`review/p0/`、`review/p1/`） |

### 1.2 本次实际做的独立复算 / 比对

- `git show --numstat b2ea857`（逐文件与总计）
- `git show <rev>:build.gradle.kts`（版本号）；`git diff 3fc08b4..b2ea857 -- ANDROID-0.1.1-TASKBOOK.md`
- 布局 id 集合提取与 diff（`activity_ledger_list.xml`、`activity_ai_entry.xml` @ `3fc08b4`/`aab54f5` vs `b2ea857`）
- `git diff 3fc08b4..b2ea857 -- strings.xml`（逐条删除项）；按 key 复算引用
- `git grep "ImportActivity::class.java"` @ `b2ea857`
- `git show --name-only b2ea857`（禁改路径 / SecurityActivity / P3-P4 文件是否被触碰）
- 逐行阅读两条新用例与 `SecurityUiTest` 增量
- `git grep -o "@Test"` @ `aab54f5`、`b2ea857`；`@Ignore` / `Assume.assumeTrue` 扫描
- `diff` P2 节 at-P2 vs current；`diff` 现行 `Reviewer.md` 的 P2 条目 vs `reviewer-p2-excerpt.md`
- 逐文件 `sha256sum` 比对 **P0（19）/ P1（33）/ P2（23）** 三份 MANIFEST

### 1.3 本次**未**覆盖

- 未审 P3、P4、P5（超出范围）。
- 未重新执行 Android 全量单测（归档无 per-test XML；本机无构建上下文）。
- 未做真机 / 模拟器 UI 走查（P2 本身未做视觉取证）。
- 未使用 Penpot / 设计材料（与 P2 无关）。

---

## 2. Verified

以下事实均由本次审查**独立复算或独立比对**确认，未采信 Bundle 结论。

### 2.1 P2 范围与产物

| # | 事实 | 我的独立验证 |
|---|---|---|
| V1 | `b2ea857` = **10 个文件 / +237 / −79**（2026-09-18 14:20:49） | `git show --numstat` 汇总 ✅ |
| V2 | **逐文件增删与 Bundle §A4 完全一致**：`PROGRESS.md` +46；`AiEntryActivity.kt` **+3/−15**；`LedgerListActivity.kt` **+4/−2**；`activity_ai_entry.xml` **+1/−46**；`activity_ledger_list.xml` **+31/−13**；`strings.xml` **−3**；`AiEntryActivityTest.kt` +45；`LedgerUiTest.kt` +37；`SecurityUiTest.kt` +2；`tests-0.1.1-p2.log` +68 | 逐文件 numstat ✅ |
| V3 | 改动面仅 3 个 `ui/**` + 1 个 `res/values/strings.xml` + 3 个测试 + `PROGRESS.md` + 1 个 evidence 日志（**与 Bundle C2 一致**） | 文件清单 ✅ |
| V4 | **版本号未变**：`versionCode = 2` / `versionName = "0.1.1"`（P2 未改版本） | `git show b2ea857:...build.gradle.kts` ✅ |
| V5 | **任务书在 P2 期间未改动**：`git diff 3fc08b4..b2ea857 -- ANDROID-0.1.1-TASKBOOK.md` = **空** | ✅ |

### 2.2 P2 六项交付实现（逐条核对决策 18 / 21 / 24 / 25 与 v4.1②③）

| # | 要求 | 我的独立验证 | 结论 |
|---|---|---|---|
| R1 | 流水页删除导入入口 | 布局 id 集合 `3fc08b4` 含 `list_import` → `b2ea857` **已无** `list_import` ✅ | ✅ 实现 |
| R2 | 流水页新增右上角「查账」→ `AskActivity` | 新 id **`list_ask`** 出现 ✅；`LedgerListActivity.kt` +4/−2（删除 `list_import` 接线、改接 `list_ask → AskActivity`）✅ | ✅ 实现 |
| R2b | **不加搜索框**（决策 21） | 布局中**无**任何搜索类 id / 控件（仅 `list_ask` 为新增）✅ | ✅ 符合 |
| R3 | AI 页删除 **5 个**入口 | 布局 id @`aab54f5` 有 6 个 `ai_nav_*`（import / report / budget / security / ask / ledger）→ @`b2ea857` **仅剩 `ai_nav_ledger`**，**恰删 5 个** ✅；`AiEntryActivity.kt` 中**恰有 5 段接线被删除**（import / report / budget / ask / security）✅ | ✅ 实现 |
| R3b | AI 页保留「手动记账」「流水」与候选确认链路 | `ai_manual`（手动选类目）、`ai_nav_ledger`（流水）、`ai_submit`/`ai_confirm`（候选确认）**均在** `b2ea857` 布局中 ✅ | ✅ 保留 |
| R4 | 导入唯一入口保持「我的 → 导入/导出」 | `ImportActivity::class.java` 在 **生产代码**中**唯一**调用点 = `ImportExportActivity.kt:55` ✅（详见 F1 的表述限定） | ✅ 成立 |
| R5 | **`SecurityActivity` 未改动** | `git show --name-only b2ea857` 中**不存在** `SecurityActivity.kt` 与 `activity_security.xml` ✅（仅 `SecurityUiTest.kt` +2 行，属测试新增断言） | ✅ 成立 |
| R6 | 删除无引用文案、保留在用文案 | `strings.xml` 逐条删除恰为 **3 条**：`nav_import`、`list_import`、`nav_security` ✅；`nav_report` / `nav_budget` **仍在**（各 1 处，底部导航仍用）✅；`list_add`（流水页「新增」入口）**保留** ✅ | ✅ 实现 |

### 2.3 边界与未提前进入 P3/P4

| # | 事实 | 我的独立验证 |
|---|---|---|
| V6 | `b2ea857` **未触碰** `core/**`、`data/**`、`assets/**`、`build.gradle.kts`、`AndroidManifest.xml`、Web（`app/`、`tests/`）、iOS（`ios/`） | `git show --name-only \| grep -E "^(core/\|app/\|tests/\|ios/\|data/\|assets/)\|build.gradle.kts\|AndroidManifest"` = **空** ✅ |
| V7 | **未提前进入 P3/P4**：`HomeActivity` / `ReportActivity` / `BudgetActivity` / `themes.xml` / `colors.xml` / 任何图表代码**均未出现在 diff 中** | `grep -E "HomeActivity\|ReportActivity\|BudgetActivity\|PieChart\|themes.xml\|colors.xml"` = **空** ✅ |

### 2.4 测试证据（可独立支持的部分）

| # | 事实 | 我的独立验证 |
|---|---|---|
| V8 | **`@Test` 静态计数：P1 `aab54f5` = 220 → P2 `b2ea857` = 222（+2）** —— 与「新增 2 个用例」方向与幅度一致 | `git grep -o "@Test"` ✅ |
| V9 | 测试**类文件数**在 P2 **仍为 48**（未新增测试类，只新增方法） | `git ls-tree` ✅ |
| V10 | **新用例断言真实、非文案走过场**：`LedgerUiTest.listDropsImportEntryAndAskChipOpensAskPage` 断言「导入」不存在、「查账」存在，并 **`nextStartedActivity.component.className == AskActivity`**（跳转级证据） | 逐行阅读 ✅ |
| V11 | `AiEntryActivityTest.aiPageKeepsManualAndLedgerEntriesAndDropsTheRest` 断言保留「手动选类目 / 流水 / 确认记账」，且「导入 / 月报 / 预算 / 数据 / 查账」**五个文案均不出现**，并对「流水」做 `nextStartedActivity == LedgerListActivity` 断言 | 逐行阅读 ✅ |
| V12 | `SecurityUiTest` 增量为 **+2 行**（1 行注释 + 1 条「不得出现导入入口」断言），**加在既有用例内**，故方法数不变 | `git diff` 全量 ✅ |
| V13 | **4 个 skipped 的名单可从源码结构佐证**：`Assume.assumeTrue` 门控 @`b2ea857` 恰为 **4 处**，与 P0 / P1 **同址同数**（`LiveGatewayIntegrationTest:39,47`、`AskLiveEvalTest:59`、`ImportCrossEndTest:143`）；`@Ignore` = **0** | `git grep -n "Assume.assumeTrue"` ✅ |
| V14 | 归档日志 `tests-0.1.1-p2.log` = **68 行**，由 `b2ea857` 引入且**此后无修改提交**；结尾 `BUILD SUCCESSFUL in 2m 27s` / `29 actionable tasks: 29 executed` | `wc` / `stat` / `git log` ✅ |
| V15 | 该日志**不含任何测试计数行**（Bundle L1 成立） | `grep` ✅ |

### 2.5 记录与 Bundle 完整性

| # | 事实 | 我的独立验证 |
|---|---|---|
| V16 | **P2 记录未被改写**：P2 节 at-P2（`b2ea857`）与当前工作区 P2 节**逐字一致** | `diff` = IDENTICAL ✅ |
| V17 | **原 P2 Reviewer 条目未被改写**：现行 `Reviewer.md` 的 P2 条目与 Bundle 冻结快照 `reviewer-p2-excerpt.md` **正文逐字一致** | 按行比对（去空行）= IDENTICAL ✅ |
| V18 | **三份 Bundle 完整性全部成立**：P0 **19/19**、P1 **33/33**、P2 **23/23** 文件 SHA-256 与各自 MANIFEST **全部一致**（0 changed / 0 missing） | 逐文件 `sha256sum` ✅（Bundle C11 成立） |

---

## 3. Findings

Severity：**Blocker / Major / Minor / Observation**。

---

### F1 · Minor · 「`ImportActivity` 全仓唯一调用点」的机读表述在字面上不成立

**现象**
P2 Reviewer 条目 ④（原文）与 `P2-REVIEW-BUNDLE.md` §B3 / §C-R4 均表述为：

> 「**全仓**机读 `ImportActivity::class.java` 的**唯一**调用点是 `ImportExportActivity`（我的 → 导入 / 导出）✓」

**证据**
`git grep -n "ImportActivity::class.java" b2ea857 -- android/` 实得 **4 处**：

| # | 位置 | 性质 |
|---|---|---|
| 1 | `ui/ImportExportActivity.kt:55` | **生产**导航入口（我的 → 导入/导出） |
| 2 | `ui/ImportExportUiTest.kt:90` | 测试引用 |
| 3 | `ui/LedgerUiTest.kt:117` | 测试引用（`importPreviewAndConfirmWritesRows`） |
| 4 | `ui/LedgerUiTest.kt:138` | 测试引用（`importParseFailureWritesNothing`） |

**影响评估**
- **实质结论成立**：**生产代码中**导入入口唯一 = `ImportExportActivity` ✅ —— 这正是决策 4 / 24 要验证的属性，我独立确认成立。
- 第 3/4 处是**既有测试**直接以 Robolectric 启动 `ImportActivity`，验证的是**导入解析与确认行为**（预览行数、重复跳过、解析失败不入库），**不是**导航入口；这些用例在 P2 **未被修改**，也不受「流水页删除导入入口」影响 → **不构成悬空测试**。
- 因此这是**证据表述过宽**（「全仓唯一」应为「生产代码唯一」），**不影响 P2 的 Pass 结论**。
- 该表述位于 **2026-09-18 的历史 Reviewer 条目**中，本审查**未修改**该条目，仅在此登记。

---

### F2 · Observation · `@Test` 与 XML 用例数在 P0/P1/P2 三个时点呈**恒定 +1** 偏移 —— 建议保留

按用户重点 #7，此处明确登记该证据差异并给出结论：**应保留，不修改任何历史数字**。

| 时点 | 静态 `@Test`（Reviewer 复算） | 记录值（Gradle / 第三方 XML） | 偏移 |
|---|---|---|---|
| P0 基线 `427db10` | **197** | **198** | **+1** |
| P1 `aab54f5` | **220** | **221** | **+1** |
| P2 `b2ea857` | **222** | **223** | **+1** |

**证据**：`git grep -o "@Test" <rev> -- android/app/src/test`；三点均已排除参数化（无 `Parameterized` / `@RepeatedTest`）、继承（无 `abstract`/`open` 测试基类）、`@Ignore`（= 0）、support 文件（0 个 `@Test`）。

**结论**：
- 偏移在**三个独立时点同向同幅（恒 +1）**，**不支持**「记录值算错」的解释，指向某种**一致的计数口径差异**；但**机制仍未确认**，且无 per-test XML → **绝对用例数仍无法独立复算**。
- **可独立复算的是「+2」这一增量**（P1 220 → P2 222），与 Bundle R9 一致。
- **该差异应保留**：它是可复现的事实，且正是「Gradle 计数口径与静态 `@Test` 数存在系统性差异」的证据；抹平任一侧都会丢失信息。
- P2 Bundle 已如实登记（§B5-N2 / §D-D8），**处理得当**（未推断、未改数、标明来源强度差异）。

---

### F3 · Observation · Bundle 内并列出现两个不同的构建耗时 —— 经核实**两者都正确**

`P2-REVIEW-BUNDLE.md` 中：
- §B1 时间线：Reviewer 独立重跑 = `BUILD SUCCESSFUL in **3m 37s**`
- §C-R9：归档日志 = `BUILD SUCCESSFUL in **2m 27s**`

**核实**：我实测归档日志 `tests-0.1.1-p2.log` 结尾确为 **`BUILD SUCCESSFUL in 2m 27s`**。二者分属**两次不同的运行**——§B1 是第三方 Reviewer 的独立复跑，§C-R9 是执行者归档的那次。**均正确，非矛盾**。

**影响**：无。仅提示——同一文档内并列两个耗时数值而不加区分语，易被读者误读为不一致。属可读性提示。

---

### F4 · Observation · P2 无阶段专属验收条款，但有第三方 **Pass** 结论作为判据

- 任务书 §5 的 20 条验收**全部针对 0.1.1 整版**（已在 P0 审查确认），**无 P2 专属条款**。
- 三个阶段的可判定性各不相同：

| 阶段 | 阶段专属验收条款 | 独立第三方阶段结论 |
|---|---|---|
| P0 | ❌ 无 | ❌ **无**（本次审查为该阶段首次独立审查） |
| P1 | ❌ 无 | ✅ 有（**Conditional Pass**） |
| P2 | ❌ 无 | ✅ 有（**Pass**，无 P0/P1/P2） |

- 因此「P2 是否达验收」**有判据**（第三方 Pass 结论），强于 P0。
- Bundle §A3 / §E-L2 已如实记录，判断准确。

---

### F5 · Observation · Bundle 仍将 `Reviewer.md` 描述为「外部 Reviewer 进程」写入，且未登记其「未提交」状态

- `P2-REVIEW-BUNDLE.md` §0.3 / §E-L8 与 `reviewer-p2-excerpt.md` 头部均称 `Reviewer.md` **「正被外部 Reviewer 进程持续写入」**。
- 实测：所谓「行号整体下移」的来源是**本项目自身的审查归档动作**（P0 独立审查记录插入，使 P1 条目由 3245 行移至 3373 行、P2 条目相应后移），**并非**某个未具名的外部进程。**归因不准确**（与 P1 审查 F2 同源）。
- 更重要的一点：**该 Bundle 未登记 `Reviewer.md` 处于「未提交」状态** —— 经 P1 审查确认，`Reviewer.md` 自 `63f4b86`（2026-09-14）后约 3190 行审查记录（含 iOS 全部与 Android P1–P5）**从未提交**，且 `review/` 目录整体未被 git 跟踪。
- **影响**：P2 的处置本身是**正确且更完善的**（冻结时间点快照，并登记 mtime / size / SHA-256，强度优于 P1 Bundle）；我亦独立验证快照与现行文件**逐字一致**（V17）。该问题**不影响 P2 结论**，且已由 P1 审查登记、经 Owner 决定「记录为流程风险，不阻塞」。

---

### Findings 汇总

| ID | Severity | 一句话 |
|---|---|---|
| F1 | **Minor** | 「`ImportActivity` 全仓唯一调用点」字面不成立（实为「生产代码唯一」；另有 3 处测试引用） |
| F2 | Observation | P0/P1/P2 用例数呈恒定 +1 偏移——**建议保留**，机制未确认 |
| F3 | Observation | Bundle 内两个构建耗时并列，经核实分属两次运行、**均正确** |
| F4 | Observation | P2 无阶段专属验收条款，但有第三方 Pass 判据 |
| F5 | Observation | Bundle 对 `Reviewer.md` 的「外部进程」归因不准，且未登记其未提交状态（已由 P1 审查登记） |

---

## 4. Evidence Gaps

| # | 无法确认项 | 本次已尝试的验证 | 剩余不确定性 |
|---|---|---|---|
| G1 | **`223 tests / 0 failures / 0 errors / 4 skipped` 的原始计数** | 静态复算 = 222（已排除参数化 / 继承 / `@Ignore`）；确认归档日志 `BUILD SUCCESSFUL` + 测试任务实际执行 | **无 per-test XML** → 绝对用例数无法独立复算；恒定 +1 偏移机制未知（F2）。**可复算的是增量 +2** |
| G2 | **4 个 skipped 是否确为 Gradle 所记的 skipped** | 已定位 4 处 `Assume` 门控（V13），与 P0 / P1 同址同数 | 无 `TEST-*.xml` → Gradle 当时的实际分类无法确认 |
| G3 | **冻结资产校验脚本在 P2 是否运行并全绿** | 确认脚本存在 | P2 记录与 `evidence/` 中**无 P2 的运行日志** → 无法确认（Bundle L4 自陈成立） |
| G4 | **P2 是否已推送** | 确认本地提交 `b2ea857` 存在 | Reviewer 记录当时 `origin/master = 3f5e0f9`；Bundle 未查询远端 → 无法确认（Bundle L3 成立） |
| G5 | **P2 阶段的实际视觉 / 真机表现**（查账 chip 观感等） | — | P2 明确只做入口收敛，Reviewer 亦注明未做人工走查 → **无法确认**（Bundle L7 成立） |
| G6 | **`Reviewer.md` P2 条目的持久性** | 确认其当前存在且与冻结快照逐字一致（V17） | 该条目**未提交** → 其「存在」依赖工作区状态，**无法从 git 独立获取**（与 P1 审查 F1 同源） |
| G7 | **P2 当时的本机环境**（内存、`JAVA_HOME`、需 `in-process` 参数） | — | 环境类不可复现（Bundle N6/D7） |
| G8 | **「4 个 skipped」在 P2 的确切运行时行为** | 静态结构吻合（V13） | 未实际运行测试，无法观察跳过原因 |

**其中属于「重要」的**：G1（用例计数）、G3（冻结资产校验无执行证据）、G6（P2 结论持久性）。

---

## 5. Historical Accuracy

判断 P2 **当前记录**是否准确反映 P2 **当时**状态。

### 5.1 记录未被改写 —— 已独立确认

| 检查 | 结果 |
|---|---|
| `PROGRESS.md` P2 节 at-P2（`b2ea857`）vs current | **逐字一致**（V16） |
| `Reviewer.md` P2 条目 vs Bundle 冻结快照 | **正文逐字一致**（V17） |
| P2 归档测试日志 | 由 `b2ea857` 引入，**此后无修改提交**（V14） |
| 任务书 | P2 期间**未改动**（V5） |

→ **P2 的历史记录没有被回填、美化或事后修改。**

### 5.2 当前工作区 ≠ P2 状态 —— Bundle 已正确区分

| 文件 | P2 状态 | 当前状态 | Bundle 是否已标注 |
|---|---|---|---|
| `AiEntryActivity.kt` / `activity_ai_entry.xml` | `b2ea857` 版本 | P4 改写 | ✅ §B4 |
| `LedgerListActivity.kt` / `activity_ledger_list.xml` | `b2ea857` 版本 | P4 改写 | ✅ §B4 |
| `values/strings.xml` | `b2ea857` 版本 | P3/P4 增补文案 | ✅ §B4 |
| `tests-0.1.1-p2.log` | `b2ea857` 引入 | **未改** | ✅ §B4 |
| `evidence/android-0.1.1/` | +1 个文件 | 52 个文件 | ✅ §E-L5 |
| `Reviewer.md` | P2 条目 | 同一内容 + 后续条目 | ⚠️ 见 F5（归因不准确） |

→ Bundle 的 `reference/code-at-P2/` 与 `layouts-at-P2/` **全部取自 `git show b2ea857:`**，Reviewer 无需依赖当前工作区，**未把当前状态冒充 P2 状态**。

### 5.3 历史「Pass」是否与当前证据一致

**未直接继承结论，逐项复核如下：**

| Reviewer 当时的结论 | 本次独立复核 | 是否一致 |
|---|---|---|
| ① 流水页删导入 + 右上角查账 → `AskActivity` | **我独立验证**：`list_import` 移除、`list_ask` 新增（V-R1/R2）；新用例含 `nextStartedActivity == AskActivity`（V10） | ✅ 一致 |
| ② AI 页删 5 个入口（import/report/budget/security/ask） | **我独立验证**：布局中 `ai_nav_*` 由 6 → 1，**恰删 5 个**；代码中**恰 5 段接线被删**（V-R3） | ✅ 一致 |
| ③ AI 页保留流水 / 手动选类目 / 候选确认 | **我独立验证**：`ai_nav_ledger` / `ai_manual` / `ai_submit` / `ai_confirm` 均在（V-R3b） | ✅ 一致 |
| ④ 导入唯一入口 | **我独立验证**：生产代码唯一调用点 = `ImportExportActivity`（**表述见 F1 限定**） | ✅ 实质一致 |
| ⑤ `SecurityActivity` 未改动 | **我独立验证**：`SecurityActivity.kt` 与 `activity_security.xml` **不在 diff 中**（V-R5） | ✅ 一致 |
| ⑥ 删除前引用数 0、在用文案未删、`list_add` 保留 | **我独立验证**：恰删 3 条（`nav_import`/`list_import`/`nav_security`）；`nav_report`/`nav_budget` 保留；`list_add` 保留（V-R6） | ✅ 一致 |
| ⑦ 未提前进入 P3/P4 | **我独立验证**：无 HomeActivity/ReportActivity/BudgetActivity/themes/colors/图表代码（V7） | ✅ 一致 |
| ⑧ 目录级零变更（core/data/assets/Web/iOS/依赖） | **我独立验证**：grep 为空（V6） | ✅ 一致 |
| ⑨ 全量测试独立复跑 48 类 / 223 / 0 / 0 / 4 | 归档日志可支持「构建成功 + 测试实际执行」；**静态复算 222**（增量 +2 可复算） | ⚠️ **部分一致**（绝对数依赖第三方 XML 统计，见 G1/F2） |
| ⑩ 新断言真实、未削弱旧测试 | **我独立验证**：两条新用例均为「文案存在/不存在 + `performClick` 后 `nextStartedActivity` 目标断言」；`SecurityUiTest` 为**新增**断言、方法数不变（V10/V11/V12） | ✅ 一致 |
| ⑪ PROGRESS 记录真实、未提前记录 P3/P4 | **我独立验证**：P2 节逐字未改（V16）；记录内容与实际 diff 一致 | ✅ 一致 |

→ **历史 Pass 的实质结论与当前证据一致**，未发现虚报、夸大或提前记录后续阶段成果。唯一不能完全复核的是第 ⑨ 项的**绝对用例数**（与 P0/P1 同构的证据缺口）。

### 5.4 结论

**P2 当前记录准确反映了 P2 当时状态。** 未发现历史被改写、成果被夸大、失败被删除的情形。
需要修正的只有 1 处**局部**表述：F1（「全仓唯一调用点」过宽）；另 F5 为 Bundle 对 `Reviewer.md` 的归因与状态登记问题（不影响 P2 结论）。
**P2 是三阶段中记录质量最高的一个** —— Bundle 主动登记了 `@Test` 与 XML 的 +1 差异（§B5-N2 / §D-D8），未做推断、未改数。

---

## 6. Boundary Check

| # | 边界要求 | 判定 | 依据 |
|---|---|---|---|
| B1 | **未触碰 `core/**`** | ✅ **未越界** | V6 |
| B2 | **未触碰 `data/**`（含 `data/db/**`、`data/prefs/**` 与 `DraftStore.kt`）** | ✅ **未越界** | V6 |
| B3 | **未触碰 `assets/`（含冻结资产 `builtin_rules.json`）** | ✅ **未越界**（P2 diff 内） | V6；冻结资产校验脚本的运行证据缺失（G3，属**证据缺口**而非越界证据） |
| B4 | **未触碰 Web（`app/`、`tests/`）与 iOS（`ios/`）** | ✅ **未越界** | V6 |
| B5 | **未新增 / 删除依赖** | ✅ **符合自述** | `build.gradle.kts` **不在 diff 中**（V6）；版本号未变（V4） |
| B6 | **未改 `AndroidManifest.xml`** | ✅ **未越界** | V6 |
| B7 | **`SecurityActivity` 定位不变** | ✅ **未越界** | V-R5：Activity 与其布局均不在 diff 中，未恢复导入/导出/恢复/API Key |
| B8 | **未提前做 P3 范围**（首页 4 模块渲染 / 移除 AI 卡片 / 全局语义色体系） | ✅ **未越界** | V7：`HomeActivity` / `themes.xml` / `colors.xml` 未被触碰 |
| B9 | **未提前做 P4 范围**（视觉重构 / 图表） | ✅ **未越界** | V7：无图表 / Canvas / 全局 UI 文件；查账 chip 复用既有 `bg_chip`，未做视觉 2.0 |
| B10 | **未触碰不做事项**（流水搜索 / 待确认账单 / 通知监听等） | ✅ **未越界** | R2b：布局中无搜索类控件；diff 中无相关代码 |
| B11 | **任务书未在本阶段被修改** | ✅ **符合** | V5 |

**结论：P2 未发现任何越界。** 与 P1（有 1 处越界 P2-1，已闭环）不同，P2 是边界最干净的一个阶段。

---

## 7. Owner Decisions

**D1 · F1「全仓唯一调用点」表述是否需要在后续记录中修正？**
该表述位于 **2026-09-18 的历史 Reviewer 条目**（`Reviewer.md`）与 P2 Bundle 的 §B3 / §C-R4 中，二者按规则均**不得由 Reviewer 擅自修改**。可选：
- 方案 A：保留原文，仅以本报告登记（**默认**，符合「不修改历史记录」）；
- 方案 B：由 Executor 在 Bundle 中补注「应为『生产代码唯一调用点』」（不改历史 Reviewer 条目）；
- 方案 C：由 Owner 明确是否需要进一步处置。
> 本次审查**未**修改任何历史条目或 Bundle。

**D2 · F2 的 P0/P1/P2 恒定 +1 偏移是否需要在某处集中登记？**
该现象现已由三个时点的数据确认（197/198、220/221、222/223），机制未确认。是否需要：
- 方案 A：维持现状，P2 Bundle 的 §B5-N2 / §D-D8 已登记，本报告再次登记；
- 方案 B：在项目级位置（如 P5 收口记录）集中登记一次，避免每个 Bundle 重复推导。
> 本次审查**未**修改任何历史数字（遵从 Owner 对 P0 的处置口径）。

**D3 · P2 是否具备被接受的条件、以何判据？**
P2 无阶段专属验收条款（F4），但存在第三方 **Pass** 结论（无 P0/P1/P2）。是否以「第三方 Pass 结论 + 本次独立复核一致」作为 P2 的验收依据。

**D4 · G3（P2 冻结资产校验无执行证据）是否需登记为已知证据缺口？**
与 P1 同构：脚本存在，但 P2 期间无运行日志。

**D5 · 本次审查结论是否需回填 `PROGRESS.md` / `Reviewer.md`？**
按 `REVIEW-RULE.md` §13，审查结果应写入 `Reviewer.md`。本次报告落在 `review/p2/P2-REVIEW-REPORT.md`。是否需在 `Reviewer.md` 追加 P2 独立审查条目，由 Owner 决定。
（本次审查**未**修改 `PROGRESS.md`，亦**未**修改 `Reviewer.md`。）

---

## 8. Review Conclusion

### 8.1 计数

| Severity | 数量 |
|---|---|
| **Blocker** | **0** |
| **Major** | **0** |
| **Minor** | **1**（F1 证据表述过宽） |
| **Observation** | **4**（F2 恒定 +1 偏移；F3 两个耗时；F4 无阶段专属条款；F5 `Reviewer.md` 归因/状态） |

### 8.2 是否存在无法确认的重要事项

**是。** 三项：

1. **G1 · 用例计数 223** —— 静态复算 222，恒定 +1 偏移机制未确认，**无 per-test XML 无法独立复算**（增量 +2 可复算）。
2. **G3 · 冻结资产校验在 P2 是否运行** —— 无 P2 执行证据。
3. **G6 · P2 Reviewer 条目的持久性** —— 该条目**未提交**，只能从工作区读取。

### 8.3 是否具备进入 Owner Acceptance 的条件

**具备。**

理由：
- **无 Blocker，亦无 Major。**
- **范围与边界可独立确认**：`b2ea857` 的 10 个文件与 Bundle §A4 **逐文件吻合**（V2）；未触碰 `core/**` / `data/**` / `assets/` / Manifest / 依赖 / Web / iOS（V6）；**未提前进入 P3/P4**（V7）；**`SecurityActivity` 确实未改**（V-R5）。
- **六项交付逐条验证实现**（R1–R6 全部成立）：流水页删导入、加查账 chip（无搜索框）、AI 页**恰删 5 个**入口并保留 3 项、导入唯一入口成立、`SecurityActivity` 未动、恰删 3 条无引用文案且保留在用文案与 `list_add`。
- **测试证据真实有效**：两条新用例均为「文案断言 + **跳转目标断言**」的强证据（V10/V11）；`SecurityUiTest` 为新增断言、方法数不变（V12）；静态用例数 **+2** 可独立复算（V8）。
- **历史真实性可独立确认**：P2 节与 Reviewer P2 条目**均未被改写**（V16/V17）。
- **历史 Pass 的实质结论与当前证据一致**（§5.3 逐项复核），未发现虚报或提前记录后续阶段成果。
- **三份 Bundle 完整性全部成立**：P0 19/19、P1 33/33、P2 23/23（V18）。

Owner 在裁决前应知悉：

- **F1**：Reviewer 条目中「全仓唯一调用点」表述过宽，**实质结论成立**，不影响 P2 结论。
- **F2/G1**：用例计数无法独立复算；但三个时点恒定的 +1 偏移**倾向于排除「记录值算错」**。
- **F5/G6**：P2 的第三方结论仍是**未提交的工作区内容**（已由 P1 审查登记，Owner 已决定记为流程风险）。

### 8.4 明确的保留

- 本报告**不给出 P2 的 Pass / Conditional Pass / Fail**。
- 本报告**不将 P2 标记为 PASS / CLOSED**（历史 Pass 系当时的第三方结论，本次不继承亦不推翻）。
- 本报告**未修改** `PROGRESS.md`、`Reviewer.md`、Android、Taskbook、Penpot，亦**未修改**任何冻结 Bundle（P0 / P1 / P2 均未动）。
- 本报告**未审** P3–P5，对后续阶段不做任何判断。

---

## 附：审查方法说明

- 所有 Git 复算均为**只读**命令（`log` / `show` / `diff` / `ls-tree` / `grep`），未做任何写操作。
- 所有 SHA-256 均以 `sha256sum` 直接对文件计算；Bundle 内登记值**仅用于比对**，不作为结论来源。
- 对 Bundle 的每条「已确认」声明，优先回到仓库原始来源核对；对每条「无法确认」声明，尝试独立再验证
  （结果见 §5.3 —— 4 个 skipped 的名单可由源码结构佐证；用例数增量 +2 可复算）。
- 对历史 **Pass** 结论**未直接继承**，逐项（①–⑪）复核后才给出「一致」判断。
- 全程未使用 Penpot / 设计材料（与 P2 范围无关）。

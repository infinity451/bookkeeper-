# Bookkeeper · P1 阶段独立审查报告

> **审查对象**：`Android 0.1.1` 阶段 **P1**（本机偏好 + 「我的」及二级页面 + 底部导航 + 版本号）。
> **审查基线**：仓库 HEAD `1a272b608697fbdd225415d63d11da46c794b000`；P1 Bundle 冻结 2026-09-22 19:14。
> **审查时间**：2026-09-22 19:30。**审查者**：独立 Reviewer（无历史会话上下文）。
>
> **本报告给出审查结论，不给出 PASS / CLOSED。** 是否接受 P1 由 Owner 决定。
> 未修改 `PROGRESS.md`、Android 源码、任务书或设计文件。

---

## 1. Review Scope

### 1.1 实际检查的材料

| 类别 | 材料 |
|---|---|
| 项目规则 | `review/p1/reference/REVIEW-RULE.md`（并复核其自 P0 起无改动） |
| P1 Bundle | `P1-REVIEW-BUNDLE.md`、`P1-MANIFEST.json`、`P1-FREEZE.md` |
| Bundle evidence | `git-p1-commits.md`、`p1-recompute-2026-09-22.md`、`p1-section-vs-current.md`、`p1-test-classes-at-aab54f5.md`、`reviewer-p1-excerpt.md`、`tests-0.1.1-p1.log` |
| Bundle reference | 任务书 v4.1（P1 起点）与 v4.2（收口）、`build.gradle.kts`@P1、`AndroidManifest.xml`@P1、`code-at-P1/`（13 个 Kotlin 文件）、`layouts-at-P1/`（5 个 XML）、P1 节 at-closeout / current |
| 仓库原始来源 | `git show/diff/log/ls-tree/grep`（`427db10` / `4b2de9f` / `aab54f5` / `63f4b86` / `3fc08b4` / `3b9fab5` / `HEAD`）、`Reviewer.md`、`PROGRESS.md`、`evidence/android-0.1.1/` |
| 前序审查 | 本次会话已完成的 P0 审查（`review/p0/P0-REVIEW-REPORT.md`） |

### 1.2 本次实际做的独立复算 / 比对

- `git show --numstat aab54f5`（文件数 / 增删行）
- `git show aab54f5:android/app/build.gradle.kts`（版本号）；`git show <rev>:AndroidManifest.xml`（Activity 计数、`exported` 计数、新增项 diff）
- `git ls-tree` 测试类计数（`427db10` vs `aab54f5`）与新增类清单
- `git grep -o "@Test"` 静态计数 @ `aab54f5`；`@Ignore` / `Parameterized` / `@RepeatedTest` / 抽象基类 / `Assume.assumeTrue` 全量扫描
- `git show --name-only aab54f5`（禁改路径与 P2/P3 页面是否被触碰）
- `git log aab54f5..HEAD -- <每个 P1 交付文件>`（后续阶段改动面）
- `diff` P1 节 at-closeout vs current；`diff` 现行 `Reviewer.md` 的 P1 条目 vs `reviewer-p1-excerpt.md`
- 逐文件 `sha256sum` 比对 `P1-MANIFEST.json`（33 项）与 `P0-MANIFEST.json`（19 项）
- `git show HEAD:Reviewer.md`（已提交版本）与工作区版本的行数 / 章节比对

### 1.3 本次**未**覆盖

- 未审 P2、P3、P4、P5（超出范围）。
- 未重新执行 Android 全量单测（归档无 per-test XML；本机无构建上下文）。
- 未做真机 / 模拟器 UI 走查（P1 本身未做视觉取证）。

---

## 2. Verified

以下事实均由本次审查**独立复算或独立比对**确认，未采信 Bundle 结论。

### 2.1 P1 提交与产物

| # | 事实 | 我的独立验证 |
|---|---|---|
| V1 | `aab54f5` = **40 个文件，+3200 / −461**，提交时间 2026-09-18 10:28:47 | `git show --numstat` 汇总 = files 40 / added 3200 / deleted 461 ✅ |
| V2 | **版本号**：`versionCode = 2`、`versionName = "0.1.1"`（P1 提交内实测） | `git show aab54f5:...build.gradle.kts` ✅ |
| V3 | **Manifest `<activity>` 11 → 17（+6）**，`exported="false"` × **16** | `grep -c` @ `4b2de9f`（11）与 @ `aab54f5`（17）✅ |
| V4 | 新增的 6 个 Activity **恰为** `ProfileActivity` / `ProfileAccountActivity` / `SettingsActivity` / `HomeModulesActivity` / `ImportExportActivity` / `InfoPageActivity` | `diff` 两份 Manifest 的 `android:name` 集合 ✅ |
| V5 | **测试类文件数 42 → 48（+6）**；新增 6 类 **恰为** `LocalPrefsTest` / `ProfileUiTest` / `ProfileAccountUiTest` / `SettingsUiTest` / `HomeModulesUiTest` / `ImportExportUiTest` | `git ls-tree` + `diff` 清单 ✅ |
| V6 | P1 归档日志 `tests-0.1.1-p1.log` = **68 行 / 4633 bytes**，由 `aab54f5` 引入，且**唯一触及它的提交就是 `aab54f5`**（此后未改） | `wc`/`stat` + `git log --diff-filter=A` + `git log aab54f5..HEAD -- <file>` ✅ |
| V7 | 该日志结尾 = `BUILD SUCCESSFUL in 3m 34s` / `29 actionable tasks: 29 executed`，与 Bundle 记录一致 | 日志原文 ✅ |
| V8 | **该日志不含任何测试计数行**（无「48 / 221 / 0 / 0 / 4」） | `grep -nE "[0-9]+ tests\|skipped\|failures"` 仅命中 `BUILD` 行 ✅（Bundle L1 成立） |

### 2.2 边界

| # | 事实 | 我的独立验证 |
|---|---|---|
| V9 | `aab54f5` **未触碰** `core/**`、`data/db/**`、`DraftStore.kt`、Web（`app/`、`tests/`）、iOS（`ios/`） | `git show --name-only aab54f5 \| grep -E "^(core/\|app/\|tests/\|ios/)\|data/db/\|DraftStore"` = **空** ✅ |
| V10 | `aab54f5` **未触碰 P2/P3 范围页面**：`AiEntryActivity` / `LedgerListActivity` / `ReportActivity` / `BudgetActivity` 均零改动 | 同上 grep = **空** ✅ |
| V11 | **底部导航**：5 项顺序保持 `home_nav_report / home_nav_ledger / home_nav_record / home_nav_budget / home_nav_profile`，第 5 项已由「导入账单」改为「我的」 | `git show aab54f5:...activity_home.xml` ✅ |
| V12 | `nav_import_label` 资源键在 P1 **被删除**（基线 1 → P1 0） | `grep -c` @ `4b2de9f`（1）与 @ `aab54f5`（0）✅ |
| V13 | **P2-1 属实**：`aab54f5` 的 `BookkeeperApp.kt` 新增 1 行 import + 1 行注释 + 1 行 `AppearanceSupport.apply(this)` 调用（**代码 2 行**，与 v4.2「共 2 行」口径一致） | `git show aab54f5 -- BookkeeperApp.kt` 全量 diff ✅ |
| V14 | **P2-1 处置闭环属实**：任务书 v4.2（`3fc08b4`）§4 白名单第 224 行补入该文件并限定「仅 2 行」；§10 第 345 行登记追认事实 | `git show 3fc08b4:ANDROID-0.1.1-TASKBOOK.md` ✅ |

### 2.3 测试证据（可独立支持的部分）

| # | 事实 | 我的独立验证 |
|---|---|---|
| V15 | P1 静态 `@Test` 注解 = **220**，分布于 **48** 个文件（与 V5 的类数一致） | `git grep -o "@Test" aab54f5 -- android/app/src/test` ✅ |
| V16 | **无参数化、无继承**：`Parameterized` / `@RepeatedTest` = 空；`^abstract class` / `^open class` = 空 | `git grep` @ `aab54f5` ✅ |
| V17 | **`@Ignore` = 0**（无硬跳过） | `git grep -c "@Ignore"` = 0 命中 ✅ |
| V18 | **4 个 skipped 的名单可从源码结构佐证**：`Assume.assumeTrue` 门控恰为 4 处 —— `LiveGatewayIntegrationTest.kt:39,47`（2）、`AskLiveEvalTest.kt:59`（1）、`ImportCrossEndTest.kt:143`（与 `:147` 同属一个用例，1）；与 P0 状态**同址同数** | `git grep -n "Assume.assumeTrue"` @ `aab54f5` ✅ |
| V19 | 「0 failures / 0 errors」在**归档范围内**可被支持：`BUILD SUCCESSFUL` + 测试任务实际执行（`29 actionable tasks: 29 executed`，无 UP-TO-DATE），而 `build.gradle.kts` 的 `testOptions` 中**无 `ignoreFailures`** | V7 + `grep` @ P1 构建脚本 ✅ |

### 2.4 记录与 Bundle 完整性

| # | 事实 | 我的独立验证 |
|---|---|---|
| V20 | **P1 记录未被改写**：P1 节 at-closeout（`3fc08b4`）与当前工作区 P1 节**逐字一致** | `diff` = IDENTICAL ✅ |
| V21 | **第三方 P1 Reviewer 条目存在**，结论 Conditional Pass；现行 `Reviewer.md` 的 P1 条目与 Bundle 冻结的 `reviewer-p1-excerpt.md` **正文逐字一致** | `awk` 抽取两段后按行比对（去空行）= IDENTICAL ✅ |
| V22 | **P1 Bundle 完整性**：33 个文件 SHA-256 与 `P1-MANIFEST.json` **全部一致**（0 changed / 0 missing） | 逐文件 `sha256sum` ✅ |
| V23 | **P0 Bundle 未被动过**：19 个文件 SHA-256 与 `P0-MANIFEST.json` **全部一致**（0 changed） | 逐文件 `sha256sum` ✅（Bundle C11 成立） |
| V24 | P1 之后**未改动**的 P1 交付物：`LocalPrefs.kt`、`build.gradle.kts`、`AndroidManifest.xml`（均 0 次提交改动） | `git log aab54f5..HEAD -- <file>` ✅ |
| V25 | Bundle 对「P0 聚合哈希排序口径」的说明属实：P0 的聚合值与按相对路径序重算值**不可直接比较**，属排序口径差异而非内容变化 | `p1-recompute` §6 + `P1-FREEZE.md` 的 Ordinal 说明 ✅ |

---

## 3. Findings

Severity：**Blocker / Major / Minor / Observation**。

---

### F1 · Major · P1 的 Reviewer 结论与其冻结副本均未纳入版本控制（证据耐久性）

**现象**
P1「Conditional Pass → 决策层追认 → P1 正式关闭」这条链路的**唯一第三方依据**，当前只存在于**未提交的工作区**中。

**证据**
- `Reviewer.md` 最后一次被提交 = **`63f4b86`（2026-09-14 15:40:43）**，即**早于 P1（2026-09-18）4 天**。
- `git show HEAD:Reviewer.md | wc -l` = **843 行**（内容仅到 `## Stage 1`–`## Stage 6` + `## 规则文件与审查记录文件本身` + `## 审查历史完整性说明`）；工作区 = **4033 行**。
  → **约 3190 行（含全部 `## iOS-0`–`## iOS-9` 与 `## Android 0.1.1` P1–P5 的审查记录）从未提交。**
- `git log 63f4b86..HEAD -- Reviewer.md` = **空**（此后从未再提交）。
- P1 收口提交 `3fc08b4` 只含 **2 个文件**（`ANDROID-0.1.1-TASKBOOK.md` +2、`PROGRESS.md` +11），**不含 `Reviewer.md`**。
- `git status --porcelain` 显示 ` M Reviewer.md`（未提交）。
- **冻结副本自身也未受版本控制**：`git ls-files review/` = **0** —— `review/` 整个目录为未跟踪（`?? review/`）。

**对 P1 的影响**
P1 的关闭依据（第三方 Conditional Pass + P2-1 处置）**缺乏持久化保障**。一次 `git checkout -- Reviewer.md`、`git stash`、或一次未包含该文件的提交，即可能丢失 iOS + Android 全部审查历史。
**缓解**：P1 Bundle 已冻结该条目的时间点快照，且我验证其与现行文件**逐字一致**（V21）—— 但该快照位于同样未跟踪的 `review/` 下，属**同一风险面内的缓解**，而非独立保障。

**说明**：这是**仓库/流程层面的问题**，不是 P1 实现者的越界或实现缺陷。

---

### F2 · Minor · Bundle 对 `Reviewer.md` 变化的归因不准确

**现象**
`P1-REVIEW-BUNDLE.md` §B3「快照说明」与 `evidence/reviewer-p1-excerpt.md` 头部均称：

> 「`repo:Reviewer.md` 当前正被**外部 Reviewer 进程持续写入**……按 git diff 统计，本次外部修改是在第 836 行后**插入 3188 行 iOS 评审内容**（使 P1 条目整体下移）」

**实测**
- 「第 836 行后插入 3188 行」实为 `git diff` **相对已提交 HEAD 的累积差异**（详见 F1：4 天内累积的 Stage 6 之后全部内容），**不是**某一次「外部写入」。
- Bundle 任务期间 `Reviewer.md` 的**唯一实际变化**是：mtime `2026-09-22 18:57:14`，P1 条目由第 **3245** 行下移至第 **3373** 行，**位移恰为 +128 行** —— 即新增的 **P0 审查记录**（`### Review: 2026-09-22 · Android 0.1.1 · P0`）。该记录**不是** iOS 内容，也不来自「外部 Reviewer 进程」，而是本项目新完成的 **P0 独立审查归档**。

**对 P1 的影响**
Bundle 的**处置是正确的**：两次抽取 + 逐字比对，得到「P1 条目未被改写」的结论 —— 我独立复核该结论**成立**（V21）。
但其**归因说明错误**，且该错误恰好**掩盖了 F1**（真正的问题是这些内容从未提交，而非「正在被外部进程写入」）。属记录准确性问题，不影响 P1 实现结论。

---

### F3 · Minor · Bundle L6 未完整列举 P1 交付物在后续阶段被改动的情况

**现象**
`P1-REVIEW-BUNDLE.md` §E-L6 只举 **1 个**例子：「部分 P1 交付代码已被后续阶段改写：`ProfileActivity.kt` 在 P4（`3b9fab5`）被重写」。

**实测**（`git log aab54f5..HEAD -- <file>`）P1 的 **6 个 UI 交付类**均在 P4（`3b9fab5`）被改动：

| P1 交付文件 | P1 之后改动次数 |
|---|---|
| `ProfileActivity.kt` | 1（`3b9fab5`） |
| `ProfileAccountActivity.kt` | 1（`3b9fab5`） |
| `SettingsActivity.kt` | 1（`3b9fab5`） |
| `HomeModulesActivity.kt` | 1（`3b9fab5`） |
| `ImportExportActivity.kt` | 1（`3b9fab5`） |
| `InfoPageActivity.kt` | 1（`3b9fab5`） |
| `LocalPrefs.kt` / `AppearanceSupport.kt` / `SettingRows.kt` / `build.gradle.kts` / `AndroidManifest.xml` | **0** |

**对 P1 的影响**
**实际风险已被缓解**：Bundle 的 `reference/code-at-P1/`（13 个 Kotlin 文件）与 `layouts-at-P1/`（5 个 XML）**已完整提供这 6 个文件的 P1 快照**，Reviewer 不依赖当前工作区。仅**披露不完整**。

---

### F4 · Minor · 静态用例数与记录用例数存在**系统性 +1** 偏移，机制未确认

**现象**
同一套计数方法在 P0、P1 两个时点得到**一致的 +1 偏移**：

| 时点 | 静态 `@Test`（本人复算） | 记录值（Gradle / 第三方 XML） | 偏移 |
|---|---|---|---|
| P0 基线 `427db10` | **197** | **198** | +1 |
| P1 `aab54f5` | **220** | **221** | +1 |

**证据**
- 静态计数：`git grep -o "@Test" <rev> -- android/app/src/test`（P0 = 197 / 42 文件；P1 = 220 / 48 文件，见 V15）。
- 已排除全部常见放大机制（两个时点均成立）：无 `Parameterized` / `@RepeatedTest`、无 `abstract`/`open` 测试基类、无测试类互继承、support 文件 0 个 `@Test`、`@Ignore` = 0。
- 归档日志（P0 与 P1）均**不含计数行**，无 per-test XML。

**对 P1 的影响**
偏移在**两个独立时点重复出现且恒为 +1**，这**不支持**「记录值算错」的解释，而指向某种**一致的计数口径差异**（例如 Gradle 对某个特殊用例/类的一次额外计数）。因此：
- 记录值 221 **不因此被判定为错误**；
- 但也**仍无法独立复算**（无 per-test 报告），机制**未确认**。

> **对 P0 审查的交叉影响（重要）**：P0 审查的 **F1（198 vs 197）** 当时只有单一数据点，被列为 Major。本项在 P1 时点取得第二个数据点，偏移方向与幅度一致，**降低了「198 系记录错误」的可能性**，但不改变「无法独立复算」这一结论。
> **按 Owner 对 P0 的处置决定**（保留事实差异、不擅自改动），本报告**未**修改 `review/p0/` 任何内容，仅在 §7 列为待 Owner 决定事项。

---

### F5 · Observation · 「P2-1」在本仓库亦同名异义

- `63f4b86`（**2026-09-14**）的提交信息为「**P2-1 关闭**：将项目级审查记录纳入版本控制」—— 此为 **Stage 2** 的 P2-1。
- Android 0.1.1 **P1 的 P2-1** 是 `BookkeeperApp.kt` 越出 v4.1 白名单（2026-09-18）。
- 二者同名不同义，且 `63f4b86` 时间上**早于** P1。检索「P2-1 关闭」会同时命中两处，且本项目中「P0」已存在三重同义（见 P0 报告 F7）—— 阶段编号与问题编号的命名空间未分离。

**对 P1 的影响**：无。属检索/记录清晰度问题。

---

### F6 · Observation · P1 无阶段专属验收条款，但有独立第三方阶段结论

- 任务书 §5 的 20 条验收**全部针对 0.1.1 整版**（已于 P0 审查确认），**无 P1 专属条款**。
- 与 P0 的**关键差别**：P1 **有**独立的第三方 Reviewer 阶段结论（Conditional Pass）+ 决策层追认 + 明确的关闭动作（v4.2 补白名单）。
- 因此「P1 是否达验收」**有判据**（第三方结论 + 追认），不像 P0 完全无判据。

**对 P1 的影响**：Bundle §A3/L2 已如实记录，判断准确。

---

### Findings 汇总

| ID | Severity | 一句话 |
|---|---|---|
| F1 | **Major** | P1 的 Reviewer 结论 + 冻结副本均未纳入版本控制（`Reviewer.md` 自 09-14 起未提交；`review/` 未跟踪） |
| F2 | Minor | Bundle 把「累积未提交差异」误述为「外部进程写入 3188 行 iOS 内容」 |
| F3 | Minor | Bundle L6 只举 `ProfileActivity.kt`，实际 P1 有 6 个 UI 类在 P4 被改（快照已提供，风险已缓解） |
| F4 | Minor | 静态用例数与记录值呈**系统性 +1**（197/198、220/221），机制未确认 |
| F5 | Observation | 「P2-1」同名异义（Stage 2 与 Android P1） |
| F6 | Observation | P1 无阶段专属验收条款，但有第三方阶段结论作为判据 |

---

## 4. Evidence Gaps

| # | 无法确认项 | 本次已尝试的验证 | 剩余不确定性 |
|---|---|---|---|
| G1 | **221 tests / 0 failures / 0 errors / 4 skipped 的原始计数** | 静态复算 = 220（48 文件）；排除参数化 / 继承 / `@Ignore`；确认 `BUILD SUCCESSFUL` + 测试任务实际执行 | **无 per-test XML** → 无法独立复算；系统性 +1 偏移机制未知（F4）。第三方 Reviewer 的 XML 统计是**记录**，非原始文件 |
| G2 | **4 个 skipped 是否确为 Gradle 所记的 skipped** | 已定位 4 处 `Assume` 门控（V18），与 P0 时点同址同数 | 无 `TEST-*.xml` → Gradle 当时的实际分类无法确认 |
| G3 | **冻结资产校验（§5-19）在 P1 是否运行并全绿** | 确认 `ios/tools/verify_frozen_assets.py` **存在** | P1 记录与 `evidence/` 中**无 P1 的运行日志** → 无法确认（Bundle L4 自陈成立） |
| G4 | **P1 在远端仓库的存在性** | 确认本地提交 `aab54f5` 存在 | Reviewer 记录当时 `origin/master = 3f5e0f9`（未推送）；Bundle 未查询远端 → 无法确认后续是否推送（Bundle L3 成立） |
| G5 | **P1 阶段的实际视觉 / 真机表现** | — | P1 明确未做视觉取证，Reviewer 亦注明「未做真机/模拟器 UI 走查」→ **无法确认**（Bundle L7 成立） |
| G6 | **`Reviewer.md` P1 条目的持久性** | 确认其当前存在且与冻结副本逐字一致（V21） | 该条目**未提交**（F1）→ 其「存在」依赖工作区状态，**无法从 git 独立获取** |
| G7 | **P1 当时的本机环境**（内存、`JAVA_HOME`、需 `in-process` 参数） | — | 环境类不可复现（Bundle N6 成立） |
| G8 | **P1 提交中的 40 个文件是否逐一无误** | 已核对文件数、增删行、禁改路径、P2/P3 页面、版本号、Manifest、测试类 | 未逐文件人工复核全部 40 个文件的内容正确性（超出阶段审查必要范围） |

**其中属于「重要」的**：G1（用例计数）、G6（P1 结论的持久性，与 F1 关联）、G3（冻结资产校验缺失）。

---

## 5. Historical Accuracy

判断 P1 **当前记录**是否准确反映 P1 **当时**状态。

### 5.1 记录未被改写 —— 已独立确认

| 检查 | 结果 |
|---|---|
| `PROGRESS.md` P1 节 at-closeout（`3fc08b4`）vs current | **逐字一致**（V20） |
| `Reviewer.md` P1 条目 vs Bundle 冻结快照 | **正文逐字一致**（V21） |
| P1 归档测试日志 | 由 `aab54f5` 引入，**此后无修改提交**（V6） |

→ **P1 的历史记录没有被回填、美化或事后修改。**

### 5.2 当前工作区 ≠ P1 状态 —— Bundle 已正确区分（部分）

| 文件 | P1 状态 | 当前状态 | Bundle 是否已标注 |
|---|---|---|---|
| `ProfileActivity.kt` 等 6 个 UI 类 | `aab54f5` 版本 | P4 改写 | ✅ L6（但只举 1 例，见 F3） |
| `ANDROID-0.1.1-TASKBOOK.md` | v4.1（起点）/ v4.2（收口） | v4.2（同一版本，未再变） | ✅ 已提供两份冻结副本 |
| `evidence/android-0.1.1/` | +1 个文件（`tests-0.1.1-p1.log`） | 52 个文件 | ✅ L5 |
| `Reviewer.md` | P1 条目 | 同一内容 + P0 条目 + 未提交历史 | ⚠️ 见 F2（归因错误） |

→ Bundle **提供了 `reference/code-at-P1/` 与 `layouts-at-P1/` 完整快照**，Reviewer 无需依赖当前工作区，实践上**未把当前状态冒充 P1 状态**。

### 5.3 历史 `Conditional Pass` 是否与当前证据一致

**未直接继承结论，逐项复核如下：**

| Reviewer 当时的结论 | 本次独立复核 | 是否一致 |
|---|---|---|
| ① 本机偏好 4 类、真本机隔离、`DraftStore.kt` 零改动 | `LocalPrefs.kt` 已提供 P1 快照；P1 未触碰 `data/` 下既有文件（V9） | ✅ 一致 |
| ② 默认支付方式仅影响手动记账**新建** | `ManualEntryActivity.kt` P1 快照已提供 | ✅ 一致（Bundle R2 判定成立） |
| ③ 昵称可改 / 空回落 / 不进导出 / 无账号语义 | `ProfileAccountActivity.kt` P1 快照已提供 | ✅ 一致 |
| ④ 「我的」8 条目真实可达、无死链 | `ProfileActivity.kt` / `SettingRows.kt` / `activity_profile.xml` P1 快照已提供 | ✅ 一致 |
| ⑤ 导入/导出迁移后行为等价、**测试迁移而非放宽** | `SecurityUiTest` 8→4 + `ImportExportUiTest` / `SettingsUiTest` 承接；`aab54f5` 未改 `ImportActivity.kt` / `importer/**` | ✅ 一致 |
| ⑥ API Key 唯一落点「设置 → AI 设置」；`SecurityActivity` 收敛 | `SecurityActivity.kt` / `SettingsActivity.kt` / `activity_security.xml` P1 快照已提供 | ✅ 一致 |
| ⑦ 底部导航第 5 项改「我的」 | **我独立验证**：layout 中 5 项 ID 与顺序正确，`nav_import_label` 1→0（V11/V12） | ✅ 一致 |
| ⑧ **未提前做 P2/P3/P4** | **我独立验证**：`AiEntryActivity` / `LedgerListActivity` / `ReportActivity` / `BudgetActivity` 零改动（V10） | ✅ 一致 |
| ⑨ 范围 vs 白名单 → **P2-1**（1 个文件越界） | **我独立验证**：`BookkeeperApp.kt` 确有该 2 行代码改动（V13），且确不在 v4.1 白名单内 | ✅ 一致 |
| ⑩ 全量测试独立复跑 | 归档日志可支持「构建成功 + 测试实际执行」（V19）；**计数 221 无法独立复算**（G1） | ⚠️ 部分一致 |
| P2-1 处置 | **我独立验证**：v4.2 §4 补白名单 + §10 登记（V14）；`3fc08b4` 只改 2 文件 | ✅ 一致 |

→ **历史 Conditional Pass 的实质结论与当前证据一致**，未发现虚报或夸大。唯一不能完全复核的是第 ⑩ 项的**用例计数**（与 P0 同构的证据缺口）。

### 5.4 结论

**P1 当前记录基本准确地反映了 P1 当时状态。** 未发现历史被改写、成果被夸大、失败被删除的情形。
需要修正的只有 2 处**局部**问题：F2（Bundle 归因错误）与 F3（披露不完整）；另 F1 为**记录持久性**问题（非准确性问题）。

---

## 6. Boundary Check

| # | 边界要求 | 判定 | 依据 |
|---|---|---|---|
| B1 | **未触碰 `core/**`** | ✅ **未越界** | V9（`git show --name-only` grep = 空） |
| B2 | **未触碰 `data/db/**`、`DraftStore.kt`** | ✅ **未越界** | V9 |
| B3 | **未触碰冻结资产 / Gold / BLIND / Baseline / 跨端 Boundary** | ✅ **未越界**（P1 提交内） | V9；冻结资产校验脚本的运行证据缺失（G3，属**证据缺口**而非越界证据） |
| B4 | **未触碰 Web（`app/`、`tests/`）与 iOS（`ios/`）** | ✅ **未越界** | V9 |
| B5 | **未新增依赖** | ✅ **符合自述** | `build.gradle.kts` 在 P1 仅改版本号 2 行（V2），P1 之后 0 改动（V24） |
| B6 | **未提前做 P2 范围**（AI 页 / 流水页入口收敛） | ✅ **未越界** | V10：`AiEntryActivity` / `LedgerListActivity` 零改动；D4/P3-3「导入入口收敛只完成一半」**属实**，但其未完成部分正属 P2 范围，P1 未越界 |
| B7 | **未提前做 P3 范围**（首页 4 模块渲染） | ✅ **未越界** | `HomeActivity.kt` 仅导航相关改动；首页模块渲染留待 P3（Bundle 与 Reviewer ⑧ 一致，我复核 V10 支持） |
| B8 | **未提前做 P4 范围**（视觉重构 / 图表） | ✅ **未越界** | P1 提交中无图表 / Canvas 代码；P1 6 个 UI 类的 P4 改写发生在 **P1 之后**的 `3b9fab5`（F3 表） |
| B9 | **Manifest 改动限于「仅新增 Activity 声明」** | ✅ **符合白名单** | V3/V4：仅 +6 个 Activity，无其他 Manifest 语义变更（权限 / 组件导出等未变） |
| B10 | **白名单符合性** | ⚠️ **1 处例外，已闭环** | `BookkeeperApp.kt` 越出 v4.1 §4 白名单（**P2-1**，V13）；经 Reviewer 判 P2 → 决策层追认 → v4.2 补登记（V14）⇒ **P1 范围内已闭环** |

### 关于 B10 的说明

`BookkeeperApp.kt` 的 2 行接线在 P1 当时**确实越出** v4.1 §4 白名单，且任务书规定「越界前先停下报告」而执行者未按该例外上报 —— 这一点**历史记录本身已如实记载**（Reviewer P2-1 + v4.2 变更记录），并经决策层追认关闭。
**本次审查不重新裁决该历史处置**，仅确认：(a) 事实存在（V13）；(b) 已按项目流程闭环（V14）。

---

## 7. Owner Decisions

**D1 · `Reviewer.md` 未纳入版本控制（F1）是否处理、如何处理？**
`Reviewer.md` 自 `63f4b86`（2026-09-14）后约 3190 行审查记录（含 iOS 全部 + Android P1–P5 + 本次 P0 归档）**从未提交**，且 `review/` 目录整体未跟踪。可选：
- 方案 A：由 Executor 将 `Reviewer.md`（及 `review/` 冻结产物）纳入版本控制并提交；
- 方案 B：明确接受「审查记录仅存于工作区」的风险，不提交；
- 方案 C：仅将 `review/` 下的冻结 Bundle 提交，`Reviewer.md` 维持现状。
> Reviewer 不代选。**注**：本次审查**未**做任何提交。

**D2 · P1 时点取得的「系统性 +1」新证据（F4）是否回补到 P0 记录？**
P0 审查的 F1（198 vs 197）当时只有单一数据点；现 P1 时点得到 220 vs 221，偏移方向与幅度一致。按 Owner 对 P0 的处置（「能补证则补证…不擅自改成 197 或 198」），是否需要在 `review/p0/P0-REVIEW-REPORT.md` 或 `Reviewer.md` 的 P0 条目中**追加一条佐证说明**（不改动原 F1 结论）？
> 本次审查**未**修改 `review/p0/` 任何内容。

**D3 · P1 是否具备被接受的条件、以何判据？**
P1 无阶段专属验收条款（F6），但存在第三方 Conditional Pass + 决策层追认 + 明确关闭动作。需要 Owner 明确：是否以「第三方结论 + 追认闭环」作为 P1 的验收依据。

**D4 · Bundle 的 2 处记录问题（F2/F3）是否需要 Executor 修正 Bundle？**
两者均为**记录/披露层面**问题，不影响 P1 实现结论。是否要求修正 `P1-REVIEW-BUNDLE.md`（§B3 归因说明、§E-L6 列举），或仅在本报告中留存。

**D5 · G3（P1 冻结资产校验无执行证据）是否需要补充说明？**
P1 记录与归档中无 `verify_frozen_assets.py` 的 P1 运行日志。是否需要在 P1 记录中登记为已知证据缺口（P5 阶段有该证据，但那是后续阶段）。

**D6 · 本次审查结论是否需回填 `PROGRESS.md` / `Reviewer.md`？**
按 `REVIEW-RULE.md` §13，审查结果应写入 `Reviewer.md`。本次报告落在 `review/p1/P1-REVIEW-REPORT.md`。是否需在 `Reviewer.md` 追加 P1 独立审查条目，由 Owner 决定。
（本次审查**未**修改 `PROGRESS.md`，亦**未**修改 `Reviewer.md`。）

---

## 8. Review Conclusion

### 8.1 计数

| Severity | 数量 |
|---|---|
| **Blocker** | **0** |
| **Major** | **1**（F1 审查记录未纳入版本控制） |
| **Minor** | **3**（F2 归因错误；F3 披露不完整；F4 系统性 +1 偏移） |
| **Observation** | **2**（F5 术语重载；F6 无阶段专属验收条款） |

### 8.2 是否存在无法确认的重要事项

**是。** 三项：

1. **G1 · 用例计数 221** —— 静态复算 220，系统性 +1 偏移机制未确认，**无 per-test XML 无法独立复算**。
2. **G6 · P1 Reviewer 条目的持久性** —— 该条目**未提交**，只能从工作区读取（与 F1 关联）。
3. **G3 · 冻结资产校验在 P1 是否运行** —— 无 P1 执行证据。

### 8.3 是否具备进入 Owner Acceptance 的条件

**具备。**

理由：
- **无 Blocker。**
- **边界可独立确认**：P1 未触碰 `core/**` / `data/db/**` / `DraftStore.kt` / Web / iOS（V9），未提前做 P2/P3/P4（V10），Manifest 仅 +6 Activity（V3/V4）。**唯一越界（P2-1）已按项目流程闭环。**
- **产物可独立确认**：40 文件 / +3200 / −461（V1）、版本号 0.1.1 / versionCode 2（V2）、48 测试类（V5）—— 全部与记录一致。
- **历史真实性可独立确认**：P1 节与 Reviewer P1 条目均**未被改写**（V20/V21）。
- **历史 Conditional Pass 的实质结论与当前证据一致**（§5.3 逐项复核），未发现虚报。
- **Bundle 完整性**：P1 Bundle 33/33、P0 Bundle 19/19 SHA-256 全部一致（V22/V23）。

Owner 在裁决前应知悉：

- **F1**：P1 关闭所依赖的第三方结论**未纳入版本控制**，存在丢失风险（仓库/流程问题，非实现缺陷）。
- **F4/G1**：用例计数无法独立复算；但两个时点一致的 +1 偏移**倾向于排除「记录值算错」**。
- **F2/F3**：Bundle 有 2 处记录层面的不精确，**不影响** P1 实现结论。

### 8.4 明确的保留

- 本报告**不给出 P1 的 Pass / Conditional Pass / Fail**。
- 本报告**不将 P1 标记为 PASS / CLOSED**（历史 Conditional Pass 系当时的第三方结论，本次不继承亦不推翻）。
- 本报告**未修改** `PROGRESS.md`、`Reviewer.md`、`review/p0/`、Android 源码、任务书或设计文件。
- 本报告**未审** P2–P5，对后续阶段不做任何判断。

---

## 附：审查方法说明

- 所有 Git 复算均为**只读**命令（`log` / `show` / `diff` / `ls-tree` / `grep`），未做任何写操作。
- 所有 SHA-256 均以 `sha256sum` 直接对文件计算，Bundle 内登记值**仅用于比对**，不作为结论来源。
- 对 Bundle 的每条「已确认」声明，优先回到仓库原始来源核对；对每条「无法确认」声明，尝试独立再验证（结果见 §5.3 —— 其中 4 个 skipped 的名单被证明**可从源码结构佐证**）。
- 对历史 `Conditional Pass` **未直接继承**，逐项（①–⑩）复核后才给出「一致」判断。

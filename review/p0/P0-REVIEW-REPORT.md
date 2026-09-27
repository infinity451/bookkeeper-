# Bookkeeper · P0 阶段独立审查报告

> **审查对象**：`Android 0.1.1` 阶段 **P0**（开工前核查与基线确认）—— 不是 `REVIEW-RULE.md` §6 的严重级别 P0。
> **审查性质**：首次独立审查。P0 此前**从未**被 Reviewer 审查过（见 F8）。
> **审查基线**：仓库 HEAD `1a272b608697fbdd225415d63d11da46c794b000`；Bundle 冻结时间 2026-09-22 18:27:33。
> **审查时间**：2026-09-22 18:40。
> **审查者**：独立 Reviewer（Claude CLI，无历史会话上下文，无 Penpot）。
>
> **本报告给出审查结论，不给出 PASS / CLOSED。** 是否接受 P0 由 Owner 决定。
> 未修改 `PROGRESS.md`，未修改任何被审材料。

---

## 1. Review Scope

### 1.1 实际检查的材料

| 类别 | 材料 |
|---|---|
| 项目规则 | `review/p0/reference/REVIEW-RULE.md`（并与仓库现行 `REVIEW-RULE.md` 逐字节比对） |
| P0 Bundle | `P0-REVIEW-BUNDLE.md`、`P0-MANIFEST.json`、`P0-FREEZE.md` |
| Bundle evidence | `git-p0-commits.md`、`p0-recompute-2026-09-22.md`、`p0-section-vs-current.md`、`baseline-test-classes-427db10.md`、`evidence-README.at-P0.md`、`baseline-0.1.0-tests.log` |
| Bundle reference | `PROGRESS-p0-section.at-P0.md`、`PROGRESS-p0-section.current.md`、`ANDROID-0.1.1-TASKBOOK.v4-original-commit.md`、`ANDROID-0.1.1-TASKBOOK.v4.1-at-P0.md`、两份 `build.gradle.kts`、`code-at-baseline/*` |
| 仓库原始来源 | `git log/show/diff/ls-tree/grep`（commit `427db10` / `9e25527` / `4b2de9f` / `3fc08b4` / `0915bd6` / `HEAD`）、`dist/bookkeeper-0.1.0.apk`、`dist/apk-sha256.txt`、`Reviewer.md`、`ANDROID-0.1.1-TASKBOOK.md`（现行 v4.2）、`evidence/android-0.1.1/` |
| 环境 | `C:\Program Files\Java\jdk-17`、`E:\leidian\LDPlayer9` 路径存在性 |

### 1.2 本次实际做的独立复算 / 独立比对

- `sha256sum dist/bookkeeper-0.1.0.apk`
- `git show --stat 9e25527 / 4b2de9f`；`git diff 427db10..4b2de9f -- android/`；`git diff 427db10..4b2de9f -- android/app/build.gradle.kts`
- `git diff 9e25527..4b2de9f -- ANDROID-0.1.1-TASKBOOK.md`（任务书 v4 → v4.1 全量差异）
- `git ls-tree -r 427db10 -- android/app/src/test`（文件数 / 计数）
- `git grep` @ 427db10：`@Test` 计数、`@Ignore`、`Parameterized` / `@RepeatedTest`、`@RunWith`、测试类继承、`Assume.*`
- 逐文件 `sha256sum` 比对 `P0-MANIFEST.json` 登记的 SHA-256（9 项抽样）
- `diff` P0 节 at-P0 vs current；`git diff 4b2de9f..HEAD -- <P0 归档文件>`
- `git show --numstat` 对 `evidence/android-0.1.1/` 逐 commit 文件增量
- `git grep` 计数 `ANDROID-0.1.1-TASKBOOK.md` §5 验收条目

### 1.3 本次**未**覆盖

- 未审 P1、P2、P3、P4、P5（超出范围）。
- 未重新执行 0.1.0 全量单测（本机无 `android/` 构建环境上下文，且 P0 日志的 per-test 报告未归档）。
- 未使用任何 Penpot 相关材料（与 P0 无关）。

---

## 2. Verified

以下为**有直接证据支持**、且由本次审查独立复算或独立比对确认的 P0 事实。

### 2.1 基线与 Git

| # | 事实 | 我的独立验证 |
|---|---|---|
| V1 | 基线 commit `427db10` 存在，提交信息为「Stage 6.8 重建 User Key 测试包（基线 commit 8197656，含首页 V1 + 品牌图标 + 深色修复）」 | `git log -1 427db10` ✅ |
| V2 | `dist/bookkeeper-0.1.0.apk` 大小 **2,898,244 bytes**，SHA-256 = `53979D98A6C1551919C9EF14546C21997C20F97A7CFAA1E45C80D3391E222E13` | `sha256sum` **逐字一致** ✅ |
| V3 | P0 两个 commit 存在且元数据吻合：`9e25527`（2026-09-17 23:35:56）、`4b2de9f`（2026-09-17 23:38:26） | `git log` ✅ |
| V4 | `9e25527` = **1 个文件，+342 行**（仅 `ANDROID-0.1.1-TASKBOOK.md`） | `git show --stat` ✅ |
| V5 | `4b2de9f` = **4 个文件，+136 / −1**：taskbook +3/−1、`PROGRESS.md` +42、`evidence/android-0.1.1/README.md` +24、`baseline-0.1.0-tests.log` +68 | `git show --stat` ✅ |
| V6 | 归档 README = **24 行**、归档日志 = **68 行**（与 V5 吻合） | `wc -l` ✅ |
| V7 | **任务书 v4 → v4.1 的全部差异 = 2 行**：§4 白名单追加 `data/prefs/LocalPrefs.kt` 1 行 + §10 追加 v4.1 变更记录 1 行。**范围 / 验收条目 / 不做事项均未被改动** | `git diff 9e25527..4b2de9f`（全量输出已核） ✅ |
| V8 | 基线未被 P0 破坏：`git diff 427db10..4b2de9f -- android/` **仅返回** `android/app/build.gradle.kts`，且该文件差异**只是 2 行注释**；`versionCode = 1` / `versionName = "0.1.0"` **未变** | 全量 diff 已核 ✅ |
| V9 | `REVIEW-RULE.md` 自 P0 以来无提交改动，且仓库现行文件与 Bundle 冻结副本 **逐字节相同** | `git log 4b2de9f..HEAD -- REVIEW-RULE.md` 为空；`diff -q` = IDENTICAL ✅ |
| V10 | 当前工作区 `BLOCKED.md` / `PROGRESS.md` / `Reviewer.md` **仍为未提交修改**，与 P0 自述「未提交前任遗留工作区改动」连续一致 | `git status --porcelain` ✅ |

### 2.2 产物存在性

| # | 事实 | 我的独立验证 |
|---|---|---|
| V11 | P0 的 4 项产物确实由 `4b2de9f` 引入（见 V5），且 taskbook v4 由 `9e25527` 引入（见 V4） | ✅ |
| V12 | P0 归档的 2 个文件自 `4b2de9f` 起**未被修改** | `git diff --stat 4b2de9f..HEAD -- <2 文件>` 为空 ✅ |
| V13 | 当前 `PROGRESS.md` 的 P0 节与 P0 当时**正文逐字一致**，唯一差异是标题层级 `###` → `####` | `diff` 输出仅第 1 行 ✅ |
| V14 | Bundle 完整性：抽样 9 个文件的 SHA-256 与 `P0-MANIFEST.json` 登记值**全部一致** | 逐文件 `sha256sum` ✅ |
| V15 | 当前 `evidence/android-0.1.1/` 共 **52 个文件**（P0 贡献 2 个），**不等于 P0 状态** | `find -type f \| wc -l` = 52 ✅ |

### 2.3 测试证据（可独立支持的部分）

| # | 事实 | 我的独立验证 |
|---|---|---|
| V16 | 基线 **测试类文件数 = 42**（`*Test.kt`）；该目录共 47 个 `.kt`，另 5 个为 `*TestSupport.kt` | `git ls-tree` + `grep -c` ✅ |
| V17 | 42 个测试类文件**全部含 `@Test`**；5 个 support 文件含 **0 个** `@Test` | `git grep -l "@Test"` = 42 ✅ |
| V18 | 归档日志结尾为 `BUILD SUCCESSFUL in 2m 30s` / `29 actionable tasks: 29 executed`，与 P0 记录「2 分 30 秒」吻合 | 原文 ✅ |
| V19 | 归档日志显示 `:app:compileDebugUnitTestKotlin` 与 `:app:testDebugUnitTest` **均实际执行**，且 `29 actionable tasks: 29 executed`（**无 UP-TO-DATE**）→ 测试**真实执行**，非缓存命中 | 日志原文 ✅ |
| V20 | `android/app/build.gradle.kts` 的 `testOptions` 中**无 `ignoreFailures`** → Gradle 在测试失败时会**中断构建**。因此 `BUILD SUCCESSFUL` + V19 **可独立支持「0 failures / 0 errors」**这一结论（就实际执行的用例而言） | `grep` + 全量 diff 已核 ✅ |
| V21 | **4 个 skipped 的名单可从基线源码独立佐证**：427db10 下含 `Assume.assumeTrue` 门控的测试方法恰为 4 处 —— `LiveGatewayIntegrationTest.kt:39,47`（2）、`AskLiveEvalTest.kt:59`（1）、`ImportCrossEndTest.kt:143`（1，与 `:147` 同属一个用例）；且全仓 `@Ignore` = **0** | `git grep -n "@Ignore\|Assume"` ✅ |

### 2.4 结构事实

| # | 事实 | 我的独立验证 |
|---|---|---|
| V22 | 任务书 §5「验收标准」共 **20 条**（编号 1–20），**全部针对 0.1.1 整版交付**（导航 / 首页重构 / 我的 8 条目 / 设置 4 组 / 自绘图表 / `versionName=0.1.1` / `dist/bookkeeper-0.1.1.apk` / 冻结资产校验），**无一条为 P0 专属** | 全文抽取已核 ✅ |
| V23 | 当前工作区任务书为 **v4.2**，由 `3fc08b4`（2026-09-18，**P0 之后**）引入 | `grep` + `git log -1 -- ANDROID-0.1.1-TASKBOOK.md` ✅ |
| V24 | `Reviewer.md` 的 `## Android 0.1.1` 章节（:3243）**首条 Review 为 P1**（`Reviewer.md:3245`），**无 P0 条目** | `grep -n "^### Review"` ✅ |
| V25 | `review/` 目录**未被 git 跟踪**（`??`），本 Bundle 与本次报告均在 git 之外 | `git status --porcelain` ✅ |
| V26 | `UI-2.0-TASKBOOK.md` / `UI-FIX-TASKBOOK.md` 均未被 git 跟踪，无版本历史 | 同上 ✅ |

---

## 3. Findings

Severity 取值：**Blocker** / **Major** / **Minor** / **Observation**。

---

### F1 · Major · 基线用例数「198」与静态可复算证据「197」不符

**现象**
P0 的核心交付物之一是「开工前基线实测 = **42 个测试类 / 198 tests / 0 failures / 0 errors / 4 skipped**」。
本次独立静态复算得到的是 **197**，而非 198。

**证据**
- `git grep -o "@Test" 427db10 -- android/app/src/test | wc -l` = **197**
- 该 197 个 `@Test` 分布于 **42** 个文件（V16/V17 已确认无一文件缺 `@Test`、support 文件 0 个）
- `git grep -n "Parameterized\|@RepeatedTest"` @ 427db10 = **空** → **不存在参数化用例**（参数化是「1 个 `@Test` → N 个动态用例」的唯一常见放大机制）
- `git grep -n "^abstract class\|^open class"` @ 427db10 = **空**，且无任何测试类继承另一个测试类 → **不存在继承导致的用例放大**
- 归档日志 `baseline-0.1.0-tests.log` **不含任何计数行**（无 `198 tests`、无 `4 skipped`、无 per-test XML/HTML）。全文仅为 Gradle 控制台输出。

**对 P0 的影响**
在「无参数化 + 无继承 + 一文件一类」的条件下，JUnit 的动态用例数**应当等于**静态 `@Test` 数 = 197。因此 P0 记录的 198 **缺少可复算支撑，且与最接近的静态证据相差 1**。

需要明确的是：
- 这**不推翻**「基线构建成功、0 failures / 0 errors」（V19/V20 已独立支持）。
- 但 P0 自述这 4 个数字为「**本机真实执行，非引自历史记录**」，其中 1 个数字既无法从归档证实、又与静态证据不符且无解释。
- 侧证：任务书记载 P1 阶段为「48 类 / 221 tests / 4 skipped」（`ANDROID-0.1.1-TASKBOOK.md:345`）—— `4 skipped` 跨阶段恒定，与 V21 相符；但该来源同样未归档 per-test 报告。

**本项不构成 Blocker 的理由**：不影响 P0 的边界结论、基线完整性结论与产物存在性结论；仅为基线数字的准确性问题。

---

### F2 · Major · P0 没有专属验收条款，「P0 是否达到验收」无冻结判据

**现象**
无法回答「P0 是否达到验收」，因为仓库中不存在针对 P0 阶段的冻结验收条款。

**证据**
- 任务书 §5「验收标准」共 20 条（V22），**全部**描述 0.1.1 整版交付物（`dist/bookkeeper-0.1.1.apk`、`versionName=0.1.1`、导航改造、首页重构、我的 8 条目、自绘图表等），**无一条**可在 P0 阶段被判定。
- P0 自述的验收依据只有其自身的 6 项目标（Bundle §A1）。
- 无 P0 阶段的 Reviewer 结论（V24）。

**对 P0 的影响**
P0 的「完成」目前**只能靠执行者自述 + 逐项证据**判定，缺少与任务书同等效力的冻结判据。本次审查因此**不给出「P0 达到验收」的结论**，只逐项核对「P0 自述目标是否有证据」（见 §2）。
这是**任务书结构层面的缺口**，不是 P0 执行者的违规。

---

### F3 · Minor · Bundle 将 50 个证据目录新增文件归因于 P5（`0915bd6`），实际由 P1–P5 合计新增

**现象**
`P0-REVIEW-BUNDLE.md` §B1 与 §E-L8 均写「P5（`0915bd6`）向 `evidence/android-0.1.1/` 新增 **50 个文件**」。

**证据**
逐 commit 统计该目录的文件增量：

| commit | 阶段 | 新增文件数 |
|---|---|---|
| `aab54f5` | P1 | 1 |
| `b2ea857` | P2 | 1 |
| `7683034` | P3 | 14 |
| `cba38dd` | P3 稳定性 | 7 |
| `3b9fab5` | P4 | 23 |
| `0915bd6` | P5 | **4** |
| **合计** | | **50** |

`0915bd6` 本身只新增 **4** 个文件（`badging-0.1.1.txt`、`release-build-0.1.1-final.log`、`release-sha256-0.1.1.txt`、`tests-0.1.1-final.log`）。

**对 P0 的影响**
**仅影响 L8 的叙述精度，不影响其实质结论**。L8 的要点（「当前目录 ≠ P0 状态，P0 产物 = 2 个文件」）经我独立确认**成立**（V15）。且 Bundle 自带的 `evidence/p0-recompute-2026-09-22.md` §4 **已正确列出全部 6 个 commit**，故此为叙述层面的归因不精确，非证据缺陷。

---

### F4 · Minor · P0 证据 README 声称归档日志「证明」42/198/0/0/4，与日志实际内容不符

**现象**
P0 归档的 `evidence/android-0.1.1/README.md`（内容见 `evidence/evidence-README.at-P0.md`）第 10 行写：

> `baseline-0.1.0-tests.log` ｜ 0.1.0 基线全量单测日志（开工前实测，**证明**改动前基线为 42 类 / 198 / 0 / 0 / 4）

**证据**
该日志全文 68 行，**不含任何计数行**；只含 Gradle 任务列表、Kotlin 弃用告警与构建收尾行（`BUILD SUCCESSFUL in 2m 30s` / `29 actionable tasks: 29 executed`）。
它能够证明的是：**该次构建成功**、**测试任务真实执行**（V19）。它**不能**证明 42/198/0/0/4 中的任何计数。

**对 P0 的影响**
证据文件与其自称的证明力不匹配。属 P0 当时的**记录口径问题**：日志本身有效，但对它的「证明范围」描述过宽。
注：Bundle 自身并未重复这一夸大——Bundle §E-L1 正确地指出「日志中不包含计数行」，**Bundle 比原始 README 更准确**。

---

### F5 · Observation · 「4 个 skipped 名单」Bundle 标为无法确认，实际可从基线源码独立佐证

**现象**
Bundle 在 §B4-N2 与 §C-A6 将「4 个 skipped 的逐项名单」标为 ❌ 无法确认（理由：无 per-test 报告）。

**我的补充证据**
该名单可**从基线源码结构独立佐证**，无需 per-test 报告：

| 测试类 | 门控位置 | 门控条件 | 计数 |
|---|---|---|---|
| `LiveGatewayIntegrationTest.kt` | `:39`、`:47` | `Assume.assumeTrue(System.getProperty("gateway.live") == "true")` | 2 |
| `AskLiveEvalTest.kt` | `:59` | 同上 | 1 |
| `ImportCrossEndTest.kt` | `:143`（`:147` 同属该用例） | `Assume.assumeTrue(System.getProperty("import.testdata") == "true")` | 1 |
| **合计** | | | **4** |

且全仓 `@Ignore` = **0**（无硬跳过），与「4 个 skipped 来自 `Assume` 假设失败」一致。该结果与 P0 记录「`LiveGatewayIntegrationTest` 2、`AskLiveEvalTest` 1、`ImportCrossEndTest` 1（`testdata` 门控）」**逐项吻合**。

**对 P0 的影响**
这是对 Bundle 结论的**增强**，不是否定。N2 可从「无法确认」降级为「**已可独立佐证**」。
但需注意边界：我能佐证的是「这 4 处门控在未被满足时会跳过」；我**无法**确认 Gradle 当时确实把这 4 处计为 `skipped`（该确认仍需 per-test 报告）。

---

### F6 · Observation · 参考稿记录中的文件名无法与现存文件对应，且无哈希留存

**现象**
P0 记录称「工作区 **3 个 PNG** 中 `19_52_05` 与 `19_52_20` **字节完全相同**」，实际只有「深色 8 屏合图」+「我的 浅色 2 屏」，浅色 8 屏合图缺失。

**证据**
当前工作区有 **4** 张参考 PNG（均未被 git 跟踪，故无历史可比对）。逐文件 SHA-256（前 16 位）：

| 文件 | SHA-256(前16) |
|---|---|
| `ChatGPT Image 2026年9月17日 19_52_05.png` | `a2d97430f1495dbc` |
| `ChatGPT Image 2026年9月17日 20_11_56.png` | `dbcae00156f04545` |
| `ChatGPT Image 2026年9月18日 16_16_40.png` | `29f54e482b873f5c` |
| `ChatGPT Image 2026年9月18日 21_14_20.png` | `189f1bedfddd5bcf` |

- 四者**互不相同**，当前工作区**不存在**字节相同的两张参考图。
- **不存在**名为 `…19_52_20` 的文件（最接近者为 `…20_11_56`）。
- 其中 2 张（09-18 批次）为 **P0 之后**才出现。

**对 P0 的影响**
与 Bundle §B4-N5 / §E-L6 的「无法确认」判断一致。补充事实：P0 记录的文件名无法与现存文件对应，且现存 4 图两两不同 —— 因此该条历史陈述**在当前工作区中无法被复现或反驳**。

---

### F7 · Observation · 「P0」在本仓库至少存在三种同名异义

| 含义 | 出处 | 是否为阶段 |
|---|---|---|
| 严重级别 P0 | `REVIEW-RULE.md` §6（「必须阻塞阶段通过」） | 否 |
| Android 0.1.1 阶段 P0 | `PROGRESS.md` P0 节 | **是** |
| Stage 3 「S3-P0」 | `Reviewer.md:231`（`### Review: 2026-09 · S3-P0 + S3-P1`） | 否（Stage 3 内的子项编号） |

**证据**：`git grep` / `grep -n "P0" Reviewer.md` 与各文件原文。

**对 P0 的影响**：无。Bundle §A0 已正确辨析前两种，未提及第三种；属术语记录完整性问题，不影响本次结论。

---

### F8 · Observation · P0 从未被独立审查过；本次为该阶段首次独立审查

**现象/证据**
- `Reviewer.md` 的 `## Android 0.1.1` 章节（`:3243`）首条为 `### Review: 2026-09-18 · Android 0.1.1 · P1`（`:3245`），**无 P0 条目**（V24）。
- P0 的产物仅作为 P1 Review 的「基线」一行被**引用**，未被**审查**。
- Bundle §B3-§C-A14 正确自陈了这一点。

**对 P0 的影响**
P0 的「已完成 P0，进入 P1」一直只是执行者自述；本次审查是它第一次被独立核对。
需要 Owner 注意：**P0 的验收若现在补做，属「事后追溯验收」**，与本项目既有的「阶段内验收」惯例不同。

---

### Findings 汇总

| ID | Severity | 一句话 |
|---|---|---|
| F1 | **Major** | 基线用例数记录 198，静态可复算为 197，差 1 且无解释；per-test 报告未归档 |
| F2 | **Major** | P0 无专属验收条款，「P0 是否达到验收」无冻结判据 |
| F3 | Minor | Bundle 将证据目录 50 个新增文件归因于 P5，实为 P1–P5 合计 |
| F4 | Minor | P0 证据 README 对归档日志的「证明范围」描述过宽 |
| F5 | Observation | 4 个 skipped 名单实际可独立佐证（Bundle 标为无法确认） |
| F6 | Observation | 参考稿文件名与现存文件不符、无哈希留存 |
| F7 | Observation | 「P0」三种同名异义 |
| F8 | Observation | P0 无 Reviewer 记录，本次为首次独立审查 |

---

## 4. Evidence Gaps

以下为**本次审查后仍无法确认**的事项。已尽可能缩小范围；仍未确认的保持「无法确认」，不做推测。

| # | 无法确认项 | 本次已尝试的验证 | 剩余不确定性 |
|---|---|---|---|
| G1 | **198 tests 的确切来源** | 静态复算 `@Test` = 197；排除参数化（无 `Parameterized` / `@RepeatedTest`）；排除继承（无 `abstract`/`open` 测试基类、无测试类互继承）；确认 support 文件 0 个 `@Test` | 差 1 的原因未知。归档无 per-test 报告 → **无法独立复算**。Gradle 的计数口径（是否计入 skipped、是否有我未覆盖的计数来源）无法验证 |
| G2 | **4 个 skipped 是否确为 Gradle 所记的 skipped** | 已定位 4 处 `Assume` 门控（F5），与 P0 名单逐项吻合 | 归档无 `TEST-*.xml` → **无法确认 Gradle 当时的实际分类** |
| G3 | **`--rerun-tasks --no-build-cache` 命令行本身** | 日志中 `29 actionable tasks: 29 executed`（无 UP-TO-DATE）与「强制真实执行」**相符** | 归档日志**不含命令行**，无法逐字确认所用参数 |
| G4 | **工具链实测输出**（JDK 版本号 17.0.16、`adb` 可用无设备、雷电模拟器 1440×2560/dpi640） | 已验证 `C:\Program Files\Java\jdk-17` 与 `E:\leidian\LDPlayer9` **路径存在** | 版本号、运行态配置、`adb` 状态**无独立日志归档** → 无法确认 |
| G5 | **参考稿 PNG 哈希清单** | 已对现存 4 图逐一取 SHA-256（F6） | P0 当时的 3 个 PNG 无哈希留存，且文件名无法对应 → **无法复核** |
| G6 | **「决策层 2026-09-17 授权 v4.1 修改任务书」的独立记录** | 已确认 v4.1 差异**仅为 2 行**、未改范围/验收/不做事项（V7）；授权事实记载于 taskbook §4/§10 与 commit message | 该授权**只有执行者自述**（PROGRESS / commit message / taskbook 正文），无独立的决策记录文件 → **无法独立确认授权本身** |
| G7 | **P0 当时的确切工作区状态** | 已确认当前 `BLOCKED.md`/`PROGRESS.md`/`Reviewer.md` 仍为未提交修改（V10） | 无 P0 时点的完整快照 → 无法排除其他未跟踪文件的变化 |
| G8 | **P0 是否有 Owner 验收 / 是否被独立复核过** | 已确认 `Reviewer.md` 无 P0 条目（V24） | 无其他验收记录可检索 → 无法确认 |

**其中属于「重要」的**：G1（基线核心数字）、G6（修改冻结任务书的授权）、G4（工具链前提）。

---

## 5. Historical Accuracy

判断 P0 **当前记录**是否准确反映 P0 **当时**状态。

### 5.1 记录未被改写 —— 已独立确认

| 检查 | 结果 |
|---|---|
| `PROGRESS.md` P0 节 at-P0 vs current | **正文逐字一致**，唯一差异为标题层级 `###` → `####`（V13） |
| P0 归档的 2 个证据文件 | 自 `4b2de9f` 起**未被修改**（V12） |
| `REVIEW-RULE.md` | 自 P0 无提交改动，且与冻结副本逐字节相同（V9） |

→ **P0 的历史记录没有被回填、美化或事后修改。** 这一点符合 `REVIEW-RULE.md` §14 对审查记录真实性的要求，值得正面记录。

### 5.2 当前工作区 ≠ P0 状态 —— Bundle 已正确区分

| 文件 | P0 状态 | 当前状态 | Bundle 是否已标注 |
|---|---|---|---|
| `ANDROID-0.1.1-TASKBOOK.md` | v4.1（`4b2de9f`） | **v4.2**（`3fc08b4`，P0 之后） | ✅ §E-L5，且 Bundle 提供 v4.1 冻结副本 |
| `evidence/android-0.1.1/` | **2 个文件** | **52 个文件** | ✅ §E-L8（归因措辞见 F3） |
| 参考稿 PNG | 3 张（2 张字节相同） | 4 张（互不相同） | ✅ §B4-N5 / §E-L6 |

→ Bundle **没有把当前状态冒充 P0 状态**，这是本 Bundle 最重要的正确性属性，经我独立确认成立。

### 5.3 Bundle 的自我限制声明是否诚实

Bundle 在 §B4 / §E 中主动声明了 7 项（N1–N7）与 8 项（L1–L8）限制。经核对：

- **N1 / L1（198 不可复算）**：诚实，且与我的结论一致。但**保守** —— Bundle 未尝试静态复算，而静态复算恰恰能把不确定性从「完全无法确认」缩小到「差 1」（F1）。
- **N2（4 skipped 名单不可确认）**：**过于保守** —— 实际可佐证（F5）。
- **N3 / L3（无 P0 Reviewer 结论）**：诚实，已独立确认（V24）。
- **N5 / L6（参考稿哈希）**：诚实，已独立确认（F6）。
- **L8（证据目录已非 P0 状态）**：结论正确，归因措辞不精确（F3）。
- **L5（当前 taskbook 为 v4.2）**：诚实，已独立确认（V23）。
- **L2（P0 无独立验收条款）**：诚实，已独立确认（V22）。

→ **Bundle 在真实性上表现良好**：未把推测写成事实，未把「未验证」写成「已验证」，并主动标注了自身局限。**方向性偏差是「偏保守」而非「偏乐观」**，符合 `REVIEW-RULE.md` §10「宁缺勿错」。

### 5.4 结论

**P0 当前记录基本准确地反映了 P0 当时状态。** 未发现历史被改写、成果被夸大、失败被删除的情形。
需要修正的只有 2 处**局部**问题：F1（基线数字 198 待澄清）与 F4（README 对日志证明力的描述过宽）；F3 为 Bundle 措辞层面。

---

## 6. P0 Boundary Check

逐项核对 P0 是否越界。

| # | 边界要求 | 判定 | 依据 |
|---|---|---|---|
| B1 | **未开始正常功能编码** | ✅ **未越界** | `git diff 427db10..4b2de9f -- android/` 仅 `build.gradle.kts`，且差异仅为 2 行注释；`versionCode`/`versionName` 未变（V8）。P0 两个 commit 的全部改动 = 4 个文档/证据文件（V4/V5） |
| B2 | **未破坏 Android 0.1.0 基线** | ✅ **未越界** | 基线 APK SHA-256 复算一致（V2）；基线 commit 下源码/测试/资源零改动（V8）；42 个测试类文件结构完好（V16/V17） |
| B3 | **未修改冻结资产** | ✅ **未越界**（就 P0 自身而言） | P0 两个 commit 未触碰 `assets/builtin_rules.json`、Gold、BLIND、Baseline、跨端 Boundary；`REVIEW-RULE.md` 亦未改（V9）。冻结资产校验属 P5 验收项，不在 P0 范围 |
| B4 | **未发生超范围开发** | ✅ **未越界** | P0 无任何 `android/` 代码产出；任务书 §4 白名单（整版 0.1.1 的允许范围）**在 P0 中一项都未被使用** |
| B5 | **未擅自修改冻结任务书** | ⚠️ **需 Owner 确认**（见下） | v4.1 **确实修改了任务书**（§4 白名单 + §10），但差异仅 2 行、未改范围/验收/不做事项（V7），且 P0 记录称已获决策层 2026-09-17 授权。**授权的独立记录无法核实（G6）** |
| B6 | **未提交非本轮产物** | ✅ **符合自述** | `BLOCKED.md` / `Reviewer.md` 至今仍未提交（V10）；图标设计稿与调研文档仍为 `??` 未跟踪 |

### 关于 B5 的说明（重要）

`REVIEW-RULE.md` §9 规定「Reviewer 不得自行修改冻结材料」，并规定「可以发现冻结材料本身存在问题，但必须报告给领导」。

P0 对任务书的修改（v4 → v4.1）在**形式上**是修改冻结材料，但具备三个减轻因素：
1. 差异**仅 2 行**，且**未改动**范围 / 验收条目 / 不做事项（V7 已验证）；
2. 该修改是为了**消除任务书内部字面冲突**（§7「新增 4 类本机偏好」与 §4 白名单未含 `data/prefs/**`），属澄清而非扩张；
3. P0 记录与 commit message 均明确声明该修改**由决策层授权**。

**但**：该「决策层授权」目前**只有执行者自述**，我无法找到独立的授权记录（G6）。按 `REVIEW-RULE.md` §3 的证据优先级，执行者自述低于 Owner 决定与冻结基线。

**因此本项不由我裁决**，列为需 Owner 确认事项（见 §7-D3）。**我不认定其为越界，也不认定其合规。**

---

## 7. Owner Decisions

以下事项**需要 Owner 判断**，Reviewer 不代为决定。

**D1 · P0 的验收依据如何确定？**
P0 没有专属验收条款（F2/V22）。需要 Owner 选择：
- 方案 A：以「P0 自述的 6 项目标是否各有证据」作为验收依据（本次审查已按此逐项核对，结果见 §2）；
- 方案 B：为 P0 补一条最小验收条款后再验收；
- 方案 C：不单独验收 P0，将其并入整版 0.1.1 验收。

**D2 · 基线用例数 198 如何处理？**
静态证据指向 197，记录为 198，差 1 且无 per-test 报告可查（F1/G1）。需要 Owner 选择：
- 方案 A：接受 198 为历史记录，在 PROGRESS 中登记「该数字无 per-test 报告支撑，静态复算为 197，差异未解释」；
- 方案 B：要求 Executor 在基线 commit 上重跑一次 `testDebugUnitTest` 并归档 per-test XML/HTML 报告，以获得可复算的权威计数；
- 方案 C：接受 198，不做处理（需明确接受该数字不可复算的风险）。

> 注：无论选哪项，**均不影响「基线构建成功、0 failures / 0 errors」**（V19/V20 已独立支持）。

**D3 · v4.1 修改冻结任务书的授权是否可确认？**
P0 将任务书 v4 → v4.1（2 行），自述已获决策层 2026-09-17 授权，但无独立授权记录（G6/B5）。需要 Owner 确认：
- 该授权是否确实存在？
- 若存在，是否需在项目内补一份可追溯的授权记录？
- 若不存在，应如何处置（追认 / 回退 / 记录为风险）？

**D4 · P0 的审查时点如何定性？**
P0 从未被独立复核（F8）。本次是**事后追溯审查**，与项目既有的「阶段内验收」惯例不同。需要 Owner 明确：
- 接受本次追溯审查结论作为 P0 的验收依据；
- 或将 P0 与本轮 UI 2.0 一并纳入更完整的验收范围。

**D5 · 本次发现是否需要写入 `PROGRESS.md` / `Reviewer.md`？**
按 `REVIEW-RULE.md` §13，审查结果应写入 `Reviewer.md`。本次报告落在 `review/p0/P0-REVIEW-REPORT.md`。是否需要 Executor 将相应结论回填至 `PROGRESS.md`，以及 Reviewer 是否需在 `Reviewer.md` 追加 P0 章节，由 Owner 决定。
（本次审查**未**修改 `PROGRESS.md`，亦**未**修改 `Reviewer.md`。）

---

## 8. Review Conclusion

### 8.1 计数

| Severity | 数量 |
|---|---|
| **Blocker** | **0** |
| **Major** | **2**（F1 基线用例数 198/197；F2 P0 无专属验收条款） |
| **Minor** | **2**（F3 Bundle 归因措辞；F4 证据 README 证明力描述过宽） |
| **Observation** | **4**（F5 skipped 名单可佐证；F6 参考稿文件；F7 术语重载；F8 首次独立审查） |

### 8.2 是否存在无法确认的重要事项

**是。** 三项重要事项仍无法确认：

1. **G1 · 基线用例数 198 的确切来源** —— 静态复算为 197，差 1，无 per-test 报告。**无法独立复算。**
2. **G6 · v4.1 修改冻结任务书的「决策层授权」** —— 仅有执行者自述，无独立记录。
3. **G4 · 工具链实测输出** —— 路径存在已验证，但版本号与运行态无归档。

另有 G2 / G3 / G5 / G7 / G8 五项非阻断性缺口（详见 §4）。

### 8.3 是否具备进入 Owner Acceptance 的条件

**具备。**

理由：
- **无 Blocker。**
- P0 的**边界**可独立确认：未开始功能编码、未破坏 0.1.0 基线、未发生超范围开发（§6 B1/B2/B4）。
- P0 的**产物**可独立确认存在且由指定 commit 引入，Bundle 完整性校验通过（V11–V15）。
- **基线完整性**可独立确认：APK SHA-256 逐字一致（V2）、基线源码零改动（V8）。
- **历史真实性**可独立确认：P0 记录未被改写（V13）、当前状态未被冒充为历史状态（§5.2）。
- **最关键的一项结论可独立支持**：基线构建成功且 0 failures / 0 errors（V19 + V20）。

但 Owner 在裁决前**应当知悉**：

- **F1**：P0 的核心数字之一（198）与静态可复算证据（197）存在 1 项未解释差异。这不影响「基线通过」的结论，但影响该数字的可引用性。
- **F2**：P0 没有任何冻结验收条款，因此**不存在客观的「P0 通过」判据**。是否接受只能由 Owner 判断（D1）。

### 8.4 明确的保留

- 本报告**不给出 P0 的 PASS / Conditional Pass / Fail**。
- 本报告**不认定 P0 已通过验收**。
- 本报告**未修改** `PROGRESS.md`、`Reviewer.md` 或任何被审材料。
- 本报告**未审** P1–P5，对后续阶段不做任何判断。

---

## 附：审查方法说明

- 所有 Git 复算均在 HEAD `1a272b6` 上以只读命令执行（`log` / `show` / `diff` / `ls-tree` / `grep`），未做任何写操作。
- 所有 SHA-256 复算使用 `sha256sum` 直接对文件计算，未采信 Bundle 内登记值（登记值仅用于比对）。
- 对 Bundle 的每一条「已确认」声明，均优先回到仓库原始来源核对，而非采信 Bundle 自身的结论。
- 对 Bundle 的每一条「无法确认」声明，均尝试独立再验证；结果见 §5.3 —— 其中 1 项（N2）被证明**实际可确认**，1 项（N1）被**部分收窄**。

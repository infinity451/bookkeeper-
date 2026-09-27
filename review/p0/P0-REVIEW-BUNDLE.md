# Bookkeeper · P0 Retrospective Review Bundle

> **性质**：对**已完成的 P0 阶段**做回溯取证与冻结，供独立 Reviewer（Claude CLI，无 Penpot / 无历史会话上下文）审阅。
> **本次不是重新执行 P0，也不是修复 P0**；只做「历史成果核对 → 证据整理 → Freeze → 停止」。
> 生成时间：2026-09-22 ｜ 仓库：`D:\Learn\bookkeeper` ｜ 冻结时 HEAD：`1a272b608697fbdd225415d63d11da46c794b000`

## 0. 使用须知（必须先读）

**路径约定**：`reference/…` 与 `evidence/…` 指**本 Bundle 内部**；前缀 `repo:` 指**仓库根目录**（`D:\Learn\bookkeeper`）下的路径。

1. **不要把当前状态冒充历史 P0 状态。** 本 Bundle 中所有「P0 当时的文件」均从 **git commit 4b2de9f / 9e25527** 直接抽取，并在文件名或正文中标注来源 commit；当前工作区的同名文件**可能已被后续阶段修改**（已逐项标注）。
2. **不要把 Executor 的自述当结论。** `PROGRESS.md` 的 P0 记录属「Executor 说明」，在本项目 `REVIEW-RULE.md` 的证据优先级中低于「Owner 决定 / 冻结任务书 / 冻结基线 / 实际代码·测试·Git·构建」。
3. **本 Bundle 不含任何修复**，也不对发现的差异给结论；§D 的历史问题全部**保持未解决状态**记录。
4. 证据优先级（`REVIEW-RULE.md` §…，本 Bundle 的整理顺序即按此）：Owner 明确决定 → 冻结任务书 → 冻结基线 / Gold / Boundary → 实际代码 / 测试 / Git / 构建 → PROGRESS → Executor 说明 → Reviewer 推测。

---

## A. P0 Scope

### A0. 先澄清术语：「P0」在本仓库有**两种互不相同**的含义

| 术语 | 出现位置 | 含义 | 是否为「阶段」 |
|---|---|---|---|
| **P0（严重级别）** | `REVIEW-RULE.md` §6（原文：「**P0**：阻断项目、造成严重数据 / 安全 / 核心功能损坏，或者破坏冻结基线等重大问题。**必须阻塞阶段通过。**」） | 评审问题等级 | ❌ 不是阶段 |
| **P0（阶段）** | `PROGRESS.md`：`### Android 0.1.1 · P0 开工前核查与基线确认（2026-09-17 · 已完成 P0，进入 P1）` | Android 0.1.1 阶段计划（P0–P5）的第 0 阶段 | ✅ 是阶段 |

**两份 UI 任务书与 P0 的关系（差异记录，不裁决）**：

- `UI-2.0-TASKBOOK.md`：**全文没有「P0」**，使用 `## 4. 决策门 Gate 0` 与工作项 `M1–M8`。
- `UI-FIX-TASKBOOK.md`：**全文没有「P0」**，使用 `Phase 1 · Preflight` ～ `Phase 7 · 验收`（执行时另用 P3-A/B/C/D/E/F 指代 Phase 3 的子批）。
- `ANDROID-0.1.1-TASKBOOK.md`：**§0–§10 没有名为「P0」的阶段章节**；文件内出现的「P0 / P1」均为**评审严重级别**（如 §10 v4.2 变更记录中的「P1 Reviewer … 无 P0 / P1」）。

> **结论（仅陈述事实）**：用户任务书中假设的「两个 Taskbook 对 P0 的定义存在差异」在本仓库中**不成立**——两份 UI 任务书都不定义 P0。
> 唯一的**阶段级 P0 定义**来自 `PROGRESS.md`（见 A1）；`REVIEW-RULE.md` 的 P0 是**严重级别**。二者同名不同义，属**术语重载**，本 Bundle 不裁决应保留哪一个。

### A1. P0 的正式目标（唯一来源：`PROGRESS.md` P0 节，commit 4b2de9f 原文）

> 本节所有引文均来自 `reference/PROGRESS-p0-section.at-P0.md`（由 `git show 4b2de9f:PROGRESS.md` 抽取，**未改写**）。

P0 = **开工前核查与基线确认**，其自述目标由以下六项构成：

1. **确认执行唯一基线**：`ANDROID-0.1.1-TASKBOOK.md` **v4**（v4.1 仅含开工前决策层确认的白名单修正与澄清记录）；本章程为 Android **0.1.1**（`versionCode` 1 → 2 / `versionName` 0.1.0 → 0.1.1）；**iOS 本轮冻结、Web 不动**，本轮**只做 Android**。
2. **确立基线版本**：基线 = Android 0.1.0（`dist/bookkeeper-0.1.0.apk`，commit `427db10` / 内容基线 `8197656`）。
3. **开工前基线实测**（「本机真实执行，非引自历史记录」）：0.1.0 全量单测 = **42 个测试类 / 198 tests / 0 failures / 0 errors / 4 skipped**；`dist/bookkeeper-0.1.0.apk` **SHA-256 复算**与登记一致。
4. **工具链 / 环境核查**：JDK 17.0.16 在位；`adb` 可用但无设备；雷电模拟器 9 已安装（未启动，1440×2560 / dpi 640 ≈ 360×640dp）→ P5 视觉取证可执行。
5. **可复用性核查**（「零 core 改动」是否成立）：`ReportModels.expenseByCategory` / 12 月 `trend`、`BudgetService.budgetProgress` / `formatG`、`core/model` 的 `PayMethod` 5 值契约枚举均**无需改 `core/**`**。
6. **任务书与仓库现实一致性核查** + **建立证据目录** + **P0–P5 阶段计划**。

### A2. P0 的任务边界（P0 自述 + 任务书 §4 白名单）

**P0 自述边界（原文摘录）**：

- 「**未做（如实）**：**尚未开始 0.1.1 编码**（P0 只做核查、文档与证据目录）；未改 `core/**`、`data/db/**`、`data/prefs/DraftStore.kt`、Web、iOS、冻结材料；未提交前任遗留的 `BLOCKED.md` / `Reviewer.md` 工作区改动，也未提交仓库根目录未跟踪的图标设计稿 / 调研文档（均非本轮产物）。」

**任务书侧边界（`ANDROID-0.1.1-TASKBOOK.md` v4.1 §4「允许改动的目录」原文）**：

> `android/app/src/main/java/com/bookkeeper/app/ui/**`、`android/app/src/main/res/**`、`AndroidManifest.xml`（仅新增 Activity 声明）、`android/app/build.gradle.kts`（仅 2 处版本号）、`android/app/src/test/**`（测试与证据）、`android/app/src/main/java/com/bookkeeper/app/data/prefs/LocalPrefs.kt`（**仅允许新增该文件**；既有 `DraftStore.kt` 零改动、既有偏好行为不变。本条由决策层 2026-09-17 授权，见 §10 v4.1）。

> ⚠️ 注意：该白名单是**整版 0.1.1（P1–P5）**的允许改动范围，**不是 P0 的改动范围**。P0 实际未使用白名单中的任何一项（见 C1）。

### A3. P0 的验收要求

**事实**：`ANDROID-0.1.1-TASKBOOK.md` §5「验收标准」共 **20 条**，全部描述 **0.1.1 整版交付**（导航 / 首页重构 / 我的 8 条目 / 设置 4 组 / 月报图表 / `versionName=0.1.1` / `dist/bookkeeper-0.1.1.apk` / 冻结材料校验等），**没有一条是 P0 阶段专属验收项**。

**因此**：

- 「P0 是否达到验收」在本仓库中**没有可对照的冻结验收条款**（详见 §E-L2）。
- P0 的实际验收依据只能落在「P0 自述的 6 项目标是否各自有证据」（见 §C）。

### A4. P0 的产物（自述）

| # | 产物 | 证据位置 |
|---|---|---|
| 1 | `ANDROID-0.1.1-TASKBOOK.md` v4「原文入库（不删不改），使执行基线可追溯」 | commit `9e25527`（342 行新增） |
| 2 | 任务书 **v4.1**（§4 白名单 + §10 变更记录两处修正） | commit `4b2de9f` |
| 3 | `PROGRESS.md` P0 记录（基线实测 / 复算 / 核查 / 阶段计划） | commit `4b2de9f` |
| 4 | `repo:evidence/android-0.1.1/`：**README（目录约定）+ `baseline-0.1.0-tests.log`（基线日志）** | commit `4b2de9f` |
| 5 | P0–P5 阶段计划 | `PROGRESS.md` P0 节末 |

### A5. P0 当时使用的基线 / 冻结材料

| 项 | 值 | 证据 |
|---|---|---|
| 基线版本 | Android **0.1.0**（`versionCode 1` / `versionName 0.1.0`） | `reference/android-app-build.gradle.kts.at-baseline-427db10.txt`（`git show 427db10:android/app/build.gradle.kts`） |
| 基线 commit | `427db1002222d9dd4e4342192977ee6d3cab9e2f`（2026-09-13 01:43:58） | `evidence/git-p0-commits.md` §1 |
| 内容基线 commit | `8197656b6646df589bed5baaf499adf049577173`（2026-09-13 01:13:51） | 同上 |
| 基线分发物 | `repo:dist/bookkeeper-0.1.0.apk`，2,898,244 bytes | `evidence/p0-recompute-2026-09-22.md` §1 |
| 基线 APK SHA-256 | `53979D98A6C1551919C9EF14546C21997C20F97A7CFAA1E45C80D3391E222E13`（**本次回溯复算一致**） | 同上 |
| 冻结任务书 | `ANDROID-0.1.1-TASKBOOK.md` v4 → v4.1 | `reference/ANDROID-0.1.1-TASKBOOK.v4.1-at-P0.md` |
| 未触碰的冻结资产（任务书 §4 声明） | `assets/builtin_rules.json`、金标 / 冻结材料；iOS 本轮冻结、Web 不动 | 任务书 v4.1 §4 |

---

## B. Historical State

### B1. 时间线（可核对的客观事实）

| 时间 | 事件 | 证据 |
|---|---|---|
| 2026-09-13 01:13 | 内容基线 commit `8197656`（品牌图标接入） | `evidence/git-p0-commits.md` |
| 2026-09-13 01:43 | 基线 commit `427db10`（0.1.0 测试包重建） | 同上 |
| **2026-09-17 23:04** | P0 基线测试日志写入磁盘（mtime） | `evidence/p0-recompute-2026-09-22.md` §2 |
| **2026-09-17 23:35:33** | `repo:evidence/android-0.1.1/README.md` 写入磁盘（mtime） | 同上 |
| **2026-09-17 23:35:56** | commit `9e25527`：任务书 v4 原文入库（342 行新增，仅 1 个文件） | `evidence/git-p0-commits.md` §1/§6 |
| **2026-09-17 23:38:26** | commit `4b2de9f`：**P0 收口**（任务书 v4.1 + PROGRESS 补记 + 新增 evidence 目录） | 同上 |
| 2026-09-18 13:03 | commit `3fc08b4`：任务书 **v4.2**（P1 Reviewer P2-1 追认）——**P0 之后** | `evidence/p0-recompute-2026-09-22.md` §5 |
| 2026-09-19 09:12 | commit `0915bd6`：P5 最终收口（向 `evidence/android-0.1.1/` **新增 50 个文件**） | 同上 §4 |
| 2026-09-19 10:20 | HEAD `1a272b6`：0.1.1 正式冻结登记 | `evidence/git-p0-commits.md` §5 |

### B2. 能确认什么（有直接证据）

| # | 可确认事实 | 证据 |
|---|---|---|
| C1 | P0 在 **commit `4b2de9f`（2026-09-17 23:38:26）** 收口；P0 前一步为 `9e25527` | git log / show |
| C2 | P0 **没有改动任何 Android 源码 / 测试 / 资源**：`git diff --name-only 427db10..4b2de9f -- android/` 仅返回 `android/app/build.gradle.kts`，且其差异**只是一段注释**（versionCode/versionName 未变） | `evidence/git-p0-commits.md` §3/§4 |
| C3 | P0 的 4 项产物确实存在且由 `4b2de9f` 引入：任务书 v4.1、PROGRESS 记录、`repo:evidence/android-0.1.1/README.md`（24 行）、`repo:evidence/android-0.1.1/baseline-0.1.0-tests.log`（68 行） | `evidence/git-p0-commits.md` §1 |
| C4 | 基线 APK `dist/bookkeeper-0.1.0.apk` 的 SHA-256 与 P0 记录 / `dist/apk-sha256.txt` 登记值**一致**（本次回溯独立复算） | `evidence/p0-recompute-2026-09-22.md` §1 |
| C5 | P0 归档的两份文件自 P0 提交以来**未被修改**（`git diff 4b2de9f..HEAD` 为空） | 同上 §3 |
| C6 | **P0 记录本身未被改写**：当前 `PROGRESS.md` 的 P0 节与 commit `4b2de9f` 的 P0 节**正文逐字一致**（仅标题层级 H3→H4） | `evidence/p0-section-vs-current.md` |
| C7 | 基线测试**类文件**数可从 git 独立复算：commit `427db10` 下 `android/app/src/test/**/*Test.kt` = **42 个**，与 P0 记录的「42 个测试类」相符 | `evidence/baseline-test-classes-427db10.md` |
| C8 | P0 归档日志的结尾为 `BUILD SUCCESSFUL in 2m 30s` / `29 actionable tasks: 29 executed`，与 P0 记录的「2 分 30 秒」相符 | `evidence/baseline-0.1.0-tests.log` |
| C9 | `REVIEW-RULE.md` 在 P0 之后**无提交改动** → `reference/REVIEW-RULE.md` 即 P0 当时的规则文件 | `evidence/p0-recompute-2026-09-22.md` §5 |
| C10 | P0 声称「未提交前任遗留的 `BLOCKED.md` / `Reviewer.md`」——**至今仍为未提交的工作区改动**，与自述连续一致 | 同上 §6 |

### B3. P0 与后续 Review 的关系（事实）

- `Reviewer.md` 的 `## Android 0.1.1` 章节（第 3243 行起）**第一条 Review 是 P1（2026-09-18）**，**没有 P0 阶段的 Review 条目**；该章节内的 `#### P0` 是各次 Review 的**问题等级小节**（严重级别），不是阶段。
- P1 Review 的「基线」一行**原文引用 P0 的两个 commit**：

  > 「基线：P1 提交 `aab54f5`（= 本地 HEAD 前一位；`origin/master` 仍为 `3f5e0f9`，本批**未推送**）；任务书 `ANDROID-0.1.1-TASKBOOK.md` v4.1（`9e25527` 入库 / `4b2de9f` 增补 §4 白名单）；PROGRESS 结构修正 `82ac503`」

  → 可确认：**P0 的产物（任务书 v4.1 + §4 白名单）被下游 P1 Review 当作基线使用**。
- P1 Review 同时声明其自身做了「本机强制重跑的 Android 全量单测」（针对 **P1 状态**，不是 P0 状态）。

### B4. 不能确认什么

| # | 无法确认项 | 原因 |
|---|---|---|
| N1 | P0 的 **198 tests / 0 failures / 0 errors / 4 skipped** 原始计数 | 归档只有 Gradle 控制台日志，**没有 per-test XML / HTML 报告**（详见 §E-L1） |
| N2 | 4 个 skipped 用例的**逐项名单**是否与 P0 记录一致 | P0 记录列出了 4 项，但没有归档对应的 `TEST-*.xml`；无法独立复核 |
| N3 | **P0 是否有 Reviewer / Owner 的验收结论** | `Reviewer.md` 的 `## Android 0.1.1` 章节**从 P1 开始**，未检索到针对 P0 阶段的 Review 条目；P0 只有 Executor 自述「已完成 P0，进入 P1」（见 §B4） |
| N4 | 「P0 是否达到验收」 | P0 **没有独立验收条款**（§A3、§E-L2） |
| N5 | P0 当时的**浅色参考稿缺失**这一事实的原始字节证据 | P0 记录称「3 个 PNG 中 2 个字节完全相同」，但**未归档这 3 个 PNG 的哈希清单**；当前工作区的 4 张参考图是 09-17 / 09-18 两批，且 09-18 的两张是 P0 之后才出现的 |
| N6 | P0 当时本机内存条件导致的 Kotlin daemon 崩溃 | 环境性问题，无法复现（P0 记录为「已解决，非项目缺陷」，但**并非项目级修复**，只是换用 `in-process` 参数规避） |
| N7 | 两份 UI 任务书的**历史版本** | `UI-2.0-TASKBOOK.md`、`UI-FIX-TASKBOOK.md` **未被 git 跟踪**（`git status` 显示为 `??`），因此没有版本历史可比对 |

---

## C. Evidence Map（P0 要求 → 证据 → 证据位置）

| # | P0 要求（自述目标） | 对应证据 | 证据位置 | 状态 |
|---|---|---|---|---|
| A1 | 确认执行唯一基线 = 任务书 v4 | commit `9e25527`（342 行新增，单文件）；任务书 v4 原文 | `evidence/git-p0-commits.md` §1；`reference/ANDROID-0.1.1-TASKBOOK.v4-original-commit.md` | ✅ 已确认 |
| A2 | 任务书 v4.1 白名单修正（`LocalPrefs.kt`） | commit `4b2de9f`；v4.1 §4 原文 | `reference/ANDROID-0.1.1-TASKBOOK.v4.1-at-P0.md` §4 / §10 | ✅ 已确认 |
| A3 | 基线版本 = 0.1.0（commit `427db10` / 内容基线 `8197656`） | git log 两条 commit 元数据 | `evidence/git-p0-commits.md` §1 | ✅ 已确认 |
| A4 | `repo:dist/bookkeeper-0.1.0.apk` SHA-256 复算一致 | 本次回溯独立复算 = 登记值 | `evidence/p0-recompute-2026-09-22.md` §1 | ✅ 已确认 |
| A5 | 0.1.0 全量单测 42 类 / 198 / 0 / 0 / 4 | 日志存在且结尾 `BUILD SUCCESSFUL`；**类数可复算 = 42**；**用例数 198 不可独立复算** | `evidence/baseline-0.1.0-tests.log`；`evidence/baseline-test-classes-427db10.md` | ⚠️ 部分确认 |
| A6 | 4 个 skipped 逐项核对 | P0 记录列出 4 项；**无 per-test 报告可对照** | `reference/PROGRESS-p0-section.at-P0.md` | ❌ 无法确认 |
| A7 | 工具链核查（JDK 17 / adb / 模拟器） | 仅 P0 自述（无独立日志归档） | 同上 | ❌ 无法确认 |
| A8 | 可复用性核查（`ReportModels` / `BudgetService` / `PayMethod`） | P0 当时版本的源代码已抽取归档，**可由 Reviewer 自行核对** | `reference/code-at-baseline/427db10.LedgerModels.kt.txt`、`reference/code-at-baseline/427db10.BudgetService.kt.txt`、`reference/code-at-baseline/427db10.CategorySeed.kt.txt` | ⚠️ 可核对（结论需 Reviewer 自判） |
| A9 | 任务书与仓库现实无实质冲突；5 处澄清项经决策层裁决 | 5 项决策逐条写入任务书 §10 v4.1 | `reference/ANDROID-0.1.1-TASKBOOK.v4.1-at-P0.md` §10 | ✅ 已确认（裁决内容可读） |
| A10 | 参考稿核查（3 PNG / 2 个字节相同 / 浅色 8 屏缺失） | 仅 P0 自述；**未归档哈希清单** | `reference/PROGRESS-p0-section.at-P0.md` | ❌ 无法确认 |
| A11 | 建立 `repo:evidence/android-0.1.1/`（目录约定 + 基线日志） | `4b2de9f` 新增 2 个文件（24 行 + 68 行） | `evidence/git-p0-commits.md` §1/§6 | ✅ 已确认 |
| A12 | P0 «只做核查 / 文档 / 证据目录，未开始编码» | `git diff 427db10..4b2de9f -- android/` 仅 build.gradle.kts 注释 | `evidence/git-p0-commits.md` §3/§4 | ✅ 已确认 |
| A13 | P0–P5 阶段计划 | P0 节末原文 | `reference/PROGRESS-p0-section.at-P0.md` | ✅ 已确认 |
| A14 | P0 是否通过验收 | **无 P0 专属验收条款、无 Reviewer 结论** | 见 §A3 / §E-L2 / §B3-N3 | ❌ 无法确认 |

---

## D. Known Issues（P0 历史上已发现、**未在 P0 解决**的问题）

> 以下问题**全部保持原状**。本 Bundle 不修复、不改写为「已解决」，也不删除。

| # | 问题（P0 当时已发现） | P0 当时的处置 | 当前状态 |
|---|---|---|---|
| D1 | **浅色 8 屏参考稿缺失**：P0 核查发现工作区 3 个 PNG 中 2 个字节完全相同，实际只有「深色 8 屏合图」+「我的 浅色 2 屏」 | 按决策①「以任务书 §3 设计语言推导」处理；登记为事实 | **未解决**（属参考材料缺失；后续 2026-09-18 工作区才出现浅色稿 `16_16_40`，但 P0 当时不在） |
| D2 | **环境风险（非项目缺陷）**：本机空闲内存约 2.8GB → 首次默认参数跑测试时 Kotlin 守护进程崩溃（`DaemonCrashedException`） | 改用 `-Pkotlin.compiler.execution.strategy=in-process` 规避；登记「已解决，非项目缺陷」 | **未根本解决**（仍依赖该参数；属本机环境问题） |
| D3 | **无可用设备**：`adb` 可用但当前无设备（P0 自述） | 记录「雷电模拟器 9 已安装、未启动」→ 认为 P5 视觉取证可执行 | **未解决**（属工具链前提；P5 依赖模拟器） |
| D4 | **任务书 §8 待确认事项仍有 6 条开放**：Q8 版本更新显示 / Q9 调整余额弹窗形态 / Q10 我的余额大卡 / Q11 个人信息页「个人偏好」/ Q12 底部说明卡箭头 / Q13 帮助与反馈对外渠道 | 全部带**安全默认**，「未答复即按默认执行，不阻塞开工」 | **未在 P0 解决**（是否有后续答复不在 P0 范围内） |
| D5 | **任务书内部字面冲突**：§7「新增 4 类本机偏好」与 §4 白名单未含 `data/prefs/**` | 由决策层 2026-09-17 授权，写入 **v4.1 §4 + §10** 澄清 | **已在 P0 内以白名单修正方式处置**（记录为事实，不代表其他冲突也已处置） |
| D6 | **iOS 侧阻塞（P0 范围外，但当时存在）**：`BLOCKED.md` 记载本机无 macOS / Xcode | P0 明确「iOS 本轮冻结、Web 不动」 | **未解决**（且 `BLOCKED.md` 至今未提交） |
| D7 | **任务书 §9「与参考稿的已知差异（如实记录，不照抄）」**：任务书已列出与参考稿的差异清单 | 以任务书原文为准（P0 未改动） | **未解决**（属整版 0.1.1 范围的已知差异，非 P0 修复项） |

---

## E. Evidence Limitations（历史证据缺失导致无法确认的内容）

| # | 限制 | 影响 | 本 Bundle 的处理 |
|---|---|---|---|
| **L1** | **P0 基线测试的原始报告未归档**：`repo:evidence/android-0.1.1/baseline-0.1.0-tests.log` 只有 Gradle 控制台输出（无 per-test XML / HTML / `--info` 明细），日志中**不包含**「42 / 198 / 0 / 0 / 4」计数行 | 「198 tests / 4 skipped」**无法独立复算**；只能确认「该次构建成功」+「42 个测试类文件存在」 | 已在 §C-A5/A6 标为「部分确认 / 无法确认」；**未试图补全数字** |
| **L2** | **P0 没有独立验收条款**：任务书 §5 的 20 条验收全部针对 0.1.1 整版（P1–P5 交付物） | 无法回答「P0 是否达到验收」 | 记录为「无法确认」；不做推断 |
| **L3** | **未检索到 P0 的 Reviewer 结论**：`Reviewer.md` 的 Android 0.1.1 章节从 P1 开始（P0 的产物仅作为 P1 Review 的基线被引用，见 §B4） | 无法确认 P0 是否被独立复核过 | 记录为「无法确认」（按用户要求，本 Bundle 不进入 Reviewer 审查） |
| **L4** | **两份 UI 任务书未被 git 跟踪** | 无版本历史、无作者/时间戳证据 | 仅在 §A0 记录其内容事实，不做历史判断 |
| **L5** | **当前工作区的任务书已不是 P0 版本**：`ANDROID-0.1.1-TASKBOOK.md` 现为 **v4.2**（commit `3fc08b4`，2026-09-18，P0 之后） | 直接读当前文件会得到**非 P0** 的内容 | 本 Bundle 的 `reference/` 使用 `git show 4b2de9f:` 抽取的 **v4.1**（P0 版本），并同时保留 v4 入库原文 |
| **L6** | **P0 的参考稿哈希清单未归档** | 「2 个 PNG 字节相同」无法复核 | 记录为「无法确认」（§B3-N5） |
| **L7** | **环境条件不可复现**（内存/模拟器状态） | 环境类结论无法复验 | 记录为限制（§D2/D3） |
| **L8** | **P0 归档的 `repo:evidence/android-0.1.1/` 目录当前已不是 P0 状态**：P5（`0915bd6`）向其中新增了 **50 个文件**（截图 / 日志 / badging 等） | 直接把当前目录当作「P0 产物」会失真 | 本 Bundle 明确区分：**P0 产物 = 2 个文件**（已在 §C-A11 与 `evidence/p0-recompute-2026-09-22.md` §4 记录） |

---

## F. Bundle 目录结构

```text
review/p0/
├── P0-REVIEW-BUNDLE.md          ← 本文件（Reviewer 入口）
├── P0-MANIFEST.json             ← 文件清单（路径 / 类型 / 来源 / 大小 / SHA-256）
├── P0-FREEZE.md                 ← 本次冻结记录（时间 / HEAD / 校验 / SHA-256）
├── reference/                   ← Reviewer 需要直接读取的基线材料
│   ├── ANDROID-0.1.1-TASKBOOK.v4.1-at-P0.md            ← P0 时的执行基线（git 4b2de9f）
│   ├── ANDROID-0.1.1-TASKBOOK.v4-original-commit.md    ← 入库原文（git 9e25527）
│   ├── REVIEW-RULE.md                                   ← 项目评审规则（P0 后无改动）
│   ├── PROGRESS.at-P0.full.md                           ← P0 当时的 PROGRESS 全文
│   ├── PROGRESS-p0-section.at-P0.md                     ← P0 节原文
│   ├── PROGRESS-p0-section.current.md                   ← 当前 P0 节（用于比对）
│   ├── android-app-build.gradle.kts.at-baseline-427db10.txt
│   ├── android-app-build.gradle.kts.at-P0-4b2de9f.txt
│   └── code-at-baseline/                                ← P0 当时版本的关键代码（供 Reviewer 自判可复用性）
│       ├── 427db10.LedgerModels.kt.txt
│       ├── 427db10.BudgetService.kt.txt
│       └── 427db10.CategorySeed.kt.txt
└── evidence/                    ← P0 阶段成果与可复算证据
    ├── git-p0-commits.md                    ← commit 元数据 / 统计 / diff / HEAD / tags
    ├── git-progress-at-P0.md                ← PROGRESS 全文（git 4b2de9f）
    ├── p0-section-vs-current.md             ← P0 记录是否被改写（逐字比对）
    ├── evidence-README.at-P0.md             ← P0 归档 README 原文（git 4b2de9f）
    ├── baseline-0.1.0-tests.log             ← P0 归档基线测试日志（字节复制）
    ├── baseline-test-classes-427db10.md     ← 基线测试类清单与计数（独立复算 = 42）
    └── p0-recompute-2026-09-22.md           ← 本次回溯的复算与状态核查
```

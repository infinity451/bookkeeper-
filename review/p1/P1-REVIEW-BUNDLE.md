# Bookkeeper · P1 Retrospective Review Bundle

> **性质**：对**已完成的 P1 阶段**做回溯取证与冻结，供独立 Reviewer 使用。
> **本任务只做：确定 P1 范围 → 整理历史证据 → 校验 → Freeze**；不修复 P1 问题、不进入 P2。
> 生成时间：2026-09-22 ｜ 仓库：`D:\Learn\bookkeeper` ｜ 冻结时 HEAD：`1a272b608697fbdd225415d63d11da46c794b000`

**路径约定**：`reference/…` 与 `evidence/…` 指**本 Bundle 内部**；前缀 `repo:` 指**仓库根目录**下的路径。

---

## 0. 使用须知

1. **不得用当前状态冒充 P1 状态**：本 Bundle 中所有「P1 当时」的文件均从 **git commit `aab54f5`**（P1 实现）/ **`4b2de9f`**（P1 启动时的任务书 v4.1）/ **`3fc08b4`**（P1 收口）抽取；当前工作区的同名文件**已被后续阶段修改**（已逐项标注，例如 `ProfileActivity.kt` 在 P4 `3b9fab5` 被重写）。
2. **P1 与 P0 的关键差别**：**P1 有第三方 Reviewer 记录**（`Reviewer.md` 2026-09-18 条目，结论 Conditional Pass，并**独立重跑全量单测**）；P0 没有。
3. 本 Bundle **不含任何修复**；§D 的问题按 P1 当时的状态保留（含已由决策层裁决关闭的 P2-1，其"处置"与"关闭"分别记录）。
4. 证据优先级（`REVIEW-RULE.md`）：Owner 决定 → 冻结任务书 → 冻结基线/Gold/Boundary → 实际代码/测试/Git/构建 → PROGRESS → Executor 说明 → Reviewer 推测。

---

## A. P1 Scope

### A1. P1 的正式目标

**来源**：`repo:PROGRESS.md` 的 P1 节（收口 commit `3fc08b4`，与当前工作区**正文逐字一致**，见 `evidence/p1-section-vs-current.md`）+
**决策层 2026-09-18 指令**（P1 节首段原文）：

> 「**范围**（决策层 2026-09-18 指令：P1 先做本机偏好、我的及其二级页面、底部导航、版本号与对应单测；
> **不提前做 P3/P4 的大规模 UI 视觉重构**）」

P1 = **本机偏好 + 「我的」及二级页面 + 底部导航 + 版本号**，交付 9 个部分：

| # | P1 交付项 | 依据 |
|---|---|---|
| 1 | **本机偏好层**（新增 `data/prefs/LocalPrefs.kt`）：外观 / 首页模块显隐 / 本地昵称 / 默认支付方式 4 类，仅本机 SharedPreferences，不进账本、不进导出、不上传、不参与业务计算；`DraftStore.kt` 零改动 | 决策 6 / 7 / 22 / 23；任务书 v4.1 §4 白名单 |
| 2 | **底部导航**：第 5 项 `home_nav_import`「导入账单」→ `home_nav_profile`「我的」（新图标 `ic_nav_profile`）；其余 4 项与中心「记」不变 | 决策 3 / 4 |
| 3 | **「我的」`ProfileActivity`**：默认头像（不可自定义）+ 本地昵称 + 本机账本行 + 余额卡（当前余额/本月已花/剩余/调整余额）+ **8 个条目** + 底部静态说明卡 | 决策 5 / 22、§8-Q10 / Q12 |
| 4 | **账号 / 个人信息 `ProfileAccountActivity`**：默认头像（只读）+ 昵称可改（即时生效/持久化/空回落）+ 本机账本信息 + 只存本机说明；**无登录/注册/账号字样**；§8-Q11「个人偏好」不实现 | 决策 22、§8-Q11 |
| 5 | **设置 `SettingsActivity`（4 组齐备）**：外观三选一（即时生效 + 持久化）/ 记账设置「默认支付方式」/ AI 设置（接入模式只读 + **API Key 唯一落点**）/ 首页显示内容入口 | 决策 6 / 23 / 25 |
| 6 | **首页显示内容 `HomeModulesActivity`**：4 模块独立开关、默认全开、持久化、允许全关（统一空态）；**只做显隐**（首页按开关渲染属 P3） | 决策 7 / 20 |
| 7 | **导入 / 导出 `ImportExportActivity`**：导入唯一入口 + 导出 + 恢复（合并），导出/恢复代码自 `SecurityActivity` **原样迁入**（逻辑零改动） | 决策 4 / 24 |
| 8 | **隐私与安全 `SecurityActivity` 收敛**：删除导出/恢复入口与 API Key 全部控件，仅保留隐私边界、生物识别锁（6.7 零改动）、门禁计数（只读）、AI 模式只读；以文案指引新落点 | 决策 24 / 25 |
| 9 | **权限管理 / 帮助与反馈 / 版本更新 / 关于 `InfoPageActivity`**：四页共用布局、正文各自独立；版本页只显示 versionName/versionCode/构建变体（**不显示"已是最新"**） | §8-Q8 / Q13、决策 22 |
| 10 | **版本号**：`versionCode 1→2`、`versionName 0.1.0→0.1.1`（仅 2 处）；Manifest **仅新增 6 个 Activity 声明** | §5-18 |

### A2. P1 的边界（明确不做）

P1 记录「**未做（如实）**」原文：

> 「未改 `core/**`（记账 / AI / 预算 / 月报 / 流水 / 导入 / 导出恢复 / 锁）、`data/db/**`、`DraftStore.kt`、冻结资产、Web、iOS；未做自动记账 / 通知监听 / 支付捕获 / 待确认账单 / 登录注册 / 流水搜索；未新增任何依赖（只用到既有 AppCompat / AndroidX）；**未动 P2 范围（流水页与 AI 页入口收敛）**。」

并且 P1 记录明示：「本轮 **P1 只做功能与信息层级**，未做视觉重构……按计划留到 **P3（首页）/ P4（其余页面）**」。

### A3. P1 的验收要求

| 层级 | 内容 | 证据 |
|---|---|---|
| 任务书侧 | `ANDROID-0.1.1-TASKBOOK.md` §5「验收标准」共 20 条（**整版 0.1.1 验收**，P1 只覆盖其中与本次交付相关的部分，如第 5/6/7/8/9/10/18/20 条与第 1 条导航） | `reference/ANDROID-0.1.1-TASKBOOK.v4.1-at-P1-start.md` §5 |
| 阶段侧 | **有第三方 Reviewer 逐条核对**：审查范围 = P1 全量 diff（40 文件）+ 任务书 §2/§4/§5/§8 + 阶段计划，并**本机强制重跑全量单测** | `evidence/reviewer-p1-excerpt.md` |
| 结论 | Reviewer：**Conditional Pass**（无 P0/P1；1 条 P2 属白名单/范围手续问题；5 条 P3）→ 决策层 **追认**（任务书 v4.2）→ **P2-1 关闭 ⇒ P1 正式关闭** | 同上 + `repo:PROGRESS.md` P1 节「P2-1 处置」 |

> 说明：P1 同样**没有"阶段专属验收条款"**（任务书 §5 为整版验收）；但与 P0 不同，P1 有**独立的第三方阶段结论**。

### A4. P1 的实际产物

| 产物 | 内容 | 证据 |
|---|---|---|
| 代码 | `aab54f5`：**40 个文件、+3200 / −461**；含 10 个新页面/工具类（`LocalPrefs`、`AppearanceSupport`、`ProfileActivity`、`ProfileAccountActivity`、`SettingsActivity`、`HomeModulesActivity`、`ImportExportActivity`、`InfoPageActivity`、`SettingRows`）+ 8 个布局 + 2 个 drawable + `ids.xml`/`strings.xml`/`themes.xml` | `evidence/git-p1-commits.md` §1/§3 |
| 测试 | 新增 6 个测试类（`LocalPrefsTest`、`ProfileUiTest`、`ProfileAccountUiTest`、`SettingsUiTest`、`HomeModulesUiTest`、`ImportExportUiTest`）+ 4 个既有测试类更新（`SecurityUiTest`、`HomeV1Test`、`DarkModeTest`、`NoLedgerLeakTest`） | 同上 |
| 测试日志 | `repo:evidence/android-0.1.1/tests-0.1.1-p1.log`（68 行，`aab54f5` 引入，**此后未修改**，本次字节复制归档） | `evidence/tests-0.1.1-p1.log` |
| 文档 | 任务书 **v4.2**（追认 `BookkeeperApp.kt` 2 行 + §10 记录）；`PROGRESS.md` P1 记录（含 Reviewer 结论与 P2-1 处置） | `reference/ANDROID-0.1.1-TASKBOOK.v4.2-at-P1-closeout.md`、`reference/PROGRESS-p1-section.at-closeout.md` |
| PROGRESS 结构修正 | `82ac503`（把 P0/P1 从 iOS 区块移入 Android 区块）、`cf0220c`（四主线结构） | `evidence/git-p1-commits.md` §1 |

### A5. P1 对应的基线

| 项 | 值 | 证据 |
|---|---|---|
| 版本基线 | Android **0.1.0**（`versionCode 1` / `versionName 0.1.0`） | `reference/android-app-build.gradle.kts.at-P1-aab54f5.txt`（含 0.1.1 注释与 2 处改动） |
| 前序阶段 | **P0 收口 `4b2de9f`**（P1 起点） | `evidence/git-p1-commits.md` §1 |
| 执行任务书 | `ANDROID-0.1.1-TASKBOOK.md` **v4.1**（`9e25527` 入库 / `4b2de9f` 增补 §4 白名单） | `reference/ANDROID-0.1.1-TASKBOOK.v4.1-at-P1-start.md`；Reviewer 基线行同此 |
| 收口任务书 | **v4.2**（`3fc08b4`） | `reference/ANDROID-0.1.1-TASKBOOK.v4.2-at-P1-closeout.md` |
| P1 提交 | `aab54f5`（2026-09-18 10:28:47 +0800） | `evidence/git-p1-commits.md` |

---

## B. Historical State

### B1. 时间线（客观事实）

| 时间（+0800） | 事件 | 证据 |
|---|---|---|
| 2026-09-17 23:38 | P0 收口 `4b2de9f`（P1 起点） | `evidence/git-p1-commits.md` |
| **2026-09-18 10:15:45** | `repo:evidence/android-0.1.1/tests-0.1.1-p1.log` 写入磁盘（mtime） | `evidence/p1-recompute-2026-09-22.md` §2 |
| **2026-09-18 10:28:47** | commit `aab54f5`：P1 实现（40 文件，+3200/−461） | `evidence/git-p1-commits.md` §1 |
| 2026-09-18 10:48:18 | commit `82ac503`：PROGRESS 结构修正（P0/P1 移入 Android 区块） | 同上 |
| 2026-09-18（当日） | **Reviewer 出具 P1 评审：Conditional Pass**（无 P0/P1；1×P2-1；5×P3），并**独立重跑全量单测**（`BUILD SUCCESSFUL in 30m 35s`，由 XML 统计 48/221/0/0/4） | `evidence/reviewer-p1-excerpt.md` |
| 2026-09-18 12:56:10 | commit `cf0220c`：PROGRESS 结构整理（四条主线） | `evidence/git-p1-commits.md` |
| **2026-09-18 13:03:10** | commit `3fc08b4`：**P1 文档收口** —— 任务书 v4.2 追认 2 行 + PROGRESS 记录 Reviewer 结论 ⇒ **P1 正式关闭** | 同上 |
| 2026-09-18 23:54 | commit `3b9fab5`（**P4**）重写 `ProfileActivity.kt` —— **P1 之后的变更** | `evidence/p1-recompute-2026-09-22.md` §7 |

### B2. 能确认什么（有直接证据）

| # | 可确认事实 | 证据 |
|---|---|---|
| C1 | P1 实现提交 = `aab54f5`（2026-09-18 10:28:47），40 文件 / +3200 / −461 | `evidence/git-p1-commits.md` §1/§3 |
| C2 | **版本号**：`versionCode = 2`、`versionName = "0.1.1"`（P1 提交内实测） | `evidence/p1-recompute-2026-09-22.md` §1 |
| C3 | **Manifest Activity 数 11 → 17（+6）**，其中 `exported="false"` 16 个 —— 与 P1 记录「仅新增 6 个 Activity 声明、全部 exported=false」相符 | 同上 |
| C4 | **测试类文件数 42 → 48（+6）**（git 独立复算），与 P1 记录「48 个测试类」相符 | 同上；`evidence/p1-test-classes-at-aab54f5.md` |
| C5 | P1 **未触碰** `core/**`、`data/db/**`、`DraftStore.kt`、Web(`app/`,`tests/`)、iOS(`ios/`)（`git show --name-only` 为空） | `evidence/p1-recompute-2026-09-22.md` §4 |
| C6 | P1 归档测试日志 `repo:evidence/android-0.1.1/tests-0.1.1-p1.log` 由 `aab54f5` 引入、此后**无修改提交**，工作区 blob 与 P1 blob **相同** | 同上 §2 |
| C7 | **P1 记录未被改写**：收口 commit `3fc08b4` 的 P1 节与当前工作区 P1 节**正文逐字一致** | `evidence/p1-section-vs-current.md` |
| C8 | **第三方 Reviewer 结论存在**：Conditional Pass（无 P0/P1；1×P2-1；5×P3），且 Reviewer **独立重跑**全量单测并由 XML 统计 48/221/0/0/4 | `evidence/reviewer-p1-excerpt.md` |
| C9 | **P2-1 处置闭环**：决策层追认 2 行 → 任务书 v4.2 把 `BookkeeperApp.kt` 补入 §4 白名单并限定「仅 2 行」→ **P1 正式关闭**（未回退代码） | `reference/ANDROID-0.1.1-TASKBOOK.v4.2-at-P1-closeout.md` §4/§10；`repo:PROGRESS.md` P1 节「P2-1 处置」 |
| C10 | `LocalPrefs.kt` 与 `android/app/build.gradle.kts` 在 P1 之后**无提交改动**（`ProfileActivity.kt` 则在 P4 被重写） | `evidence/p1-recompute-2026-09-22.md` §7 |
| C11 | **P0 Bundle 未发生变化**：19 个文件逐文件 SHA-256 与 `P0-MANIFEST.json` **全部一致**（0 missing / 0 changed） | 同上 §6 |

### B3. Reviewer 的独立验证（第三方记录要点）

Reviewer 在 P1 条目中记录（原文见 `evidence/reviewer-p1-excerpt.md`）：

> **快照说明（重要）**：`repo:Reviewer.md` 当前正被**外部 Reviewer 进程持续写入**（本任务期间其修改时间为 2026-09-22 18:57:14，为**其它阶段的评审内容**）。因此本 Bundle 冻结的是该文件 P1 条目的**时间点快照**：
> - 首次抽取：行 **3245–3361**；复抽取（外部写入后）：行 **3373–3489**；
> - **两次抽取的正文逐字一致**（已程序化比对），外部写入只是整体下移，**未改写 P1 条目**；
> - 详情见 `evidence/reviewer-p1-excerpt.md` 的头部说明。

- 逐项核对 ①–⑩：本机偏好 4 类与真本机隔离、默认支付方式作用面（仅新建）、昵称合规与「不出导出」、我的 8 条目真实可达、导入/导出迁移后行为等价与**测试迁移而非放宽**、API Key 落点、底部导航、**未提前做 P2/P3/P4**（`AiEntryActivity`/`LedgerListActivity`/`ReportActivity` 零改动，diff 中无图表代码）、范围 vs 白名单、**全量测试独立复跑**。
- 方法说明：**先清空旧结果目录**再以 `--rerun-tasks --no-build-cache --no-daemon --max-workers=1` 强制重跑，`BUILD SUCCESSFUL in 30m 35s`、退出码 0，并「**由测试 XML 独立统计**（非采信日志文字）」得 48/221/0/0/4。
- 如实标注：首次复跑因 `JAVA_HOME` 指向不存在路径而失败，改用 `C:\Program Files\Java\jdk-17`(17.0.16) 后成功；**未做真机/模拟器 UI 走查**。

### B4. 不能确认什么

| # | 无法确认项 | 原因 |
|---|---|---|
| N1 | P1 的 **221 tests / 0 failures / 0 errors / 4 skipped** 的**原始 XML** | 归档只有 Gradle 控制台日志（无计数行），per-test XML 未入库（详见 §E-L1）；第三方 Reviewer 的 XML 统计是**记录**，不是原始文件 |
| N2 | 4 个 skipped 用例的逐项名单（P1 状态） | 同 N1 |
| N3 | P1 阶段**视觉/真机表现** | P1 明确未做视觉取证（Reviewer 亦注明「未做真机/模拟器 UI 走查」），截图/导出物属 P5 |
| N4 | 冻结资产校验（`ios/tools/verify_frozen_assets.py`）在 P1 是否运行并全绿 | P1 记录与归档中**没有**对应的 P1 运行日志（该脚本存在，但无 P1 执行证据）——见 §E-L4 |
| N5 | P1 在远端仓库的存在性 | Reviewer 记录 P1 时 `origin/master` 仍为 `3f5e0f9`（**未推送**）；本 Bundle 只能证明本地提交存在 |
| N6 | 「P1 当时本机环境」的可复现性 | 环境类问题（内存、`JAVA_HOME`、需 `in-process` 参数）不可复现 |

---

## C. Evidence Map（P1 要求 → 证据 → 文件位置）

| # | P1 要求（来自 A1） | 证据 | 文件位置 | 状态 |
|---|---|---|---|---|
| R1 | 本机偏好 4 类、只存本机 | P1 当时 `LocalPrefs.kt`（字节级可读）+ Reviewer 独立机读核对记录 | `reference/code-at-P1/aab54f5.LocalPrefs.kt.txt`；`evidence/reviewer-p1-excerpt.md` ① | ✅ 已确认（Reviewer 已核对；本 Bundle 提供原始代码） |
| R2 | 默认支付方式只影响手动记账**新建** | P1 当时 `ManualEntryActivity.kt` + Reviewer ② | `reference/code-at-P1/aab54f5.ManualEntryActivity.kt.txt`；同上 | ✅ 已确认 |
| R3 | 本地昵称可改 / 空回落 / 不进导出 / 无账号语义 | P1 当时 `ProfileAccountActivity.kt` + Reviewer ③（含专项用例 `nicknameNeverEntersExportFile`） | `reference/code-at-P1/aab54f5.ProfileAccountActivity.kt.txt`；同上 | ✅ 已确认 |
| R4 | 「我的」8 条目 + 余额卡 + 底部静态卡 | P1 当时 `ProfileActivity.kt` / `SettingRows.kt` / `activity_profile.xml` + Reviewer ④ | `reference/code-at-P1/aab54f5.ProfileActivity.kt.txt`、`…SettingRows.kt.txt`；`reference/layouts-at-P1/aab54f5.activity_profile.xml.txt` | ✅ 已确认 |
| R5 | 导入唯一入口 + 导出/恢复行为等价 + 测试迁移 | P1 当时 `ImportExportActivity.kt` / `activity_import_export.xml` + Reviewer ⑤ | `reference/code-at-P1/aab54f5.ImportExportActivity.kt.txt`；`reference/layouts-at-P1/aab54f5.activity_import_export.xml.txt` | ✅ 已确认 |
| R6 | API Key 唯一落点「设置 → AI 设置」；隐私与安全收敛 | P1 当时 `SettingsActivity.kt` / `SecurityActivity.kt` / `activity_security.xml` + Reviewer ⑥（`SecurityActivity` 由 242 行收敛到 +7/−235） | `reference/code-at-P1/…`；`reference/layouts-at-P1/aab54f5.activity_security.xml.txt`；`evidence/git-p1-commits.md` §3 | ✅ 已确认 |
| R7 | 底部导航第 5 项改为「我的」 | P1 当时 `HomeActivity.kt` / `activity_home.xml` + Reviewer ⑦（`HomeV1Test` 新增「不得再出现『导入账单』」断言） | `reference/code-at-P1/aab54f5.HomeActivity.kt.txt`；`reference/layouts-at-P1/aab54f5.activity_home.xml.txt` | ✅ 已确认 |
| R8 | 版本号 0.1.1 / versionCode 2；Manifest 仅 +6 Activity | `build.gradle.kts` @P1（实测 versionCode 2 / versionName 0.1.1）+ Manifest @P1（`<activity>` 11→17、`exported="false"` 16） | `reference/android-app-build.gradle.kts.at-P1-aab54f5.txt`；`reference/android-AndroidManifest.at-P1-aab54f5.txt`；`evidence/p1-recompute-2026-09-22.md` §1 | ✅ 已确认 |
| R9 | 未提前做 P2/P3/P4 | Reviewer ⑧（AI 页 / 流水页 / 月报页零改动；diff 无图表代码）+ 本 Bundle 的 diff 抽取 | `evidence/reviewer-p1-excerpt.md`；`evidence/git-p1-commits.md` §3/§4 | ✅ 已确认 |
| R10 | 测试不下降（42/198 → 48/221） | 归档日志（`BUILD SUCCESSFUL in 3m 34s`）+ **测试类文件数独立复算 42→48** + Reviewer 的 XML 统计 221 | `evidence/tests-0.1.1-p1.log`；`evidence/p1-test-classes-at-aab54f5.md`；`evidence/reviewer-p1-excerpt.md` | ⚠️ 部分确认（类数与构建成功可复算；用例数依赖 Reviewer 记录） |
| R11 | 未触碰 `core/**`、`data/db/**`、冻结资产、Web、iOS；无新增依赖 | `git show --name-only aab54f5 -- <禁改路径>` 为空 + Reviewer ⑨ | `evidence/p1-recompute-2026-09-22.md` §4；`evidence/reviewer-p1-excerpt.md` | ✅ 已确认（冻结资产脚本"运行与否"见 §E-L4） |
| R12 | P2-1 处置与 P1 关闭 | Reviewer「需要领导决定」+ 决策层追认 + 任务书 v4.2 §4/§10 | `evidence/reviewer-p1-excerpt.md`；`reference/ANDROID-0.1.1-TASKBOOK.v4.2-at-P1-closeout.md` | ✅ 已确认 |

---

## D. Known Issues（P1 当时已知、**本 Bundle 未修复**）

> 以下全部按 P1 当时状态保留。**P2-1 的"处置/关闭"是历史事实**（决策层追认），不代表本 Bundle 做了任何修复。

| # | 问题 | P1 当时的处置/状态 | 当前状态 |
|---|---|---|---|
| D1 | **P2-1：改动越出任务书 v4.1 白名单 1 处**（`BookkeeperApp.kt` 新增 `AppearanceSupport.apply(this)` 2 行，任务书 §4 未含该文件；且"越界前先停下报告"未按例外上报） | Reviewer 判 P2（无 P0/P1），影响=手续/白名单口径问题；**最小修复二选一**（追认补白名单 / 回退 2 行） | **已由决策层裁决**（2026-09-18）：**追认该 2 行、不回退**，以任务书 v4.2 补登记并限定"仅 2 行" ⇒ **P2-1 关闭，P1 正式关闭**（历史事实） |
| D2 | **P3-1**：四张信息页共用 `activity_info_page.xml`（页头 + 内容容器，正文各自实现） | 记录；如需逐页独立布局可在 P4 拆分 | **未处理**（按 Reviewer「不建议本批处理」） |
| D3 | **P3-2**：帮助与反馈的「反馈渠道」为占位常量（本轮不接后端） | 记录（执行者已自述） | **未处理** |
| D4 | **P3-3：导入入口收敛只完成一半** ——「我的 → 导入/导出」已是唯一入口，但流水页既有「导入」入口与 AI 页的 导入/月报/预算/数据/查账 跳转仍在 | 记录；属 **P2** 范围（流水页右上角「查账」同属 P2） | **未处理**（P2 范围，本 Bundle 不进入 P2） |
| D5 | **P3-4**：「我的」余额卡的「本月已花 / 剩余」取 `BudgetService`（未设总预算显示「—/未设置」，不做推算）；首页 P3 的「本月支出」独立模块需异期与本卡**口径复核** | 记录（执行者已自述） | **未处理**（留待 P3） |
| D6 | **P3-5**：本批**未推送**（`origin/master` 仍为 `3f5e0f9`） | Reviewer 记录（非缺陷） | **状态未知**（本 Bundle 未查询远端；无法确认后续是否推送） |
| D7 | **P1 未做视觉重构 / 未做真机走查**：行组件为「标题+副标题+右侧值+箭头」，图标/卡片/字阶/图表留到 P3/P4；Reviewer 亦注明「未做真机/模拟器 UI 走查」 | 执行者与 Reviewer 均如实标注 | **未处理**（按计划属 P3/P4/P5） |
| D8 | **环境类**：本机内存偏低需固定 `-Pkotlin.compiler.execution.strategy=in-process` 与 `-Dorg.gradle.jvmargs=…`；Reviewer 首次复跑因 `JAVA_HOME` 指向不存在路径失败 | 规避后成功（非项目缺陷） | **未根本解决**（环境问题） |

---

## E. Evidence Limitations（历史证据缺口）

| # | 限制 | 影响 | 本 Bundle 的处理 |
|---|---|---|---|
| **L1** | **P1 的 per-test XML 未归档**：`repo:evidence/android-0.1.1/tests-0.1.1-p1.log` 只有 Gradle 控制台输出（68 行，无「48 / 221 / 0 / 0 / 4」计数行） | 「221 tests / 4 skipped」**无法从归档原始复算** | 已归档日志原文；用例数改由**第三方 Reviewer 的 XML 统计记录**支撑并明确标注为"第三方记录、非原始 XML" |
| **L2** | P1 **没有阶段专属验收条款**（任务书 §5 的 20 条为整版验收） | 「P1 是否达验收」需依赖 Reviewer 结论 | 已在 §A3 记录：P1 有 Reviewer 的 Conditional Pass + 追认关闭 |
| **L3** | **P1 未推送**（Reviewer 记录 `origin/master = 3f5e0f9`） | 远端无 P1 证据；本 Bundle 只能证明本地提交 | 记录为事实；未查询远端（避免任何网络/写操作） |
| **L4** | **冻结资产校验（§5-19）在 P1 无执行证据**：`repo:ios/tools/verify_frozen_assets.py` 存在，但 P1 记录与 `evidence/` 中没有 P1 的该脚本运行日志 | 无法确认 P1 期间该校验是否全绿（P5 阶段才归档了 v4.2 之后的证据） | 记录为「无法确认」；不做推断 |
| **L5** | **P1 归档目录当前 ≠ P1 状态**：`repo:evidence/android-0.1.1/` 在 P1 之后（P3/P4/P5）新增了截图与日志等文件 | 直接把当前目录当作 P1 产物会失真 | 明确：**P1 新增的归档文件只有 1 个**（`tests-0.1.1-p1.log`，由 `aab54f5` 引入） |
| **L6** | **部分 P1 交付代码已被后续阶段改写**：`ProfileActivity.kt` 在 P4（`3b9fab5`，2026-09-18 23:54）被重写 | 当前工作区**不能**代表 P1 实现 | 本 Bundle 的 `reference/code-at-P1/` 与 `layouts-at-P1/` 全部取自 `git show aab54f5:` |
| **L7** | **P1 阶段的视觉/真机证据缺失** | 无法从 P1 材料判断页面实际外观 | 记录为限制；P1 本身也未声称做过视觉取证 |
| **L8** | **P0 Bundle 的聚合哈希排序口径**：`P0-FREEZE.md` 的聚合值按生成时的 FullName 文化序拼接；按相对路径序重算会得到不同值 | 两个聚合值不可直接比较（易被误判为"被修改"） | 本 Bundle 以**逐文件 SHA-256** 为完整性判据（P0：0 changed）；P1 Freeze **改用相对路径 Ordinal 升序**并注明（详见 `evidence/p1-recompute-2026-09-22.md` §6） |
| **L9** | **`repo:Reviewer.md` 是活文档**：本任务期间被外部 Reviewer 进程持续追加（2026-09-22 18:57:14 修改，新增其它阶段评审内容），其字节内容会继续变化 | 直接引用其「行号」会失效 | 本 Bundle 冻结**时间点快照**并记录两次行号（3245–3361 → 3373–3489）；正文一致性已程序化比对通过；**Freeze 不覆盖该活文档本身** |

---

## F. Bundle 目录结构

```text
review/p1/
├── P1-REVIEW-BUNDLE.md          ← 本文件（Reviewer 入口）
├── P1-MANIFEST.json             ← 文件清单（路径 / 类型 / 来源 commit / 大小 / SHA-256）
├── P1-FREEZE.md                 ← 本次冻结记录（含 Ordinal 聚合哈希）
├── reference/
│   ├── ANDROID-0.1.1-TASKBOOK.v4.1-at-P1-start.md     ← P1 执行基线（git 4b2de9f）
│   ├── ANDROID-0.1.1-TASKBOOK.v4.2-at-P1-closeout.md  ← P1 收口版（git 3fc08b4）
│   ├── REVIEW-RULE.md                                  ← 项目评审规则
│   ├── PROGRESS.at-P1-closeout.full.md                 ← P1 收口时的 PROGRESS 全文
│   ├── PROGRESS-p1-section.at-closeout.md              ← P1 节（收口时）
│   ├── PROGRESS-p1-section.current.md                  ← P1 节（当前，用于逐字比对）
│   ├── android-app-build.gradle.kts.at-P1-aab54f5.txt
│   ├── android-AndroidManifest.at-P1-aab54f5.txt
│   ├── code-at-P1/                                     ← P1 当时的交付代码（13 个 Kotlin 文件）
│   └── layouts-at-P1/                                  ← P1 当时的布局（5 个 XML）
└── evidence/
    ├── tests-0.1.1-p1.log                 ← P1 归档测试日志（字节复制）
    ├── reviewer-p1-excerpt.md             ← Reviewer.md 的 P1 条目全文（行号已标注）
    ├── git-p1-commits.md                  ← commit 元数据 / numstat / 禁改路径 / 版本号 / 日志血缘
    ├── p1-section-vs-current.md           ← P1 记录是否被改写
    ├── p1-test-classes-at-aab54f5.md      ← 测试类计数独立复算（42 → 48）
    └── p1-recompute-2026-09-22.md         ← 本次复核（版本/manifest/日志/P0 Bundle 完整性/后续变化）
```

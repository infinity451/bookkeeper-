# Reviewer 对 Android 0.1.1 · P2 的评审条目（原文抽取，只读）

- 来源文件：repo:Reviewer.md
- 抽取时间：2026-09-22 19:31:12
- 抽取时该文件状态：mtime 2026-09-22 18:57:14 ｜ size 307738 bytes ｜ SHA-256 1B5B32F153A7B0B83BA62B81F4F9C798B89DF34B7A65A2F5B1C067FBB868CD14
- 抽取行号范围：3490 – 3586（含标题行，未改写）
- **活文档提示**：epo:Reviewer.md 正被外部 Reviewer 进程持续写入（本任务期间已观察到其它阶段内容被追加），**行号会随之后移**；本文件冻结的是**时间点快照**，Freeze 不覆盖该活文档本身。

---

### Review: 2026-09-18 · Android 0.1.1 · P2（入口收敛）

- 基线：P2 提交 `b2ea857`（本地；`origin/master` 仍为 `3f5e0f9`，本批未推送）；任务书 v4.2（含 v4.1②③ 裁决）
- 前置更新：上一轮 P1 的唯一 P2-1（`BookkeeperApp.kt` 越出白名单）已由 `3fc08b4`「任务书 v4.2 追认 2 行外观接线」**关闭** ✓
- 审查范围：P2 全量 diff（10 文件）、相关布局/字符串/导航、新增与既有测试、PROGRESS 记录，
  以及**本机强制重跑**的 Android 全量单测。**只读，未修改任何代码**（本文件除外）。
- 结论：**Pass**（无 P0/P1/P2；4 条 P3 记录项）

#### 逐项核对（独立验证，未采信汇报）

- **① 流水页** ✓：`activity_ledger_list.xml` 删除既有「导入」按钮（`list_import` ✓），
  标题行改为「标题 + 右上角查账 chip」；`LedgerListActivity` 中 `list_import → ImportActivity` 接线删除 ✓，
  改为 `list_ask → AskActivity` ✓。新用例 `listDropsImportEntryAndAskChipOpensAskPage` **不只查文案**：
  断言页面内**不存在**「导入」文案 ✓、存在「查账」✓，并 **`performClick()` 后断言
  `nextStartedActivity == AskActivity`** ✓（真实跳转证据 ✓）。
- **② AI 记账页删 5 个入口** ✓：`activity_ai_entry.xml` 整行按钮阵（−47 行）与 `AiEntryActivity` 五处接线一并删除 ✓ ——
  `ai_nav_import`（导入）/ `ai_nav_report`（月报）/ `ai_nav_budget`（预算）/ `ai_nav_security`（数据）/ `ai_nav_ask`（查账）✓；
  机读确认布局与代码中这些 id **零残留** ✓。新用例用**整棵视图树文案**断言这 5 个入口**均不出现** ✓。
- **③ AI 页保留项** ✓：`ai_nav_ledger`（流水 ✓，且用例断言点击后跳 `LedgerListActivity` ✓）、
  `ai_manual`（手动选类目 ✓，用例断言「手动选类目」文案存在 ✓）、候选确认链路（`ai_submit`/`ai_confirm` ✓，
  用例断言「确认记账」存在 ✓）；该页 `submit`/`confirm`/`pickCategoryManually`/`adjustBalance`/
  草稿恢复等**代码零改动** ✓（本批 diff 仅涉及被删的 5 处接线 ✓）。
- **④ 导入唯一入口** ✓：全仓机读 `ImportActivity::class.java` 的**唯一**调用点是
  `ImportExportActivity`（我的 → 导入 / 导出）✓；底部导航、AI 页、流水页均无导入入口 ✓；
  P1 的正面用例 `importRowIsTheOnlyImportEntryAndOpensImportPage` 继续覆盖 ✓。
- **⑤ 隐私与安全定位不变** ✓：`SecurityActivity` **未被本批改动**（不在 diff 中 ✓），
  仍不含导入 / 导出 / 恢复 / API Key（P1 已核验 ✓）；并**新增**一条断言
  「不得出现导入入口」✓（与既有「无输入框、无导出/恢复按钮」并列 ✓）。
- **⑥ 无误删正常导航/文案/功能** ✓：删除的 3 个文案 `list_import` / `nav_import` / `nav_security`
  经机读确认**删除前仅被自身定义引用**（引用数 0 ✓）→ 无悬空资源 ✓；仍被底部导航使用的
  `nav_report` / `nav_budget` 等**未删** ✓；流水页「新增」入口（`list_add`）**保留** ✓（P2 只要求删导入 ✓）；
  余额区块、草稿恢复、模式 B 提示等行为**未动** ✓。
- **⑦ 未提前进入 P3/P4** ✓：本批文件仅 3 个 `ui/**` + 1 个 `res/values/strings.xml` + 3 个测试 + PROGRESS + evidence；
  **HomeActivity / ReportActivity / themes / 全局 UI 文件均未被触碰** ✓，diff 中无任何图表/Canvas 代码 ✓；
  查账入口复用既有 `bg_chip`、未做视觉 2.0 ✓（与"P2 只做入口收敛"一致 ✓）。
- **⑧ 目录级零变更** ✓：`core/**`、`data/db/**`、`data/prefs/**`（含 `DraftStore.kt`）、
  `assets/builtin_rules.json`、Web（`app/`、`tests/`）、iOS（`ios/`）、`build.gradle.kts`（依赖）**全部未出现在 diff 中** ✓。
- **⑨ 全量测试独立复跑** ✓：先清旧结果目录，以
  `:app:testDebugUnitTest --rerun-tasks --no-build-cache --no-daemon --max-workers=1`
  （+ 本机所需的 in-process/JVM 参数）强制重跑 → `BUILD SUCCESSFUL in 3m 37s`、`29 actionable tasks: 29 executed`、
  退出码 0 ✓；由测试 XML **独立统计** = **48 个测试类 / 223 tests / 0 failures / 0 errors / 4 skipped** ✓
  —— 与汇报逐项一致，且与我上一轮 P1 实测（221）相比 **+2**、无下降 ✓。
- **⑩ 新增断言真实有效、未削弱旧测试** ✓：两条新用例都做了
  「视图树文案存在/不存在」+ **点击后 `nextStartedActivity` 目标断言**（跳转级证据 ✓，非文案级走过场 ✓）；
  `SecurityUiTest` 是**新增**一条断言（用例数不变 ✓）；全量从 221 → 223 ✓ 且无任何用例被删除/放宽 ✓。
- **⑪ PROGRESS 记录真实** ✓：P2 段落如实记录范围、提交、测试（48/223/0/0/4 ✓ 与我的复跑一致）、
  已知限制（只做入口收敛、不做视觉重构 ✓；「新增」入口保留 ✓）与**未做事项**；
  明确"未做首页重构、月报自绘图表、全局 UI 2.0（属 P3/P4）" ✓ —— **没有提前记录 P3/P4 完成** ✓。

#### P0

- 无

#### P1

- 无

#### P2

- 无

#### P3（记录性；**不建议本批处理**）

- **P3-1 AI 页的"手动记账"形态**：该页的"手动"是页内 `ai_manual`（**手动选类目**，候选阶段可用），
  **不是**跳转 `ManualEntryActivity` 表单的导航入口；机读确认该页 P2 前后**均无** `ManualEntryActivity` 跳转
  （`ai_nav_manual` 计数 0/0 ✓）→ **非本批删除**，属既有形态 ✓。若领导希望该页提供直达手动记账表单的入口，
  可在 P4 视觉重构时评估（记录，不阻塞）。
- **P3-2 查账入口的视觉**：用既有 `bg_chip` chip 呈现、无硬编码色值 ✓；卡片化/字号字阶等留待 P4 ✓（符合 P2 范围 ✓）。
- **P3-3 本批仍未推送**：`origin/master` = `3f5e0f9`，P2 仅存在本地（`b2ea857` 及其前的 P1/P0 提交）——
  建议在阶段收口时统一推送（记录，非缺陷）。
- **P3-4 文档口径延续**：`3fc08b4` 已把 P1 的 P2-1 以任务书 v4.2「追认 2 行外观接线」关闭 ✓ ——
  该处置属领导裁决 + 文档更新，**不需要**再回退代码 ✓（本轮复核确认代码未被改动 ✓）。

#### 需要领导决定

- 无。（P3-1 若希望"AI 页直达手动记账"，属 P4 排期问题，可届时决定。）

#### 独立验证

- 逐行核对 P2 全量 diff（10 文件）与任务书 v4.2 决策 18/21/24/25 及 v4.1②③ 逐条比对。
- 机读：`ai_nav_*` 的布局与代码残留（0 ✓）、`ImportActivity` 全仓调用点（唯一 = `ImportExportActivity` ✓）、
  被删字符串的引用数（0 ✓）、AI 页可点入口清单与目标 ✓、`SecurityActivity` 未在 diff 中 ✓。
- 逐行阅读两条新用例与 `SecurityUiTest` 的新增断言（含视图树遍历助手与 `performClick` + `nextStartedActivity` 断言 ✓）。
- 阅读 PROGRESS 的 P2 段落并与其实现逐条对照 ✓。
- **本机强制重跑全量单测**（先清结果目录；`--rerun-tasks --no-build-cache`）→ 48 类 / **223** / 0 / 0 / 4，
  `BUILD SUCCESSFUL in 3m 37s`、29/29 executed、退出码 0 ✓，由 XML 独立统计 ✓。
- **如实标注**：未做真机/模拟器人工走查（本批为入口收敛，视觉与真机按 P5 计划 ✓）；未推送状态见 P3-3 ✓。

#### 最小修复

- 无（未发现 P0/P1/P2）。

#### 下一步

- **Android 0.1.1 P2 结论：Pass**，允许进入 **P3（首页完整重构：4 模块显隐渲染 + 移除 AI 卡片 + 全局语义色体系）**；
  是否推进由项目负责人决定。

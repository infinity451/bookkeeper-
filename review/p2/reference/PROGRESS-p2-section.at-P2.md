#### Android 0.1.1 · P2 入口收敛（2026-09-18 · 已完成，待 Reviewer 复核）

**范围**（任务书 v4.2 决策 18 / 24 / 25 与 v4.1②③；P2 只做入口收敛，**不提前做首页与全局 UI 2.0**）：

- **流水页删导入（决策 24）**：`activity_ledger_list.xml` 删除既有「导入」按钮（`list_import`）与
  `LedgerListActivity` 中对应跳转；本页不再提供任何导入入口。
- **流水页右上角新增「查账」入口（决策 18）**：标题行改为「标题 + 右上角查账 chip」（新 id `list_ask`，
  复用既有 `bg_chip` 与语义色，无硬编码色值）→ 点击进 `AskActivity`；**因流水搜索本轮不做（决策 21），
  该位置只承载查账**，未加搜索框。
- **AI 记账页入口收敛（决策 18 / 24 + v4.1②）**：`activity_ai_entry.xml` 删除
  `ai_nav_import`（导入）、`ai_nav_report`（月报）、`ai_nav_budget`（预算）、`ai_nav_security`（数据）、
  `ai_nav_ask`（查账）**五个**入口及其整行按钮阵，并同步删除 `AiEntryActivity` 中五处跳转接线；
  **保留**「手动记账」（`ai_manual`）、「流水」（`ai_nav_ledger`）与既有 **AI 候选确认链路**
  （`ai_submit` / `ai_candidates` / `ai_confirm`，行为零改动）。
- **导入唯一入口保持（决策 4 / 24）**：「我的 → 导入 / 导出 → 导入账单」仍是 App 内唯一导入入口；
  底部导航（月报｜流水｜记｜预算｜我的）、AI 记账页、流水页**均不提供导入**（本阶段删除了最后两处）。
- **隐私与安全定位不变（决策 25）**：`SecurityActivity` **未做任何改动**，仍只承载隐私边界与数据发送说明、
  生物识别锁、门禁计数（只读）、AI 接入模式只读说明；**未恢复导入 / 导出 / 恢复 / API Key**。
- **顺带清理（与入口删除同口径，非新功能）**：删除随入口一并失效、已无任何引用的 3 个文案
  `list_import`、`nav_import`、`nav_security`（与 P1 删除 `nav_import_label` 同一口径；grep 确认删除前
  仅被自身定义引用）。**未删除**仍被底部导航使用的 `nav_report` / `nav_budget` 等文案。

**测试（本机真实执行，`--rerun-tasks --no-build-cache`）**：

- **Android 全量 = 48 个测试类 / 223 tests / 0 failures / 0 errors / 4 skipped**（P1 = 221 → **+2 用例**，
  无下降、无删除、无放宽断言）。日志：`evidence/android-0.1.1/tests-0.1.1-p2.log`。
- 新增用例：`LedgerUiTest.listDropsImportEntryAndAskChipOpensAskPage`（流水页**不存在**「导入」文案 +
  右上角存在「查账」入口 + 点击进 `AskActivity`，用例 5→6）；
  `AiEntryActivityTest.aiPageKeepsManualAndLedgerEntriesAndDropsTheRest`（保留「手动选类目」「流水」「确认记账」+
  **不存在** 导入 / 月报 / 预算 / 数据 / 查账 五个入口 + 「流水」入口跳 `LedgerListActivity`，用例 4→5）。
- 既有用例加强（用例数不变）：`SecurityUiTest.exportRestoreAndApiKeyEntriesAreGone` 增加
  「隐私与安全页不得出现导入入口」断言（与既有「无输入框、无导出 / 恢复按钮」并列）。
- 导入唯一入口的正面用例沿用 P1 的 `ImportExportUiTest.importRowIsTheOnlyImportEntryAndOpensImportPage`
  （「我的 → 导入 / 导出 → 导入账单」→ `ImportActivity`）。

**已知限制 / 如实标注**：

- 本轮**只做入口收敛，不做视觉重构**：查账入口用既有 `bg_chip` chip 呈现，卡片化 / 字号字阶等 UI 2.0 视觉
  仍留到 **P4**；首页与全局 UI 2.0 按指令**未动**。
- 流水页的「新增」（`list_add`）入口**保留**——P2 范围只要求删除「导入」入口，未新增流水搜索（决策 21）。
- AI 记账页的「个人余额 / 调整余额」区块与草稿恢复、模式 B 未配置 Key 的提示等**行为均未改动**。

**未做（如实）**：未改 `core/**`、`data/db/**`、`data/prefs/**`（含 `DraftStore.kt`）、冻结资产、Web、iOS；
未改 `SecurityActivity`；未新增 / 删除任何依赖；未做首页重构、月报自绘图表、全局 UI 2.0（属 P3 / P4）；
未触碰流水搜索、待确认账单、通知监听等不做事项。

# P4 Closure Fix 01（2026-09-25）· Conditional Pass 收口条件的最小处理

> **依据**：`repo:review/ui2-p4/P4-FINAL-REVIEW.md`（P4 最终综合审查，结论 **Conditional Pass**；条件 (a)–(e) 见其 §2.5）+ Owner「P4 Conditional Pass Closure Fix」指令。
> **性质**：仅处理 **F2 / F3 / F6 / N7**，且**只做 Reviewer 原文要求的最小修复**（文本级 + 文档级）；不重做 Home / Budget / Month Report，不新增功能，不改前向设计。
> **边界**：未修改 Android、P0–P3、P4-0、任何历史 Reviewer 报告；未进入 P5；未执行 `git add / commit / push`。

## 1. F2 —— Budget 分区标题「专项预算」→「分类预算」（已修复）

| 项 | 内容 |
|---|---|
| Reviewer 要求 | F2 最小修复：`专项预算` → `分类预算`（纯文本，不改结构）；理由：Android 侧存在两个相关字符串 —— **预算页自身** `budget_categories_title`（`strings.xml:175`）=「分类预算**：**」，**首页模块** `home_budget_categories_title`（`strings.xml:71`）=「分类预算」（无冒号）；P4 的 Budget 板与 Home 板使用了两个不同名称，属命名不一致 |
| Android 依据（2026-09-25 Cleanup 更正，对应复审 N-C） | 板面实际渲染为「分类预算」（**无冒号**）→ 逐字对齐的是 **`home_budget_categories_title`（`strings.xml:71`）**；与 `budget_categories_title`（`:175`）差 1 个全角冒号，属**有意省略**（作分区标题更自然，且与 Home 板统一）。原文曾以 `budget_categories_title` 为依据并称「与 Android 字符串一致」，该表述**不严格成立**，现更正 |
| 实际修改 | Budget **Light + Dark** 各 **1 个文本对象**：`专项预算` → `分类预算`（15/700，位置 [20,236]，宽高未变） |
| 回验 | 板内 `专项预算` = **0**、`分类预算` = **1**；文本对象总数仍 **33/板**；结构 / 坐标 / 样式未动 |
| 结果 | Budget 与 Home 现在使用**同一名称**「分类预算」，并与 Android 字符串一致 ✅ |

## 2. F3 —— Budget 顶卡措辞「已用 / 剩余」→「已支出 / 还能花」（已修复）

| 项 | 内容 |
|---|---|
| Reviewer 要求 | F3 最小修复：`已用` → `已支出`、`剩余` → `还能花`（纯文本）；依据 `strings.xml:173`（`budget_total_line` 用「已支出」）与 `strings.xml:61`（`home_budget_left_label` = 「还能花」，`BudgetActivity.kt:190` hero 实际使用） |
| 实际修改 | Budget **Light + Dark** 的 hero 各 **2 个文本对象**：`已用` → `已支出`、`剩余` → `还能花`（均 10/400，位置 [38,178] / [142,178]；自动宽度文本，宽度随字数增加，未越界、未与相邻列重叠） |
| 未改 | `使用率 44%`（本就与 Android 一致）、三列数值、进度条、hero 尺寸与结构 |
| 回验 | 板内 `已用` = **0**、`剩余` = **0**；`已支出` = 1、`还能花` = 1；文本对象总数仍 **33/板** |

> **注意（不扩大范围）**：Home 板的「剩余」→「还能花」属 **N-P4-2**（已登记、待 Owner 裁决），本轮**按指令未改**。因此当前存在**跨板措辞不对称**：Budget 已对齐 Android，Home 仍为「已花 / 剩余」。该不对称正是 N-P4-2 / 终审 D2 的裁决对象。

## 3. F6 —— `P4-PAGE-CHANGES.md`「修改前」基线口径（已更正）

| 项 | 内容 |
|---|---|
| Reviewer 要求 | F6：月报「本月支出卡」的「修改前」写着 `预算使用 43%`，而 P4 的直接前一状态（P3 修复批次 01 复审后）**已是 44%**（K5 修复） |
| 实际修改 | 文档级：在该行下方新增「口径更正（2026-09-25）」说明 —— **显示文本**为 `预算使用 44%`；括号内被删除对象的**图层名**仍为 P3 时期的 `预算使用 43%` / `progress-fill 43%`（命名未同步），二者不可混读；原表述仅指对象名 |
| 未改 | 该表的其余口径、其它小节、以及任何设计 / 证据文件 |

## 4. N7 —— Penpot `04 · Notes` 计数残留（已关闭）

| 项 | 内容 |
|---|---|
| Reviewer 要求（终审 N7 / D5） | repo 侧已为 78/78，但 Penpot `04 · Notes` 追加段末条仍为 `77/77`；需一次 Penpot 写入授权 |
| 发现（本轮复核） | 该文本**已于 2026-09-25 早前一轮**（Owner 授权「P4 最后文档清理」）修正完毕：现场只读复核 **`修正后 77/77` = 0 / `修正后 78/78` = 1**；板高 8291、文本对象总数 183 未变 |
| 本轮动作 | ① 复核确认（上述）；② 更新仍称「待授权」的记录（`UI2-P4-KNOWN-ISSUES.md` C 表第 6 项、`P4-REVIEW-FIX-01.md` §5.1）；③ 刷新 Bundle 内的 Notes 快照（见 §5.3） |
| 结论 | **N7 已关闭** ✅（终审报告写作时点早于该次 Penpot 修正，其 N7 陈述为**当时**状态） |

## 5. 验证

### 5.1 现场只读校验（F2 / F3 之后）

| 校验项 | 结果 |
|---|---|
| Light / Dark 一一对应（P4 10 板） | Home ×3 = **0**；**Budget = 0**（两板同改）；Month Report = 2（既有的中文字形自动宽度 ±1px，未变） |
| Budget Canonical 扫描 | `8,000` / `3,520` / `4,480` / `44%` / `53%` / `100%` 各 2；`未设置` = 0、`添加预算` = 0、旧虚构建议 = 0 |
| F1 复核（未被本轮影响） | `btn-生成调整建议` 仍为 314×48 / `surface_variant` / 圆角 14 / 15-700 / `ink` |
| 32 板文本指纹 vs 冻结基线 | **same = 30 ／ changed = 2**（仅 `预算 Budget · Light/Dark`，即本次预期改动）；其余 30 板（含 Home 6、Month Report 2、流水 2、AI 6、我的 2、记账 4、账单导入 8）**逐板一致** |

### 5.2 导出与目视

- 受影响板重新导出（2 张）：`evidence/closure-fix-01/boards/预算 Budget · Light/Dark · 390×784.png`；对照图：`evidence/closure-fix-01/budget-light-dark-after-closure-fix.png`。
- 目视确认：分区标题「分类预算」、三列标签「已支出 / 还能花 / 使用率」、无越界 / 无重叠 / 层级正常；**冻结时的 10 板导出保持原样**（作为 Freeze 时点快照，未覆盖）。

### 5.3 Notes 快照刷新

- `evidence/PENPOT-NOTES-P4FIX-TEXT.txt` 已按 **Live** 重新导出（同一 y ≥ 7700 追加段；现含「修正后 78/78」），保留旧的 2026-09-24 版本语义于本文档 §4 的说明中。

## 6. 影响面

| 项 | 结论 |
|---|---|
| 是否产生新的**设计差异** | 相对 Android：**差异减少**（F2 与 Android 字符串一致；F3 两处措辞对齐）。相对**冻结导出**：Budget 两板文本有 6 处变更（每板 3 处），属本次**受控修正**，已附新导出与对照图 |
| 是否有结构性改动 | **无** —— 未增删对象、未改坐标 / 尺寸 / 层级 / fills / 字体样式 / Token / 组件；两板文本对象总数仍为 33 |
| 是否影响 P4 的职责划分 / Canonical / Amount Spec | **否** —— 数值与结构未变（扫描见 §5.1） |
| 未处理（按指令保留） | N-P4-1 / N-P4-2 / N-P4-3 / N-P4-6（已登记，待 Owner 裁决）；F7 / F8 / F9 / F11（Observation）；N4 / N5（Owner 表态项）；K10 / K11（治理） |

## 7. 边界声明

- 未修改：Android、P0–P3、P4-0、历史 Reviewer 报告（`P4-REVIEW-REPORT.md` / `P4-REVIEW-FIX-REVIEW-REPORT.md` / `P4-FINAL-REVIEW.md`）、P4 已确认的信息架构与「前向设计」。
- 未进入 P5；未执行 `git add / commit / push`。
- 本轮 Penpot 写入**仅限** F2 / F3 的 6 个文本对象（2 板 × 3），无其它写入。

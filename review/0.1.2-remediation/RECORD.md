# Bookkeeper · 0.1.2 UI Sync 前置整改 · 执行记录

> 日期：2026-09-25 ｜ 执行者：Executor（Penpot + Android 双侧） ｜ 依据：Owner「0.1.2 UI Sync 前置整改」完整批次指令
> **本文件只记录事实（改了什么 / 依据什么 / 验证到什么）**；不含 Freeze 结论，**未 Freeze、未送 Reviewer、未进入 UI Sync**。
> 边界：**未修改** Android 业务语义（记账判定 / AI 最终确认边界 / 账务数据）、iOS / Web / 数据库、Gold / BLIND / Baseline、`review/p0|p1|p2|ui2-*` 任何冻结证据；**未执行 git add / commit / push**。

## 0. 批次范围与结果一览

| # | 批次要求 | 结果 | 证据 |
|---|---|---|---|
| 1 | Amount Spec 全局统一（Android） | ✅ 已统一（K3 / N-P5-1 / F-P5-6 全部处理） | §2.1、`ANDROID-CHANGES.md` |
| 2 | 一级导航一致性（Budget / AI 补齐 + Insets） | ✅ 已补齐（F-P5-1 / F-P5-2） | §2.2 |
| 3 | 图表实现对齐（Home 环图 / Budget 环形进度） | ✅ Android 已实现 | §2.3 |
| 4 | 行级交互（chevron 与 onClick 一致） | ✅ 规则自动化（N-P5-2） | §2.4 |
| 5 | 状态覆盖（查账四态 / 安全锁 / 门禁非零） | ✅ Android 已覆盖（核对）；✅ 设计侧补 14 板 | §2.5、§3.4 |
| 6 | 导入汇总区（K2） | ✅ 卡片化（Android），业务规则不变 | §2.6 |
| 7 | K8 视觉资产 | 🔶 部分处理（见 §4 未处理项） | `KNOWN-ISSUES-STATUS.md` |
| 8 | 轻微问题（F11 / K6 / K7 / F8） | ✅ F11 / K6 / K7 处理；✅ F8 补强验证脚本 | §3 |

---

## 1. 依据（先读后改）

- 治理与账本：`PROGRESS.md`（P4 / P5 收口与 Owner Acceptance）、`Reviewer.md`、`REVIEW-RULE.md`
- 冻结证据：`review/ui2-p3/`、`review/ui2-p3-fix-01/`、`review/ui2-p4-0/`、`review/ui2-p4/`、`review/ui2-p5/`（P5 Reviewer 报告：0 Blocker / 1 Major / 2 Minor / 1 Obs / 3 Gap）
- 规范：`UI-FIX-TASKBOOK.md` §13 Amount Spec（`¥3,520` / `- ¥28` / `+ ¥8,000`；整数不带 `.00`；千分位；符号与 `¥` 间一个空格）
- 设计源：Penpot `Bookkeeper` → `02 · Screens · Light + Dark`（改动前 64 板 = P3/P4 32 + P5 32）
- Android 实现（只读核对后改）：`ui/HomeActivity.kt`、`ui/BudgetActivity.kt`、`ui/LedgerListActivity.kt`、`ui/ProfileActivity.kt`、`ui/ImportActivity.kt`、`ui/AskActivity.kt`、`ui/ReportActivity.kt`、`ui/AiEntryActivity.kt`、`ui/LockScreenActivity.kt`、`ui/SecurityActivity.kt`、`ui/SettingRows.kt`

---

## 2. Android 改动（详细见 `ANDROID-CHANGES.md`）

### 2.1 Amount Spec 全局统一

- **新增单一显示层口径** `core/money/MoneyText.kt`：`number(cents)`=`12,480`、`yuan(cents)`=`¥3,520`（负值 `- ¥520`）、`signed(cents)`=`+ ¥8,000` / `- ¥28`、`input(cents)`=`12480.5`（EditText 回填，纯数字可再编辑）。**不参与任何业务计算**。
- 覆盖页面：Home、Budget、Ledger（行金额带方向）、Report、Ask、Import、Profile、ManualEntry（回填）、AiEntry（摘要 + 回填）、余额调整弹窗回填。
- **K3**：`ImportActivity` 的 `¥` + `stripTrailingZeros()` → `MoneyText.yuan`（`¥2340` → `¥2,340`）。
- **N-P5-1**：`BudgetActivity` 不再用 `BudgetService.yuan`（两位小数）渲染界面 → 真机显示 `¥3,520` 而非 `¥3520.00`。`BudgetService.yuan` **保持两位小数不变**（它用于发给模型的聚合摘要文本，属业务文本）。
- **F-P5-6**：`HomeActivity` / `ProfileActivity` / `AiEntryActivity` / `ManualEntryActivity` 的输入框回填由 `toPlainString()`（`12480.00`）改为 `MoneyText.input()`（`12480`）。
- 方向与空格：`home_amount_expense` = `- ¥%1$s`、`home_amount_income` = `+ ¥%1$s`；Ledger 行金额统一 `MoneyText.signed`。

### 2.2 一级导航一致性（F-P5-1 / F-P5-2）

- 新增复用件 `res/layout/view_bottom_nav.xml` + `ui/BottomNav.kt`：与首页**同一套样式与图标**、同一跳转口径（月报｜流水｜记=AI 记账｜预算｜我的），并提供 `applyBottomInset()`（系统栏底部 Insets 累加到导航 padding，内容区不会被遮挡）。
- **Budget**：`activity_budget.xml` 根布局改垂直 `LinearLayout`（内容 `ScrollView` `weight=1`）+ `<include layout="@layout/view_bottom_nav" />`；`onCreate` → `BottomNav.bind(this, BottomNav.Tab.BUDGET)`。
- **AI 记账**：同上，`BottomNav.bind(this, BottomNav.Tab.RECORD)`（当前页即「记」）；既有底部操作区（流水 / 手动选类目 / 确认记账）在导航之上，行为与 enabled 逻辑未改。
- **首页不改语义**：仍使用既有 `home_nav_*` 绑定，未替换为 include。

### 2.3 图表实现对齐

- `ui/PieChartView.kt`：新增可选自定义配色（`setSlices(values, colors)`），使「切片色 = 图例色」；月报沿用默认语义 token 配色。
- **Home 本月支出**：改为「合计 + 「本月累计（1 日至今）」+ 120dp 环图（中心 `¥3,520` / 总支出）+ 5 行图例（类目 + 占比 + 金额）」，数据来自 `ReportService.buildMonthlyReport(...).expenseByCategory.take(5)`（与月报同源）；**删除该模块内的全部预算语义**（原「预算使用 x%」进度条与 `¥支出 / ¥预算` 已移除）。
- **Home Hero**：删除卡内重复的「本月支出 / 预算剩余」两行；「调整余额」改为右对齐胶囊按钮。
- **Home 本月预算**：使用率提到进度条之上；分类预算（仅已设置）保留；卡片保留 chevron（整卡可点击）。
- **Budget 顶部**：大数字 = 预算额度 `¥8,000`，三列 KPI（已用 `¥3,520` / 剩余 `¥4,480` / 使用率 `44%`）+ 总进度条；超支时使用率显示真实值（`117.3%`）且进度条封顶 100% + danger 色 + `已超支` 标记。
- **Budget 专项预算**：每类一张卡片（类目色块 + 图标 + `¥420 / ¥800` + 40dp 环形进度（中心百分比）+ 横向进度条）；`100%`（`¥60 / ¥60`）**不是超支**，用主色；未设置类别不占位。

### 2.4 行级交互（N-P5-2）

- `SettingRows.row` 的 `withChevron` 由默认 `true` 改为**自动**：`null`（默认）= 仅当 `onClick != null` 时绘制箭头；显式 `false/true` 仍生效。
- 逐调用点核对（`ProfileActivity` / `ProfileAccountActivity` / `SettingsActivity` / `InfoPageActivity` / `ImportExportActivity` / `HomeModulesActivity`）：可点击行均有箭头、静态行均无箭头；`res/layout/` 中唯一手写箭头为 Home「本月预算」卡（整卡可点击）。

### 2.5 状态覆盖

- **查账四态 + loading（Android 已实现，核对）**：`AskActivity.ask()` 先置 `ask_status_loading`（`:70`）；`render()` 按 `result.status` 输出 `ok / clarify / unsupported / error`（`:90-96`）；失败分支输出 `ask_error_format`（`:83-85`）。**无需改动**。
- **安全锁状态文案（Android 已实现，核对）**：`LockScreenActivity`：`lock_verifying`（并禁用「验证」按钮）、`lock_failed`、`lock_canceled`、`lock_unavailable`（并显示「关闭锁并进入」）、`lock_error`。
- **门禁计数非零（Android 已实现，核对）**：`SecurityActivity` 直接渲染 `GateCounters` 的四个计数，无非零假设。

### 2.6 导入汇总区（K2）

- `activity_import.xml`：`import_summary` 由纯文本 TextView 改为**汇总卡片**（`bg_card` + 标题「导入汇总」+ 5 行「标签 12sp muted / 值 15sp bold ink」）；`ImportActivity.preview()` 逐行渲染，`clearSummary()` 保持原「空则隐藏」语义。
- **业务规则零改动**：`ImportService`（解析 / 去重 / pending / 写入）与 `ImportActivity` 的确认流程未动。

---

## 3. Penpot 改动（详细见 `PENPOT-CHANGES.md`）

### 3.1 K6 · 画板坐标重叠（复核）

- 只读实测：Screens 页全部画板**两两无重叠**（`overlapCount = 0`）；历史登记的 4 组重叠在当前坐标下已不存在（`月报` 在 x=-440、`首页·部分关闭` 在 x=440；`流水` 在 x=880、`首页·全部关闭` 在 x=1320）。**本轮未移动任何画板**，仅留证。

### 3.2 F11 · Home 头部 1px 回位

- 事实：6 张 Home 板（3 态 × L/D）+ 2 张 Home 弹窗板头部 5 个对象（brand-bg / 🌿 / Bookkeeper / 标语 / chip-月份）**整体下移 1px**（54→55 / 61→62 / 52→53 / 78→79 / 54→55，chip 子对象同步）。
- 像素复核（重新导出后实测）：Light 板头部墨迹首行 `y=56 → y=57`；Dark 板同一位置 `y=57` → **L/D 对称**，与 P4 Reviewer F11 登记的基线一致。

### 3.3 K7 · `04 · Notes` §5 旧「仍未确定的设计项」清理

- 标题改为「5 · 旧「仍未确定的设计项」清理（2026-09-25 · 0.1.2 UI Sync 前置整改）」，7 条旧条目逐条改为**已确定 / 已失效**并给出依据（P3/P4/P5 结论；分类色已落为 Android token）。7 条对象宽度 1000 ≤ 板宽 1080，无溢出。

### 3.4 N-P5-5 · 状态板补齐（新增 14 板）

| 组 | 板（各 × Light/Dark） | 位置 |
|---|---|---|
| C1–C4 | `查账 Ask · 结果 / 需澄清 / 暂不支持 / 查询失败` | y=7300(L) / 8200(D)，x=0/440/880/1320 |
| C5–C6 | `安全锁 Lock · 验证中 / 验证未通过` | y=7300/8200，x=1760/2200 |
| C7 | `隐私与安全 Security · 门禁计数非零` | y=7300/8200，x=2640 |

- 全部 390×784，Light 为结构源、Dark 同构；状态文案全部取 Android 真实字符串（`ask_status_*`、`lock_verifying`、`lock_failed`、`lock_unavailable` 等）；查账「需澄清」用 `AskService` 的 `CLARIFY_NO_TIME`、「暂不支持」用 `UNSUPPORTED_REASON`、「查询失败」用 `HttpGatewayClient` 真实失败码文案（`timeout` / AI 响应超时）。
- **状态演示数据登记**：查账结果数值（`¥1,197` / `2026-09-01 ~ 2026-09-05` / 餐饮）与门禁计数非零值（`2 / 1 / 1 / 1`）为演示数据，未改 Canonical 快照与任何初始值定义。
- 另清理脚本失败产生的 5 个页面级游离 text 残留（内容为隐私边界文案），Screens 页恢复为 **78 板**（64 + 14），无其它游离对象。

### 3.5 F8 · 基线补强（可复核性）

- 新增复核脚本 `scripts/r012-verify.js`：对**每张画板**输出 `尺寸 / clipContent / 对象数 / 文本数 / 负坐标数 / 越界数 / 文本指纹（FNV-1a×2）`，并对**全部画板两两**计算重叠（修掉 P5 复核中「只比顶层子级 + 只留前 5 条」的覆盖缺口）。分两段运行以规避单次响应截断。

---

## 4. 未处理项与原因（不掩盖）

| 项 | 状态 | 原因 |
|---|---|---|
| **K8**（AI sparkle 图标、微信 / 支付宝品牌图形、类目图标近似、`deprecated` 标记、环图 SVG 绕行） | 🔶 部分 | 环图已在 Android 侧改为自绘 `PieChartView`（无第三方依赖），但 Penpot 侧品牌图形 / 类目图标近似属既有资产问题，且 Penpot「SVG 挂载 / Path 不可写」为平台限制（K9）；本轮未做无意义美化 |
| **Month Report 预算卡（N-P4-6）** | ⏸ 未处理 | Owner 已接受该项差异；本轮批次未列出，按「不扩大范围」保留 |
| **N-P5-3 / N-P5-4 / 安全锁 gone 行 / Settings ScrollView 裁切 / K10·K11·N4·N5** | ⏸ 未处理 | 批次明确排除 |
| **Penpot `04 · Notes` 的 0.1.2 章节** | ⏸ 未追加 | 本轮只按 K7 清理旧条目；新增章节需一次 Penpot 写入，未在本批要求内（记录于本文件与 bundle） |

---

## 5. 验证与边界

- Android：全量 `:app:testDebugUnitTest` **BUILD SUCCESSFUL**（257 tests / 0 failed / 4 skipped；详见 `ANDROID-CHANGES.md` §4）。
- Penpot：78 板（64 冻结基线板未改内容 + 14 新增补板）；F11 修正后重新导出 8 张 Home 板并做像素复核；C 组 18 张导出物见 `penpot/c-boards/`。
- 未修改：Android 业务语义、iOS / Web / 数据库、Gold / BLIND / Baseline、`review/p0|p1|p2|ui2-*` 冻结证据、历史 Reviewer 报告。
- 未执行：Freeze、Reviewer 送审、git 操作。

# Bookkeeper UI 2.0 · Final Review Bundle

> 本文件是**独立 Reviewer（无 Penpot MCP 访问权限）**的审查入口。
> 生成方式：只读取证 + 逐板导出 + 机械整理。**未修改任何设计、组件、Token、Notes、Android 代码**，未执行 add / commit / push。
> 生成时间：2026-09-22 · 数据来源：Penpot 文件 `Bookkeeper` 与仓库 `bookkeeper`

## 0. 使用前须知（重要）

1. 本 Bundle 中的 **PNG / Contact Sheet / Manifest** 是**客观证据**，可直接交叉核对。
2. 本 Bundle 中的 **《核心规则》与《阶段状态》** 是从 `04 · Notes`、`PROGRESS.md` **转述**的 **Executor 自述**，**不是验收结论**。
3. **不要把 Executor 的 `PASS / CLOSED` 汇报当作验收依据**；必须以 PNG、Manifest、Android 实现三方交叉核对后自行判定。
4. 本 Bundle **不包含** 修复，也不包含对已知问题的解决方案。已知问题**全部保留原状**并登记在 §C。

---

## A. 当前 UI 2.0 画板清单（32 / 32）

- 页面：`02 · Screens · Light + Dark`
- 基准尺寸：**390 × 784**（32/32 实测一致）
- 主题：**Light 16 + Dark 16**
- 导出文件名 = **完整画板名 + `.png`**（位于 `boards/`）
- 坐标仅表示**画布摆放位置**，不代表设计含义

| # | 画板名 | 主题 | 状态 | 画布坐标 (x,y) | 尺寸 | Android 页 | PNG |
|---|---|---|---|---|---|---|---|
| 00 | 月报 Month Report · Light · 390×784 | Light | default | 440, 0 | 390×784 | ReportActivity | `boards/月报 Month Report · Light · 390×784.png` |
| 01 | 月报 Month Report · Dark · 390×784 | Dark | default | 440, 900 | 390×784 | ReportActivity | `boards/月报 Month Report · Dark · 390×784.png` |
| 02 | 预算 Budget · Light · 390×784 | Light | default | 1320, 0 | 390×784 | BudgetActivity | `boards/预算 Budget · Light · 390×784.png` |
| 03 | 预算 Budget · Dark · 390×784 | Dark | default | 1320, 900 | 390×784 | BudgetActivity | `boards/预算 Budget · Dark · 390×784.png` |
| 04 | AI 记账 · 输入 · Light · 390×784 | Light | 输入 | 1760, 0 | 390×784 | AiEntryActivity | `boards/AI 记账 · 输入 · Light · 390×784.png` |
| 05 | AI 记账 · 候选确认 · Light · 390×784 | Light | 候选确认 | 3520, 0 | 390×784 | AiEntryActivity | `boards/AI 记账 · 候选确认 · Light · 390×784.png` |
| 06 | AI 记账 · 已记账 · Light · 390×784 | Light | 已记账 | 3960, 0 | 390×784 | AiEntryActivity | `boards/AI 记账 · 已记账 · Light · 390×784.png` |
| 07 | AI 记账 · 候选确认 · Dark · 390×784 | Dark | 候选确认 | 3520, 900 | 390×784 | AiEntryActivity | `boards/AI 记账 · 候选确认 · Dark · 390×784.png` |
| 08 | AI 记账 · 已记账 · Dark · 390×784 | Dark | 已记账 | 3960, 900 | 390×784 | AiEntryActivity | `boards/AI 记账 · 已记账 · Dark · 390×784.png` |
| 09 | 我的 My · Light · 390×784 | Light | default | 2200, 0 | 390×784 | ProfileActivity | `boards/我的 My · Light · 390×784.png` |
| 10 | 我的 My · Dark · 390×784 | Dark | default | 2200, 900 | 390×784 | ProfileActivity | `boards/我的 My · Dark · 390×784.png` |
| 11 | AI 记账 · 输入 · Dark · 390×784 | Dark | 输入 | 1760, 900 | 390×784 | AiEntryActivity | `boards/AI 记账 · 输入 · Dark · 390×784.png` |
| 12 | 流水 Ledger · Light · 390×784 | Light | default | 880, 0 | 390×784 | LedgerListActivity | `boards/流水 Ledger · Light · 390×784.png` |
| 13 | 流水 Ledger · Dark · 390×784 | Dark | default | 880, 900 | 390×784 | LedgerListActivity | `boards/流水 Ledger · Dark · 390×784.png` |
| 14 | 首页 Home · 默认 · Light · 390×784 | Light | 默认 | 0, 0 | 390×784 | HomeActivity | `boards/首页 Home · 默认 · Light · 390×784.png` |
| 15 | 首页 Home · 部分关闭 · Light · 390×784 | Light | 部分关闭 | 440, 0 | 390×784 | HomeActivity | `boards/首页 Home · 部分关闭 · Light · 390×784.png` |
| 16 | 首页 Home · 全部关闭 · Light · 390×784 | Light | 全部关闭 | 880, 0 | 390×784 | HomeActivity | `boards/首页 Home · 全部关闭 · Light · 390×784.png` |
| 17 | 首页 Home · 默认 · Dark · 390×784 | Dark | 默认 | 0, 900 | 390×784 | HomeActivity | `boards/首页 Home · 默认 · Dark · 390×784.png` |
| 18 | 首页 Home · 部分关闭 · Dark · 390×784 | Dark | 部分关闭 | 440, 900 | 390×784 | HomeActivity | `boards/首页 Home · 部分关闭 · Dark · 390×784.png` |
| 19 | 首页 Home · 全部关闭 · Dark · 390×784 | Dark | 全部关闭 | 880, 900 | 390×784 | HomeActivity | `boards/首页 Home · 全部关闭 · Dark · 390×784.png` |
| 20 | 记账 · 新增一笔 · Light · 390×784 | Light | 新增一笔 | 0, 1800 | 390×784 | ManualEntryActivity | `boards/记账 · 新增一笔 · Light · 390×784.png` |
| 21 | 记账 · 编辑一笔 · Light · 390×784 | Light | 编辑一笔 | 440, 1800 | 390×784 | ManualEntryActivity | `boards/记账 · 编辑一笔 · Light · 390×784.png` |
| 22 | 记账 · 新增一笔 · Dark · 390×784 | Dark | 新增一笔 | 0, 2700 | 390×784 | ManualEntryActivity | `boards/记账 · 新增一笔 · Dark · 390×784.png` |
| 23 | 记账 · 编辑一笔 · Dark · 390×784 | Dark | 编辑一笔 | 440, 2700 | 390×784 | ManualEntryActivity | `boards/记账 · 编辑一笔 · Dark · 390×784.png` |
| 24 | 账单导入 · 空态 · Light · 390×784 | Light | 空态 | 880, 1800 | 390×784 | ImportActivity | `boards/账单导入 · 空态 · Light · 390×784.png` |
| 25 | 账单导入 · 预览 · Light · 390×784 | Light | 预览 | 1320, 1800 | 390×784 | ImportActivity | `boards/账单导入 · 预览 · Light · 390×784.png` |
| 26 | 账单导入 · 成功 · Light · 390×784 | Light | 成功 | 1760, 1800 | 390×784 | ImportActivity | `boards/账单导入 · 成功 · Light · 390×784.png` |
| 27 | 账单导入 · 失败 · Light · 390×784 | Light | 失败 | 2200, 1800 | 390×784 | ImportActivity | `boards/账单导入 · 失败 · Light · 390×784.png` |
| 28 | 账单导入 · 空态 · Dark · 390×784 | Dark | 空态 | 880, 2700 | 390×784 | ImportActivity | `boards/账单导入 · 空态 · Dark · 390×784.png` |
| 29 | 账单导入 · 预览 · Dark · 390×784 | Dark | 预览 | 1320, 2700 | 390×784 | ImportActivity | `boards/账单导入 · 预览 · Dark · 390×784.png` |
| 30 | 账单导入 · 成功 · Dark · 390×784 | Dark | 成功 | 1760, 2700 | 390×784 | ImportActivity | `boards/账单导入 · 成功 · Dark · 390×784.png` |
| 31 | 账单导入 · 失败 · Dark · 390×784 | Dark | 失败 | 2200, 2700 | 390×784 | ImportActivity | `boards/账单导入 · 失败 · Dark · 390×784.png` |

**机器可读版本**：`UI2-SCREEN-MANIFEST.json`（含 `penpotShapeId`、坐标、尺寸、主题、状态、Android 映射、PNG 路径）。

**页面级覆盖**：

| 页面 | 板数 | 状态覆盖 |
|---|---|---|
| 首页 Home | 6 | 默认 / 部分关闭 / 全部关闭 × Light/Dark |
| 月报 Month Report | 2 | 单状态 × Light/Dark |
| 流水 Ledger | 2 | 单状态 × Light/Dark |
| 预算 Budget | 2 | 单状态 × Light/Dark |
| AI 记账 | 6 | 输入 / 候选确认 / 已记账 × Light/Dark |
| 我的 My | 2 | 单状态 × Light/Dark |
| 记账（手动） | 4 | 新增一笔 / 编辑一笔 × Light/Dark |
| 账单导入 | 8 | 空态 / 预览 / 成功 / 失败 × Light/Dark |

---

## B. 当前 UI 2.0 核心规则（转述自 `04 · Notes` / `PROGRESS.md`，需自行核对）

> 以下规则为 Executor 记录，**不是** Reviewer 可直接采信的结论。来源见每节末尾。

### B1. 基准尺寸

- 所有 Screens 画板 = **390 × 784**，该尺寸是**设计基准画板尺寸**，**不得**理解为设备固定尺寸。
- 360 × 640（真机 P3/P4 viewport）为**历史遗留**，已在 Phase 2 从 Dimensions 中删除，不得回归。
- 来源：`PROGRESS.md` Phase 2（M3）、`04 · Notes` · 页面尺寸条目。

### B2. Typography（14 个角色样式，Numeric ≤ 4）

| 角色 | 字号/字重 | 角色 | 字号/字重 |
|---|---|---|---|
| Display / PageTitle | 20 / 700 | Numeric / Display | 28 / 700 |
| Title / Section | 15 / 700 | Numeric / Title | 15 / 700 |
| Title / Card | 13 / 700 | Numeric / Row | 13 / 700 |
| Body / Large | 14 / 400 | Numeric / RowSmall | 12 / 700 |
| Body | 13 / 400 | Numeric / Caption | 11 / 400 |
| Body / Small | 12 / 400 | Numeric / CaptionBold | 11 / 700 |
| Label | 11 / 400 | Caption | 10 / 400 |

- 中文使用 **Noto Sans SC**，数字使用 **Roboto**；**不得**把 CJK 文案设为 Roboto（Phase 2 曾修正 2 处）。
- Library Typographies 实测 **14**（见 `reference/penpot-structure-inventory.txt` §5）。
- 来源：`PROGRESS.md` Phase 2 · M1。

### B3. Color / Dimension Token

- Token Set：`Light` / `Dark` / `Dimensions`；**Light 与 Dark 同名成对覆盖**（`token.value` 逐条成对校验通过）。
- Token 数量（Phase 2 记录）：Light **40** / Dark **40**；Library Colors 实测 **82**（同名重复 = Light/Dark 对）。
- Phase 2 调整过的语义色：`hero_soft` Light `#EFFAF4` / Dark `#16241C`；新增 `hero_text`、`hero_text_muted`。
- `cat_fun` 与 `cat_shopping` 同为 `#A96BE8`，但**语义不同、保留双 token**。
- Dimensions（28 项）关键值：`canvas.screen-width=390`、`canvas.screen-height=784`、`size.statusbar=44`、`size.nav=72`、`size.button=48`、`size.segment=34`、`size.tile.small=36`、`size.tile.large=44`、`size.icon.sm=16`、`size.icon.md=20`、`size.icon.lg=26`、`size.divider=1`、`size.progress.lg=10`、`size.icon-circle=40`、`radius.hero=22`、`radius.full`。
- 已知未能建立的 token：`radius.card.lg`（Penpot 路径前缀冲突，改用 `radius.hero`）。
- 来源：`PROGRESS.md` Phase 2 · M2 / M3。

### B4. Amount Spec（金额显示规范）

- `¥3,520`（`¥` 与数字**无空格**）、`- ¥28`、`+ ¥8,000`。
- **整数金额不带 `.00`**；非整数保留两位。
- **千位分隔**；零值统一为 `¥0`。
- 报表 / 分类汇总**不重复负号**（如 `¥1,197` 而非 `-¥1,197`）。
- Numeric 角色不超过 4 个。
- 来源：`PROGRESS.md` Phase 2 · M5、`04 · Notes` · P3-A/B 与 P3-C/D 条目。

### B5. Light / Dark

- Light 为**单一编辑源**；Dark 由**明确映射就地同步**（不使用 `delete + clone` 整行重建）。
- 结构、字号、金额格式、间距在 Light/Dark 两行必须一致。
- 对比度（Phase 2 实测）：正文 ≥ 5.49:1、图形 ≥ 4.64:1。
- 来源：`PROGRESS.md` Phase 2 · M6 / Final Gate。

### B6. Bottom Navigation（不得变更结构）

- 结构与顺序：**月报 ｜ 流水 ｜ 记（核心主操作，居中加号）｜ 预算 ｜ 我的**。
- 「记」为唯一主操作入口；第 5 项为「我的」（**不是**「导入账单」）。
- 来源：`04 · Notes` · 参考图冲突 1、`PROGRESS.md` UI 2.0 基线条目。

### B7. Canonical Demo Snapshot（跨页统一演示数据）

| 项 | 值 |
|---|---|
| 月份 | 2026-09 |
| 月初余额 | ¥8,000 |
| 收入 | ¥8,000 |
| 支出 | ¥3,520 |
| 当前余额 | ¥12,480 |
| 总预算 | ¥8,000 |
| 已使用 | ¥3,520 |
| 使用率 | 44% |
| 剩余预算 | ¥4,480 |
| 上月支出 | ¥4,000 |
| 环比 | ↓12% |
| 分类 | 餐饮 ¥1,197 · 交通 ¥528 · 购物 ¥492 · 日用 ¥316 · 其他 ¥987 |

最近交易（6 笔，跨页数据集）：

`09-18 午餐 - ¥28` · `09-18 地铁 - ¥6` · `09-17 京东购物 - ¥159` · `09-17 Steam - ¥68` · `09-17 瑞幸咖啡 - ¥16` · `09-16 工资 + ¥8,000`

- Home 最近流水**固定显示 5 条**（`RECENT_COUNT = 5`），第 6 笔只在 Ledger 等出现。
- `¥12,480` 是**固定演示值**，不表示 Android 会按「月初余额 + 收入 − 支出」自动计算；「调整余额」用于用户修改该值。
- **Import Demo Snapshot 是独立数据集**（总行数 40 / 支出 26 笔 ¥2,340 / 收入 14 笔 ¥5,000 / 重复 5 笔 ¥260 / 待分类 3 笔；成功后「导入成功 35 笔，跳过重复 5 笔」），与上表**不混合计算**。
- 来源：`PROGRESS.md` Phase 1 §12.1 / §12.3、Phase 3-C/D、Phase 3-E/F。

### B8. 各阶段状态（Executor 自述，仅供定位，不作为验收依据）

| 阶段 | 范围 | Executor 记录状态 |
|---|---|---|
| 历史（第一/二轮） | 真机反向还原 → 4 张参考图全量还原（8 页 × L/D = 16 板） | 已完成 |
| Phase 1 | 只读核对 + Progress 建档 | 完成 |
| Phase 2 | Design System 收敛（M1–M6） | PASS / CLOSED |
| Phase 3-A/B | AI 记账 + 我的 | 完成（AI 6 板 + 我的 2 板） |
| Phase 3-C/D | Ledger + Home | PASS / CLOSED |
| Phase 3-E/F | Manual Entry + Bill Import | PASS / CLOSED |

关闭阶段的关键约束（转录）：Phase 2 已 CLOSED 的 Design System **不得重建**；**不新增 Token / 组件体系**；**不改底部导航结构**；**不新增产品功能**；未决项**不得由 Executor 自行固化**。

---

## C. 已知事项（**全部未修复**，请 Reviewer 独立判定）

> 本节中的每一条都是**当前仍然存在**的问题或事实差异。**没有任何一条已修复**。前三条为任务书点名要求记录的事项，其余为本轮取证过程中新发现的事实。

### C1. P3-C/D 板中的类目名与 Android 真实类目不一致（未修复）

- 现象：`流水 Ledger`（Light/Dark 各 1 处副标题）与 `首页 Home`（默认 / 部分关闭 × Light/Dark，共 4 处）出现一级类目名 **「食品餐饮」**；另有 **「娱乐游戏」**、**「收入」** 等命名。
- Android 事实：`android/app/src/main/java/com/bookkeeper/app/core/category/CategorySeed.kt` 的一级类目为 **餐饮 / 交通出行 / 购物消费 / 居住缴费 / 娱乐休闲 / 医疗健康 / 学习工作 / 人情往来 / 其他 / 工资薪酬 / 兼职经营 / 投资理财 / 资产收入 / 退款报销 / 红包礼金 / 其他收入**（16 个），**不存在「食品餐饮」**。
- 影响范围实测：**6 处**（Ledger 2 + Home 4）。
- 同板自相矛盾证据：同一张 `流水 Ledger · Light` 内，午餐行写「食品餐饮」，瑞幸咖啡行写「餐饮」。
- 状态：**未修复**（属已 CLOSED 阶段，按边界只登记）。
- 参考：`04 · Notes` · P3-E/F 修正记录 · 跨轮事实差异登记。

### C2. Import 汇总块的视觉表达差异（未修复）

- Android 事实：`android/app/src/main/res/layout/activity_import.xml` 中 `import_summary` 是**纯文本块**（`textSize=15sp`，无卡片底色，行以 `\n` 拼接）。
- Baseline 现状：`账单导入 · 预览` 的 5 行汇总被放在**一张 `surface` 卡片**内。
- 状态：**未修复**（Executor 记为「与 Baseline 其他页面的卡片语言一致，属有意保留」）。
- 影响：Android 与 Baseline 在该区块的视觉结构不同，需 Reviewer 判定是否可接受。

### C3. Android Import 金额格式与 Baseline / 其他页面不一致（未修复）

- Android 事实：`ui/ImportActivity.kt` 的 `yuan()` 使用 `BigDecimal(...).stripTrailingZeros().toPlainString()` → **无千位分隔**（渲染为 `¥2340`）。
- 对比：`ui/HomeActivity.kt`、`ui/LedgerListActivity.kt`、`ui/ProfileActivity.kt` 使用 `DecimalFormat` + `#,##0` → **有千位分隔**。
- Baseline 现状：Import 四状态统一按 **Amount Spec（千位分隔）** 写为 `¥2,340` / `¥5,000` / `¥260`。
- 状态：**未修复**（Android 侧不一致，本轮不改 Android）。

### C4. `预算 Budget` 板与 Canonical Demo Snapshot 不一致（未修复，本轮取证新发现）

- 板上实测值（`reference/penpot-structure-inventory.txt` §7）：**「已用 42%」「¥3,000」「¥1,280 / ¥3,000」**，分类预算 `¥420 / ¥800`、`¥60 / ¥60`、`¥0`。
- Canonical Snapshot 规定：**总预算 ¥8,000 / 已使用 ¥3,520 / 使用率 44% / 剩余 ¥4,480**。
- 差异：**预算总额、已用金额、使用率三项均不一致**；分类预算合计与总预算的关系亦未在 Canonical 中定义。
- 附注：板内含静态 AI 建议示例文案「本月餐饮支出较上月增加 18%，…」；Android `BudgetActivity` 的真实交互是用户显式点击「生成调整建议」后才生成文字。
- 状态：**未修复**。

### C5. `月报 Month Report` 的预算使用率与 Home 不一致（未修复，本轮取证新发现）

- 月报板实测：**「预算使用 43%」** + 「¥3,520 / ¥8,000」。
- Home 板实测：**「预算使用 44%」** + 「预算 ¥8,000」 + 「使用率 44%」。
- 状态：**未修复**（同一 Canonical 周期内两个页面给出不同使用率）。

### C6. 画布坐标重叠（未修复，本轮取证新发现；不影响逐板导出）

以下 4 组画板在画布上**坐标完全重合**：

| 坐标 | 重合画板 |
|---|---|
| 440, 0 | `月报 Month Report · Light` ↔ `首页 Home · 部分关闭 · Light` |
| 880, 0 | `流水 Ledger · Light` ↔ `首页 Home · 全部关闭 · Light` |
| 440, 900 | `月报 Month Report · Dark` ↔ `首页 Home · 部分关闭 · Dark` |
| 880, 900 | `流水 Ledger · Dark` ↔ `首页 Home · 全部关闭 · Dark` |

- 影响：**逐板 PNG 导出不受影响**；但在 Penpot 画布上阅读时互相遮挡。
- 状态：**未修复**。

### C7. 未确定的设计项（`04 · Notes` §5 原文登记，全部未做）

1. **余额调整弹窗、记账确认页**：只出现在参考图 ①③ 版，④ 版没有 → 未做。
2. **「我的」二级页**（参考图 ② 的二层页）→ 未做。
3. **月报「收入」「总览」两个分段的完整内容**：参考图只展示「支出」分段 → 未确定。
4. **导入页在空态之后的结果界面**：参考图只有空态 → 未确定（本轮新增 预览 / 成功 / 失败 三态，但**依据是 Android 实现，不是参考图**）。
5. **「我的」页 `ID: 188****1234`、昵称 `Bookkeeper`**：参考图占位值；`ProfileActivity` 中**不存在** ID / 账号字段（Penpot 中的虚构 ID 已在 P3-B 删除）。
6. **分类色**（餐饮 / 交通 / 购物 / 日用 / 娱乐 / 其他）与支出 / 收入统计底色：按参考图取色近似，**Android 代码中没有对应 token**。
7. **参考图「记账」页的分类九宫格只有 8 项**（餐饮/交通/购物/日用/娱乐/医疗/教育/其他），与 Android `CategorySeed` 实际分类集合**未逐项核对**。相关九宫格已在本轮 UI 2.0 中废弃（Manual Entry 改为真实 Spinner 字段）。

### C8. 其他已登记遗留项（来自 `PROGRESS.md`，本轮未修复）

1. **2 处 emoji 作为正式品牌图形**：首页品牌标记、「我的」头像（🌿）仍为 Text 元素 → 违反「不用 Emoji 作正式品牌图形」，登记为待替换矢量资产。
2. **`deprecated` 标记不可行**：Penpot 无 deprecated 机制，`LibraryComponent.name/.path` 对变体头组件赋值静默无效 → 以「14 个 round-1 legacy 组件引用数 = 0 + Notes 清单」作为替代验收依据。
3. **AI 「解析」按钮的闪光装饰图标未补**（Owner 决策允许保留为装饰，本轮未新增图形资产）。
4. **微信 / 支付宝图标为抽象近似**，非真实品牌 logo；「生活用品」用书本图标、「教育」用学士帽图标，与参考图语义为**近似**。
5. **环图 / 环形进度依赖 SVG 导入绕行方案**（`createShapeFromSvg`，非原生 Path；容器为新建 board）——原因是 `Path.content` 不可写、SVG 产物不可重挂载。
6. **Home 默认态第 4/5 条流水行位于画板下边界之外**（滚动内容），依赖 `clipContent = true` 裁切，等价 Android ScrollView 语义 → 属设计记录，非缺陷。
7. **首页 Light 曾登记「画板外左上角彩虹弧形残留」**：该项位于**画板之外**，逐板 PNG 导出**无法覆盖**，本轮导出无法证实或证伪；**保留登记**。

### C9. 已知 Penpot 技术限制（影响可维护性，非视觉缺陷）

1. `Path.content` 不可写（无法用 PathCommand 画圆弧 / 扇形）。
2. `createShapeFromSvg()` 产物不可重挂载（须「同一次执行内新建容器 board」绕行）。
3. 跨页 `appendChild` 被禁止（Light/Dark 必须同页排列）。
4. `File.name` 对插件只读（文件名由 Owner 手动维护）。
5. `export_shape` 仅支持单画板（`shapeId: 'page'` 返回 500）。
6. 插件标签页会被浏览器冻结，冻结后单纯重试无效（须将 Penpot 标签页切到前台唤醒）。
7. `delete + clone` 整行重建在跨会话中不可靠 → Light/Dark 同步改用「同一映射就地套用」。

---

## D. Android 审查依据（实际存在，已逐一存在性实测）

> 完整清单（含字节数、存在性标记）见 `reference/android-ui-evidence-files.txt`：**41 / 41 存在，0 缺失**。
> 以下路径均相对仓库根目录 `bookkeeper/`。

### D1. 页面布局（`android/app/src/main/res/layout/`）

`activity_home.xml` · `activity_home_modules.xml` · `activity_ledger_list.xml` · `activity_ask.xml` · `activity_ai_entry.xml` · `activity_profile.xml` · `activity_manual_entry.xml` · `activity_import.xml` · `activity_report.xml` · `activity_budget.xml` · `activity_main.xml` · `activity_settings.xml` · `activity_import_export.xml` · `activity_security.xml`

### D2. 页面实现（`android/app/src/main/java/com/bookkeeper/app/ui/`）

`HomeActivity.kt` · `HomeModulesActivity.kt` · `LedgerListActivity.kt` · `AskActivity.kt` · `AiEntryActivity.kt` · `ProfileActivity.kt` · `ManualEntryActivity.kt` · `ImportActivity.kt` · `ReportActivity.kt` · `BudgetActivity.kt` · `SettingRows.kt` · `PieChartView.kt` · `TrendChartView.kt`

### D3. 领域 / 服务 / 偏好（`android/app/src/main/java/com/bookkeeper/app/`）

`core/category/CategoryCatalog.kt` · `core/category/CategorySeed.kt` · `core/importing/ImportService.kt` · `core/model/LedgerModels.kt` · `core/budget/BudgetService.kt` · `core/ask/AskService.kt` · `data/prefs/LocalPrefs.kt`

### D4. 资源与数据

`android/app/src/main/res/values/strings.xml` · `android/app/src/main/res/values/colors.xml` · `android/app/src/main/assets/builtin_rules.json`

### D5. UI 参考设计图（仓库根目录，4 张，与 `04 · Notes` ①②③④ 对应）

| 文件 | 备注（Notes 记录） |
|---|---|
| `ChatGPT Image 2026年9月17日 19_52_05.png` | ① 深色 8 屏 |
| `ChatGPT Image 2026年9月17日 20_11_56.png` | ② 浅色 2 屏（我的 / 我的二级页） |
| `ChatGPT Image 2026年9月18日 16_16_40.png` | ③ 浅色 8 屏 |
| `ChatGPT Image 2026年9月18日 21_14_20.png` | ④ 浅色 7 屏（**当前主版本**） |

---

## E. Reviewer 使用说明

### E1. 必须交叉核对的 5 类材料

| # | 材料 | 位置 | 用途 |
|---|---|---|---|
| 1 | **PNG / Contact Sheet** | `boards/`、`contact-sheets/` | 逐板视觉事实（唯一可直接观察的设计证据） |
| 2 | **Screen Manifest** | `UI2-SCREEN-MANIFEST.json` | 板名 / 坐标 / 尺寸 / 主题 / 状态 / Android 映射 |
| 3 | **`04 · Notes`** | `reference/penpot-04-notes-full.txt`（Penpot 全文只读抽取；原页面为 Penpot `04 · Notes · 差异与未确定项`） | Executor 记录的冲突、决策、差异、修正 |
| 4 | **`PROGRESS.md`** | 仓库根 `PROGRESS.md`（UI 2.0 唯一标题 `## UI 优化与润色（UI 2.0）`） | 各阶段执行记录与自述状态 |
| 5 | **Android 实现** | §D 清单（含 `strings.xml` / 布局 / Activity / Service / Model / Pref） | 判断「UI 是否与真实能力一致」的唯一标准 |

补充材料：`reference/penpot-structure-inventory.txt`（页面结构、68 个 Library Components 名称、82 个 Library Colors、14 个 Typography、关键画板金额抽检）。

### E2. 明确要求

1. **不要把 Executor 的 `PASS / CLOSED` 汇报当作验收依据**；`PROGRESS.md` 中的状态字段只用于定位阶段，不作为结论。
2. 对每个页面独立判断：
   - 页面是否**完整**（无因真机 viewport 造成的删减）；
   - **Light / Dark 结构是否一一对应**（板数 16 / 16，逐一配对检查）；
   - 文本、金额、类目名是否能在 Android 源码中找到依据（`strings.xml` / `CategorySeed.kt` / 各 Activity）；
   - 金额是否符合 Amount Spec（§B4）；
   - 是否出现**产品上不存在的语义**（例如搜索框、AI 自动入账、账号系统、日期选择器等）。
3. 对 §C 的每一条给出独立结论：**接受 / 需修复 / 需 Owner 决策**。
4. 若发现 §C 未登记的新问题，请在本次审查结论中新开条目，并注明证据来源（PNG 文件名 + Android 文件:行号）。

### E3. 本轮 Bundle 的边界（必须知晓）

- 本 Bundle **只做取证与整理**：未修改 Penpot 设计、未修改 Notes、未修改 Android、未修复任何 §C 事项。
- 本 Bundle **不进入下一阶段**，不代表 UI 2.0 已通过 Review。
- 生成过程未执行 `git add` / `commit` / `push`。

---

## F. Bundle 目录结构

```text
review/ui2-final/
├── UI2-FINAL-REVIEW-BUNDLE.md          ← 本文件（Reviewer 入口）
├── UI2-SCREEN-MANIFEST.json            ← 32 板机器可读清单
├── boards/                             ← 32 个 PNG（文件名 = 完整画板名）
├── contact-sheets/                     ← 11 张对照图
│   ├── all-light.png        （16 板，4×4）
│   ├── all-dark.png         （16 板，4×4）
│   ├── all-boards.png       （32 板，6×6）
│   ├── home.png             （6 板，3×2）
│   ├── ledger.png           （2 板，2×1）
│   ├── manual-entry.png     （4 板，2×2）
│   ├── bill-import.png      （8 板，4×2）
│   ├── month-report.png     （2 板，2×1）
│   ├── budget.png           （2 板，2×1）
│   ├── ai-entry.png         （6 板，3×2）
│   └── my.png               （2 板，2×1）
└── reference/
    ├── penpot-04-notes-full.txt         ← Penpot 04 · Notes 全文（140 个文本对象）
    ├── penpot-structure-inventory.txt   ← 页面结构 / 组件 / 颜色 / 字体 / 金额抽检
    ├── penpot-screens-raw.json          ← 32 板原始读取结果
    └── android-ui-evidence-files.txt    ← Android 依据文件存在性清单（41/41）
```

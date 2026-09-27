# Bookkeeper · UI 2.0 P4 独立审查报告

> **审查对象**：UI 2.0 **P4 · Home + Budget + Month Report 页面精修**（整批，10 板）
> **审查基线**：仓库 HEAD `1a272b608697fbdd225415d63d11da46c794b000`（`master`）；P4 Freeze 2026-09-24 12:46
> **审查时间**：2026-09-24 ｜ **审查者**：独立 Reviewer（无 Penpot 会话上下文）
>
> **未修改**任何既有文件：Penpot、Android / iOS / Web、数据库、`PROGRESS.md`、`Reviewer.md`、以及 `review/p0|p1|p2|ui2-p3|ui2-p3-fix-01|ui2-p4-0|ui2-p4` 内的**全部既有文件**。
> 本报告为**新增文件**（写入前已对 `review/ui2-p4/` 全部 74 个既有文件做 SHA-256 快照，写入后复核：0 改动、0 缺失，仅新增本文件）。
> **本审查不将 P4 标记为 PASS / CLOSED**；阶段是否收口由 Owner 决定。

---

## 1. Review Scope

### 1.1 实际检查的材料

| 类别 | 材料 |
|---|---|
| P4 Bundle | `P4-REVIEW-BUNDLE.md`、`P4-FREEZE.md`、`P4-MANIFEST.json`、`evidence/P4-PAGE-CHANGES.md`、`evidence/UI2-P4-KNOWN-ISSUES.md`、`evidence/PENPOT-LIVE-VERIFY-2026-09-24.{md,json}`、`evidence/PENPOT-BOARD-TEXT-FINGERPRINTS.json`、`evidence/board-fingerprint-compare.txt`、`evidence/boards/`（10）、`evidence/contact-sheets/`（4）、`evidence/logs/`（11）、`reference/REFERENCE-NOTES.md`、`reference/PREREQUISITE-P4-0.md`、`reference/android/`（23）、`reference/scripts/`（15） |
| 对照基线 | `review/ui2-p3/evidence/boards/`（32 板，P3 冻结）、`review/ui2-p3-fix-01/evidence/boards-after/`（12 板，P4 前最近状态） |
| Android 依据（仓库原文，非 Bundle 副本） | `HomeActivity.kt`、`BudgetActivity.kt`、`ReportActivity.kt`、`PieChartView.kt`、`activity_home.xml`、`activity_budget.xml`、`activity_report.xml`、`values/strings.xml`、`values/colors.xml`、`drawable/bg_*` |
| 历史记录 | `PROGRESS.md`（P4 节 / P4-0 节 / Owner Final Acceptance 节）、`Reviewer.md`（UI 2.0 节）、`review/ui2-p4-0/P4-0-REVIEW-REPORT.md`、`REVIEW-RULE.md` |

### 1.2 本次实际做的独立复算 / 比对

1. **逐文件 SHA-256 复算**：对 `P4-MANIFEST.json` 全部 72 项独立重算并与登记值比对。
2. **聚合 SHA-256 复算**：按 `P4-FREEZE.md` §2 **自述算法**复现，并另以 100+ 种参数组合（排序 / 分隔符 / 换行 / 大小写 / 路径前缀 / 是否含自引用）穷举反查实际所用规则。
3. **上游 Bundle 零变化复算**：独立重算 `p0`(19) / `p1`(33) / `p2`(23) / `ui2-p3`(102) / `ui2-p4-0`(10) 五包全部登记文件哈希。
4. **Android 副本比对**：`reference/android/` 23 个文件与仓库工作区原文**逐字节**比对。
5. **像素级差分（Reviewer 自行执行，未采信 Executor 日志）**：以 `Pillow` 直接读 PNG 像素，将 P4 的 10 板与 `ui2-p3-fix-01/evidence/boards-after/`（P4 前最近状态）、以及与 `ui2-p3`（P3 冻结）逐板求差，输出**逐行差分带 + bbox**，用于**隔离 P4 自身改动**并判定影响面。
6. **分区 ink-bbox 量测**：对月报标题 / 日期 chip、Home 头部等区域独立量测墨迹包围盒，比对 Light/Dark 与 P4 前后。
7. **渲染取色**：直接对导出 PNG 采样 `Budget` AI 卡（卡底 / 按钮底 / 文字色 / 按钮高度）。
8. **视觉复核**：逐张查看 4 张对照图 + 2 张 P3/fix-01 基线板 + 3 张高倍裁切（月报头部、Budget 预算设置卡、Budget 底部导航区）。
9. **Android 能力核对**：全仓 grep + 逐文件阅读，核对每条「Android 依据」声明。

### 1.3 本次**未**覆盖

- **未访问 Penpot**（无 MCP 会话）。因此**未**独立复核对象级结构 / 坐标 / 尺寸 / 越界 / 同级重叠 / Token 与 Component 引用，**未**独立复算 32 板文本指纹。
- 未重审 P3 / P4-0（P3 已 Owner 收口；P4-0 另有独立报告）。本次仅核对「冻结证据未变」。
- 未重跑 Android 构建 / 测试（本批为设计侧批次）。
- 未读 `04 · Notes` 的 P4 章节内容（位于 Penpot 内，仓库无该内容副本）。

---

## 2. Verified

以下均由本次审查**独立复算、独立比对或直接目视**确认。

### 2.1 证据完整性与边界（全部通过）

| # | 事实 | 我的独立验证 |
|---|---|---|
| V1 | P4 Bundle 登记 **72** 项，实际文件 **74**（= 72 + 2 自引用） | `find` 清点 ✅ |
| V2 | **72/72 逐文件 SHA-256 与登记值一致；0 缺失、0 变化** | 独立重算 ✅ |
| V3 | **上游五包零变化**：`p0` 19/19、`p1` 33/33、`p2` 23/23、`ui2-p3` **102/102**、`ui2-p4-0` 10/10 全部一致 | 独立重算 ✅ |
| V4 | `reference/android/` **23/23 与仓库工作区原文逐字节相同** | 逐字节比对 ✅ |
| V5 | **Android 未被本轮修改**：`git status` 无 `android/` / `data/` / `dist/` 改动 | ✅ |
| V6 | **未执行 add / commit / push**：HEAD 仍为 `1a272b6`，工作区仍为 15 项未提交变更（与 Freeze 记录一致） | ✅ |
| V7 | 10 板导出**全部 390×784** | `Pillow` 读尺寸 ✅ |
| V8 | **P4 改动影响面受控**：P4 vs fix-01 的逐行差分带**全部落在 x∈[20,370]**（内容区），**未触及左右页边距、状态栏、底部导航外框** | 像素差分 ✅ |
| V9 | **Home 头部在 6 板上整体上移 1px，Light/Dark 完全对称**（ink 计数逐一相等：1797 / 1760） | ink-bbox 量测 ✅ |

### 2.2 页面职责与结构（对应用户重点 1–4）

| # | 事实 | 我的独立验证 |
|---|---|---|
| V10 | **Home Hero 去重成立**：Hero 内仅 `当前余额` + `¥12,480` + `调整余额`；P4 前的「本月支出 ¥3,520」「预算剩余 ¥4,480」**确已消失** | 目视 P4 板 + 对照 fix-01 基线板 ✅ |
| V11 | **Home 支出环图存在且算术正确**：环图中心 + 图例 `¥1,197 / ¥528 / ¥492 / ¥316 / ¥987`，**合计 = 3,520** ✅；占比 34/15/14/9/28% 与金额逐一自洽（1197/3520=34.0%、528/3520=15.0%、492/3520=14.0%、316/3520=9.0%、987/3520=28.0%） | 目视 + 独立计算 ✅ |
| V12 | **总预算与专项预算口径自洽**：`3,520 + 4,480 = 8,000` ✅；`3,520 ÷ 8,000 = 44.0%` ✅；餐饮 `420/800 = 52.5%≈53%` ✅；游戏 `60/60 = 100%` ✅ | 独立计算 ✅ |
| V13 | **未设置预算不展示成立**：Budget 板 `未设置 = 0`、`添加预算 = 0`；「生活用品」整行已消失，专项预算仅 2 行（餐饮 / 游戏） | 目视 + 文本扫描交叉 ✅ |
| V14 | **Budget 结构成立**：顶部总预算卡（`¥8,000` + 已用/剩余/使用率三列 + 横向进度条）→ 专项预算（2 行）→ 预算设置卡 → AI 建议卡 | 目视 ✅ |
| V15 | **Budget「真实预算设置能力」成立**：`总预算（元，最多两位小数）` + `保存总预算` + 类目 spinner（餐饮）+ `分类预算（元）` + `保存分类预算` **与 Android `budget_total_hint` / `budget_save_total` / `budget_save_category` / `budget_category_hint` 语义与文案对应** | 目视 + `strings.xml:165/167/170/181` 逐字比对 ✅ |
| V16 | **Budget AI 卡 = Android 真实初始态（F2 落实）**：无标题、无「已生成建议」；通栏按钮 + 空文本位 + 两行隐私说明；文本扫描 `较上月增加` = 0 | 目视 + 文本扫描交叉 ✅ |
| V17 | **Month Report 仅保留支出分析**：仅 `支出` 单一分段；**无** `收入` / `总览`；**无** 预算进度条 / `预算使用 44%` / `¥3,520 / ¥8,000` 对；保留 支出摘要 + ↓12% + 分类环图 + 近 12 个月趋势 | 目视 P4 板 + 对照 fix-01 基线板 ✅ |
| V18 | **Month Report 的环图与趋势图有 Android 实现**：`ReportActivity` 使用 `PieChartView`（`report_pie`）与 `TrendChartView`（`report_trend`） | `ReportActivity.kt:49/51/74/229`、`activity_report.xml:134` ✅ |
| V19 | **Home chevron 依据成立**：`home_block_month_expense` **无** `setOnClickListener`，`home_block_budget` **有** → 「支出卡无 chevron、预算卡有 chevron」与 Android 一致 | `HomeActivity.kt:96/102/118`、`activity_home.xml:178/252` ✅ |
| V20 | **Home 分类预算明细有 Android 实现**：`home_budget_categories`（`CATEGORY_ROWS=3`，无数据 `GONE`）→ P4 新增的「餐饮 / 游戏」两行有依据 | `HomeActivity.kt:109/273-325` ✅ |

### 2.3 F1 保真度落实（像素级独立验证）

**P4-0 的 F1（按钮样式对齐 `UiSecondaryButton`）与 F2（AI 卡真实初始态）已在渲染层落实** —— 我直接对 `预算 Budget · Light/Dark` 导出 PNG 采样：

| 属性 | Light 实测 | Dark 实测 | Android 依据 | 判定 |
|---|---|---|---|---|
| AI 卡底色 | **`#DBEFE2`** | **`#1C3126`** | `bg_budget_card` = `primary_container` | ✅ |
| 按钮底色 | **`#EDF1EE`** | **`#262B28`** | `bg_button_secondary` → `surface_variant` | ✅ |
| 按钮文字色 | **`#1F2328`** | **`#E8EAED`** | `@color/ink` | ✅ |
| 按钮纵向跨度 | y **594–641**（= 48px） | 同左 | `UiSecondaryButton` = `match_parent` × 48dp | ✅ |

> 说明：P4-0 的 F1 曾指出「Penpot 用 `surface` 白底、13px、无 bold」；本次实测确认**已改为 `surface_variant` + 48 高**，F1 落实成立。

### 2.4 与 P3 / P4-0 的边界关系

| # | 事实 | 我的独立验证 |
|---|---|---|
| V21 | `review/ui2-p3` **102/102** SHA-256 一致（0 changed / 0 missing）→ **P4 未误改 P3 冻结内容** | ✅ |
| V22 | `review/p0|p1|p2` 19/33/23 全部一致 → 未误改 | ✅ |
| V23 | `review/ui2-p4-0` **10/10** 一致 → 未误改 | ✅ |
| V24 | `ui2-p3-fix-01` 27 文件 mtime 仍为 2026-09-23 17:52–17:57，未被本轮触碰 | mtime 复核 ✅ |
| V25 | **P4 未越界修改 22 板中的任何一板**（见 §4 证据缺口 G2 —— 该结论目前**仅有文本指纹证据**，非像素证据） | 部分验证 ⚠️ |
| V26 | P4 的修复动作（`+ 添加预算` 删除、`生活用品 未设置` 删除、AI 虚构建议删除、月报预算语义移除）**均落在 10 板之内**，未波及其它板 | 像素差分 + 目视 ✅ |

---

## 3. Findings

Severity：**Blocker / Major / Minor / Observation**。

---

### F1 · **Major** · Home「本月支出」分类环图 + 5 行图例在 Android 无对应实现，且未登记

**现象**
P4 在 Home「本月支出」卡新增 **120×120 支出分类环图 + 5 行分类图例**（餐饮 `¥1,197` / 交通 `¥528` / 购物 `¥492` / 日用 `¥316` / 其他 `¥987`，含 34/15/14/9/28%）。

**证据**

| 项 | 事实 | 来源 |
|---|---|---|
| Android Home 模块 2 的真实内容 | 仅 `本月支出` 标题 + 金额（28sp bold）+ `本月累计（1 日至今）` + **条件性**的 `预算使用 x%` + 横向进度条 + `支出 / 预算` 对 | `activity_home.xml:178–247`；`HomeActivity.kt:96–101`、`204–232` |
| **Android Home 无任何图表** | 全文件 grep `Chart` / `chart` / `donut` / `环图` 于 `HomeActivity.kt` **零命中**；`activity_home.xml` 无任何图表控件 | ✅ |
| `PieChartView` 的唯一使用点 | **仅 `ReportActivity`**（`ReportActivity.kt:49`、`activity_report.xml:134`）—— **Home 不使用** | ✅ |
| 该环图为 **P4 新引入** | P4 前（fix-01 基线）Home「本月支出」卡为 `¥3,520` + `本月累计（1 日至今）` + `预算使用 44%` + 进度条，**无环图** | 目视 `ui2-p3-fix-01/evidence/boards-after/首页 Home · 默认 · Light` ✅ |
| **未登记** | `UI2-P4-KNOWN-ISSUES.md` 的 N-P4-1～6 **均未包含此项**；N-P4-1/2/3 登记的是比它更轻的版式与文案差异 | ✅ |

**对 P4 的影响**

- 该环图所呈现的**数据是真实且可计算的**（分类支出明细由 `ReportService` 提供，`ReportActivity` 已在用），因此**不是虚构数据**；
- 但它是 **Android Home 当前不具备的呈现能力**。P4 把已在月报验证过的组件**搬到了一个 Android 尚未实现的页面位置上**。
- 与本项目既有处理口径的对照：A2「首页搜索入口」因 Android 无 DAO 能力而**不实现**；A5「一键识别」因语义虚假而**删除**。本项属同类「UI 先于实现」，但**未按同类口径登记**。
- 另需注意：P4 同时从 Home 模块 2 **移除了** Android 真实存在的 `预算使用 x%` + 进度条 + `支出/预算` 对（与 Owner「去重」意图一致，但属**偏离 Android 现状**的改动）。

→ **不构成 Blocker**（数据真实、结构正确、不影响其它板）。但**必须由 Owner 裁决**其定位（见 D1）。

---

### F2 · **Minor** · Budget 分区标题「专项预算」偏离 Android，且与 Home 板自相矛盾

**证据**

| 位置 | 文本 | 依据 |
|---|---|---|
| Penpot `预算 Budget`（P4 后） | **「专项预算」** | 目视 P4 板 ✅ |
| Penpot `预算 Budget`（P4 前） | 「分类预算」 | 目视 fix-01 基线板 ✅ → **P4 引入的改名** |
| Penpot `首页 Home`（P4 后） | **「分类预算」** | 目视 P4 板 ✅ |
| Android `budget_categories_title` | **「分类预算：」** | `strings.xml:175` ✅ |
| Android `home_budget_categories_title` | 「分类预算」 | `strings.xml:71` ✅ |

**对 P4 的影响**
同一设计系统的两张板使用了**两个不同名称**指代同一业务对象（已设置预算的类别集合），且 Budget 板的名称与 Android 字符串不一致、与 Home 板也不一致。
`P4-PAGE-CHANGES.md` §2.1 将其记录为改动，但 §2.3「Android 依据」**未给出该改名的依据**。
→ **不阻断**（属命名一致性问题，不影响结构 / 数据）。需 Owner 裁决（D2）。

---

### F3 · **Minor** · Budget 顶卡统计措辞与 Android 口径不符，且 N-P4-2 仅登记了 Home

**证据**

| Penpot P4（Budget 顶卡三列） | Android 对应字符串 | 差异 |
|---|---|---|
| 「已用 `¥3,520`」 | `budget_total_line` = 「**已支出** `%2$s`」 | 措辞不同 |
| 「剩余 `¥4,480`」 | Budget hero 实际使用 `home_budget_left_label` = 「**还能花**」 | 措辞不同 |
| 「使用率 `44%`」 | 「使用率 `%4$s`」 | ✅ 一致 |

- 来源：`strings.xml:173`（`budget_total_line`）、`strings.xml:61`（`home_budget_left_label`）、`BudgetActivity.kt:190`（hero 左侧用 `home_budget_left_label`）。
- `UI2-P4-KNOWN-ISSUES.md` **N-P4-2 只登记了 Home 板的「剩余」vs「还能花」**；**Budget 板存在同类问题但未登记**，「已用」vs「已支出」**两板均未登记**。
- 注：`已用` 与 `剩余` 在 P4 **之前**的 Budget 板中已存在（P4 前为「已用 44%」+「¥3,520 / ¥8,000」），故**措辞本身非 P4 首创**；但 P4 将其**重绘为三列统计并放大为主口径**，偏离了 Android 的「已支出 / 还能花 / 使用率」措辞。

→ **不阻断**。需 Owner 裁决是否统一到 Android 口径（D3）。

---

### F4 · **Minor** · 聚合 SHA-256 按其自述算法**不可复现**

**证据**

`P4-FREEZE.md` §2 自述算法：

> 相对路径 **Ordinal 升序** → 逐项拼接 `path:SHA256(大写)` → 无分隔符连接 → 对 UTF-8 字节求 SHA-256

按该规则复算得 `F149297A378F9CC5F985CB23340C96C188DD0686FB3B0E91B285FFBA56A26534`，
而登记值为 `8A74626B5AFAF448FA527A8C5E29515F0DE617DB4E1D4EE15F9126BC09E83A15` —— **不相等**。

我以 100+ 种参数组合穷举反查（排序方式 / 分隔符 `:`·``·`|`·` ` / 换行 `""`·`\n`·`\r\n` / 大小写 / 路径前缀与反斜杠 / 是否含自引用文件 / 是否含 `sizeBytes`），**唯一能复现登记值的规则**是：

> **按 `P4-MANIFEST.json` 中 `files` 数组的原始顺序**（**不是**路径 Ordinal 升序）→ `path:SHA256(大写)` → 无分隔符连接。

即：**实际使用的排序与原文档自述的排序不一致**。附带佐证：`files[0]` 为 `evidence/board-fingerprint-compare.txt`，而 Ordinal 升序下首位应为 `evidence/P4-PAGE-CHANGES.md`（`P` = U+0050 < `b` = U+0062）。

**对 P4 的影响**
- **不影响证据完整性** —— 完整性判据是**逐文件 SHA-256**，而该部分 **72/72 全部通过**（V2）；
- 但**按文档无法复现聚合值**，第三方依据 `P4-FREEZE.md` 复算会得到不一致结果，属**可追溯性缺陷**。
- 交叉印证：`P4-0-MANIFEST.json` 的聚合值在 `":" + "\n"`（换行连接）规则下可复现，与 P4 规则**不同** —— 印证 `P4-FREEZE.md` §2 已自陈的「跨 Bundle 聚合值算法不一致、不作比较」。

→ **不阻断**。建议修正 `P4-FREEZE.md` §2 的算法描述（或改按文档规则重算）。（D5）

---

### F5 · **Minor** · Home「最近流水」首屏可见条数由 **2 → 0**，退化幅度未被点明

**证据**

| 时点 | 最近流水行 y 坐标 | 底部导航 | 首屏可见条数 |
|---|---|---|---|
| P4 前（fix-01） | 576 / 636 / 720 / 780 / 840 | y=712–784 | **2 条可见**（午餐、地铁） |
| P4 后 | **728 / 788 / 868 / 928 / 988** | y=712–784 | **0 条可见**（仅「最近」标题） |

- P4 后行位来自 `PENPOT-LIVE-VERIFY-2026-09-24.md` §3/§6；我以像素采样独立确认：`首页 Home · 默认 · Light` 在 y=676–711 之间仅见「最近 / 查看全部」标题，y≥712 即为导航栏（x=195 起点 y=720 起为 `#2A805C` 的「记」FAB）。
- P4 前 2 条可见由我目视 fix-01 基线板确认（`午餐 - ¥28`、`地铁 - ¥6` 位于导航之上）。

**对 P4 的影响**
Owner 既有裁决为「**不要求**首屏无需滚动即可看到全部 5 条；5 条**实际存在**即可」—— 按字面 **P4 合规**（5 条确实存在，`RECENT_COUNT = 5`，`HomeActivity.kt:485`）。
但该裁决并未授权把可见性降为 **0 条**；P4 因新增环图与分类预算行使上方卡片变高，**实际把首屏可见流水从 2 条压到 0 条**。
`N-P4-5` 已**如实登记**（「视口内仅见『最近』标题」），但**未点明「由 2 条退化为 0 条」这一与 P4 前的对比**。

→ **不阻断**（已登记且符合裁决字面）。建议 Owner 确认该退化是否可接受（D4）。

---

### F6 · **Minor** ·「修改前」基线引用不精确（月报预算行）

`P4-PAGE-CHANGES.md` §3 记「修改前」为 `预算使用 43%`，但 P4 的直接前一状态（P3 修复批次 01 复审后）该行**已是 `预算使用 44%`**（K5 修复：`43% → 44%`，见 `ui2-p3-fix-01/CHANGES.md` 第 4 项）。
我目视 fix-01 基线板确认其显示为「预算使用 44%」。

**对 P4 的影响**
属**文档基线引用不精确**（引用了更早的 P3 冻结时点而非 P4 前一状态），不影响结论 —— 该行在 P4 中**整体被移除**，前后值均已不再存在。建议后续文档统一以「P4 前一状态」为「修改前」口径。（D5）

---

### F7 · **Observation** · Budget 分类行「环形进度」在 Android 无对应实现（**继承自 P3，非 P4 引入**）

- Penpot Budget 专项预算行 = **环形进度**（餐饮 53% / 游戏 100%）+ 横向进度条 + `¥420 / ¥800`。
- Android `BudgetActivity.categoryRow()` 的类目行 = **类目名 + 使用率 + 金额明细 + 横向进度条**，其 docstring 原文即「每行 = 类目名 + 使用率 + 金额明细 + **进度条**」（`BudgetActivity.kt:225–228`）—— **无环形进度**。
- 全仓 `res/layout/` grep `ring` / `circular` / `arc` **无任何环形进度控件**（命中的均为 `@string` 中的 "ring" 子串）。
- **归属**：该环在 **P4 前已存在**（fix-01 基线板已有「餐饮 53%」「游戏 100%」环）→ **继承自 P3，P4 未新引入**；P4 的实际改动是把 游戏 100% 的环由 danger 色改为 primary 色（`N-P4-4`，与 Android `over = spent > budget` 严格大于语义一致 ✅ **该更正正确**）。
- 按 `REVIEW-RULE.md` §4，**报告但不因此展开 P3 历史审查**；且 P3 已由 Owner 收口。

→ **不阻断**，登记供 Owner 知晓（D1 可与 F1 合并考虑）。

---

### F8 · **Observation** · 「其它 22 板未受影响」仅有**文本指纹**证据

Bundle 对「22 板未受影响」的依据是 32 板**文本指纹**比对（`board-fingerprint-compare.txt`：same=20 / changed=12 / notfound=0）。
该方法**只覆盖文本**：对**几何 / 颜色 / 组件引用 / 图层结构**的变化**不可见**。

且 `review/ui2-p4/` 内**没有其它 22 板的导出物** —— 因此 P4 证据包内**不存在可用于像素级比对的「22 板当前状态」产物**。
我确实确认了 20 板中与 fix-01 重叠之外的部分无独立导出可查（见 G2）。

→ **不阻断**（既有的完整三包哈希未变、且 P4 的 Penpot 写入动作范围在脚本日志中未涉及其它板）。**属证据缺口**。

---

### F9 · **Observation** · `04 · Notes` 的 P4 章节内容不可独立复核

Bundle 声明 `04 · Notes` 已追加「UI 2.0 · P4」章节与「修正记录 · P4 Budget 保真度」（板高 6299 → 7701）。
仓库内**仅有操作日志**（`log-p4h-notes-append.txt`：`added: 25`；`log-p4j-notes-grow.txt`：`7436 → 7701`；`log-p4k-notes-correction.txt`：`added: 5, startY: 7456`），**无 Notes 内容副本**。
我确认这些日志**能证明「追加动作发生过及其规模」**，但**不能证明追加的内容是什么**。

→ **不阻断**。属证据缺口。

---

### F10 · **Observation** · `PROGRESS.md` 未同步本次 Freeze 状态

- `PROGRESS.md` mtime 为 **2026-09-24 10:48**，其 P4 节标题与状态行仍为「**执行完成；未 Freeze、未送 Reviewer**」（`PROGRESS.md:2259`、`:2319`）。
- 而 P4 Freeze 发生于 **2026-09-24 12:46**。
- `P4-FREEZE.md` §1 与 `P4-REVIEW-BUNDLE.md` §2.5 均声明「**本次 Freeze 未修改任何 PROGRESS 内容**」—— 即该不一致**是 Freeze 有意不改 PROGRESS 的结果**，而非矛盾陈述。

**影响**：阶段状态记录**已过期** —— 后续读者只看 `PROGRESS.md` 会认为 P4 尚未 Freeze。
按项目「append-only、不改写历史」惯例，应由 Executor/Owner 以**追加**方式补一行状态更新。（D5）

→ **不阻断**。

---

### F11 · **Observation** · Home 头部区块相对 P4 前整体上移 1px（未登记）

6 张 Home 板（3 态 × L/D）的头部区域墨迹包围盒由 fix-01 的 `y=57` 变为 P4 的 `y=56`，**墨迹像素数完全相同**（1797 / 1760），**Light/Dark 对称**。
该 1px 位移在 `P4-PAGE-CHANGES.md` 中**未登记**。

→ **不阻断**（纯像素级重排，无内容变化；L/D 对称说明成对施加，非单侧漂移）。

---

### 3.1 Findings 汇总

| ID | Severity | 一句话 |
|---|---|---|
| **F1** | **Major** | Home 支出分类环图 + 5 行图例在 Android **无对应实现**，且**未登记** |
| F2 | Minor | Budget 分区标题「专项预算」偏离 Android「分类预算：」，并与 Home 板「分类预算」自相矛盾（P4 引入） |
| F3 | Minor | Budget 顶卡「已用 / 剩余」与 Android「已支出 / 还能花」不符；N-P4-2 仅登记 Home |
| F4 | Minor | 聚合 SHA-256 按 `P4-FREEZE.md` 自述算法**不可复现**（实际用 manifest 数组序） |
| F5 | Minor | Home 最近流水首屏可见数 **2 → 0**，退化幅度未点明（N-P4-5 仅记「仅见标题」） |
| F6 | Minor | 「修改前」基线引用不精确（月报预算行 fix-01 时点已是 44%，文档写 43%） |
| F7 | Observation | Budget 分类「环形进度」无 Android 对应（**继承自 P3**，非 P4 引入；P4 的 100% 配色更正 ✅ 正确） |
| F8 | Observation | 「22 板未受影响」仅有文本指纹证据（文本指纹不含几何 / 颜色） |
| F9 | Observation | `04 · Notes` P4 章节内容不可独立复核（仅有操作日志） |
| F10 | Observation | `PROGRESS.md` 未同步 Freeze 状态（仍写「未 Freeze、未送 Reviewer」） |
| F11 | Observation | Home 头部相对 P4 前整体上移 1px（未登记） |

**计数：Blocker 0 ｜ Major 1 ｜ Minor 5 ｜ Observation 5**

---

## 4. Evidence Gaps

| # | 缺口 | 定性 |
|---|---|---|
| G1 | **无 Penpot 现场访问** → 未能独立复核对象级结构 / 坐标 / 尺寸 / 层级 / **越界** / **同级重叠** / Token 与 Component 引用；亦无法独立复算 32 板文本指纹。Bundle 的 §3「可视区内越界 0」、§5「零新增 Token / Component」、§2「Light/Dark 逐对象差异 0 / 2」**均只有 Executor 自算证据** | **本次已部分弥补**：以像素差分确认 P4 改动落在 x∈[20,370] 且未触及状态栏 / 导航外框（V8）；以渲染取色确认 AI 卡样式（V 表 §2.3）；以目视确认无肉眼可见重叠 / 截断。**但仍无法对象级复核** |
| G2 | **其它 22 板无导出物** → 「22 板未受影响」仅有文本指纹证据，且文本指纹**不含几何 / 颜色** | **保留**（F8） |
| G3 | **`04 · Notes` 内容不可读** → 仅有操作规模日志 | **保留**（F9） |
| G4 | **Penpot 文件不在版本控制内** | **可接受** —— 与 P0–P4-0 既有口径一致 |
| G5 | **无 Android 构建 / 测试证据** | **可接受** —— P4 为设计侧批次；Android 侧证据属 `review/p0|p1|p2` |
| G6 | **`PROGRESS.md` / `Reviewer.md` 为未提交工作区改动**，且两份 UI 2.0 任务书**未被 git 跟踪** → 「冻结时点的文档内容」无 git 版本可比对 | **可接受（K10）** —— Bundle 以工作区快照 + 逐文件哈希留证 |
| G7 | **`ui2-p3-fix-01` 无 MANIFEST**（K11） | **非阻断** —— 我已以 mtime 独立佐证其未被本轮触碰（V24） |

**关键判断**：以上缺口**均不足以推翻本次结论**。G1 是最大缺口，但已由像素级差分、渲染取色与目视复核**实质弥补到「渲染层」**；未弥补的是**对象层**（越界 / 重叠 / Token 引用）。
按 `REVIEW-RULE.md` §10，**未验证即写未验证** —— §2 各条已逐一标注验证方式，未标记者即为未验证。

---

## 5. Boundary Check

| # | 边界要求 | 判定 | 依据 |
|---|---|---|---|
| B1 | **不重开 / 不误改 P3** | ✅ **未越界** | `review/ui2-p3` 102/102 SHA-256 一致（V21）；P4 改动全部落在 10 板内（V26） |
| B2 | **不误改 P0–P2** | ✅ **未越界** | p0 19/19、p1 33/33、p2 23/23 一致（V22） |
| B3 | **不误改 P4-0** | ✅ **未越界** | `ui2-p4-0` 10/10 一致（V23） |
| B4 | **不修改 Android / iOS / Web / 数据库** | ✅ **未越界** | `reference/android/` 23/23 与仓库逐字节相同（V4）；`git status` 无 `android/` / `data/` / `dist/`（V5） |
| B5 | **不修改 `PROGRESS.md` / `Reviewer.md`（本次 Freeze）** | ✅ **符合** | Bundle §2.5 声明 + `PROGRESS.md` mtime 10:48 早于 Freeze 12:46；`Reviewer.md` mtime 2026-09-23（未受影响） |
| B6 | **不执行 add / commit / push** | ✅ **符合** | HEAD 仍 `1a272b6`；工作区仍 15 项未提交（V6） |
| B7 | **未进入下一阶段** | ✅ **符合** | Bundle 无下一阶段产物 |
| B8 | **未新增 Token / Component** | ⚠️ **无法独立验证** | 无 Penpot 访问（G1）；现有证据为 Executor 自算 |
| B9 | **只审 P4 整批、未拆分子阶段** | ✅ **符合** | 本报告按 10 板整批审查，未设子阶段结论 |
| B10 | **未替 Owner 决定** | ✅ **符合** | 全部待决项列入 §6，Reviewer 不代选；未标记 PASS / CLOSED |

**结论：P4 未发现任何越界行为。**

---

## 6. Owner Decisions

**D1 · F1 / F7 —— Home 支出分类环图（及 Budget 分类环）与 Android 能力的关系如何处理？**
Home 环图在 Android **无对应实现**（`PieChartView` 仅用于月报）；Budget 分类环同样无对应实现（但**继承自 P3**，P3 已收口）。可选：
- 方案 A：接受为 **Owner 指定的前瞻设计**，登记为「Android 待实现」并明确归属阶段（如后续 Android UI 迭代）；
- 方案 B：P4 内**最小修复** —— 移除 Home 环图与 5 行图例，回到 Android 真实的「金额 + 本月累计 +（条件）预算使用条」；
- 方案 C：保留设计但**补齐登记**（加入 `UI2-P4-KNOWN-ISSUES.md` 的 N-P4 表），本轮不改图；
- 方案 D：其它。
> Reviewer 不代选。**注**：方案 B 会使 Home 失去「支出分布」信息，与 Owner P4 指令中的「支出分布」定位可能存在冲突 —— 故本项**必须由 Owner 明确**。

**D2 · F2 —— Budget 分区标题「专项预算」是否保留？**
Android 为「分类预算：」，Home 板为「分类预算」。可选：回改为「分类预算」以对齐 Android 与 Home；或接受「专项预算」并同步 Android 字符串（属 Android 改动，需另立任务）。

**D3 · F3 —— Budget 顶卡措辞是否统一到 Android 口径？**
Penpot「已用 / 剩余」vs Android「已支出 / 还能花」。与 N-P4-2（Home「剩余」vs「还能花」）属同类问题，建议合并裁决。

**D4 · F5 —— Home 首屏「最近流水」可见 0 条是否可接受？**
P4 前可见 2 条，P4 后 0 条。Owner 既有裁决只要求「5 条存在」，但未明确「可见下限」。若要求至少可见 N 条，则需压缩版式（超出 P4「不重设计」边界）。

**D5 · F4 / F6 / F9 / F10 —— 记录与治理动作是否推进？**
- F4：修正 `P4-FREEZE.md` §2 的聚合算法描述（或按描述重算），使第三方可复现；
- F6：统一「修改前」基线口径为「P4 前一状态」；
- F9：将 `04 · Notes` 的 P4 章节文本留一份入仓（否则内容不可复核）；
- F10：以**追加**方式在 `PROGRESS.md` 补一行 P4 状态更新（Freeze 已于 2026-09-24 12:46 完成）；
- 以及既有 K10（UI 2.0 记录 / 任务书 / `review/*` 未纳入 git）、K11（`ui2-p3-fix-01` 补 MANIFEST）。

**D6 · P4 的收口形式。**
本报告**不将 P4 标记为 PASS / CLOSED**。是否收口、以何判据（是否需要为 P4 单独立验收条款）、以及 P4 与 P4-0 的收口关系（P4-0 的 D5 亦未决），由 Owner 决定。

---

## 7. Review Conclusion

### 7.1 直接回答用户的 10 项重点

| # | 重点 | 结论 |
|---|---|---|
| 1 | Home / Budget / Month Report 职责是否真正分开 | ✅ **是** —— Home = 状态 + 支出分布 + 预算摘要；Budget = 预算管理与设置；Month Report = 纯消费分析（预算语义已整体移除）。三者不再重复（V10 / V14 / V17） |
| 2 | Home：Hero 去重 / 支出环图 / 总预算与专项预算 / 未设置不展示 | ⚠️ **Hero 去重 ✅、总预算与专项预算 ✅、未设置不展示 ✅**；**支出环图算术正确但 Android 无实现**（F1） |
| 3 | Budget：结构 / 环形+横向进度 / 真实设置能力 / AI 初始态 | ✅ 结构 ✅、**横向进度 ✅ 而环形进度无 Android 依据（F7，继承自 P3）**、真实设置能力 ✅、**AI 初始态与 Android 一致 ✅（像素级验证）** |
| 4 | Month Report：仅支出分析 / 彻底删除收入·总览·预算语义 | ✅ **全部成立**（V17；文本扫描 `收入` = 0、`总览` = 0） |
| 5 | Canonical Snapshot / Amount Spec 是否全局一致 | ✅ **一致** —— `¥12,480 / ¥3,520 / ¥8,000 / ¥4,480 / 44%` 自洽；分类合计 = 3,520；`¥` 后无空格、千分位、整数不带 `.00`（V11 / V12） |
| 6 | Light / Dark 结构是否一致 | ✅ **一致性成立** —— 目视 5 对板结构完全对应；渲染层仅见 1px 级文字栅格差异（V9 / F11）；**对象级差异 0/2 为 Executor 自算，未能独立复核**（G1） |
| 7 | Android 能力是否被 UI 虚构或夸大 | ⚠️ **未发现「虚构已发生行为」**（AI 卡的虚构建议已删除、`搜索`/`一键识别`/`较上月增加 18%` = 0、`未设置`/`添加预算` = 0）；**但发现 1 项 Major：Home 支出环图为 Android 未实现的呈现能力且未登记**（F1），另有 Budget 环形进度无对应（F7，继承自 P3） |
| 8 | N-P4-1～6 与 K2/K3/K6–K11 是否需重新定性 | ✅ **不需要升级** —— 逐条复核后，N-P4-1/2/3/4/5/6 与 K2/K6/K7/K8/K9/K10/K11 均维持**非阻断**；K3 维持「Android 侧」归属。**唯一需要新增登记的是 F1**（现不在 N-P4 表内） |
| 9 | 视觉检查：overflow / overlap / clipping / 对齐 / 间距 / 文本 / 图表 | ⚠️ **渲染层未见异常** —— 无肉眼可见越界 / 重叠 / 文本截断；内容均在 x∈[20,370]；**clipping 存在且为有意**（Home 最近流水被 `clipContent` 裁切，F5）。**对象层越界 / 重叠未能独立复核**（G1） |
| 10 | 是否存在越界或误改 P3 内容 | ✅ **均无** —— §5 B1–B10；P3/P0–P2/P4-0 全部哈希零变化 |

### 7.2 是否存在 Blocker / Major

- **Blocker：0** —— 无阻断项。P4 声明的四项交付（Home 精修 / Budget 精修 / Month Report 精修 / 记录更新）**均真实存在且逐项可验证**；无数据错误；未误改任何冻结证据。
- **Major：1** —— **F1（Home 支出分类环图无 Android 对应实现且未登记）**。该问题**不否定 P4 的完成事实**，但属于「UI 呈现了 App 当前不具备的能力」，且**未按项目同类口径登记**，必须由 Owner 裁决。

### 7.3 是否满足 Reviewer 自身的通过条件

按 `REVIEW-RULE.md` §7：

- **不满足 Pass** —— Pass 要求「核心验收已满足、证据充分、**没有 P0/P1**」。本审查存在 **1 项 Major**（在 `REVIEW-RULE.md` §6 的对应关系中相当于「影响当前阶段验收的重要问题」），故**不能判 Pass**。
- **满足 Conditional Pass 的形态** —— 核心成果**真实存在**；无 Blocker；存在的问题**需要 Owner 裁决**（D1）或**属于最小修复 / 记录修正**（F2–F6）。按 §7，Conditional Pass 必须明确「条件是什么 / 谁决定 / 最小修复是什么 / 是否允许进入下一阶段」——
  - **条件**：D1（尤其 F1 的定位）须由 Owner 裁决；F2–F6 建议纳入最小修复或明确接受；
  - **谁决定**：Owner（D1–D6）；
  - **最小修复**：见 §6 各 D 项（移除环图属方案 B，非默认；不擅自执行）；
  - **是否允许进入下一阶段**：**由 Owner 决定**，Reviewer 不代判。
- **明确不成立 Fail** —— 无 P0/P1 级阻断，核心交付真实。

> **Reviewer 立场**：本报告**不将 P4 标记为 PASS / CLOSED**（见 §7.4）。是否接受 P4、以何判据，由 Owner 决定。

### 7.4 是否为 P4 标记 PASS / CLOSED

**否。** 按指示与本项目惯例：
- 本报告**只给出 Reviewer 审查结论**；
- **阶段是否收口、是否标记 PASS / CLOSED，由 Owner 决定**（见 D6）。

### 7.5 保留

- 本审查**只读**完成：**未修改** Penpot、Android / iOS / Web、数据库、`PROGRESS.md`、`Reviewer.md`、任务书、或任何既有 Freeze Bundle 内容；
  未修复任何 F 项；未进入下一阶段；未执行 `add` / `commit` / `push`。
- 本报告为 `review/ui2-p4/` 内的**新增文件**；写入前后已对既有 74 个文件做 SHA-256 快照比对，**确认 0 改动、0 缺失**。
- 本报告**未重审 P3 / P4-0**（其状态分别以 Owner Final Acceptance 节与 `P4-0-REVIEW-REPORT.md` 为准）。

---

## 附：审查方法说明

- 所有 Git / 文件系统操作均为**只读**（`git status` / `git rev-parse` / `stat` / `find` / `sha256sum`）。
- **逐文件 SHA-256、聚合 SHA-256、上游五包复算均由 Reviewer 自行执行**（Python `hashlib`），Bundle 内登记值**仅用于比对**，不作为结论来源。
- **像素级差分由 Reviewer 自行执行**（`Pillow` 逐像素比对 + 逐行差分带 + bbox），未采信 Executor 的 `log-p4*.txt` 结论；上述日志仅作为「Executor 声称改了什么」的证据引用。
- **渲染取色由 Reviewer 自行执行**（直接读 PNG 像素），用于独立验证 F1/F2 的样式落实，未采信 `PENPOT-LIVE-VERIFY` 的样式表。
- **Android 依据一律回到仓库原文**（非 Bundle 内的 `reference/android/` 副本）；副本仅用于确认「与原文一致」（V4）。
- 对每一条「已验证」声明，均已在 §2 标注对应的验证手段；**未标注者即为未验证**。

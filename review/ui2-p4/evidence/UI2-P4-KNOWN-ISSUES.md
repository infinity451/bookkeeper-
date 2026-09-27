# UI 2.0 P4 · 已知问题与本轮新发现（Freeze 时状态）

> **本文件只记录事实与当前决策，不含任何修复动作。**
> 来源：P4 执行记录（`repo:PROGRESS.md` 的 P4 节）、`04 · Notes` 的 P4 章节、P4 现场只读校验。
> **全部问题在本 Freeze 时均未修复**（本轮约束：只取证、不修复）。

## A. 本轮新发现 / 新增登记

| # | 问题 | 事实与证据 | 状态 |
|---|---|---|---|
| **N-P4-1** | **Budget「预算设置」区版式与 Android 不一致** | Android（`activity_budget.xml`）为**两张 `UiCard`**，每张「`UiSectionTitle` + 通栏输入 52dp + 通栏主按钮 48dp」；Penpot 为**单卡紧凑同行排布**（输入 206×44 / 主按钮 100×44 / 类目 100×44 / 金额 98×44）。原因：390×784 视口内 hero + 专项预算 + AI 卡已占满可视区，通栏堆叠会导致 AI 卡与保存按钮全部落到视口之外。**控件语义与文案一致，版式有差异**。 | **未修复**（需 Owner 裁决：接受紧凑表达 / 调整信息顺序 / 新增更高画板） |
| **N-P4-2** | **Home 预算卡标签「剩余」与 Android 模块字符串不一致**（2026-09-25 补充：**跨板措辞不对称**） | Owner P4 指令指定「剩余」；Android `budget_total_line`（`strings.xml:173`）亦用「剩余」，但 Android **hero** 使用 `home_budget_left_label`「还能花」（`strings.xml:61`；`BudgetActivity.kt:190`）—— **Android 自身两种措辞在真机同屏并存**，Penpot 两板各取其一：Budget = 「还能花」（Closure Fix 01 后）、Home = 「剩余」（未改）。 | **未修复 / 已登记；Owner 于 2026-09-25 接受（不再作为 P4 阻塞项）**；后续宜先在 **Android 口径层**明确权威表述再统一两板（未改 Android） |
| **N-P4-3** | **分类预算金额 hint 缩短** | Penpot 用「分类预算（元）」；Android `budget_category_hint` = 「分类预算（元，最多两位小数）」。原因：字段宽 98px，完整 hint（16 字 × 11px ≈ 176px）无法容纳。 | **未修复 / 已登记**（版式受限） |
| **N-P4-4** | **分类预算 100% 的配色修正（事实更正）** | Android `over = spentCents > budgetCents`（严格大于）→ `¥60 / ¥60` = 100% **不是超支**；P3 板此前用 danger 色表示 100%（与语义不符），P4 改为 `primary`。 | **本轮已更正**（记录为事实更正） |
| **N-P4-5** | **Home 最近流水位于首屏视口之下** | 5 行 y=728/788/868/928/988，画板 784 + 底部导航 712 → 视口内仅见「最近」标题；`clipContent=true` 裁切，与 Android `ScrollView` 语义一致。沿用 Owner 既有裁决（不要求首屏全显、不得压缩版式）。 | **未修复（按裁决保留）** |
| **N-P4-6** | **Month Report 移除「预算使用」语义** | 删除 4 个对象（进度条 / 预算使用 44% / `¥3,520 / ¥8,000` / 对应 fill）。理由：Owner P4 指令「不加入预算管理语义」+ 最终检查「职责不再重复」。**该改动取代 P3 修复批次 01 的 K5 修复对象**（K5 原为「月报 43% → 44%」，本轮该行整体移除）。 | **已执行，需 Owner 知晓** |
| **N-P4-7** | **Home 本月支出分类环图 = P4 新增的「前向设计」（Android Home 未实现）** | P4 在 Home 本月支出卡新增 **120×120 分类环图 + 5 行图例**（餐饮 `¥1,197` 34% / 交通 `¥528` 15% / 购物 `¥492` 14% / 日用 `¥316` 9% / 其他 `¥987` 28%）。Android 事实：`home_block_month_expense`（`activity_home.xml:178-247`）**无任何图表**；`PieChartView` 仅用于月报（`ReportActivity.kt:49 / 74 / 228-229`，`PIE_SLICES = 5`）。**数据来源与统计逻辑已有 Android 依据**：`ReportService.categoryList`（`:61-69`）输出 `CategoryTotal(name, amountCents, sharePct)`，`:168` 提供 `expenseByCategory`。同卡片还**移除**了 Android 真实存在的 `预算使用 x%` + 进度条 + `支出/预算` 对（Owner 去重指令）。 | **已登记（Owner 决定：不删除环图、不修改现有设计）**；明确 **「设计已确定 ≠ Android 已实现」**；落地 Android 属产品/实现决策，需单独立项（**不构成 Android 改造授权**）。见 `04 · Notes` 追加段 + `evidence/P4-REVIEW-FIX-01.md` §1 / §1.1 |
| **N-P4-8** | **Budget「专项预算」标题 + 顶卡「已用 / 剩余」措辞偏离 Android**（= 首审 F2 / F3，终审列为本批**收口条件**） | F2：Budget 分区标题为「专项预算」，与 Home 板「分类预算」自相矛盾；Android 依据为 `home_budget_categories_title`（`strings.xml:71`，「分类预算」，无冒号；预算页自身 `budget_categories_title`（`:175`）为「分类预算：」，本设计有意省略冒号 —— 该依据已按复审 N-C 更正）。F3：顶卡三列标签「已用 / 剩余 / 使用率」，Android Budget hero 用 `home_budget_left_label`「还能花」、`budget_total_line`（`strings.xml:173`）用「已支出 / 剩余 / 使用率」。 | ✅ **已最小修复（2026-09-25 P4 Closure Fix 01）**：Budget L/D 各改 3 个文本对象 —— `专项预算 → 分类预算`、`已用 → 已支出`、`剩余 → 还能花`（结构 / 数据 / Token / 组件未动）；经 Reviewer 复审判定**已关闭**。见 `evidence/P4-CLOSURE-FIX-01.md` |

## B. 沿用登记（P3 / P4-0 遗留，本轮未处理）

| # | 问题 | 状态 |
|---|---|---|
| K2 | Import 汇总块视觉与 Android 纯文本块不同（有意保留） | 未处理 |
| K3 | **Android 侧**：`ImportActivity.yuan()` 无千位分隔 | 转 Android 工作流 |
| K6 | 画布坐标重叠 4 组（月报 ↔ 首页·部分关闭 / 流水 ↔ 首页·全部关闭，及 Dark 对应） | 未处理（逐板导出不受影响） |
| K7 | `04 · Notes` §5「仍未确定的设计项」7 条（余额调整弹窗 / 记账确认页 / 我的二级页 / 月报收入·总览内容 / 占位值 / 分类色依据 / 九宫格逐项核对） | 未解决（登记） |
| K8 | 其他遗留：2 处 emoji 品牌图形、`deprecated` 标记技术不可行、AI 解析按钮闪光图标未补、微信/支付宝与部分分类图标为近似、环图依赖 SVG 绕行、Home 第 4/5 条流水在画板下边界外 | 未处理 |
| K9 | Penpot 技术限制 7 条（`Path.content` 不可写 / SVG 产物不可重挂载 / 跨页 `appendChild` 禁止 / `File.name` 只读 / `export_shape` 仅单画板 / 插件标签页会被浏览器冻结 / `delete + clone` 不可靠） | 工具限制（本轮再次实测「冻结」：取证期间标签页被挂起 2 次，恢复后重跑成功） |
| K10 | UI 2.0 记录（`PROGRESS.md` UI 2.0 段、两份任务书、`review/*` 全部证据包）**未纳入 git 版本控制** | 未解决 |
| K11 | 历史冻结包中 `review/ui2-p3-fix-01` 无 MANIFEST（完整性判据弱于其它包） | 未解决 |

## C. 需 Owner 知晓 / 裁决（不阻断 Freeze）

> **Owner 决定（2026-09-25）**：第 1–4 项**已被 Owner 接受，不再作为 P4 的阻塞项**（原文保留如下，状态以本行为准）；K10 / K11 与 N4 / N5 转为**后续统一治理**事项。

1. **N-P4-1**：Budget 预算设置区的紧凑版式是否接受（或改为「通栏输入 + 通栏按钮」，代价是该区块落到视口之外）。→ **Owner 已接受（2026-09-25）**。
2. **N-P4-2 / N-P4-3**：Home「剩余」标签与缩短 hint 的取舍。→ **Owner 已接受（2026-09-25）**；N-P4-2 的后续统一建议在 **Android 口径层**先明确「还能花 / 剩余」的权威表述（见 A 表 N-P4-2 的 2026-09-25 补充）。
3. **N-P4-6**：Month Report 移除预算语义是否确认（影响 K5 的处置路径）。→ **Owner 已接受（2026-09-25）**。
4. **K10 / K11**：证据与记录是否纳入版本控制、是否补齐 `ui2-p3-fix-01` 的 MANIFEST（属治理动作，非本批范围）。→ **转为后续统一治理（Owner 2026-09-25）**；**N4 / N5**（冻结件修订方式、聚合值定位）同批转后续统一治理。
5. **N-P4-7（前向设计）**：已按 Owner 指令登记为「前向设计」并保留；**无需裁决**，仅需知晓「其落地 Android 不在 P4 范围」。
6. ~~**Penpot `04 · Notes` 内的计数残留**（N7）~~ → ✅ **已关闭（2026-09-25）**：Notes 追加段末条已改为「修正前 72/72 → **修正后 78/78**」（仅 1 个文本对象；现场复核 `old = 0 / new = 1`，板高与文本对象总数未变）。经 Owner 授权后由 `p4fix-notesnum2.js` 执行，详见 `evidence/P4-CLOSURE-FIX-01.md` §4。
7. **仍保留登记（不阻断，未处理）**：F7（Budget 环形进度，继承自 P3）、F8（其余 22 板仅文本指纹证据）、F11（Home 头部 1px 位移）—— 属首审 Observation，未获处理授权。

> 提示：以上均**不影响** P4 10 板的结构 / 数据 / Light-Dark 一致性结论；`PENPOT-LIVE-VERIFY-2026-09-24.md` 记录了逐项实测。

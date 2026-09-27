# P4 · Android ⇄ Penpot 对应说明（只读摘录）

> 依据文件（完整副本见 `android/`，均复制自冻结基线 `android/app/src/main/`，**未修改**）：
> `res/layout/activity_home.xml`、`activity_budget.xml`、`activity_report.xml`、
> `java/.../ui/HomeActivity.kt`、`BudgetActivity.kt`、`ReportActivity.kt`、`PieChartView.kt`、
> `java/.../core/budget/BudgetService.kt`、`core/category/CategorySeed.kt`、`CategoryCatalog.kt`、
> `res/values/strings.xml`、`themes.xml`、`colors.xml`、`res/values-night/colors.xml`、`res/drawable/*`

## 1. Home（P4 修改依据）

| # | Android 事实 | 证据（文件:行） | Penpot P4 处理 |
|---|---|---|---|
| 1 | 本月支出模块 `home_block_month_expense` **无点击监听**（仅展示） | `HomeActivity.kt:96`（findViewById）无对应 `setOnClickListener`（对比 `:115-125`） | 本月支出卡**不绘制 chevron** |
| 2 | 预算模块 `home_block_budget` `clickable=true`，点击进 `BudgetActivity` | `activity_home.xml:253-260`；`HomeActivity.kt:118` | 本月预算卡保留 `Icon/右箭头` |
| 3 | 分类预算明细 `home_budget_categories`：**最多 3 行**（`CATEGORY_ROWS = 3`），无数据整块 `GONE` | `activity_home.xml:387`；`HomeActivity.kt:274, 488` | 展示 Owner 指定的 2 行（餐饮 / 游戏）；未设置类别不占位 |
| 4 | 分类预算行 = 类目名（13sp ink）+ `¥已用 / ¥额度`（12sp，超支用 danger）+ 5dp 进度条 | `HomeActivity.kt:277-325` | 同名 + `¥420 / ¥800`、`¥60 / ¥60` + 5dp 横条（166/314、314/314） |
| 5 | 「最近」标题 + 「查看全部」（点击进流水）；`RECENT_COUNT = 5`，按今天/昨天分组 | `activity_home.xml:396-444`；`HomeActivity.kt:119` | 保持不变（5 条、分组、查看全部） |
| 6 | 本月支出模块的「预算使用 x% + 进度条 + 支出/预算」仅在设置总预算时显示 | `activity_home.xml:212-247`（`home_month_expense_usage` / `_track` / `_pair`）；`HomeActivity.kt:224` | **P4 指令要求本月支出卡只表达支出** → 预算语义统一由本月预算卡承载（已登记 N-P4-6 同类取舍） |
| 7 | 「本月累计（1 日至今）」为真实字符串 | `activity_home.xml:204-208`；`strings.xml:76` | 本月支出卡保留该说明 |
| 8 | 余额标签：`home_balance_title_plain`「当前余额」；调整余额入口 `home_balance_action` + 整卡点击 | `HomeActivity.kt:116-117` | Hero 保留「当前余额」+ 调整余额按钮 |

## 2. Budget（P4 修改依据）

| # | Android 事实 | 证据（文件:行） | Penpot P4 处理 |
|---|---|---|---|
| 1 | 顶部 hero = 本月预算 + 已支出 + 剩余 +（超支标记）+ 进度条 | `BudgetActivity.kt:180-207`（`setHeroRatio` at `:215`） | 350×112：`¥8,000` + 已用/剩余/使用率三列 + 进度 138/314 |
| 2 | 统计口径字符串：总预算 ｜ 已支出 ｜ **剩余** ｜ 使用率 | `strings.xml:173`（`budget_total_line`） | 三列标签用「已用 / 剩余 / 使用率」 |
| 3 | 分类预算列表**只含已设置项**；被删类目进 orphans；空态「（未设置分类预算）」 | `BudgetService.kt:60-80, 123-137`；`BudgetActivity.kt:207, 229-243`；`strings.xml:176` | 只显示餐饮 / 游戏；**删除**「生活用品 未设置」 |
| 4 | 超支判定 `over = spentCents > budgetCents`（**严格大于**） | `BudgetService.kt:109` | `¥60 / ¥60` = 100% 用 `primary`（非 danger） |
| 5 | 总预算设置：`UiSectionTitle` + 通栏 `EditText`(52dp) + 通栏 `UiPrimaryButton`(48dp) | `activity_budget.xml:118-145`；`themes.xml:189-197` | 语义一致；**版式采用紧凑同行**（登记 N-P4-1） |
| 6 | 分类预算设置：`UiSectionTitle` + 类目 `Spinner`(52dp) + `EditText`(52dp) + `UiPrimaryButton`(48dp) | `activity_budget.xml:147-182` | 同上（类目 餐饮⌄ + 金额输入 + 保存分类预算） |
| 7 | AI 建议：`budget_advice_button`（`UiSecondaryButton`）+ `budget_advice_text`（初始空）+ `budget_privacy_note`（12sp muted，始终显示） | `activity_budget.xml:208-229`；`strings.xml:181-186` | 通栏按钮 314×48 + 空文本位 + 两行 12/400 说明；**不绘制标题** |
| 8 | `budget_advice_heading` 仅在请求成功时写入建议文本 | `BudgetActivity.kt:314-331`；`strings.xml:183` | 初始态不可见 → Penpot 不绘制该标题 |
| 9 | 点击后才请求：「正在请求建议…」/ 成功 / 「尚未设置预算，无法生成调整建议」/ 错误 | `BudgetActivity.kt:316-331`；`strings.xml:182,185` | 不在静态画板中虚构以上状态文案（初始态为空文本位） |
| 10 | 按钮样式：`surface_variant` 底 / 圆角 14dp / `@color/ink` / 15sp bold | `res/drawable/bg_button_secondary.xml:4-6`；`themes.xml:199-207` | 完全对齐（见现场校验 §5） |
| 11 | 建议卡底色 `bg_budget_card` = `primary_container` | `res/drawable/bg_budget_card.xml`；`colors.xml:15` / `values-night/colors.xml:14` | Penpot 卡片底色改用 `primary_container` |

## 3. Month Report（P4 修改依据）

| # | Android 事实 | 证据（文件:行） | Penpot P4 处理 |
|---|---|---|---|
| 1 | 月报为消费分析：支出合计 + 环比 + 支出一级类目 + 近 12 月趋势 | `ReportActivity.kt:63-76, 125-136`；`strings.xml:151-157` | 保留（本月支出卡 + 支出分类环图 + 趋势卡） |
| 2 | 月报**无预算管理能力**（预算在 `BudgetActivity`） | `ReportActivity.kt` 无 `BudgetService` 调用 | **删除**月报卡的预算使用语义（进度条 / 44% / `¥3,520 / ¥8,000`）|
| 3 | 分类环图为自绘 `PieChartView`（固定高度、无交互） | `ReportActivity.kt:49`；`PieChartView.kt` | Penpot 沿用 SVG 环图（技术限制 K9） |

## 4. 分类依据（Budget / Home 演示类目）

| 项 | 证据 |
|---|---|
| 「餐饮」为 Android 一级类目 | `CategorySeed.kt:25`（`SeedTop("餐饮", CategoryKind.EXPENSE, …)`） |
| 「游戏」为 Android 二级叶子 | `CategorySeed.kt:42`（`SeedLeaf("游戏")`） |
| 类目路径显示用「一级·叶子」 | `CategoryCatalog.kt`（`pathOf()`） |

## 5. 本轮未使用的依据（避免误引用）

- `home_budget_left_label`「还能花」（`strings.xml:61`）——P4 依据 Owner 指令与 `budget_total_line` 口径改用「剩余」（登记 N-P4-2）。
- `budget_category_hint` 完整文案「分类预算（元，最多两位小数）」（`strings.xml:167`）——受字段宽度限制改用「分类预算（元）」（登记 N-P4-3）。

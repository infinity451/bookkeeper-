# Bookkeeper · 0.1.2 UI Sync 前置整改 · Android 改动清单

> 依据：`UI-FIX-TASKBOOK.md` §13 Amount Spec + P4/P5 已冻结设计语义 + Owner 本批指令
> 边界：**未改**任何业务语义（记账判定 / AI 最终确认边界 / 账务数据 / 去重 / 导入规则）；**未引入**第三方依赖

## 1. 新增文件

| 文件 | 作用 |
|---|---|
| `app/src/main/java/com/bookkeeper/app/core/money/MoneyText.kt` | 显示层金额文本（Amount Spec 唯一口径）：`number` / `yuan` / `signed` / `input` |
| `app/src/main/java/com/bookkeeper/app/ui/BottomNav.kt` | 一级导航绑定（跳转 / 当前项高亮 / 底部系统栏 Insets 避让） |
| `app/src/main/res/layout/view_bottom_nav.xml` | 一级导航复用布局（`app_nav_*`，与首页同一套样式与图标） |
| `app/src/main/res/drawable/bg_dot.xml` | 图例类目色点（运行时 tint） |
| `app/src/main/res/drawable/bg_tile.xml` | 专项预算行首色块（运行时 tint） |

## 2. Amount Spec 覆盖点（改前 → 改后）

| 页面 / 位置 | 改前 | 改后 |
|---|---|---|
| Home 当前余额 | `¥12,480`（不变） | `¥12,480` |
| Home 本月支出 | 模块内混有预算语义（预算使用 x% / `¥支出 / ¥预算`） | `¥3,520` + 环图 + 图例（无预算语义） |
| Home 本月预算 | `¥` + `#,##0`（已合规），剩余负值会渲染 `¥-520` | `¥4,480` / `- ¥520`（MoneyText） |
| Home 最近流水 | `-¥28` / `+¥50,000` | `- ¥28` / `+ ¥50,000` |
| 余额调整弹窗回填（Home/Profile/AiEntry） | `12480.00`（`toPlainString`） | `12480`（`MoneyText.input`，可再编辑） |
| Budget 顶部 / 专项预算 | `¥3520.00`（`BigDecimal.toPlainString`） | `¥3,520` / `¥8,000` / `¥420 / ¥800` |
| 流水 Ledger 行金额 | `-¥12.50` / `+¥800` | `- ¥12.50` / `+ ¥800` |
| 月报 Report | `¥1000` / `¥6.5`（去尾零） | `¥1,000` / `¥6.50` |
| 查账 Ask | `¥4` / `¥-4` | `¥4` / `- ¥4` |
| 导入 Import（K3） | `¥2340`（无千分位） | `¥2,340` |
| 我的 Profile | `¥1234.56` / `¥-50` | `¥1,234.56` / `- ¥50` |

> **保持不变**：`BudgetService.yuan()` 仍为两位小数（用于发给模型的聚合预算摘要文本，属业务文本，不属显示层）。

## 3. 结构与交互改动

| 页面 | 改动 |
|---|---|
| Home | header 加品牌标语；Hero 删除重复的「本月支出 / 预算剩余」并把「调整余额」改为右对齐胶囊按钮；本月支出改环图 + 5 行图例；本月预算把「使用率」提到进度条之上；保留分类预算明细（仅已设置项） |
| Budget | 顶部卡改「预算额度 + 已用/剩余/使用率三列 + 总进度」；新增「专项预算」卡片行（色块 + 图标 + `已用 / 额度` + 40dp 环形进度 + 横向进度条）；新增「预算设置」分组；AI 建议卡改 `primary_container` 底 + `UiSecondaryButton` 通栏按钮 + 空文本位 + 隐私说明；补底部一级导航 |
| AI 记账 | 补底部一级导航（当前页 = 「记」）；金额与回填走 MoneyText |
| 导入 | 汇总区由纯文本改为卡片（标题 + 5 行「标签 / 值」）；金额走 MoneyText |
| 我的 / 设置 / 隐私与安全 / 信息页 / 导入导出 / 首页显示内容 | `SettingRows.row` 的箭头改为「仅可点击行绘制」；逐调用点核对后无需再逐行传参 |

## 4. 验证

| 项 | 结果 |
|---|---|
| 全量单元 / UI 测试（Robolectric） | **BUILD SUCCESSFUL**：54 个测试类 / **257 tests / 0 failed / 0 errors / 4 skipped** |
| 命令 | `cd android; $env:JAVA_HOME='C:\Program Files\Java\jdk-17'; .\gradlew.bat :app:testDebugUnitTest --console=plain` |
| 断言同步 | 因口径/结构变更同步更新的断言（逐条）：`HomeV1Test`（`- ¥100` / `+ ¥50,000`、dark 标语颜色）、`HomeP3Test`（负剩余 `- ¥200`）、`BudgetUiTest`（`2026年9月`、三列 KPI、`¥1,234.56`、`¥3（`）、`P4BudgetAiManualUiTest`（专项预算行结构 + 真实使用率 `120%` + 顶部卡额度）、`LedgerP4UiTest`（`- ¥12.50` / `+ ¥800`）、`LedgerUiTest`（汇总卡片按子树断言）、`BalanceUiTest`（`¥1,234.56` / `- ¥50`）、`AskUiTest`（`结余 - ¥4`）、`ReportUiTest`（`¥1,000` / `¥6.50`）、`DarkModeTest`（预算顶部卡改为 surface 卡 → ink/muted）、`AiEntryActivityTest` + `P4BudgetAiManualUiTest`（AI 页底部 tab 的 月报/预算 入口） |
| 未改动的业务断言 | 服务层用例（Budget / Report / Ask / Import / Balance / Gate / Security 等）全部保持原样并通过 |

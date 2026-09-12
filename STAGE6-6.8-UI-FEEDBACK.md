# Stage 6.8 · 两条真实用户反馈修复（证据）

> 范围：仅处理两条真实用户反馈——① 深色模式可读性；② 首页个人余额。
> **未做整体 UI 重设计**（未改导航、未改主题风格、未改字体体系、未改动画、未新增统计模块）；
> 未修改 Web 端与 Gateway；未新增依赖（只用 Android 原生资源与既有组件）。

## 一、反馈 1：深色模式下文字/输入内容看不清

### 根因

主题本来就是 `Theme.AppCompat.DayNight.NoActionBar`（**跟随系统**），但颜色资源只有浅色一套
（`values/colors.xml`：ink/muted/paper），且**没有定义 hint 颜色**。于是系统深色时：
AppCompat 按深色主题给控件发浅色文字/浅灰 placeholder，而页面背景仍是自绘的浅色 `paper`
→ 浅字压浅底，输入内容与提示看不清。

### 修复范围（只加资源与主题属性，不动布局结构）

| 改动 | 内容 |
|---|---|
| 新增 `res/values-night/colors.xml` | 与浅色**同名**的语义色深色取值：`ink` #E8EAED / `muted` #A6ADB4 / `paper` #121417 / `status_bar` #000000 |
| `res/values/colors.xml` | 新增 `status_bar`（浅色 #1F2328）；语义色命名不变 |
| `res/values/themes.xml` | `android:statusBarColor` 改用 `@color/status_bar`；显式绑定 `android:textColorPrimary=@color/ink`、`android:textColorSecondary/@android:textColorHint=@color/muted`（保证深色下正文/次级文字/placeholder 都可读；浅色取值与 AppCompat 默认几乎一致，不构成视觉重设计） |
| 布局 | **零改动**（10 个布局全部继续引用 `@color/ink|muted|paper`，自动随主题切换） |
| 代码 | **零改动**（无任何程序化硬编码颜色：全部 `rg "Color\.|setTextColor|0xFF"` 检索为空） |

覆盖到的元素（浅/深两套均验证）：页面背景、主标题/正文、次级文字、输入框文字、
输入框 placeholder（hint）、输入框背景（继承页面背景）、按钮文字、卡片/列表（同一套语义色）、
提示/状态文字、AI 输入与确认页、数据/预算/月报页。

### 验证

**自动化（Robolectric，真实控件颜色断言）**

- `DarkModeTest`（3 条）：浅色与 night 限定符下分别断言
  `ink/muted/paper/status_bar` 解析值、页面背景色、正文、输入文字、placeholder、按钮文字、
  数据页/预算页/月报页的正文与次级文字；并对"正文 vs 背景亮度差"做粗检，防止再次出现浅字压浅底。
- `DarkModeRenderTest`（1 条）：night 限定符下把真实页面渲染为 PNG（视觉证据）。

**设备实测（雷电 / Android 9 / API 28）**

- 浅色模式截图：`evidence/stage6-6.8/ui-feedback/01-light-home.png`（首页）、`02-light-security.png`（数据）、
  `03-light-report.png`（月报）、`04-light-budget.png`（预算）、`05-light-ai-input.png`（AI 输入页，含 placeholder）。
- 深色渲染图：`night-home.png`（当时首页=AI 记账页）、`night-security.png`、`night-budget.png`
  （night 限定符 + 原生图形模式渲染真实页面；**深浅两套颜色不同、且文字清晰可读**）。
  > 说明：`night-home.png` 是**当轮**首页（当时 Launcher 页就是 AI 记账页）的渲染图。首页 V1 上线后，
  > 该渲染改名 `night-ai-entry.png`，真正的首页渲染见 `evidence/stage6-6.8/home-v1/06-jvm-night-home-v1.png`。

> **如实说明限制**：本机可用的设备模拟器是 Android 9（API 28），而**系统级深色主题是 Android 10（API 29）起**
> 才提供；在 API 28 上 `cmd uimode night yes` 只改设置、`mComputedNightMode` 仍为 false（已实测确认），
> 因此**无法在该模拟器上截出"系统深色"实机图**。替代证据 = 上述 night 限定符的自动化色值断言 +
> JVM night 渲染图；真机（用户手机，通常 Android 10+）建议按同样路径复核一次。

## 二、反馈 2：首页增加个人余额

### 数据存放

- **本地 SQLite** 新表 `account_balance`（schema **v3 → v4**）：固定单行 `id='current'`、
  `amount_cents INTEGER`（整数分，允许 0/负数）、`updated_at TEXT`。
- 不经过服务器、不经过 Gateway；不写入任何账务正文；未设置 = **无该行**（与"余额为 0"明确区分）。
- 交易表结构未动，现有交易数据不受影响（迁移只新增一张表，`onUpgrade` 逐版本追加）。

### 联动规则（本轮口径）

| 场景 | 行为 |
|---|---|
| 首次使用 | 首页显示「个人余额：未设置」；由用户点「调整余额」手动设置 |
| 未设置时记账 | **不联动**（不会假设基数为 0 而给出错误数字）；设置后开始联动 |
| 新增收入 / 新增支出 | 余额分别 **+金额 / −金额**（整数分） |
| 删除交易 | **撤销**该笔影响（收入减回、支出加回）；删除不存在的交易无副作用 |
| 编辑金额 | 按**差额**调整（多花补扣、少花退回） |
| 编辑收支类型 | 既有编辑口径**不允许改类型**（冻结规则，未改）；计算层 `deltaForEdit` 已支持类型变化的差额，留作后续 |
| 手动修正 | 可改成任意值（含 0、负数），用于纠正现实资金与账本计算的差异；**修正后继续按新余额自动增减** |
| 批量导入 | **不联动**（导入属历史补录，且既有导入规则未改）；需要时用「调整余额」纠正 |
| 金额口径 | 复用冻结的 `AmountParser`（整数分、最多两位小数、拒绝三位小数、不静默舍入、无浮点）；仅额外允许 `0` 与负号 |

### 首页

只在 AI 记账页增加**一块**信息区域（未重排其它区域）：
「个人余额：¥1234.56 / 未设置」+「调整余额」按钮 → 对话框输入（预填当前值）→ 保存。

### 导出 / 恢复兼容

- 导出：设置过余额时新增字段 `"account_balance": {"amount_cents": N}`（**版本号仍为 1**，属可选新增字段）；
- 恢复：文件里有该字段 → 一并恢复（单事务，失败整批回滚）；**没有该字段（旧导出文件）→ 正常恢复、不报错、且不改动现有余额**；
- 字段非法（如非数字）→ 解析阶段报错、零写入；
- 导出键集合在其未设置余额时与旧版一致（既有断言 `UserKeyStoreTest` 仍成立）。

### 验证（12 项要求逐条对应）

| # | 要求 | 用例 |
|---|---|---|
| 1 | 首次设置余额 | `BalanceServiceTest.manualSetIsStoredAndVisible`、`BalanceUiTest.homeShowsUnsetThenAdjustsAndRefreshes` |
| 2 | 新增支出后余额减少 | `expenseDecreasesAndIncomeIncreasesBalance` |
| 3 | 新增收入后余额增加 | 同上 |
| 4 | 删除支出/收入后正确恢复 | `deletingTransactionsReversesTheirEffect` |
| 5 | 编辑金额正确调整 | `editingAmountAppliesOnlyTheDelta` |
| 6 | 编辑收入/支出类型 | `typeChangeDeltaIsComputedCorrectlyAndEditKeepsType`（计算层覆盖 + 明确既有口径不可改类型） |
| 7 | 手动修正余额 | `manualCorrectionThenContinuesFromNewValue`、`zeroAndNegativeBalancesAreSupported` |
| 8 | 修正后继续记账 | 同上 |
| 9 | App 重启后余额保持 | `balanceSurvivesAppRestart` |
| 10 | 导出/恢复后的余额一致 | `exportCarriesBalanceAndRestoreRestoresIt` |
| 11 | 旧数据/旧导出兼容 | `oldExportWithoutBalanceFieldIsCompatibleAndDoesNotClearBalance`、`invalidBalanceFieldInBackupIsRejectedWithoutWrites`、`LedgerSchemaV2Test.v1DatabaseMigratesToCurrent` |
| 12 | 深色模式下首页余额清晰可读 | `DarkModeTest.nightModeUsesDarkSemanticColorsAndStaysReadable` + `night-home.png` |

**设备实测（浅色）**：`06-light-balance-dialog.png`（调整对话框）→ `08-light-balance-set.png`
（设为 1234.56 后首页显示 ¥1234.56）→ `09-light-balance-after-expense.png`
（再记一笔 100 元支出后首页显示 **¥1134.56**，联动正确）。

## 三、回归与影响面

- Android 全量：**187 tests / 0 failures / 0 errors / 4 skipped**（本轮新增 20 条：余额 14 + 首页余额 UI 2 + 深色 3 + night 渲染 1）。
- 既有测试仅一处按事实更新：`BudgetSchemaTest` 原断言 schema=3（v3），本轮因新增余额表升到 **v4**，
  改为断言 v4 并额外校验余额表/初始未设置状态——**未放宽任何断言**。
- Web 基线：`tests/self` **275 passed**（Web 未改动，无下降）。
- 未新增依赖；未修改 Gateway；未修改任务书。

## 四、已知限制 / 待 Reviewer 关注

1. **API 28 无系统深色主题**，故"系统深色实机截图"本轮无法提供（替代证据见上）；真机复核建议列入 6.8 门禁流程。
2. **导入不联动余额**是本轮明确选择（保护既有导入规则）；若领导要求"导入也影响余额"，属口径变更，需裁决后再改。
3. **编辑不改收支类型**沿用冻结口径；若将来开放改类型，`BalanceService.deltaForEdit` 已能正确处理差额。
4. 余额输入允许负数与 0（现实可能透支/归零）；`AmountParser` 本身未改动（冻结组件）。

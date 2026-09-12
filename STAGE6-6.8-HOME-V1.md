# Stage 6.8 首页 UI V1（Material 3 / Android 原生风格）

**范围**：只做 Android 首页 UI。不改 Web、Gateway、任务书、冻结材料；不改记账/AI/预算/月报/流水/导入/
导出恢复等业务口径；不新增依赖（D10 白名单未变）。

**参考图**：用户提供的「Material 3 · Android 原生风格」首页稿（`codex-clipboard-…png`）。
目标是还原**布局关系、信息层级、视觉气质**，不是像素级复制。

---

## 一、做了什么

### 1. 新增首页（Stage 6.8 首页 V1）

| 文件 | 说明 |
|---|---|
| `ui/HomeActivity.kt` | 首页唯一入口：取数全部来自服务层，UI 只做显示格式化与进度条宽度 |
| `res/layout/activity_home.xml` | 首页布局：品牌+月份 / 余额 / 本月预算 / 最近流水 / AI 助手 / 底部导航 |
| `res/drawable/*` | 卡片、进度条（轨道+填充）、图标圆底、FAB、chip，以及 13 个线性图标（导航 4 + 加号/日历/箭头/AI + 类目 9） |
| `values/colors.xml` + `values-night/colors.xml` | 首页 token（surface/surface_variant/home_background/primary/on_primary/primary_container/on_primary_container/outline/home_progress_track），深浅各一套 |
| `values/themes.xml` | `HomeNavItem/HomeNavIcon/HomeNavLabel` 三个底部导航样式 |
| `values/strings.xml` | 首页文案（品牌、预算、最近、AI 助手、导航、今天/昨天、金额正负号） |

### 2. 入口调整（最小改动）

- `AndroidManifest.xml`：`HomeActivity` 成为 **LAUNCHER**；`AiEntryActivity` 保留但 `exported=false`，
  仍是「记」与首页 AI 卡片的落地页（AI 逻辑零改动）。
- `LockScreenActivity.enterLedger()`：解锁后进 **首页**（原先直接进 AI 记账页）。
- `MainActivity`（「数据/安全」页）未改。

### 3. 首页信息结构（对照用户给定的 6 段）

| # | 要求 | 实现 |
|---|---|---|
| 1 | 左品牌 + 右月份，简洁、不加无关按钮 | 品牌图标 + "Bookkeeper"；右侧月份 chip「9月」（点它进月报） |
| 2 | 个人余额 + 调整入口；同区提供月报快速入口 | 「当前余额」+ 34sp 大额金额（千分位）+ 右箭头；「调整余额」文字入口；右上月份 chip 即月报快速入口 |
| 3 | 本月预算：已花/还能花/预算/使用率 + 横向进度条，不做 Dashboard | 「本月」标题、已花/还能花两栏（中间细分割线）、横向进度条、底部「预算 ¥3,000」+ 使用率 |
| 4 | 最近流水 3～5 条 + 查看全部；流水即查账，**不新增查账入口** | 「最近」+「查看全部」；按 今天/昨天/MM-DD 分组，行内：类目图标 + 标题（备注/商户）+ 一级类目 + 金额；空态文案 |
| 5 | AI 账单小助手，放最近流水附近，不在最顶部，不改 AI 逻辑 | 绿色 tinted 卡片，位于最近流水下方；点击进 `AiEntryActivity` |
| 6 | 底部导航：月报 ｜ 流水 ｜【记】｜ 预算 ｜ 导入账单 | 5 个等宽项，中间「记」为绿色圆形 FAB，点击分别进 Report/LedgerList/AiEntry/Budget/Import |

### 4. 展示纪律（数字来源）

- 余额 ← `BalanceService.currentCents`；预算 ← `BudgetService.budgetProgress`；最近流水 ←
  `TransactionService.listTransactions(page=1, pageSize=5)`。**首页不做任何账务计算**。
- 使用率文本直接复用服务层格式化 `BudgetService.formatG`（与预算页同一口径），首页不另算。
- 金额展示格式：千分位；整数金额不带小数、有分则保留两位（对齐参考图 ¥8,426.50 / ¥2,184）。
  该格式**只在首页显示层**，服务层数值仍为整数分。
- 未设置预算时展示「未设置预算」与「—」，**不做任何推算**；无流水时展示空态文案。

---

## 二、测试与验证

### 1. 自动化测试

- **Android 全量：195 tests / 0 failures / 0 errors / 4 skipped**（41 个测试类）
  详见 `evidence/stage6-6.8/home-v1/android-tests.log` 与 `…/test-results/`（41 个 XML）。
  - 新增 `ui/HomeV1Test`（7 条）：空态显式未设置、余额/预算/最近流水来自服务层、最近流水 ≤5 条且按日期分组、
    底部导航 5 项与跳转目标、首页不出现「查账」入口且 AI 卡片/查看全部跳转正确、首页调整余额写穿服务层且非法输入不写入、
    night 限定符下首页可读（背景/余额/月份 chip/调整入口/预算数字/导航标签色值）。
  - `ui/DarkModeRenderTest`：新增首页 V1 的 night 渲染图（原 AI 记账页渲染改名为 `night-ai-entry.png`，避免与新首页混淆）。
  - `security/LockGateTest`：**按事实更新 1 处**——解锁后落地页由 `AiEntryActivity` 改为 `HomeActivity`
    （未被拦截、验证后可进账本等断言不变，未放宽标准）。
- **Web `tests/self`：275 passed**（无下降，Web 未改动）。
- 既有基线 187 → 195（+8），无删除、无放宽断言。

### 2. 真机/模拟器实测（雷电 Android 9 / API 28）

分辨率用 `wm size` + `wm density` 覆盖到用户要求的两档逻辑尺寸（脚本命令记录在下方）。

| 截图 | 场景 |
|---|---|
| `02-light-home-empty.png` | 浅色 · 空态（390×844：1170×2532 @480dpi） |
| `03-light-home-data.png` | 浅色 · 有数据（390×844） |
| `05-light-375x812-data.png` | 浅色 · 有数据（375×812：1125×2436 @480dpi） |
| `04-dark-home-data.png` | **系统深色** · 有数据（390×844） |
| `08-dark-home-empty.png` | **系统深色** · 空态 |
| `06-jvm-night-home-v1.png` / `07-jvm-night-ai-entry.png` | JVM night 渲染（Robolectric，作为补充） |

命令（可复现）：

```
adb shell wm size 1170x2532 ; adb shell wm density 480       # 390×844 dp
adb shell wm size 1125x2436 ; adb shell wm density 480       # 375×812 dp
adb shell cmd uimode night yes|no                            # 系统深色/浅色
adb shell am start -n com.bookkeeper.app/.ui.HomeActivity
adb exec-out screencap -p > <png>
```

> **更正上一轮的一条结论**：上一轮记录"API 28 上 `cmd uimode night yes` 不改变实际配置，无法出系统深色实机截图"。
> 本轮在同一台雷电（Android 9 / API 28）上实测：`cmd uimode night yes` 后 App **确实切到 night 资源**
> （见 `04/08` 两张深色截图，背景 #121417、浅色文字、进度条轨道 #2E4638）。因此"系统深色实机截图"在本环境**可以产出**，
> 上一轮的限制说明以本轮实物为准。

### 3. 截图数据说明（如实）

截图里的数据是**演示数据**，不是真实用户数据：由
`evidence/stage6-6.8/home-v1/seed-demo-data.py` 注入到模拟器的 App 私有 SQLite
（余额 842,650 分；本月总预算 300,000 分；本月支出 218,400 分 = 8 笔，含 2 笔今天、1 笔昨天）。
脚本只做"取回 db+wal → 本地 checkpoint → 写入演示行 → 回推"，不触碰 App 代码、不改任何业务口径；
安装包为本地 debug 构建（`aiMode=user_key`，与门禁测试包同模式）。

---

## 三、如实记录的差异与限制（非阻塞）

1. **流水行没有"时间"第二行**（参考图金额下方是 12:34 这类时刻）。原因：冻结数据模型只有 `tx_date`
   （LocalDate），`created_at` 是**记录时间/导入时间**，不是消费时间；把它当消费时间显示等于"记错"。
   因此本版只显示**日期**：日期由分组标题（今天/昨天/MM-DD）表达，符合"日期/时间"的要求方向。
   若后续要做行内时刻，需要产品裁决（新增交易时刻字段 vs 明确标注为"记录时间"）。
2. **品牌图标仍是占位**：顶部用的是线性图标资源（`ic_nav_budget` 的圆环）+ 文字 "Bookkeeper"。
   用户已提供最终品牌图标 `bookkeeper.jpeg`，按用户指令**本轮不动**，待批准后单独一轮接入
   （Launcher Icon / Splash / 首页品牌位 / AI 卡片）。
3. **参考图顶部还有"⋮"溢出按钮**，本轮按用户文字要求（"不加入无关按钮"）只保留品牌 + 月份。
4. 金额不加 `¥` 与数字之间的空格（参考图有空格）：以用户文字说明中的 `¥8,426.50` 写法为准。
5. 使用率显示一位小数（如 `72.8%`），与预算页同一口径；参考图写的是 `72%`（参考图自身是近似值）。
6. 首页最近流水按 `tx_date DESC, id DESC` 排序；同一天同一时刻录入的多笔之间顺序由 id 决定（既有口径，未改）。

## 四、风险与结论

- **P0/P1：无。**
- P2：
  1) 品牌图标为占位资源（用户已知，单独一轮处理）；
  2) 流水行无时刻显示（原因见上，需产品裁决后才能做）；
  3) 首页空态时内容偏少、下方留白较大（视觉观察项，非阻塞）。
- 结论：首页 V1 已按参考图落地，浅色/深色、390×844 与 375×812 均实测正常；既有功能与测试未下降。

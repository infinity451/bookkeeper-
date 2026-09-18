# Android 0.1.1 · P4「其余页面 UI 2.0」· 预算 / 手动记账 / AI 记账（证据）

**执行者**：子 agent `p4_budget_ai2` · **证据生成时间**：2026-09-18 23:02（本机时间）
**基线**：`ANDROID-0.1.1-TASKBOOK.md` v4.2（§1.2 决策 21 / 23 / 25、§2.3、§3、§4、§5）+
`evidence/android-0.1.1/p4/UI-SPEC.md`（P4 共享设计层与硬性约束）
**工具链**：`JAVA_HOME=C:\Program Files\Java\jdk-17`（17.0.16）、`GRADLE_USER_HOME=D:\Learn\bookkeeper\.gradle-home`、Gradle 8.7

---

## 1. 范围与改动（只列事实）

| 文件 | 改动 |
|---|---|
| `res/layout/activity_budget.xml` | **全量重构**：主色英雄卡（本月支出大数字 / 还能花 / 进度条 / 服务层汇总句 / 月份）→ 总预算卡 → 分类预算卡 → 分类进度卡 → 悬空预算 → 建议卡；零硬编码色值 |
| `ui/BudgetActivity.kt` | **仅渲染层**：新增英雄卡与分类进度行渲染（`setHeroRatio()` / `renderCategories()` / `categoryRow()`）与视图引用；业务计算、查询口径、跳转关系、既有控件 id 全部未改 |
| `res/layout/activity_manual_entry.xml` | **全量重构**：金额卡（26sp 大号数字输入）+ 明细卡（类型 / 日期 / 类目 / 支付方式 / 备注）+ 自动分类开关 + 主按钮 + 状态行 |
| `ui/ManualEntryActivity.kt` | +2 行：页头返回 `finish()`（与系统返回键同义，不新增跳转） |
| `res/layout/activity_ai_entry.xml` | **全量重构**：输入卡（输入 + 解析 + 4 个静态场景 chips）、结果卡（状态 / 摘要 / 说明 / 个人余额 / 候选）、底部三入口（流水 / 手动记账 / 确认记账）、隐私口径说明；新增页头返回 |
| `ui/AiEntryActivity.kt` | +2 行：页头返回 `finish()`；其余解析 / 候选 / 门禁 / 计数逻辑未改 |
| `res/values/strings.xml` | 追加 8 条文案：`ai_scene_title` / `ai_scene_1..4`、`manual_label_type` / `manual_label_category` / `manual_label_pay`、`budget_category_amounts`；修正 `ai_need_key_detail` → 「我的 → 设置 → AI 设置 → API Key」（决策 25 的唯一落点，原措辞仍指向已收敛的「数据」页） |
| `test/.../BudgetUiTest.kt` | 仅把取值辅助函数改为**可读容器子树**（`budget_categories` 由单个 TextView 变为逐行卡片容器）；**断言文本与语义逐字未改** |
| `test/.../DarkModeTest.kt` | 3 处 token 断言随 P4 设计层更新（页面底色 `home_background`、主色卡/主按钮前景 `on_primary`），并各**新增**一条底色 / 前景对比度粗检；**未删除、未禁用、未放宽任何原有可读性检查** |
| `test/.../P4BudgetAiManualUiTest.kt`（新增） | 10 条定向用例（见 §2） |
| `test/.../P4BudgetAiManualRenderTest.kt`（新增） | 浅色 / 深色渲染出图（见 §3） |

**未改**：`core/**`、`data/**`（含 `data/prefs/**`）、`assets/**`、Web（`app/`、`tests/`）、iOS（`ios/`）、
`build.gradle.kts`、`AndroidManifest.xml`、`gradle.properties`、共享设计层 `values/colors.xml` /
`values-night/colors.xml` / `values/themes.xml`（按分工由 root 维护，本次未动一行）。

---

## 2. 测试（真实执行，非"应该能过"）

```powershell
cd D:\Learn\bookkeeper\android
$env:JAVA_HOME='C:\Program Files\Java\jdk-17'
$env:GRADLE_USER_HOME='D:\Learn\bookkeeper\.gradle-home'
.\gradlew.bat :app:testDebugUnitTest `
  --tests "com.bookkeeper.app.ui.P4BudgetAiManualUiTest" `
  --tests "com.bookkeeper.app.ui.P4BudgetAiManualRenderTest" `
  --tests "com.bookkeeper.app.ui.DarkModeTest" `
  --tests "com.bookkeeper.app.ui.BudgetUiTest" `
  --tests "com.bookkeeper.app.ai.AiEntryActivityTest" `
  --tests "com.bookkeeper.app.gate.GateCounterFlowTest" `
  --tests "com.bookkeeper.app.ui.LedgerUiTest" `
  --tests "com.bookkeeper.app.ui.BalanceUiTest" `
  --rerun-tasks --no-build-cache --no-daemon --max-workers=2
```

结果：**BUILD SUCCESSFUL in 2m 10s**，8 个测试类 / **43 条用例 / 0 failure / 0 error**。

| 测试类 | 用例数 | failures | errors |
|---|---|---|---|
| `ui.P4BudgetAiManualUiTest`（新增） | 10 | 0 | 0 |
| `ui.P4BudgetAiManualRenderTest`（新增） | 2 | 0 | 0 |
| `ui.BudgetUiTest`（既有，回归） | 9 | 0 | 0 |
| `ai.AiEntryActivityTest`（既有，回归） | 5 | 0 | 0 |
| `gate.GateCounterFlowTest`（既有，回归） | 6 | 0 | 0 |
| `ui.LedgerUiTest`（既有，手动记账回归） | 6 | 0 | 0 |
| `ui.BalanceUiTest`（既有，AI 页余额回归） | 2 | 0 | 0 |
| `ui.DarkModeTest`（既有，深浅色可读性） | 3 | 0 | 0 |

新增用例覆盖的契约（每条都是真实断言）：

1. 分类预算逐行渲染：1 条分类预算 → 1 行；行内 = 类目名 + 使用率 + 金额明细 + 进度条；
2. 超支行进度条用 **danger** 语义色且占比封顶 100%（`bg_progress_overflow`）；
3. 未设置分类预算时显示空态文案（不占位、不崩）；
4. 英雄卡显示服务层「本月支出」大数字 + 「还能花」+ 未超支不出现超支标记；
5. 使用率 1% → 进度条占比 0.01（**UI 零计算，只做像素换算**）；
6. 超支时英雄卡进度条改 danger 色并显示「已超支」；
7. 手动记账**新建**时支付方式初始选中值 = 本机「默认支付方式」（实测：设微信 → 选中微信）；
8. 手动记账**编辑**既有流水按原值回填（实测：原值支付宝 + 默认现金 → 仍选中支付宝）；
9. `PayMethod` 契约仍为固定 5 值（现金 / 微信 / 支付宝 / 银行卡 / 其他），未被扩展；
10. AI 记账页入口集合：保留「流水 / 手动选类目 / 确认记账」，**不得**出现「导入 / 月报 / 预算 / 数据 / 查账」；
    场景 chips 为纯提示（`isClickable == false`）；隐私文案保留真实口径（含「仅在你点击解析时」，且**不含**「不会上传」）；
    空闲态只显示「流水」（手动 / 确认按既有状态机在解析后出现），三者同时可见时并排等宽（实测各 ~341px）；
    `ai_need_key_detail` 指向「我的 → 设置 → AI 设置」；页头返回可结束页面。

---

## 3. 视觉证据（浅色 + 深色）

渲染方式：`P4BudgetAiManualRenderTest`（Robolectric `@GraphicsMode(NATIVE)`，`@Config(sdk=34)`，
浅色用默认 qualifier / 深色用 `qualifiers="night"`，把真实 `decorView` measure/layout 到 1080×1920 后 draw 到 Bitmap 存 PNG）。
演示数据由该测试注入本机 SQLite（总预算 ¥3000、分类预算 ¥1200 / ¥50、2 笔当月支出），**非真实用户数据**，用例结束即删除本地库。

| 文件 | 字节 | 尺寸 | 说明 |
|---|---:|---|---|
| `shots/light/light-budget.png` | 103,922 | 1080×1920 | 预算页 · 浅色（英雄卡 20% 进度、交通出行 500% 超支红条、餐饮 29.2% 绿条） |
| `shots/dark/dark-budget.png` | 107,637 | 1080×1920 | 预算页 · 深色 |
| `shots/light/light-manual-entry.png` | 47,684 | 1080×1920 | 手动记账 · 浅色（新增「支付方式」字段，初始值=现金） |
| `shots/dark/dark-manual-entry.png` | 47,949 | 1080×1920 | 手动记账 · 深色 |
| `shots/light/light-ai-entry.png` | 57,572 | 1080×1920 | AI 记账 · 浅色（输入卡 + 4 个场景 chips + 结果卡 + 隐私口径；空闲态底栏只显示「流水」） |
| `shots/dark/dark-ai-entry.png` | 58,175 | 1080×1920 | AI 记账 · 深色 |
| `shots/zoom/zoom-hero-bar-light.png` | 58,678 | 2160×240 | 英雄卡进度条放大（诊断用，确认 fill=20% / track 满宽） |
| `shots/zoom/zoom-ai-actions-idle-light.png` | 12,013 | 2160×220 | AI 页底栏空闲态放大（诊断用） |

---

## 4. 未做 / 已知局限（如实标注）

- 上述截图是 **JVM（Robolectric 原生图形）渲染**，不是真机 / 模拟器截图；按任务书口径，交付级真机取证在 **P5** 统一进行。
- 本组只做「预算 / 手动记账 / AI 记账」三页；首页、流水、月报、导入、查账、隐私与安全、锁屏、「我的」家族等页面由其它执行者负责。
- **未跑全量** `clean + :app:testDebugUnitTest`（按分工由 root 在收口阶段串行执行；0.1.0/P3 基线为 49 类 / 231 用例 / 0 fail / skipped 4）。
- 已知设计层依赖：英雄卡与主按钮的对比度依赖 `on_primary` 这一共享 token；若后续调整 `values-night/colors.xml` 的 `primary` / `on_primary`，需同步复跑 `DarkModeTest` 与上面的渲染用例。
- 本组未执行任何 git 命令（提交由 root 统一进行）。

# Reviewer 对 Android 0.1.1 · P1 的评审条目（原文抽取，只读）

- 来源文件：D:\Learn\bookkeeper\Reviewer.md
- 首次抽取（本任务开始时）：行 3245 – 3361
- 复抽取（检测到 Reviewer.md 被外部修改后）：行 3373 – 3489（当前文件）
- 两次抽取**正文逐字一致**：True
- 外部修改事实：Reviewer.md 的修改时间 = 2026-09-22 18:57:14；按 git diff 统计，本次外部修改是在第 836 行后**插入 3188 行 iOS 评审内容**（使 P1 条目整体下移），**不是**对 P1 条目的改写。
- 复抽取时间：2026-09-22 19:12:07

---

### Review: 2026-09-18 · Android 0.1.1 · P1（本机偏好 + 「我的」及二级页面 + 底部导航 + 版本号）

- 基线：P1 提交 `aab54f5`（= 本地 HEAD 前一位；`origin/master` 仍为 `3f5e0f9`，本批**未推送**）；
  任务书 `ANDROID-0.1.1-TASKBOOK.md` v4.1（`9e25527` 入库 / `4b2de9f` 增补 §4 白名单）；PROGRESS 结构修正 `82ac503`
- 审查范围：P1 全量 diff（40 文件）、任务书 §2/§4/§5/§8 与阶段计划（P0–P5）、
  以及**本机强制重跑**的 Android 全量单测。**只读，未修改任何代码**（本文件除外）。
- 结论：**Conditional Pass**（无 P0/P1；1 条 P2 属白名单/范围手续问题，需领导追认或回退；另有 5 条 P3）

#### 逐项核对（独立验证，未采信汇报）

- **① 本机偏好 4 类、真本机隔离** ✓：`LocalPrefs.kt`（新增，白名单内唯一 prefs 文件）只读写
  App 私有 `SharedPreferences("bookkeeper_local_prefs")`，含**外观 / 首页模块显隐 / 昵称 / 默认支付方式**
  4 类 ✓；非法外观值忽略 ✓、未知模块名忽略 ✓、昵称 trim + 空回落 ✓、支付方式越界回落 `CASH` ✓、
  `clear` 覆盖全部 4 类 ✓。**`LocalPrefs` 的引用点全部在 `ui/**`** ✓（机读：`core/**`、`data/db/**`、
  导出/恢复路径**零引用** ✓）→ 不进账本、不进导出、不参与业务计算 ✓；`DraftStore.kt` **零改动** ✓。
- **② 默认支付方式的作用面** ✓：`ManualEntryActivity` 仅在 `editingId == null`（**新建**）时设置下拉初始选中项 ✓；
  收入被**硬固定为 `PayMethod.OTHER`**（`payMethod = if (txType == INCOME) OTHER else …` ✓ —— 该行是既有代码，
  本批未改 ✓）；**编辑**走既有回填分支（`payIndex` 取原值 ✓）；**导入路径 `importer/**` 与 `ImportActivity.kt` 零改动** ✓。
  仅 +8 行、无其它分支改动 ✓。
- **③ 本地昵称严格符合任务书（决策 22）** ✓：可编辑 + 保存后即时生效 ✓；持久化在本机偏好 ✓；
  空输入回落到 `Bookkeeper` ✓；**唯二显示位置**（机读：`ProfileActivity` 与 `ProfileAccountActivity`）✓；
  退出导出：`ui/**` 之外零引用 ✓ + 专项用例 `nicknameNeverEntersExportFile` ✓；
  **无账号语义**：无登录/注册/唯一标识（机读无 `ANDROID_ID`/`deviceId`/`uuid` ✓），§8-Q11「个人偏好」按口径**不实现** ✓。
- **④ 「我的」与 8 个入口真实可达** ✓：`ProfileActivity` 恰好 8 行（账号·个人信息 / 设置 / 导入·导出 /
  隐私与安全 / 权限管理 / 帮助与反馈 / 版本更新 / 关于 ✓），跳转分别为真实 Activity 或
  `InfoPageActivity.intent(kind)` ✓（无占位/死链 ✓）；用例 `eightEntriesExistAndEachJumpToRealPage`
  与 `infoEntriesCarryTheirPageKind` 逐条断言 ✓；底部说明卡为**静态卡（不可点、无箭头）** ✓（§8-Q12 ✓）；
  余额大卡按 §8-Q10 **保留**且与首页同源（`BalanceService` + `BudgetService.budgetProgress` ✓，
  未设总预算显示「—/未设置」不推算 ✓；调整沿用 §8-Q9 的 `AlertDialog` ✓）。
- **⑤ 导入/导出迁移后行为与测试强度** ✓：`ImportExportActivity` 复用**同一** `BackupService.export / parse / preview`
  调用与同一流程（点击才产文件 → 解析预览 → 确认 → 单事务合并 ✓），字符串资源沿用 ✓ → **行为等价** ✓。
  测试**迁移而非放宽**：`SecurityUiTest` 8 → 4 条 —— 4 条导出/恢复用例**平移到** `ImportExportUiTest` ✓、
  2 条 API Key 用例**平移到** `SettingsUiTest` ✓，并**新增 2 条反向断言**
  （`exportRestoreAndApiKeyEntriesAreGone`：页面内不得再出现「导出」「恢复」按钮 ✓；
  `aiModeIsReadOnlyExplanationNotAnEntry` ✓）；无删除、无放宽 ✓。
- **⑥ API Key 已迁「设置 → AI 设置」** ✓：`SettingsActivity` 的 AI 设置组为 Key 的**唯一落点**
  （输入/保存/删除 + 掩码 ✓，不显示完整 Key ✓，模式 A 隐藏 Key 编辑 ✓，接入模式只读 ✓）；
  `SecurityActivity` 由 242 行收敛到 +7/−235 ✓，**删除导出/恢复入口与 Key 全部控件** ✓，
  保留隐私边界与数据发送说明 ✓、生物识别锁（6.7 逻辑零改动 ✓）、门禁计数只读 ✓、AI 模式只读说明 ✓，
  并以文案指引新落点 ✓。
- **⑦ 底部导航** ✓：`home_nav_import` → **`home_nav_profile`**（文案「我的」、图标 `ic_nav_profile`）✓，
  落地页 `ImportActivity` → `ProfileActivity` ✓；其余 4 项与中心「记」FAB **未改** ✓；`nav_import_label` 停用/删除 ✓；
  `HomeV1Test` 同步更新并**新增「不得再出现『导入账单』」断言** ✓。
- **⑧ 未提前做 P2/P3/P4** ✓：`AiEntryActivity` / `LedgerListActivity` / `ReportActivity` **零改动** ✓
  （机读 diff：三文件无变化 ✓）→ AI 页入口收敛、流水页「导入/查账」入口、月报图表均**未动** ✓；
  `HomeActivity` 仅导航 2 行 ✓ → **首页未做 4 模块渲染**（开关只落偏好与设置页 ✓，自述一致 ✓）；
  P1 diff 中无任何图表/Canvas 代码 ✓（机读计数 0 ✓）。
- **⑨ 范围 vs 任务书白名单** ✗ 见 P2-1（**1 个文件在白名单之外**）；其余严格符合 ✓：
  `core/**` / `data/db/**` / `DraftStore.kt` / 冻结资产 / Web / iOS **零改动** ✓（机读 diff 确认 ✓）；
  Manifest **仅新增 6 个 Activity 声明**（全部 `exported="false"`、launcher 不变 ✓）；
  `build.gradle.kts` 仅 2 处版本号（1→2 / 0.1.0→0.1.1 ✓）；无新增依赖 ✓。
- **⑩ 全量测试独立复跑** ✓：本机以 `:app:testDebugUnitTest --rerun-tasks --no-build-cache --no-daemon --max-workers=1`
  （+ `-Pkotlin.compiler.execution.strategy=in-process` 与 `-Dorg.gradle.jvmargs=…` 环境参数）**强制重跑**，
  先删旧结果目录：`BUILD SUCCESSFUL in 30m 35s`、`29 actionable tasks: 29 executed`、退出码 0 ✓；
  由 XML 独立统计 = **48 个测试类 / 221 tests / 0 failures / 0 errors / 4 skipped** ✓ —— 与汇报**逐项一致** ✓。
  新增用例（27 条）与迁移后净增（+23：198 → 221 ✓）**算术自洽** ✓；用例均为**业务语义级**
  （如"默认支付方式只影响新建初始值""昵称不进导出""开关不改账本数据（账本指纹一致）""8 条目逐一跳转真页"）✓。
  另：`compileDebugUnitTestKotlin` 成功 ✓ = P1 代码与测试**可编译** ✓。

#### P0

- 无

#### P1

- 无

#### P2

- **P2-1 改动越出任务书白名单 1 处（`BookkeeperApp.kt`）** ✗：任务书 §4「允许改动的目录」为
  `ui/**`、`res/**`、`AndroidManifest.xml`（仅新增声明）、`build.gradle.kts`（仅 2 处版本号）、`src/test/**`、
  以及**仅允许新增**的 `data/prefs/LocalPrefs.kt` —— **不含** `com/bookkeeper/app/BookkeeperApp.kt`；
  而 P1 在该文件加了 2 行（`AppearanceSupport.apply(this)`，为使「设置 → 外观」在启动时生效）。
  任务书同段明确"**越界前先停下报告**"，本轮**未按例外上报** ✗（P1 记录仅在实现描述中提到该调用点）。
  **实际影响**：无业务逻辑改动、无范围扩张（2 行 + 注释）✓，属**手续/白名单口径**问题。
  **最小修复（二选一，均由领导定）**：① 领导**追认**并将该文件补入 §4 白名单（文档 1 行 + 记录）；或
  ② 回退该 2 行，改为在（白名单内的）`ui/**` 层应用外观偏好。

#### P3（记录性；**不建议本批处理**）

- **P3-1 四张信息页共用 `activity_info_page.xml`**（页头 + 内容容器，正文各自实现）——满足"每页可达 + 内容不占位" ✓，
  执行者已自述；若要求逐页独立布局，可在 **P4** 视觉重构时拆分。
- **P3-2 帮助与反馈的"反馈渠道"为占位常量**（本轮不接后端 ✓，已自述 ✓）。
- **P3-3 导入入口收敛只完成一半**（我的 → 导入/导出已是唯一入口 ✓；流水页既有「导入」与 AI 页的
  导入/月报/预算/数据/查账跳转仍待 **P2** 删除 ✓，流水页右上角「查账」同属 P2 ✓）——与阶段计划一致 ✓，非越界。
- **P3-4 「我的」余额卡的「本月已花/剩余」取 `BudgetService`**（未设总预算显示「—/未设置」，不做推算 ✓，
  与首页同口径 ✓）；首页 P3 的「本月支出」独立模块届时需与本卡口径复核（执行者已登记 ✓）。
- **P3-5 本批未推送**：`origin/master` 仍为 `3f5e0f9`，P1 仅存在本地（`aab54f5` / `82ac503`）——
  按项目习惯应在阶段收口后推送（记录，非缺陷）。

#### 需要领导决定

- **P2-1**：追认（并补入 §4 白名单）还是要求回退该 2 行——二者均为最小动作，建议追认（该改动是
  "外观偏好启动即生效"的必要接线，且无业务语义）。其余无需裁决。

#### 独立验证

- 逐文件核对 P1 全量 diff（40 文件）与任务书白名单/不做事项/§8 待确认项（Q9–Q12）逐条比对。
- 机读检查：`LocalPrefs` 引用面、昵称显示点、禁用标识符、导入/导出迁移后的 `BackupService` 调用一致性、
  Manifest 仅新增声明、`build.gradle.kts` 仅 2 处版本号、P2/P3 目标文件（AI 页/流水页/月报页）零改动、无图表代码。
- **本机强制重跑全量单测**（`--rerun-tasks --no-build-cache`，先清旧结果）→ 48 类 / 221 / 0 / 0 / 4 ✓，
  退出码 0、`BUILD SUCCESSFUL`；由测试 XML **独立统计**（非采信日志文字）✓。
- **如实标注**：首次复跑因 `JAVA_HOME` 指向不存在的路径而失败（无结果产出），改用
  `C:\Program Files\Java\jdk-17`（17.0.16）后成功 ✓；未做真机/模拟器 UI 走查（本轮仅功能与信息层级，
  视觉与真机按 P5 计划 ✓）。

#### 最小修复

- P2-1：按领导选择追认补白名单，或回退 `BookkeeperApp.kt` 的 2 行改为 `ui/**` 内应用。
- P3-* 保持记录（P2 阶段处理入口收敛；P4 处理视觉/图表）。

#### 下一步

- **Android 0.1.1 P1 结论：Conditional Pass**。P2-1 经领导确认（追认 / 或回退重做）后，**P1 可以关闭**，
  允许进入 **P2（入口收敛：导入唯一入口、隐私与安全收敛、API Key 归位后的联动、流水页右上角查账）**；
  是否推进由项目负责人决定。

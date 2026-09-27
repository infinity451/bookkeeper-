#### Android 0.1.1 · P0 开工前核查与基线确认（2026-09-17 · 已完成 P0，进入 P1）

- **本轮性质**：Android **0.1.1**（`versionCode` 1 → 2 / `versionName` 0.1.0 → 0.1.1）；执行唯一基线 =
  `ANDROID-0.1.1-TASKBOOK.md` **v4**（v4.1 仅含开工前决策层确认的白名单修正与澄清记录）。**iOS 本轮冻结、Web 不动**，
  本轮**只做 Android**。基线 = Android 0.1.0（`dist/bookkeeper-0.1.0.apk`，commit 427db10 / 内容基线 8197656）。
- **首笔文档提交**：`9e25527` —— `ANDROID-0.1.1-TASKBOOK.md` 原文入库（不删不改），使执行基线可追溯；
  其后的 v4.1 修正（§4 白名单 + §10 变更记录）与本节一并提交，**未改任何已锁定的范围 / 验收 / 不做事项**。
- **开工前基线实测（本机真实执行，非引自历史记录）**：
  - **Android 0.1.0 全量单测 = 42 个测试类 / 198 tests / 0 failures / 0 errors / 4 skipped**，
    与任务书 §6 记录**逐项一致**。
    命令：`cd android && .\gradlew.bat :app:testDebugUnitTest --rerun-tasks --no-build-cache '-Pkotlin.compiler.execution.strategy=in-process'`
    （`JAVA_HOME=C:\Program Files\Java\jdk-17`、`GRADLE_USER_HOME=D:\Learn\bookkeeper\.gradle-home`）；
    日志：`evidence/android-0.1.1/baseline-0.1.0-tests.log`。
    4 个 skipped 已逐项核对（**均为既有可选 / 门控用例，非本轮删除**）：`LiveGatewayIntegrationTest` 2、
    `AskLiveEvalTest` 1、`ImportCrossEndTest` 1（`testdata` 门控）。
  - **`dist/bookkeeper-0.1.0.apk` 复算 SHA-256 = `53979D98A6C1551919C9EF14546C21997C20F97A7CFAA1E45C80D3391E222E13`**，
    与 `dist/apk-sha256.txt` 登记**逐字一致**（基线产物未被改动）。
  - 工具链复核：JDK 17.0.16（`C:\Program Files\Java\jdk-17`）在位；`adb` 可用但**当前无设备**；
    雷电模拟器 9 装在 `E:\leidian\LDPlayer9`（实例未启动，配置 1440×2560 / dpi 640 ≈ 360×640dp）→ P5 视觉取证可执行。
- **可复用性核查（"零 core 改动"是否成立）**：`ReportModels` 已提供 `expenseByCategory`（含 `sharePct`）与 12 月
  `trend`（逐月支出 / 收入分）→ 月报自绘饼图与趋势图**无需改 `core/**`**；`BudgetService.budgetProgress` 与
  `BudgetService.formatG`（internal）可直接复用；`PayMethod` 5 值契约枚举在 `core/model`，
  默认支付方式**无需扩展枚举**。
- **任务书与仓库现实的一致性**：**无实质冲突**（0.1.0 基线、测试计数、允许改动目录、`PayMethod` 契约、月报数据结构
  均与任务书一致）。开工前发现 **5 处需澄清项**，已由决策层 2026-09-17 逐条裁决：
  ① 浅色参考稿缺失页按现有设计体系推导；② 允许新增 `data/prefs/LocalPrefs.kt`（并同步修正 §4 白名单）；
  ③ AI 记账页既有「查账」按钮**删除**（查账统一迁至流水页右上角）；④ 首页「本月支出」拆为**独立显隐模块**；
  ⑤ `ANDROID-0.1.1-TASKBOOK.md` 立即作为首笔文档提交入库。**其余按 v4 默认执行**。
- **参考稿核查**：工作区 3 个 PNG 中 `19_52_05` 与 `19_52_20` **字节完全相同**（SHA-256 一致），实际只有
  **深色 8 屏合图 1 张** + **「我的」浅色 2 屏 1 张**；**浅色 8 屏合图缺失**，按决策 ① 以任务书 §3 设计语言推导。
- **环境风险（已解决，非项目缺陷）**：本机空闲内存约 2.8GB，首次按默认参数跑测试时 **Kotlin 守护进程连接被重置**
  （`DaemonCrashedException`，构建中断）；改用 `-Pkotlin.compiler.execution.strategy=in-process` 后**稳定通过**
  （2 分 30 秒）。另：PowerShell 直接传 `-D…=` / `-P…=` 会被 `gradlew.bat` 参数解析拆断，**必须用单引号包裹**。
- **阶段计划（P0–P5）**：**P0 开工核查与基线（本节，已完成）**；P1 本机偏好 + 底部导航改「我的」+「我的」8 条目 +
  新页声明 + 版本号；P2 入口收敛（导入唯一入口 / 隐私与安全收敛 / API Key 迁「设置 → AI 设置」/ 流水页右上角查账）；
  P3 首页完整重构（4 模块显隐 + 移除 AI 卡片 + 全局语义色体系）；P4 其余页面 UI 2.0（含月报自绘饼图与趋势图）；
  P5 取证交付（全量测试 / 浅深截图 / `aapt` badging / Release APK + SHA-256 / 文档收尾 / 冻结资产校验）。
  每阶段结束**先跑对应测试再记录**，不提前标记完成。
- **未做（如实）**：**尚未开始 0.1.1 编码**（P0 只做核查、文档与证据目录）；未改 `core/**`、`data/db/**`、
  `data/prefs/DraftStore.kt`、Web、iOS、冻结材料；未提交前任遗留的 `BLOCKED.md` / `Reviewer.md` 工作区改动，
  也未提交仓库根目录未跟踪的图标设计稿 / 调研文档（均非本轮产物）。

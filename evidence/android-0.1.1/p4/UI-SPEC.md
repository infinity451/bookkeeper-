# Android 0.1.1 · P4「其余页面 UI 2.0」共享规范（冻结，执行者只读）

> 本文件由 root 维护。P4 期间所有页面重构**必须**遵守本文件的 token / 命名 / 约束；
> 需要修改本文件时先向 root 报告，不要自行改。

## 1. 共享设计层（已落地，直接复用，不得修改既有条目）

### 1.1 语义色（`values/colors.xml` + `values-night/colors.xml` 同名覆盖）

| 用途 | token |
|---|---|
| 正文 / 次级文字 | `ink` / `muted` |
| 页面底 / 状态栏 | `paper` / `home_background` / `status_bar` |
| 卡片底 / 次级容器 / 分割线 | `surface` / `surface_variant` / `outline` |
| 品牌主色（含卡内文字） | `primary` / `on_primary` / `primary_container` / `on_primary_container` |
| 主色卡渐变 | `primary` → `primary_gradient_end` |
| 主色卡内次要文字 | `on_primary_muted` |
| 超支 / 危险态 | `danger` / `danger_container` / `on_danger_container` |
| 输入框 / 次级容器底 | `field` |
| 进度条轨道 | `home_progress_track` |

### 1.2 共享 drawable（`res/drawable/`）

`bg_card`(18dp 卡片) · `bg_card_primary`(主色渐变英雄卡) · `bg_budget_card`(primary_container 卡) ·
`bg_chip`(胶囊) · `bg_field`(12dp 输入/次级容器) · `bg_button_primary` · `bg_button_secondary` ·
`bg_fab`(圆形主色) · `bg_icon_circle`(圆形浅底) · `bg_progress_fill` · `bg_progress_track` · `bg_progress_overflow`(danger)

### 1.3 共享 style（`values/themes.xml`，P4 新增区块）

文字：`UiPageTitle`(20sp 粗) · `UiSectionTitle`(16sp 粗) · `UiCardTitle`(13sp muted) · `UiCaption`(12sp muted) ·
`UiValueLarge`(32sp 粗) · `UiValueMedium`(20sp 粗) · `UiRowTitle`(15sp) · `UiRowSubtitle`(12sp muted) · `UiRowValue`(15sp 粗)

容器与控件：`UiCard` · `UiHeroCard` · `UiChip` · `UiProgressTrack` · `UiPrimaryButton` · `UiSecondaryButton`

页面骨架（P1 起已有，沿用）：`PageHeader` · `PageBack` · `PageTitle` · `PageContent`

## 2. 硬性约束（越界即视为 P4 不通过）

1. **不改** `core/**`、`data/**`（含 `data/prefs/**` 既有文件）、`assets/builtin_rules.json`、冻结材料 / 金标 / 基线。
2. **不改** Activity 跳转关系（P4 只做视觉与呈现；入口关系已在 P1/P2/P3 定稿）。
3. **不改** 既有控件 `android:id`、字符串资源含义、业务口径与数据（UI 只做展示）。
4. **零新增依赖**：不得改 `build.gradle.kts`、`AndroidManifest.xml`、`gradle.properties`；不引入 Material / Compose / 图表库 / 图片库。
5. **布局中不得出现硬编码色值**（`#RRGGBB`）；一律引用语义 token。新 drawable 里的 `<solid>` 也必须是 `@color/...`。
6. **不得弱化测试**：不删除、不禁用（`@Ignore`）、不放宽任何既有断言；全量用例数不得低于 **231**。
7. 手机竖屏优先；沿用既有 `ScrollView` 层级，不引入复杂嵌套滚动；不为深色单独写一套布局（靠 `values-night` 同名 token）。

## 3. 共享文件写入规则（避免并行冲突）

- **允许新增**：自己页面的 layout 新文件、`res/drawable/bg_<模块>_*.xml`（背景）与 `res/drawable/ic_p4_<名称>.xml`（图标）、
  测试文件、`evidence/**`。
- **只准追加、不准修改既有行**：`values/colors.xml`、`values-night/colors.xml`（新色命名 `p4_<模块>_*`）、
  `values/themes.xml`（新样式命名 `Ui2<模块>*`）。追加前先重新读取文件确认当前内容。
- **禁止修改**：1.1/1.2/1.3 列出的既有 token / drawable / style 的取值与定义；他人页面的 layout 与 Activity。
- 共享文件被他人改动导致 `apply_patch` 失败时：重新读取后再追加，不要覆盖整份文件。

### 3.1 代码侧共享组件（P4 新增，**必须复用，不要各写一套**）

`com.bookkeeper.app.ui.SettingRows`（P4 升级，root 维护；「我的 / 设置 / 首页显示内容 / 导入导出 / 信息页」系列已全部接入）：

- 容器：`card()`（`bg_card` 18dp 圆角，内边距 8dp）、`heroCard()`（`bg_card_primary` 主色渐变英雄卡）+
  `onHeroPrimary()` / `onHeroMuted()`（英雄卡内文字取色，保证深浅两套主题都可读）；
- 行：`row(..., iconRes = ic_p4_xxx, dividerBefore = true)`（最小行高 52dp，左侧 32dp 圆形浅底图标）、
  `switchRow(..., dividerBefore = true)`、`radioRow()`、`divider()`、`sectionTitle()`、`note()`、`gap()`；
- 控件：`field()`（`bg_field` 44dp 输入框：`ink` 文字 / `muted` hint）、`primaryButton()`、`secondaryButton()`。

**兼容约定**：`row()` / `switchRow()` 的既有参数与语义不变（P4 只新增可选参数），既有 `android:id` 与字符串含义不得改；
单测若以 `findViewById<TextView>` 断言按钮，优先用 `TextView` + 按钮背景（AppCompat `Button` 亦是 `TextView` 子类，可作次选）。

### 3.2 构建纪律（本机多 agent 并行，实测踩过的坑）

- **必须用串行包装脚本**（自带 JDK 17 + 文件锁，避免 `app/build` 与 build cache 互相污染）：

  ```powershell
  powershell -ExecutionPolicy Bypass -File D:\Learn\bookkeeper\.toolchain\gw.ps1 :app:compileDebugKotlin --no-daemon --max-workers=2
  ```

- 不要直接 `.\gradlew.bat`（本机默认 `JAVA_HOME` 是 JDK 8，会在 AGP 变体解析阶段失败）。
- **不要 `clean`**；遇到 `Unable to delete ...R.jar` / `Failed to restore task outputs ... 0.zip` /
  莫名其妙的 `Unresolved reference` 伪错误，用 `gw.ps1` 重跑一次。
- **不要留下已删除的资源中间态**：先写新 layout / drawable，再改 Kotlin 引用。

## 4. 每个页面 / 页面组要交付什么

1. layout 重构（卡片化 / 字阶 / 间距 / 按钮 / 输入框 / 列表 / 空态 / 错误态统一到 §1）。
2. Activity 最小接线（仅新增视图引用与展示逻辑；不改业务计算与跳转）。
3. 测试：新增或更新本页面的 Robolectric 用例（真实验证渲染 + 关键契约），不得删除既有用例。
4. 视觉证据：浅色 + 深色各出图（JVM 渲染，复用 `DarkModeRenderTest` 的做法：
   `@GraphicsMode(NATIVE)` + `@Config(qualifiers = "night")`，`-DdarkShotDir=` 指定输出目录），落 `evidence/android-0.1.1/p4/<你的模块>/`。
5. `README.md`：写清做了什么 / 证据文件名与命令 / 未做与已知局限（不写过程日志）。

## 5. 验证与并发约定

- 编译/测试命令：`cd android; .\gradlew.bat :app:compileDebugKotlin` 与
  `.\gradlew.bat :app:testDebugUnitTest --tests com.bookkeeper.app.ui.<你的用例类> --rerun-tasks --no-build-cache`。
- 本机 14.8G 内存、多 agent 并行：**不要执行 `clean`**，加 `--no-daemon --max-workers=2`；若出现 gradle 锁等待或超时，等 1-2 分钟后重试一次。
- 全量 `clean + testDebugUnitTest` 由 root 在收口时统一串行执行，不由页面执行者跑。
- 真实执行证据必须留存（日志 / PNG 实测尺寸与字节数）；**不得**凭"应该能通过"下结论。

## 6. 回报格式（给 root，≤ 12 行）

①范围（页面/文件）②改了哪些文件（分类计数）③测试与证据（命令 + 真实结果数字）④未做/存疑 ⑤是否阻塞。

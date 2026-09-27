# 0.1.2 UI Sync 前置整改 · Reviewer Findings Closure 01

> **依据**：Owner「执行 `0.1.2 UI Sync 前置整改 Reviewer Findings Closure`」指令 + `0.1.2-REVIEW-REPORT.md`（F-012-1 ～ F-012-4）。
> **性质**：关闭本轮 Reviewer 的 4 项 finding；**只做最小修复**，不扩大范围。
> **边界**：未开始 0.1.2 UI Sync；未修改 P0–P5 历史冻结包；未执行 `git add / commit / push`；未处理明确排除项（N-P4-6 / N-P5-3 / N-P5-4 / 安全锁 gone·空状态 / Settings ScrollView / K10·K11·N4·N5 / K8 已登记部分项）。

---

## 1. F-012-1（Major）· BottomNav 补齐至 5/5 一级页面

### 1.1 改动

| 文件 | 改动 |
|---|---|
| `res/layout/activity_report.xml` | 根 `ScrollView` → 外层垂直 `LinearLayout`（内容 `ScrollView` `height=0dp` / `weight=1`）+ `<include layout="@layout/view_bottom_nav" />`；内容整体缩进 +4 |
| `res/layout/activity_ledger_list.xml` | 原根 `LinearLayout` 的 `padding*` 下移到新的**内容容器**（`height=0dp` / `weight=1`），根保留全宽；底部追加 `<include layout="@layout/view_bottom_nav" />` |
| `res/layout/activity_profile.xml` | 结构本已合规（`PageHeader` + `ScrollView` `weight=1`），仅在末尾追加 `<include layout="@layout/view_bottom_nav" />` |
| `ui/ReportActivity.kt` | `setContentView` 后新增 `BottomNav.bind(this, BottomNav.Tab.REPORT)` |
| `ui/LedgerListActivity.kt` | 同上，`BottomNav.Tab.LEDGER` |
| `ui/ProfileActivity.kt` | 同上，`BottomNav.Tab.PROFILE` |

- **统一复用** `com.bookkeeper.app.ui.BottomNav` 与 `res/layout/view_bottom_nav.xml`（与 Budget / AI 记账同一套）；
  首页 `activity_home.xml` 继续使用既有 `home_nav_*` 绑定，**行为不变**。
- 导航项保持 `月报｜流水｜记｜预算｜我的`；当前页高亮由 `BottomNav.bind(..., Tab.X)` 决定。
- **Insets / 避让**：三页的导航均为**内容容器的兄弟视图**（内容容器 `weight=1` 占满导航之上的空间），
  并由 `BottomNav.applyBottomInset()` 把系统栏底部 inset 累加到导航自身 padding（幂等，
  原 padding 存于 `R.id.inset_base_padding`）—— 内容**不被导航遮挡**，非全面屏设备 inset=0 行为不变。
- **业务语义零改动**：三处改动均为「视图装配 + 导航绑定」，未触碰任何业务分支。

### 1.2 验证（独立复核）

| 项 | 结果 |
|---|---|
| `grep -rln view_bottom_nav res/layout/` | **5 个**：`activity_ai_entry` / `activity_budget` / `activity_ledger_list` / `activity_profile` / `activity_report` ✅ |
| 一级页面导航覆盖 | **6/6**（含首页 `home_nav_*`）：`activity_home` ✅ `activity_report` ✅ `activity_ledger_list` ✅ `activity_ai_entry` ✅ `activity_budget` ✅ `activity_profile` ✅ |
| `BottomNav.bind` 调用点 | 5 处，Tab 分别为 RECORD / BUDGET / LEDGER / PROFILE / REPORT ✅ |
| Android 全量测试 | `:app:testDebugUnitTest --rerun-tasks` → **BUILD SUCCESSFUL in 1m35s**；**54 类 / 257 tests / 0 failed / 0 errors / 4 skipped** ✅ |

---

## 2. F-012-2（Minor）· Penpot A1「调整余额弹窗」金额对齐 Amount Spec

### 2.1 改动

| 板 | 对象 | 前 | 后 |
|---|---|---|---|
| `首页 Home · 调整余额弹窗 · Light · 390×784` | 回填文本（图层名 `12480.00`） | `12480.00` | **`12480`** |
| `首页 Home · 调整余额弹窗 · Dark · 390×784` | 同上 | `12480.00` | **`12480`** |

- 处理后对象宽度由自动宽度收缩至 **59**（原 `12480.00` 更宽），与 Android `MoneyText.input()` 的 `12480` 一致。
- **仅改这 2 个对象**；未改其它任何板、未新增/删除对象、未改 Token / 组件。
- Light/Dark **成对**修改，坐标不变。

### 2.2 验证

| 项 | 结果 |
|---|---|
| 文本复核（Penpot 现场只读） | `12480.00` 命中 **0**；两板均为 `12480` ✅ |
| 重新导出 | `penpot/boards-after/首页 Home · 调整余额弹窗 · {Light,Dark} · 390×784.png`（2 张，已覆盖为本轮最新状态） |
| 尺寸 | 均 **390×784** ✅ |
| Light/Dark 结构对应 | polarity-neutral 结构掩码失配率 **0.0132**（< 0.15 阈值，结构对应）✅ |
| 78 板整体复验 | 见 §4 |

---

## 3. F-012-3（Observation）· Freeze 「上游零变化」表述更正

在 `0.1.2-FREEZE.md`：

1. §1 表格行由「上游零变化」改为「**上游冻结证据**」，并注明「各 bundle 与**其自身 MANIFEST** 的自洽性复核」；
2. §2.3 追加 **§2.3.1 口径限定**，明确区分两个不同概念：

| 概念 | 本批复核结论 |
|---|---|
| **(a) 设计板 / 证据文件未变** | ✅ **成立**（本轮未写入任何历史 bundle） |
| **(b) bundle 内记录文件是否后续追加 / 更新过** | ⚠️ **确实发生过** —— `ui2-p4` 有 4 个记录类文件、`ui2-p5` 有 3 个记录类文件 + 7 个新增文件（含 6 个 A 组 Android 依据副本，即 P5-FREEZE §6「补充登记」）曾按其自身轮次追加/重算 |

3. 明确「**不改写历史冻结包**」；`review/p0|p1|p2|ui2-p3|ui2-p4-0` 未发现任何变更。

---

## 4. F-012-4（Observation）· `SettingRows.row` 全调用点 Chevron 核对

- 核对脚本：`chevron-audit.py`（按 `SettingRows.row(` 平衡括号提取全部实参）；
- 结果留档：**`closure-01/SETTINGROWS-CALLSITE-AUDIT.md`**；
- 结论：**27 个调用点**（主代码 26 + 测试 1），**未显式传 `withChevron` 的调用点全部走自动规则**；
  **「绘制箭头但无 `onClick`」的例外 = 0** ✅；`res/layout/` 唯一手写箭头为 `activity_home.xml` 的「本月预算」卡（整卡 `clickable=true`），语义一致。
- **无需修正**（未发现例外，故未改动任何无关 UI）。

---

## 5. Penpot 复验（A1 改动后 · 全 78 板）

| 校验项 | 结果 |
|---|---|
| 画板总数 | **78** ✅ |
| 两两重叠 `overlapCount` | **0** ✅ |
| 尺寸 `390×784` | **78/78** ✅ |
| `clipContent` | **78/78 = true** ✅ |
| 负坐标对象 | **0** ✅ |
| 越界对象 `over != 0` | **仅 4 板**：`首页 Home · 默认`（L/D 各 37，最近流水第 4/5 条）、`设置 Settings`（L/D 各 11，长页 ScrollView 裁切）——**与整改前一致，未因 A1 改动新增** ✅ |
| 重名 | 无 ✅ |

---

## 6. Android 变更集更新

- 变更集由 **35 → 38 文件**（33 改 + 5 新增）：本轮新增 3 个已修改 layout（`activity_report.xml` / `activity_ledger_list.xml` / `activity_profile.xml`）；
  `ReportActivity.kt` / `LedgerListActivity.kt` / `ProfileActivity.kt` 原已在变更集内（内容更新，文件数不变）。
- `ANDROID-CHANGE-HASHES.json` 与 `reference/android/`（38 份只读副本）已同步刷新。
- `git HEAD` 仍为 `1a272b608697fbdd225415d63d11da46c794b000`；**未执行** add / commit / push。

---

## 7. 验收对照（Owner 指定）

| 验收项 | 结果 |
|---|---|
| 5/5 一级页面均有统一 BottomNav | ✅ **达成**（6/6 含首页；三页新增均复用 `BottomNav` + `view_bottom_nav`） |
| 内容不被 BottomNav 遮挡 | ✅ 达成（导航为 `weight=1` 内容容器的兄弟视图 + `applyBottomInset`） |
| A1 Light/Dark 金额与 Android 一致 | ✅ 达成（两板均 `12480`，与 `MoneyText.input()` 一致） |
| Chevron 全调用点核验完成 | ✅ 达成（27 调用点，例外 0，见 `SETTINGROWS-CALLSITE-AUDIT.md`） |
| remediation Freeze 的 F-012-3 表述准确 | ✅ 达成（§2.3.1 已区分「设计证据未变」与「记录文件曾追加」） |
| Android 全量测试通过 | ✅ **257 tests / 0 failed / 0 errors / 4 skipped**（`--rerun-tasks` 复跑） |
| Penpot 390×784 / L/D / overlap / overflow 复验 | ✅ 78 板全部通过；overlap 0；overflow 仅既有 4 板 |
| 不处理明确排除项 | ✅ 未触碰（N-P4-6 预算卡仍在；lock/settings/security 未改；N-P5-3/4 fixture 未动） |

---

## 8. 附件

| 文件 | 内容 |
|---|---|
| `closure-01/SETTINGROWS-CALLSITE-AUDIT.md` | F-012-4 全调用点 Chevron 审计表 |
| `penpot/boards-after/首页 Home · 调整余额弹窗 · {Light,Dark} · 390×784.png` | F-012-2 修复后重导出（覆盖为本轮最新） |
| `0.1.2-REVIEW-REPORT.md` | 本轮 Reviewer 报告归档（结论原文，未改写） |

> **状态**：本 Closure **不将本批标记为 PASS / CLOSED**；是否进入 Owner Final Acceptance 由 Owner 决定。

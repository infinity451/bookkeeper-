# P4 Review Fix 01（2026-09-24）· 记录级修正

> **性质**：本文档为 P4 Reviewer 报告确认问题的**记录 / 文档级修正**；**未修改任何设计证据文件**（10 板导出 PNG、对照图、现场校验 JSON、32 板文本指纹、日志、脚本、Android 副本全部保持原样）。
> **边界**：未修改 Penpot 设计板、未修改 Android、未修改 P0/P1/P2/P3/P4-0 Bundle、未修复其它 Reviewer 问题、未进入下一阶段、未执行 add / commit / push。

## 0. 本轮修正清单

| # | 修正项 | 类型 | 落位 |
|---|---|---|---|
| 1 | Home 本月支出分类环图登记为**前向设计**（设计已确定 ≠ Android 已实现） | 登记 | `04 · Notes`（Penpot 追加） + 本文档 §1 |
| 2 | Home 首屏流水 **2 → 0** 的变化记录 + Owner 决策保留说明 | 登记 | `04 · Notes`（Penpot 追加） + 本文档 §2 |
| 3 | P4 Bundle **聚合 SHA-256 生成规则**更正（与实际生成方式一致） | 文档更正 | 本文档 §3 + `P4-FREEZE.md` §2 + `P4-MANIFEST.json` 的 `hashOrdering` 等字段 |

## 1. Home 本月支出分类环图 = P4 新增的前向设计

**登记结论**：Home 本月支出卡中的**分类环图**（`¥3,520` + 34/15/14/9/28% + 5 行图例：餐饮 `¥1,197` / 交通 `¥528` / 购物 `¥492` / 日用 `¥316` / 其他 `¥987`）是 **P4 新增的设计表达**，属**前向设计（forward design）**。

> **明确区分：设计已确定 ≠ Android 已实现。**

| 项 | 事实 | 证据 |
|---|---|---|
| Android **现状** | Home 的 `home_block_month_expense` 模块**未实现该环图**；其现有内容为「本月支出合计 + 本月累计（1 日至今）」+（已设置总预算时）「预算使用 x% + 进度条 + `支出 / 预算`」 | `reference/android/android__app__src__main__res__layout__activity_home.xml`（`home_block_month_expense` 起于第 178 行；`home_month_expense_note` 204；`home_month_expense_usage` 214） |
| **数据来源** | 一级类目支出合计与占比由 `ReportService` 聚合产生（`categoryList` → `CategoryTotal(name, amountCents, sharePct)`） | `core/report/ReportService.kt:61-69`、`:168`（`expenseByCategory = categoryList(expenseByTop, expenseTotal, catalog)`）；`core/report/ReportModels.kt:3-8` |
| **统计逻辑** | 月报已用同一数据渲染环图，**取前 5 个一级类目**（与 Home 环图的 5 类表达一致） | `ui/ReportActivity.kt:228-229`（`report.expenseByCategory.take(PIE_SLICES)` → `pieView.setSlices(...)`）、`:280`（`PIE_SLICES = 5`）、`:49 / :74`（`PieChartView`） |
| **处理决定（Owner 已确认）** | **不删除环图、不修改现有设计**；环图保留为已确定的前向设计；后续是否落地到 Android 属产品/实现决策，需单独立项（本登记**不构成 Android 改造授权**） | Owner P4 开工指令 + 本次 Review Fix 指令第 1 项 |

### 1.1 同卡片的另一项事实（一并登记，属 Owner 去重指令的结果）

P4 在 Home 模块 2（本月支出卡）中**同时移除了** Android 真实存在的三项内容：`预算使用 x%` 文本、横向进度条、`支出 / 预算` 对（Android `activity_home.xml:212-247` 的 `home_month_expense_usage` / `_track` / `_pair`，条件性显示）。

- **依据**：Owner P4 指令「本月支出只表达支出、不得增加额外说明区」+「预算信息统一由本月预算卡承载」（去重意图）。
- **性质**：属**有意偏离 Android 当前状态**的改动（与「新增前向设计环图」方向相反，但同属「UI 与 Android 现状的差异」），现与 §1 一并登记。
- 证据：`evidence/P4-PAGE-CHANGES.md` §1.1（前 → 后对比）；`reference/android/…activity_home.xml`。

## 2. Home 首屏流水可见性变化（P4 版式结果）

| 时点 | 布局 | 首屏（y<712）可见流水条数 |
|---|---|---|
| **P4 前** | Hero 152 + 本月支出卡 118 + 本月预算卡 96（「最近」区起于 y=518） | **2 条**（午餐、地铁） |
| **P4 后** | Hero 96 + 本月支出卡 224 + 本月预算卡 204（「最近」标题 y=676；流水行 y=728/788/868/928/988） | **0 条** |

- 5 条流水**仍全部存在于设计中**（行高 54，未压缩）；行数语义与 Android `RECENT_COUNT = 5` 一致。
- **Owner 决策继续有效**：`5 条「实际存在即可」，不要求首屏无需滚动即可全部可见；不得压缩 Hero / 卡片 / 流水行高，不得版式重排`。
- **该变化属 P4 版式结果**（源于 Owner 指定的 Home 信息结构：Hero → 分类环图 → 专项预算 → 最近流水）；**本轮不做额外布局修复**。若需首屏露出流水，属新的版式 / 信息层级决策，需 Owner 另行裁决。
- 几何证据：`evidence/PENPOT-LIVE-VERIFY-2026-09-24.md` §6；`evidence/P4-PAGE-CHANGES.md` §1.1。

## 3. 聚合 SHA-256 生成规则更正

### 3.1 问题

原 `P4-FREEZE.md` / `P4-MANIFEST.json` 将聚合规则写作「**相对路径 Ordinal 升序** → 拼接 `path:SHA256` → SHA-256」。**该表述与实际生成方式不一致**：按 Ordinal 排序重算得到的值**无法复现**登记值；按 `P4-MANIFEST.json` 的 `files` **数组顺序**可复现。

原因：生成脚本使用 PowerShell `Sort-Object -Property path -CaseSensitive`（**区域性排序**，非严格 Ordinal）。二者顺序不同 —— 例：区域性排序把 `evidence/…` 排在 `P4-REVIEW-BUNDLE.md` **之前**；严格 Ordinal 中 `P`(U+0050) < `e`(U+0065)，应为 `P4-REVIEW-BUNDLE.md` 在前。

### 3.2 更正后的规则（与实际生成方式一致）

> **权威聚合值 = 以 `P4-MANIFEST.json` 的 `files` 数组顺序为准**，逐项拼接 `path:SHA256(大写)`（无分隔符），连接后对 UTF-8 字节求 SHA-256。

复现（PowerShell）：

```powershell
$j = [System.IO.File]::ReadAllText('P4-MANIFEST.json',[System.Text.Encoding]::UTF8) | ConvertFrom-Json
$pairs = ($j.files | ForEach-Object { $_.path + ':' + $_.sha256 }) -join ''      # 不改动数组顺序
$sha = [System.Security.Cryptography.SHA256]::Create()
(($sha.ComputeHash([System.Text.Encoding]::UTF8.GetBytes($pairs)) | ForEach-Object { '{0:X2}' -f $_ }) -join '')
```

### 3.3 三个值（互不可互换，均已标注口径）

| 名称 | 口径 | 值 |
|---|---|---|
| `aggregateSha256` | **权威**：`files` 数组顺序（当前文件集） | 见 `P4-MANIFEST.json` / `P4-FREEZE.md` §2（本文档修正后重新生成） |
| `aggregateSha256OrdinalSort` | 参考：同一文件集按**严格 Ordinal** 升序重排后计算 | 见 `P4-MANIFEST.json`（随文件集变化；仅作交叉核对，**不作为权威值**） |
| `aggregateSha256Prior(72 文件版本)` | 历史：2026-09-24 12:45 生成、**修正前**的 72 文件集 | `8A74626B5AFAF448FA527A8C5E29515F0DE617DB4E1D4EE15F9126BC09E83A15` |

> 说明：本轮为修正文档新增了本文件（`evidence/P4-REVIEW-FIX-01.md`）、Notes 追加段留证（`evidence/PENPOT-NOTES-P4FIX-TEXT.txt`）、执行日志合并（`evidence/logs/log-p4fix-round.txt`）与 **3 个执行脚本**（`p4fix-notes.js` / `p4fix-notesdump.js` / `p4fix-notesnum.js`），共**新增 6 个文件**，并更新了 `P4-REVIEW-BUNDLE.md` 的哈希说明段，因此**当前文件集的聚合值必然与 12:45 的 72 文件版本不同**；逐文件 SHA-256 完整性校验（**72/72 → 修正后 78/78**）继续成立。
>
> 计数修正记录（2026-09-25 · P4 收口文档修正）：本行原写「2 个执行脚本」与「修正后 77/77」，经 Reviewer 复审（N1 / N2）指出为**中间态取值未同步**；现更正为 **3 个脚本** 与 **78/78**（Bundle 权威字段 `counts.totalFiles = 78`、`files` 长度 78 自始正确）。

### 3.4 完整性校验方式（不变）

- **权威完整性判据 = 逐文件 SHA-256**（清单见 `P4-MANIFEST.json`），独立于聚合口径。
- 跨 Bundle 聚合值比较仍**不作证据**（P0–P3/P4-0 的聚合算法未在其支持文件中确定性记录）。

## 4. 影响面声明

| 项 | 是否受影响 |
|---|---|
| Penpot 设计（32 板内容与结构） | **不受影响** —— 本轮 Review Fix 后重采样 32 板文本指纹，与冻结时的 `PENPOT-BOARD-TEXT-FINGERPRINTS.json` **逐板一致（32/32 same / 0 changed）** |
| 10 板导出 PNG、对照图、现场校验 JSON、指纹、日志、脚本、Android 副本 | **未修改**（哈希不变） |
| `04 · Notes`（Penpot 文档页） | **仅追加**（+13 个文本对象；板高 7701 → 8291）；未改任何设计板 |
| P0/P1/P2/P3/P4-0 Bundle | **未修改** |
| `repo:PROGRESS.md` | Fix 01 轮**未修改**（F10 当时未获授权）；**2026-09-25 收口轮**已按 Owner 指令以「追加式状态更新」补记 P4 实际状态（见 §5） |
| git | 未执行 add / commit / push |

## 5. 收口文档修正（2026-09-25 · 依 Reviewer 复审 N1 / N2 / N3）

> 来源：`repo:review/ui2-p4/P4-REVIEW-FIX-REVIEW-REPORT.md`（Fix 01 复审，Blocker 0 / Major 0 / Minor 2 / Observation 4）。
> 本轮**只改文档**：未修改 Penpot、Android、P0–P3、P4-0、原 Reviewer 报告，未改 P4 设计与既有证据结论。

| # | 修正项 | 原值 | 现值 | 落位 |
|---|---|---|---|---|
| 1 | **N1** 完整性校验计数 | 「修正后 **77/77**」 | 「修正后 **78/78**」 | 本文档 §3.3 下方说明（repo 侧） |
| 2 | **N2** 新增脚本计数 | 「**2** 个执行脚本」 | 「**3** 个执行脚本」（`p4fix-notes.js` / `p4fix-notesdump.js` / `p4fix-notesnum.js`），并注明本轮共新增 6 个文件 | 本文档 §3.3 下方说明 |
| 3 | **N3** F1 未进入权威已知问题清单 | `UI2-P4-KNOWN-ISSUES.md` A 表无环图条目 | 新增 **N-P4-7**（Home 支出环图 = 前向设计；含 Android 现状 / 数据依据 / Owner 决定 / 不构成改造授权），`P4-FREEZE.md` §5 同步加指针 | `evidence/UI2-P4-KNOWN-ISSUES.md` + `P4-FREEZE.md` §5 |
| 4 | **F10** P4 状态过期（「未 Freeze、未送 Reviewer」） | `PROGRESS.md` 的 P4 节标题与结尾状态行 | **保留原文**（历史），并在该节标题下加「状态更新（后加说明）」指针 + 文末新增《P4 状态更新（2026-09-25）》节 | `repo:PROGRESS.md` |

### 5.1 未完成项（受本轮约束限制，需另行授权）

| 项 | 说明 | 需要的授权 / 动作 |
|---|---|---|
| ~~**N1 的 Penpot 侧落点**~~ | ✅ **已关闭（2026-09-25）**：Penpot `04 · Notes` 追加段末条已由 `p4fix-notesnum2.js` 改为「修正前 72/72 → **修正后 78/78**」（1 个文本对象；现场回验 `old = 0 / new = 1`，板高 8291 与文本对象总数 183 均未变）。 | 无需进一步动作（原待授权项已执行）。证据：`evidence/P4-CLOSURE-FIX-01.md` §4 + `evidence/logs/log-p4close-round.txt` |
| **N4 / N5（Observations）** | 冻结件修订方式（就地编辑 vs 追加式）与聚合值定位，属 Owner 裁决项（复审报告 D4），本轮未处理。 | Owner 裁决。 |
| **N6（F2 / F3 / F6 / F7 / F8 / F11）** | 未获授权，保持开放。 | Owner 裁决 / 后续批次。 |

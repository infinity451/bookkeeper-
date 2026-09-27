# P4 Freeze Record

> ## **本次 Freeze 仅冻结 P4 Review 证据，不代表 P4 已通过 Reviewer 或 Owner Acceptance。**

- Freeze 时间：2026-09-24 12:46 +08:00
- 仓库：`D:\Learn\bookkeeper`
- 当前 Git HEAD：`1a272b608697fbdd225415d63d11da46c794b000`（`master`；本轮**未执行** add / commit / push）
- Bundle 目录：`repo:review/ui2-p4`
- 前置依据：`repo:review/ui2-p4-0`（P4-0 Freeze 2026-09-23 20:23:19；审查报告见其 `P4-0-REVIEW-REPORT.md`）

## 1. 冻结对象（P4 范围）

| 项 | 内容 |
|---|---|
| 批次 | **P4 · Home + Budget + Month Report 页面精修**（整批一次完成，未拆小阶段） |
| 修改画板 | **10 板**：`首页 Home · 默认 / 部分关闭 / 全部关闭 × Light/Dark`、`预算 Budget · Light/Dark`、`月报 Month Report · Light/Dark` |
| 未修改画板 | 其余 **22 板**（画板总数 32 → 32） |
| 页面基准 | 390×784；Light 为编辑源；Dark 由同一构建器 + Dark Token 映射生成 |
| 其他改动 | Penpot `04 · Notes` 追加 P4 章节与修正记录；`repo:PROGRESS.md` 追加 P4 批次记录（**P4 开工轮完成**，本次 Freeze 未再修改） |
| 零新增 | 未新增 Token、未新增 Component、未改 Phase 2 Typography 体系 |

### 1.1 冻结的 10 板导出（`evidence/boards/`）

| # | 文件 | 尺寸 |
|---|---|---|
| 1 | `首页 Home · 默认 · Light · 390×784.png` | 390×784 |
| 2 | `首页 Home · 默认 · Dark · 390×784.png` | 390×784 |
| 3 | `首页 Home · 部分关闭 · Light · 390×784.png` | 390×784 |
| 4 | `首页 Home · 部分关闭 · Dark · 390×784.png` | 390×784 |
| 5 | `首页 Home · 全部关闭 · Light · 390×784.png` | 390×784 |
| 6 | `首页 Home · 全部关闭 · Dark · 390×784.png` | 390×784 |
| 7 | `预算 Budget · Light · 390×784.png` | 390×784 |
| 8 | `预算 Budget · Dark · 390×784.png` | 390×784 |
| 9 | `月报 Month Report · Light · 390×784.png` | 390×784 |
| 10 | `月报 Month Report · Dark · 390×784.png` | 390×784 |

对照图（`evidence/contact-sheets/`）：`home-light-dark.png`（6 板，2×3）、`budget-light-dark.png`（2 板）、`month-report-light-dark.png`（2 板）、`p4-all-10-boards.png`（10 板，5×2）。

## 2. Bundle 规模与聚合哈希

- 文件总数（不含 2 个自引用文件与 Reviewer 报告）：**86**
- 分类计数：画板 PNG **10** ／ 对照图 **4** ／ Closure Fix 画板 **2** ／ Closure Fix 对照图 **1** ／ 证据文档 **9** ／ 日志 **13** ／ Android 依据 **23** ／ 执行脚本 **21** ／ 参考文档 **2** ／ 根文档 **1**
- **聚合 SHA-256（权威）**：`68B422F87EB33B6821434AE62F2D29FBD337EBB62B6171573EE33C098D9787CF`
- **聚合算法（已按 P4 Review Fix 01 更正）**：以 `P4-MANIFEST.json` 的 **`files` 数组顺序**为准 → 逐项拼接 `path:SHA256(大写)` → 无分隔符连接 → 对 UTF-8 字节求 SHA-256。
  - 生成时数组顺序来自 PowerShell `Sort-Object -Property path -CaseSensitive`（**区域性排序**，≠ 严格 Ordinal）。原文档写作「相对路径 Ordinal 升序」**不准确**，已更正（Reviewer F4）。
  - 复现命令：`$j = Get-Content P4-MANIFEST.json -Raw | ConvertFrom-Json; $pairs = ($j.files | ForEach-Object { $_.path + ":" + $_.sha256 }) -join ""; SHA256(UTF8($pairs))`（**不得**改变数组顺序）。
- 其它口径值（均标注、互不替代）：
  | 名称 | 口径 | 值 |
  |---|---|---|
  | `aggregateSha256OrdinalSort` | 同一 86 文件集按**严格 Ordinal** 升序重排（参考值，非权威） | `2CBC73E890926CEE4F3E251E1E6AF56696715490DB93DE42F9F8A3B659F3B78B` |
  | `aggregateSha256Prior72Files` | 2026-09-24 12:45 生成、**Review Fix 01 修正前**的 72 文件版本 | `8A74626B5AFAF448FA527A8C5E29515F0DE617DB4E1D4EE15F9126BC09E83A15` |
  | （历史值，仅备查） | 过程版本：**73 文件**（`2B152F55…`）→ **77 文件**（`6154A5EF…`）→ **77 文件（Notes 计数修正前）**（`A4230A5B…`）→ **78 文件（Review Fix 01 终态）**（`EA2C5F71…`）→ **78 文件（收口文档修正后）**（`0DE028FD…`）→ **86 文件（Closure Fix 01）**（`998BDD51…`；Ordinal `342EC458…`） | 见 `evidence/logs/log-p4fix-round.txt`、`log-p4close-round.txt` |
- 排除项：自引用 `P4-MANIFEST.json`、`P4-FREEZE.md`；Reviewer 所有**四份**报告 —— `P4-REVIEW-REPORT.md`、`P4-REVIEW-FIX-REVIEW-REPORT.md`、`P4-FINAL-REVIEW.md`、`P4-CLOSURE-FIX-REVIEW.md`（快照哈希见 §5.1）
- 逐文件 SHA-256 / 大小：见 `P4-MANIFEST.json`（**权威完整性判据**）

> 说明：P0–P3 / P4-0 的聚合值算法未在其支持文件中确定性记录（Reviewer 交叉验证亦确认 P4-0 的聚合规则与 P4 不同），故**跨 Bundle 聚合值不作比较**；完整性一律以**逐文件 SHA-256** + 上游复算为准（与 `review/ui2-p3/P3-FREEZE.md` 的既有口径一致）。

## 3. 上游冻结证据零变化（本轮独立复算）

| Bundle | 清单文件数 | 缺失 | SHA-256 变化 | 结论 |
|---|---|---|---|---|
| `review/p0` | 19 | 0 | 0 | ✅ 未变化 |
| `review/p1` | 33 | 0 | 0 | ✅ 未变化 |
| `review/p2` | 23 | 0 | 0 | ✅ 未变化 |
| `review/ui2-p3` | 102 | 0 | 0 | ✅ 未变化 |
| `review/ui2-p4-0` | 10 | 0 | 0 | ✅ 未变化 |
| `review/ui2-p3-fix-01` | 27（无 MANIFEST，K11） | 0 | — | ✅ 27 文件 mtime 全部为 2026-09-23 17:52–17:57，未被本轮触碰 |

复算方式：读取各 Bundle 的 `*-MANIFEST.json`，对清单内每个文件重新计算 SHA-256 与登记值逐一比对（0 缺失 / 0 变化）。

## 4. 重点校验结果

| 校验项 | 结果 |
|---|---|
| 10 板全部存在且 390×784 | ✅ 10/10（`clipContent=true`；对象数 Home 156/102/55、Budget 111、Month Report 100） |
| Light / Dark 一一对应 | ✅ Home ×3 = 差异 0；Budget = 差异 0；Month Report = 2 处中文字形自动宽度 ±1px（无文本 / 坐标差异） |
| Canonical Snapshot 一致 | ✅ `¥12,480` / `¥3,520` / `¥8,000` / `¥4,480` / `44%`；分类合计 `1,197+528+492+316+987 = 3,520` |
| Amount Spec 一致 | ✅ 整数不带 `.00`、千分位、`¥` 后无空格、汇总不重复负号（实测见 `evidence/P4-PAGE-CHANGES.md` §4） |
| 职责符合当前 Owner 决策 | ✅ Home = 状态 + 支出分布 + 重要预算；Budget = 专项预算 + 真实保存语义 + AI 真实初始态；Month Report = 纯消费分析（无预算语义 / 无收入·总览） |
| P0/P1/P2/P3/P4-0 冻结证据未变化 | ✅ 见 §3 |
| 引用路径有效 | ✅ Bundle 内文档引用的脚本 / 证据 / 上游路径逐条核对存在 |
| SHA-256 校验一致 | ✅ 逐文件哈希见 `P4-MANIFEST.json`；聚合见 §2（复算命令见 `P4-REVIEW-BUNDLE.md` §7） |

## 5. 已知问题（本轮未修复）

完整清单见 `evidence/UI2-P4-KNOWN-ISSUES.md`：

- **本轮新发现 / 新登记**：N-P4-1（Budget 预算设置区版式与 Android 通栏堆叠不一致）、N-P4-2（Home 预算卡「剩余」vs Android「还能花」）、N-P4-3（分类预算 hint 缩短）、N-P4-4（100% 非超支 → 配色更正）、N-P4-5（Home 最近流水位于首屏视口之下，沿用裁决）、N-P4-6（Month Report 移除预算语义，取代 P3-fix-01 的 K5）、**N-P4-7（Home 本月支出分类环图 = P4 新增的「前向设计」；Android Home 未实现该图表，数据来源与统计逻辑已有 Android 依据；Owner 决定：不删除环图、不修改现有设计、落地 Android 需单独立项）**。
- **前向设计登记（重要）**：N-P4-7 明确区分 **「设计已确定 ≠ Android 已实现」** —— 详见 `evidence/UI2-P4-KNOWN-ISSUES.md` N-P4-7 与 `evidence/P4-REVIEW-FIX-01.md` §1 / §1.1。
- **沿用遗留**：K2 / K3 / K6 / K7 / K8 / K9 / K10 / K11。
- **Owner 已接受（2026-09-25）—— 不再作为 P4 阻塞项**：N-P4-1（紧凑预算设置布局）、N-P4-2（Home / Budget 文案差异，含跨板措辞不对称）、N-P4-3（分类预算 hint 缩短）、N-P4-6（Month Report 删除预算语义）、K10 / K11 与 N4 / N5（后续统一治理）。
- **仍保留登记（不阻断，未处理）**：F7（Budget 环形进度，继承自 P3）、F8（其余 22 板仅文本指纹证据）、F11（Home 头部 1px 位移）。

### 5.1 Reviewer 报告快照（Reviewer 所有，不纳入本 Bundle 清单）

| 文件 | 大小 | 快照 SHA-256 | 说明 |
|---|---|---|---|
| `P4-REVIEW-REPORT.md` | 36115 bytes | `A7C1A19410D027E86E75D8C2B491EE74B2266D2B734A8A3CB561DB4A0509F4DA` | P4 首审（2026-09-24 13:17）：Blocker 0 / Major 1（F1）/ Minor 5 / Observation 5 |
| `P4-REVIEW-FIX-REVIEW-REPORT.md` | 21203 bytes | `6465E63A9C8575CDD37CCEA3C51049548AF13D4C93C5800F021239F67ABBAD06` | Fix 01 复审（2026-09-24 晚）：Blocker 0 / Major 0 / Minor 2（N1 / N2）/ Observation 4 |
| `P4-FINAL-REVIEW.md` | 19963 bytes | `003B563CBAB53D86F8D51B45D1AC1125B831AFDE4B10143966C5C2B40120E61B` | **最终综合审查（2026-09-25 08:05）：结论 Conditional Pass**；Blocker 0 / Major 0 / Minor 3（F2/F3/F6）/ Observation 7（含 N7） |
| `P4-CLOSURE-FIX-REVIEW.md` | 18756 bytes | `3EF3A143C5C526E58314C054F6A0B223C39D8ADF48CACF109AD1A51D45AA90E6` | **Closure Fix 复审（2026-09-25）**：F2 / F3 / F6 / N7 **全部关闭**；Blocker 0 / Major 0 / 新增 Minor 2（N-A / N-B）+ Observation 3（N-C / N-D / N-E）；判定「P4 已满足进入 Owner 最终验收的条件」 |

> 两份报告由 Reviewer 独立维护；本轮**未修改**其任何内容（哈希为快照读数，仅用于追溯）。

## 6. 限制与未决（Freeze 不影响结论的事实）

1. 本批为**设计侧（Penpot）批次**：无 Android 构建 / 测试证据（Android 侧证据属 `review/p0|p1|p2` 与 Android 阶段记录）。
2. P4 的 10 板导出为**状态快照**；未做「逐像素差分」（已提供 Light/Dark 对照图 + 逐板目视 + 对象级结构校验）。
3. Penpot 文件本身不在版本控制内（与既有口径一致）；UI 2.0 记录与 `review/*` 证据包仍未纳入 git（K10）。
4. `repo:PROGRESS.md` / `Reviewer.md` 含**未提交的工作区改动**（P4 记录与历史审查条目），因此「冻结时点的文档内容」无 git 版本可比对；本 Bundle 以**工作区快照 + 逐文件哈希**留证。
5. 本 Freeze **只取证**：未修复任何问题、未修改 Penpot、未修改 Android / iOS / Web / 数据库 / Gold / BLIND / Baseline / 冻结资产、未进入下一阶段、未执行 add / commit / push。

## 7. 本 Freeze 的立场

> ## **本次 Freeze 仅冻结 P4 Review 证据，不代表 P4 已通过 Reviewer 或 Owner Acceptance。**

- 是否通过、是否需要最小修复、是否接受 §5 已知问题，均由 **Reviewer 与 Owner** 决定。
- 审查入口：`P4-REVIEW-BUNDLE.md`；逐板前后对比：`evidence/P4-PAGE-CHANGES.md`；Android 依据：`reference/REFERENCE-NOTES.md`；现场校验：`evidence/PENPOT-LIVE-VERIFY-2026-09-24.md`。

## 8. 文档更正记录（2026-09-24 · P4 Review Fix 01）

> 按 Owner「P4 Review Fix」指令执行，**只做记录 / 文档级修正**；**未修改任何设计证据文件**（10 板导出、对照图、现场校验 JSON、32 板指纹、日志、脚本、Android 副本哈希全部未变）。
> 明细见 `evidence/P4-REVIEW-FIX-01.md`；下表为落位索引。

| 对应 Reviewer finding | 修正内容 | 落位 |
|---|---|---|
| **F1**（Major）| Home 本月支出分类环图登记为 **P4 新增的前向设计**（「设计已确定 ≠ Android 已实现」）；补记同卡片**移除** Android 真实的 `预算使用 x%` + 进度条 + `支出/预算` 对（Owner 去重指令） | `04 · Notes`（Penpot 追加）+ `evidence/P4-REVIEW-FIX-01.md` §1 / §1.1 + `P4-REVIEW-BUNDLE.md` §4.1 |
| **F5**（Minor）| Home 首屏可见流水 **2 → 0** 的变化明示记录（P4 前 2 条 / P4 后 0 条；5 条仍存在、行高 54 未压缩；Owner「存在即可」决策继续有效；属 P4 版式结果，不做额外布局修复） | `04 · Notes`（Penpot 追加）+ `evidence/P4-REVIEW-FIX-01.md` §2 + `P4-REVIEW-BUNDLE.md` §4.1 |
| **F4**（Minor）| 聚合 SHA-256 生成规则更正为「`files` 数组顺序为准」并给出复现命令、Ordinal 参考值与修正前值 | 本节 §2 + `P4-MANIFEST.json` 的 `hashOrdering` / `hashOrderingCorrection` / `hashOrderingRecipe` / `aggregateSha256OrdinalSort` / `aggregateSha256Prior72Files` + `evidence/P4-REVIEW-FIX-01.md` §3 |

**本轮新增留证（Review Fix 01 自身证据）**：`evidence/PENPOT-NOTES-P4FIX-TEXT.txt`（Penpot `04 · Notes` 追加段只读导出全文，含板高 8291 / 全文 183 对象 / 追加段 13 对象；含同步轮对「完整性校验计数」一条的修正）与 `evidence/logs/log-p4fix-round.txt`（notes 追加、板高扩展、32 板指纹重采样、manifest 重建、bundle 校验的原始日志合并）；执行脚本见 `reference/scripts/p4fix-notes.js`、`p4fix-notesnum.js`、`p4fix-notesdump.js`。

**未处理（本次未获授权）**：F2 / F3 / F6 / F7 / F8 / F9 / F10 / F11（详见 `P4-REVIEW-REPORT.md` 与 `evidence/UI2-P4-KNOWN-ISSUES.md`）；`repo:PROGRESS.md` **本次未修改**（F10 属未授权项）。
> 更新（2026-09-25）：F10 已按 Owner「P4 收口文档修正」指令以**追加式**处理（`repo:PROGRESS.md` 新增《P4 状态更新（2026-09-25）》节，原记录保留）；F1 亦已补入 `evidence/UI2-P4-KNOWN-ISSUES.md`（N-P4-7）。

### 8.1 收口文档修正（2026-09-25 · 依 Reviewer Fix-01 复审 N1 / N2 / N3）

| 复审项 | 修正 | 落位 |
|---|---|---|
| **N1** | 完整性校验计数「修正后 77/77」→「修正后 **78/78**」（repo 侧） | `evidence/P4-REVIEW-FIX-01.md` |
| **N2** | 「新增 2 个执行脚本」→「**3 个**」（`p4fix-notes.js` / `p4fix-notesdump.js` / `p4fix-notesnum.js`） | `evidence/P4-REVIEW-FIX-01.md` |
| **N3** | F1 补入权威已知问题清单 | `evidence/UI2-P4-KNOWN-ISSUES.md` **N-P4-7** + 本节 §5 指针 |
| **F10** | P4 状态过期表述以**追加式**更正（保留历史原文 + 文末状态节） | `repo:PROGRESS.md` |

**受约束限制的残留项**：N1 的 **Penpot `04 · Notes` 侧落点**（追加段末条仍为 77/77）因本轮「不得修改 Penpot」约束**未同步**；需一次 Penpot 写入授权（仅 1 个文本对象，脚本已备）。已登记于 `evidence/UI2-P4-KNOWN-ISSUES.md` C 表第 6 项与 `evidence/P4-REVIEW-FIX-01.md` §5.1。

**本轮未处理**：N4 / N5（Owner 裁决项）与 N6 所列 F2 / F3 / F6 / F7 / F8 / F11。

### 8.2 P4 Closure Fix 01（2026-09-25 · 依 P4-FINAL-REVIEW.md 的 Conditional Pass 条件）

> 依据：`repo:review/ui2-p4/P4-FINAL-REVIEW.md`（最终综合审查，结论 **Conditional Pass**）§2.5 条件 (a)–(e) + Owner「P4 Conditional Pass Closure Fix」指令。**只做 Reviewer 原文要求的最小修复**（文本级 + 文档级）；未重做 Home / Budget / Month Report，未改前向设计，未新增功能。

| 条件项 | 处理结果 | 落位 |
|---|---|---|
| **(a) F2** | ✅ **已修复**：Budget L/D 分区标题 `专项预算` → `分类预算`（各 1 个文本对象）。**Android 依据**：对齐 `home_budget_categories_title`（`strings.xml:71` =「分类预算」，**无冒号**，与 Home 板同源）；预算页自身字符串 `budget_categories_title`（`strings.xml:175`）为「分类预算**：**」，本设计**有意省略冒号**（作分区标题更自然） | Penpot `预算 Budget · Light/Dark`；`evidence/P4-CLOSURE-FIX-01.md` §1 |
| **(b) F3** | ✅ **已修复**：Budget L/D 顶卡 `已用` → `已支出`、`剩余` → `还能花`（各 2 个文本对象；依据 `strings.xml:173` / `:61`） | 同上；§2 |
| **(c) F6** | ✅ **已更正**：`P4-PAGE-CHANGES.md` 月报卡「修改前」口径（显示文本 44% vs 对象名 43% 的区别已写明） | `evidence/P4-PAGE-CHANGES.md` §3 |
| **(e) N7** | ✅ **已关闭**：Penpot `04 · Notes` 计数复核确认 `修正后 77/77 = 0 / 78/78 = 1`（该处早前已由授权轮修正）；相关「待授权」记录已更新 | `evidence/P4-CLOSURE-FIX-01.md` §4；`UI2-P4-KNOWN-ISSUES.md` C-6；`P4-REVIEW-FIX-01.md` §5.1 |
| **(d)** Owner 对 N-P4-1/2/3/6、K10/K11 的裁决 | **未处理**（属 Owner 裁决，非 Executor 范围） | §5 |

**本轮验证（时点：Closure Fix 01 之后）**：32 板文本指纹 vs 冻结基线 = **same 30 / changed 2**（changed = `预算 Budget · Light/Dark`，即本轮 F2/F3 的 6 处文本改动）；Budget Light/Dark 结构差异 **0**；Canonical 与 F1 按钮样式复核未变；受影响板已重新导出（`evidence/closure-fix-01/`），**冻结时的 10 板导出保持原样**。
**残留（按指令保留）**：Home 板「已花 / 剩余」未改（属 N-P4-2，待 Owner 裁决）—— 由此现阶段存在 Budget（已对齐 Android）与 Home（未对齐）的**跨板措辞不对称**，已在 `P4-CLOSURE-FIX-01.md` §2 显式登记。

> **与 §8.1 的「32/32 same / 0 changed」不矛盾**（口径区分）：§8.1 的值为 **P4 Review Fix 01 轮结束时**（该轮只改文档、未动设计）；本节 §8.2 的值为 **Closure Fix 01 之后**（本轮按 Owner 指令向 Budget L/D 写入 6 处文本），两者差异范围恰为 Budget 两板，属预期。
> **本轮改动范围**：Penpot 写入仅 6 个文本对象（`预算 Budget · Light/Dark` 各 3），其余 30 板逐板指纹一致；`04 · Notes` 文档页在早前授权轮追加 13 个文本对象（板高 7701 → 8291），本轮仅复核、未写入。

### 8.3 P4 Record Cleanup（2026-09-25 · 依 P4-CLOSURE-FIX-REVIEW.md 的记录一致性修正）

> 依据：`repo:review/ui2-p4/P4-CLOSURE-FIX-REVIEW.md`（Closure Fix 复审；F2 / F3 / F6 / N7 全部关闭，新增 N-A / N-B / N-C / N-E 四项记录问题 + N-D 观察）+ Owner「P4 Record Cleanup」指令。
> **本轮只改记录与文档**：**未改 Penpot**（设计零写入）、未改 Android、P0–P3、P4-0 与任何 Reviewer 报告，未改冻结设计证据。

| 复审项 | 修正内容 | 落位 |
|---|---|---|
| **N-A**（Minor） | `PROGRESS.md` 状态节新增《5) 状态更新（2026-09-25 · Closure Fix 后 + Owner 接受）》：明确 §4 的「77/77 待授权」「F2/F3/F6 未处理」**已被取代**（原文保留，append-only） | `repo:PROGRESS.md` |
| **N-B**（Minor） | 本节 §8.2 末尾的残留段落改写：删去沿用 §8.1 的「32/32 same / 0 changed」，改为 **same 30 / changed 2（时点：Closure Fix 01 之后）** 并显式说明与 §8.1 的口径区分 | 本文件 §8.2 |
| **N-C**（Obs.） | F2 的 Android 依据改引 **`home_budget_categories_title`（`strings.xml:71`，「分类预算」，无冒号）**；并注明与 `budget_categories_title`（`:175`，「分类预算：」）差 1 个全角冒号属**有意省略**、原「与 Android 字符串一致」表述已更正 | 本文件 §8.2(a)、`evidence/P4-CLOSURE-FIX-01.md` §1、`evidence/UI2-P4-KNOWN-ISSUES.md` N-P4-8 |
| **N-E**（Obs.） | `PROGRESS.md`「已进行两轮独立审查」→ **「三轮独立审查」**（并列明三轮 + Closure Fix 复审） | `repo:PROGRESS.md` |
| **N-D**（Obs.，登记补充） | `UI2-P4-KNOWN-ISSUES.md` N-P4-2 条目补充「跨板措辞不对称」与「**Android 自身两种措辞同屏并存**（hero `:61` 还能花 / 汇总句 `:173` 剩余）」；C 表登记 **Owner 已接受**（N-P4-1/2/3/6 不再阻塞；K10/K11、N4/N5 转后续统一治理） | `evidence/UI2-P4-KNOWN-ISSUES.md` A 表 / C 表、本文件 §5 |

**Owner 决定（2026-09-25·已登记）**：N-P4-1 / N-P4-2 / N-P4-3 / N-P4-6 **接受，不再作为 P4 阻塞项**；**K10 / K11 与 N4 / N5 转为后续统一治理**；仍保留登记（不阻断）F7 / F8 / F11。

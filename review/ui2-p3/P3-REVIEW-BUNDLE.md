# Bookkeeper · UI 2.0 P3 Retrospective Review Bundle

> **性质**：对已完成的 **UI 2.0 P3（P3-A～F）** 做回溯取证与冻结，供独立 Reviewer 使用。
> **本任务只做：确定范围 → 整理证据 → 校验 → Freeze**；不修复、不进入下一阶段、**不进行 Reviewer 审查**。
> 生成时间：2026-09-23 ｜ 仓库：`D:\Learn\bookkeeper` ｜ 冻结时 HEAD：`1a272b608697fbdd225415d63d11da46c794b000`

**路径约定**：`reference/…` 与 `evidence/…` 指**本 Bundle 内部**；前缀 `repo:` 指**仓库根目录**下的路径。

---

## 0. 使用须知（含术语澄清）

1. **术语澄清（重要）**：本 Bundle 的 **P3 = Penpot「UI 2.0」Phase 3（P3-A～F）**，与 `Reviewer.md` 中的 **`Android 0.1.1 · P3（首页完整 UI 重构）`** 是**两件不同的事**（后者属 Android 阶段，已有第三方评审条目）。本 Bundle 的全部证据针对 **Penpot 设计基线**。
2. **不得用当前状态冒充 P3 历史状态**：UI 2.0 的记录与任务书**均未提交 git**（见 `evidence/UI2-P3-PROVENANCE.md`），因此本 Bundle 的历史证据是：**工作区文件 + 2026-09-22 导出物 + 2026-09-23 现场只读复核**；不含 commit 级证据。
3. **无第三方评审**：本次检索的快照中**没有**针对 UI 2.0 P3 的 Reviewer 条目（见 `evidence/UI2-P3-REVIEWER-STATUS.md`）—— `PROGRESS.md` 的 `PASS / CLOSED` 属 **Executor 自述**。
4. 证据优先级（`REVIEW-RULE.md`）：Owner 决定 → 冻结任务书 → 冻结基线/Gold/Boundary → 实际代码/测试/Git/构建 → PROGRESS → Executor 说明 → Reviewer 推测。

---

## A. P3 Scope

### A1. P3 的目标与六批范围

P3 = **UI 2.0「功能 / UI 修正」阶段**（`UI-FIX-TASKBOOK.md` Phase 3），在已验收的 P0/P1/P2 基线之上，**按 Android 0.1.1 真实能力**逐页对齐，分批执行：

| 批次 | 页面 | 目标（来自 `repo:PROGRESS.md` UI 2.0 段） |
|---|---|---|
| **P3-A** | AI 记账 | 完整视觉链路 `Input → Parse → Candidate → Confirm → Posted`；`一键识别`→**`解析`**；保留「未分类」兜底与人工记账次级入口；补个人余额 / 调整余额；隐私文案改为 Android 真实口径；**不得暗示 AI 自动记账** |
| **P3-B** | 我的 | 按真实一级结构补齐：个人信息语义 · 设置 · 导入/导出 · 隐私与安全 · 权限 · 帮助与反馈 · 版本/更新 · 关于（**8 入口**）；补当前余额 Hero；**删除虚构 ID**；不产生账号系统语义 |
| **P3-C** | Ledger 流水 | 按真实能力重排：**查账 + 筛选 + 新增 + 统计 + 流水列表 + 删除 + 分页**；**不得**出现关键词搜索 / 假搜索框 / 假日历查询 |
| **P3-D** | Home 首页 | Hero 统一为「**当前余额**」+ 调整余额（AlertDialog）；月份胶囊语义 = 打开月报；**最近流水固定 5 条**；表达 **3 种模块显隐状态**；删除搜索 / AI 洞察 / 余额眼睛 |
| **P3-E** | 记账（手动） | 严格使用真实字段（金额空值 + hint、类型 Spinner、日期、类目 一级·叶子、支付方式默认现金、备注、自动分类 CheckBox 默认未勾选、保存、状态行）；新增 + 编辑两态；**禁止**九宫格 / 分段胶囊 / 时间字段 / 账户字段 / 虚假 `¥0.00` |
| **P3-F** | 账单导入 | 四状态（空态 / 预览 / 成功 / 失败）；真实文案与控件顺序；**删除**拖拽上传 / 格式 chip / 「待导入」/ 导入中心语义 |

### A2. P3 的边界（明确不做）

- 不新增页面、不新增产品功能、不重新设计、**不改变底部导航结构**（月报｜流水｜记｜预算｜我的）。
- **不扩展 Components / Tokens 体系**（沿用 Phase 2 已 CLOSED 的 Typography / Color / Dimensions）。
- P3-E/F 之前先做 **Android 真实能力核对**（D4），不得按产品设想补字段。
- 发现 Android 能力与任务书冲突时：**停止猜测、记录冲突并汇报**（不自行改写产品定义）。

### A3. P3 的验收要求

| 层级 | 内容 | 证据 |
|---|---|---|
| 任务书侧 | `UI-FIX-TASKBOOK.md` §5（A1–A10 明确错误）/ §6（C1–C9 已有功能未覆盖）/ §7–§11（各页）/ §12 Canonical / §13 Amount / §16 Design System | `reference/UI-FIX-TASKBOOK.md`；`reference/CANONICAL-SNAPSHOT-AND-AMOUNT-SPEC.md` |
| 批次侧 | 每批任务书给出的验收项：**Light/Dark 结构一致 · 无违规语义 · Amount Spec · 数据一致性 · 导出目视 · Notes / PROGRESS 归档** | `reference/PROGRESS-ui2-section.current.md` |
| 现场复核（本次） | **36 项文本级断言全部 true** + 32 板与基准逐项一致 | `evidence/PENPOT-LIVE-FINGERPRINT-SUMMARY.md`、`evidence/PENPOT-LIVE-VERIFY-2026-09-23.md` |

> ⚠️ 本 Bundle **不判定** P3 是否通过；`PROGRESS.md` 中的 `PASS / CLOSED` 为 Executor 自述。

### A4. P3 的实际产物

| 产物 | 内容 | 位置 |
|---|---|---|
| **32 块画板** | 390×784，Light 16 / Dark 16；覆盖 8 个页面（含 P3-A～F 6 个页面的 24 板 + 月报/预算 4 板 + 首页 3 态 6 板等） | `evidence/boards/`、`reference/UI2-SCREEN-MANIFEST.json`、`evidence/UI2-P3-BOARD-LIST.md` |
| 导出物 | **32 板 PNG + 11 张对照图**（全部/浅色/深色/Home/Ledger/Manual/Import/月报/预算/AI/我的） | `evidence/boards/`、`evidence/contact-sheets/` |
| Notes | Penpot `04 · Notes` 全文（含 P3-A/B、P3-C/D、P3-E/F 章节与修正记录） | `reference/PENPOT-04-NOTES.full.txt` |
| 结构清单 | 页面 / 68 Components / 82 Library Colors / 14 Typography / 金额抽检 | `reference/PENPOT-STRUCTURE-INVENTORY.txt` |
| PROGRESS 记录 | UI 2.0 唯一标题段（Phase 1 → Phase 3-E/F） | `reference/PROGRESS-ui2-section.current.md` |
| Android 依据 | 41 个 UI 相关文件（布局 / Activity / Model / Service / Pref / 资源 / 参考图） | `reference/android/`、`reference/ANDROID-UI-EVIDENCE-FILES.txt` |

### A5. P3 的基线与起点

| 项 | 值 | 证据 |
|---|---|---|
| 设计基线 | **Phase 2 Final Gate = PASS / CLOSED**（Typography 14 角色、Color 单一事实来源、Dimensions 无 360×640 legacy、Amount Spec、Light/Dark 映射） | `reference/PROGRESS-ui2-section.current.md` |
| 视觉依据 | 4 张 ChatGPT UI 参考图（主版本 = 2026-09-18 21:14，7 屏） | `reference/PENPOT-04-NOTES.full.txt` §1–§3 |
| 功能依据 | Android **0.1.1** 实际实现（`reference/android/` 41 个文件） | `reference/ANDROID-UI-EVIDENCE-FILES.txt` |
| 数据依据 | **Canonical Demo Snapshot** + **Amount Spec** | `reference/CANONICAL-SNAPSHOT-AND-AMOUNT-SPEC.md` |
| 设计文件 | Penpot `Bookkeeper`（**不在 git 内**）；页面 `02 · Screens · Light + Dark` | `evidence/PENPOT-LIVE-VERIFY-2026-09-23.md` |

---

## B. Historical State

### B1. 时间线（可核对事实）

| 时间 | 事件 | 证据 |
|---|---|---|
| 2026-09-21 | Phase 1 只读核对 + Progress 建档；Phase 2 Design System 收敛（M1–M6，后经 Final Gate 收口） | `reference/PROGRESS-ui2-section.current.md` |
| 2026-09-21 | **P3-A/B**：AI 记账 6 板 + 我的 2 板（Notes 追加 P3-A/B 章节） | 同上；`reference/PENPOT-04-NOTES.full.txt` |
| 2026-09-22 | **P3-C/D**：Ledger 2 板重建 + Home 6 板（三态）；收尾设 `clipContent`；结论 `PASS / CLOSED` | 同上 |
| 2026-09-22 | **P3-E/F**：Manual Entry 4 板 + Bill Import 8 板；复核后修正 5 项（类目值、按钮并排、成功态清空汇总、复选框描边、金额 hint 字号）；结论 `PASS / CLOSED` | 同上 |
| 2026-09-22 | **`review/ui2-final/`** 生成：32 板导出 + 11 对照图 + Manifest + Notes 全文 + 结构清单 | `repo:review/ui2-final/` |
| 2026-09-23（本次） | **现场只读复核**：32 板与基准逐项一致（名称/shapeId/坐标/尺寸）+ 36 项断言 true + 文本指纹归档 | `evidence/PENPOT-LIVE-VERIFY-2026-09-23.md`、`evidence/PENPOT-BOARD-TEXT-FINGERPRINTS.json` |

### B2. 能确认什么（P3 当时完成的事实）

| # | 可确认事实 | 证据 |
|---|---|---|
| C1 | **32 板存在且为 390×784**，Light 16 / Dark 16 | `reference/UI2-SCREEN-MANIFEST.json`（32/16/16 实测） |
| C2 | P3-A～F 覆盖 **24 板**：AI 6 · 我的 2 · Ledger 2 · Home 6 · Manual 4 · Import 8 | `evidence/UI2-P3-BOARD-LIST.md` |
| C3 | **P3 关键语义断言全部成立（现场复核 36/36 true）**：AI 用「解析」且无「一键识别」、Ledger 有「查账」且无搜索语义、Home 为「当前余额」且无「本月可用/搜索/眼睛/AI 洞察」、我的无虚构 ID 与账号语义词、Manual 无 `¥0.00` 且类目为 `餐饮·三餐`、Import 无拖拽与「待导入」 | `evidence/PENPOT-LIVE-FINGERPRINT-SUMMARY.md` |
| C4 | **Home 最近流水 = 5 条**（现场按 `- ¥` 行计数 = 5） | 同上 |
| C5 | **Canonical 关键值在场**：`¥12,480` / `¥3,520` / `¥4,480` / `44%` | 同上 |
| C6 | **Light/Dark 文本内容一致**：同名板 `textFnv` 完全相同 | 同上 |
| C7 | **Penpot 现状 = 2026-09-22 导出基准**：32/32 板的名称、`shapeId`、坐标、尺寸逐项一致（0 缺失 / 0 不一致 / 0 多余） | `evidence/PENPOT-LIVE-VERIFY-2026-09-23.md` |
| C8 | Notes 与 PROGRESS 的 P3 记录**在本次抽取时仍存在且内容完整**（Notes 140 个文本对象 / PROGRESS UI 2.0 段含 Phase 1–3E/F） | `reference/PENPOT-04-NOTES.full.txt`、`reference/PROGRESS-ui2-section.current.md` |
| C9 | Android 依据文件 **41/41 存在**，且已随 Bundle 归档 | `reference/ANDROID-UI-EVIDENCE-FILES.txt`、`reference/android/` |

### B3. 当前状态 vs P3 当时

| 维度 | P3 当时（2026-09-21～22） | 当前（2026-09-23） |
|---|---|---|
| Penpot 画板 | 逐步重建（16 → 20 → 24 → 32 板） | **32 板不变**（与基准逐项一致） |
| 导出物 | 分批导出（`gate3` / `gate5` / `gate6` / `gate6b` / `gate6c`，位于仓库外 `.drops`） | Bundle 内为 **2026-09-22 一次性导出的 32 板 + 11 对照图** |
| PROGRESS / Notes | 执行中逐批追加 | 内容仍为当时记录（**未提交 git**） |
| 已知问题（K1–K11） | 部分在 P3 期间被发现并**登记**（未修复） | **仍未修复** |

### B4. 不能确认什么（证据缺口，摘要；详见 §E）

1. **无 git 版本**：任务书 / PROGRESS UI 2.0 段 / Notes 均无 commit 证据 → 无法证明「P3 当时的文件内容」在之后未被改动（只有本次抽取快照）。
2. **无第三方评审**：`Reviewer.md` 快照中无 UI 2.0 P3 条目。
3. **无逐板对象级快照**：本次现场只读取了名称/shapeId/坐标/尺寸 + 文本指纹，**未**逐对象比对（图形/颜色/间距无历史指纹可比）。
4. **P3 各批次的中间导出物在仓库外**（`.drops`），未纳入本 Bundle；Bundle 内的 32 板是**收口后**的一次性导出。
5. **无 Android 侧构建/测试证据**：P3 是设计侧工作，Android 侧的测试证据属 `review/p0|p1|p2` 与 Android 阶段记录。

---

## C. Evidence Map（P3-A～F 要求 → 证据 → 位置）

| # | P3 要求（批次） | 证据 | 文件位置 | 状态 |
|---|---|---|---|---|
| R1 | P3-A：AI「解析」而非「一键识别」；候选→确认→已记账链路 | 现场断言 `aiParseNotOneKey` / `aiCandidateFlow` = true；AI 记账 6 板 PNG（见 `evidence/UI2-P3-BOARD-LIST.md` 的逐板 PNG 路径） | `evidence/PENPOT-LIVE-FINGERPRINT-SUMMARY.md` | ✅ 已确认（文本级 + 视觉） |
| R2 | P3-A：隐私文案为真实口径、无自动记账暗示 | `aiPrivacyReal` / `aiNoAutoPosting` = true | 同上 | ✅ 已确认 |
| R3 | P3-B：8 个一级入口 + 余额 Hero + 无虚构 ID / 账号语义 | `myEntryCount=9`（关键词命中）/ `myHasBalanceHero` / `myNoFakeId` / `myNoAccountWords` = true；2 板 PNG | 同上 | ✅ 已确认 |
| R4 | P3-C：查账 + 筛选 + 新增 + 统计 + 列表 + 删除 + 分页；无关键词搜索 | `ledgerHasAsk` / `ledgerHasPaging` / `ledgerHasDelete` / `ledgerHasFilters` / `ledgerNoKeywordSearch` = true；2 板 PNG | 同上 | ✅ 已确认 |
| R5 | P3-D：Hero=当前余额 + 调整余额；月份胶囊；最近流水 5 条；三态显隐；无搜索/眼睛/AI 洞察 | `homeBalanceTitle` / `homeNoMonthUsable` / `homeHasAdjust` / `homeRecent5=5` / `homeStates` / `homeNoSearch` / `homeNoEye` / `homeNoAiInsight` / `canonicalHomeValues` 全 true；6 板 PNG | 同上 | ✅ 已确认 |
| R6 | P3-E：真实字段与两态；无九宫格 / 无时间字段 / 无 `¥0.00`；类目 `餐饮·三餐` | `manualTitles` / `manualAmountHint` / `manualNoYuanZero` / `manualCatPath` / `manualNoGrid` / `manualAutoCheckbox` / `manualNoTimeField` = true；4 板 PNG | 同上 | ✅ 已确认 |
| R7 | P3-F：四状态；真实文件名 / 汇总 / 成功行；无拖拽 / 无「待导入」 | `importStates` / `importHasFile` / `importHasSummary` / `importHasDone` / `importNoDrag` / `importNoPendingZero` = true；8 板 PNG | 同上 | ✅ 已确认 |
| R8 | Canonical Snapshot 与 Amount Spec | 任务书 §12/§13 摘录 + Home 关键值断言 + 结构性金额抽检 | `reference/CANONICAL-SNAPSHOT-AND-AMOUNT-SPEC.md`；`reference/PENPOT-STRUCTURE-INVENTORY.txt` §7 | ⚠️ 部分确认（见 K4 / K5：预算与月报板与 Canonical 不一致） |
| R9 | Light/Dark 结构一致 | 同名板 `textFnv` 相同（16 对）+ Bucket 内逐板 PNG 对照图 | `evidence/PENPOT-LIVE-FINGERPRINT-SUMMARY.md`；`evidence/contact-sheets/all-light.png`、`all-dark.png` | ✅ 已确认（文本级 + 视觉） |
| R10 | 归档：Notes / PROGRESS 更新 | Notes 含 P3-A/B、P3-C/D、P3-E/F 章节与修正记录；PROGRESS 含同批次段落 | `reference/PENPOT-04-NOTES.full.txt`；`reference/PROGRESS-ui2-section.current.md` | ✅ 已确认（**但均未提交 git**） |
| R11 | Android 依据可核对 | 41 个 UI 相关文件（含 8 布局、8 Activity、CategorySeed、ImportService、strings.xml 等）随 Bundle 归档 | `reference/android/` | ✅ 已确认 |

---

## D. Known Issues

> **完整清单见 `evidence/UI2-P3-KNOWN-ISSUES.md`（K1–K11）。本 Freeze 未修复任何一条。** 摘要：

| # | 一句话 | 是否在 P3-A～F 范围 |
|---|---|---|
| K1 | Ledger/Home 板类目名「食品餐饮」等与 Android 真实类目不一致（6 处） | 属 P3-C/D（已 CLOSED） |
| K2 | Import 汇总块：Android 为纯文本，Baseline 用卡片 | 属 P3-F |
| K3 | Android Import 金额无千位分隔（Android 侧不一致） | 属 P3-F（Android 侧） |
| K4 | `预算` 板与 Canonical 不一致（¥3,000 / 42% / ¥1,280；含静态 AI 建议文案） | **范围外**（早期基线板） |
| K5 | `月报` 预算使用率 43% vs Home 44% | **范围外**（早期基线板） |
| K6 | 画布坐标重叠 4 组（导出不受影响） | 跨板 |
| K7 | Notes §5 未确定设计项 7 条 | 跨阶段（登记） |
| K8 | emoji 品牌图形 / deprecated 不可行 / AI 闪光图标 / 近似图标 / 环图 SVG 绕行 / Home 视口裁切 / 画板外残留 | 跨阶段（登记） |
| K9 | Penpot 技术限制 7 条 | 工具限制 |
| K10 | UI 2.0 记录与任务书**未提交 git** | 溯源限制 |
| K11 | **P3 无第三方 Reviewer 结论** | 流程缺口 |

---

## E. Evidence Limitations

| # | 限制 | 影响 | 本 Bundle 的处理 |
|---|---|---|---|
| **L1** | **无 git 版本**：`UI-2.0-TASKBOOK.md`、`UI-FIX-TASKBOOK.md` 未被跟踪；`PROGRESS.md` 的 UI 2.0 段为**未提交改动** | 无法用提交历史证明「P3 当时的内容」 | 记录为事实（`evidence/UI2-P3-PROVENANCE.md`）；提供工作区快照 + 现场一致性 |
| **L2** | **无第三方评审** | P3 的 `PASS / CLOSED` 仅为 Executor 自述 | `evidence/UI2-P3-REVIEWER-STATUS.md` 记录检索快照（含 mtime/size/SHA-256） |
| **L3** | **Penpot 文件不在版本控制内** | 无法比对「P3 当时的 Penpot」与「现在」的对象级差异 | 用 **shapeId + 坐标 + 尺寸 + 文本指纹** 做一致性证据（32/32 一致） |
| **L4** | **现场复核仅到文本层**：未逐对象比对图形、颜色、间距、图层结构 | 「视觉/颜色/Light-Dark 渲染」无法由本次复核证实 | 已在断言说明中标注覆盖范围；视觉证据依赖 2026-09-22 的 PNG + 对照图 |
| **L5** | **P3 中间导出物在仓库外**（`D:\Learn\.drops\penpot-baseline\out\gate*`） | 无法从仓库内追溯「分批导出时的中间状态」 | Bundle 内只保留收口后的 32 板 + 11 对照图；中间导出物**未纳入**（本 Freeze 不复制仓库外目录） |
| **L6** | **PROGRESS 的 P3 记录含 Executor 的 `PASS / CLOSED` 自述** | 易被误当作验收结论 | §0-3 与 §A3 明确标注「自述 ≠ 验收」 |
| **L7** | **`04 · Notes` 是 Penpot 内的文本对象**（非文件） | 其「版本」只能靠现场抽取 | 抽取为 `reference/PENPOT-04-NOTES.full.txt`（140 个文本对象，按 y→x 排序） |
| **L8** | **Bundle 聚合哈希跨 Bundle 口径不同**（P0 = FullName 文化序；P1/P2/本 Bundle = Ordinal） | 聚合值不可直接比较 | 完整性一律以**逐文件 SHA-256** 判定 |

---

## F. Bundle 目录结构

```text
review/ui2-p3/
├── P3-REVIEW-BUNDLE.md                ← 本文件
├── P3-MANIFEST.json                   ← 文件清单（来源 / 路径 / 大小 / SHA-256）
├── P3-FREEZE.md                       ← 冻结记录（含 Ordinal 聚合哈希）
├── reference/
│   ├── UI-2.0-TASKBOOK.md             ← UI 2.0 任务书（工作区副本，未跟踪）
│   ├── UI-FIX-TASKBOOK.md             ← 最终执行任务书（工作区副本，未跟踪）
│   ├── REVIEW-RULE.md                 ← 项目评审规则
│   ├── CANONICAL-SNAPSHOT-AND-AMOUNT-SPEC.md  ← 任务书 §12–§13 摘录
│   ├── PROGRESS-ui2-section.current.md        ← PROGRESS 的 UI 2.0 段（未提交）
│   ├── UI2-SCREEN-MANIFEST.json                ← 32 板机器可读清单
│   ├── PENPOT-04-NOTES.full.txt                ← Penpot 04 · Notes 全文
│   ├── PENPOT-STRUCTURE-INVENTORY.txt          ← 页面/组件/颜色/字体清单
│   ├── PENPOT-SCREENS-RAW.json                 ← Penpot 原始读取结果
│   ├── ANDROID-UI-EVIDENCE-FILES.txt           ← Android 依据文件清单（41/41 存在）
│   └── android/                                ← 41 个 Android 依据文件副本
└── evidence/
    ├── boards/                                 ← 32 块画板 PNG（390×784）
    ├── contact-sheets/                         ← 11 张对照图
    ├── PENPOT-LIVE-VERIFY-2026-09-23.md        ← 现场 vs 基准逐板比对
    ├── PENPOT-BOARD-TEXT-FINGERPRINTS.json     ← 32 板文本指纹 + 36 项断言
    ├── PENPOT-LIVE-FINGERPRINT-SUMMARY.md      ← 指纹与断言的可读摘要
    ├── UI2-P3-BOARD-LIST.md                    ← 32 板清单 + P3-A～F 归属
    ├── UI2-P3-PROVENANCE.md                    ← 溯源与提交状态（含未跟踪事实）
    ├── UI2-P3-KNOWN-ISSUES.md                  ← K1–K11 完整清单
    └── UI2-P3-REVIEWER-STATUS.md               ← 第三方评审状态快照
```

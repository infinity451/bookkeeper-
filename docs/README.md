# Bookkeeper · 文档索引（docs/）

> 本文件是**项目文档的导航总入口**：说明目录结构、归属规则与搬迁前后路径对照。
> 2026-10-16 完成一次整体整理：根目录曾堆积的约 65 个文档已按「类型分目录 + 产出方隔离」迁入本目录。
> 整理只搬文件与同步引用，**未改任何文档内容语义**（历史报告中的旧路径提及按「历史记录」保留，以本文件对照表为准）。

## 0. 目录结构

| 目录 | 放什么 | 数量 |
|---|---|---|
| `docs/taskbooks/` | **任务书**（Owner 批准的需方基线） | 7 |
| `docs/reports/codex/` | **Codex 产出的汇报**：实施报告、整改报告、状态记录、各阶段验收/评估报告、专项调研报告 | 15 |
| `docs/reports/dsh/` | **DSH 产出的汇报**：环境核实、总 Review、复核、部署验收 | 5 |
| `docs/plans/` | 计划、技术规格、决策清单、依赖清单、执行提示词 | 11 |
| `docs/evidence/` | 证据与评估材料（含原始数据 JSON、试点指南/表单） | 28 |
| `docs/notes/` | 规则、角色、清单、边界说明与其它说明性文档 | 9 |
| 根目录 `design/` | 设计源图（品牌图标稿等，与文档分离） | 9 |

**根目录保持不动**：`PROGRESS.md`（进度总账）、`codemagic.yaml`、`requirements.txt`、`run.py`、`.env`(gitignored)、
以及两份**私密账单样本**（`微信支付…eml/.zip`，按根目录路径规则 gitignored，**有意留在原地**以免忽略规则失效）。
根目录 `evidence/`、`review/` 为各阶段**证据包与评审包**（含冻结快照），保持原结构不动。

## 1. 归属规则（Codex / DSH 文件隔离）

- **任务书**（`taskbooks/`）是双方共同遵循的基线，不按产出方拆分；
- **汇报类文档按产出方隔离**：Codex 写的 → `reports/codex/`；DSH 写的 → `reports/dsh/`；
- **DSH 的独立分支文档**（如 `GIT-WORKFLOW-STATUS.md`）按其分支纪律保留在 `dsh/*` 分支，不入本目录；
- 新增文档的默认落点：任务书 → `taskbooks/`；我在执行中的汇报 → `reports/codex/`；DSH 的汇报 → `reports/dsh/`；
  计划与规格 → `plans/`；证据/评估 → `evidence/`；规则与说明 → `notes/`。

## 2. 路径对照表（旧 → 新）

> 除下表外，另有 12 个原先已位于 `docs/` 的文档（`docs/BACKEND-*.md`）同步迁入子目录，
> 其旧路径即 `docs/BACKEND-*.md`，新路径见下表（同名前缀）。

### 2.1 `docs/taskbooks/`（任务书）

| 旧路径 | 新路径 |
|---|---|
| `TASKBOOK.md` | `docs/taskbooks/TASKBOOK.md` |
| `STAGE6-TASKBOOK.md` | `docs/taskbooks/STAGE6-TASKBOOK.md` |
| `ANDROID-0.1.1-TASKBOOK.md` | `docs/taskbooks/ANDROID-0.1.1-TASKBOOK.md` |
| `IOS-TASKBOOK.md` | `docs/taskbooks/IOS-TASKBOOK.md` |
| `UI-2.0-TASKBOOK.md`（未入库） | `docs/taskbooks/UI-2.0-TASKBOOK.md`（仍为未跟踪） |
| `UI-FIX-TASKBOOK.md`（未入库） | `docs/taskbooks/UI-FIX-TASKBOOK.md`（仍为未跟踪） |
| `docs/BACKEND-FOUNDATION-TASKBOOK-v1.2.md` | `docs/taskbooks/BACKEND-FOUNDATION-TASKBOOK-v1.2.md` |

### 2.2 `docs/reports/codex/`（Codex 汇报）

| 旧路径 | 新路径 |
|---|---|
| `BASELINE-ALIGN-REVIEW.md` | `docs/reports/codex/BASELINE-ALIGN-REVIEW.md` |
| `BLIND-REPORT-6M.md` | `docs/reports/codex/BLIND-REPORT-6M.md` |
| `REALDATA-REVIEW.md` | `docs/reports/codex/REALDATA-REVIEW.md` |
| `S2-ACCEPT-REPORT.md` | `docs/reports/codex/S2-ACCEPT-REPORT.md` |
| `S3-EVAL-REPORT-1.md` / `-2.md` / `-3.md` | `docs/reports/codex/S3-EVAL-REPORT-1.md` / `-2.md` / `-3.md` |
| `STAGE2-FINAL-ACCEPTANCE.md` | `docs/reports/codex/STAGE2-FINAL-ACCEPTANCE.md` |
| `IOS-0-REVIEW-REQUEST.md` | `docs/reports/codex/IOS-0-REVIEW-REQUEST.md` |
| `IOS-9-CROSSEND-REPORT.md` | `docs/reports/codex/IOS-9-CROSSEND-REPORT.md` |
| `docs/BACKEND-FOUNDATION-FINAL-IMPLEMENTATION-REPORT.md` | `docs/reports/codex/BACKEND-FOUNDATION-FINAL-IMPLEMENTATION-REPORT.md` |
| `docs/BACKEND-REVIEW-REMEDIATION-REPORT.md` | `docs/reports/codex/BACKEND-REVIEW-REMEDIATION-REPORT.md` |
| `docs/BACKEND-V1.2-STATUS.md` | `docs/reports/codex/BACKEND-V1.2-STATUS.md` |
| `docs/BACKEND-PHASE1-5-STATUS.md` | `docs/reports/codex/BACKEND-PHASE1-5-STATUS.md` |
| （新增，无旧路径）`WECHAT-PAY-ACCESS-RESEARCH.md` | `docs/reports/codex/WECHAT-PAY-ACCESS-RESEARCH.md`（微信支付交易获取与开源项目调研，2026-10-16） |

### 2.3 `docs/reports/dsh/`（DSH 汇报）

| 旧路径 | 新路径 |
|---|---|
| `docs/BACKEND-PHASE0-ENV-REPORT.md` | `docs/reports/dsh/BACKEND-PHASE0-ENV-REPORT.md` |
| `docs/BACKEND-FINAL-REPORT.md` | `docs/reports/dsh/BACKEND-FINAL-REPORT.md` |
| `docs/BACKEND-PHASE1-5-REVIEW-REPORT.md` | `docs/reports/dsh/BACKEND-PHASE1-5-REVIEW-REPORT.md` |
| `docs/BACKEND-PHASE1-5-REREVIEW-REPORT.md` | `docs/reports/dsh/BACKEND-PHASE1-5-REREVIEW-REPORT.md` |
| `docs/BACKEND-PHASE6-DEPLOYMENT-REPORT.md` | `docs/reports/dsh/BACKEND-PHASE6-DEPLOYMENT-REPORT.md` |

### 2.4 `docs/plans/`（计划与规格）

| 旧路径 | 新路径 |
|---|---|
| `SERVER-INFRA-PLAN.md` | `docs/plans/SERVER-INFRA-PLAN.md` |
| `STAGE3-PLAN.md` / `STAGE3-TECH-SPEC.md` | `docs/plans/STAGE3-PLAN.md` / `STAGE3-TECH-SPEC.md` |
| `STAGE4-PLAN.md` / `STAGE5-PLAN.md` / `STAGE6-PLAN.md` | `docs/plans/STAGE4-PLAN.md` / `STAGE5-PLAN.md` / `STAGE6-PLAN.md` |
| `STAGE6-DECISIONS.md` / `STAGE6-DEPENDENCIES.md` | `docs/plans/STAGE6-DECISIONS.md` / `STAGE6-DEPENDENCIES.md` |
| `IOS-DEPENDENCIES.md` | `docs/plans/IOS-DEPENDENCIES.md` |
| `docs/BACKEND-FOUNDATION-EXECUTION-PLAN.md` | `docs/plans/BACKEND-FOUNDATION-EXECUTION-PLAN.md` |
| `docs/BACKEND-VM-PHASE0-DSH-PROMPT.md` | `docs/plans/BACKEND-VM-PHASE0-DSH-PROMPT.md` |

### 2.5 `docs/evidence/`（证据与评估）

| 旧路径 | 新路径 |
|---|---|
| `ASK-EVAL-1.md` / `ASK-EVAL-RAW.json` | `docs/evidence/ASK-EVAL-1.md` / `ASK-EVAL-RAW.json` |
| `NL-EVAL-50.md` | `docs/evidence/NL-EVAL-50.md` |
| `S2-ACCEPT-RAW.json` | `docs/evidence/S2-ACCEPT-RAW.json` |
| `S3-EVAL-BASELINE.md` / `S3-EVAL-DIAG-LLM.md` / `S3-EVAL-DIAG-RAW.json` / `S3-EVAL-RAW.json` / `S3-EVAL-RAW-SCOPE.json` | `docs/evidence/` 同名 |
| `STAGE2-FINAL-BLIND-README.md` | `docs/evidence/STAGE2-FINAL-BLIND-README.md` |
| `STAGE6-6.1-TEST-EVIDENCE.md` ～ `STAGE6-6.7-EVIDENCE.md`（7 个） | `docs/evidence/` 同名 |
| `STAGE6-6.8-*.md`（9 个：AI-MODES / BRAND-ICON / FEEDBACK-FORM / GATE-COUNTERS-EVIDENCE / GATE-RECORD-TEMPLATE / HOME-V1 / PHONE-TRIAL-GUIDE / UI-FEEDBACK / USAGE-GUIDE） | `docs/evidence/` 同名 |
| `IOS-0-EVIDENCE.md` / `IOS-8-EVIDENCE.md` | `docs/evidence/IOS-0-EVIDENCE.md` / `IOS-8-EVIDENCE.md` |

### 2.6 `docs/notes/`（规则与说明）

| 旧路径 | 新路径 |
|---|---|
| `AI-REVIEW.MD` | `docs/notes/AI-REVIEW.MD` |
| `BACKLOG.md` / `BLOCKED.md` | `docs/notes/BACKLOG.md` / `BLOCKED.md` |
| `REVIEW-RULE.md` / `Reviewer.md` | `docs/notes/REVIEW-RULE.md` / `Reviewer.md` |
| `STAGE6-CROSSEND-VALIDATION-BOUNDARY.md` | `docs/notes/STAGE6-CROSSEND-VALIDATION-BOUNDARY.md` |
| `STAGE6-REUSE-BOUNDARY.md` | `docs/notes/STAGE6-REUSE-BOUNDARY.md` |
| `UI-notes.md` | `docs/notes/UI-notes.md` |
| `IOS-DEV-WITHOUT-MAC-RESEARCH.md`（未入库） | `docs/notes/IOS-DEV-WITHOUT-MAC-RESEARCH.md`（仍为未跟踪） |

### 2.7 `design/`（设计资产）

| 旧路径 | 新路径 |
|---|---|
| `bookkeeper.jpeg`（品牌图标源图） | `design/bookkeeper.jpeg` |
| `Bookkeeper App Icon 设计（浣熊融合）*.png`（4，未入库） | `design/` 同名 |
| `ChatGPT Image 2026年9月*.png`（4，未入库） | `design/` 同名 |

## 3. 引用同步说明（哪些已改、哪些按历史保留）

**已同步更新的引用**（避免断链）：

- 文档内 Markdown 链接：`docs/reports/codex/` 下 4 个后端文档的 21 处相对链接（已复扫 0 断链）；
- 代码/配置级路径读取（3 处，属真实功能依赖）：
  `ios/BookkeeperCore/Tests/BookkeeperCoreTests/RepoPaths.swift`（读边界文档）、
  `ios/tools/verify_frozen_assets.py`（同上）、`tests/self/ask_eval_runner.py`（读 `ASK-EVAL-RAW.json`）；
- 冻结资产清单：`docs/notes/STAGE6-CROSSEND-VALIDATION-BOUNDARY.md` 表格中 7 条已搬迁条目路径
  （哈希不变；`ios/tools/verify_frozen_assets.py` 复跑 **28/28 通过**）；
- 活文档与注释：`android/README.md`、`ios/README.md`、`deploy/README.md`、`codemagic.yaml`、
  `LedgerStore.swift`、`GoldenFixtures.swift`。

**按历史保留（不改写）**：`PROGRESS.md`、`review/**`、`evidence/**` 以及各历史报告正文中对旧路径的**文字提及**
（属当时事实的记录）；需要定位时以本文件第 2 节对照表为准。

**有意不改的代码注释**：`app/**`（`models.py`、`services/importing.py`、`services/report.py` 等）与
`tests/self/*_data.py` 属于**哈希冻结资产**（见 `docs/notes/STAGE6-CROSSEND-VALIDATION-BOUNDARY.md` 的资产表），
改动任意字节都会导致 `ios/tools/verify_frozen_assets.py` 校验失败，因此这些文件内对旧文档路径的注释**保持原样**，
不做路径改写；`review/**` 下的冻结评审包同理（内含清单哈希）。

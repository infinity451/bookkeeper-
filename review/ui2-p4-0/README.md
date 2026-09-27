# UI 2.0 P4-0 · Baseline Consistency / 启动前置收口（2026-09-23）

> **性质**：P3 已由 Owner Final Acceptance 正式收口（`UI 2.0 Phase 3（P3-A～F） = PASS / CLOSED`）。
> 本批次为 **P4-0 启动前置收口**：把 P3 之外的 4 张板正式归属、修正预算页 AI 状态语义、固化 Home 可见性决定、并完成版本控制前的治理记录。
> **不重开 P3**；**未修改** `review/ui2-p3/`、`review/ui2-p3-fix-01/`、`review/p0|p1|p2`；**未进入 P4-A**。

## 1. 月报 / 预算 4 板的正式归属

| 板 | 归属 |
|---|---|
| `月报 Month Report · Light · 390×784` | **P4-0** |
| `月报 Month Report · Dark · 390×784` | **P4-0** |
| `预算 Budget · Light · 390×784` | **P4-0** |
| `预算 Budget · Dark · 390×784` | **P4-0** |

说明：这 4 张板**不是 P3 的 reopen 项**；其后续修改与验收一律在 **P4-0** 名下进行。

## 2. 预算页 AI 建议：改为真实语义（已完成）

**Android 真实能力**（`repo:android/app/src/main/java/com/bookkeeper/app/ui/BudgetActivity.kt` + `values/strings.xml` + `layout/activity_budget.xml`）：

- 卡片含按钮 `budget_advice_button` =「**生成调整建议**」，**由用户点击后**才请求建议；
- 建议文本视图初始为空；点击后依次进入 `budget_advice_loading`「正在请求建议…」→ 成功（`budget_advice_heading`「AI 建议（仅文字，不修改预算与账务）：」+ 文本）/ `budget_advice_empty`「尚未设置预算，无法生成调整建议」/ `budget_advice_error`；
- 隐私口径 `budget_privacy_note`：「建议只发送当月聚合预算摘要…不自动修改任何数据。」

**本次修改（最小）**：

| 动作 | 内容 |
|---|---|
| 删除 | 两行**虚构的已生成建议**（L/D 各 2 个文本对象，共 4 个）：`本月餐饮支出较上月增加 18%，` / `建议适当控制外出就餐频次。` |
| 新增 | 真实按钮 **`btn-生成调整建议`**（118×32，样式取自同页 `btn-添加预算`：圆角 14、ink 文案），L/D 各 1 个 |
| 未改 | 卡片尺寸（350×86）与页面整体结构；未新增 AI 能力；未改隐私口径与其它卡片 |

证据：`evidence/budget-after/`（修复后 2 板）、`evidence/contact-sheet-budget-ai-state.png`、`evidence/log-p4-0-fix.md`。

## 3. Home 最近流水：Owner 决定（无设计改动）

> **不要求**首屏无需滚动即可看到全部 5 条最近流水；**5 条记录实际存在即可**。
> **不得**压缩 Hero、预算卡、支出卡或流水行高，**不得**进行版式重排。

→ 该项**不再作为 P4 blocker**，且本次**未做任何修改**（此前实测：5 条金额行均存在于设计中，y=576/636/720/780/840，受 390×784 视口 + 72px 底部导航裁切）。

## 4. Git / 证据治理

完整清单与建议动作见 **`GOVERNANCE.md`**（含每项资产的 git 跟踪状态、当前 `git status` 快照、冻结包完整性校验、引用关系检查）。

要点：两份 UI 2.0 任务书与全部 `review/*` 证据包**均未被 git 跟踪**；`PROGRESS.md` 的 UI 2.0 段与 `Reviewer.md` 的追加内容均为**未提交的工作区改动**。
**本任务不执行 add / commit / push**，仅完成治理记录。

## 5. 边界遵守

- 未重开 P3；未扩展 Token；未修改底部导航；未新增功能；未重新设计页面；
- 未处理 K3（Android 缺陷）与 K6 / K7 / K8 / K9 等已登记非阻断项；
- **未进入 P4-A 及后续页面精修**；
- 未修改 `review/ui2-p3/`、`review/ui2-p3-fix-01/`、`review/p0|p1|p2` 与历史 Reviewer 结论。

## 6. 目录

```text
review/ui2-p4-0/
├── README.md                       ← 本文件
├── GOVERNANCE.md                   ← Git / 证据治理记录（生成）
└── evidence/
    ├── budget-after/               ← 预算 L/D 修复后导出（2 张）
    ├── contact-sheet-budget-ai-state.png
    └── log-p4-0-fix.md             ← 修复执行明细（删除/新增/样式取值）
```

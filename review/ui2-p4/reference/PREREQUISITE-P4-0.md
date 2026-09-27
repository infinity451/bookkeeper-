# P4 前置依据：P4-0（Baseline Consistency / 启动前置收口）

> 本文件是 P4 Freeze 的**前置依据摘录**，不替代 P4-0 自身的 Freeze 与审查报告。
> 原件（**只读引用，未修改**）：
> - `repo:review/ui2-p4-0/P4-0-FREEZE.md`（SHA-256 `BC7F0FF63BB63921CF800BAE64D9657CC52E2BD202425E7A884E364A5FA8D31D`）
> - `repo:review/ui2-p4-0/P4-0-REVIEW-REPORT.md`（SHA-256 `19A72EF7FCB4DA2499A68AC54C6306E439C3337B26CBABE9EC4D7BC22C972AF3`）
> - `repo:review/ui2-p4-0/P4-0-MANIFEST.json`（10 文件；聚合 SHA-256 `CD1B68EF1B359699BE51F587FB5965E4FA96D20377DE764D975BA8906B1B8590`）
> - `repo:review/ui2-p4-0/GOVERNANCE.md`、`README.md`

## 1. P4-0 冻结范围（2026-09-23 20:23:19）

1. **月报 / 预算 4 板正式归属 P4-0**（月报 L/D + 预算 L/D；非 P3 reopen 项）。
2. **预算页 AI 建议改为 Android 真实语义**：删除虚构的「已生成建议」两行（L/D 各 2 个文本对象），新增按钮 `btn-生成调整建议`（118×32）；卡片尺寸与页面结构未改。
3. **Home 最近流水决定**：不要求首屏全显；5 条存在即可；不得压缩 Hero / 卡片 / 行高、不得版式重排（无设计改动）。
4. **Git / 证据治理**：`GOVERNANCE.md` 记录 12 项资产跟踪状态与 5 条入库建议（**未执行** add / commit / push）。

## 2. P4-0 独立审查结论（Reviewer，2026-09-23）

- 计数：**Blocker 0 ｜ Major 0 ｜ Minor 3（F1/F2/F3）｜ Observation 3（F4/F5/F6）**；满足 Reviewer PASS 条件，但**未**由其标记 PASS / CLOSED（收口形式由 Owner 决定）。
- 边界：未重开 P3、未改 Android / 冻结证据、未进入 P4-A。

### 2.1 与本轮 P4 直接相关的三项

| ID | 级别 | 结论（摘录） | 本轮 P4 处置 |
|---|---|---|---|
| **F1** | Minor | 新增按钮样式与 Android `UiSecondaryButton` **不一致**：Penpot 用 `surface`（`#FFFFFF`/`#1A1D1B`）、字号 13，Android 为 `surface_variant`（`#EDF1EE`/`#262B28`）、15sp bold、圆角 14 | **已按 Android 统一样式**：314×48 通栏、`surface_variant`、圆角 14、`ink`、15/700（现场实测见 `../evidence/PENPOT-LIVE-VERIFY-2026-09-24.md` §5） |
| **F2** | Minor | 修正后 AI 卡仍与 Android **初始态**不完全对应：保留了初始态不显示的「AI 预算建议」标题，且缺 `budget_privacy_note`（350×86 卡片容不下完整初始态） | **已补完**：卡片 350×124 = 通栏按钮 + **空文本位**（对应初始为空的 `budget_advice_text`）+ 两行隐私说明；**不再绘制标题** |
| **F4** | Observation | Penpot 预算板的「**+ 添加预算**」在 Android 中无对应物，却被用作新按钮的样式模板 | **已删除** `btn-添加预算`（`添加预算` = 0 处）；保存能力改用 Android 真实控件（保存总预算 / 保存分类预算） |

### 2.2 其它 P4-0 事项

- **F3**（README 文件名 / 目录树不一致）属 P4-0 文档内部问题，本轮不修改其文件。
- **F5**（`ui2-p3-fix-01` 无 MANIFEST）与 **G1/K10**（UI 2.0 记录未纳入 git）为治理事项，本轮**未处理**（见 `../evidence/UI2-P4-KNOWN-ISSUES.md` B 表）。
- **Owner 指令（本轮开工指令，2026-09-24）** 明确：按 Android `UiSecondaryButton` 统一样式；按 Android 真实初始态处理（允许调整卡片高度）；不虚构 `+ 添加预算`；Budget 使用真实的总预算 / 分类预算输入与保存语义。

## 3. 前置包完整性（本轮独立复算）

| Bundle | 清单文件数 | 缺失 | SHA-256 变化 |
|---|---|---|---|
| `review/p0` | 19 | 0 | **0** |
| `review/p1` | 33 | 0 | **0** |
| `review/p2` | 23 | 0 | **0** |
| `review/ui2-p3` | 102 | 0 | **0** |
| `review/ui2-p4-0` | 10 | 0 | **0** |

> 复算方式：读取各 Bundle 的 `*-MANIFEST.json`，对清单内每个文件重新计算 SHA-256 并与登记值比对（脚本 `../reference/scripts/` 同目录的 `p4-verify-upstream.ps1` 逻辑；结果见 `../P4-FREEZE.md`）。

## 4. P4 与 P4-0 的边界关系

- P4-0 为**状态与文案级**收口，未改页面结构；**P4 为页面精修批次**，在其基础上修改 Home / Budget / Month Report 共 10 板。
- P4-0 冻结的「Home 最近流水不要求首屏全显、不得压缩版式」决定在 P4 中**继续遵守**（5 行行高 54 未压缩；见 `../evidence/UI2-P4-KNOWN-ISSUES.md` N-P4-5）。
- P4-0 冻结的月报 / 预算**归属**在 P4 中继续有效（这 4 板属 P4-0 名下，P4 对其做页面级精修）。

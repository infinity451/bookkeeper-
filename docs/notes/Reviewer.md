# Reviewer

## Reviewer 工作规则

本文件记录项目独立审查结果。
具体审查规则见 `REVIEW-RULE.md`。

### 本文件的整理说明（2026-09-14）

- 本文件由独立 Reviewer（不做实现的审查方）于 2026-09-14 依据 `REVIEW-RULE.md` §13 建立。
  此前项目内**没有** `Reviewer.md`；历史 Review 结论散落在 `PROGRESS.md` 的阶段收口小节、
  各阶段 EVIDENCE 文档与提交记录中（**不是**独立审查记录文件）。
- 本文件**按阶段追加、不覆盖历史**；只记录"Reviewer 验证到了什么、结论是什么"，
  不复制 `PROGRESS.md` 的开发过程与逐条 commit。
- **证据边界（必须如实说明）**：历次 Review 的原始汇报文本产生于 Reviewer 会话，
  **不在项目仓库内**。因此部分早期条目的**日期精度**与 **P 级条目明细**存在无法复核的部分，
  已在对应条目下逐条标注「**证据不足 / 无法确认**」；未标注的条目均有项目内材料佐证（文件、测试、XML、提交、哈希）。
- **真实性声明**：本文件不删除历史失败记录（含不通过 / Conditional Pass），
  不把 Conditional Pass 写成 Pass，不把「未验证」写成「已验证」，不把推测写成事实。

---

## Stage 1

### Review: 2026-09（日期精度：无法确认到日）

- 基线：Stage 1 开发完成快照（含 `6bddf1a` 之后）
- 任务书：`TASKBOOK.md` Stage 1（任务 1.1 记账 / 1.2 流水 / 1.3 规则分类 / 1.4 纠错学习）
- 审查范围：Stage 1 全部四项任务 + 全新环境启动 + 自测；只读，不修改代码
- 结论：**Pass（开发侧通过）**

#### 已确认

- 1.1–1.4 四项任务完成；全新环境启动可用；`tests/self` 基线测试全绿（当时 64 passed）。
- **P1（任务 1.4 未收口）在审查快照之后已由 `6bddf1a` 正式收口**（含 `test_learning.py` 5 用例、PROGRESS 更新）
  → 该 P1 记为**已满足**，不需要重复动作（结论落地记录见 `PROGRESS.md`「Review 修复与记录」）。

#### P0

- 无

#### P1

- 无（原 P1「任务 1.4 未收口」已关闭，见上）

#### P2

- 50/50 = 100% 为**自建中立样本自测**结果，不代表真实世界泛化（真实案例待阶段 2 导入后单独 Review）。
- 内置规则经**类目名称路径**引用，类目重命名后规则可能失效（启用前评估）。
- `UserRule` 按 merchant_token **子串**匹配，同前缀商户可能互相覆盖（暂接受并记录）。

#### P3

- 无记录（**无法确认**当时是否另有 P3 条目）。

#### 需要领导决定

- **收入类目结构差异**：收入类目按领导纪要改为**独立 7 个一级**
  （工资薪酬/兼职经营/投资理财/资产收入/退款报销/红包礼金/其他收入），与任务书 0.2 示例
  （单一"收入"一级 + 5 个二级）不同。属 B1「树可改」+ 领导明确需求。
  判卷尚未注入、**无法确认**是否有硬断言 → 待判卷注入后核验；若有硬断言，按 `BLOCKED.md` 上报裁决，不擅自回退。
- **人工用户验证门禁**：经领导裁决**延期至 App 版本**（不阻塞阶段 2，标记「待后续补齐」）。

#### 独立验证

- 复核项与依据记录于 `PROGRESS.md`「Review 修复与记录（独立 Review 结论落地，2026-09）」与
  「阶段 1 最终 Review（独立 Review 结论，2026-09）」两节。
- 逐项独立复算的过程记录**未归档到项目内** → **证据不足**，此处不声称已复算。

#### 最小修复

- 无（P2 一律记录、不重构）。

#### 下一步

- Pass → 进入阶段 2（真实数据导入）。

### Review: 2026-09 · 阶段 1 最终 Review（日期精度：无法确认到日）

- 基线：阶段 1 收口快照
- 任务书：`TASKBOOK.md` Stage 1
- 审查范围：阶段 1 最终交付（1.1–1.4 + 全新环境启动 + 测试）
- 结论：**Pass（开发侧通过，可进入阶段 2）**

#### 已确认

- 1.1 记账 / 1.2 流水 / 1.3 规则分类（50/50 准确率）/ 1.4 纠错学习 / 全新环境启动 / 自测 均通过。

#### P0 / P1

- 无

#### P2（四条，记录、不重构）

- 商户 token 子串过宽（如"美团"可能覆盖"美团单车"）。
- 收入编辑页仍展示"按备注自动分类"选项（后端已拒收入 auto，仅 UI 提示问题）。
- `UserRule` 与交易更新**非单事务**（学习先于交易提交，理论原子性缺口）。
- 100% 准确率为自建样本自测，不代表真实世界泛化（真实案例待阶段 2 导入后积累，单独 Review）。

#### P3

- 无记录（**无法确认**）。

#### 需要领导决定

- 无（人工验证门禁延期已由领导裁决，见上一条 Review）。

#### 独立验证

- 见上；原始复算记录未归档 → **证据不足**。

#### 下一步

- Pass → 进入阶段 2。

---

## Stage 2

### Review: 2026-09 · Stage 2 功能 Review（2.1–2.5）（日期精度：无法确认到日）

- 基线：Stage 2 功能完成快照
- 任务书：`TASKBOOK.md` Stage 2（导入 / 预览 / 去重 / 分类 / 列表）
- 审查范围：微信/支付宝账单解析、预览、去重口径、导入入库；只读
- 结论：**Pass（无 P0/P1）**，并记录 P2

#### 已确认

- 导入链路（解析 → 预览 → 确认 → 单事务入库）可用；金额/日期/去重口径与冻结契约一致。

#### P0 / P1

- 无

#### P2

- 损坏/加密 xlsx 上传曾返回 500（页面不可读报错）。
- 导入金额超过两位小数曾**静默舍入**（与手动入口"拒绝"不一致）。
- 预览金额合计**未分列**且含重复行，易误读。

#### P3

- 无记录（**无法确认**）。

#### 独立验证

- 复核实测：损坏 xlsx **零写入**、超两位小数**拒绝**、预览分列（支出/收入/重复单列）。
  证据见 `PROGRESS.md`「阶段 2 Review 修复」节与 `S2-ACCEPT-REPORT.md`。

#### 最小修复

- 三项 P2 修复（xlsx 异常包装为 ValueError；超两位小数拒绝；`build_preview` 返回
  expense/income/duplicate_sum_cents 分列），均伴随回归测试。

#### 下一步

- 修复后复审（见下条 Re-review）。

### Re-review: 2026-09 · Stage 2 P2 修复复测（日期精度：无法确认到日）

- 复核基线：上述三项修复提交
- 结论：**Pass**

#### 已确认

- 三项 P2 关闭：① 损坏/加密 xlsx 页面可读报错且零写入；② 导入超两位小数直接拒绝、不静默舍入；
  ③ 预览金额支出/收入分列、重复行金额单列并注明"将跳过，金额不计入"。
- 未发现新增回归（当时 `tests/self` 全绿）。

#### 待办（当时）

- 判卷注入后按 samples 对齐解析字段/表头，确认两平台各 100 条解析正确率 ≥95%。

### Review: 2026-09 · 第二轮真实数据 Review（诊断性，非验收结论）（日期精度：无法确认到日）

- 审查范围：真实账单误判案例的**机制归因**（不修改规则、不为提分扩规则）
- 结论：**通过（诊断性 Review；未对阶段验收下结论）**

#### 已确认（结论落地记录见 `REALDATA-REVIEW.md`、`PROGRESS.md`）

- 主要问题**不是规则数量不足**，而是**平台聚合词"自信错分"**；大量"未分类"属**正确不猜**。
- 不继续扩充默认规则库；支付宝内部资金流过滤保持现状、不扩大。
- 平台聚合词（美团/京东/苏宁等）不改已冻结 1.3 基线；**判卷基线验收完成后**单独做规则 Review（重点"减法"）。
- 「记住此商户」= 下一阶段产品候选：未命中 → 手动分类 → **用户显式确认记住** → 写 `UserRule`
  （不自动学习、不新增 Merchant 表），待裁决后实现。
- 真实误判按四类归档：规则可解决 / UserRule 可解决 / 应保持未分类 / 未来 AI 更适合。
- 当前**不新增** Merchant、confidence、ML 机制，也不新增模型字段或复杂 NLP。

#### P0 / P1 / P2 / P3

- 本轮为诊断性审查，未按阶段验收提 P 级条目；**原始汇报未归档 → 明细无法确认**。

#### 需要领导决定

- 第三轮 Review 确认同一方向（2026-09，`REALDATA-REVIEW.md` 为后续规则设计依据）；
  产品方向变更（如"记住此商户"）属领导决策，待裁决后实现。

#### 下一步

- 按上述方向继续记录真实案例，不据评测调优。

### Review: 2026-09 · Stage 2 Final Acceptance 盲测复核（日期精度：无法确认到日）

- 基线：盲测集（Blind batches + 独立 Gold，由 Reviewer 于上一轮独立预处理，固定分母）
- 任务书：`TASKBOOK.md` Stage 2 验收（两平台各 100 条解析正确率 ≥95%）
- 审查范围：盲测跑分结果与判定口径；只读，不修改 Gold/BLIND/Baseline
- 结论：**Pass（Stage 2 Final Acceptance 可正式收口）**

#### 已确认

- 微信 / 支付宝解析正确率**各 100%**（微信 1735/1735、支付宝 315/315，**0 failure**）。
- **22 个 Batch 全覆盖、逐行复核**；盲测集与 Gold 分离、分母固定，未使用分类器输出构造 Gold。

#### P0 / P1 / P2 / P3

- 无 P0/P1；P2/P3 明细**无法确认**（原始汇报未归档）。

#### 独立验证

- 逐 Batch 独立复核；证据见 `STAGE2-FINAL-ACCEPTANCE.md`、`STAGE2-FINAL-BLIND-README.md`、
  `BLIND-REPORT-6M.md`、`PROGRESS.md`（「Reviewer 已独立复核通过（22 Batch 全覆盖、逐行复核）」）。

#### 下一步

- Stage 2 收口 → 进入 Stage 3。

---

## Stage 3

### Review: 2026-09 · S3-P0 + S3-P1（日期精度：无法确认到日）

- 基线：Stage 3 S3-P0/S3-P1 完成快照
- 任务书：`STAGE3-TECH-SPEC.md` v1.0 + Stage 3 规划 v2.0
- 审查范围：确定性解析/确认入库链路、`/ai` 页面与 `/api/ai/confirm`；只读
- 结论：**Fail（不通过）**

#### P1

- **P1-1**：确认（confirm）路径的 `source` 语义与冻结契约不自洽（候选 source 需归一：
  规则命中 → `builtin_rule`、LLM/手选 → `manual`、未分类 → 兜底叶 + `unclassified`）。
- **P1-2**：跨日测试失败（测试未注入固定 `today`，导致跨日不稳定）。

#### 已确认

- parse 任何状态**不落库**；页面与接口基本可用，但上述两项阻断阶段通过。

#### 下一步

- 执行者最小修复 → Reviewer 复审（见下条 Re-review）。

### Re-review: 2026-09 · S3-P0/P1 修复复审（日期精度：无法确认到日）

- 复核基线：P1 修复提交
- 结论：**Pass**

#### 已确认

- 原 P1-1 关闭：候选 `source` 语义已归一。
- 原 P1-2 关闭：跨日测试注入固定 `today`。
- 回归：`tests/self` **108 passed**。

#### 下一步

- 进入 S3-P3（50 条评测集）。

### Review: 2026-09 · S3-P3 评测集草案 + 冻结方案（日期精度：无法确认到日）

- 审查范围：50 条评测样本、expected 口径、判分口径、冻结方案；只读，不做正式跑分
- 结论：**Conditional Pass**

#### P1

- P1-1：R03 样本金额解析**误判**（expected 与本地确定性解析口径冲突）。
- P1-2：D 类样本**丢失金额**信息。
- P1-3：C01 样本与冻结口径不符（样本本身不成立）。

#### P2

- 指标口径不完整（需明确分项指标与分母）。

#### 下一步

- 最小修复评测集与口径 → Re-review。

### Re-review: 2026-09 · S3-P3 评测集 P1 修复复审（日期精度：无法确认到日）

- 复核基线：评测集修复提交
- 结论：**Pass**

#### 已确认

- 50 条样本 `expected` 与冻结口径**逐条一致、0 问题**（独立复核，不接受汇报结论）。
- 回归：`tests/self` **110 passed**。

#### 下一步

- 允许进行 REAL 正式跑分。

### Review: 2026-09 · S3-P3 REAL 正式跑分复核（日期精度：无法确认到日）

- 审查范围：正式 50 条跑分结果与归因可行性；只读，不调优
- 结论：**Conditional Pass**

#### 已确认

- 跑分口径与既定分母正确：**overall 32/50 = 64%**（如实记录，未达标部分未被美化）。

#### P1

- **P1**：raw 记录**未保存 LLM 过滤前的原始候选**，导致失败样本**无法归因**（不可判定是模型问题还是服务端过滤问题）。

#### P2

- 报告的 commit 标注与 raw meta 不一致。

#### 下一步

- 需补可观测性（诊断）→ 见下条 Review；不据成绩调整评测集。

### Review: 2026-09 · S3-P3 LLM 候选可观测性诊断复核（日期精度：无法确认到日）

- 审查范围：诊断记录与证据链；**只做诊断复核，不修改、不调优**
- 结论：**Pass（诊断性）**

#### 已确认

- trace 记录**中性**（不偏向任何归因结论）。
- 17 条 vocabulary 相关证据**充分**。
- I05 样本**不宜**定性为"理解错误"（证据不支持）。
- 真实调用**可信但非完全可证明**（该限制已如实标注）。

#### P0 / P1

- 无

#### 下一步

- 据诊断结论做 vocabulary 对齐。

### Review: 2026-09 · S3-P3 vocabulary 对齐修改复核（日期精度：无法确认到日）

- 审查范围：vocabulary 对齐改动及其效果；只读，不修改 prompt/规则库/Gold/BLIND/Baseline
- 结论：**Pass（可作 Stage 3 收口依据）**

#### 已确认

- 成绩 **46/50 = 92%**；vocabulary 类失败 **17 → 0**；**未发现副作用**（其余分项无回归）。
- 余留 4 条属**语义/口径边界**（非实现缺陷），已记录为后续候选：
  L06/N02/G01/I03 四条模型叶子语义差异；I03 边界观察（模型建议命中默认叶致候选重复；
  树内含 `/` 叶子名如「资产收入·设备/物品出租」被建议时服务端 format 拒绝）。
- 上述候选**非 Stage 3 阻塞项**，留待后续单独 Review。

#### 下一步

- **Stage 3 正式收口**：不再修改代码/Prompt/评测答案/Stage 1 规则，不继续调优。

---

## Stage 4

### Review: 2026-09 · `STAGE4-PLAN.md` v0.1（日期精度：无法确认到日）

- 审查范围：月报 / 异常提醒 / 自然语言查账的规划与口径；只读，不实现
- 结论：**Conditional Pass**

#### P1

- P1-1：4.3（查账）的**时间端点必须由本地确定性解析派生**，不得由 LLM 产出（规划表述需封死）。
- P1-2：月报**默认月应为"最近已完成月"**，避免部分月数字误导。

#### 下一步

- 修订规划（v0.2）→ 快速复核。

### Re-review: 2026-09 · `STAGE4-PLAN.md` v0.2（日期精度：无法确认到日）

- 结论：**Pass**

#### 已确认

- 上轮提出的 **6 项口径全部封死**；未修改任务书及 Stage 1-3 冻结内容；未扩大范围。

#### 下一步

- 按规划开工 4.1。

### Review: 2026-09 · Stage 4.1 服务层（月报）（日期精度：无法确认到日）

- 审查范围：`build_monthly_report` 实际口径与 v0.2 一致性
- 结论：**Pass**
- P0 / P1：无
- P3：2 条（记录性；明细**无法确认**）
- 特别裁决：**"历史不足 3 个月"按整个账本最早交易月判断**；Reviewer 确认与 v0.2 口径自洽（未记为问题）。
- 独立验证：`tests/self` **126 passed**（114 基线 + 12 新增），1.3 准确率 50/50 保持。
- 下一步：允许做 `/report` 页面与 4.2/4.3。

### Review: 2026-09 · Stage 4.2 异常提醒（日期精度：无法确认到日）

- 审查范围：异常提醒口径（仅支出、已完成月、前 3 月均值、`month×3 > n×base_total` 严格大于、基线 0 不触发）
- 结论：**Pass**
- P0 / P1：无
- P3：2 条（记录性；明细**无法确认**）
- 特别裁决：**"历史不足 3 个月"按整个账本最早交易月判断，而非逐类目判断** ——
  Reviewer 确认**与 v0.2 的"该类目不评估"口径等价**（未记为偏差）。
- 独立验证：`tests/self` **138 passed**（126 + 12 新增）。
- 下一步：`/report` 页面。

### Review: 2026-09 · Stage 4 `/report` 页面（日期精度：无法确认到日）

- 审查范围：页面渲染、UI 零计算纪律、真实渲染证据
- 结论：**Pass**
- P0 / P1：无
- P3：3 条（记录性；明细**无法确认**）
- 独立验证：`tests/self` **138 passed**（服务层未动）；改用**真实渲染证据**（headless 截图 + 像素扫描）。
- 下一步：4.3 服务层与评测。

### Review: 2026-09 · Stage 4.3 服务层 + 评测（日期精度：无法确认到日）

- 结论：**Pass**
- 独立验证：`tests/self` **169 passed**（138 + 31 新增），1.3 准确率 50/50 保持。
- 下一步：`/ask` 页面与 `/api/ask` 路由。

### Review: 2026-09 · Stage 4 `/report` 分类 UI 修正（日期精度：无法确认到日）

- 审查范围：分类降序 + 占比条、`.fill` inline → `display:block` 根因修复
- 结论：**Pass（记录为非阻塞改进保留）**
- 独立验证：headless 截图 + 像素扫描（支出 208/118/38/8/2px、收入 315/63px）。
- 回归：`tests/self` **169 passed** 保持。

### Review: 2026-09 · Stage 4 最终交付（`/ask` + `/api/ask`）（日期精度：无法确认到日）

- 审查范围：查账四态契约（ok/clarify/unsupported/error）、LLM 仅给意图枚举、本地解析 N/日期/类目
- 结论：**Pass → Stage 4 可正式收口**
- P0 / P1 / P2 / P3：**无法确认**（原始汇报未归档；`PROGRESS.md` 只记录收口事实）
- 独立验证：复用已 Review 的 `ask_ledger`（服务层/口径**零改动**）；`tests/self` **169 passed**；
  `/report` 分类 UI 修正作为**非阻塞改进保留**。
- 下一步：进入 Stage 5。

---

## Stage 5

### Review: 2026-09 · `STAGE5-PLAN.md` v0.2 + BLOCKED 归档（日期精度：无法确认到日）

- 审查范围：预算模型与口径、删除保护边界、BLOCKED 归档处置
- 结论：**Conditional Pass**

#### P1

- P1：`Budget.category_id` 采用 FK + `ON DELETE SET NULL`，与"不扩展 Stage 0/1 删除保护"的表述**存在自相矛盾**，需封死口径后开工。

#### 下一步

- 修订规划（v0.3）→ 快速复核。

### Re-review: 2026-09 · `STAGE5-PLAN.md` v0.3（日期精度：无法确认到日）

- 结论：**Pass**

#### 已确认

- ① `Budget.category_id` = FK + `ON DELETE SET NULL` 与"不扩展删除保护"**自洽**；
- ② total 预算、正常 category 预算、已删除类目**悬空预算**可明确区分；
- ③ `UNIQUE(scope_type, category_id)` 下**多个 NULL** 的行为及服务层唯一性口径已写清。

#### 下一步

- 按实现顺序开工 5.1。

### Review: 2026-09 · Stage 5.1（预算模型与设置）（日期精度：无法确认到日）

- 结论：**Pass**
- P0 / P1：无
- P3：2 条（记录性；明细**无法确认**）
- 特别确认：**total 的全局唯一确由服务层保证**；`UNIQUE + NULL` 行为符合规划；删除保护未因 Budget 扩展。
- 独立验证：`tests/self` **195 passed**（169 + 26 新增）。
- 下一步：5.2。

### Review: 2026-09 · Stage 5.2（预算进度）（日期精度：无法确认到日）

- 结论：**Pass**
- P0 / P1：无
- P3：1 条（明细**无法确认**）
- 特别核验：**`today` 确为确定性窗口上界**；**orphan（悬空预算）完全排除出 `categories`**。
- 下一步：5.4。

### Review: 2026-09 · Stage 5.4（LLM 预算建议）（日期精度：无法确认到日）

- 结论：**Pass**
- P0 / P1：无
- P3：1 条（明细**无法确认**）
- 边界：本轮**不评估建议文本质量**，不修改、不优化、不进入 5.3。
- 独立验证：`tests/self` **227 passed** 保持；建议通道只收发聚合摘要文本。
- 下一步：5.3。

### Review: 2026-09 · Stage 5 最终交付（5.3 `/budget` + `/api/budget/advice`）（日期精度：无法确认到日）

- 结论：**Pass → Stage 5 可整体收口**
- 独立验证：`tests/self` **227 passed**；Stage 1-5 冻结材料零改动。
- 下一步：进入 Stage 6（App 化）。

---

## Stage 6

### Review: 2026-09 · Stage 6 开工前独立审查（日期精度：无法确认到日）

- 基线：commit `516c3db`
- 任务书：`STAGE6-TASKBOOK.md`、`STAGE6-PLAN.md`、`STAGE6-REUSE-BOUNDARY.md`、`STAGE6-DECISIONS.md`
- 审查范围：产品规划、任务书、复用/迁移边界、决策清单与裁决记录
- 结论：**Conditional Pass**

#### P1

- P1：**Q1（AI 网关鉴权）未决**，阻塞 6.2 网关接入（不阻塞 6.0/6.1/6.3）。

#### P2

- 4 条（涵盖任务书口径、复用边界表述、范围排除、验收规矩等；明细**无法确认**）。

#### 已确认（收口处置）

- 任务书升 v1.2（D2 覆盖"尽量避免重写"历史建议、§4 跨端一致性补去重/导入解析/导入预览、新增 §4.1 门禁指标口径表）；`STAGE6-PLAN.md` 升 v0.3（基础导出/恢复 与 6.x 增强导出分离）；`STAGE6-DECISIONS.md` 限定 Q1 影响范围；`TASKBOOK.md` 仅加注记、未改 Stage 1-5 内容与冻结契约。

#### 需要领导决定

- Q1 网关鉴权 → **2026-09 领导裁决：方案 A（App 内置固定 Gateway Token）**，
  DeepSeek Key 只在服务器、保留限流、不引入账号/云账本/同步，接受首批可信用户阶段的有限滥用/费用风险。

#### 下一步

- 解除 Q1 对 6.2 的阻塞；6.0/6.1/6.3 不受影响。

### Review: 2026-09 · Stage 6.0 工程骨架（日期精度：无法确认到日）

- 结论：**Pass（未单独出具正式 Review；按开工前审查口径执行，事实记录见 `PROGRESS.md`）**
- 已确认：`:app:assembleDebug` BUILD SUCCESSFUL；`testDebugUnitTest` **5/5**；Web `tests/self` **227 passed** 无回归。
- 证据不足说明：本阶段**未见独立 Review 汇报归档** → 不声称已做正式独立复核。

### Review: 2026-09 · Stage 6.1 确定性账务核心 + 跨端一致性（日期精度：无法确认到日）

- 基线：commit `990d56b`
- 审查范围：金额/日期/类目树/分类规则/去重 与 Web 冻结基准的逐项一致性；金标生成与哈希基线
- 结论：**Conditional Pass**

#### P1

- P1-1：测试证据需在 **JDK 17** 环境**强制重跑**（`--rerun-tasks`，排除缓存/UP-TO-DATE）并归档。
- P1-2：报告中的 commit 标注与口径表述需按实际更正。

#### P2 / P3

- 明细**无法确认**（原始汇报未归档）。

#### 已确认（后续处置，闭环于项目内材料）

- **P1-1 已闭环**：`33f73e1` 归档 JDK 17.0.16 强制重跑结果 —— `BUILD SUCCESSFUL in 1m 2s`、
  `27 actionable tasks: 27 executed`、**26 tests / 0 failures / 0 errors**，
  证据 `STAGE6-6.1-TEST-EVIDENCE.md` + `evidence/stage6-6.1/`（gradle 输出 + 11 个 XML 逐项哈希）。
- **P1-2 已处置**：文档口径更正（"内置规则库 100 条"→ 实际冻结为 **116 条**；"91 类目"= 16 一级 + 75 二级）。
- **未对该两项另做正式 Re-review** —— 上述闭环以项目内材料为据；**未复跑 CI/本地全量以复算**（**证据不足**）。

#### 下一步

- 6.2（本地确定性部分可做；网关接入待 Q1，Q1 已裁决）。

### Review: 2026-09 · Stage 6.2 AI 记账入口（+ AI Gateway）（日期精度：无法确认到日）

- 基线：commit `5ce9007`
- 审查范围：网关鉴权与限流、只透传理解结果（丢弃 amount/date）、不读写账本；App 侧三态卡片、确认 ≤2 步、草稿
- 结论：**Pass**
- P0 / P1：无
- 已确认：缺失/错误 Token → **401**；有效 Token → **200** 且响应**无 amount/date**；live 用例 **2/0/0/0**；
  Android 默认全量 50/0/0/2；服务器 `tests/self` **247 passed**；Stage 1-5 冻结材料哈希零改动。
- P2 / P3：明细**无法确认**。
- 已知限制（非阻塞，已记录）：真机尚未执行；App 内置 Token 为首批可信用户 dev token。

### Review: 2026-09 · Stage 6.3 手动记账兜底 + 导入（日期精度：无法确认到日）

- 基线：commit `bc39ac4`
- 审查范围：手动记账全口径、零依赖导入解析、预览、单事务入库与整批回滚、跨端一致性
- 结论：**Pass**
- P0 / P1：无
- P2：**gated（真实账单）用例的期望哈希未随证据归档**（证据完整性缺口，不阻塞核心目标）。
- 已确认：真实账单**只比对计数与哈希、不提交任何真实数据**（微信 1735 条 / 支付宝 315 条，
  规范化哈希与 Web 完全一致）；失败整批回滚 0 写入；跨端解析/预览/入库逐项相等。
- 独立验证：Android 默认全量 **69/0/0/3**；真实账单 gated **7/0/0/0**；Web **247 passed**。

### Review: 2026-09 · Stage 6.4 月报 + 异常提醒（日期精度：无法确认到日）

- 基线：commit `83cb282`
- 结论：**Pass**
- P0 / P1：无
- 已确认：合成 25 笔数据集 + Web 机器金标（`today` 固定 2026-09-15）逐项相等；
  **餐饮恰好 2 倍不触发**（严格大于口径正确）；部分月 `as_of` 截到 today、未来月、非法月一致。
- 独立验证：Android 默认全量 **74/0/0/3**；Web **247 passed**。
- P2 / P3：明细**无法确认**。

### Review: 2026-09 · Stage 6.5 预算 + 建议（日期精度：无法确认到日）

- 结论：**Pass**
- P0 / P1：无
- P2：**并列次序**（同 scope 预算列表顺序与建议 Top5）**不在冻结口径内** ——
  Web `ORDER BY` 在 `created_at` 并列时返回顺序实测不稳定；处置 = 不改 Web，金标做确定性归一
  （列表按类目名升序；建议夹具使用率互不相同并由生成器 guard 拒绝并列），Android 侧自行补确定性次序。
  **并列排序问题属实现层确定性处理**，金标"避开并列"**不构成掩盖**（冻结口径本身未定义并列次序，
  已如实记录为口径缺口而非实现缺陷）。
- P3：摘要文本 0.3% 曾因 `BigDecimal(double)` 展开为 0.29999…%（已改用最短十进制表示，与 Web 逐字一致）。
- 独立验证：Android 默认全量 **95/0/0/3**；Web **260 passed**；金标连续重跑 3 次字节一致。

### Review: 2026-09 · Stage 6.6 自然语言查账（日期精度：无法确认到日）

- 结论：**Pass**
- P0 / P1：无
- P3：**非法月份（如"13 月"）**：Web 抛异常（冻结口径未定义），App 选择**澄清而非崩溃** ——
  Reviewer 确认这是实现层的安全边界处理，**未要求照抄 Web 的异常行为**；已登记为已知限制。
- 独立验证：45 用例逐项相等（含时间边界 B01–B14、类目边界 B15–B20、意图/错误边界 B21–B30）；
  冻结判卷口径下主样本 10/10、澄清正例 5/5；真实模型链路 main=10/10、clarify=2/2；
  Android 默认全量 **110/0/0/4**；Web **275 passed**。

### Review: 2026-09 · Stage 6.7 数据安全与隐私（日期精度：无法确认到日）

- 结论：**Pass**
- P0 / P1：无（含一处**由执行者审计发现并修复的 P1**：App 未声明 `INTERNET` 权限，真机上三处 AI 调用会全部失败）
- 已确认：本地数据不出设备（单网络出口、请求体只有 `{text,kind}`/`{text}`/`{summary_text}`、服务端日志零命中）；
  导出/恢复先整体校验、非法零写入、单事务合并、失败整批回滚；生物识别门禁覆盖 8 个账本页。
- P3：3 条（记录性；明细**无法确认**）；已知限制：生物识别仅覆盖指纹设备、未做 `FLAG_SECURE`
  与加密存储（不在 6.7 范围，登记为后续候选）。
- 独立验证：Android 默认全量 **136/0/0/4**；Web **275 passed**。

### Review: 2026-09-12 · Stage 6.8 门禁计数机制（`GateCounters`）

- 审查范围：门禁 B 的"仅设备本地计数"机制、分子/分母口径、模板一致性
- 结论：**Pass**（含 2 条 P2）
- P0 / P1：无
- P2-1：**`onPause` 计 `abandoned` 存在误计风险** —— 退后台/锁屏/旋转后返回仍可保存的卡片会被先记一次"放弃"。
- P2-2：**6.8 测试 XML 证据未归档**（与 6.2–6.7 规格不一致）。
- 已确认：门禁指标口径表与模板 §2.1 一致；计数只存 4 个整数于本机 SharedPreferences；不引入账号。

### Re-review: 2026-09-14 · Stage 6.8 两条 P2 修复核实

- 复核基线：commit `371b484`（"Stage 6.8 前置：修 Reviewer 两个 P2（不扩范围）"）
- 复核方式：本次整理时**直接核对当前工作树代码与归档文件**（不只采信提交说明）
- 结论：**Pass**

#### 已确认

- **P2-1 关闭**：当前 `AiEntryActivity` 已**不在 `onPause` 结算**；
  "放弃"仅在 ①被新解析替换、②`onDestroy` 且 `isFinishing`（返回键/离开 App）时结算
  （`android/app/src/main/java/com/bookkeeper/app/ui/AiEntryActivity.kt:121`、`:137`、`:218`）。
  普通生命周期切换不结算，返回后仍可保存并计入分子；`saved + abandoned ≤ shown` 有专门用例。
- **P2-2 关闭**：`evidence/stage6-6.8/test-results-default/` 已归档 **36 个测试类 XML / 168 tests / 0 failures / 0 errors / 4 skipped**（本次独立解析 XML 属性复算）。
- **门禁口径未被改动**：分子/分母与模板 §2.1 逐字未改（无额外事件日志或统计）。
- 遗留说明（已由执行者如实登记）：未结算且被系统回收的卡片不计入 `abandoned`，为该信息列的**下界**，不影响分母与比率。

### Review: 2026-09-13 · commit `01bdaa6` 双 AI 接入模式（模式 B：用户 Key 直连）

- 审查范围：是否完整保留模式 A（正式方案），仅在其上新增临时模式 B；边界与风险
- 结论：**通过（批准合入）**
- P0 / P1：无
- 已确认：模式 A 的服务端三端点、Android 三个客户端、Q1 固定 Token 与既有测试**零改动**；
  模式 B 的提示词**逐字对齐**服务端冻结 prompt，并同样注入冻结 seed 叶子清单做 vocabulary 对齐；
  切换仅由构建参数 `-PaiMode=user_key|gateway` 决定（非法值构建失败），**无用户可见模式开关**；
  两个包内均同时含两条链路实现（dex 检索命中）。
- P2（3 条）/ P3（3 条）：**明细无法确认**（原始汇报未归档）；已记录的风险面向：模式 B 的 Key 存于
  App 私有 SharedPreferences（非加密）、模式 B 的误分发风险、构建期模式对测试包的影响。
- 边界确认：**不删除、不回退**既有模式 A；本 commit 属方向修正，不构成范围扩张。

### Review: 2026-09-13 · commit `8197656` 品牌图标

- 审查范围：仅新增/接入最终选定的 Bookkeeper 品牌图标；是否越界
- 结论：**通过（批准合入）**
- P0 / P1：无
- 已确认：改动限于图标资源与接入点；未改 Stage 1-5 冻结材料与业务口径；未引入新依赖。
- P2（2 条）/ P3（4 条）：**明细无法确认**（原始汇报未归档）。
- 已知限制（记录）：AI 卡片仍用原线性图标（避免同屏两个品牌标识）；
  night 限定符色值断言 + JVM 渲染图替代真机视觉证据 → **建议在真实用户手机（Android 10+）复核**。

### iOS-0 Review: 2026-09-14 · iOS-0 验收（独立审查）

- 基线：commit `34fa2f5`（构建对象）+ `evidence/ios-0/ci-34fa2f5-core-step.log`
- 任务书：`IOS-TASKBOOK.md` v1.1 §四「iOS-0 · 工程骨架与基础设施」
- 审查范围：越界检查 / 冻结纪律 / `34fa2f5` 三文件修复是否"正确且最小" / 真实 macOS CI 证据 /
  冻结资产零改动可证性；只读
- 结论：**Conditional Pass**

#### P1

- P1-1：iOS-0 的**验收范围**（原含模拟器/真机启动 + 启动自检）与当前产出不匹配 —— 需领导裁决。
- P1-2：`IOS-DEPENDENCIES.md` **未入库**（依赖白名单是 D10 硬要求，未入库则不可复核）。
- P1-3：**提前实现的 iOS-1 内容未记录**（91 节点类目树、116 条规则副本、跨端校验代码等）。

#### P2

- P2-1：失败构建的 **commit 归属错误**（把 `eb160ae` 说成"4 条断言失败"，实际是编译失败）。
- P2-2：冻结资产的**扩展项哈希**未覆盖。
- P2-3：Swift 侧**负例/篡改测试**缺失。
- P2-4：CI 缺少 **exit code / 测试数自证**步骤。

#### P3

- P3-1：归档日志行数表述（36 行 vs `wc -l` 的 35）。

#### 已确认（本轮独立复算）

- 10 条 `[i/10] Testing` 逐条进入执行、全日志 failure/error 计数 = 0、步骤退出码语义 = `swift test` 退出码；
  `✔ Test run with 0 tests in 0 suites` 属 **swift-testing 空汇总**，不代表 XCTest 未执行
  （`grep "@Test\|import Testing" ios/` 零命中）→ 该结论成立。
- 冻结校验按"内容等价（原样/LF/CRLF）"判定**不会**让真实内容改动通过（1 字节篡改实测三种形态均不匹配）。
- CI 干净克隆下 `verify_frozen_assets.py` = 18 项通过 / 5 项 SKIP（恰为 `testdata/`×3 + `samples/`×2，按 §6.3 gitignored）/ 0 失败。
- iOS Swift seed 与 Web 冻结 `SEED_CATEGORIES` **逐项相等**（16 一级 / 75 二级 / 91 节点、名称、kind、isSystem、顺序）；
  类目 fixture 溯源哈希与冻结源一致；iOS 规则资产与 Android 冻结资产**字节相等**（116 条）。

#### 需要领导决定（当时）

- iOS-0 是否**收窄范围**（顺延模拟器/真机/自检到 iOS-1）；是否接受 P2-2/P2-3/P2-4 顺延。

#### 下一步（当时）

- 等待领导裁决与最小修复 → 修复后由 Reviewer 复核；**复核通过前不进入 iOS-1**。

### Re-review: 2026-09-14 · iOS-0 收口处置核实（范围有限）

- 复核基线：领导裁决（记录于 `IOS-TASKBOOK.md` §四 + `IOS-0-EVIDENCE.md` §〇 + `PROGRESS.md`）+ 收口提交 `827da10`
- **复核范围（明确限制）**：仅核实"文档/入库/归属更正"四类处置；**未复跑 macOS CI、未复跑 iOS 测试**
  （本机为 Windows，**无法复现** macOS 构建 → 该部分**证据不足**，以已归档 CI 日志为准）
- 结论：**Pass（就 iOS-0 收口处置而言；原 P1 已关闭，未发现新 P0/P1）**

#### 已确认

- **P1-1 关闭**：2026-09-14 领导裁决已**正式记录** —— iOS-0 正式范围 =
  「Swift 核心包可构建 + macOS CI + XCTest + 冻结资产/跨端校验 + 依赖白名单」；
  Xcode App 工程/SwiftUI、模拟器/真机启动、SQLite 打开与健康自检**明确顺延到 iOS-1，不算 iOS-0 验收缺口**
  （`IOS-0-EVIDENCE.md` §〇、`IOS-TASKBOOK.md` §四 ⚠ 裁决块、`PROGRESS.md`）。
- **P1-2 关闭**：`IOS-DEPENDENCIES.md` 已 **git 入库**（本次以 `git ls-files` 独立确认，而非采信汇报）。
- **P1-3 关闭**：提前实现的 iOS-1 内容已按"**有意提前**（非越界产品功能：无 UI、无 SQLite 数据层、无账务服务、无 AI）"记录。
- **P2-1 更正落实**：失败构建归属已更正为 第 1 次 `eb160ae` **编译失败** / 第 2 次 `bacfed3` **4 条断言失败** /
  第 3 次 `34fa2f5` 通过，并如实注明第 1、2 次**原始日志未归档**（可复算的只有第 3 次）。
- **P3-1 更正落实**：归档日志按换行计 **35**、实际 **36 行文本、末行无尾随换行**（本次复核以字节计数确认）。
- **未处理项（按领导指定顺延）**：P2-2（冻结扩展哈希）、P2-3（Swift 负例/篡改）、P2-4（CI EXIT/汇总自证）——
  仍为**未处理**，不因本次复核而视为已解决。

#### 需要领导决定

- **是否进入 iOS-1**：属领导决策（`PROGRESS.md` 记"复核通过前不进入 iOS-1"；本 Re-review 只给事实与结论，
  不代领导放行）。另：工作区内 `REVIEW-RULE.md`、`IOS-DEV-WITHOUT-MAC-RESEARCH.md` 未入库、
  `BLOCKED.md` 有未提交修改 —— 属执行者的入库动作，**非本次审查对象**，仅如实记录。

#### 最小修复

- 无（本轮核实未发现需新增修复项）。

---

## 规则文件与审查记录文件本身

### Review: 2026-09-14 · `REVIEW-RULE.md` 改名（`REVIEWER.md` → `REVIEW-RULE.md`）与 §13 强制落盘

- 基线：工作树当前状态（`REVIEW-RULE.md` 未入库，`git status` = `?? REVIEW-RULE.md`）
- 任务书：`REVIEW-RULE.md` §13、§14（本次以规则文件自身为审查对象）
- 审查范围：① 改名完整性；② §13 强制要求是否落盘、职责分离是否清晰；③ 执行者自报文件事实的可验证性；
  ④ 范围越界/误改/遗漏/破坏引用；⑤ 命名决策的处理边界。**只读，不修改任何项目文件**
- 结论：**Pass**（无 P0/P1；P2/P3 不阻塞）

#### 已确认

- **改名完整**：`REVIEWER.md` 在全项目**不存在**（0 文件、0 引用）；`REVIEW-RULE.md` 存在且内容完整；
  文档内引用已统一（正文 §13/§14 与附注均指向 `Reviewer.md`；模板块第 219 行指向 `REVIEW-RULE.md`）；
  **无任何项目文件引用旧名** `REVIEWER.md` 或 `review-rule.md`（全库扫描 0 命中）。
- **§13 强制要求已正确落盘**：第 205 行为逐字一致的单句 ——
  「**每次完成审查后，Reviewer 必须将本次审查结果写入 / 更新 `Reviewer.md`。**」；
  §13/§14 的**规则文件 vs 审查记录文件**职责分离表述清晰，未混淆二者。
- **范围无越界、无遗漏**：改名/§13 工作只影响 `REVIEW-RULE.md` 一个文件（按 mtime 独立核对：
  该文件 2026-09-14 15:02，其后无任何项目文件被修改）；未改代码、任务书、冻结资产、Gold、BLIND、Baseline。
- **文件事实（本次独立复算，未采信自报值）**：405 行、12495 字节；**全部 CRLF、无 LF-only 行、UTF-8 无 BOM**；
  代码围栏 **8 个 / 4 组闭合配对**（213/284、303/321、331/343、349/363）；字符 5570、其中 CJK 2900。
- **一个此前未被指出的实体证据（支持本次改名）**：本机文件系统**大小写不敏感**（实测 `REVIEW-RULE.md`
  与 `review-rule.md` 指向同一实体）。因此旧名 `REVIEWER.md` 与 §13 要求的记录文件 `Reviewer.md`
  在 Windows/默认 macOS 上**会互相冲突**；改为 `REVIEW-RULE.md` 后，**规则文件与记录文件不再有大小写碰撞**，
  §13 的 `Reviewer.md` 才可安全存在。**该改名同时消除了一个潜在的文件覆盖风险**。

#### P0

- 无

#### P1

- 无

#### P2

- **P2-1：`REVIEW-RULE.md` 未入库**（`git status` = `?? REVIEW-RULE.md`，历史上从未提交）。
  影响：干净克隆中既无旧名也无新名，项目级规则文件在版本历史中不存在，无法被他人复核、也无法审计其变更。
  另：`Reviewer.md`（本文件）当前同样未入库 —— 需执行者按入库流程处理。
  **不阻塞本次结论**（本轮审查只读，Reviewer 不替执行者提交）。

#### P3

- **P3-1：执行者自报"约 5200 字"偏松**。按独立复算：文件 12495 字节（十进制 12.5 KB ✓）；
  字符数 **5570**（LF 归一化后计数、含 ASCII；若计入 CR 则为 5975）、非空白字符 **4806**、CJK 汉字 **2900**。任一常见口径都不等于 5200，
  属**表述不精确**，不构成事实错误（12.5 KB / 405 行 / CRLF / UTF-8 无 BOM / 围栏配对 均可复核为真）。
- **P3-2：命名问题在当前状态下无技术障碍**。事实：规则文件 = `REVIEW-RULE.md`、记录文件 = `Reviewer.md`，
  二者不同名、不碰撞，§13 的模板亦已按此写好。故"应该叫 `REVIEWER.md` 还是 `Reviewer.md`"
  在当前文件状态下**不需要裁决**；若领导另有命名偏好，属领导决策范围，**Reviewer 不代决**。
- **P3-3：改名"过程"无法确认**。规则文件从未入库，Git 历史中无旧名亦无新名，
  因此"是改名（rename）而非新建副本"这一**过程事实无法从仓库证据确认**；可确认的只有**最终状态**
  （旧名不存在、新名存在、引用统一）。**过程记为无法确认**，最终状态记为已确认。

#### 需要领导决定

- 无强制项（P2-1 属执行者入库动作；P3-2 属可选追认，不阻塞）。

#### 独立验证

- 目录实体枚举（`os.listdir`，规避大小写不敏感造成的"同一文件被列两次"假象）：仅 `REVIEW-RULE.md`，无 `REVIEWER.md`。
- 全库引用扫描（排除 `.git`/`.venv`/构建物）：`REVIEWER.md` 0 命中、`review-rule.md` 0 命中、
  `REVIEW-RULE.md` 1 命中（其自身正文）、`Reviewer.md` 11 命中（均在 `REVIEW-RULE.md` 内）。
- 字节级复算：行尾（CRLF/LF 计数）、BOM、行数、字符/CJK 计数、围栏配对位置，均由脚本重新计算而非采信自报。
- 范围核对：以文件 mtime 扫描确认 2026-09-14 15:02 之后无其它项目文件被改动；`git status` 仅
  `M BLOCKED.md`、`?? IOS-DEV-WITHOUT-MAC-RESEARCH.md`、`?? REVIEW-RULE.md`（后两者与本轮改名工作的关系：
  `REVIEW-RULE.md` = 本轮产物；其余为先前 iOS-0 收口遗留，**非本轮改动**）。

#### 最小修复

- 建议（不代执行）：将 `REVIEW-RULE.md` 与 `Reviewer.md` 纳入版本控制；`REVIEW-RULE.md` 的"字数"表述如需精确，
  改为"12495 字节 / 405 行"（避免口径歧义）。**本轮不代改**。

#### 下一步

- 允许进入下一步（改名与 §13 落盘事实成立；无 P0/P1）。
- 本文件的建立即 §13 的首次执行：`Reviewer.md` 自本条起成为项目级审查记录。

---

## iOS-1

### Review: 2026-09-14 · iOS-1 / 1a 数据层骨架（schema / 迁移 / seed / 外键 / 健康自检 / 本地优先）

- 基线：HEAD = `1c14da1`（= `origin/master`）；切片 1 `4b6e879`、切片 2 `e29e05c`、编译修复 `e7dbc29`、seed 修复 `1c14da1`
- 任务书：`IOS-TASKBOOK.md` v1.1 §四「iOS-1 · 数据库与确定性核心」（本次只覆盖 **1a 数据层骨架**，不含 1b 确定性核心）
- 审查范围：`LedgerSchema.swift` / `LedgerStore.swift` / `LedgerSchemaTests.swift` / `ios/tools/verify_schema_parity.py` /
  `codemagic.yaml`、Android 对端 `LedgerSchema.kt` / `LedgerDatabaseHelper.kt` / `DatabaseHealth.kt`、
  冻结资产与工作区状态。**只读，未修改任何项目文件**（本文件除外）。
- 结论：**Conditional Pass**

#### 已确认（均为独立复算，未采信执行者自述）

- **schema 对齐**：与 Android **逐表逐列文本一致** —— 6 表 / 3 索引 / 34 个列定义项 / `version = 4` /
  迁移步 `(1,2)(2,3)(3,4)`；除 parity 脚本外，另用正则直接提取两侧 DDL 对照，结论相同；
  两侧**均无 DEFAULT 子句**（空集，无偏差）。
- **约束未被削弱**：PK / NOT NULL / REFERENCES / `UNIQUE(scope_type, category_id)` / `ON DELETE SET NULL`
  逐项与 Android 相同。我自建 6 个篡改用例（版本、索引名、迁移步、NOT NULL、UNIQUE、ON DELETE SET NULL），
  `verify_schema_parity.py` **全部报不一致** → 该门禁对"改约束"确实敏感，不只是走形式。
- **真实迁移**：iOS 源码中**不存在 DROP / 删库 / 重建**路径；`prepareSchema` 对已有库只按 `migrationSteps`
  逐版本执行 `CREATE ... IF NOT EXISTS` 并逐级写版本。以同一份 DDL + 同一分组在 SQLite 独立复算：
  v1 / v2 / v3 → v4 **均得到 6 表 + 91 类目 + 版本 4**。
- **非法区间与降级**：v0 → `unsupportedMigration`、v5 → `downgradeRefused`，且**不改动原库版本**（测试 6/7 已断言）。
- **seed 幂等**：用**实现中的两条 SQL** + 冻结 16/75 类目树复算 —— 首次 91、其后每次插入 0、
  按 `(name, parent_id, kind)` 分组 = 91；旧缺陷机制亦复现（kind 被绑成 NULL 时查重命中 0 行，即"每次 +91"）。
  `1c14da1` **只改 `LedgerStore.swift`**（+21/-8），**未改测试预期** → 不存在"改测试掩盖重复插入"。
- **外键**：连接级 `PRAGMA foreign_keys=ON`，健康自检断言其为 1；测试含"FK OFF 对照连接同一 SQL 成功"的对照，
  证明约束来自 SQLite + PRAGMA 而非本代码。
- **健康自检未被放宽**：要求 6 表齐全 + FK=1 + 版本 4 + 类目数=91，不满足即抛错；相比 Android `DatabaseHealth`
  （仅版本 / FK / meta 行数）**更严**，无放宽。
- **范围**：`63f4b86..HEAD` 仅 6 个文件（`ios/**`、`codemagic.yaml`、`PROGRESS.md`）；未改冻结材料 / Android / Web / 任务书；
  `Package.swift` 无任何第三方依赖；无 SwiftUI / 模拟器 / 其他持久化 / 账号 / 同步 / 语音 / AI 内容。
- **冻结资产**：`verify_frozen_assets.py` **23 项通过 / 0 失败**；`generate_ios_contract.py --check` OK（16/75/91 与冻结源一致）。
- **CI（GitHub check-run，按 commit SHA 独立取得，非采信汇报）**：
  `1c14da1` → workflow「Bookkeeper iOS · Core build + tests (no signing)」**success**
  （2026-09-14T11:10:03Z → 11:11:30Z，Codemagic build `6aa7d60b…`）；
  对照：`e29e05c` → **failure**、`e7dbc29` → **failure**、`4b6e879` → **无 check-run**。
  即门禁**确对失败敏感**（两次失败对应两个已记录缺陷），且**最新成功结果对应最终代码 `1c14da1`**。
- **测试有效性**：XCTest 方法实测 6（CategoryTree）+ 4（FrozenAsset）+ 11（LedgerSchema）= **21**，与汇报 21/21 一致；
  11 条新用例逐条读过，均有实际断言，未发现空测试或只验 happy path 的用例；
  幂等用例覆盖"初次 seed / 第二次 / 第三次 / reopen 后再 seed + 分组去重"四种情形。
- **工作区污染**：`M BLOCKED.md`、`?? IOS-DEV-WITHOUT-MAC-RESEARCH.md` 属先前遗留，
  **未被 4 个 1a commit 纳入**（`git show --stat` 逐条核对）。

#### P0

- 无

#### P1

- 无

#### P2

- **P2-1 本地优先未接线（iOS-1 v1.1 的"必须"要求未在行为层闭合）**：
  `markFilesExcludedFromSystemBackup()` 与 `applyFileProtectionIfSupported()` 目前**只是公开 API**，
  `LedgerStore` 的打开流程与其它生产代码中**没有任何调用点**（唯一调用者是测试）。
  因此**由本数据层打开的库并不会被标记为排除系统/iCloud 备份**。
  另：`applyFileProtectionIfSupported()` 的 iOS 分支在 macOS CI 上不会执行，测试在 macOS 只断言 `false`
  → **"iOS 上文件保护等级 ≥ 首次解锁后可访问"目前只有代码阅读证据，无任何运行证据**。
- **P2-2 迁移"非破坏性"缺少回归防线**：v1/v2/v3 三条迁移用例的历史库中**没有任何既有数据行**，
  因此一个"删库重建"的实现同样能通过这三条用例；"不 drop / 不重建"目前**只由代码阅读与源文件无 DROP 证明**。

#### P3

- **P3-1** CI 日志未归档（无 `evidence/ios-1/`，与 iOS-0 的 `evidence/ios-0/ci-*.log` 做法不一致）。
  本次结论已由 GitHub check-run 独立验证，故仅为可复核性/存档缺口。
- **P3-2** `LedgerMigrationStep.seedsCategories` **从未被读取**（seed 由 `init` 在迁移后统一执行）→ 死元数据，易误读。
- **P3-3** `LedgerSchema.supportsMigration(from:to:)` **无任何调用点**，且语义是"仅单步区间为真"（1→4 返回 false），
  与存储层实际支持的多步链不一致 → 公开 API 有误导风险。
- **P3-4** 与已修缺陷**同类**的残余静默失败：`findCategoryId` 把 `sqlite3_step` 的非 `SQLITE_ROW`（含 BUSY/IOERR 等错误码）
  一律当作"未找到"，理论上会退化为重复插入（单连接 + FULLMUTEX 下概率低）。
- **P3-5** `insertCategory` 中索引 4/5/6 的 `sqlite3_bind_int64/bind_text/bind_int` 仍未检查返回值
  （对应列均为 NOT NULL，静默 NULL 会被插入时约束拦下，风险低）。
- **P3-6** 迁移未包在单个事务内（Android 的 `SQLiteOpenHelper` 会包）；因 DDL 全部 `IF NOT EXISTS`，中断后可重入补齐。
- **P3-7** 健康自检用 `== 91` 严格相等、且不校验 3 个索引是否存在；当前口径下正确，
  若未来允许用户自建类目会成为启动阻断，建议登记为已知约束。
- **P3-8** 备份排除用例只断言 `>= 1`，未断言"主库文件在列"与"读回为 true"的语义。

#### 需要领导决定

- **本地优先接线（P2-1）二选一，均属最小改动**：
  - **方案 A**：在 `LedgerStore` 打开成功后调用 `markFilesExcludedFromSystemBackup()`（iOS 上再调
    `applyFileProtectionIfSupported()`），使该保证在数据层内闭合；
  - **方案 B**：**明确顺延**到 App 层接线，并登记到 Taskbook / `BLOCKED.md` 供后续复核。
- iOS-0 的 P2-2（冻结扩展哈希）/ P2-3（Swift 负例）/ P2-4（CI EXIT 自证）**仍保持开放**：
  1a 新增的负例覆盖的是数据层，**不等于**冻结资产篡改用例，本次未主张其变化。
- **是否进入 1b 属领导决策**，本文件不代决。

#### 独立验证

- `verify_schema_parity.py --self-test` → parity OK（表 6 / 索引 3 / 列定义 34 / 版本 4）+ 失败敏感性 OK；
  我另加的 6 个篡改用例全部被报错。
- 不经脚本的逐表逐列直接对照（正则提取两侧 DDL 后比对）→ 6 表列定义逐项相同。
- SQLite 等价复算（同一 DDL + 实现中的 SQL 语句 + 冻结 16/75 树）：seed 幂等、旧缺陷机制、v1/v2/v3→v4 迁移、
  非法区间与降级。
- `verify_frozen_assets.py` 23/0/0；`generate_ios_contract.py --check` OK。
- GitHub check-run（按 SHA）：`1c14da1` success / `e29e05c` failure / `e7dbc29` failure / `4b6e879` 无。
- 测试方法计数 6+4+11=21；`git diff 63f4b86..HEAD --stat` 范围核对；`git status` 工作区核对。
- **无法独立验证的项（如实标注）**：本机（Windows）**无 Swift 工具链** → 未编译、未运行 XCTest；
  Codemagic 构建日志正文需鉴权、未读取 → "21 条 `[i/21]`" 的**日志明细以汇报为准**（结论层面已由 check-run 佐证）。

#### 最小修复

- P2-1 → 方案 A 为**一行调用**；方案 B 为**登记**（二选一，需领导裁决）。
- P2-2 → 在 v2/v3 历史库中预置 1 行既有数据并断言迁移后仍存在（**测试侧一条断言，不重构、不改实现**）。
- P3-1 → 归档本次 Core 步骤 CI 日志到 `evidence/ios-1/`。
- **不建议**任何重构、扩大范围或进入 1b。

#### 下一步

- 条件（P2-1 的 A/B）明确后即可关闭 1a；P2-2 与 P3 属补强，**不阻塞数据层继续**。
- **是否进入 1b 由项目负责人决定**（`Reviewer` 不代决）。

### Re-review: 2026-09-14 · iOS-1 / 1a P2-1 接线关闭复核（仅此一项）

- 复核基线：`f10cc8c`（= `origin/master`，committer date 2026-09-14T12:09:21Z）；对照上一版 `1c14da1`
- 复核范围：**仅 P2-1（本地优先接线）**；不重审 iOS-1，不处理其它 P2/P3，不进入 1b，未修改任何业务/测试代码
- 结论：**Pass —— P2-1 CLOSED**

#### 已确认（独立核验）

- **生产打开路径已接线**：`LedgerStore.swift:66` 在 `init` 的**成功路径**（外键 ON → 迁移 → seed → 健康自检通过之后）
  调用新增私有方法 `applyLocalFirstProtectionsOnOpen()`；该方法（`:259`）**只调用既有的**
  `markFilesExcludedFromSystemBackup()` 与 `applyFileProtectionIfSupported()`，未重复实现、未改其语义
  （两者均 `@discardableResult` 且不抛错 → **未新增失败路径**）。
- **确非"只有测试调用"**：接线点在生产 `init`；`markFilesExcludedFromSystemBackup` 的仓库内调用点只有
  `LedgerStore.swift:260`（生产）与测试 `LedgerSchemaTests.swift:198`（该测试使用自己的独立临时库路径，
  **不可能**影响新用例）。
- **无假接线**：生产源码中**无** `ProcessInfo` / `XCTest` / `getenv` 之类测试检测分支；唯一 `#if` 是既有的
  `#if os(iOS)`（`FileProtectionType` 为 iOS-only API），且**调用点本身无条件**，不是绕过。
- **新用例确有失败敏感性**：`testOpeningStoreWiresLocalFirstProtections` **只打开 store**、不手工调用任何保护 API，
  随后读取该库文件的 `isExcludedFromBackupKey` 并要求为 `true`；新文件的该属性默认为 false，
  且每个用例使用独立临时目录 → **若删去 `:66` 的接线，此断言必然失败**（非恒真测试）。
- **CI 已按 commit SHA 独立取得（未采信汇报）**：`f10cc8c` → workflow
  「Bookkeeper iOS · Core build + tests (no signing)」**success**（2026-09-14T12:23:10Z → 12:24:58Z，
  Codemagic build `6aa7e72e…`）；`origin/master` = `f10cc8c` → **CI 结果对应最终代码**。
- **测试计数**：`LedgerSchemaTests` 12 条、整包 **22** 条（原 21 + 本次 1），与汇报一致。
- **范围**：该 commit 仅 2 个文件 21 行（`LedgerStore.swift` +10、`LedgerSchemaTests.swift` +11）；
  未改 schema / migration / seed / health check / `codemagic.yaml` / Gold / BLIND / Baseline / Taskbook；未进入 1b。

#### P0

- 无

#### P1

- 无

#### 残余限制（不构成本轮阻断，**本轮不要求动作**）

- macOS CI 只能证明**备份排除**这一半被接线（`isExcludedFromBackup` 在 macOS 可用）；
  `applyFileProtectionIfSupported()` 在 macOS 按既有语义返回 false → **"iOS 上文件保护等级"仍无运行证据**，
  需随 iOS 模拟器/真机通道补齐（属既有顺延；本轮明确不扩展 Simulator/Device）。
- 接线时机在库文件创建之后（既有 API 语义所限）；`-wal`/`-shm` 生命周期补强仍为 deferred 项。
- 观察（记录性、不影响结论）：本 commit **未同步更新 `PROGRESS.md`**（前几轮切片均有对应条目）。
  属执行者记录惯例差异，**非 P2-1 的条件项**。

#### 此前 P2/P3 状态

- **继续保持 deferred**（本轮未处理、未主张其已变化）：迁移历史数据行回归测试、CI 日志归档、
  `seedsCategories` 未使用字段、`supportsMigration` 语义、`findCategoryId` 非 ROW 处理、
  `insertCategory` 部分 bind 检查、迁移事务、健康自检索引校验、备份用例 `>= 1` 断言、WAL/SHM 生命周期补强；
  以及 iOS-0 的 P2-2 / P2-3 / P2-4。

#### 需要领导决定

- **无**（P2-1 的唯一条件已闭合）。**是否进入 1b 仍由项目负责人决定。**

#### 独立验证

- `git show f10cc8c` 全量 diff + `--stat`（2 文件 21 行）。
- 当前源码逐行核对接线位置与调用点（`:66` 与 `:259–261`）、`grep` 全部调用点、生产源码无测试检测分支。
- 新用例逐行阅读（仅打开 store + 读资源值，未调用保护 API）。
- GitHub check-run（按 SHA）：`f10cc8c` = success；`origin/master` = `f10cc8c`。
- **未能独立验证（如实标注）**：本机（Windows）无 Swift 工具链 → 我**未编译、未运行 XCTest**；
  Codemagic 日志正文未读取 → "22/22 实际执行"的**日志明细以汇报为准**（结论层面已由 check-run 佐证）。

#### 最小修复

- 无（P2-1 已闭合）。

#### 下一步

- **P2-1 CLOSED**：生产 `LedgerStore` open path 已接线、新增行为测试覆盖该接线、CI 22/22 XCTest 通过、
  未发现 P0/P1；**其它此前列出的 P2/P3 继续保持 deferred**。
- iOS-1 / 1a 的关闭条件已满足；**是否进入 1b 由项目负责人决定。**

### Review: 2026-09-15 · iOS-1 / 1b 第一批（Normalizer / AmountParser / NaturalLanguageAmountParser + 61 条跨端金标）

- 基线：`6cbbe09`（= `origin/master`）；本批 = `bf59add`（切片 1）+ `6cbbe09`（比较器修复）
- 任务书：`IOS-TASKBOOK.md` v1.1 §四「iOS-1 · 数据库与确定性核心」（1b 确定性核心的第一批）
- 审查范围：`Normalizer.swift` / `AmountParser.swift` / `NaturalLanguageAmountParser.swift`、
  `CrossEndAmountTests.swift` / `CrossEndClassifyTests.swift` / `GoldenFixtures.swift`、冻结金标消费链路、
  CI 与冻结材料状态。**只读，未修改任何项目文件**（本文件除外）。
- 结论：**Pass**

#### 已确认（均为独立复算，未采信 PROGRESS 或执行者结论）

- **金标溯源（基准自洽）**：用**冻结 Web 实现**（`app/services/amount.py` / `classify.py` / `llm.py`）直接运行
  61 条金标用例 → **不一致 0 条**；且 `golden.json._meta.web_source_sha256` 记录的 7 个源文件哈希与仓库当前文件
  **逐条一致**，`amount.py` / `classify.py` / `llm.py` 的哈希亦固化于 `STAGE6-CROSSEND-VALIDATION-BOUNDARY.md`，
  `golden.json` 自身哈希（`EEBB8E32…C0418F`）也在该文档中 → **金标确由 Web 基准机器生成且无漂移**。
- **三个实现与基准逐条对应**：我按源码逐条推演 27（表单）+ 29（自然语言）+ 5（归一化）= 61 条，全部命中，
  含易错边界：`"30.555元"`→nil（token 截为 `30` 后 tail 以 `.` 开头 → 无单位 → 裸整数跳过）、
  `"10，55"`→105500（全角逗号先折半角再去千分位）、`"30块５"`→3000（全角数字不算"紧邻口语"）、
  `"0元"`→**0**（NL 允许 0，表单拒绝 0，两者口径不同且各自与基准一致）、`"1,234.56元"`→23456。
- **61 条逐条比较、无放宽**：分组用例数被硬断言（27 / 29 / 5，数目变化即失败）；缺分组 / 分组非数组 /
  缺字段 / 类型不符一律**抛错**（不做"读不到就当通过"）；三文件内**无** `XCTSkip`、无 `#if` 条件跳过、无 `try?` 吞错；
  `assertAllMatched` 同时断言 `compared > 0` 与 `mismatches == 0`；无采样、无提前 return。
- **比较器修复的性质（本轮重点）**：旧比较器把基准的 `"1000 分"` 与实际的 `"接受 → 1000 分"` 相比 →
  **对正确实现也 100% 报错，判别力为 0**（实测：以 Web 实现为"正确实现"，旧口径下一致 **0/27**）。
  新比较器两侧同口径（`接受(分)` / `拒绝`）后实测：正确实现 **0/27 不一致**；
  而"分值 +1"错误实现 **12/27**、"永远接受 100" **26/27**、"永远拒绝" **12/27** 均被抓出；
  自然语言组同理（"永远返回 None" 与"分值 +1"各被抓出 **20/29**）。
  → **修复只消除误报，未掩盖真实差异**（`bf59add` 的 CI 失败确系测试口径不对称所致，非实现缺陷）。
- **未以"改测试"迁就实现**：`6cbbe09` 只改测试侧 2 个文件（比较器 + `GoldenFixtures.expect` 增 `detail` 参数），
  **未改** `AmountParser` / `NaturalLanguageAmountParser` / `Normalizer`，**未改** `golden.json`。
- **未修改冻结材料 / 基线 / 任务书**：本批（`f10cc8c..6cbbe09`）仅 6 个 `ios/BookkeeperCore/**` 文件；
  `verify_frozen_assets.py` **23 通过 / 0 失败**、`generate_ios_contract.py --check` **OK**、
  `verify_schema_parity.py` **OK**；`app/services/**`、Android assets、`crossend/golden.json`、`tests/self/**`、
  边界文档的最近改动均**不在本批**（`git log` 核对）。
- **CI（GitHub check-run，按 commit SHA 独立取得）**：`bf59add` → **failure**；
  `6cbbe09` → **success**（2026-09-15T00:59:05Z → 01:00:00Z，Codemagic build `6aa898591…`）；
  `origin/master` = `6cbbe09` → **CI 结果对应最终代码**。
- **测试数量**：XCTest 方法实测 6 + 2 + 1 + 4 + 12 = **25**，与"25/25"一致（本批新增 3 条：
  `testFormAmountMatchesWeb` / `testNaturalLanguageAmountMatchesWeb` / `testNormalizeMatchesWeb`）。

#### P0

- 无

#### P1

- 无

#### P2

- 无

#### P3（记录性；均为"基准与 App 的既有差异"或口径边界，**不建议本批处理**）

- **P3-1 表单解析存在金标未覆盖的基准差异（方向均为"App 更保守"）**：
  以冻结 Web 实现实测 —— `'١٢'`（阿拉伯-印度数字）→ Web **接受 1200**、`'9'×25` → Web 接受一个**超 Int64 的超大整数**；
  iOS 表单解析用 ASCII `[0-9]` 且溢出即拒绝（源码注释已写明"与 Android 对齐"），Android 的
  `Regex("^\\d+…$")` + `toLongOrNull()` 同样拒绝 → **这是既有的 Web↔Android 口径差，被本批继承而非引入**。
  补充：`"10\n"`、`"12\n"` 一类探针**不构成差异**（两侧都先 `strip`/`trim`，Web 实测均为接受，与 iOS 一致）。
  另：自然语言解析用的 `\p{Nd}` 与 Python `\d` 语义一致（Android 同），**该侧无此差异**。
- **P3-2 `amount_form` 不比较"错误原因"**：金标只含 `error: bool` + `cents`，不比较
  `malformed` / `outOfRange` / `notPositive` 等分类 → 原因级别的跨端一致性**无证据**（属金标口径边界，非本批缺陷）。
- **P3-3 历史如实记录**：本批首个 commit `bf59add` 的 CI 为 **failure**（比较器口径不对称 → `27 != 0`），
  本批的"通过"由后续 `6cbbe09` 达成；`bf59add` 的实现代码本身未因该失败而修改。

#### 需要领导决定

- **P3-1** 是否要把"Web `\d`（Unicode 数字）/ 超大整数 vs App 的 ASCII+Int64"这一既有差异**记录到边界文档**
  或纳入后续批次评估 —— 属口径与文档决策，**不阻塞本批**。其余无。

#### 独立验证

- 用冻结 Web 实现运行全部 61 条金标（0 不一致）+ 校验 `_meta` 源哈希与仓库文件一致。
- 逐条推演 61 条在 iOS 实现下的结果（阅读源码，非执行）。
- 比较器判别力实验：旧口径对正确实现 0/27；新口径对正确实现 0/27 不一致，对 3 类错误实现分别 12/26/12。
- 金标未覆盖输入的边界探针（Web 侧实测）：`'١٢'` / `'٣٠'` / `'9'×25` / `'1,2,3'` / `'1.005'` / `'10\x0b'` 等。
- 冻结与结构校验三道脚本（frozen / contract / schema parity）全部通过。
- GitHub check-run（按 SHA）：`bf59add` failure、`6cbbe09` success；`origin/master` = `6cbbe09`。
- 测试方法计数 25；`git diff f10cc8c..6cbbe09 --stat` 范围核对；测试文件无跳过/弱化手段。
- **未能独立验证（如实标注）**：本机（Windows）**无 Swift 工具链** → 未编译、未运行 XCTest；
  Codemagic 日志正文未读取 → "25/25 实际执行"的**日志明细以汇报为准**（结论层面由 check-run 佐证）。

#### 最小修复

- 无（本批未发现需要修复的问题）。

#### 下一步

- **1b 第一批 PASS，建议接受**；未发现阻塞问题，**可进入 1b 下一批**（是否进入由项目负责人决定）。

### Review: 2026-09-15 · iOS-1 / 1b 第二批（DateParser + 37 条 date 金标）

- 基线：`300e76c`（= `origin/master`）
- 任务书：`IOS-TASKBOOK.md` v1.1 §四「iOS-1 · 数据库与确定性核心」（1b 确定性核心第二批）
- 审查范围：`DateParser.swift`、`CrossEndDateTests.swift`、`GoldenFixtures.swift`（本批改动）、
  `Models.swift` 的 `LocalDate` 语义、冻结金标 `date` 分组、CI 与冻结材料状态。**只读，未修改任何项目文件**（本文件除外）。
- 结论：**Pass**

#### 已确认（均为独立复算，未采信执行者汇报）

- **金标溯源**：用**冻结 Web 实现**（`llm.py:parse_date_from_text`，`today` 取金标 `_meta.today = 2026-09-07`）
  复跑 37 条 → **不一致 0/37**；`golden.json` 哈希仍为 `EEBB8E32B30123E0…`（与边界文档一致，**未被改动**），
  `_meta` 记录的 7 个 Web 源文件哈希与仓库当前文件**逐条一致**。
- **iOS 与 Web 语义逐项对齐（读码 + Web 侧实证探针）**：
  ① 周几/星期/礼拜 → **最先判定**并直接 `(nil, true)`；
  ② 绝对日期正则 `(\p{Nd}{4})-(\p{Nd}{1,2})-(\p{Nd}{1,2})` 与中文/斜线 `(\p{Nd}{1,2})[月/](\p{Nd}{1,2})[日号]?` 与 Web 的
  `\d` 版本**逐字对应**（Python `\d` = Unicode Nd，故用 `\p{Nd}` 是正确的忠实翻译）；
  ③ 相对词 8 项与偏移量、`text.contains` 子串语义与 Web 的 `word in text` 一致；
  ④ 集合去重后 `0 → (nil,false)` / `1 → (d,false)` / `>1 → (nil,true)` 与基准分支一一对应。
- **额外边界探针（金标未覆盖）也一致**：`'2026-1-1'`→2026-01-01、`'2026-09-5'`→2026-09-05、`'0月1日'`/`'00月01日'`→nil、
  `'2月29日'`（2026 非闰年）→nil、`'2024-02-29'`→有效、`'0001-01-01'`→有效、`'9999-12-31'`→有效、
  `'今天昨天明天'`→`(nil,true)`、`'2026-09-07 今天'`→去重后 2026-09-07、`'2026/09/05'`→`(nil,false)`
  （ABS 需 `-`，CN 在 `26/09` 处取到非法月份后跳过，两端口径相同）。
  `LocalDate.daysInMonth` 的闰年规则（÷4、÷100 例外、÷400 修正）与 Python/Java 日历一致（读码确认）。
- **37 条严格比较、无跳过/放宽**：用例数硬断言 37；`date` 与 `ambiguous` **两个字段同时比较**
  （口径字符串 `date=… ambiguous=…` 两侧同构）；`date` 字符串非法时**抛 `wrongType`**（不静默按 nil 处理）；
  `_meta.today` 经 `XCTUnwrap` 取得（**不硬编码 today**，避免与基准漂移）；文件内**无** `XCTSkip` / `#if` 跳过 / `try?` 吞错；
  解析器**不读系统时钟**（`today` 全部来自参数）→ 测试确定性、无跨日 flaky。
- **`GoldenFixtures.swift` 本次修改合理且未削弱第一批**：该文件本批 **+10 / −0**（纯新增 `stringOrNull`）；
  `expect` / `assertAllMatched` / `compared` / `mismatches` **均未被改动**（diff 逐行核对），
  第一批的比较器强度与 `compared > 0`、`mismatches == 0` 断言原样保留。
- **未修改冻结资产 / 基线 / 任务书**：本批（`6cbbe09..300e76c`）仅 3 个 `ios/BookkeeperCore/**` 文件；
  `verify_frozen_assets.py` **23 通过 / 0 失败**、`generate_ios_contract.py --check` **OK**、`verify_schema_parity.py` **OK**；
  `app/services/**`、Android assets、`crossend/golden.json`、`tests/self/**`、边界文档、`IOS-TASKBOOK.md`、
  `TASKBOOK.md` 的最近改动均**不在本批**（`git log` 核对）。
- **CI（GitHub check-run，按 commit SHA 独立取得）**：`300e76c` → workflow
  「Bookkeeper iOS · Core build + tests (no signing)」**success**（2026-09-15T02:08:54Z → 02:10:10Z，
  Codemagic build `6aa8a8b61…`）；`origin/master` = `300e76c` → **CI 结果对应最终代码**。
- **测试数量**：XCTest 方法实测 6+2+1+1+4+12 = **26**，与"26/26"一致（本批新增 `testDateParsingMatchesWeb` 1 条）。

#### P0

- 无

#### P1

- 无

#### P2

- 无

#### P3（记录性；**不建议本批处理**）

- **P3-1 Android 与基准/ iOS 的既有分歧（本轮新发现，未被 37 条金标覆盖）**：输入 `"0000-01-01"` 时
  **Web → `(nil, false)`**（Python `date(0,1,1)` 抛 `ValueError` 被跳过）；**iOS → 同为 `(nil,false)`**
  （`makeDate` 有 `1...9999` 年份约束，与基准一致）；而 Android 的 `DateParser.kt` 用 `LocalDate.of`、
  **未做年份下限约束**，`java.time` 下 `LocalDate.of(0,1,1)` **合法**（已用本机 **JDK 17 `jshell` 实测**
  输出 `0000-01-01`）→ Android 会返回 `0000-01-01`。方向是"App 接受了基准会跳过的日期"（非保守方向），
  值得登记；但属 **Android 侧既有实现（Stage 6.1）**，本批 iOS 与基准一致，**不构成本批问题**。
- **P3-2** `LocalDate.init(iso:)` 只校验 `月 1…12`、`日 1…31`，**不校验"日是否在该月内"**
  （`"2026-02-30"` 可构造出非法 `LocalDate`）。该实现属 `Models.swift` 既有代码（本批未改）；
  在当前日期测试中**不可能造成假通过**（金标日期均由 Web 的真实 `date` 生成；若出现非法字符串，iOS 实际解析必为 nil，
  断言只会失败不会通过），仅可能造成假失败 → 记录性观察。
- **P3-3** 基准把**含"本周/下周"限定**的表达同样判为歧义（金标 `[20] '下周三' → ambiguous=true`），
  与其源码注释"无本周/下周限定即无法唯一确定"的措辞不完全一致。iOS 忠实对齐基准口径 ✓，**属基准口径本身**，非本批缺陷。

#### 需要领导决定

- **P3-1** 是否将"Android 接受 `0000-01-01`（基准与 iOS 均跳过）"登记到边界文档或纳入后续 Android 侧评估 ——
  属跨端口径与文档决策，**不阻塞本批**。其余无。

#### 独立验证

- 用冻结 Web 实现复跑 37 条 date 金标（0/37 不一致）+ 校验 `golden.json` 哈希与 `_meta` 源哈希。
- 逐条推演 37 条在 iOS 实现下的结果（阅读 `DateParser.swift` + `LocalDate`，非执行）。
- 金标未覆盖输入的 Web 侧实证探针 19 例（含闰年、非法日期、全角/Unicode 数字、周几、去重、斜线格式）。
- JDK 17 `jshell` 实测 `LocalDate.of(0,1,1)` / `of(2026,2,30)` / `of(2026,13,1)` 语义（用于 Android 对照）。
- 三道校验脚本（frozen / contract / schema parity）全部通过；`git diff --numstat` 核对 `GoldenFixtures.swift` 为 +10/−0。
- GitHub check-run（按 SHA）：`300e76c` = success；`origin/master` = `300e76c`。
- 测试方法计数 26；`git diff 6cbbe09..300e76c --name-only` 范围核对。
- **未能独立验证（如实标注）**：本机（Windows）**无 Swift 工具链** → 未编译、未运行 XCTest；
  Codemagic 日志正文未读取 → "26/26 实际执行"的**日志明细以汇报为准**（结论层面由 check-run 佐证）。

#### 最小修复

- 无（本批未发现需要修复的问题）。

#### 下一步

- **1b 第二批 PASS，建议接受**；未发现阻塞问题，**可进入 1b 下一批**（是否进入由项目负责人决定）。

### Review: 2026-09-15 · iOS-1 / 1b 第三批（BuiltinRule 只读加载 + Classify 规则引擎 + 92 条 classify 金标）

- 基线：`2e15c85`（= `origin/master`）
- 任务书：`IOS-TASKBOOK.md` v1.1 §四「iOS-1 · 数据库与确定性核心」（1b 确定性核心第三批）
- 审查范围：`BuiltinRule.swift`、`Classify.swift`、`CrossEndClassifyTests.swift`、`GoldenFixtures.swift`（本批改动）、
  冻结规则资产、冻结金标 `classify` 分组、CI 与冻结材料状态。**只读，未修改任何项目文件**（本文件除外）。
- 结论：**Pass**

#### 已确认（均为独立复算，未采信执行者汇报）

- **金标溯源（现场重算）**：用生成器 `tests/self/stage6_crossend_export.py` 的 `fresh_session()` +
  `classify_cases()` 在 **in-memory SQLite** 上**现场重算 Web 基准的 92 条期望**（`classify._classify`），
  与冻结金标逐条比对 → **92/92 完全一致**（本次重算**未写任何文件**，脚本有 `__main__` 守卫、只导入不执行 main）；
  `golden.json` 哈希仍为 `EEBB8E32B30123E0…`（**未被改动**）。
- **Classify 与 Web / Android 语义逐项一致（读码对照三端）**：
  ① 收入 → `(nil, unclassified, is_unclassified=false)`（三端同）；
  ② 归一化后为空 → `unclassified(is_unclassified=true)`；
  ③ 优先级 `user_rule > builtin_rule`，均未命中 → `unclassified(true)`；
  ④ builtin：逐规则解析叶子路径（解析不到即跳过）→ 逐关键词 `normalize(kw)` 后子串包含 →
  取**最长关键词**，等长时若类目不唯一 → `nil`（不随机），唯一 → 返回**首个最长命中**（顺序 = 规则库原始顺序 × 关键词顺序，三端同）；
  ⑤ `hit_rule` 记录的是**归一化后**的关键词（与 Web `_match_builtin` 的 `nk` 一致）；
  ⑥ 长度口径 `unicodeScalars.count` = Python `len()`（**码点数**），注释明确说明不能用 `String.count`（字形簇）——**正确且必要**；
  ⑦ `_resolve_path` 的"一级（parent IS NULL）→ 其下同名二级"与 iOS `leafByName(top:leaf:)`（`childrenByParent[top.id]`）等价；
  ⑧ `amountCents` 参数与 Web `amount` 一样**不参与分类**（Web 源码确认 amount 未被使用）。
- **规则资产只读且未被改动**：iOS 包内 `Resources/builtin_rules.json` 与 Android
  `assets/builtin_rules.json` **字节级相等**（独立复算），**116 条**规则、`category_path` 长度**全部为 2**、
  关键词 **172** 个；资产内 `_meta.source_sha256` = 当前 `app/services/classify.py` 实际哈希（`5f00aa3a…`）✓；
  加载器用 `Data(contentsOf:)` + `JSONSerialization`，**无任何写入路径**，资源缺失/字段不符**抛错**（不静默跳过），
  并**保持资产原始顺序**（"最长关键词优先/等长歧义"依赖该顺序 ✓）。
  另：用生成器的 `build_rules_asset()` 现场重建资产内容 → 与冻结 Android 资产**LF 归一化后字节相等、JSON 语义完全相等**
  （原始字节差异仅为生成器的 LF 与冻结文件 CRLF），即冻结资产未被改动。
- **92 条严格比较、无跳过/放宽**：用例数硬断言 92；每个用例比较**四个字段**
  （`category_path` / `source` / `hit_rule` / `is_unclassified`，两侧同构口径字符串）；
  嵌套 `expected` 缺失/类型不符**抛错**；`tx_type` 经 `XCTUnwrap`（非法即失败）；
  文件内**无 `XCTSkip` / `#if` 跳过 / `try?` 吞错**。
- **userRules 分支只是"保持契约"，未提前验收下一批**：函数签名与优先级按冻结契约实现，
  但本批测试传入 `userRules: []`、**该分支未被执行**，代码注释亦明确"其金标分组 `classify_user_rules` 属后续批次"；
  该分支无数据库读写、无学习副作用 → 与"下一批才验收 user_rule"的边界一致（本批**不主张**其已验收）。
- **`GoldenFixtures.swift` 本次修改为纯新增**（`object()`，+9/−0）；本批唯一的 2 行删除是
  `CrossEndClassifyTests.swift` 顶部的**注释更新**，断言与比较器**未被改动**（diff 逐行核对）。
- **未修改冻结资产 / 基线 / 任务书**：本批（`300e76c..2e15c85`）仅 4 个 `ios/BookkeeperCore/**` 文件；
  `verify_frozen_assets.py` **23 通过 / 0 失败**、`generate_ios_contract.py --check` **OK**、
  `verify_schema_parity.py` **OK**；`app/services/**`、Android assets、`crossend/golden.json`、`tests/self/**`、
  边界文档、`IOS-TASKBOOK.md`、`TASKBOOK.md` 均**不在本批**（`git log` 核对）。
- **CI（GitHub check-run，按 commit SHA 独立取得）**：`2e15c85` → workflow
  「Bookkeeper iOS · Core build + tests (no signing)」**success**（2026-09-15T03:44:24Z → 03:45:26Z，
  Codemagic build `6aa8bf185…`）；`origin/master` = `2e15c85` → **CI 结果对应最终代码**。
- **测试数量**：XCTest 方法实测 6+2+**2**+1+4+12 = **27**，与"27/27"一致（本批新增 `testClassifyCasesMatchWeb` 1 条）。

#### P0

- 无

#### P1

- 无

#### P2

- 无

#### P3（记录性；**不建议本批处理**）

- **P3-1 长度口径的跨端理论差异（当前无实际分歧）**：关键词长度三端口径为 —— Web `len()` = 码点数、
  iOS `unicodeScalars.count` = 码点数（**一致**）、Android `String.length` = **UTF-16 码元数**。
  仅当关键词含**非 BMP 字符**（emoji 等）时 Android 才与基准分叉。本轮实测：116 条规则的 **172 个关键词全部为 BMP**
  → **当前无实际分歧**；且规则库已冻结，风险仅为理论性。属 Android 侧既有实现。
- **P3-2 `BuiltinRuleRepository.load()` 自身不校验条数/哈希**（条数 116 与 `_meta.source_sha256` 由
  `FrozenAssetIntegrityTests` 断言、字节一致性亦由该测试保证）—— 属有意的职责分工，本批未发现风险，仅记录。
- **P3-3 观察（不影响本批结论）**：`classify` 金标不含 `user_rules` 字段，测试注释与实现均如实说明这一点；
  因此 `user_rule` 分支在本批**只有代码阅读级证据、无运行级证据**，其验收应待 `classify_user_rules` 分组批次。

#### 需要领导决定

- 无。（P3-1 属 Android 侧既有实现且当前无实际分歧，本轮不建议为此立项；如需登记可并入后续跨端口径整理。）

#### 独立验证

- 现场重算 Web 基准 92 条 classify 期望（in-memory 会话 + `_classify`）与冻结金标逐条比对：92/92 一致。
- 三端源码逐项对照（Web `classify.py:_classify/_match_builtin/_match_user_rule/_resolve_path`、
  Android `Classify.kt`、iOS `Classify.swift`）。
- 规则资产独立复算：iOS 资源 vs Android 资产字节级相等、116 条、172 关键词、`category_path` 长度全为 2、
  `_meta.source_sha256` = 当前 `classify.py` 哈希；生成器重建资产与冻结资产 LF 归一化后相等。
- 关键词非 BMP 字符扫描（判定 Android UTF-16 长度口径是否与基准分叉）。
- 三道校验脚本（frozen / contract / schema parity）全部通过；`git diff --numstat` 核对 `GoldenFixtures.swift` 为 +9/−0。
- GitHub check-run（按 SHA）：`2e15c85` = success；`origin/master` = `2e15c85`。
- 测试方法计数 27；`git diff 300e76c..2e15c85 --name-only` 范围核对；测试文件无跳过/弱化手段。
- **未能独立验证（如实标注）**：本机（Windows）**无 Swift 工具链** → 未编译、未运行 XCTest；
  Codemagic 日志正文未读取 → "27/27 实际执行"的**日志明细以汇报为准**（结论层面由 check-run 佐证）。

#### 最小修复

- 无（本批未发现需要修复的问题）。

#### 下一步

- **1b 第三批 PASS，建议接受**；未发现阻塞问题，**可进入 1b 下一批**（是否进入由项目负责人决定）。

### Review: 2026-09-15 · iOS-1 / 1b 第四批（内置关键词全量扫描 344 条 + 分类用例共用同口径构造器）

- 基线：`80b4f30`（= `origin/master`）
- 任务书：`IOS-TASKBOOK.md` v1.1 §四「iOS-1 · 数据库与确定性核心」（1b 确定性核心第四批）
- 审查范围：`CrossEndClassifyTests.swift`（本批**唯一**改动文件）、第三批 `Classify` / `BuiltinRuleRepository` 的复用关系、
  冻结金标 `classify_keywords` 分组、冻结规则资产、CI 与冻结材料状态。**只读，未修改任何项目文件**（本文件除外）。
- 结论：**Pass**

#### 已确认（均为独立复算，未采信执行者汇报）

- **344 条金标溯源（现场重算）**：用生成器 `tests/self/stage6_crossend_export.py` 的 `fresh_session()` +
  `keyword_cases()` 在 **in-memory SQLite** 上**现场重算 Web 基准的 344 条期望**（`classify._classify`），
  与冻结金标逐条比对 → **344/344 完全一致**（本次重算**未写任何文件**，只导入模块、不执行 `main()`）；
  `golden.json` 哈希仍为 `EEBB8E32B30123E0…`（**未被改动**）。
- **扫描确实"全量"且无遗漏**：规则资产 116 条规则的**关键词总数 172、去重后仍 172**（无重复关键词），
  金标覆盖 172 个关键词 × {bare, context} **恰好 344 条**，**每个关键词恰好出现 2 次**，
  **金标关键词集合 == 规则关键词集合**（无关键词被跳过）；样式取值仅 `bare`/`context`，
  `bare` 的 remark 均等于关键词本身（构造无异常）。
- **344 条严格比较、无跳过/放宽**：用例数**硬断言 344**；每条经 `expectedOutcome(...)` 与 `actualOutcome(...)`
  生成**同一口径**字符串，比较 `category_path` / `source` / `hit_rule` / `is_unclassified` **四个字段**；
  `expected` 缺失/类型不符**抛错**；文件内**无 `XCTSkip` / `#if` 跳过 / `try?` 吞错 / `continue` 跳过**。
- **真正复用第三批实现，生产代码零改动且合理**：新用例直接调用 `Classify.classify(...)`、
  `BuiltinRuleRepository.load()`、`CategoryCatalog.fromSeed()`（**未重写规则引擎、未使用测试专用规则副本**）；
  `git diff 2e15c85..80b4f30 -- ios/BookkeeperCore/Sources/` **为空** → 344 条全部在**未改动的第三批引擎**上通过，
  这同时构成对第三批实现的**全库回归验证**（172 个关键词的映射、归一化、最长优先均正确），零改动是合理的。
- **第三批断言未被削弱（重构核对）**：本批 10 行删除是 classify 用例里 5 处 `GoldenFixtures` 取值**移入
  `expectedOutcome(...)` 助手**，助手与原写法**逐字段一致**（object / stringOrNull category_path / string source /
  stringOrNull hit_rule / bool is_unclassified），`outcome(...)` 口径字符串**未变**；
  两个分类用例（92 条与 344 条）**共用同一构造器**（避免两侧口径分叉）✓。
- **判别力实测（不只看"通过"）**：
  ① 344 条中 **8 条**能区分「最长关键词优先」与「首个命中优先」（如备注 `美团单车` / `xq 美团单车 zt`
  —— 朴素首个命中会错判为 `餐饮·外卖`，金标为 `交通出行·公共交通`；`铁路12306` vs `12306` 同理）；
  ② **26 条**能区分「最长优先」与「最短优先」（如 `美团外卖` / `滴滴出行`）；
  ③ 其余约 310 条为**全库命中覆盖**（保证每个关键词都能在其所属规则上命中且四个字段正确），不检验 tie-break。
  另：`classify` 组 92 条中含 **2 条歧义用例**（`extra-26 '医院药店'`、`extra-27 '美团滴滴'`：两个等长关键词命中不同类目 →
  `unclassified(true)`），该路径**有金标覆盖**（且对"首个命中优先"实现有判别力）；冻结规则集中"等长且不同类目"的关键词对
  实测有 **4341 对**，该分支在实践中高度可达。
- **与 Android 的覆盖对齐**：Android `CrossEndClassifyTest` 同样消费 `classify_keywords` 分组（344 条）✓。
- **规则资产与语义一致性**：iOS `Resources/builtin_rules.json` 与 Android 资产**字节级相等**、**116 条**不变；
  资产内 `_meta.source_sha256` 与 `classify.py` 实际哈希一致（第三批已复算，本批资产未变）。
- **未修改冻结资产 / 基线 / 任务书**：本批仅 **1 个测试文件**（+56/−10）；
  `verify_frozen_assets.py` **23 通过 / 0 失败**、`generate_ios_contract.py --check` **OK**、
  `verify_schema_parity.py` **OK**；`app/services/**`、Android assets、`crossend/golden.json`、`tests/self/**`、
  边界文档、`IOS-TASKBOOK.md`、`TASKBOOK.md` 均**不在本批**。
- **CI（GitHub check-run，按 commit SHA 独立取得）**：`80b4f30` → workflow
  「Bookkeeper iOS · Core build + tests (no signing)」**success**（2026-09-15T06:33:25Z → 06:34:42Z，
  Codemagic build `6aa8e6b53…`）；`origin/master` = `80b4f30` → **CI 结果对应最终代码**。
- **测试数量**：XCTest 方法实测 6+2+**3**+1+4+12 = **28**，与"28/28"一致（本批新增 `testAllBuiltinRuleKeywordsMatchWeb` 1 条）。

#### P0

- 无

#### P1

- 无

#### P2

- 无

#### P3（记录性；**不建议本批处理**）

- **P3-1 覆盖能力边界（如实记录，非缺陷）**：344 条中真正检验「最长关键词优先」判定的只有 **8 条**、检验
  「最长 vs 最短」的 **26 条**，其余约 310 条是**全库命中覆盖**。提交说明对覆盖范围的表述与实际相符（未过度宣称）。
  若要强化 tie-break 覆盖（例如系统构造"多关键词共现"的备注），需扩展**冻结金标的生成器**，
  属冻结资产生成链路，**须先获批**，本轮不建议自行改动。
- **P3-2 `context` 样式的实际作用**：其备注为 `"xq {keyword} zt"`，主要验证"关键词在句子中仍能子串命中、
  且 padding 不干扰结果"；跨规则的"最长优先"覆盖实际来自少数**包含关系关键词**（美团/美团单车、12306/铁路12306），
  而非 context 样式本身构造出来的。记录性说明。
- **P3-3** 与第三批一致的边界：`user_rule` 分支仍**无金标用例**（属 `classify_user_rules` 分组，后续批次），
  本批未主张其已验收，**继续保持 deferred**。

#### 需要领导决定

- 无。（P3-1 若领导希望强化 tie-break 覆盖，需先批准扩展冻结金标生成器；本轮不建议立项。）

#### 独立验证

- 现场重算 Web 基准 344 条 keyword 期望（in-memory 会话 + `_classify`）与冻结金标逐条比对：344/344 一致。
- 结构核对：关键词总数/去重数 172、每关键词恰好 2 条、样式集合、金标关键词集合 == 规则关键词集合、
  `bare` 的 remark 与 keyword 一致性。
- 判别力实验：自建「首个命中优先」「最短命中优先」两种朴素实现，统计金标能区分它们的条数（8 / 26）。
- 歧义路径核对：筛出备注含内置关键词却判 `unclassified(true)` 的用例（`extra-26` / `extra-27`），
  并统计冻结规则集中"等长且不同类目"的关键词对（4341 对，说明该分支可达）。
- Android 对端覆盖核对（`CrossEndClassifyTest` 消费同一 `classify_keywords` 分组）。
- 规则资产字节级对照（Android vs iOS，116 条）；三道校验脚本（frozen / contract / schema parity）全部通过。
- `git diff 2e15c85..80b4f30 --name-only` 范围核对（仅 1 个测试文件）；`Sources/` 零改动确认。
- GitHub check-run（按 SHA）：`80b4f30` = success；`origin/master` = `80b4f30`；测试方法计数 28。
- **未能独立验证（如实标注）**：本机（Windows）**无 Swift 工具链** → 未编译、未运行 XCTest；
  Codemagic 日志正文未读取 → "28/28 实际执行"的**日志明细以汇报为准**（结论层面由 check-run 佐证）。

#### 最小修复

- 无（本批未发现需要修复的问题）。

#### 下一步

- **1b 第四批 PASS，建议接受**；未发现阻塞问题，**可进入 1b 下一批**（是否进入由项目负责人决定）。

### Review: 2026-09-15 · iOS-1 / 1b 第五批（`classify_user_rules` 7 条 + `detect_merchant` 10 条）

- 基线：`d6b4877`（= `origin/master`）
- 任务书：`IOS-TASKBOOK.md` v1.1 §四「iOS-1 · 数据库与确定性核心」（1b 确定性核心第五批）
- 审查范围：`Classify.swift`（新增 `detectMerchant`）、`CrossEndClassifyTests.swift`（新增 2 个用例）、
  `GoldenFixtures.swift`（新增 `objects()` 与一个错误类型）；冻结金标两个分组、冻结规则资产、CI 与冻结材料状态。
  **只读，未修改任何项目文件**（本文件除外）。
- 结论：**Pass**

#### 已确认（均为独立复算，未采信执行者汇报）

- **两组金标溯源（现场重算）**：用生成器 `tests/self/stage6_crossend_export.py` 的 `fresh_session()` +
  `user_rule_cases()` / `detect_merchant_cases()` 在 **in-memory SQLite** 上**现场重算 Web 基准期望**，
  与冻结金标逐条比对 → **`classify_user_rules` 7/7、`detect_merchant` 10/10 完全一致**
  （本次重算**未写任何文件**，仅导入模块、不执行 `main()`）；`golden.json` 哈希仍为 `EEBB8E32B30123E0…`（**未被改动**）。
- **逐条严格比较、无跳过/放宽**：两组均**硬断言条数**（7 / 10）；user_rule 组复用第四批的
  `expectedOutcome` / `actualOutcome` **同一口径**构造器，比较四个字段（路径/来源/hit_rule/未分类）；
  detect_merchant 组两侧同为 `"merchant=…"` 口径（nil 亦参与比较）；
  金标 `user_rules.category_path` **定位不到即抛 `unresolvableReference`**（不静默跳过用例）；
  文件内**无 `XCTSkip` / `#if` 跳过 / `try?` 吞错 / `continue` 跳过**。
- **`detectMerchant` 与 Web / Android 逐行一致**：Web `classify.detect_merchant` 为
  `norm = normalize(remark)` → 空即 `None` → 遍历 `BUILTIN_RULES × keywords`（`nk and nk in norm`）→
  取 `max(len(k))` → 等长命中**不同 merchant** 则 `None`，否则返回该 merchant；
  iOS `Classify.detectMerchant` **逐句对应**（长度用码点数，与 Web `len()` 相同），
  Android `Classify.detectMerchant` 结构亦相同（其 `String.length` 为 UTF-16 码元，
  第三批已实测 172 个关键词**全为 BMP** → 当前无实际分歧）。
  另：该函数**不做类目解析**（与 Web/Android 一致），因此"路径解析不到的规则"在商户识别中**仍然参与**——
  iOS 未擅自加过滤 ✓。
- **user_rule 优先级/歧义语义与三端一致且**本批**补齐了运行级证据**：分类分支代码**自第三批起未改动**
  （本批 `Classify.swift` 仅**新增** `detectMerchant`，`matchUserRule` 等零改动），
  本批 7 条金标用例覆盖：用户规则胜过内置规则（[0][1]）、token 归一化后不命中则回落内置（[2]，`MEITUAN` vs 中文备注）、
  **多条规则目标类目不唯一 → 歧义回落**（[3] `商户A商户B`）、单规则命中（[4]，且 `hit_rule` 为**归一化后的 token** `商户a`）、
  无命中（[5]）、覆盖更新后的最终规则生效（[6]）→ **第三批 P3-3 / 第四批 P3-3 所述"user_rule 分支只有代码阅读级证据"在本批关闭**。
- **判别力实测（不只看"通过"）**：7 条 user_rule 用例中 **3 条**能区分「任一条 user_rule 命中即采用」这一错误实现
  （[2][3][5] 会被错判为 `餐饮·三餐`）；[4] 另能区分「`hit_rule` 返回原始 token 而非归一化 token」；
  detect_merchant 组中 `美团单车→共享单车`（最长关键词胜过 `美团`）、`医院药店→None`（等长跨商户歧义）、
  `kfc→肯德基` 与 `STEAM→Steam`（归一化匹配 + 返回规则原始 merchant 名）均为判别性用例。
- **未修改冻结资产 / 基线 / 任务书**：本批仅 3 个文件、**全部为新增**（+113 / −0）；
  `golden.json` 哈希不变；iOS 规则资源与 Android 资产**字节级相等、116 条**不变；
  `verify_frozen_assets.py` **23 通过 / 0 失败**、`generate_ios_contract.py --check` **OK**、
  `verify_schema_parity.py` **OK**；`app/services/**`、Android assets、`crossend/golden.json`、`tests/self/**`、
  边界文档、`IOS-TASKBOOK.md`、`TASKBOOK.md` 的最近改动均**不在本批**。
- **CI（GitHub check-run，按 commit SHA 独立取得）**：`d6b4877` → workflow
  「Bookkeeper iOS · Core build + tests (no signing)」**success**（2026-09-15T07:35:23Z → 07:36:25Z，
  Codemagic build `6aa8f53b8…`）；`origin/master` = `d6b4877` → **CI 结果对应最终代码**。
- **测试数量**：XCTest 方法实测 6+2+**5**+1+4+12 = **30**，与"30/30"一致（本批新增 2 条）。

#### P0

- 无

#### P1

- 无

#### P2

- 无

#### P3（记录性；**不建议本批处理**）

- **P3-1 `detectMerchant` 尚无生产调用点**：本批交付的是"引擎能力 + 与冻结金标一致"，
  其真实业务用途（防误学：仅在原分类来自规则且被用户改类目推翻时提取商户 token）属 **iOS-2**；
  iOS 源码中**不存在 UserRule upsert / 学习写入路径**（仅 `UserRuleMatch` 值类型 + DDL 常量）→ 无提前实现业务逻辑。
- **P3-2 覆盖边界**：金标 7 条中**不存在"多条 user_rule 命中同一类目"**的用例（[3] 是不同类目的歧义用例）。
  该情形下三端实现都会返回匹配列表中的**第一条**（`hit_rule` 取该条 token），**依赖规则迭代顺序** —— 属覆盖边界，记录。
- **P3-3 对用例 [6] 的准确理解**：其"覆盖更新"在 **iOS 侧只检验"给定覆盖后的规则时的分类结果"**，
  **不检验 upsert 语义本身**（iOS 无写入路径，upsert 属 iOS-2）；Web 侧期望由 `upsert_user_rule` 先写 A 再覆盖为 B 生成，
  金标该条 `user_rules` 含一个**非契约的 `note` 键**（iOS 测试只读 `token`/`category_path`，忽略之，无影响）。

#### 需要领导决定

- 无。

#### 独立验证

- 现场重算 Web 基准期望（in-memory 会话 + `_classify` / `detect_merchant`）与冻结金标逐条比对：7/7、10/10 一致。
- 三端源码逐行对照（Web `classify.detect_merchant` / `_match_user_rule`、Android `Classify.detectMerchant`、iOS `Classify.detectMerchant`）。
- 判别力实验：自建「任一条 user_rule 命中即采用」等错误实现，统计金标能区分的条数（3/7）。
- 覆盖结构核对：金标 7 条与 10 条的输入构成、是否存在"同类目多条规则"用例、`user_rules` 键集合。
- 生产调用点核对：`detectMerchant` 在 `Sources/` 内除定义外无调用；无 UserRule 写入/upsert 路径。
- 规则资产字节级对照（Android vs iOS，116 条）；三道校验脚本（frozen / contract / schema parity）全部通过。
- `git diff 80b4f30..d6b4877 --stat` 范围核对（3 文件、全为新增）；GitHub check-run `d6b4877` = success；
  `origin/master` = `d6b4877`；测试方法计数 30。
- **未能独立验证（如实标注）**：本机（Windows）**无 Swift 工具链** → 未编译、未运行 XCTest；
  Codemagic 日志正文未读取 → "30/30 实际执行"的**日志明细以汇报为准**（结论层面由 check-run 佐证）。

#### 最小修复

- 无（本批未发现需要修复的问题）。

#### 下一步

- **1b 第五批 PASS，建议接受**；未发现阻塞问题，**可进入 1b 下一批**（是否进入由项目负责人决定）。

### Review: 2026-09-15 · iOS-1 / 1b 第六批（`LedgerValidators` + `model_semantics` 31 条）

- 基线：`c57c61d`（= `origin/master`）
- 任务书：`IOS-TASKBOOK.md` v1.1 §四「iOS-1 · 数据库与确定性核心」（1b 确定性核心第六批）
- 审查范围：`LedgerValidators.swift`（新增）、`CrossEndModelSemanticsTests.swift`（新增）、
  冻结金标 `model_semantics` 分组、现有 `Models` / `CategoryCatalog` / schema 的复用关系、CI 与冻结材料状态。
  **只读，未修改任何项目文件**（本文件除外）。
- 结论：**Pass**

#### 已确认（均为独立复算，未采信执行者汇报）

- **金标溯源（现场重算）**：用生成器 `tests/self/stage6_crossend_export.py` 的 `fresh_session()` +
  `model_semantics_cases()` 在 **in-memory SQLite** 上**现场重算 Web 基准的 31 条期望**
  （枚举项**真实调用 Web 模型 `validates`**、`ensure_leaf` 真实调用 `transaction._ensure_leaf`，
  金额项为基准表达式 `isinstance(value,int) and value>0`），与冻结金标逐条比对 → **31/31 完全一致**
  （本次重算**未写任何文件**，仅导入模块、不执行 `main()`）；`golden.json` 哈希仍为 `EEBB8E32B30123E0…`（**未被改动**）。
- **逐条严格比较、无跳过/放宽**：**硬断言 31 条**；两侧同为 `"ok"/"error"` 口径字符串；
  金标出现**未知 `check`** 时**抛 `unknownCheck`**（不静默跳过用例，与 Android `error(...)` 同等强度）；
  文件内**无 `XCTSkip` / `#if` 跳过 / `continue` 跳过**。
- **枚举集合与 Web / Android 逐项一致**：`PayMethod` = 现金/微信/支付宝/银行卡/其他（Web `PAY_METHODS` 逐字相同）；
  `TxType` = expense/income；`ClassificationSource` = manual/builtin_rule/user_rule/**无 auto**；
  `CategoryKind` = expense/income/**无 balance**。金标中 `信用卡`、`transfer`、`auto`、`balance`、空串的
  `error` 期望即由 Web 模型真实校验产出 ✓；`nil` 传入一律判非法（`flatMap` 语义）✓，与"契约固定集"一致。
- **`ensureLeaf` 三段语义与顺序与基准一致**：Web `_ensure_leaf` 为
  `session.get` 不存在 → `parent_id is None` 非叶子 → `kind != tx_type`；
  iOS `ensureLeaf` 为 `catalog.node(id)` 不存在 → `parentId == nil` 非叶子 → `node.kind != txType.categoryKind`，
  **顺序与判据逐条对应**；Android 实现结构相同。叶子 `kind` 由一级继承（与冻结树语义一致），
  `TxType.categoryKind` 与 Web 的字符串相等判断等价。金标 4 条 ensure_leaf 用例（正常 / 非叶子 / kind 不一致 / 不存在）
  与我按源码推演的结果一致 ✓。
- **复用现有模型，未擅动 schema/migration/seed**：`LedgerValidators` 只使用既有的
  `PayMethod` / `TxType` / `ClassificationSource` / `CategoryKind` / `Cents` / `CategoryCatalog` / `CategoryNode`，
  **未重复定义枚举、未新增表、未改 DDL/迁移/seed**；`git diff d6b4877..c57c61d` 对
  `LedgerSchema.swift` / `LedgerStore.swift` / `Categories.generated.swift` / `CategoryCatalog.swift` / `Models.swift`
  **全部为空**；本批仅新增 2 个文件（+185 / −0），**不涉及 SQLite 读写**（纯函数校验）。
- **未修改冻结资产 / 基线 / 任务书**：`golden.json` 哈希不变；iOS 规则资源与 Android 资产**字节级相等、116 条**；
  `verify_frozen_assets.py` **23 通过 / 0 失败**、`generate_ios_contract.py --check` **OK**、
  `verify_schema_parity.py` **OK**；`app/services/**`、Android assets、`crossend/golden.json`、`tests/self/**`、
  边界文档、`IOS-TASKBOOK.md`、`TASKBOOK.md` 的最近改动均**不在本批**。
- **CI（GitHub check-run，按 commit SHA 独立取得）**：`c57c61d` → workflow
  「Bookkeeper iOS · Core build + tests (no signing)」**success**（2026-09-15T08:09:53Z → 08:10:53Z，
  Codemagic build `6aa8fd519…`）；`origin/master` = `c57c61d` → **CI 结果对应最终代码**。
- **测试数量**：XCTest 方法实测 6+2+5+1+**1**+4+12 = **31**，与"31/31"一致（本批新增 `testModelSemanticsMatchWeb` 1 条）。

#### P0

- 无

#### P1

- 无

#### P2

- 无

#### P3（记录性；**不建议本批处理**）

- **P3-1 `isValidAmount` 对基准的描述不准确 + 潜在分歧（金标未覆盖，方向为 App 更保守）**：
  基准表达式是 Python `isinstance(value, int) and value > 0`，而 **Python 的 `bool` 是 `int` 的子类**
  → 实测 `isinstance(True,int) and True>0` = **True**，即**布尔金额在基准表达式下为 `ok`**；
  另 **超 Int64 的超长整数**（如 `10**25`）基准亦为 `ok`。iOS 把二者判为 `error`
  （`AmountFieldValue.nonInteger` / `Cents(...)` 溢出）——**与 Android `isValidAmount(value: Any?)` 的 `is Int/is Long` 行为一致**，
  但 iOS 源码注释"小数/字符串/**布尔**/null 一律非法"就**基准**而言表述不准确。金标 6 条金额用例
  （100/1/0/-1/1.5/"100"）**均不含布尔与超大整数**，故该分歧未被覆盖；且金标 6 条的期望与 iOS 判定**逐条相符**
  （我已按测试实际取值路径复算）。实际影响极低（`Cents` 为 Int64，Swift 类型系统下业务路径不产生布尔/超长金额）。
- **P3-2 测试内两处 `try?` 的口径（不削弱比较）**：`ensureLeaf` 用 `try? … != nil` 把**任何**错误折算为 `error`
  （Web 生成器只捕获 `ValueError`）；JSON 序列化失败亦折算为 `nonInteger`。二者都用于**实际值**计算、
  不影响断言本身；当前实现只会抛 `LedgerValidationError`，无实际差异 —— 记录。
- **P3-3 金标覆盖边界**：`pay_method` / `tx_type` / `classification_source` / `kind` 只覆盖**空串**，未覆盖 `nil`
  （iOS 侧 `nil` 判非法、与契约一致，但无金标用例）；`amount` 未覆盖布尔、超大整数、负浮点等形态。
- **P3-4** 本批只交付**校验函数**，其在手动记账流程中的生产调用属 **iOS-2**（本批不验收该业务接线）。

#### 需要领导决定

- 无。（P3-1 若要消歧，应由领导决定是"以基准字面语义为准（含布尔）"还是"维持 App 更保守"，并相应补金标——
  补金标属冻结资产生成链路，须先获批；本轮不建议自行改动。）

#### 独立验证

- 现场重算 Web 基准 31 条期望（in-memory 会话 + 真实模型 `validates` + `_ensure_leaf`）与冻结金标逐条比对：31/31 一致。
- 按测试**实际取值路径**复算 6 条金额用例（JSON 文本形态判定）→ 与金标 `ok/error` 逐条相符。
- 基准表达式探针：`True` / `False` / `10**25` / `1.0` / `0.5` 在 Python 下的结果（用于 P3-1 的证据）。
- 三端源码逐项对照：Web `models.py` 的 `PAY_METHODS` / `validates`、`transaction._ensure_leaf`；
  Android `LedgerValidators.kt`；iOS `LedgerValidators.swift` 与既有枚举定义。
- 复用与范围核对：本批 2 个新文件；schema / migration / seed / catalog / models 的 diff 为空。
- 规则资产字节级对照（Android vs iOS，116 条）；三道校验脚本（frozen / contract / schema parity）全部通过。
- GitHub check-run（按 SHA）：`c57c61d` = success；`origin/master` = `c57c61d`；测试方法计数 31。
- **未能独立验证（如实标注）**：本机（Windows）**无 Swift 工具链** → 未编译、未运行 XCTest；
  Codemagic 日志正文未读取 → "31/31 实际执行"的**日志明细以汇报为准**（结论层面由 check-run 佐证）。

#### 最小修复

- 无（本批未发现需要修复的问题；P3-1 属注释表述与覆盖边界，非功能缺陷）。

#### 下一步

- **1b 第六批 PASS，建议接受**；未发现阻塞问题，**可进入 1b 最后一批**（是否进入由项目负责人决定）。

### Review: 2026-09-15 · iOS-1 / 1b 第七批（收尾：`LedgerDao` + `DuplicateDetector` + delete_protection 7 条 + dedupe 10 条）

- 基线：`9f92a59`（= `origin/master`）
- 任务书：`IOS-TASKBOOK.md` v1.1 §四「iOS-1 · 数据库与确定性核心」（1b 确定性核心第七批 / 收尾）
- 审查范围：`LedgerDao.swift`（新增，含五类删除保护）、`DuplicateDetector.swift`（新增）、
  `CrossEndDedupeTests.swift` / `CrossEndDeleteProtectionTests.swift`（新增）、`GoldenFixtures.swift`；
  冻结金标 `dedupe` / `delete_protection` 分组、既有 `Models` 类型、CI 与冻结材料状态。
  **只读，未修改任何项目文件**（本文件除外）。
- 结论：**Pass**

#### 已确认（均为独立复算，未采信执行者汇报）

- **两组金标溯源（现场重算）**：用生成器 `tests/self/stage6_crossend_export.py` 的 `fresh_session()` +
  `run_dedupe()` / `delete_protection_cases()` 在 **in-memory SQLite** 上**现场重算 Web 基准期望**
  （去重真实调用 `importing.mark_duplicates`、删除保护真实调用 `category.delete_category`）→
  **`dedupe` 10/10、`delete_protection` 7/7 完全一致**（本次重算**未写任何文件**，仅导入模块、不执行 `main()`）；
  `golden.json` 哈希仍为 `EEBB8E32B30123E0…`（**未被改动**）。
- **逐条严格比较、无跳过/放宽**：两组均**硬断言条数**（10 / 7）；两侧同为 `[dup, new, …]` 与
  `ok=… reason=…` 口径（`reason` 用 `DeleteBlockReason` 的 wire 值，不比较中文文案）；
  删除保护遇**未知场景 id** 抛 `unknownScenario`（不静默跳过）；
  去重库侧用例的 `guard wanted.contains(id) else { continue }` **不是静默跳过**——
  紧随其后有 `XCTAssertEqual(checked, 3)` 兜底（金标 id 集合变动即失败）✓；文件内无 `XCTSkip` / `#if` 跳过。
- **去重纯函数语义与基准逐项一致**：`DuplicateDetector.markDuplicates` 与 Web `mark_duplicates` 对位——
  ① 与库比较：**先** 日期 + 金额 完全一致，**再**比备注（`duplicateRemarks` = 归一化后相同或互为子串）；
  ② 批内比较：只与**未判重的、在前面的**行比较（同样先比日期+金额），未判重才写入 `seen_inner`；
  ③ **空备注永不判重**；④ **与库比较不按收支方向过滤**（金标 `cross-type-ignored` 用例即此口径）。
  金标 10 条（同备注 / 子串 / 金额或日期不同 / 批内重复 / 空备注 / 同备注不同金额 / 库中空备注 /
  归一化 / 归一化后子串 / 跨方向忽略）与我的逐条推演一致。
- **纯函数 vs 真实 SQLite 行为一致（专项核对）**：库侧用例用**真实 in-memory SQLite**（`LedgerStore` +
  `LedgerDao`，真实 v4 schema + 外键 + 91 类目）写入既有交易 → 经 `LedgerDao.existingTransactions()` 取回 →
  再走同一 `markDuplicates`，**结果与金标相同**；`LocalDate.description`（`yyyy-MM-dd`）与 `LocalDate(iso:)` 往返稳定、
  金额为 Int64、`remark` 的 NULL 经 `bindTextOrNull`/`columnText` 往返为 nil → `normalize(nil)=""` 不判重，
  与 Web `tx.remark or ""` 等价 ✓（日期/金额/方向/备注四类字段的存取路径均被这 3 条代表性用例覆盖）。
- **删除保护顺序、引用判断与基准一致**：`deleteCategory` 判定顺序为
  **不存在 → 系统预置 → 非叶子（`parent_id = ?` 计数）→ 交易引用 → 用户规则引用 → 内置规则引用 → 删除**，
  与 Web `delete_category`（`category is None` / `is_system` / `children` / `Transaction` / `UserRule` /
  `get_builtin_rule_category_ids`）**逐项同序**；内置引用集合由 `catalog.leafByName` 解析规则 `category_path`
  得到（等价 Web `_resolve_path`）✓。
  **FK 关系核对**：删除在 `PRAGMA foreign_keys=ON` 的连接上执行；可能阻止删除的三类引用（交易 / 用户规则 /
  子类目）**均已在前面显式检查**；`budgets.category_id` 为 `ON DELETE SET NULL` → 不阻止而是置空，
  **与 Web 行为一致**（Web 的 `delete_category` 同样不检查 Budget）✓；删除为**单条语句**，
  以 `sqlite3_changes` 判定是否真的删到（0 行 → `not_found`）✓。
  金标 7 条（system / non_leaf / transaction / user_rule / builtin_rule / unreferenced_leaf=ok / not_found）
  与我的逐条推演一致；其中 `unreferenced_leaf` 是唯一 `ok=true` 的用例，**实际删除路径被真实执行** ✓。
- **`LedgerDao` 保持薄实现、未提前扩展 iOS-2**：公开 API 仅 7 个 ——
  `catalog()` / `categories()` / `insertCategory` / `deleteCategory` / `insertTransaction` /
  `existingTransactions()` / `upsertUserRule`，是 Android 6.1 `LedgerDao` 的**严格子集**
  （Android 还有 `transactions()` / `countTransactions` / `transaction(id)` / `updateTransaction` /
  `deleteTransaction` / `listTransactions`（筛选+每页 20）/ `userRules()` / `budgets*` / `balance*` / `inTransaction`）。
  源码中**不存在** `updateTransaction` / `deleteTransaction` / 列表分页 / 余额 / 预算 / 学习（防误学）逻辑；
  `insertTransaction` **不做分类、不写 UserRule**（学习策略属 iOS-2）✓；
  `upsertUserRule` 仅提供**数据层原语**（与 Android 6.1 同款，本批被删除保护用例用于构造引用），
  **不含**"何时该学习"的业务判定 ✓。
  另：`upsertUserRule` 不归一化 token（与 Web `upsert_user_rule` / Android `upsertUserRule` 三方一致 ✓，
  归一化发生在匹配阶段）。
- **未修改冻结资产 / 基线 / 任务书 / schema**：本批 5 个文件、**全部为新增**（+631 / −0）；
  `LedgerSchema.swift` / `LedgerStore.swift` / `Categories.generated.swift` / `Models.swift` / `CategoryCatalog.swift`
  的 diff **全为空**（`ExistingTransaction` / `ImportRecord` / `DeleteResult` / `DeleteBlockReason` 均为 iOS-0 起既有类型）；
  `golden.json` 哈希不变；iOS 规则资源与 Android 资产**字节级相等、116 条**；
  `verify_frozen_assets.py` **23 通过 / 0 失败**、`generate_ios_contract.py --check` **OK**、
  `verify_schema_parity.py` **OK**。
- **CI（GitHub check-run，按 commit SHA 独立取得）**：`9f92a59` → workflow
  「Bookkeeper iOS · Core build + tests (no signing)」**success**（2026-09-15T08:36:59Z → 08:38:19Z，
  Codemagic build `6aa903ab6…`）；`origin/master` = `9f92a59` → **CI 结果对应最终代码**。
- **测试数量**：XCTest 方法实测 6+2+5+1+**2**+**1**+1+4+12 = **34**，与"34/34"一致（本批新增 3 条）。
- **1b 覆盖收口核对**：金标 12 个分组中 **11 个被 iOS 测试直接消费（共 599 条用例）**；
  唯一未按分组名消费的是 `category_tree`，但该结构由 **iOS fixture + 溯源哈希**覆盖
  （`Fixtures/category_tree_frozen.json` 断言 16/75/91，且断言 `app/services/category.py` 与
  `Android CategorySeed.kt` 的 LF 归一化哈希与 fixture 记录一致，CI 的 `generate_ios_contract.py --check` 步骤强制）
  —— 覆盖机制与 Android（直接消费 golden 分组）不同，但**锚定同一冻结源且不更弱** ✓。

#### P0

- 无

#### P1

- 无

#### P2

- 无

#### P3（记录性；**不建议本批处理**）

- **P3-1 库侧去重只覆盖 3/10 条金标**（`same-remark` / `inner-duplicate` / `cross-type-ignored`，代表性选取合理），
  其余 7 条只走纯函数路径。库侧读取路径（日期/金额/方向/备注往返）已被这 3 条覆盖，故非缺陷；
  若后续希望全量库侧覆盖，属测试增强，需与"金标 id 变动即失败"的断言同步维护。
- **P3-2 `category_tree` 的覆盖方式与 Android 不同**（iOS 用 fixture + 溯源哈希，Android 直接消费 golden 分组）——
  两者锚定同一冻结源，记录性差异。
- **P3-3 `existingTransactions()` 为全表读取后在内存过滤**，而 Web `mark_duplicates` 在 SQL 侧按
  （日期 + 金额）过滤 —— **语义一致、性能特征不同**；个人账本规模下无实际影响，
  iOS-3（导入）处理大账单时可评估按需过滤。
- **P3-4 `LedgerDao.upsertUserRule` 返回 `Void`**（Android 返回 id），且 iOS 暂无 `userRules()` 读取接口 ——
  属 iOS-2 需要时再补的读取面，本批**未提前扩展**（记录）。

#### 需要领导决定

- 无。（是否进入 iOS-2 / 后续阶段属项目负责人决策。）

#### 独立验证

- 现场重算 Web 基准期望（in-memory 会话 + `mark_duplicates` / `delete_category`）与冻结金标逐条比对：10/10、7/7 一致。
- 三端源码逐项对照：Web `importing.mark_duplicates` / `_dup_remarks`、`category.delete_category`、
  `transaction._ensure_leaf`；Android `LedgerDao.deleteCategory` / `upsertUserRule` 公开 API 清单；
  iOS `DuplicateDetector` / `LedgerDao` 逐行阅读。
- 纯函数 vs 库侧一致性核对：真实 in-memory SQLite 写入→读回→去重的字段往返（日期/金额/方向/备注）与
  `LocalDate(iso:)`/`description` 往返稳定性。
- 1b 收口核对：逐一检查金标 12 个分组是否被 iOS 测试消费（11 个直接消费，599 条用例；`category_tree` 由 fixture+溯源覆盖）。
- 范围与冻结核对：本批 5 个新增文件；schema / migration / seed / models / catalog 的 diff 为空；
  规则资产字节级对照（Android vs iOS，116 条）；三道校验脚本全部通过。
- GitHub check-run（按 SHA）：`9f92a59` = success；`origin/master` = `9f92a59`；测试方法计数 34。
- **未能独立验证（如实标注）**：本机（Windows）**无 Swift 工具链** → 未编译、未运行 XCTest；
  Codemagic 日志正文未读取 → "34/34 实际执行"的**日志明细以汇报为准**（结论层面由 check-run 佐证）。

#### 最小修复

- 无（本批未发现需要修复的问题）。

#### 下一步

- **1b 第七批 PASS，建议接受**。
- **iOS-1 / 1b 可以正式收口**：1b 的全部金标分组已消费（599 条用例逐条相等，`category_tree` 由 fixture + 溯源覆盖），
  未发现阻塞问题。**是否进入 iOS-2 由项目负责人决定。**

---

## iOS-1 收口小结（2026-09-15）

- **1a（数据层骨架）**：Review 为 Conditional Pass，唯一条件 P2-1（本地优先接线）经 **Re-review 判定 CLOSED**（`f10cc8c`）；
  其后无新的 P0/P1。
- **1b（确定性核心，七批）**：**七批全部 PASS**（`bf59add`+`6cbbe09` / `300e76c` / `2e15c85` / `80b4f30` /
  `d6b4877` / `c57c61d` / `9f92a59`），累计消费金标 **599 条**用例，逐条与 Web 冻结基准比对，
  每批均经**现场重算**独立复核；未修改 Golden / BLIND / Baseline / 冻结资产 / 任务书。
- **公开的残余限制（如实保留）**：本机无 Swift 工具链 → Reviewer 始终**未编译、未运行 XCTest**，
  Swift/XCTest 结论以 Codemagic 的 GitHub check-run（按 commit SHA）为据；Codemagic 日志正文未归档读取，
  "N/N 实际执行"的逐条日志以执行者汇报为准。
- **各批 P3 记录项（均不阻塞）**：iOS-0 的 P2-2/P2-3/P2-4 保持开放；1b 各批的 P3 见对应条目
  （`\d`/超大整数等未覆盖口径差、1b 关键词覆盖判别力分布、`isValidAmount` 对布尔金额的表述、
  库侧去重覆盖 3/10、`category_tree` 覆盖方式差异、DAO 读取面待 iOS-2 补等）。

---

## iOS-2

### Review: 2026-09-15 · iOS-2A（`TransactionService.createTransaction` + `golden_manual.manual.create` 9 条）

- 基线：`ee105fd`（= `origin/master`）；本批 = `52d6d12`（主体）+ `ee105fd`（金标寻址修复）
- 任务书：`IOS-TASKBOOK.md` v1.1 §「iOS-2 · 手动记账 + 流水 + 个人余额」（本批只覆盖"新增"闭环，即 2A）
- 审查范围：`TransactionService.swift`（新增）、`LedgerDao.transaction(_:)`（新增读回）、
  `GoldenFixtures.swift`（新增子金标寻址）、`TransactionServiceTests.swift`（新增 5 条）；
  冻结金标 `crossend/import/golden_manual.json`、Web/Android 对端实现、CI 与冻结材料状态。
  **只读，未修改任何项目文件**（本文件除外）。
- 结论：**Pass**

#### 已确认（均为独立复算，未采信执行者汇报）

- **嵌套寻址正确（本批修复点）**：`golden_manual.json` 的实际结构为
  `{_meta, manual: {meal_category_path, create(9), update(4), list(5)}}`（我直接解析该文件确认），
  因此正确的寻址是 `manual.create`；`52d6d12` 按根级读取 `create` → CI 报"缺少分组 create"（**failure**），
  `ee105fd` 改为 `cases("create", in: "manual", from: manualGoldenPath)` → 读取 `manual.create` **正确** ✓。
  该寻址与 Android 对端**完全同构**：`golden("golden_manual.json").getJSONObject("manual").getJSONArray("create")` ✓。
  修复同时把根级 `cases(_:from:)` 重构为共用私有实现（`qualifiedName` 语义等价，错误文案更精确）✓。
- **金标溯源（现场重算）**：用生成器 `tests/self/stage6_import_export.py` 的 `build_manual_golden()` 现场重算 Web 基准 →
  **`manual.create` 9/9、`manual.update` 4/4、`manual.list` 5/5 与冻结金标逐条一致**
  （本次重算**未写任何文件**，脚本的写文件只在 `main()` 内、模块有 `__main__` 守卫）；
  `golden_manual.json` 当前哈希 `5005A7114A9B5514…` **与 `STAGE6-6.3-EVIDENCE.md` 记录的哈希一致** → **未被改动** ✓。
- **`createTransaction` 与 Web / Android 逐项对齐**（三端源码逐行对照）：
  ① `auto` 分支命中条件 —— Web `result["category_id"] and is_unclassified is False`＝iOS `if let hit = categoryId, !isUnclassified` ✓；
  ② `auto` 未命中 —— 必须有兜底类目，否则报错（文案与 Web 逐字相同："自动分类未命中，请补选类目或确认归'其他'"），
  兜底时来源记 `manual` ✓；
  ③ `manual` → 来源 `manual` ✓；④ `sourceOverride` 在①②之后覆盖 ✓；
  ⑤ 校验顺序 **分类/兜底 → 来源覆盖 → 类目必填 → 金额(整数分 > 0) → 叶子/kind → 入库**，与 Web 实测顺序一致
  （我用 Web 复算："amount=0 且无类目" → 抛的是**"必须选择叶子类目"**，证明类目检查先于金额检查 ✓）；
  ⑥ 叶子/kind 校验复用 `LedgerValidators.ensureLeaf`（＝ Web `_ensure_leaf`）✓；
  ⑦ `payMethod` 默认 `其他` ✓、`classification_source` 随记录落库 ✓。
- **能力复用充分、无重复实现**：分类直接调用 iOS-1 的 `Classify.classify` ✓；校验复用 `LedgerValidators` ✓；
  写入复用 `LedgerDao.insertTransaction` ✓；兜底叶子用 `CategoryCatalog.leafByName`（≡ Web `_fallback_leaf`，
  因"其他"/"其他收入"名称唯一，Web 的 kind 过滤为冗余条件）✓；**未复制任何 iOS-1 已有逻辑**。
- **9 条金标 + 4 个行为测试完整且未削弱**：金标用例数**硬断言 9**、逐条遍历；成功用例比对
  `category_path` + `source`（与 Android `createMatchesWeb` **同口径**）；失败用例要求"抛领域错误"，
  遇非领域错误一律 `XCTFail`（**比 Android 更严**：Android 仅断言 `isFailure`）；
  未知场景 id 抛错（不静默跳过）✓。
  4 个行为测试：`testCreatePersistsAllFields`（逐字段落库 + 时间戳一致 + 行数）、
  `testCreateRejectsInvalidInputsWithoutWriting`（6 类非法输入各自断言**具体错误类型**，并断言**零写入**）、
  `testAutoClassificationPersistsRuleCategoryAndSource`、`testFallbackLeafMatchesWeb` ✓。
- **未越界**：`git diff 9f92a59..ee105fd` 仅 4 个文件（`LedgerDao` +44 为**读回**用 `transaction(id)`、
  `TransactionService` +105、`GoldenFixtures` 寻址、`TransactionServiceTests` +272）；
  生产代码中**不存在** `updateTransaction` / `deleteTransaction` / 列表分页 / 余额 / 预算 / AI / UI ✓
  （`LedgerDao.transaction(id)` 与 Android 同名方法对位，仅服务"校验已落库行" ✓）。
- **未修改 golden / 冻结资产 / schema**：`golden_manual.json` 与 `golden.json` 的 diff **为空**、哈希一致 ✓；
  `LedgerSchema.swift` / `LedgerStore.swift` / `Categories.generated.swift` / `Models.swift` / `CategoryCatalog.swift`
  diff **全为空** ✓；`verify_frozen_assets.py` **23 通过 / 0 失败**、`generate_ios_contract.py --check` **OK**、
  `verify_schema_parity.py` **OK** ✓。
- **CI（GitHub check-run，按 commit SHA 独立取得）**：`52d6d12` → **failure**（金标寻址错误，如实保留）；
  `ee105fd` → **success**（2026-09-15T09:46:26Z → 09:50:57Z，Codemagic build `6aa9…`）；
  `origin/master` = `ee105fd` → **CI 结果对应最终代码** ✓。
- **测试数量**：XCTest 方法实测 34 + `TransactionServiceTests` **5** = **39**，与"39/39"一致 ✓。

#### P0

- 无

#### P1

- 无

#### P2

- 无

#### P3（记录性；**不建议本批处理**）

- **P3-1 失败用例只比较"抛错与否"**（与 Android 同口径）：金标里的中文错误文案未被使用，
  因此**同一用例内的校验顺序**无法被断言区分（顺序由源码对照 + Web 实测确认一致；
  各错误类型分别由 `testCreateRejectsInvalidInputsWithoutWriting` 覆盖）。属口径边界，非缺陷。
- **P3-2 余额联动未实现**（属 **iOS-2B**）：Android 6.8 的 create 会在**同一事务**内
  `BalanceService.applyDelta`（`dao.inTransaction`），Web 的 `create_transaction` 则**无**余额联动
  → iOS 2A 与 Web 一致、与 Android 6.8 尚差余额部分；2B 补时应同时引入事务包裹。
- **P3-3 子金标未纳入自动化哈希基线**：边界文档只收录主 `golden.json`，
  `golden_manual` / `golden_ask` / `golden_budget` / `golden_import` / `golden_report` **不在**
  `verify_frozen_assets.py` 的校验范围，iOS 侧 `FrozenAssetIntegrityTests` 只断言其**存在**
  （哈希分别记录在各自 `STAGE6-6.x-EVIDENCE.md`；本批实测 golden_manual 与 6.3 记录一致 ✓ 未漂移）。
  属**既有**覆盖边界（非本批引入）；2B/2C 将消费更多子金标，若要自动防漂移需把这些哈希纳入基线
  （改边界文档属冻结材料变更，**须先获批**）。
- **P3-4 `source_override` 的成员校验以类型替代**：Web 对非法字符串抛 `ValueError`，
  iOS 用类型化枚举使非法值**不可表示**（与 Android 相同）→ 行为等价，仅记录该等价性。

#### 需要领导决定

- 无。（是否进入 iOS-2B 属项目负责人决策；P3-3 若要做需先批准改边界文档，本轮不建议立项。）

#### 独立验证

- 直接解析 `golden_manual.json` 确认嵌套结构，并核对 Android 对端寻址（`getJSONObject("manual")`）。
- 现场重算 Web 基准（`build_manual_golden()`，纯内存）与冻结金标逐条比对：create 9/9、update 4/4、list 5/5。
- 三端源码逐行对照：Web `transaction.create_transaction` / `_ensure_leaf`、`importing._fallback_leaf`；
  Android `TransactionService.createTransaction` + `ManualEntryCrossEndTest.createMatchesWeb` 比较口径；
  iOS `TransactionService.createTransaction` / `LedgerDao.transaction(_:)`。
- 顺序实证：用 Web 复算"amount=0 且无类目"→ 抛"必须选择叶子类目"（证明类目先于金额）。
- 哈希核对：`golden_manual.json` 与 `golden.json` 当前哈希 vs 其记录值；5 个子金标在边界文档中的收录情况。
- 范围与冻结核对：本批 4 文件；schema / migration / seed / models / catalog diff 为空；
  生产代码无 update/delete/list/balance/AI/UI；三道校验脚本全部通过。
- GitHub check-run（按 SHA）：`52d6d12` = failure、`ee105fd` = success；`origin/master` = `ee105fd`；测试方法计数 39。
- **未能独立验证（如实标注）**：本机（Windows）**无 Swift 工具链** → 未编译、未运行 XCTest；
  Codemagic 日志正文未读取 → "39/39 实际执行"的**日志明细以汇报为准**（结论层面由 check-run 佐证）。

#### 最小修复

- 无（本批未发现需要修复的问题）。

#### 下一步

- **iOS-2A PASS，建议接受**；未发现阻塞问题，**可进入 iOS-2B**（是否进入由项目负责人决定）。

### Review: 2026-09-15 · iOS-2B（编辑/删除/列表/详情 + 余额联动）

- 基线：`3a58825`（= `origin/master`）；本批 = `027d339`（主体）+ `3a58825`（编译修复）
- 任务书：`IOS-TASKBOOK.md` v1.1 §「iOS-2 · 手动记账 + 流水 + 个人余额」
- 审查范围：`TransactionService.swift`（+178：`updateTransaction` / `deleteTransaction` / `listTransactions` / `getTransaction`）、
  `BalanceService.swift`（新增）、`LedgerDao.swift`（+231/−39：`inTransaction` / 更新 / 删除 / 分页列表 / 余额 / `userRules()` / 行映射重构）、
  `TransactionServiceTests.swift`（+193）、`BalanceServiceTests.swift`（新增 242）；
  冻结金标 `golden_manual` 的 `manual.update`(4) / `manual.list`(5)、Web/Android 对端、CI 与冻结材料。
  **只读，未修改任何项目文件**（本文件除外）。
- 结论：**Pass**

#### 已确认（均为独立复算，未采信执行者汇报）

- **金标溯源（现场重算）**：用生成器 `tests/self/stage6_import_export.py` 的 `build_manual_golden()` 现场重算 Web 基准 →
  **`manual.update` 4/4、`manual.list` 5/5 与冻结金标逐条一致**（重算**未写任何文件**，写文件只在 `main()` 内）；
  `golden_manual.json` 哈希 `5005A7114A9B5514…`、`golden.json` 哈希 `EEBB8E32…` **均与记录值一致** → **golden 未被修改** ✓。
- **`updateTransaction` 与 Web / Android 逐项对齐**（三端源码逐行对照）：
  ① 交易不存在 → 抛 `transactionNotFound`（Web "交易不存在" / Android `IllegalArgumentException`）✓；
  ② 金额校验（整数分 > 0）紧随其后 ✓（与 Web/Android 同序）；
  ③ `manual`（默认）**不重分类**：`categoryId` 未传或与现有相同 → 类目与来源**保持原样** ✓；
  ④ `manual` 且传入**不同**类目 → `ensureLeaf` 校验 → 采用新类目、来源记 `manual` ✓；
  ⑤ **防误学**：仅当原来源 ∈ {`builtin_rule`,`user_rule`} **且**类目确实被改 **且** 能从**原备注**
  （`transaction.remark`，此时尚未被覆盖）识别商户 → `upsertUserRule(token, newCategoryId)` ✓
  —— 与任务书四类"不学习"情形逐条一致（纯 manual 不学 / 识别不到不学 / 类目未变不学 / auto 未命中不学）✓；
  ⑥ `auto`（明确重跑）：命中则更新类目与来源，**未命中保留原分类与来源** ✓（与 Web 注释口径相同）；
  ⑦ **收支类型不可编辑**：接口无 `txType` 参数，`classify` 与差额计算均取**行内既有类型** ✓；
  ⑧ 其余字段（金额/日期/备注/支付方式）一律更新 ✓、`updated_at` 刷新 ✓。
- **`deleteTransaction` 正确撤销余额**：不存在 → 返回 `false` 且**不改动余额** ✓；存在 → 同一事务内删除
  + `-signedCents(原类型, 原金额)` 撤销 ✓；返回值与 Web `delete_transaction` 的 `True/False` 语义一致 ✓。
- **`listTransactions` 与跨端口径一致**：日期**闭区间**（`tx_date >= ?` / `<= ?`）、类目/类型筛选、
  `ORDER BY tx_date DESC, id DESC`、`LIMIT ? OFFSET ?`、`pages = max(1, ceil(total/pageSize))`、
  页码收敛 `min(max(page,1), pages)` —— 与 Web `list_transactions` **逐句同构** ✓；行映射复用同一
  `transactionRecord(from:)`（10 列同序）✓，非法枚举/日期**抛错不回落默认值** ✓。
- **`BalanceService` 与 Android 逐行一致**（Web **无**该功能 ✓ 注释如实标注，无金标基线）：
  未设置 = `nil`（不是 0）✓；**未设置时 `applyDelta` 不做任何事并返回 false** ✓；
  收入为正、支出为负 ✓；删除撤销 ✓；编辑按**差额** `signed(新) − signed(旧)` ✓；允许手动改成 0/负数 ✓；
  金额整数分、复用冻结 `AmountParser`（三位小数/非法字符拒绝、不静默舍入）✓。
- **同一 SQLite 事务 + 完整回滚（专项核对）**：`create`/`update`/`delete` 的**交易写入 + UserRule 写入 + 余额联动**
  全部包在 `dao.inTransaction { … }` 内 ✓（与 Android `dao.inTransaction` 同构；`inTransaction` 为 BEGIN/COMMIT，
  异常 → ROLLBACK 并抛出原错误 ✓）。测试侧有直接证据：事务内插入后抛错 → **交易行与余额双双回滚** ✓；
  编辑失败（kind 不一致）→ 交易与余额**均不变** ✓。
  （说明：Web 的 `upsert_user_rule` 自带 commit，故 Web 侧"学习与交易更新"非单事务——该已知 P2 记录于 Stage 1；
  iOS 与 Android 均为**单事务**，属更强保证，不构成偏离 ✓。）
- **复用充分、无重复实现**：`update/delete/list` 全部经 iOS-1 的 `LedgerDao` 原语 + `LedgerValidators.ensureLeaf`
  + `Classify.classify`/`detectMerchant` + `AmountParser` ✓；未重写分类、校验或解析逻辑 ✓。
- **未越界**：生产源码中**无** UI/SwiftUI、预算功能、AI/网关、导入、导出/恢复代码
  （唯一含 "Budget" 的命中是 `LedgerSchema.createBudgets` —— 冻结 v4 DDL 的一部分，非本批新增）✓；
  `LedgerSchema` / `LedgerStore` / `Models` / `Categories.generated` / `CategoryCatalog` 的 diff **全为空** ✓；
  `verify_frozen_assets.py` **23 通过 / 0 失败**、`generate_ios_contract.py --check` **OK**、`verify_schema_parity.py` **OK** ✓。
- **CI（GitHub check-run，按 commit SHA 独立取得）**：`027d339` → **failure**（`TransactionServiceError`
  新增枚举后测试 `switch` 非穷尽 → 编译错，如实保留）；`3a58825` → **success**
  （2026-09-15T11:18:38Z → 11:21:30Z）；`origin/master` = `3a58825` → **CI 结果对应最终代码** ✓。
- **测试数量**：实测 45 + `TransactionServiceTests` **7** + `BalanceServiceTests` **11** → 合计 **52**，与"52/52"一致 ✓。
  `BalanceServiceTests` 覆盖 11 项（未设置不联动 / 手动设置 / 收支方向 / 删除撤销 / 编辑差额 /
  类型不可编辑 / 手动修正后继续 / 零与负余额 / 解析口径 / **重启保持（真实文件库）** / **事务回滚原子性**）✓。

#### P0

- 无

#### P1

- 无

#### P2

- 无

#### P3（记录性；**不建议本批处理**）

- **P3-1 两条金标用例对"重跑/不重跑"判别力有限**：`edit_auto_reclassifies`（编辑前后备注与规则相同 → 结果必然相同）与
  `edit_amount_only_keeps_source`（备注未变）**无法区分**实现是否真的"manual 不重跑分类"；
  该口径（"即使改了备注也不重分类"）目前**无金标用例覆盖**（**Android 同口径、同一金标，属共享覆盖边界**）。
  其余三条判别力充分：`edit_manual_change_learns`（改类目 → manual + 写入 UserRule）、
  `edit_auto_miss_keeps`（auto 未命中保留原类目**与原来源**）、来源不被改写 ✓。
  建议（不改冻结金标）：由 iOS 侧补一条**行为测试**（manual + 改备注 → 类目/来源不变）。
- **P3-2 列表的两处口径未被用例覆盖**：①排序次级键 `id DESC`（金标 4 行日期互不相同，不构成并列）；
  ②页码越界收敛（`page_2` 在范围内）。**与 Android 同口径**缺口；同样建议以行为测试补（不改金标）。
- **P3-3 余额联动的边界（记录）**：导入**不联动**余额（iOS 尚无导入，与 Android `ImportService` 直插口径一致）✓；
  iOS-8 的导出/恢复余额属后续阶段，本批**未提前实现** ✓。
- **P3-4 `updateTransaction` 忽略 `dao.updateTransaction` 的返回值**（是否真的改到行）——单连接应用下不可达
  （无并发写者），与 Android 同构 ✓；防御性记录。
- **P3-5 `BalanceService.parseInput` 的文档称"允许前导零"，但 `"00"` 会被拒绝**
  （`AmountParser` 拒绝非正数，特殊分支只列了 `"0"/"0.0"/"0.00"`；`"01"` 等非零值正常）——
  与 Android **逐字同源**的实现，属共享口径边界，记录。

#### 需要领导决定

- 无。（是否进入 iOS-2C 属项目负责人决策；P3-1/P3-2 若要补覆盖，走**行为测试**即可，无需改冻结金标。）

#### 独立验证

- 现场重算 Web 基准（`build_manual_golden()`，纯内存）与冻结金标逐条比对：update 4/4、list 5/5；create 9/9 复算亦保持。
- 三端源码逐项对照：Web `update_transaction` / `delete_transaction` / `list_transactions`；
  Android `TransactionService.updateTransaction` / `deleteTransaction` / `listTransactions`、
  `BalanceService.kt`、`ManualEntryCrossEndTest.updateMatchesWeb` / `listAndFilterMatchWeb`（比较字段集合与 iOS 一致 ✓，
  iOS 对 user_rule 采用**有序整表**比较，比 Android 的按键查找**更严** ✓）；iOS 逐行阅读。
- 事务与回滚：阅读 `LedgerDao.inTransaction`（BEGIN/COMMIT/ROLLBACK）并核对创建/编辑/删除三处调用点；
  结合 `BalanceServiceTests.testFailedWriteRollsBackAtomically` 的两条回滚断言。
- 页面收敛公式与 Web 同构核对（`max(1, ceil)` + `min(max(page,1), pages)`）。
- 范围与冻结核对：schema/migration/seed/models/catalog diff 为空；生产代码无 UI/预算/AI/导入/导出；
  两个 golden 哈希与记录一致；三道校验脚本全部通过。
- GitHub check-run（按 SHA）：`027d339` = failure、`3a58825` = success；`origin/master` = `3a58825`；测试方法计数 52。
- **未能独立验证（如实标注）**：本机（Windows）**无 Swift 工具链** → 未编译、未运行 XCTest；
  Codemagic 日志正文未读取 → "52/52 实际执行"的**日志明细以汇报为准**（结论层面由 check-run 佐证）。

#### 最小修复

- 无（本批未发现需要修复的问题）。

#### 下一步

- **iOS-2B PASS，建议接受**；未发现阻塞问题，**可进入 iOS-2C**（是否进入由项目负责人决定）。

### Review: 2026-09-15 · iOS-2C（余额闭环收口：`clearBalance` + 5 条用例）

- 基线：`9ab26e8`（= `origin/master`，本批仅此一个 commit）
- 任务书：`IOS-TASKBOOK.md` v1.1 §「iOS-2 · 手动记账 + 流水 + 个人余额」（余额部分收口）
- 审查范围：`LedgerDao.clearBalance()`（新增）、`BalanceServiceTests.swift`（+5 条用例）、
  与 Android 余额 API 面的全量对照、2B 已交付联动行为的回归核对、CI 与冻结材料。
  **只读，未修改任何项目文件**（本文件除外）。
- 结论：**Pass**

#### 已确认（均为独立复算，未采信执行者汇报）

- **余额 API 面已与 Android 全量对齐（逐项对照）**：
  | 能力 | Android | iOS | 一致 |
  |---|---|---|---|
  | `currentCents` | `dao.balanceCents()` | 同 | ✓ |
  | `isConfigured` | `balanceCents() != null` | 同 | ✓ |
  | `setManual` | `dao.setBalanceCents` | 同 | ✓ |
  | `applyDelta` | 未设置 → false 且不写 | 同 | ✓ |
  | `signedCents` | 收入 +、支出 − | 同 | ✓ |
  | `deltaForEdit` | `signed(新) − signed(旧)` | 同 | ✓ |
  | `parseInput` | 复用 `AmountParser`，允许 0/负号 | 同 | ✓ |
  | `LedgerDao.balanceCents` | 按 `BALANCE_ROW_ID` 查询，无行 → `null` | 同（`id = "current"`） | ✓ |
  | `LedgerDao.setBalanceCents` | `INSERT OR REPLACE`（单行） | 同 | ✓ |
  | `LedgerDao.clearBalance` | `delete(...) > 0` 返回 Boolean | 同（`DELETE` + `sqlite3_changes > 0`） | ✓ |
  即 BalanceService 7 个方法 + DAO 3 个方法 **全部覆盖** ✓（`clearBalance` 在 Android 亦只在 DAO 层，无 Service 包装 ✓ 同构）。
- **`clearBalance` 语义正确（本批重点）**：删除单行 → `balanceCents()` 返回 **nil（未设置）而不是 0** ✓；
  返回值 = **是否真的删除了行**（与 Android `db.delete(...) > 0` 同义）✓；**幂等**：无行时再清空返回 `false` 且状态不变 ✓；
  清空后继续记账 → `applyDelta` 见 nil 直接返回 false、**不写行** → 仍保持 nil ✓（代码路径 + 用例双重确认）。
- **2B 的联动行为未被本批改动且经回归核对**：本批**未修改** `TransactionService` / `BalanceService`
  （diff 仅 `LedgerDao.swift` + 测试），收入 + / 支出 − / 编辑按差额 / 删除撤销 四条口径保持 ✓；
  **未设置时始终保持 nil**：新增用例覆盖"未设置下新增、编辑、删除均不得物化余额" ✓（此前 2B 只覆盖了新增）。
- **事务原子性保持不变**：`create` / `update`（含学习路径）/ `delete` 三处仍是
  `dao.inTransaction { 交易写入 → UserRule 写入 → 余额联动 }` ✓；新增用例
  `testLearningEditAdjustsBalanceAndWritesUserRuleInSameTransaction` 在同一次调用内验证了
  **类目改写 + 来源 manual + UserRule 落库 + 差额只扣一次**（-2000）✓。
- **新增 5 条用例确为业务语义级（非实现细节）**：
  ① `testClearBalanceReturnsToUnsetStateInsteadOfZero`（清空→nil 非 0、未设置下继续记账仍 nil、二次清空 false）；
  ② `testEditAndDeleteNeverMaterializeBalanceWhenUnset`；
  ③ `testFailedCreateDoesNotChangeBalance`（金额非法 / auto 未命中无兜底 / kind 不一致三类失败 → 余额与交易均不变）；
  ④ `testLearningEditAdjustsBalanceAndWritesUserRuleInSameTransaction`；
  ⑤ `testBalanceReconcilesBackToManualValueAfterFullLifecycle`（增/删/改全生命周期后回到手动设定值，且交易清空）。
  均为**可观察行为与不变量**断言，未绑定私有实现细节 ✓。
- **未修改 golden / schema / migration / seed / 冻结资产**：本批仅 2 个文件（+119 / −0）；
  `golden_manual.json`（`5005A7114A9B5514…`）与 `golden.json`（`EEBB8E32…`）哈希**与记录值一致** ✓；
  无 schema/migration/seed/models/catalog 改动 ✓；`verify_frozen_assets.py` **23 通过 / 0 失败**、
  `generate_ios_contract.py --check` **OK**、`verify_schema_parity.py` **OK** ✓。
- **未越界**：生产源码无 UI/SwiftUI、预算服务、AI/Gateway、导入、**导出/恢复**（iOS-8 范围）✓
  （唯一命中为 `BuiltinRule.swift` 中指向 `classify.py` 的**注释**）✓；`clearBalance` 是余额 DAO 原语
  （与 Android 同名同语义），**不属于** iOS-8 的"导出/恢复余额" ✓。
- **CI（GitHub check-run，按 commit SHA 独立取得）**：`9ab26e8` → workflow
  「Bookkeeper iOS · Core build + tests (no signing)」**success**（2026-09-15T11:49:09Z → 11:52:03Z），
  其 `details_url` = `…/build/6aa930b58e4cc12b04d9412c` —— **与执行者/领导给出的 buildId 完全一致** ✓；
  该 workflow 的步骤为 Toolchain / **Frozen assets** / **Generated contracts** / **Schema parity** /
  **Core build + tests** / App(SwiftUI，无 Xcode 工程时 SKIPPED，iOS-0 已记录)，
  工作流级 success ⇒ 已执行的各步骤（含冻结资产、生成物、schema parity、构建与测试）均通过 ✓；
  `origin/master` = `9ab26e8` → **CI 结果对应最终代码** ✓。
- **测试数量**：实测 45 + 7 + `BalanceServiceTests` **16** = **57**，与"57/57"一致 ✓。

#### P0

- 无

#### P1

- 无

#### P2

- 无

#### P3（记录性；**不建议本批处理**）

- **P3-1 学习路径的"事务内失败"未直接注入用例**：`testFailedWriteRollsBackAtomically` 覆盖的是
  "事务内插入 + 余额联动后抛错 → 整体回滚"，而编辑路径的失败用例是在 `inTransaction` **之前**（校验阶段）失败。
  回滚机制本身已被前者证明（同一 `inTransaction` 实现），属覆盖边界，非缺陷。
- **P3-2 未设置余额时 `applyDelta` 静默返回 false（不抛错）**：与 Android 一致的设计（"不猜基数"），
  调用方若需区分"未设置"应使用 `isConfigured` ✓；记录。
- **P3-3 沿用的既有覆盖边界（保持 deferred）**：2B 记录的 `manual.update` 中"manual 即使改备注也不重分类"、
  列表 `id DESC` 次级排序与页码越界收敛无金标用例（**与 Android 共享**同一金标口径）——
  若补，走**行为测试**即可，无需改冻结金标。

#### 需要领导决定

- 无。（是否进入下一阶段属项目负责人决策。）

#### 独立验证

- 逐项对照 Android `BalanceService.kt`（7 个方法）与 `LedgerDao` 的 `balanceCents` / `setBalanceCents` / `clearBalance`
  实现，与 iOS 对应实现逐句比较（含返回值语义、单行 id、INSERT OR REPLACE、DELETE + changes）。
- 逐行阅读 `9ab26e8` 全量 diff（仅 2 文件）与 5 条新增用例；核对 2B 的 `TransactionService` / `BalanceService` **未被改动**。
- 回归核对：`create` / `update`（含学习路径）/ `delete` 三处 `inTransaction` 调用点未变。
- 范围与冻结核对：schema/migration/seed/models/catalog 无改动；两个 golden 哈希与记录一致；
  三道校验脚本全部通过；生产源码无 UI/预算/AI/导入/导出。
- GitHub check-run（按 SHA）：`9ab26e8` = success，`details_url` 的 buildId 与领导给出的一致；`origin/master` = `9ab26e8`；
  测试方法计数 57；`codemagic.yaml` 步骤清单核对（含冻结资产 / 生成物 / schema parity 三步）。
- **未能独立验证（如实标注）**：本机（Windows）**无 Swift 工具链** → 未编译、未运行 XCTest；
  Codemagic **各步骤的日志正文**未读取（需鉴权）→ "各步骤 success" 系由**工作流级 check-run success**
  与该 workflow 的步骤清单推定，**逐步骤明细以汇报为准**。

#### 最小修复

- 无（本批未发现需要修复的问题）。

#### 下一步

- **iOS-2C PASS**：**iOS-2C 可以关闭**；未发现阻塞问题，**可进入下一阶段**（是否进入由项目负责人决定）。

### Review: 2026-09-15 · iOS-3（SwiftUI UI 用户操作层）

- 基线：`52c1faf`（= `origin/master`）；本批 = `2a3099a`（UI 主体）+ `7ed1418`（CI 模拟器挑选）+ `4e4f8e8`（编译修复）+ `52c1faf`（测试修复）
- 任务书：`IOS-TASKBOOK.md` v1.1 §「iOS-2 · 手动记账 + 流水 + 个人余额」的 **UI 层交付**（Core 已在 iOS-2A/2B/2C 交付）
- 审查范围：`ios/BookkeeperApp/**`（App 目标、4 个 ViewModel、5 个 View、Xcode 工程与共享 scheme、App 单测）、
  `codemagic.yaml` 的 App 步骤、`ios/tools/generate_xcodeproj.py`、`ios/tools/pick_simulator.py`、
  Core 复用关系、范围与冻结材料、CI。**只读，未修改任何项目文件**（本文件除外）。
- 结论：**Conditional Pass**（1 条 P1 需最小修复）

#### 已确认（均为独立核对，未采信执行者汇报）

- **UI 正确接入 Core，无重复实现**：App 层**不出现**任何直接 SQL（`sqlite3` / `SELECT` / `INSERT`…）、
  不直接调用分类引擎（`Classify`）、不自行解析金额（仅经 `AmountInputMapper` → 冻结 `AmountParser`）✓；
  写操作全部经 `TransactionService`（create/update/delete/list/get）与 `BalanceService` ✓；
  类目与规则来自 `LedgerDao.catalog()` / `BuiltinRuleRepository` ✓；`AppEnvironment` 只做"开库 + 装配" ✓。
- **用户闭环完整**：**记账**（输入 → 金额校验 → 手动/自动分类 → 保存 → `StateBanner` 反馈 → 表单重置）✓；
  **流水**（列表 → 分页（上/下一页 + 页码显示）→ 空态 → 详情 → 编辑/删除）✓；
  **余额**（首页读取，未设置显示"未设置"→ 调整 sheet 保存 → 清除回到未设置）✓；
  **首页**（余额、本月收入/支出、最近流水、刷新按钮）✓。
- **业务语义未被 UI 绕过**：金额校验走冻结 `AmountParser` ✓；收支类型在编辑页**不可改**（VM 无 `txType` 入口）✓；
  类目选择器**只列与方向匹配的二级叶子**（切方向自动清空不合法选择）✓；auto/manual 为显式选项 ✓；
  auto 未命中 + "归其他"兜底开关对应 Core 的 `fallbackCategoryId` ✓；编辑默认 `manual` 且传原类目 → Core 保持原分类 ✓；
  改类目 → Core 记 `manual` + 写 UserRule ✓（用例验证）；删除 → Core 撤销余额 ✓（用例验证）；
  未设置余额保持 `nil`（首页显示"未设置"，`setBalance`/`clearBalance` 分别走 `setManual`/`clearBalance`）✓。
- **底部 IA 未被擅改**：`RootView` 为 **月报｜流水｜记｜预算｜导入账单** ✓；「预算」「导入账单」是
  `PlaceholderView`（明确标注属后续阶段、**不造假数据、不提前实现业务**）✓。
- **ViewModel 状态与生命周期**：统一 `ViewState`（idle/loading/loaded/empty/failure/success）✓；
  错误文案经 `ErrorPresenter` 映射领域错误（未知错误原样展示便于排查）✓；金额/日期映射集中在
  `AmountInputMapper` / `DateMapper` ✓；列表删除后 `load(showLoading:false)` 刷新当前页、页码越界由 Core 收敛 ✓；
  VM 均为 `@MainActor`、StateObject 持有、`.onAppear` 加载 ✓，未见明显异步竞态。
- **Xcode 工程与可重复性（独立实测）**：App 目标 `Bookkeeper` + 单测目标 `BookkeeperTests`
  （`TEST_HOST`/`BUNDLE_LOADER` 指向 App，属 App 宿主单测）✓；本地包依赖
  `XCLocalSwiftPackageReference "../BookkeeperCore"` ✓；共享 scheme 同时包含两个目标的
  Build/Test 条目（`TestableReference skipped="NO"`）✓。
  **我独立重跑了生成器的 `build()`（不写文件；模块有 `__main__` 守卫）→ 生成的 `project.pbxproj` 与
  `Bookkeeper.xcscheme` 与仓库已提交内容逐字节相同** ✓（UUID 由 `md5(parts)` 确定性推导、文件列表 `sorted` ✓ 无随机/时间依赖）→ 可重复 ✓。
- **`pick_simulator.py` 只解决 CI 环境差异**：运行时从 `simctl` 取"最新可用 iPhone"的 UDID 传给
  `xcodebuild -destination` ✓，**不改动任何产品行为**（不涉及 App 逻辑、Core、数据）✓；
  并把候选列表打到 stderr 便于排查 ✓。
- **测试为业务语义级**：App 单测 **15** 条（Mapper 4 + ViewModel 11），断言均落在
  **已落库状态**（经 `environment.dao` 读回记录 / `userRules()` / `currentCents()`）与用户可见状态上，
  而非 VM 私有实现细节 ✓。
- **`52c1faf` 的测试修复合理**：`ORDER BY tx_date DESC, id DESC` 在**同日期**下由随机 UUID 决定次序，
  原测试假设"列表第一条是刚写入的"不成立；修复改为**按备注定位该行** ✓ ——
  **产品排序口径完全未改**（与 Web/Android 一致），只是消除了测试对未定义次序的依赖 ✓。
- **未修改 Core / schema / migration / seed / 冻结资产**：本批 App 目录外仅 `codemagic.yaml` 与 2 个
  `ios/tools/*.py` ✓；`ios/BookkeeperCore/` **零改动**（无新增 Core 规则）✓；
  `verify_frozen_assets.py` **23 通过 / 0 失败**、`generate_ios_contract.py --check` **OK**、
  `verify_schema_parity.py` **OK** ✓。
- **未越界**：App 层无 AI / Gateway / URLSession / 预算业务 / 账单导入 / 云同步 / 账号 / 导出恢复
  （唯一 "budget" 命中是 IA 的 tab 枚举与 tag）✓。
- **CI（GitHub check-run，按 commit SHA 独立取得）**：`2a3099a` / `7ed1418` / `4e4f8e8` 均 **failure**（如实保留）；
  **`52c1faf` → success**（2026-09-15T12:59:43Z → 13:11:28Z，Codemagic build `6aa9413f2c…`）；
  `origin/master` = `52c1faf` ✓。
  **App 步骤确为真实 `xcodebuild test` 而非 SKIPPED**：脚本为 `set -e` + `if [ ! -d "$CM_BUILD_DIR/$IOS_PROJECT" ]` 判空
  → 而 `ios/BookkeeperApp/Bookkeeper.xcodeproj` **已入库** ⇒ 该跳过分支在 CI 中**不可达** ⇒ App 步骤必然执行
  `xcodebuild … test`，其失败会使 workflow 失败 ⇒ 本次 success 意味着**模拟器测试真实执行并通过** ✓。
  测试数量：Core **57**、App **15** ✓（与"57/57 + 15/15"一致）。

#### P0

- 无

#### P1

- **P1-1 App 层分类调用未传 UserRule（学习到的规则不会被应用）**：
  `EntryViewModel.swift:70` 与 `TransactionDetailViewModel.swift:83` 两处 `createTransaction` / `updateTransaction`
  调用均硬编码 `userRules: []`；App 内**没有任何地方**把 `dao.userRules()` 映射为 `UserRuleMatch`（全仓 grep 确认）。
  后果：用户在编辑中"改类目"后 Core 会写入 UserRule ✓，但**之后自动分类永远拿到空规则表** →
  同一条"美团外卖"仍按内置规则归 `餐饮·外卖`，而**同一数据库在 Android 上会按 user_rule 优先**归用户改过的类目
  （`ManualEntryActivity.kt:119` / `ImportActivity` 均为 `dao.userRules().map { UserRuleMatch(...) }`）。
  这使**冻结的"user_rule > builtin_rule"优先级与 1.4 学习闭环在 App 内失效**，构成**跨端语义偏离**（用户可见）。
最小修复：两个 ViewModel 传入 `try environment.dao.userRules().map { UserRuleMatch(merchantToken: $0.merchantToken, categoryId: $0.categoryId) }`
  （或在 `AppEnvironment` 暴露该映射）；并补一条 App 用例：先经编辑学习一条规则 → 再次 auto 新增同商户 → 断言命中 `user_rule` 与学习后的类目。

#### P2

- **P2-1 流水筛选 UI 只暴露"收支"**：`LedgerListViewModel` 支持 `filterStart` / `filterEnd` / `filterCategoryId`，
  Core 亦支持（日期闭区间 / 类目 / 类型），但 `LedgerListView` 只提供"收支"选择器 → 日期区间与类目筛选**在界面上不可用**
  （VM 与 Core 能力未被 UI 暴露；非语义绕过，属交付完整性）。任务书 iOS-2 的列表口径含三项筛选，
  建议本轮补齐（照现有 picker 增加日期区间与类目选择器），或由领导明确顺延。

#### P3（记录性；**不建议本批处理**）

- **P3-1 首页"本月收入/支出"由 VM 在 UI 层求和**：取 `listTransactions(pageSize: 1000)` 后自行累加
  （iOS 尚无 ReportService，属**临时口径**；与"报表数字只来自确定性计算层"的纪律有张力），且
  **1000 行是静默上限**（单月超过 1000 笔会少算）。建议 iOS-5/6 落地 ReportService 后改为调用它，
  或至少在 `total > items.count` 时提示/断言。
- **P3-2 `DateMapper` 固定用 UTC 日历**做 `Date ↔ LocalDate` 双向换算，而 `DatePicker` 在设备**本地时区**
  解释日期 → 对 **UTC 负偏移**时区存在"选择器显示日 / 回填日错一天"的风险（UTC+ 时区与中国区不受影响）。
  **未能执行验证**（本机无 macOS/模拟器），建议内测前用一台非 UTC 设备实测，或把日历改为当前时区。
- **P3-3 工程生成器缺少 CI 校验**：生成器可重复性我已实测通过（逐字节一致），但 CI 没有
  "重新生成后与仓库比对"的步骤 → 若新增源文件忘记重新生成，可能**静默漏编**。建议加一个
  `generate_xcodeproj.py --check` 式步骤（与 `generate_ios_contract.py --check` 同规格）。
- **P3-4 跨 Tab 刷新依赖 `.onAppear` + 首页手动"刷新"**：记账后切到流水/首页会重新加载 ✓，
  但没有共享的失效机制；如遇 onAppear 不触发的情形，需手动刷新。记录性。
- **P3-5 本批 CI 失败历史（如实保留）**：`2a3099a`、`7ed1418`、`4e4f8e8` 三次 failure
  （编译错 → 模拟器名 → 同日期排序假设），`52c1faf` 达成 success。

#### 需要领导决定

- P2-1（流水筛选是否本轮补齐或明确顺延）属范围安排，请领导裁决；P1-1 属**必须最小修复**项，不需要裁决。

#### 独立验证

- 逐文件阅读 App 层全部 15 个 Swift 文件（ViewModel / View / Environment）与 2 个测试文件；核对 Core 调用点。
- 全仓 grep：App 层无直连 SQL / 分类引擎 / 金额解析；`userRules` 仅出现在 2 处且均为 `[]`（对照 Android 的
  `dao.userRules().map { UserRuleMatch(...) }` 三处调用点）。
- **独立重跑工程生成器的 `build()`**（不写文件）→ 与已提交 `project.pbxproj` / `Bookkeeper.xcscheme` **逐字节相同**。
- 校对 `codemagic.yaml` App 步骤脚本与仓库中工程目录的存在性 ⇒ 断言 SKIPPED 分支不可达。
- 范围与冻结核对：Core 零改动；三道校验脚本全部通过；App 层无 AI/预算/导入/同步/导出。
- GitHub check-run（按 SHA）：`2a3099a`/`7ed1418`/`4e4f8e8` = failure、`52c1faf` = success；`origin/master` = `52c1faf`；
  测试方法计数 Core 57 / App 15。
- **未能独立验证（如实标注）**：本机（Windows）**无 Swift/Xcode** → 未编译、未运行 Core 与 App 测试、未跑模拟器；
  **Codemagic 各步骤日志正文未读取**（需鉴权）→ "Core 57/57 与 App 15/15 实际执行"的逐条明细以汇报为准
  （结论层面由 workflow success + 计数 + 上述可达性论证共同支撑）。

#### 最小修复

- **P1-1**：两处 `userRules: []` 改为从 `dao.userRules()` 映射（对齐 Android），并补一条"学习 → 再分类命中 user_rule"的用例。
- P2-1 / P3-* 由领导决定是否本轮处理或顺延。

#### 下一步

- **iOS-3 结论：Conditional Pass**。完成 P1-1 最小修复（并复审）后，**iOS-3 可以关闭**；
  下一阶段建议按任务书顺序推进 **iOS-4（AI 记账双模式）**，并把 P2-1（流水筛选 UI 补齐）与 P3-3（工程生成物 CI 校验）
  作为小尾巴一并处理或由领导明确顺延。

### Re-review: 2026-09-16 · iOS-3 修复复核（`2c0f7b5`：P1-1 + P2-1）

- 复核基线：`2c0f7b5`（= `origin/master`）；对照上一轮结论 `Conditional Pass`（原 Review 见上，**保留不覆盖**）
- 复核范围：上轮所列 **P1-1（UserRule 未接线）** 与 **P2-1（流水筛选 UI 未暴露）** 两项，
  以及本批是否越界 / 是否改动 Core 与冻结材料。**只读，未修改任何项目文件**（本文件除外）。
- 结论：**Pass —— 原 P1-1、P2-1 均已关闭**

#### 已确认（独立核对）

- **P1-1 CLOSED**：`AppEnvironment.userRuleMatches()` 新方法把 `dao.userRules()` 映射为
  `UserRuleMatch(merchantToken:categoryId:)` —— 与 Android `dao.userRules().map { UserRuleMatch(it.merchantToken, it.categoryId) }`
  **一一对应**（含 `userRules()` 的 `created_at ASC` 同序）✓；
  `EntryViewModel`（create）与 `TransactionDetailViewModel`（update）两处均已改为传入该结果 ✓；
  **生产代码中已无 `userRules: []`**（全仓 grep 仅剩 `userRules: userRules` 两处）✓；
  App 层**未重复实现** user_rule 的匹配/优先级逻辑（只是 DTO 映射，`user_rule > builtin_rule` 仍在 Core `Classify`）✓；
  取数与写入同在 `do/catch` 内，DB 读失败会经 `ErrorPresenter` 呈现 ✓。
- **UserRule 闭环为真实通路，非 fixture 假造**：App 测试目标内**不存在** `Mock`/`Stub`/`Fake`/fixture（grep 确认），
  测试经 `AppEnvironment.inMemory()` → **真实 `LedgerStore`（真实 schema/外键/seed）** → 真实 ViewModel →
  `TransactionService` → `Classify` → `LedgerDao` → SQLite，并**从库中读回**结果断言 ✓；
  新用例 `testUserRuleLearnedFromCorrectionIsUsedByAutoEntry` 走的就是这条端到端路径：
  ① auto 记"美团外卖" → 断言行内类目 `餐饮·外卖`、来源 `builtin_rule`；
  ② 经**详情页 ViewModel** 改类目 → 断言 `userRules()` 出现 `美团→餐饮·三餐`；
  ③ 再 auto 记"美团外卖 晚餐" → 断言行内来源 **`userRule`**、类目为**学习后的** `餐饮·三餐` ✓。
  **失败敏感性**：若把修复回退成 `userRules: []`，第 ③ 步会退回 `builtin_rule`/`餐饮·外卖` → 断言失败 ✓（真能拦住该缺陷）。
- **P2-1 CLOSED**：`LedgerListView` 新增**类目选择器**（`LeafCategoryPicker` + `noneLabel: "全部类目"` → `model.filterCategoryId`）
  与**日期区间**（开关 + 开始/结束 `DatePicker` → `model.filterStart/filterEnd`，关闭时不传日期条件 = 保持"无筛选"语义）✓；
  「应用」把区间写回后调 `model.applyFilters()`（→ 第 1 页重新查询）✓，「清除」重置开关并调 `model.clearFilters()` ✓；
  日期**经既有 `DateMapper`**（`DateMapper.date(from:)` 初值、VM 内 `filterStart.map(DateMapper.localDate(from:))` → Core）✓；
  条件最终全部交给 **Core `listTransactions`**（闭区间 + 类目 + 类型）✓；
  **未修改排序/分页/Core 语义**（本批未触碰 `LedgerListViewModel` 的查询与分页逻辑，Core 零改动 ✓）。
  新用例 `testLedgerListDateRangeAndCategoryFilters` 验证：无筛选 4 条 → 日期闭区间 3/2–3/3 得 2 条且**仍为 `tx_date DESC`**
  （`["三餐C","外卖B"]`）→ 类目筛选 2 条 → 与收支叠加得 0 条 → 清除后回到 4 条 ✓。
- **范围**：本批仅 6 个 App 文件（`AppEnvironment` / `Components` / `LedgerListView` / 两个 ViewModel / 测试）；
  `ios/BookkeeperCore/`、`codemagic.yaml`、golden、schema/migration/seed **零改动** ✓；
  **未越界** AI/Gateway、预算、导入、导出/恢复 ✓；上轮 P3 项所在文件（`ViewState` / `HomeViewModel` / 工程生成器）**未被本批触碰** ✓，
  故 P3 项**保持 deferred** ✓；`verify_frozen_assets.py` 23/0/0、`generate_ios_contract.py --check` OK、
  `verify_schema_parity.py` OK ✓。
- **CI（GitHub check-run，按 commit SHA 独立取得）**：`2c0f7b5` → **success**
  （2026-09-16T01:35:43Z → 01:39:09Z），`details_url` 的 buildId = **`6aa9f26fc3b4980c7a76b3b2`**，
  **与领导给出的 buildId 完全一致** ✓；`origin/master` = `2c0f7b5` ✓。
  **App 步骤仍为真实 `xcodebuild test` 而非 SKIPPED**：跳过分支要求 `ios/BookkeeperApp/Bookkeeper.xcodeproj` 不存在，
  而该工程**已入库** ⇒ 分支不可达 ⇒ 步骤必然执行 `set -e` + `xcodebuild … test` ✓。
  测试计数实测：Core **57**、App **17**（Mapper 4 + ViewModel 13 = 原 15 + 本批 2）✓。
- **`Components.swift` 的改动向后兼容**：`LeafCategoryPicker` 仅新增带默认值的 `noneLabel` 参数 ✓，
  入口/详情两处调用行为不变 ✓。

#### P0 / P1 / P2

- 无（上轮 P1-1 与 P2-1 均已关闭；本批未引入新的 P0/P1/P2）

#### P3（沿用上轮记录，**均保持 deferred**，本批未触碰）

- 首页本月收支由 VM 求和（含 1000 行静默上限）；`DateMapper` 固定 UTC 日历对本机时区的影响（未执行验证）；
  工程生成器缺 CI `--check`；跨 Tab 刷新依赖 `.onAppear`。
- 本轮新增的覆盖边界记录：`LedgerListView` 视图层"开关 → nil 映射"与 `applyFilters()` 属 SwiftUI 视图方法，
  未纳入单测（VM 层筛选已被新用例覆盖）—— 属单元测试的天然边界，非缺陷。

#### 需要领导决定

- 无。（P3 是否在后续阶段处理由领导决定。）

#### 独立验证

- 逐行阅读 `2c0f7b5` 全量 diff（6 文件）与两条新用例；对照 Android `ManualEntryActivity.kt:119` / `AiEntryController` 的
  `userRulesProvider` 口径核对映射一致性。
- 全仓 grep：生产代码无 `userRules: []` 残留；App 层无 user_rule 逻辑重复实现；App 测试目标无 mock/stub/fixture。
- 冻结与范围核对：Core/CI/golden/schema 零改动；三道校验脚本全部通过；P3 所在文件未被触碰。
- GitHub check-run（按 SHA）：`2c0f7b5` = success，buildId 与领导所给一致；`origin/master` = `2c0f7b5`；
  测试方法计数 Core 57 / App 17。
- **未能独立验证（如实标注）**：本机（Windows）**无 Swift/Xcode** → 未编译、未运行 Core 与 App 测试、未跑模拟器；
  **Codemagic 各步骤日志正文未读取**（需鉴权）。领导所述"**10 个步骤**全部 success"中，
  仓库 `codemagic.yaml` 的**显式步骤为 6 个**（Toolchain / Frozen assets / Generated contracts / Schema parity /
  Core build+tests / App build+tests），其余通常为 Codemagic 界面的隐式步骤（准备构建机 / 克隆 / 收集产物等）——
  隐式步骤部分**我未能独立验证**；可验证的是**工作流级 success ⇒ 6 个显式步骤（均在 `set -e` 下）全部通过** ✓。

#### 最小修复

- 无（本轮复核未发现需要修复的问题）。

#### 下一步

- **iOS-3 结论更新为 PASS，原 P1-1/P2-1 关闭 ⇒ iOS-3 正式关闭**；
  **可进入 iOS-4（AI 记账双模式）**（是否进入由项目负责人决定）。

---

## iOS-4

### Review: 2026-09-16 · iOS-4（AI 记账双模式：Gateway / 用户 Key）

- 基线：`7a3f34f`（= `origin/master`）；本批 = `4e37bab`（主体）+ `cea2c8b`（测试修复）+ `7a3f34f`（契约快照化）
- 任务书：`IOS-TASKBOOK.md` v1.1 §「iOS-4 · AI 记账双模式（对应 6.2 + 6.8 双模式）」
- 审查范围：`AiEntryService` / `AiClients` / `AiModels` / `AiPrompt` / `AiDirectionDetector`（Core）、
  `AiEntryViewModel` / `AiEntryView` / `AiKeyStore`（App）、`AiCrossEndTests` / `AiEntryViewModelTests`、
  `ios/tools/generate_ai_contract.py` + 契约快照、`codemagic.yaml`、CI 与冻结材料。
  **只读，未修改任何项目文件**（本文件除外）。
- 结论：**Conditional Pass**（2 条 P1 需最小修复、1 条 P2）

#### 已确认（独立核对通过）

- **本地确定性解析优先于远端** ✓：`resolve` 先跑 `NaturalLanguageAmountParser` 与 `DateParser`（金额/日期唯一权威），
  再跑 `Classify`；**规则命中时完全不触网**（`remoteUsed=false` 由测试断言 ✓）；仅"未命中 + 金额已定"才调远端 ✓；
  `AiDirectionDetector` 的 8 个收入提示词与 Web `_INCOME_HINT` **逐字一致** ✓，归一化后子串判定同 Web `detect_direction` ✓。
- **候选 ≠ 入账，只有确认才写库** ✓：`resolve` 全程只读 + 组候选（Core 测试与 App 测试均断言"解析后库内交易数 = 0"）✓；
  唯一写库路径是 `confirm` → `TransactionService.createTransaction` ✓。
- **远端非法/不可定位候选正确丢弃** ✓：`validatedCandidates` 要求 `catalog.leafByPath(path)` 能在**冻结树**定位
  **且** `leaf.kind == 方向`，否则 `compactMap` 丢弃 ✓（宁缺勿错）✓。
- **`sourceOverride` 接入正确** ✓：`confirm` 用 `classificationMethod: .manual` + 明确 `categoryId` +
  `sourceOverride: selection.source` → 规则候选落 `builtin_rule`/`user_rule`、AI 候选落 `manual`、
  "未分类"候选落兜底叶子 + `unclassified` ✓（与 Web `create_transaction(source_override=…)` 及 Android 确认流一致）✓；
  测试覆盖三种来源 ✓。
- **错误与异常状态** ✓：`AiErrorStatus.table` 与**服务端 `_ERROR_STATUS` 九项逐字一致**、未知码 → 502（= 服务端
  `_ERROR_STATUS.get(code, 502)`）✓；超时 → `timeout`、网络错误 → `llm_unavailable`、不可解析 → `bad_response` ✓；
  缺字段的响应被 `parse` 归一（direction 非枚举 → `unknown`、suggestions 仅取字符串且至多 3 条 = 服务端
  `MAX_SUGGESTIONS` 口径）✓；`text` 空/超长（200 字 = 服务端 `MAX_TEXT_LENGTH`）→ `empty_text`/`bad_request` ✓。
- **契约来自服务端真源、且未成为新业务真源** ✓：`AiPrompt` 的 `systemTemplate` / `scopeHintPrefix` 与
  `llm.py` 的 `_SYSTEM_TEMPLATE` / `_SCOPE_HINT` **逐字一致** ✓；`categoryScope` 由**冻结 `CategorySeed`** 生成 ✓；
  `generate_ai_contract.py` 用 **Python AST** 从服务端源码导出 JSON 快照（fixture 明确标注"仅供测试校验、不是业务真源"）✓，
  `7a3f34f` 还**删除了 Swift 侧解析 Python 源码的抽取器**（改为内容相等断言）——方向正确 ✓。
  **我独立复算**：用服务端运行时 `_category_scope(session, kind)`（in-memory 会话）与快照比对 →
  **expense 46 叶 / income 29 叶，两份 scope 完全相等** ✓；错误表/提示词亦逐条比对一致 ✓。
- **安全边界** ✓：模式 B 的 Key 只出现在 `Authorization: Bearer` 头 ✓；模式 A 的 Token 只在 `X-Gateway-Token` 头 ✓；
  Key 存 Keychain（`kSecAttrAccessibleAfterFirstUnlock`，service/account 固定）✓；App/Core 的 AI 代码**无任何日志输出** ✓；
  全仓扫描**未见硬编码 Key/Token** ✓；生产代码中没有 Gateway 正式地址（`gatewayConfig` 默认 nil → 模式 A 未配置）✓，
  与 `BLOCKED.md`（HTTPS 地址与 Token 未提供）一致 ✓。
- **App/UI 未绕过 Core** ✓：`AiEntryViewModel` 只调 `AiEntryService` / `TransactionService` 与 `environment`，
  无直连 SQL、不自行算金额/类目 ✓。
- **CI（GitHub check-run，按 SHA 独立取得）**：`4e37bab` / `cea2c8b` = **failure**（如实保留，对应两次测试/契约修复），
  **`7a3f34f` = success**（2026-09-16T02:44:39Z → 02:48:59Z），`details_url` 的 buildId =
  **`6aaa02971c136aaeda197f57`**（与领导给出的一致）✓；`origin/master` = `7a3f34f` ✓。
  App 步骤仍为真实 `xcodebuild test`（工程已入库 ⇒ 跳过分支不可达）✓。
  测试计数实测：**Core 66**（57 + AI 9）、**App 22**（17 + AI 5）✓。
- **范围** ✓：本批 14 个文件全部属 AI 相关或工程文件；未改 Core 既有语义文件、golden、schema/migration/seed、
  未实现预算/导入/导出恢复/账号同步 ✓。

#### P0

- 无

#### P1

- **P1-A AI 确认路径的日期回落为 `1970-01-01`（应为"今天"）**：
  `AiEntryService.resolve` 把日期直接取自 `DateParser`（`txDate: dateResult.date`，无日期词时为 nil ✓ 符合基准语义），
  但 `AiEntryService.confirm` 在 `AiEntryService.swift:159` 写的是
  `txDate: state.txDate ?? LocalDate(year: 1970, month: 1, day: 1)` ✗。
  对 **Android 对端**（`core/ai/AiEntryController.kt:66`）是 `val txDate = dateResult.date ?: today()`，
  且 `dateNote = "默认今天（可修改）"`；Web 契约（`llm.py:parse_date_from_text` docstring）亦明确
  "date 为 None 表示文本无明确日期（**调用方按默认今天处理**）"。
  后果：**任何不含日期词的 AI 记账（如"美团外卖 30元"）都会被记成 1970-01-01** —— 用户可见的错误账务数据、
  且与两端既有口径偏离。**该缺陷当前被测试"擦肩而过"**：`AiCrossEndTests.testConfirmWritesThroughCoreWithConfirmedSource`
  正是用无日期词的文本 `"某不知名小店 12元"`（`today=2026-09-10`）走 confirm，但只断言类目/来源/金额、**未断言日期** ✓；
  App 侧也没有日期断言。
  **最小修复**：`resolve` 中 `txDate: dateResult.date ?? today`，并在 `dateResult.date == nil` 时置
  `dateNote = "默认今天（可修改）"`（对齐 Android）；或让 `confirm` 接收 `today` 并用 `state.txDate ?? today`。
  并补一条断言（无日期词 → 落库日期为传入的 today，绝不是 1970）。
- **P1-B 远端 AI 调用在主线程同步阻塞（最长约 35 秒）**：
  `AiEntryViewModel.analyze` 为 `@MainActor`，内部同步调用
  `AiEntryService.resolve` → `client.suggest` → `AiHTTP.perform`（`URLSession.dataTask` + `DispatchSemaphore.wait`，
  等待上限 `timeoutSeconds + 5`，默认 30+5 秒）✗；`AiEntryView.swift:26` 的按钮动作直接调用 `model.analyze()`（主线程）✗。
  后果：每次 AI 解析都会**冻结 UI** 最长约 35 秒，且存在被系统 watchdog 终止的风险；与"随手记 ≤5s"的产品目标冲突。
  （Android 侧的调用不在主线程执行同类阻塞等待。）
  **最小修复**：把 `resolve` 放到后台执行（如 `Task.detached` + `await`，或把 `AiHTTP` 改为 async/回调），
  完成后回到主 actor 发布状态；并保留"进行中"状态与重复点击保护。

#### P2

- **P2-A AI 契约快照的 `--check` 未接入 CI**：`generate_ai_contract.py` 已实现 `--check`（文档亦注明"CI 里可加"）✓，
  但 `codemagic.yaml` 只运行 `generate_ios_contract.py --check` ✗。
  后果：服务端 prompt / 错误码 / 收入提示词 / 类别清单变更时，fixture 与 Swift 副本会**一起过期且无人发现**
  （Swift 测试只与快照比），两条 AI 路径可能悄悄分叉。
  **最小修复**：在 CI 加一步 `python3 ios/tools/generate_ai_contract.py --check`（与既有契约步骤同规格，一行）。

#### P3（记录性；**不建议本批处理**）

- **P3-1 金额未确定时不调远端**：iOS 在 `amountCents == nil` 时**跳过**远端调用（直接进入"请补金额"），
  而 Android 的 `AiEntryController` 在规则未命中时会照常请求 Gateway 并把候选与"需要类目/金额"一并返回。
  这是流程经济性差异、不影响"候选≠入账"与本地优先口径；记录，是否统一由领导定。
- **P3-2 UI 提供"AI 模式"切换开关**：`AiEntryView` 有模式 `Picker`（用户 Key / Gateway）；
  Android 6.8 的既定纪律是**构建期决定、无用户可见开关**。iOS-4 任务书写的是"模式切换与装配"，
  两种读法都说得通 → **请领导确认是否有意为之**（若沿用 Android 纪律，应改为构建期配置）。
  另：`AiMode.fromWire` 对非法值**静默回落 userKey**（Android 的 `-PaiMode` 非法值直接构建失败）——同一话题。
- **P3-3 模式 A 在生产无配置来源**：`gatewayConfig` 默认 `nil`，UI 明示"Gateway 未配置：当前阶段请使用「用户 Key」模式" ✓
  与 `BLOCKED.md` 一致；等 HTTPS 地址/Token 就绪后再接线（不在本批）。
- **P3-4 `need` 状态在 UI 上以 `.failure` 呈现**（如"未能确定金额…"），语义上更接近"待补充"而非错误；
  文案本身可读，属状态建模的小瑕疵。
- **P3-5 一键转手动的路径**：远端失败时本地金额仍保留 ✓（测试已断言），但 UI 未提供"带着已解析金额跳到手动记账"的按钮
  （需用户自行切页重输），与 iOS-4 任务书"未配置 Key 时给出提示且**不清空输入**"相符（输入未清空 ✓），
  属体验增强建议。

#### 需要领导决定

- P3-2（AI 模式是否允许用户可见切换）需领导明确；P1-A / P1-B 属**必须最小修复**项，不需要裁决。

#### 独立验证

- 逐行阅读 Core 5 个 AI 文件、App 3 个文件与 2 个测试文件；与 Android `AiEntryController` / `DirectDeepSeekClient`
  与 Web `gateway.py` / `llm.py` 逐项对照（错误表、提示词、提示词清单、方向启发词、确认流）。
- **独立复算服务端运行时 scope**（in-memory 会话 `_category_scope`）与 `ai_contract.json` 快照 →
  expense/income **完全相等** ✓；错误表 9 项、提示词、收入提示词逐条比对一致 ✓。
- 扫描硬编码凭据 / 日志输出：均无 ✓；Key 仅出现在 Authorization 头 ✓。
- 定位 P1-A：`AiEntryService.swift:114/159` + `AiEntryController.kt:66` + Web docstring 三方对照，
  并核对 `AiCrossEndTests` 该用例的输入文本（无日期词）与断言缺失 ✓。
- 定位 P1-B：`AiEntryViewModel.swift:80-108`（@MainActor）→ `AiClients.swift` `AiHTTP.perform`（semaphore.wait）→
  `AiEntryView.swift:26`（主线程按钮动作）✓。
- 范围与冻结核对：本批文件清单（14 个，全部 AI 相关/工程）；未改 golden/schema/migration/seed；
  CI 三步契约/冻结校验在本批 CI 中通过 ✓。
- GitHub check-run（按 SHA）：`4e37bab`/`cea2c8b` = failure、`7a3f34f` = success，
  buildId `6aaa02971c136aaeda197f57` 与领导所给一致；`origin/master` = `7a3f34f`；
  测试方法计数 Core 66 / App 22。
- **未能独立验证（如实标注）**：本机（Windows）**无 Swift/Xcode** → 未编译、未运行 Core 与 App 测试、未跑模拟器；
  Codemagic 各步骤日志正文未读取（需鉴权）。因此"本地解析优先/不写库/丢弃非法候选"等结论均由**源码阅读 + 测试源码阅读 +
  独立复算**支撑，而非我亲自执行。

#### 最小修复

- P1-A：`resolve` 的日期回落改为 `today`（并补 `dateNote`）或 `confirm` 接收 `today`；补日期断言。
- P1-B：把远端调用移出主线程（async/后台任务），保持主 actor 发布状态。
- P2-A：CI 增加 `generate_ai_contract.py --check` 步骤。

#### 下一步

- **iOS-4 结论：Conditional Pass**。完成 P1-A / P1-B 最小修复并复审（P2-A 建议同批带上）后，**iOS-4 可以关闭**；
  是否进入下一阶段由项目负责人决定。

### Re-review: 2026-09-16 · iOS-4 修复复核（`63112b3`：P1-A / P1-B / P2-A）

- 复核基线：`63112b3`（= `origin/master`）；本批 = `7773171`（先补灵敏度用例）+ `252d346`（三项修复）+ `63112b3`（测试稳健性）
- 复核范围：上轮所列 **P1-A（日期回落 1970）**、**P1-B（主线程阻塞）**、**P2-A（AI 契约未接入 CI）** 三项，
  以及是否引入新的 P0/P1/P2。**只读，未修改任何代码**（本文件除外）。
- 结论：**Pass —— 三项全部关闭，未发现新的 P0/P1/P2**

#### 已确认（独立核对）

- **P1-A CLOSED**：`AiEntryService.resolve` 改为
  `txDate: dateResult.ambiguous ? nil : (dateResult.date ?? today)` ✓ —— **无日期词 → 今天**（与 Android
  `dateResult.date ?: today()`、Web docstring"None → 调用方按默认今天处理"一致），**日期歧义 → 保持 nil，不得回落今天** ✓；
  `dateNote` 同步区分（"默认今天（可修改）" / "日期无法唯一确定，请补充"）✓，与 Android 文案一致 ✓。
  `AiEntryService.confirm` **删除了 `LocalDate(1970,1,1)` 占位**，改为 `guard let txDate = state.txDate else { 返回 need=date }` ✓
  （对齐 Android `missing_date` 分支）✓。UI 侧"确认记账"按钮也加了 `parsed.txDate != nil` 条件 ✓。
  **灵敏度（静态推演，见下）**：旧实现的 `resolve.txDate = dateResult.date`（无日期词 → nil）会使新断言
  `XCTAssertEqual(state.txDate, today)` 失败 ✓；旧 `confirm` 写 1970 会使 `XCTAssertEqual(row.txDate, today)` 失败 ✓
  → 新用例确实是**能拦住旧实现**的回归用例 ✓。
- **P1-B CLOSED**：`analyze` 改为把远端解析放进 `Task.detached(priority: .userInitiated)` ✓，
  入参在主 actor 上快照一次（`AnalyzeInput`，注释说明 `@unchecked Sendable` 的依据：目录/规则只读、client 仅一次同步请求）✓，
  结果经 `await self.apply(result)` 回主 actor 发布 ✓；
  新增 `isAnalyzing`：分析中重复 `analyze` **直接忽略并返回 nil**（不产生第二次请求）✓、`confirm` 被拒绝 ✓；
  `AiEntryView` 同步禁用两个按钮（`disabled(… || model.isAnalyzing)`）✓。
  新用例 `testAnalyzeRunsInBackgroundAndGuardsDuplicateSubmit` 用 `Thread.sleep` 慢桩验证：
  调用**立即返回**（`Date().timeIntervalSince(startedAt) < delay` ✓ 直接证明主线程未被阻塞）✓、分析中不落库 ✓、
  重复提交返回 nil ✓、确认返回 false ✓、`stub.calls == 1`（只发一次请求）✓、完成后 `isAnalyzing == false` 且状态正确 ✓。
- **P2-A CLOSED**：`codemagic.yaml` 新增步骤 **"AI contract snapshot matches server source"** →
  `set -e` + `python3 ios/tools/generate_ai_contract.py --check` ✓（工作流显式步骤由 6 → **7**）✓。
  **我本地独立运行 `--check`：输出"AI 契约快照与服务端源码一致"** ✓（快照未漂移 ✓）。
- **未引入新的 P0/P1/P2**：本批 6 个文件全部为 AI 相关 + CI ✓；`resolve` 的候选逻辑、`confirm` 的来源（`sourceOverride`）
  与"候选≠入账"路径**未被改动** ✓（上轮已核验的性质保持 ✓）；`verify_frozen_assets.py` 23/0/0、
  `generate_ios_contract.py --check` OK、`generate_ai_contract.py --check` OK、`verify_schema_parity.py` OK ✓。
- **`63112b3` 是纯测试稳健性修复**：慢桩在 `Thread.sleep` **之前**计数，用例先有界轮询等待后台线程真正进入远端调用
  （≤300×10ms）再断言 ✓ —— 消除"还没开始就断言已调用"的时序假失败，**不改变任何产品行为** ✓。
- **测试计数**：实测 **Core 69**、**App 24** ✓（与"69/69、24/24"一致）。
- **CI（GitHub check-run，按 SHA 独立取得）**：`63112b3` → **success**（2026-09-16T05:31:02Z → 05:34:34Z），
  `details_url` 的 buildId = **`6aaa2996afe5418095edb6fa`**（与领导给出的一致）✓；`origin/master` = `63112b3` ✓。

#### P0 / P1 / P2

- 无（上轮 P1-A / P1-B / P2-A 均已关闭；本批未引入新的 P0/P1/P2）

#### P3（记录性；**不建议本批处理**）

- **P3-1 中间两个 commit 无 CI 记录**：`7773171`（"预期红"的灵敏度用例）与 `252d346`（三项修复）的
  **check-runs 数为 0** → 提交说明所称"预期失败证据"**我无法从 CI 侧独立取得** ✗。
  影响有限：最终态 `63112b3` 的 CI 已覆盖这两个 commit 的全部内容 ✓，且失败敏感性我已用**静态推演**确认（见上）✓。
  建议后续如要保留"先红后绿"证据，可让每个 commit 各自触发一次构建。
- **P3-2 领导所述"10/10 steps"**：仓库 `codemagic.yaml` 的**显式步骤为 7 个**（新增 AI 契约 1 个），
  其余通常为 Codemagic 界面的隐式步骤（准备构建机 / 克隆 / 收集产物等）——隐式部分**未能独立验证**（需鉴权）；
  可验证的是**工作流级 success ⇒ 7 个显式步骤全部通过** ✓（含 `--check` 实际执行 ✓ —— 脚本为 `set -e`，
  若快照过期该步骤会失败并导致 workflow 失败 ✓，而本次 workflow 为 success ✓）。
- **P3-3 后台任务无取消机制**：`Task.detached` 未在页面离开/重新解析时取消（最坏等满超时）；
  `confirm()` 在 `isAnalyzing` 时静默返回 false（UI 已禁用，实际不可达）——均属体验/健壮性小项。
- 上轮 P3-2（UI 是否允许用户可见的 AI 模式切换）**仍待领导确认**，本批未改。

#### 需要领导决定

- P3-2（AI 模式切换的用户可见性）仍待明确；三项修复本身无需裁决。

#### 独立验证

- 逐行阅读 `63112b3` 全量 diff（3 个 commit、6 个文件）与新增/改写的测试；对照 Android
  `AiEntryController.kt:66`（`dateResult.date ?: today()`）与 Web `parse_date_from_text` docstring 核对日期口径。
- 对旧实现做**静态灵敏度推演**（旧 `txDate = dateResult.date` → 新断言必失败；旧 1970 兜底 → 新断言必失败）。
- **本地独立运行** `python3 ios/tools/generate_ai_contract.py --check` → "与服务端源码一致" ✓；
  另跑三道既有校验（frozen / ios contract / schema parity）全部通过 ✓。
- 计数：Core 69 / App 24；范围：6 文件（AI + CI），未触及 golden / schema / migration / seed / Taskbook ✓。
- GitHub check-run（按 SHA）：`63112b3` = success，buildId 与领导所给一致；`7773171` / `252d346` 无 check-run（记录）；
  `origin/master` = `63112b3` ✓。
- **未能独立验证（如实标注）**：本机（Windows）**无 Swift/Xcode** → 未编译、未运行 Core 与 App 测试、未跑模拟器；
  Codemagic 步骤日志正文未读取（需鉴权）。故"后台执行/不阻塞主线程""日期落账为今天"等结论由
  **源码阅读 + 测试源码阅读 + 静态推演**支撑，而非我亲自执行。

#### 最小修复

- 无（本轮复核未发现需要修复的问题）。

#### 下一步

- **iOS-4 结论更新为 PASS，原 P1-A / P1-B / P2-A 关闭 ⇒ iOS-4 可以关闭**；
  是否进入下一阶段由项目负责人决定。

---

## iOS-5

### Review: 2026-09-16 · iOS-5（月报 + 异常提醒）

- 基线：`2f73c08`（= `origin/master`）；本批 = `2b3994b`（主体）+ `c02c898` / `e012f06` / `2f73c08`（编译、期望与展示修复）
- 任务书：`IOS-TASKBOOK.md` v1.1 §「iOS-5」；对端基准 = Web `app/services/report.py`（Stage 4.1/4.2）+ Android `ReportService.kt`
- 审查范围：`ReportService` / `ReportModels` / `LedgerDao.transactions()`（Core）、`ReportView` / `ReportViewModel` / `MonthlyHomeView`（App）、
  `ReportCrossEndTests` / `ReportServiceTests` / `ReportViewModelTests`、冻结金标 `crossend/report/golden_report.json`、CI 与冻结材料。
  **只读，未修改任何代码**（本文件除外）。
- 结论：**Conditional Pass**（1 条 P1 需最小修复；核心聚合口径已逐项核实通过）

#### 已确认（独立核对通过）

- **金标为 Web 真源、且未被改动** ✓：`golden_report.json` 哈希 `9E2723B7955402F6…27B2FE`
  **与 `STAGE6-6.4-EVIDENCE.md` 记录值一致** ✓；本批**未改动任何非 iOS 文件**（0 个）✓。
  **我独立重算**：用生成器 `tests/self/stage6_report_export.py` 的 `build()`（只导入、不执行 main）
  现场重建 `dataset` / `reports` / `alerts` / `alerts_empty` → 与冻结金标**逐条一致**（唯一差异是每次生成随机的
  本地类目 UUID，这正是跨端测试按设计跳过 `id`/`category_id` 的原因）✓ → 金标与当前 Web 实现**未漂移** ✓。
- **聚合口径与 Web / Android 逐项一致（逐行对照）**：
  默认月 = 当前自然月 − 1（当月永不默认）✓；`status ∈ {completed, partial, future}` 判定 ✓；
  统计上界 `min(月末, today)`（部分月截今日、未来月区间为空）✓；`as_of` 仅部分月 ✓；
  收支分列合计 + **一级类目汇总按树 `sort_order` 升序**、`kind_total == 0` 时返回**空列表** ✓；
  `share_pct = round(amount/total*100, 1)`、`pct = round(Δ/last*100, 2)`、`baseline_avg = round(base/3, 2)`、
  `ratio = round(month*3/base, 2)` —— iOS 用 `NSDecimalNumber(bankers)` 实现 **Python `round` 的半偶语义** ✓
  （与 Android `BigDecimal HALF_EVEN` 同口径）✓，测试有专项用例 ✓；
  环比仅已完成月计算，单侧"上月合计 > 0"才可比，不可比时给出与基准**逐字相同**的原因文案 ✓；
  趋势 = 含目标月的近 12 个自然月升序、无交易月记 0 ✓。
- **异常提醒口径逐项一致** ✓：仅**已完成月**评估（部分月/未来月 `evaluated=false` + 相同文案 ✓）；
  只取**支出一级类目**且按树序 ✓；历史充分性用"账本最早交易月 ≤ 目标月−3"判定 ✓（无交易 → 专门文案 ✓）；
  **当月 0 → 不报** ✓；**基线 0 但当月 > 0 → `notes` 提示而非猜测阈值** ✓；
  触发判定 `当月×3 > n×前 3 月合计`（**严格大于** ✓，金标中"2001×3=6003 > 2×3000=6000"即该边界 ✓，
  测试另有"恰好等于阈值不触发"用例 ✓）；`alerts` 按 `ratio` 降序、并列保持树序（= Web 稳定排序语义）✓。
- **UI 零业务计算** ✓：`ReportViewModel` 只做"取数 → 调 `ReportService` → 发布 + 文本格式化"，
  不聚合、不求占比/环比/月均/阈值 ✓；月份导航（上月/下月/默认月）用 `ReportService.monthAdd`/`monthKey` ✓，
  UI 不手算月份 ✓；阈值取 Core 默认 2.0 ✓；`ReportView` 仅展示（含 Swift Charts 趋势图）✓；
  展示层固定小数位（占比 1 位、环比/倍数 2 位）避免 double 尾数外泄 ✓（该修复本身合理 ✓，但引入了下面的 P1）。
- **测试有效性** ✓：`ReportServiceTests` 18 条覆盖上述全部边界（默认月/跨年月份算术/非法月/N 非正/
  空账本/部分月截断与 as_of/汇总含树序与占比/上月无数据不可比/未来月/12 月趋势含零/
  严格大于/恰好等于不触发/低于不触发/历史不足/基线 0 与当月 0/排序/半偶舍入/`transactions()` 读回）；
  `ReportCrossEndTests` 4 条消费金标（**错误文案逐字比较** ✓、数组长度与逐字段递归比较 ✓、
  数值容差 1e-6 远小于最小可辨差异 0.01 ✓ 不会掩盖真实偏差 ✓、缺字段即失败 ✓）。
- **未越界** ✓：本批未触及预算 / 导入 / 导出恢复 / AI / Gateway ✓；未改 golden / BLIND / Baseline /
  schema / migration / seed ✓（`verify_frozen_assets.py` 23/0/0、`generate_ios_contract.py --check` OK、
  `generate_ai_contract.py --check` OK、`verify_schema_parity.py` OK ✓）。
- **测试与 CI** ✓：实测 **Core 91**、**App 31** ✓；`2b3994b` / `c02c898` / `e012f06` = **failure**（如实保留：
  编译错 → 期望值写错 → 浮点尾数外泄），**`2f73c08` = success**（build `6aaa4d9a2ab8e4561479ed78`）✓；
  `origin/master` = `2f73c08` ✓；App 步骤为真实 `xcodebuild test`（工程已入库 ⇒ 跳过分支不可达）✓。
- **`e012f06` 的"期望 1000→2600"修正属正当** ✓：冻结金标（未改）中 2026-07 支出合计 = **2600** ✓，
  即原测试写错了期望值，此次是**向金标对齐**而非迁就实现 ✓。

#### P0

- 无

#### P1

- **P1-1 月报页"环比"在下降时丢失负号（用户可见的错误信息）**：
  `ReportViewModel.comparisonText` 为
  `let sign = pct > 0 ? "+" : ""; return "\(sign)\(String(format: "%.2f", abs(pct)))%…"`
  —— 对**负值** `pct`，`sign` 为空且 `abs(pct)` 抹掉符号 → 支出环比 **−12.5% 会显示成 "12.50%"** ✗
  （页面上无任何涨跌着色，用户会读成上涨）。
  两端基准都保留符号：Web `app/main.py::_fmt_pct_change` 明确产出 `-12.5%`（`("+" if not text.startswith("-") else "")`）✓；
  Android `strings.xml::report_comparison` 用 `%4$.2f` 直接格式化 `side.pct`，负号自然保留 ✓。
  iOS 现有测试只断言了**正值**一组（`"+73.12%（上月 ¥26.00）"`），负值路径**无覆盖** ✗。
  **最小修复**：改为保留符号的格式化（如 `String(format: "%+.2f", pct)` 或恢复 `sign` 逻辑），
  并补一条负环比展示用例（如 −12.50%）。

#### P2

- 无

#### P3（记录性；**不建议本批处理**）

- **P3-1 展示口径与 Web 页面存在两处非语义差异**：`pct == 0` 时 Web 显示"持平"、iOS 显示"0.00%"；
  Web 用 `rstrip("0")` 去掉尾随零（"+50%"），iOS 固定两位（"+50.00%"）。属文案口径差异，数值正确。
- **P3-2 触发比较在 double 上完成**：`Double(month*3) > n*Double(base)`；Web 是 Python 的 int/float 精确比较。
  对现实金额（远小于 2^53 分）结果一致，仅超巨额（>9e15 分）可能分叉；`month*3` 的 Int64 溢出同理
  （Web 为大整数）——均属理论边界。
- **P3-3 `parseMonth` 仅接受 ASCII 数字**：Web 正则 `\d` 匹配 Unicode 数字（全角"２０２６-０９"在 Web 侧可解析），
  iOS 拒绝；与 Android 同口径、方向更保守 —— 与本项目此前的 `\d` 记录同类。
- **P3-4 类目不在冻结树时抛错**（`categoryNotInTree`）：Web 侧为 KeyError，两者都"显式失败"，仅异常类型不同；
  属入库校验不应产生的数据。
- **P3-5 跨端比较为"以金标键为准"的递归比较**：iOS 侧多出的字段不会被发现（比较面由测试自身的 JSON 投影决定）；
  容差 1e-6 对衍生值属合理设计。
- **P3-6 沿用 iOS-3 的 P3-1（未变）**：首页"本月收入/支出"仍由 `HomeViewModel` 用
  `listTransactions(pageSize: 1000)` 自行求和（含 1000 行静默上限）。注意它与 `ReportService` 的默认月口径
  **不同**（当前部分月 vs 最近已完成月），因此不能直接替换；建议后续单独决策。
- **P3-7 本批 CI 三次失败（如实保留）**：`2b3994b`（编译错）、`c02c898`（编译/类型）、`e012f06`（期望与展示），
  最终 `2f73c08` 通过。

#### 需要领导决定

- P1-1 属**必须最小修复**项，不需要裁决；P3-6（首页聚合是否改为走服务层）如需范围调整请领导定。

#### 独立验证

- **独立重算金标**：`stage6_report_export.build()` 现场重建四个分区 → 与冻结金标（去掉随机本地 id 后）**完全一致** ✓。
- 逐行对照 Web `report.py::build_monthly_report` / `alert_monthly_categories` / `_category_list` / `_side_comparison`
  与 Android `ReportService.kt` / `ReportActivity.kt` / `strings.xml`；核对 iOS `ReportService` 全 416 行。
- 核对金标哈希与 `STAGE6-6.4-EVIDENCE.md` 记录一致；核对本批改动清单（0 个非 iOS 文件；未触及预算/导入/导出/AI）。
- 阅读三个测试文件的方法清单与关键断言；核对 `ReportCrossEndTests.compare` 的跳过键、容差与失败行为。
- 定位 P1-1：iOS `comparisonText`（`abs(pct)`）vs Web `_fmt_pct_change`（保留负号）vs Android `%4$.2f`（保留负号），
  并确认 iOS 测试只覆盖正值 ✓。
- GitHub check-run（按 SHA）：四个 commit 的结论与 build 链接；测试方法计数 Core 91 / App 31。
- **未能独立验证（如实标注）**：本机（Windows）**无 Swift/Xcode** → 未编译、未运行 Core 与 App 测试、未跑模拟器；
  Codemagic 步骤日志正文未读取（需鉴权）。故"口径一致/UI 零计算"等结论由源码阅读 + 金标独立重算 + 测试源码阅读支撑，
  而非我亲自执行；P1-1 亦为**源码级判定**（未实机复现）。

#### 最小修复

- P1-1：`ReportViewModel.comparisonText` 保留 `pct` 的符号（或改用 `%+.2f`），并补一条负环比用例。
- P3-* 由领导决定是否顺延。

#### 下一步

- **iOS-5 结论：Conditional Pass**。完成 P1-1 最小修复并复审后，**iOS-5 可以关闭**；
  是否进入下一阶段由项目负责人决定。

### Re-review: 2026-09-16 · iOS-5 P1-1 修复复核（`293bb15`）

- 复核基线：`293bb15`（= `origin/master`）；对照上一轮 `Conditional Pass`（原 Review 见上，**保留不覆盖**）
- 复核范围：**仅上一轮唯一 P1-1（环比负号丢失）**，以及是否引入新的 P0/P1/P2、是否越界。
  上一轮 P3 项按领导要求**本轮不处理**（复核确认亦未被触碰）。**只读，未修改任何代码**（本文件除外）。
- 结论：**Pass —— P1-1 CLOSED，未发现新的 P0/P1/P2**

#### 已确认（独立核对）

- **P1-1 CLOSED**：`ReportViewModel.comparisonText` 去掉 `abs` 造成的符号丢失，改为显式三分支 ——
  `pct > 0 → "+"`、`pct < 0 → "-"`、`pct == 0 → ""`，文本仍用 `String(format: "%.2f", abs(pct))`（固定两位、防尾数外泄）✓。
  逐例核对：**负数** → `-50.00%`（带负号 ✓）；**0** → `0.00%`（不带符号 ✓）；**正数** → `+73.12%`（保留 `+` ✓，既有用例覆盖 ✓）。
  **`-0.0` 边界**：Core 的 `pythonRound` 对极小负值返回 `-0.0`，而 `-0.0 < 0` 为假 → 显示 `0.00%`
  （不会出现 `-0.00%`）✓ —— 比 Android 的 `%4$.2f`（会输出 `-0.00%`）更干净；Web 在同一极端值下会输出 `-%`（Web 自身展示小瑕疵）。
- **与 Web / Android 口径对照** ✓：
  Web `app/main.py::_fmt_pct_change` 明确"正数带 `+`、负数带 `-`"（`("+" if not text.startswith("-") else "")`）；
  Android `strings.xml::report_comparison` 用 `%4$.2f` 格式化 `side.pct`（负数带 `-`、正数不带 `+`）。
  → **三端"符号方向"现已一致** ✓；仅"正数是否显示 `+`"上 iOS 与 Web 相同、Android 自身不带（Android 既有口径，非本轮引入）。
- **新增回归用例有效** ✓：`testComparisonTextKeepsNegativeSign` 经**真实 Core + SQLite**（`TransactionService.createTransaction` 写入
  8 月 500 分、7 月 1000 分 → 默认月 2026-08）断言服务层 `pct == -50.0`，再断言**用户可见文本** `"-50.00%（上月 ¥10.00）"` ✓，
  并补 0 环比 → `"0.00%（上月 ¥1.00）"` ✓。
  **失败敏感性**：旧实现（`abs` + 仅正值加 `+`）会输出 `50.00%（上月 ¥10.00）` ✗ → 断言失败 ✓（确为能拦住该缺陷的回归用例）。
- **仅做最小修复、未越界** ✓：本批**只有 2 个文件**（`ReportViewModel.swift` + 其测试），
  未改 `ReportService` / Core / Web / Android / Golden / Schema / migration / seed ✓；
  未顺手处理任何 P3 项 ✓（diff 中无相关改动）。
- **测试与 CI** ✓：实测 **Core 91**（未变）、**App 32**（31 + 本批 1）✓；
  `293bb15` → **success**（2026-09-16T08:54:45Z → 08:58:35Z，build `6aaa5955d75dfd871f339c3c`）✓；
  `origin/master` = `293bb15` ✓；App 步骤仍为真实 `xcodebuild test`（工程已入库 ⇒ 跳过分支不可达）✓。
- **冻结材料** ✓：`verify_frozen_assets.py` 23/0/0、`generate_ios_contract.py --check`、`generate_ai_contract.py --check`、
  `verify_schema_parity.py` **四道全部通过** ✓。

#### P0 / P1 / P2

- 无（P1-1 已关闭；本批未引入新的 P0/P1/P2）

#### P3（沿用上一轮记录，**按领导要求本轮不处理**，复核确认未被触碰）

- 展示口径：`pct == 0` 时 Web 显示"持平"、iOS 显示"0.00%"；Web 去尾随零（`+50%`）而 iOS/Android 固定两位。
- 告警触发在 double 上比较（现实金额等价）；`month × 3` 的 Int64 溢出（Web 为大整数）。
- `parseMonth` 仅 ASCII 数字（Web `\d` 接受全角）；类目不在冻结树时抛错（Web 为 KeyError）。
- 跨端比较以金标键为准（iOS 多出字段不可见）、数值容差 1e-6（远小于最小可辨差异，不会掩盖真实偏差）。
- 首页"本月收支"仍由 `HomeViewModel` 自算（含 1000 行静默上限；与报告默认月口径不同，不能直接替换）。
- 本批 CI 一次通过（无新增失败记录）。

#### 需要领导决定

- 无。（上一轮 P3-6「首页聚合是否改走服务层」仍可作为后续阶段的可选项，非本轮阻塞项。）

#### 独立验证

- 逐行阅读本批 diff（2 文件 32 行）与新增用例；对正/负/零（含 `-0.0`）四种取值逐例推演显示结果。
- 对照 Web `_fmt_pct_change` 与 Android `strings.xml::report_comparison` 的符号约定。
- 核对测试辅助方法（`today = 2026-09-15` → 默认月 2026-08；数据经真实 Core+SQLite 写入）与断言算式（(500−1000)/1000×100 = −50 ✓）。
- 计数：Core 91 / App 32；范围：仅 2 个 App 文件；四道冻结/契约校验本地全部通过。
- GitHub check-run（按 SHA）：`293bb15` = success；`origin/master` = `293bb15` ✓。
- **未能独立验证（如实标注）**：本机（Windows）**无 Swift/Xcode** → 未编译、未运行 Core 与 App 测试、未跑模拟器；
  Codemagic 步骤日志正文未读取（需鉴权）。故本项结论由**源码阅读 + 用例源码推演 + 对端实现对照**支撑，而非我亲自执行。

#### 最小修复

- 无（本轮复核未发现需要修复的问题）。

#### 下一步

- **iOS-5 结论更新为 PASS，原 P1-1 关闭 ⇒ iOS-5 可以关闭**；是否进入下一阶段由项目负责人决定。

---

## iOS-6

### Review: 2026-09-16 · iOS-6（预算 + 建议）

- 基线：`6f3beba`（= `origin/master`）；本批 = `cdd14c2`（主体）+ `4cbe75f` / `49d724d` / `6f3beba`（测试修复）
- 任务书：`IOS-TASKBOOK.md` v1.1 §「iOS-6」；对端基准 = Web `app/services/budget.py`（Stage 5.1/5.2/5.4）+ Android `BudgetService.kt`
- 审查范围：`BudgetService` / `BudgetModels` / `LedgerDao`（预算四方法 + 排序）（Core）、
  `AiClients`（预算建议双通道）/ `AiPrompt`（建议 prompt 副本）/ AI 契约快照（Core）、
  `BudgetView` / `BudgetViewModel` / `RootView`（App）、`BudgetCrossEndTests` / `BudgetServiceTests` / `BudgetViewModelTests`、
  冻结金标 `crossend/budget/golden_budget.json`、CI 与冻结材料。**只读，未修改任何代码**（本文件除外）。
- 结论：**Pass**（未发现 P0/P1/P2；3 条 P3 记录项）

#### 已确认（独立核对通过）

- **金标为 Web 真源、且未被改动** ✓：`golden_budget.json` 哈希 `2C6DF129507CE935…`（与我此前记录的 6.5 金标值一致）；
  本批**未改动任何非 iOS 文件**（仅 `ios/**`）✓。**我独立重算**：用生成器 `tests/self/stage6_budget_export.py`
  的 `build_set_cases` / `build_orphan_case` / `build_progress_cases` / `build_advice_cases` 现场重建
  → **四分区逐条与冻结金标完全一致**（11 / 1 / 13 / 10）✓ → 金标与当前 Web 实现未漂移 ✓。
- **预算设置口径逐项一致** ✓：`amount > 0`（整数分；iOS 为 `Cents` 类型天然排除 bool/float/str）✓；
  `total` 必须不带类目 ✓；`category` 必须指定且**存在、为一级、为 expense** ✓（错误文案与基准逐字一致 ✓）；
  **同 scope 覆盖更新不新增行** ✓（金标 `total_overwrite` / `category_overwrite` 均断言 `row_count=1` ✓）；
  **"未设置" ≠ "预算为 0"** ✓（未设置返回 `total=nil` / 空列表 ✓）。
- **读取分组与悬空预算** ✓：`total` / `categories` / `orphans` 三分组与 Web `get_budgets` 同构 ✓；
  类目删除后 FK `SET NULL` → `deleted = (category 且非一级)` → 归入 `orphans` 且**只标记不计算** ✓
  （进度里的 orphan 项只含 `budget_cents` + `category_deleted`，与 Web 的 orphan 形状一致 ✓）。
- **当月进度逐项一致** ✓：窗口 = **当月 1 日 .. today** ✓（金标 `partial_window_shifted` ✓）；
  只统计**支出** ✓（`income_excluded` ✓）；分类预算**含其全部二级叶子** ✓；`total` 计入未设预算分类的支出 ✓
  （`total_counts_unbudgeted_categories` ✓）；剩余可为负 ✓；使用率 = `round(spent/budget×100, 1)`
  （复用 `ReportService.pythonRound` 的半偶语义 ✓，预算 ≤0 → nil ✓）；
  **超支 = 已支出严格大于预算** ✓（金标 `category_exactly_used` 与 `over_by_one_cent` 正好卡在边界两侧 ✓）；
  `level` = over / near(≥80 且未超支) / normal ✓。
- **建议口径逐项一致** ✓：本地确定性构造**聚合摘要**（只含月/截止日/剩余天数/总预算五项与分类七项 ✓）；
  分类排序 = 先超支、再使用率降序、**并列时类目名升序**（Web 未定义并列次序，金标专门用
  `guard_no_tie_ordering` 排除并列夹具并在 `_meta.ordering_note` 说明 ✓，iOS 与 Android 补的确定性次序一致 ✓）；
  取前 `topN=5` ✓；摘要文本 `formatAdviceSummaryText` 与 Web `format_advice_summary_text` **逐行同构**
  （含"（已超支）"/"总预算：未设置"/"分类预算：未设置"/结尾说明 ✓）——金标直接比对 `summary_text`
  与**实际发送给模型的文本** ✓；`days_left` = 当月天数 − 今日（不含今天）✓。
- **建议的"不写库 / 不降级 / 不自动触发"** ✓：`budgetAdvice` 全路径无任何写操作（金标用例断言
  交易数与预算行数不变 ✓）；**未设置任何预算 → `status=empty` 且 LLM 调用次数 = 0** ✓
  （金标 `llm_calls` + App 用例 `stub.calls == 0` 双重覆盖 ✓）；通道异常/空建议 → `status=error` 且
  **不产出降级建议** ✓；由 App 的按钮显式触发（`onAppear` 只加载预算/进度，不触发建议）✓。
- **AI 契约仍来自服务端真源** ✓：`AiPrompt.budgetAdviceTemplate` 与服务端 `llm.py::_BUDGET_ADVICE_TEMPLATE`
  **逐字一致** ✓（新增 `AiCrossEndTests` 用例比对契约快照 ✓）；`generate_ai_contract.py` 已把该模板纳入快照 ✓，
  **我在本机独立运行 `--check` → "与服务端源码一致"** ✓（且该 `--check` 已在 iOS-4 接入 CI ✓）。
  模式 A 请求体 `{"summary_text": …}` 与服务端 `/api/gateway/budget-advice` 期望字段**一致** ✓；
  Token/Key 仍只出现在请求头 ✓。
- **UI 零业务计算** ✓：`BudgetViewModel` 只调 `BudgetService`（设置/进度/建议）并把结果发布，
  金额输入经冻结 `AmountInputMapper`（元→分），展示文本经 `BudgetService.yuan` / `formatG` ✓；
  建议调用在**后台任务**中执行且有 `isRequestingAdvice` 防重复提交 ✓（沿用 iOS-4 的线程纪律 ✓）。
- **IA 未被擅改** ✓：底部仍为 **月报｜流水｜记｜预算｜导入账单**；本批把「预算」由占位替换为真实页面 ✓，
  「导入账单」**仍为占位且标注后续阶段** ✓（未伪造业务能力 ✓）。
- **未越界** ✓：本批未触及导入 / 导出恢复 / 同步 / 账号；未改 `ReportService`、`TransactionService`、`BalanceService` 语义 ✓；
  Golden / BLIND / Baseline / schema / migration / seed **未修改** ✓（`verify_frozen_assets.py` 23/0/0、
  `generate_ios_contract.py --check`、`generate_ai_contract.py --check`、`verify_schema_parity.py` 四道本地全通过 ✓）。
- **测试与 CI** ✓：实测 **Core 113**、**App 40** ✓（与汇报一致）；
  `cdd14c2` / `4cbe75f` / `49d724d` = **failure**（如实保留：目录快照未刷新、`@MainActor`、输入单位期望），
  **`6f3beba` = success**（build `6aab47ba907b615574da9554`）✓；`origin/master` = `6f3beba` ✓；
  App 步骤仍为真实 `xcodebuild test`（工程已入库 ⇒ 跳过分支不可达）✓。
- **确定性排序优于基准** ✓：iOS `LedgerDao.budgets()` 用
  `ORDER BY scope_type ASC, created_at ASC, id ASC`（Web 无并列兜底，故金标按类目名归一 ✓），
  金标测试也以 `canonicalOrder` 归一后比较 ✓ —— 与 `ordering_note` 的口径一致 ✓。

#### P0

- 无

#### P1

- 无

#### P2

- 无

#### P3（记录性；**不建议本批处理**）

- **P3-1 建议入口在"无预算 + 无 AI 通道"时的提示语次序**：`BudgetViewModel.requestAdvice` **先**解析 AI 通道
  （`resolveAdviceClient()`，无通道即返回 "未配置 AI 通道：请在「AI 记账」页填写 DeepSeek API Key…"），
  **后**才由服务层判定"尚未设置预算"。因此在"既没设预算、也没配通道"的组合下，用户看到的是通道提示，
  而冻结口径下的规范提示是 **"尚未设置预算，无法生成调整建议"**。
  影响有限：**不会**产生多余的模型调用（无通道时本就不会调用；有通道时由服务层保证 `llm_calls=0` ✓，
  故"未设预算不调用"这一条**仍然成立** ✓），也不影响任何数据；属体验/次序问题。
  App 测试覆盖了"无预算 + 有通道"（`stub.calls == 0` ✓）与"无通道 + 有预算"（另有用例 ✓），
  未覆盖"两者皆无"的组合 ✗。**最小修复**：先判"是否有任何预算"（如 `hasAnyBudget` 或用惰性/空通道）再解析通道。
- **P3-2 两个 iOS 服务对"类目不在冻结树"的处置不一致**：iOS-5 `ReportService` 抛
  `categoryNotInTree` ✗ 而 iOS-6 `BudgetService.budgetProgress` **跳过该记录的类目聚合**（仍计入 `total`）。
  Web 侧两处都会因 `leaf_to_top[...]` / `topOf` 抛错；iOS-6 的注释称与 Android 一致。
  该情形经入库校验+外键**不可达** ✓，故只是同一代码库内处置不一致的记录项。
- **P3-3 金额文本换算的极端量级差异**：`BudgetService.yuan` 用整数除/取余（精确 ✓），
  Web `_yuan_text` 用 `f"{cents/100:.2f}"`（浮点除法）；现实金额下逐字一致，仅在超巨额（>2^53 分）可能分叉。
  `formatG` 对 `pythonRound(…,1)` 产出的小量级数值与 Python `%g` 等价 ✓。
- 沿用前几轮的 P3（首页本月收支由 VM 自算且含 1000 行静默上限等）**未变**；本批未处理 ✓（符合本轮范围）。

#### 需要领导决定

- 无。（P3-1 若要求"提示语次序与基准一致"可由执行者按最小修复处理；不属阻塞项。）

#### 独立验证

- **独立重算金标**：`stage6_budget_export.py` 的四个 build 函数现场重建 → 与冻结金标（11/1/13/10 条）**逐条一致** ✓。
- 逐行对照 Web `budget.py::set_budget` / `get_budgets` / `budget_progress` / `build_advice_summary` /
  `format_advice_summary_text` / `budget_advice` 与 iOS `BudgetService`（332 行）、`BudgetModels`；
  对照 Android 侧的 `budgets()` 排序与 `BudgetService` 结构（经 PROGRESS/证据文档与 iOS 注释）。
- 核对服务端 `_BUDGET_ADVICE_TEMPLATE` 与 iOS 常量逐字一致；**本地运行 `generate_ai_contract.py --check`** → 一致 ✓；
  核对 `/api/gateway/budget-advice` 的请求字段 `summary_text` 与 iOS 客户端一致 ✓。
- 阅读 `BudgetCrossEndTests`（金标四类用例 + 摘要不含明细 + 空预算不调用 + 并列次序确定性）与
  `BudgetViewModelTests`（空库不调用、upsert、非法输入不写库、进度与 Service 相等、孤儿展示、通道未配置、
  后台执行与防重复、失败不保留建议）；计数 Core 113 / App 40。
- Rabbit hole 检查：`git diff --name-only` 确认仅 iOS 文件；未触及导入/导出/同步；
  四道冻结/契约校验全部通过。
- GitHub check-run（按 SHA）：四个 commit 的结论与 build 链接（3 失败 + 最终成功）。
- **未能独立验证（如实标注）**：本机（Windows）**无 Swift/Xcode** → 未编译、未运行 Core 与 App 测试、未跑模拟器；
  Codemagic 步骤日志正文未读取（需鉴权）。故"逐项一致/UI 零计算/不写库"等结论由
  **源码逐行对照 + 金标独立重算 + 测试源码阅读**支撑，而非我亲自执行。

#### 最小修复

- 无（未发现 P0/P1/P2）。P3-1 若领导要求，可由执行者做一行次序调整并补一条组合用例。

#### 下一步

- **iOS-6 PASS**；是否进入下一阶段（账单导入 / 导出恢复等）由项目负责人决定。

---

## iOS-7

### Review: 2026-09-16 · iOS-7（自然语言查账）

- 基线：`81a4677`（= `origin/master`，本批单一 commit）
- 任务书：`IOS-TASKBOOK.md` v1.1 §「iOS-7 · 查账（对应 6.6）」；对端基准 = Web `app/services/ask.py`（Stage 4.3/6.6）+ Android `AskService.kt`
- 审查范围：`AskService` / `AskModels` / `AiClients`（查账意图双通道）/ `AiPrompt`（意图 prompt 副本）/
  AI 契约快照（Core）、`AskView` / `AskViewModel` / `MonthlyHomeView`（入口）（App）、
  `AskCrossEndTests` / `AskServiceTests` / `AskViewModelTests`、冻结金标 `crossend/ask/golden_ask.json`、CI 与冻结材料。
  **只读，未修改任何代码**（本文件除外）。
- 结论：**Conditional Pass**（无 P0/P1；2 条 P2 —— 一条需领导确认取舍，一条为过程/文档缺口；另有 4 条 P3）

#### 已确认（独立核对通过）

- **金标为 Web 真源、且未被改动** ✓：`golden_ask.json` 哈希 `F0ACF2E77AA0B7E7…`（与 6.6 记录一致）；
  本批**未改动任何非 iOS 文件**。**我独立重算**：用生成器 `tests/self/stage6_ask_export.py` 的 `build_document()`
  现场重建 → **整份文档与冻结金标逐条一致（45/45 用例，含 `_meta.dataset` 与 `trace`）** ✓ → 金标未漂移 ✓。
- **LLM 只负责 intent / time_type，且不猜不越权** ✓：通道只发送用户问句、只取两个枚举（其余字段丢弃 ✓）；
  `AskIntent` / `AskTimeType` 为**封闭枚举** → 非法值即 `nil` → 服务层**澄清**（金标 B22 非法 intent ✓、B23/B24 非法与 unsupported time_type ✓）；
  `intent=unsupported`（预算/预测类）→ **unsupported** 明确拒绝（文案与基准一致 ✓）。
- **金额与笔数只来自本地账本** ✓：`expense_total` / `income_total` / `balance`（收入−支出）/ `count`（含类目过滤后的笔数 ✓）
  全部由本地行聚合产出 ✓；**全程无写库路径** ✓（金标测试另有"查账不写库"断言 ✓）。
- **本地时间解析 + 与 LLM 时间类型交叉校验** ✓：工作日/上月/今天/近 N 天（阿拉伯与汉字数字、一周/两周词表）/
  指定月（绝对 `YYYY[-/年]M`，或独立 `M月` 取 today 年）/ 起止范围（`到|至|～|~|—|－`、左端可带"从/自"、
  右端支持裸 `N日` 与 `现在/至今`、句末标点截断、**起止颠倒 → 澄清**）——与 Web `_resolve_time` / `_parse_range` /
  `_month_candidates` / `_date_from_token` / `_parse_n_days` **逐句同构** ✓；
  **窗口上界一律截到 today** ✓（本月/上月/指定月/范围 ✓，金标 B07/B11/B13/B21 ✓）；
  本地解析类型与 LLM 声明不一致 → **澄清**（B04 ✓）；多个不同时间表达 → 澄清（B02/B14 ✓）。
- **类目解析与澄清** ✓：按冻结树匹配（节点次序 = 基准的"一级随后其叶子" ✓）；**长名覆盖短名**（稳定排序 ✓）；
  方向冲突 → 澄清（B16 ✓ 文案逐字一致 ✓）；跨方向同名/多候选 → 澄清（B17/B18 ✓）；
  命中一级 → 其全部叶子、命中叶子 → 单叶子 ✓；无叶子 → 澄清 ✓ —— 与 Web `_resolve_category` 逐句同构 ✓。
- **四态与边界** ✓：空文本在**调通道之前**即澄清（B01 ✓）；通道非 dict 形状 → 澄清（B26 ✓）；
  通道异常（unconfigured/unavailable/timeout/bad_response）→ **error**（B27–B30 ✓）；
  非法月份（"13月"）→ 澄清而非崩溃 ✓（见 P3-1）；DAO 读取失败 **抛出**（不混入四态 ✓，与 Android 未受检异常同口径 ✓）。
- **AI 契约仍来自服务端真源** ✓：`AiPrompt.askIntentTemplate` 与服务端 `_ASK_INTENT_TEMPLATE` 逐字一致
  （新增 `AiCrossEndTests` 用例比对快照 ✓）；**我在本机运行 `generate_ai_contract.py --check` → "与服务端源码一致"** ✓
  （该 `--check` 已在 iOS-4 接入 CI ✓）。通道请求体（`{"text": …}`）与服务端 `/api/gateway/ask-intent` 一致 ✓。
- **UI 零业务计算** ✓：`AskViewModel` 只调 `AskService` 并发布四态 + 文本格式化；调用在 `Task.detached`（后台）✓
  且有 `isAsking` 防重复提交 ✓（`canAsk` 供 UI 禁用 ✓）；`AskView` 仅展示 ✓；底部 IA **未被擅改**（查账作为月报页入口 ✓）。
- **未越界** ✓：未触及预算/导入/导出恢复/同步语义；未改 `ReportService` / `BudgetService` / `TransactionService` ✓。
- **测试与 CI** ✓：实测 **Core 134**、**App 47** ✓；`81a4677` → **success**
  （2026-09-17T02:54:52Z → 02:59:32Z，build `6aab567c7027dd90c7d0c8f7`）✓；`origin/master` = `81a4677` ✓；
  App 步骤为真实 `xcodebuild test` ✓。金标测试逐条比对 45 例（四态 + ok 的 trace ✓），
  另含"空文本不调通道 / 通道只收到问句 / 金额笔数来自本地 / 不写库"等专项断言 ✓。
- **Golden / BLIND / Baseline / schema / migration / seed 未修改** ✓：四道校验
  （frozen 23/0/0、ios contract、AI contract、schema parity）本地全部通过 ✓。

#### P0

- 无

#### P1

- 无

#### P2

- **P2-1「bad_response」的四态归类与冻结口径不一致（需领导确认取舍）**：
  冻结金标把两类情形**分开**：模型返回**非 dict 形状** → `clarify`（B26 ✓）；LLM 层报
  **`bad_response` 错误** → `error`（B30，期望 `error_code=bad_response` ✓）。Web `ask_ledger` 亦如此
  （`LLMError` → error ✓）。
  但 iOS 的两个**生产通道**把"**解析不出来的模型输出**"统一映射为 `IntentOutcome.badResponse`：
  `DeepSeekAskIntentClient`（模型 content 无法解析）与 `GatewayAskIntentClient`（网关返回
  `error_code=bad_response`）都会走 `badResponse` → 服务层转 **clarify**（"没能理解你想查什么，请换个说法"）。
  即：**金标所定义的 B30 语义只能由测试桩（`.failure(code:"bad_response")`）触发，真实链路上永远走不到**。
  影响：模型/网关真的返回垃圾时，用户被告知"换个说法"（应重试/稍后再试），与 Web 口径相反；
  在冻结判卷口径里 clarify 与 error 是两种不同结果。Android 侧注释显示这是**两端一致的刻意选择**
  （"bad_response → 服务层澄清，而不是编答案"），故**属需领导确认的取舍**：
  接受（作为 App 侧统一口径，建议写入边界说明）或改为与 Web 一致（→ error）。
- **P2-2 `PROGRESS.md` 未记录 iOS-5 / iOS-6 / iOS-7**：实测三个字符串在 `PROGRESS.md` 中出现次数均为 **0**，
  且这三批的 diff 均未触及该文件。项目的"双账本"闭环（`REVIEW-RULE.md` §13/§15）要求执行者同步更新
  `PROGRESS.md`（执行事实）；目前 iOS-5 起只有 Reviewer 侧记录（`Reviewer.md`）与提交信息。
  属过程/文档完整性缺口（不影响代码正确性）：建议补记这三批的执行事实，或由领导明确改为"以提交信息为准"。

#### P3（记录性；**不建议本批处理**）

- **P3-1 两条已如实标注的实现差异（我逐条复核认可）**：
  ① 正则数字类用 ASCII `[0-9]`（对齐 Android `\d`）而 Web 的 Python `\d` 会额外接受 Unicode 数字
  （如全角"２０２６-０３"）——与我在 iOS-1b 记录的同族差异一致，方向更保守；
  ② 非法月份（如"13月"）Web 在该输入上会抛异常（无冻结行为 ✓ 我已在 Web 源码确认：
  `_BARE_MONTH_RE` 分支不过滤 1..12 → `date(y, 13, 1)` 抛 ValueError），Android 与 iOS 选择**澄清而非崩溃** ✓。
  两条均**不可由冻结样本触发** ✓，且 iOS 已在源码头注明 ✓。
  （说明：本轮我只在仓库内找到这 **2** 条书面差异；领导提到的"3 个取舍"中的第 3 条若另有所指，
  **我未能在仓库内定位**，如实标注。）
- **P3-2 查账走"全表读取 + 内存过滤"**（`dao.transactions()` 后按日期/类目过滤）：与 Web 的 SQL 过滤**语义等价**，
  性能特征不同（沿用报表/预算的同一模式 ✓）。
- **P3-3 DAO 异常以"抛出"表达**（不属四态之一）：与 Android 未受检异常同口径；Web 侧同为异常传播 ✓。
- **P3-4 测试比较器为各批次各自私有的递归比较器**（`AskCrossEndTests` 注释说明"不抽公共文件以避免改动前几阶段已复核的测试文件"）✓
  —— 理由成立，属可接受的重复；容差 1e-6 对整数分为主的字段不会掩盖真实差异 ✓。

#### 需要领导决定

- **P2-1**：接受"bad_response → 澄清"这一 App 侧统一口径（建议补入边界说明），或要求与 Web 对齐为 error。
- **P2-2**：`PROGRESS.md` 是否补记 iOS-5/6/7（或明确改为以提交信息为准）。

#### 独立验证

- **独立重算金标**：`stage6_ask_export.build_document()` 现场重建 → 与冻结金标**整份一致（45/45）** ✓。
- 逐行对照 Web `ask.py`（`ask_ledger` / `_resolve_time` / `_month_candidates` / `_parse_range` /
  `_date_from_token` / `_parse_n_days` / `_resolve_category` / `_clarify`）与 iOS `AskService`（432 行）、`AskModels`；
  并核对金标 B26/B30 的桩语义（`make_llm`：ok / bad（非 dict）/ error（LLMError））与期望状态。
- 核对服务端 `_ASK_INTENT_TEMPLATE` 与 iOS 常量；**本地运行 AI 契约 `--check`** → 一致 ✓；
  核对 `/api/gateway/ask-intent` 的请求字段与 iOS 客户端一致 ✓。
- 阅读 `AskCrossEndTests`（45 例 + trace + 空文本不调通道 + 不写库）、`AskServiceTests`（308 行边界）、
  `AskViewModelTests`（8 条 UI 行为）；计数 Core 134 / App 47。
- 范围核对：`git diff --name-only` 仅 iOS 文件；四道冻结/契约校验全部通过；
  `PROGRESS.md` 中 iOS-5/6/7 命中数为 0（P2-2 证据）。
- GitHub check-run（按 SHA）：`81a4677` = success；`origin/master` = `81a4677` ✓。
- **未能独立验证（如实标注）**：本机（Windows）**无 Swift/Xcode** → 未编译、未运行 Core 与 App 测试、未跑模拟器；
  Codemagic 步骤日志正文未读取（需鉴权）。故"四态一致/不写库/UI 零计算"等结论由
  **源码逐行对照 + 金标独立重算 + 测试源码阅读**支撑，而非我亲自执行。

#### 最小修复

- P2-1 若领导选择对齐 Web：把两个生产通道的"解析失败"映射为 `failure(code: bad_response)`（服务层已支持 → error），
  并保留"非 dict 形状 → badResponse"分支（B26 语义 ✓）。
- P2-2：补记 `PROGRESS.md` 的 iOS-5/6/7 执行事实（或由领导明确豁免）。
- P3-* 保持记录。

#### 下一步

- **iOS-7 结论：Conditional Pass**。P2-1 经领导裁决（接受并登记 / 或按最小修复对齐）后，**iOS-7 可以关闭**；
  是否进入下一阶段（iOS-8 导出/恢复等）由项目负责人决定。

### Re-review: 2026-09-17 · iOS-7 P2 处置复核（`b630c45`）

- 复核基线：`b630c45`（= `origin/master`）；对照上一轮 `Conditional Pass`（原 Review 见上，**保留不覆盖**）
- 复核范围：上一轮两条 P2 的处置是否落地、记载是否属实、是否引入新问题。**只读，未修改任何代码**（本文件除外）。
- 结论：**Pass —— P2-1、P2-2 均已关闭，未发现新的 P0/P1/P2**

#### 已确认（独立核对）

- **本批仅改文档、未动代码** ✓：`git diff 81a4677..b630c45 --stat` = **`PROGRESS.md | 47 +`**（单一文件），
  无任何 `.swift` / 测试 / CI / 冻结材料改动 ✓ → P2-1 所述"不改代码"**属实** ✓。
- **P2-1 CLOSED（已登记为既有取舍）** ✓：`PROGRESS.md` 新增段落明确记载
  「P2-1 处置（2026-09-17 领导裁决：接受并登记为已知跨端差异，不改代码）」，
  内容与我的独立结论一致 ✓：生产通道把"模型/网关解析失败（`bad_response`）"映射为 `IntentOutcome.badResponse` →
  服务层 **clarify**；Web `ask_ledger` 对 `LLMError(bad_response)` 为 **error**；影响仅提示语（**不涉及数字正确性**）；
  **冻结金标 B30 在真实链路不可达、只能由测试桩触发**；iOS/Android 一致、与 Web 不同 ✓。
  该段同时说明：**此项即此前"3 个取舍"中的第 3 条**（另两条为源码头注明的 ASCII 数字类正则、非法月份澄清而非崩溃）——
  即上一轮我标注"未能在仓库内定位第 3 条"的问题**已由本条书面登记解决** ✓（记录更正见下）。
- **P2-2 CLOSED（PROGRESS 已补齐且未篡改历史）** ✓：新增 iOS-5 / iOS-6 / iOS-7 三段执行事实，
  我逐项比对其记载与**我自己的独立记录**，**全部吻合** ✓：
  - iOS-5：提交 `2b3994b`/`c02c898`/`e012f06`/`2f73c08`/`293bb15` ✓；
    CI `6aaa4d9a2ab8e4561479ed78`（`2f73c08`）→ Core **91**/App **31** ✓、
    `6aaa5955d75dfd871f339c3c`（`293bb15`）→ Core **91**/App **32** ✓（均与我的核验一致）；
    审查链条**如实保留**：「首轮 **Conditional Pass**（P1-1 环比负号）→ 最小修复 → 复审 **Pass** ⇒ 关闭」✓（**未把 Conditional Pass 写成 Pass** ✓）。
  - iOS-6：CI `6aab47ba907b615574da9554`（`6f3beba`）→ Core **113**/App **40** ✓；结论 **Pass**（无 P0/P1/P2；3 条 P3）✓。
  - iOS-7：CI `6aab567c7027dd90c7d0c8f7`（`81a4677`）→ Core **134**/App **47** ✓；结论 **Conditional Pass**（无 P0/P1；2 P2 + 4 P3）✓，
    并登记 P2-1/P2-2 处置 ✓。
  - **测试计数复算**：Core 134 = 113 + Ask 金标 7 + 服务边界 13 + 契约 prompt 1（= 21 ✓）；
    App 47 = 40 + 7 ✓（`AskViewModelTests` 实测 **7** 条）——文中"增 21 / 增 7"**准确** ✓。
  - **对缺失历史的处理如实** ✓：该段声明"iOS-2/3/4 的 PROGRESS 条目缺失属历史事实，本次不追溯改写"；
    我核对 `PROGRESS.md`：`iOS-3` 命中 0 次、`iOS-2`/`iOS-4` 各 1 次（**均出自该段自身文字**），
    即确无 iOS-2/3/4 小节 ✓ → 说明**没有编造历史**，只是补记了缺失部分 ✓。
- **未引入新的 P0/P1/P2** ✓：本批为纯文档提交，不改代码/测试/CI 语义，
  iOS-7 的技术状态与上一轮核验时**完全相同**（金标、契约、四态口径均未变动）✓。
- **冻结与范围** ✓：未触及 Golden / BLIND / Baseline / schema / migration / seed ✓；
  未越界（无导出/恢复、无预算/导入改动）✓；四道校验（frozen / ios contract / AI contract / schema parity）本地仍全部通过 ✓。

#### P0 / P1 / P2

- 无（上一轮 2 条 P2 均已关闭；本批未引入新的 P0/P1/P2）

#### P3（记录性；**不建议本批处理**）

- **P3-1 补记未列出早期 iOS-5/6 提交的 CI 失败记录**：`2b3994b`/`c02c898`/`e012f06`（iOS-5）与
  `cdd14c2`/`4cbe75f`/`49d724d`（iOS-6）当时均为 **failure**（我在对应 Review 中如实保留）。
  本次补记只列了最终成功的 build —— 属**漏记而非改写**（无一句与事实相反）✓，建议后续如需与 Reviewer.md 完全对齐可补一行。
- **P3-2 `b630c45` 无 CI 记录**：该提交的 check-runs 数为 0（纯文档改动，CI 未产出记录或未触发）。
  不影响本阶段结论（无代码/测试变更）✓，仅记录。
- **P3-3 上一轮 iOS-7 的 4 条 P3 保持 deferred** ✓（ASCII 数字类正则与非法月份澄清两条已在源码头注明 ✓；
  查账"全表读取 + 内存过滤" ✓；DAO 异常以抛出表达 ✓；各批次私有比较器 ✓）；
  其中"第 3 个取舍未能在仓库内定位"一条**本轮已由 P2-1 登记消除** ✓（更正记录：该取舍确为执行者已识别项，此前只是未落到仓库文本 ✓）。

#### 需要领导决定

- 无。（P2-1 已按领导裁决"接受并登记"落地；P2-2 已补记。）

#### 独立验证

- 读取 `81a4677..b630c45` 全量 diff（仅 `PROGRESS.md`，+47 行）并逐句与我的 Review 记录比对。
- 复算测试计数（Core 134 / App 47 及两个增量）、复算 CI buildId 与结论（与 `gh api` 独立取得的记录一致）。
- 核对 `PROGRESS.md` 中 iOS-2/3/4 的命中情况以验证"缺失属历史事实"的表述。
- 四道冻结/契约校验本地全部通过；`git diff --name-only` 确认无代码文件改动。
- **未能独立验证（如实标注）**：本机（Windows）**无 Swift/Xcode** → 未编译、未运行测试；
  Codemagic 步骤日志正文未读取（需鉴权）。本批为文档改动，故此项不影响结论 ✓。

#### 最小修复

- 无（两条 P2 均已按要求处置；P3-1 属可选补记）。

#### 下一步

- **iOS-7 结论更新为 PASS，原 P2-1 / P2-2 关闭 ⇒ iOS-7 可以关闭**；
  是否进入下一阶段（iOS-8 导出/恢复等）由项目负责人决定。

---

## iOS-8

### Review: 2026-09-17 · iOS-8（导出/恢复 + 隐私与安全审计）

- 基线：`f441893`（= `origin/master`）；本批 = `f96520d`（主体）+ `78c69c6`（审计断言修复）+ `f441893`（文档收口）
- 任务书：`IOS-TASKBOOK.md` v1.1 §「iOS-8 · 导出/恢复 + 隐私与安全审计（对应 6.7）」；
  对端基准 = Android `core/backup/BackupService.kt`（Web 无该功能）
- 审查范围：`BackupService` / `BackupModels` / `DefaultBackupWriter` / `AiClients`（+9）（Core）、
  `DataSecurityView` / `BackupViewModel` / `MonthlyHomeView`（入口）（App）、
  `BackupServiceTests` / `LedgerEgressAuditTests` / `BackupViewModelTests`、`IOS-8-EVIDENCE.md`、CI 与冻结材料。
  **只读，未修改任何代码**（本文件除外）。
- 结论：**Pass**（无 P0/P1/P2；5 条 P3 记录项）

#### 逐条对照任务书 iOS-8 验收项（独立核对）

- **导出格式 = `bookkeeper-backup` v1（与 Android 逐字一致）** ✓：
  `format` / `version` / `exported_at` / `transactions` / `user_rules` / `budgets`（+ 可选 `account_balance`）✓；
  逐字段与 Android `BackupService.export` **完全相同**（`tx_date`/`tx_type`/`amount_cents`/`category_path`(「一级·二级」)/
  `remark`(可 null)/`pay_method`/`classification_source` ✓；规则 `merchant_token`+`category_path` ✓；
  预算 `scope_type`/`category_path`(一级名或 null)/`amount_cents`/`orphan` ✓），**排序口径相同**
  （`txDate → amountCents → 类目路径`；规则按 token ✓）✓；**不含任何本地 id** ✓（有专项用例 ✓）。
- **导出→恢复往返一致** ✓：Core 用例 `testExportThenRestoreIntoFreshLedgerRoundTripsAllData` ✓ +
  App 用例 `testExportThenRestoreRoundTripsThroughViewModel` ✓（经 ViewModel 全链路往返 ✓）。
- **旧格式（无 `account_balance`）可恢复且不清空余额** ✓：`parse` 对缺失字段返回 `balanceCents = nil` ✓，
  `restore` 只在**非 nil** 时写余额 ✓（与 Android `optJSONObject(...)?.let{}` 同语义 ✓）；
  Core 与 App 两侧各有专项用例（"保留既有余额" ✓）。
- **非法文件零写入** ✓：`parse` 为**纯校验**（不触碰 DAO ✓），任一非法即抛错 ✓；
  用例覆盖**10 种**非法形态（非 JSON / format / version / 交易类型 / 金额 / 日期 / 缺路径 / 规则 / 预算 scope / 预算金额 ✓）
  并断言**零写入** ✓；App 侧另有"非法文件零写入"与"**用户取消恢复不写库**"用例 ✓。
- **单事务恢复、失败整批回滚** ✓：`restore` 全程在 `dao.inTransaction { … }` 内（余额、交易、规则、预算 ✓），
  异常 → 整批回滚 ✓；用例 `testFailureDuringRestoreRollsBackEverything` ✓（注入失败的 writer ✓）。
- **系统文件选择器** ✓：`DataSecurityView` 用 `.fileExporter` / `.fileImporter(allowedContentTypes: [.json])` ✓，
  恢复前经 `pendingPreview` → **`alert("确认恢复？")`** 用户确认 ✓（不静默写库 ✓）。
- **账本不出设备（可审计）** ✓：
  ① **单出口**：源码级扫描断言 `URLSession`/`URLRequest(` **只出现在** `AiClients.swift` ✅、
  6 个客户端都经由同一 `AiHTTP.perform` ✅、端点字面量**精确等于** 4 条（`api/gateway/{suggest,budget-advice,ask-intent}` + `chat/completions`×3）✅、
  无明文 `http://` ✅、主机字面量只有 `api.deepseek.com` ✅（且以"扫描到 >10 个生产文件"防呆 ✅）。
  ② **请求体实测**：用传输层录制器跑**全部 6 个客户端**，断言 `requests.count == 6` ✅（**反空洞** ✓）、
  逐端点字段集合**精确相等** ✅，并以带标记串的本地账本做**反向断言**（备注/商户词/交易日期不出现在任何请求体 ✓）。
  ③ **凭据只在请求头** ✓（Key/Token 不出现在 body ✓）。
  ④ **导出/恢复零网络调用** ✓（同一录制器全程 0 请求 ✓ —— 因 ② 已证明录制器确实能捕获请求，故此断言非空洞 ✓）。
  ⑤ **生产代码零日志** ✓（`print(`/`debugPrint(`/`NSLog(`/`os_log(`/`Logger(` 全零 ✓）。
  ⑥ 依赖边界：SwiftPM 无第三方依赖、App 仅系统框架（本批未新增依赖 ✓）。
- **任务书"不做"项未被违反** ✓：无系统分享/云上传/自动备份 ✓；恢复为**合并**口径（不删除、不清空、不整库替换 ✓）。
- **与 Android 口径逐条对齐** ✓：导入校验（类型/金额 >0/日期/类目路径/规则/预算 scope 与 orphan 规则 ✓）、
  未知类目 → **跳过并计数** ✓、预算按 `BudgetService.setBudget` 覆盖更新 ✓、规则按 token 覆盖 ✓、
  去重沿用冻结口径（金额+日期且备注相同/互为子串；空备注不判 ✓）；
  **孤儿预算计入 `unknownCategoryBudgets`** 与 Android 同口径 ✓（我逐行核对 Android `preview` 的 `budget.orphan || …` ✓）。
  两处 iOS 侧差异均**无误导**：iOS 不导出 `gate_counters`（Android 解析忽略未知字段、iOS 亦忽略 → 双向兼容 ✓）、
  iOS 用 `strictDate` 额外校验"日在该月内"（Java `LocalDate.parse` 本就严格 → 行为一致且更稳 ✓）。
- **未越界** ✓：`git diff 81a4677..f441893 --name-only` 中**非 `ios/` 文件只有** `IOS-8-EVIDENCE.md`（新增证据文档）
  与 `PROGRESS.md`（执行者账本）✓ → **Golden / BLIND / Baseline / Schema / migration / seed / Web / Android 均未改动** ✓。

#### 测试与 CI（独立核对）

- 实测计数：**Core 150**（= iOS-7 的 134 + `BackupServiceTests` 11 + `LedgerEgressAuditTests` 5）✓、
  **App 53**（= 47 + `BackupViewModelTests` 6）✓ —— 与证据文档及汇报一致 ✓。
- **GitHub check-run（按 SHA 独立取得）**：`78c69c6` → **success**，buildId **`6aab712bc8d8f482e78c0075`** ✓
  （与 `IOS-8-EVIDENCE.md` 记载逐字一致 ✓）；`f96520d` → **failure**，buildId `6aab6fc69a4678aed7730cc6` ✓
  （与证据文档"失败历史如实保留"的记载一致 ✓ = 审计端点断言误命中文档注释 → `78c69c6` 修复为精确抽取
  `appendingPathComponent` 字面量 ✓ —— 该修复消除了"被注释满足"的假通过风险 ✓）；
  `f441893`（纯文档）→ 无 check-run（见 P3-1）✓。

#### P0

- 无

#### P1

- 无

#### P2

- 无

#### P3（记录性；**不建议本批处理**）

- **P3-1 纯文档提交不产生 CI 记录**（`f441893`，以及此前的 `b630c45`）：最终代码的验证锚定在
  最后一个代码提交的构建上（本批为 `78c69c6` 的 `6aab712bc8d8f482e78c0075` ✓，证据文档已如此记载 ✓）——非阻塞。
- **P3-2 "账本不出设备"的证据形态**：单出口结论由**源码文本扫描** + **传输层录制**共同支撑；
  因项目**零第三方依赖**（多次复核确认 ✓），该结论成立；真机系统层行为不在其覆盖范围（见 P3-4）✓。
- **P3-3 备份文件不加密**、恢复为**合并**口径、`gate_counters` 不在 iOS 导出内 —— 三项均**不在 iOS-8 范围**，
  执行者已在 `IOS-8-EVIDENCE.md`「五、已知限制」如实登记 ✓（不自行扩范围 ✓）。
- **P3-4 真机未验证**：系统文件选择器交互与 Keychain 需在真机阶段复验（本机无设备、CI 仅模拟器 ✓）——
  沿用 iOS-0 起的既定限制，已在证据文档登记 ✓。
- **P3-5 导出未设大小/条目上限**（整串 JSON 一次性生成与解析）：个人账本规模下无实际影响，记录性。

#### 需要领导决定

- 无。（P3-1~P3-5 均为记录项；P3-3 的三项范围外能力如需立项属后续阶段决策。）

#### 独立验证

- 逐行阅读 `BackupService`（341 行）/`BackupModels`/`DefaultBackupWriter`，并与 Android `BackupService.kt`（391 行）
  的导出字段、排序、导入校验与默认值、preview 计数、writer 抽象逐项对照。
- 阅读 `BackupServiceTests`（11 条）/`BackupViewModelTests`（6 条）用例清单与关键断言；
  逐行阅读 `LedgerEgressAuditTests` 的源码扫描与传输层录制实现，核对**反空洞性**（`requests.count == 6`、
  扫描文件数下界、端点精确集合、标记串反向断言）。
- 核对 App 流程：`fileExporter` / `fileImporter` / `alert("确认恢复？")` / `pendingPreview` / 取消不写库。
- 核对 `IOS-8-EVIDENCE.md` 的结论与限制清单，并**用 GitHub check-run 独立确认其记载的两个 buildId 与结论**。
- 范围核对：非 iOS 文件仅 `IOS-8-EVIDENCE.md` + `PROGRESS.md`；四道冻结/契约校验本地仍全部通过 ✓。
- **未能独立验证（如实标注）**：本机（Windows）**无 Swift/Xcode** → 未编译、未运行 Core 与 App 测试、未跑模拟器；
  Codemagic 步骤日志正文未读取（需鉴权）。故"往返一致/零写入/回滚/不出设备"等结论由
  **源码逐行对照 + 测试源码阅读（含反空洞性检查）+ 对端实现对照 + check-run** 支撑，而非我亲自执行。

#### 最小修复

- 无（未发现 P0/P1/P2）。

#### 下一步

- **iOS-8 PASS**；是否进入 iOS-9（收口与跨端一致性报告）由项目负责人决定。

---

## iOS-9

### Review: 2026-09-17 · iOS-9（收口与跨端一致性报告 + 遗留项统一收口）

- 基线：`8d2c68d`（= `origin/master`）；本批 = `7e856b9`（报告 + PROGRESS）+ `8d2c68d`（B-1/B-2/B-3 与 AI 模式登记）
- 任务书：`IOS-TASKBOOK.md` §「iOS-9 · 收口与跨端一致性报告（对应 6.9）」+ 2026-09-17 领导裁决（B-1/B-2/B-3、AI 模式、使用指引）
- 审查范围：`IOS-9-CROSSEND-REPORT.md`（新增）、`PROGRESS.md`、`STAGE6-CROSSEND-VALIDATION-BOUNDARY.md`（+15）、
  `FrozenAssetIntegrityTests.swift`（19 行改动）；以及上述四项裁决的落地情况。**只读，未修改任何代码**（本文件除外）。
- 结论：**Conditional Pass**（无 P0/P1；1 条 P2 遗留项 + 4 条 P3）—— iOS-9 的**收口材料本身完整且诚实**，
  但"AI 模式用户不可见/用户不配置 API"这一裁决**在代码上尚未达成**，需领导确认处置时机。

#### 逐项核对（独立验证，未采信汇报）

- **B-3 子金标哈希基线：已收口** ✓
  - 边界文档 §6.1.2 新增 5 条 `路径：SHA-256` 内联登记，**纯追加、未改动任何既有条目** ✓
    （我核对了 diff：主金标 `EEBB8E32…`、规则资产 `893027BC…` 等原有行**上下文未变** ✓）。
  - **5 个登记值经我独立复算（raw 原样形态）逐一命中** ✓：
    ask `F0ACF2E77AA0B7E7F7FA53FC…D3D9EF12`、budget `2C6DF129507CE935378D0E05…D81741`、
    import `1E3B6A8EB6A8E562DD6DAA8A…1712F7`、manual `5005A7114A9B551487B3102E…A8A76C`、
    report `9E2723B7955402F605D7BAA0…27B2FE` ✓（后四个与我此前各阶段独立记录一致 ✓）。
  - **6 份是否全部实际参与校验：是** ✓ —— `FrozenAssetIntegrityTests` 由"仅主金标"扩展为**循环全部 6 份**：
    存在 ✓ + 合法 JSON ✓ + `expectedHash(inBoundaryDocFor:)`（**缺失即 XCTUnwrap 失败** ✓）+
    `matchesRecordedHash`（原样/LF/CRLF 三形态等价 ✓）✓；**我实跑 `verify_frozen_assets.py` → 28 项通过 / 0 失败**
    （原 23 项 + 新增 5 项 ✓，与该脚本"解析边界文档即自动纳管"的机制一致 ✓）。
  - **金标 JSON 零修改** ✓：本批改动文件仅 4 个，**未含任何 golden** ✓；5 份金标当前哈希与 6.3/6.4/6.5/6.6 各阶段记录一致 ✓。
  - 落实证据：`8d2c68d` 的 CI **success**（build `6aab924814e2a3f28a9c8ab9`）✓ —— 即**新的 6 份哈希校验在真实 macOS CI 上通过** ✓。
- **B-2 生物识别锁：保持不实现并已登记** ✓：`ios/**` 生产代码**零命中** `LocalAuthentication`/`LAContext`/biometric ✓；
  报告 §三 B-2 与 §四 均登记为"**iOS/Android 已知能力差异**（Android 6.7 有锁）"，并如实说明任务书 iOS-8 范围未列锁 ✓。
- **B-1 账单导入：仅登记为后续独立阶段，未偷做** ✓：`ios/**` **零导入解析器** ✓
  （grep CSV/XLSX/微信/支付宝 仅命中**支付方式枚举字面量** ✓ 与 `ImportRecord`（去重/备份用 ✓））；
  `RootView` 的「导入账单」仍为占位并标注后续阶段 ✓；报告另**如实指出任务书编号与已执行批次的错位**
  （任务书 `iOS-3 · 账单导入` vs 已执行并复核的「iOS-3」= SwiftUI UI 层 ✓，与 `Reviewer.md` 的 iOS-3 条目一致 ✓）✓ —— 属诚实暴露问题 ✓。
- **使用/验收指引本轮不做** ✓：报告明确"依 2026-09-17 裁决，保持未产出状态"，未产出 ✓（符合裁决 ✓）。
- **AI 模式裁决：代码与裁决**不一致 ✗（见 P2-1）。
- **冻结材料/范围** ✓：本批仅 4 个文件（2 份文档 + `PROGRESS.md` + 1 个 iOS 测试文件）；
  **Golden / BLIND / Baseline / Schema / migration / seed / Web / Android 零改动** ✓；
  边界文档的改动即 B-3 所授权的基线**追加** ✓；四道校验（frozen 28/0、ios contract、AI contract、schema parity）本地全部通过 ✓。
- **测试与 CI** ✓：计数仍为 **Core 150 / App 53** ✓（本批只改测试内部断言、未增删用例 ✓）；
  `8d2c68d` → **success**（`6aab924814e2a3f28a9c8ab9`）✓；报告引用的 iOS-8 构建 `6aab712bc8d8f482e78c0075`
  （Core 150/App 53）经我此前独立确认一致 ✓。

#### P0

- 无

#### P1

- 无

#### P2

- **P2-1「AI 模式」裁决在代码上尚未达成，且登记只覆盖了一半** ✗：
  裁决为「AI 模式**用户不可见**、**用户不配置 API**」；但当前 iOS 仍存在**用户可见入口**：
  ① `AiEntryView.swift:21` 的模式 `Picker("AI 模式")`；② **`AiEntryView.swift:40` 的
  `SecureField("粘贴 API Key…")` + 保存/删除 Key（`AiEntryViewModel.saveKey/clearKey`）**；
  ③ 三个 ViewModel 运行时读取 `UserDefaults["aiMode"]`（`AiEntryViewModel`/`AskViewModel`/`BudgetViewModel`）。
  报告 §四 已**如实披露** ①③ 并给出最小收敛方向（移除 Picker、模式由产品侧固定来源决定 + VM/测试调整）✓，
  但**未披露 ②（用户自行配置 API Key 的入口）** ✗ —— 而 ② 恰恰是"用户不配置 API"这半句裁决的直接对象 ✗。
  **定性**：这是**已如实登记但未修复的遗留实现差异**（非新引入；源自 iOS-4，当时为 P3 并"请领导确认"），
  属**需最小修复**项，**不阻塞 iOS-9 作为文档/收口阶段的关闭**，但在宣称"AI 模式用户不可见"达成之前必须修掉。
  **最小修复**：移除/隐藏模式 `Picker` 与 Key 输入入口（模式改由产品侧固定来源决定），并同步 ViewModel 与用例；
  **并补齐 ② 的书面披露**。执行者已将修复**顺延**（"留待后续阶段或领导指示"）——该顺延需领导确认（裁决只定了目标状态，未定时机）。

#### P3（记录性；**不建议本批处理**）

- **P3-1 边界文档的基线追加属"冻结基线扩展"**：本次是 B-3 授权的纯追加 ✓；提示后续若需改动这 5 条登记值，
  仍应走与主金标相同的获批流程（记录，不需要动作）。
- **P3-2 测试名与语义已不完全对应**：`testCrossEndGoldensExistAndMainGoldenMatchesRecordedHash` 现已校验**全部 6 份**；
  因 iOS-0 证据与归档 CI 日志引用原名而**刻意保留**（注释已说明 ✓）—— 属可接受的历史包袱 ✓。
- **P3-3 纯文档提交不产生 CI 记录**（`7e856b9`，以及此前 `f441893`/`b630c45`）：验证锚定在最后一个代码提交的构建上；
  报告引用的是 iOS-8 的构建，而**实际最新全绿为 `8d2c68d` 的 `6aab924814e2a3f28a9c8ab9`**（我已独立确认 ✓）——
  建议后续引用后者（记录，非阻塞）。
- **P3-4 差异清单的分类措辞**：报告把"AI 模式切换"列入"**已登记并接受**的三端差异（8 项）"，
  但其真实状态是"**已裁决应改、尚未改**" ✗ —— 建议改列为待办遗留项，避免读者误以为该项已获接受。
  （其余"已接受"7 项我逐条核对，均为**确有裁决/确有登记**的差异 ✓，分类无误 ✓。）
- 沿用既有开放项 ✓：6.8 门禁计数未实现（导出不含 `gate_counters`，双向解析忽略未知字段 → 兼容 ✓）、
  真机冒烟证据后置（本机无设备 ✓）、以及各阶段已登记的 P3（首页聚合等）—— 均已在报告/PROGRESS 中如实登记 ✓。

#### 需要领导决定

- **P2-1**：是否接受执行者对该遗留项的**顺延**（"本轮不开发"），还是要求**立即最小修复**（移除模式 Picker + Key 入口）；
  无论哪种，都应补上"用户可自行配置 API Key"这一半的**书面披露**与处置结论。

#### 独立验证

- 读取 `f441893..8d2c68d` 全量 diff（4 文件）并逐行核对边界文档的**纯追加**性质（既有条目上下文未变 ✓）。
- **独立复算 5 份子金标 raw 哈希**并与登记值逐条比对（全部命中 ✓）；核对 5 份金标在本批**未被改动** ✓。
- 阅读 `FrozenAssetIntegrityTests` 改动（循环 6 份 + 缺登记即失败 + 三形态等价 ✓）；**实跑** `verify_frozen_assets.py` → **28/0** ✓。
- 机读检查 B-1/B-2 的"未实现"（`ios/**` 无导入解析器、无 `LocalAuthentication` ✓）；
  机读定位 AI 模式的**用户可见入口**（Picker / SecureField / `UserDefaults["aiMode"]` ✓）。
- 核对 `IOS-9-CROSSEND-REPORT.md` 与 `PROGRESS.md` 的登记口径与我的既有记录一致 ✓（含任务书编号错位的如实暴露 ✓）。
- GitHub check-run（按 SHA）：`8d2c68d` = success（`6aab924814e2a3f28a9c8ab9`）；`7e856b9` 无记录（见 P3-3）✓；
  测试计数 Core 150 / App 53 ✓。
- **未能独立验证（如实标注）**：本机（Windows）**无 Swift/Xcode** → 未编译、未运行 Core 与 App 测试、未跑模拟器；
  Codemagic 步骤日志正文未读取（需鉴权）。故"6 份哈希校验通过"由 **CI 结论 + 我本地实跑 Python 校验（28/0）+ 源码阅读**支撑 ✓。

#### 最小修复

- P2-1：移除/隐藏 AI 模式 `Picker` 与 API Key 输入入口（模式由产品侧固定），同步 ViewModel/测试；补齐书面披露。
- P3-* 由领导决定是否顺延。

#### 下一步

- **iOS-9 结论：Conditional Pass**。P2-1 经领导明确（接受顺延 / 要求立即最小修复）后，**iOS-9 可以关闭**；
  iOS 侧 MVE 的跨端一致性收口材料本身**已完整、可复核、无虚报** ✓。

---

## Android 0.1.1

### Review: 2026-09-22 · Android 0.1.1 · P0（开工前核查与基线确认）· 事后追溯审查

- 审查性质：**事后追溯审查**。P0 于 2026-09-17 23:38 收口（`4b2de9f`），此前**从未**被 Reviewer 审查
  （本文件 `## Android 0.1.1` 章节原以 P1 起始）——本次为该阶段**首次**独立审查，与项目惯常的「阶段内验收」不同。
- 审查基线：仓库 HEAD `1a272b608697fbdd225415d63d11da46c794b000`；Bundle 冻结时间 2026-09-22 18:27:33（`review/p0/`）。
- 审查范围：**P0 阶段**（commit `9e25527` + `4b2de9f`）的边界 / 基线 / 产物 / 历史真实性 / 证据充分性。
  **未审 P1–P5**，对后续阶段不做任何判断。已区分「阶段 P0」与 `REVIEW-RULE.md` §6 的「严重级别 P0」。
- 完整审查记录：`review/p0/P0-REVIEW-REPORT.md`（本次审查的全部证据、复算命令与逐项核对）。
- 结论计数：**0 Blocker / 2 Major / 2 Minor / 4 Observation**。
- **本记录不给出 P0 的 Pass / Conditional Pass / Fail，不将 P0 标记为 PASS / CLOSED。** 是否接受由 Owner 决定。
- 审查方式：**只读**。未修改 `PROGRESS.md`、未修改任何被审材料、未修改 Android / 任务书历史。

#### 已独立验证（未采信 Bundle 结论，均回到仓库原始来源复算）

**基线**
- `dist/bookkeeper-0.1.0.apk` 大小 **2,898,244 bytes**；`sha256sum` 复算
  = `53979D98A6C1551919C9EF14546C21997C20F97A7CFAA1E45C80D3391E222E13`，与 `dist/apk-sha256.txt` 登记值**逐字一致** ✓
- 基线 commit `427db10` 存在且元数据吻合（内容基线 `8197656`）✓

**产物**
- `9e25527` = **1 个文件 +342 行**（仅任务书 v4 入库）✓；`4b2de9f` = **4 个文件 +136 / −1**
  （taskbook v4.1 +3/−1、`PROGRESS.md` +42、`evidence/android-0.1.1/README.md` +24、`baseline-0.1.0-tests.log` +68）✓
- 归档 README = **24 行**、归档日志 = **68 行**，与 `4b2de9f` 的 stat 吻合 ✓
- P0 归档的 2 个文件自 `4b2de9f` 起**未被修改**（`git diff --stat 4b2de9f..HEAD` 为空）✓
- 当前 `evidence/android-0.1.1/` 共 **52 个文件**（P0 贡献 2 个）→ **不等于 P0 状态**，Bundle 已正确区分 ✓

**边界**
- `git diff 427db10..4b2de9f -- android/` **仅返回** `android/app/build.gradle.kts`，且该差异**只是 2 行注释**；
  `versionCode = 1` / `versionName = "0.1.0"` **未变** → **P0 未开始功能编码、未破坏 0.1.0 基线** ✓
- P0 两个 commit 未触碰 `assets/builtin_rules.json`、Gold / BLIND / Baseline / 跨端 Boundary ✓

**历史真实性**
- 当前 `PROGRESS.md` 的 P0 节与 P0 当时**正文逐字一致**，唯一差异为标题层级 `###` → `####` → **P0 记录未被回填、美化或事后改写** ✓
- 当前工作区 `BLOCKED.md` / `PROGRESS.md` / `Reviewer.md` 仍为未提交修改，与 P0 自述连续一致 ✓
- `REVIEW-RULE.md` 自 P0 无提交改动，且与 Bundle 冻结副本**逐字节相同** ✓

**Bundle 完整性**
- 抽样 9 个文件 `sha256sum` 与 `P0-MANIFEST.json` 登记值**全部一致** ✓
- Bundle 主动声明的 N1–N7 / L1–L8 限制经核对**方向性偏差为「偏保守」而非「偏乐观」**：
  未把推测写成事实，未把「未验证」写成「已验证」✓（符合 `REVIEW-RULE.md` §10 宁缺勿错）

**测试证据（可独立支持的部分）**
- 基线**测试类文件数 = 42**（`*Test.kt`）；该目录共 47 个 `.kt`，另 5 个为 `*TestSupport.kt`（含 0 个 `@Test`）✓
- 归档日志显示 `:app:testDebugUnitTest` **实际执行**，且 `29 actionable tasks: 29 executed`（**无 UP-TO-DATE**）
  → 测试**真实执行**，非缓存命中 ✓
- `android/app/build.gradle.kts` 的 `testOptions` 中**无 `ignoreFailures`** → Gradle 遇测试失败会中断构建。
  因此 `BUILD SUCCESSFUL` + 上一条**可独立支持「0 failures / 0 errors」**（就实际执行的用例而言）✓

#### Major（2）

- **F1 · 基线用例数「198」与静态可复算证据「197」不符。**
  P0 记录「42 类 / **198 tests** / 0 / 0 / 4」；本次静态复算 `git grep -o "@Test" 427db10 -- android/app/src/test` = **197**。
  已排除全部放大机制：全仓**无** `Parameterized` / `@RepeatedTest`、**无** `abstract`/`open` 测试基类、
  **无**测试类互继承、support 文件 0 个 `@Test`；归档日志 68 行**不含任何计数行**（仅 Gradle 控制台输出）。
  → 在无参数化、无继承条件下动态用例数应等于静态 `@Test` 数 = 197，与记录 198 **差 1 且无解释**。
  **不影响**「基线构建成功、0 failures / 0 errors」（已由上述测试证据独立支持），仅影响该基线数字的可引用性。
- **F2 · P0 没有专属验收条款，「P0 是否达到验收」无冻结判据。**
  任务书 §5「验收标准」共 **20 条**（已逐条抽取核对），**全部**描述 0.1.1 整版交付物
  （`dist/bookkeeper-0.1.1.apk`、`versionName=0.1.1`、导航改造、首页重构、自绘图表、冻结资产校验等），
  **无一条**可在 P0 阶段被判定；且本文件原无 P0 条目。→ 属**任务书结构层面的流程缺口**，非 P0 执行者违规。

#### Minor（2）

- **F3 · Bundle 将证据目录 50 个新增文件归因于 P5（`0915bd6`），实为 P1–P5 合计新增。**
  逐 commit 统计：`aab54f5` 1 / `b2ea857` 1 / `7683034` 14 / `cba38dd` 7 / `3b9fab5` 23 / **`0915bd6` 4** = 50。
  → 仅影响 `P0-REVIEW-BUNDLE.md` §B1/§E-L8 的**叙述精度**；其实质结论（「当前目录 ≠ P0 状态」）成立 ✓。
  Bundle 自带的 `evidence/p0-recompute-2026-09-22.md` §4 已正确列出全部 6 个 commit。
- **F4 · P0 归档的 `evidence/android-0.1.1/README.md` 对归档日志的「证明范围」描述过宽。**
  该 README 称基线日志「证明改动前基线为 42 类 / 198 / 0 / 0 / 4」，但该日志**不含任何计数行**，
  只能证明「该次构建成功」+「测试任务真实执行」。→ 日志本身有效，但对其证明力的描述过宽。
  **Bundle 自身未重复这一夸大**（§E-L1 已正确指出日志中不含计数行）。

#### Observation（4）

- **F5 · 「4 个 skipped 名单」Bundle 标为无法确认（N2），实际可从基线源码独立佐证。**
  427db10 下含 `Assume.assumeTrue` 门控的测试方法恰为 **4 处**：
  `LiveGatewayIntegrationTest.kt:39,47`（2）、`AskLiveEvalTest.kt:59`（1）、`ImportCrossEndTest.kt:143`（1，与 `:147` 同属一个用例）；
  且全仓 `@Ignore` = **0**（无硬跳过）。与 P0 记录「`LiveGatewayIntegrationTest` 2 / `AskLiveEvalTest` 1 / `ImportCrossEndTest` 1」**逐项吻合** ✓。
  → 这是对 Bundle 结论的**增强**而非否定；但边界须说明：可佐证的是「4 处门控在条件不满足时会跳过」，
  **仍无法**确认 Gradle 当时确实将其计为 `skipped`（该确认仍需 per-test 报告）。
- **F6 · 参考稿记录中的文件名无法与现存文件对应，且无哈希留存。**
  P0 记录称「3 个 PNG 中 `19_52_05` 与 `19_52_20` 字节完全相同」；当前工作区 4 张参考 PNG（均未被 git 跟踪）
  的 SHA-256 **两两不同**，且**不存在**名为 `…19_52_20` 的文件（最接近者为 `…20_11_56`）。
  → 与 Bundle N5 / L6 的「无法确认」判断一致；补充事实：该历史陈述在当前工作区**无法被复现或反驳**。
- **F7 · 「P0」在本仓库至少三种同名异义**：`REVIEW-RULE.md` §6 严重级别 / `PROGRESS.md` Android 0.1.1 阶段 /
  `Reviewer.md:231` 的 Stage 3「S3-P0」。Bundle §A0 已正确辨析前两种；属术语记录完整性问题，不影响本次结论。
- **F8 · P0 从未被独立审查过。** 本文件 `## Android 0.1.1` 章节原以 P1（`Reviewer.md:3245`）起始，
  P0 的产物仅作为 P1 Review 的「基线」一行被**引用**，未被**审查**。→ 本次审查是它第一次被独立核对。

#### 证据缺口（保留，不强行补结论）

- **G1（重要）· 基线用例数 198 的确切来源无法确认。** 静态复算为 197（已排除参数化 / 继承 / support 文件），
  归档无 per-test XML/HTML → **无法独立复算**，差 1 的原因未知。保留事实差异。
- **G6（重要）· 「决策层 2026-09-17 授权 v4.1 修改任务书」无独立记录。**
  已确认 v4 → v4.1 的全部差异**仅 2 行**（§4 白名单 + §10 变更记录），**未改**范围 / 验收条目 / 不做事项 ✓；
  但该授权**只有执行者自述**（PROGRESS / commit message / taskbook 正文），无独立决策记录可查
  → 按 `REVIEW-RULE.md` §3 证据优先级，执行者自述低于 Owner 决定。**Reviewer 不认定其越界，也不认定其合规。**
- **G4（重要）· 工具链实测输出无归档。** 已验证 `C:\Program Files\Java\jdk-17` 与 `E:\leidian\LDPlayer9`
  **路径存在** ✓；但 JDK 版本号（自述 17.0.16）、`adb` 状态、模拟器运行态配置**无独立日志** → 无法确认。
- 另有 5 项非阻断性缺口（G2 skipped 的 Gradle 实际分类 / G3 `--rerun-tasks --no-build-cache` 命令行未见于日志 /
  G5 参考稿哈希清单 / G7 P0 时点工作区快照 / G8 P0 是否有 Owner 验收），详见 `review/p0/P0-REVIEW-REPORT.md` §4。

#### 需 Owner 决定（本次审查提出，D1–D5）

- D1 · P0 的验收依据如何确定（以 P0 自述 6 项目标为准 / 补最小验收条款 / 并入整版 0.1.1 验收）。
- D2 · 基线用例数 198 如何处置（登记差异 / 重跑并归档 per-test 报告 / 明确接受不可复算）。
- D3 · v4.1 修改冻结任务书的授权是否可确认（是否补可追溯的授权记录）。
- D4 · P0 的审查时点定性（接受本次追溯审查结论 / 与其它范围一并验收）。
- D5 · 本次发现是否需回填至 `PROGRESS.md`、是否需在本文件之外另立记录。

#### Owner 处理决定（2026-09-22）

- **不修复项目本体**，不修改 Android / 任务书历史。
- **F1**：**保留事实差异**；能补证则补证，不能解释即标记为「无法确认」；**不擅自改成 197 或 198**。
- **F2**：作为**流程缺口**记录，**不为历史 P0 补造验收标准**。
- **G1 / G6 / G4**：**保留为证据缺口**，不强行补结论。
- **不改写 P0 历史正文**，**不回填修改 `PROGRESS.md`**。

#### 结论与保留

- 计数：**0 Blocker / 2 Major / 2 Minor / 4 Observation**；存在 **3 项重要的无法确认事项**（G1 / G6 / G4）。
- P0 的**边界、基线、产物、历史真实性**均已独立验证成立；**基线构建成功且 0 failures / 0 errors** 可独立支持。
- **本记录不给出 P0 的 Pass / Conditional Pass / Fail，不将 P0 标记为 PASS / CLOSED。**
  是否接受 P0、以及上述 D1–D5，**由 Owner 决定**；Reviewer 不代为裁决。
- 未做的事：未修改 `PROGRESS.md`；未修改任何被审材料；未审 P1–P5；未对后续阶段作任何判断。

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

### Review: 2026-09-22 · Android 0.1.1 · P1（本机偏好 + 「我的」及二级页面 + 底部导航 + 版本号）· 事后独立审查

- 审查性质：**事后独立审查**（回溯）。原 P1 评审（上一条，2026-09-18，第三方 Reviewer，Conditional Pass）系**当时**的阶段结论；
  本条为对**同一阶段**的**独立重新审查**，**不继承亦不推翻**原结论。两条记录**并存保留**，原条目不删不改。
- 审查基线：仓库 HEAD `1a272b608697fbdd225415d63d11da46c794b000`；P1 Bundle 冻结 2026-09-22 19:14（`review/p1/`）。
- 审查范围：**P1 阶段**（`aab54f5`）的范围 / 边界 / 产物 / 实现与任务书一致性 / 版本号与 Manifest /
  测试与构建证据 / 已知问题 / 历史 Conditional Pass 复核。**未审 P2–P5**。
- 完整审查记录：`review/p1/P1-REVIEW-REPORT.md`（全部证据、复算命令与逐项核对）。
- 结论计数：**0 Blocker / 1 Major / 3 Minor / 2 Observation**。
- **本记录不给出 P1 的 Pass / Conditional Pass / Fail，不将 P1 标记为 PASS / CLOSED。** 是否接受由 Owner 决定。
- 审查方式：**只读**。未修改 `PROGRESS.md`、`review/p0/`、P1 Bundle、Android、任务书或设计文件。

#### 已独立验证（未采信 Bundle 结论，均回到仓库原始来源复算）

**产物与版本号**
- `aab54f5` = **40 个文件 / +3200 / −461**（2026-09-18 10:28:47）✓
- **`versionCode = 2` / `versionName = "0.1.1"`**（P1 提交内实测）✓
- **Manifest `<activity>` 11 → 17（+6）**，`exported="false"` × 16；新增 6 项**恰为**
  `ProfileActivity` / `ProfileAccountActivity` / `SettingsActivity` / `HomeModulesActivity` / `ImportExportActivity` / `InfoPageActivity` ✓
- **测试类文件数 42 → 48（+6）**；新增 6 类**恰为** `LocalPrefsTest` / `ProfileUiTest` / `ProfileAccountUiTest` /
  `SettingsUiTest` / `HomeModulesUiTest` / `ImportExportUiTest` ✓

**边界**
- `aab54f5` **未触碰** `core/**`、`data/db/**`、`DraftStore.kt`、Web（`app/`、`tests/`）、iOS（`ios/`）✓
- **未提前做 P2/P3/P4**：`AiEntryActivity` / `LedgerListActivity` / `ReportActivity` / `BudgetActivity` **零改动** ✓
- **底部导航**：5 项 ID 与顺序保持 `report / ledger / record / budget / profile`，第 5 项已改为「我的」；
  `nav_import_label` 资源键 **1 → 0**（已删）✓
- **P2-1 属实**：`BookkeeperApp.kt` 新增 1 行 import + 1 行注释 + 1 行 `AppearanceSupport.apply(this)`
  （**代码 2 行**，与 v4.2「共 2 行」口径一致），确不在 v4.1 §4 白名单内 ✓
- **P2-1 处置闭环属实**：v4.2（`3fc08b4`）§4 第 224 行补入该文件并限定「仅 2 行」，§10 第 345 行登记追认 ✓；
  该收口提交只含 2 个文件（taskbook +2 / `PROGRESS.md` +11）✓

**测试与构建（可独立支持的部分）**
- P1 静态 `@Test` = **220**，分布于 **48** 个文件；`@Ignore` = **0**；
  **无** `Parameterized` / `@RepeatedTest`、**无** `abstract`/`open` 测试基类 ✓
- **4 个 skipped 的名单可从源码结构佐证**：`Assume.assumeTrue` 门控恰为 4 处 ——
  `LiveGatewayIntegrationTest.kt:39,47`（2）、`AskLiveEvalTest.kt:59`（1）、`ImportCrossEndTest.kt:143`（与 `:147` 同用例，1）；
  与 P0 状态**同址同数** ✓
- 「0 failures / 0 errors」在**归档范围内**可支持：日志结尾 `BUILD SUCCESSFUL in 3m 34s` /
  `29 actionable tasks: 29 executed`（无 UP-TO-DATE → 测试真实执行），且 `testOptions` 中**无 `ignoreFailures`** ✓
- 归档日志 `tests-0.1.1-p1.log` = **68 行 / 4633 bytes**，由 `aab54f5` 引入且**唯一触及它的提交就是 `aab54f5`** ✓；
  **该日志不含任何测试计数行** ✓

**记录与 Bundle 完整性**
- **P1 记录未被改写**：P1 节 at-closeout（`3fc08b4`）与当前工作区 P1 节**逐字一致** ✓
- **原 P1 Reviewer 条目未被改写**：与 Bundle 冻结的 `reviewer-p1-excerpt.md` **正文逐字一致** ✓
- **P1 Bundle 完整性**：33 个文件 SHA-256 与 `P1-MANIFEST.json` **全部一致**（0 changed / 0 missing）✓
- **P0 Bundle 未被动过**：19 个文件 SHA-256 与 `P0-MANIFEST.json` **全部一致**（0 changed）✓

**历史 Conditional Pass 复核（未直接继承，逐项 ①–⑩ 复核）**
- ① 本机偏好 4 类与隔离 ② 默认支付方式仅影响新建 ③ 昵称合规且不进导出 ④ 我的 8 条目真实可达
  ⑤ 导入/导出行为等价且**测试迁移而非放宽** ⑥ API Key 唯一落点 ⑦ 底部导航 ⑧ 未提前做 P2/P3/P4
  ⑨ 范围 vs 白名单（P2-1）⑩ 全量测试独立复跑 → **实质结论全部与当前证据一致**，**未发现虚报或夸大** ✓
  （唯 ⑩ 的**用例计数**无法独立复算，见证据缺口 G1）

#### Major（1）

- **F1 · P1 的 Reviewer 结论与其冻结副本均未纳入版本控制（证据耐久性）。**
  `Reviewer.md` 最后一次被提交 = **`63f4b86`（2026-09-14 15:40:43）**，**早于 P1 四天**；已提交版本 = **843 行**
  （仅到 `## Stage 6` + 规则文件 + 完整性说明），工作区 = **4033 行** →
  **约 3190 行（含全部 `## iOS-0`–`## iOS-9` 与 `## Android 0.1.1` P1–P5 的审查记录）从未提交**；
  `git log 63f4b86..HEAD -- Reviewer.md` = **空**；P1 收口提交 `3fc08b4` **不含** `Reviewer.md`；
  `git status` 显示 ` M Reviewer.md`；且 **`review/` 目录整体未被跟踪**（`git ls-files review/` = 0）。
  → P1 关闭所依赖的第三方依据**缺乏持久化保障**。**缓解**：P1 Bundle 已冻结快照且经我验证逐字一致，
  但该快照位于同样未跟踪的 `review/` 下，属**同一风险面内的缓解**。
  **说明**：此为**仓库/流程层面**问题，**不是 P1 实现者的越界或实现缺陷**。

#### Minor（3）

- **F2 · Bundle 对 `Reviewer.md` 变化的归因不准确。**
  Bundle（§B3 快照说明 / `reviewer-p1-excerpt.md` 头部）称「`Reviewer.md` 正被**外部 Reviewer 进程**持续写入…
  本次外部修改是在第 836 行后**插入 3188 行 iOS 评审内容**」。实测：「336 行后 3188 行」实为
  `git diff` **相对已提交 HEAD 的累积差异**（即 F1 所述的 4 天未提交历史），**非单次写入**；
  Bundle 任务期间该文件的**唯一实际变化**是 mtime `2026-09-22 18:57:14`、P1 条目由 **3245** 行下移至 **3373** 行，
  **位移 +128 行**，恰为**新增的 P0 审查记录**（见上一节），**不是** iOS 内容。
  → Bundle 的**处置正确**（两次抽取 + 逐字比对，结论「P1 条目未被改写」经我验证**成立**），仅**归因说明错误**；
  该错误恰好**掩盖了 F1**。属记录准确性问题，**不影响 P1 实现结论**。
- **F3 · Bundle L6 未完整列举 P1 交付物在后续阶段被改动的情况。**
  L6 只举 `ProfileActivity.kt`；实测 P1 的 **6 个 UI 交付类**均在 P4（`3b9fab5`）被改动：
  `ProfileActivity` / `ProfileAccountActivity` / `SettingsActivity` / `HomeModulesActivity` /
  `ImportExportActivity` / `InfoPageActivity`（各 1 次）。
  未受影响（0 改动）：`LocalPrefs.kt` / `AppearanceSupport.kt` / `SettingRows.kt` / `build.gradle.kts` / `AndroidManifest.xml`。
  → Bundle 已在 `reference/code-at-P1/`（13 个 Kotlin）与 `layouts-at-P1/`（5 个 XML）提供**完整 P1 快照**，
  **实际风险已缓解**；仅**披露不完整**。
- **F4 · 静态用例数与记录用例数存在系统性 +1 偏移（P0/P1 两点一致）。**
  | 时点 | 静态 `@Test`（Reviewer 复算） | 记录值 | 偏移 |
  |---|---|---|---|
  | P0 基线 `427db10` | **197** | **198** | +1 |
  | P1 `aab54f5` | **220** | **221** | +1 |
  已排除参数化 / 继承 / `@Ignore`（两点均成立）。偏移在**两个独立时点同向同幅**，
  **不支持**「记录值算错」的解释，而指向某种**一致的计数口径差异**；但**机制未确认**，且无 per-test XML → 仍无法独立复算。
  → **对 P0 审查 F1（198 vs 197）的交叉影响**：P0 当时只有单一数据点；P1 数据点**降低了「198 系记录错误」的可能性**，
  但不改变「无法独立复算」这一结论。**未修改历史数字**（见 Owner 处理决定）。

#### Observation（2）

- **F5 · 「P2-1」在本仓库同名异义**：`63f4b86`（2026-09-14）提交信息中的「P2-1 关闭」指 **Stage 2** 的 P2-1；
  Android 0.1.1 **P1 的 P2-1** 是 `BookkeeperApp.kt` 越白名单（2026-09-18）。二者同名不同义，
  且前者时间上**早于** P1；叠加「P0」已有的三重同义（见 P0 条目 F7），阶段编号与问题编号的命名空间未分离。属检索/记录清晰度问题。
- **F6 · P1 无阶段专属验收条款，但有独立第三方阶段结论**：任务书 §5 的 20 条为**整版 0.1.1 验收**（已于 P0 审查确认），
  **无 P1 专属条款**；与 P0 的**关键差别**是 P1 **有**第三方 Reviewer 结论（Conditional Pass）+ 决策层追认 + 明确关闭动作，
  故「P1 是否达验收」**有判据**。Bundle §A3/L2 已如实记录。

#### 证据缺口（保留，不强行补结论）

- **G1（重要）· 用例计数 `221 tests / 0 failures / 0 errors / 4 skipped` 无法独立复算。**
  静态复算 = 220（48 文件，已排除参数化 / 继承 / `@Ignore`）；归档**无 per-test XML**；系统性 +1 偏移机制未知（F4）。
  第三方 Reviewer 的 XML 统计是**记录**，非原始文件。→ 保留为证据缺口。
- **G3（重要）· P1 的冻结资产校验（§5-19）无执行证据。**
  `ios/tools/verify_frozen_assets.py` **存在**，但 P1 记录与 `evidence/` 中**无 P1 的运行日志**
  → 无法确认 P1 期间该校验是否运行并全绿。**不补造历史记录。**
- **G6（重要）· P1 Reviewer 条目的持久性**：该条目**未提交**（与 F1 关联），
  其「存在」依赖工作区状态，**无法从 git 独立获取**；仅能由本次 Bundle 冻结快照佐证。
- 另有 5 项非阻断缺口（G2 skipped 的 Gradle 实际分类 / G4 P1 未推送故远端无证据 /
  G5 P1 无视觉与真机证据 / G7 环境类不可复现 / G8 未逐文件复核 40 个文件内容），详见 `review/p1/P1-REVIEW-REPORT.md` §4。

#### 需 Owner 决定（本次审查提出，D1–D6）

- D1 · `Reviewer.md` / `review` 未纳入版本控制（F1）是否处理、如何处理。
- D2 · P1 时点取得的「系统性 +1」新证据（F4）是否回补到 P0 记录。
- D3 · P1 是否具备被接受的条件、以何判据。
- D4 · Bundle 的 2 处记录层问题（F2/F3）是否要求修正 Bundle。
- D5 · G3（P1 冻结资产校验无执行证据）是否需登记为已知证据缺口。
- D6 · 本次审查结论是否需回填 `PROGRESS.md` / 本文件。

#### Owner 处理决定（2026-09-23）

- **F1**：`Reviewer.md` / `review` 未纳入版本控制，**记录为流程风险，不阻塞 P1**。
- **F4**：P0 / P1 测试数均存在 **+1 口径差异**，**保留事实，不修改历史数字**。
- **G1**：无 per-test XML，**保留为证据缺口**。
- **G3**：P1 无冻结资产执行证据，**保留为证据缺口，不补造历史记录**。
- **Bundle 中的记录层表述问题**（F2 / F3）**保留审查结论**；必要修正**不影响 P1 实现结论**。
- **P1 按本次回溯 Review 口径进入 Owner Acceptance。**
- **不修改历史 P1 正文**，不修改 Android / Taskbook。
- **暂不修改 `PROGRESS.md`**，**不标记 P1 PASS / CLOSED**。

#### 结论与保留

- 计数：**0 Blocker / 1 Major / 3 Minor / 2 Observation**；存在 **3 项重要的无法确认事项**（G1 / G3 / G6）。
- P1 的**边界、产物、版本号与 Manifest、历史真实性、Bundle 完整性**均已独立验证成立；
  **历史 Conditional Pass 的实质结论与当前证据一致**（①–⑩ 逐项复核），未发现虚报。
- 唯一越界（**P2-1**，`BookkeeperApp.kt` 越出 v4.1 §4 白名单）**事实成立且已按项目流程闭环**（v4.2 追认 + 限定「仅 2 行」）；
  本次审查**不重新裁决该历史处置**。
- **本记录不给出 P1 的 Pass / Conditional Pass / Fail，不将 P1 标记为 PASS / CLOSED。**
  是否接受 P1、以及上述 D1–D6，**由 Owner 决定**；Reviewer 不代为裁决。
- 未做的事：未修改 `PROGRESS.md`；未修改 `review/p0/`、P1 Bundle、Android、任务书或设计文件；
  未审 P2–P5；未对后续阶段作任何判断。

---

### Review: 2026-09-18 · Android 0.1.1 · P2（入口收敛）

- 基线：P2 提交 `b2ea857`（本地；`origin/master` 仍为 `3f5e0f9`，本批未推送）；任务书 v4.2（含 v4.1②③ 裁决）
- 前置更新：上一轮 P1 的唯一 P2-1（`BookkeeperApp.kt` 越出白名单）已由 `3fc08b4`「任务书 v4.2 追认 2 行外观接线」**关闭** ✓
- 审查范围：P2 全量 diff（10 文件）、相关布局/字符串/导航、新增与既有测试、PROGRESS 记录，
  以及**本机强制重跑**的 Android 全量单测。**只读，未修改任何代码**（本文件除外）。
- 结论：**Pass**（无 P0/P1/P2；4 条 P3 记录项）

#### 逐项核对（独立验证，未采信汇报）

- **① 流水页** ✓：`activity_ledger_list.xml` 删除既有「导入」按钮（`list_import` ✓），
  标题行改为「标题 + 右上角查账 chip」；`LedgerListActivity` 中 `list_import → ImportActivity` 接线删除 ✓，
  改为 `list_ask → AskActivity` ✓。新用例 `listDropsImportEntryAndAskChipOpensAskPage` **不只查文案**：
  断言页面内**不存在**「导入」文案 ✓、存在「查账」✓，并 **`performClick()` 后断言
  `nextStartedActivity == AskActivity`** ✓（真实跳转证据 ✓）。
- **② AI 记账页删 5 个入口** ✓：`activity_ai_entry.xml` 整行按钮阵（−47 行）与 `AiEntryActivity` 五处接线一并删除 ✓ ——
  `ai_nav_import`（导入）/ `ai_nav_report`（月报）/ `ai_nav_budget`（预算）/ `ai_nav_security`（数据）/ `ai_nav_ask`（查账）✓；
  机读确认布局与代码中这些 id **零残留** ✓。新用例用**整棵视图树文案**断言这 5 个入口**均不出现** ✓。
- **③ AI 页保留项** ✓：`ai_nav_ledger`（流水 ✓，且用例断言点击后跳 `LedgerListActivity` ✓）、
  `ai_manual`（手动选类目 ✓，用例断言「手动选类目」文案存在 ✓）、候选确认链路（`ai_submit`/`ai_confirm` ✓，
  用例断言「确认记账」存在 ✓）；该页 `submit`/`confirm`/`pickCategoryManually`/`adjustBalance`/
  草稿恢复等**代码零改动** ✓（本批 diff 仅涉及被删的 5 处接线 ✓）。
- **④ 导入唯一入口** ✓：全仓机读 `ImportActivity::class.java` 的**唯一**调用点是
  `ImportExportActivity`（我的 → 导入 / 导出）✓；底部导航、AI 页、流水页均无导入入口 ✓；
  P1 的正面用例 `importRowIsTheOnlyImportEntryAndOpensImportPage` 继续覆盖 ✓。
- **⑤ 隐私与安全定位不变** ✓：`SecurityActivity` **未被本批改动**（不在 diff 中 ✓），
  仍不含导入 / 导出 / 恢复 / API Key（P1 已核验 ✓）；并**新增**一条断言
  「不得出现导入入口」✓（与既有「无输入框、无导出/恢复按钮」并列 ✓）。
- **⑥ 无误删正常导航/文案/功能** ✓：删除的 3 个文案 `list_import` / `nav_import` / `nav_security`
  经机读确认**删除前仅被自身定义引用**（引用数 0 ✓）→ 无悬空资源 ✓；仍被底部导航使用的
  `nav_report` / `nav_budget` 等**未删** ✓；流水页「新增」入口（`list_add`）**保留** ✓（P2 只要求删导入 ✓）；
  余额区块、草稿恢复、模式 B 提示等行为**未动** ✓。
- **⑦ 未提前进入 P3/P4** ✓：本批文件仅 3 个 `ui/**` + 1 个 `res/values/strings.xml` + 3 个测试 + PROGRESS + evidence；
  **HomeActivity / ReportActivity / themes / 全局 UI 文件均未被触碰** ✓，diff 中无任何图表/Canvas 代码 ✓；
  查账入口复用既有 `bg_chip`、未做视觉 2.0 ✓（与"P2 只做入口收敛"一致 ✓）。
- **⑧ 目录级零变更** ✓：`core/**`、`data/db/**`、`data/prefs/**`（含 `DraftStore.kt`）、
  `assets/builtin_rules.json`、Web（`app/`、`tests/`）、iOS（`ios/`）、`build.gradle.kts`（依赖）**全部未出现在 diff 中** ✓。
- **⑨ 全量测试独立复跑** ✓：先清旧结果目录，以
  `:app:testDebugUnitTest --rerun-tasks --no-build-cache --no-daemon --max-workers=1`
  （+ 本机所需的 in-process/JVM 参数）强制重跑 → `BUILD SUCCESSFUL in 3m 37s`、`29 actionable tasks: 29 executed`、
  退出码 0 ✓；由测试 XML **独立统计** = **48 个测试类 / 223 tests / 0 failures / 0 errors / 4 skipped** ✓
  —— 与汇报逐项一致，且与我上一轮 P1 实测（221）相比 **+2**、无下降 ✓。
- **⑩ 新增断言真实有效、未削弱旧测试** ✓：两条新用例都做了
  「视图树文案存在/不存在」+ **点击后 `nextStartedActivity` 目标断言**（跳转级证据 ✓，非文案级走过场 ✓）；
  `SecurityUiTest` 是**新增**一条断言（用例数不变 ✓）；全量从 221 → 223 ✓ 且无任何用例被删除/放宽 ✓。
- **⑪ PROGRESS 记录真实** ✓：P2 段落如实记录范围、提交、测试（48/223/0/0/4 ✓ 与我的复跑一致）、
  已知限制（只做入口收敛、不做视觉重构 ✓；「新增」入口保留 ✓）与**未做事项**；
  明确"未做首页重构、月报自绘图表、全局 UI 2.0（属 P3/P4）" ✓ —— **没有提前记录 P3/P4 完成** ✓。

#### P0

- 无

#### P1

- 无

#### P2

- 无

#### P3（记录性；**不建议本批处理**）

- **P3-1 AI 页的"手动记账"形态**：该页的"手动"是页内 `ai_manual`（**手动选类目**，候选阶段可用），
  **不是**跳转 `ManualEntryActivity` 表单的导航入口；机读确认该页 P2 前后**均无** `ManualEntryActivity` 跳转
  （`ai_nav_manual` 计数 0/0 ✓）→ **非本批删除**，属既有形态 ✓。若领导希望该页提供直达手动记账表单的入口，
  可在 P4 视觉重构时评估（记录，不阻塞）。
- **P3-2 查账入口的视觉**：用既有 `bg_chip` chip 呈现、无硬编码色值 ✓；卡片化/字号字阶等留待 P4 ✓（符合 P2 范围 ✓）。
- **P3-3 本批仍未推送**：`origin/master` = `3f5e0f9`，P2 仅存在本地（`b2ea857` 及其前的 P1/P0 提交）——
  建议在阶段收口时统一推送（记录，非缺陷）。
- **P3-4 文档口径延续**：`3fc08b4` 已把 P1 的 P2-1 以任务书 v4.2「追认 2 行外观接线」关闭 ✓ ——
  该处置属领导裁决 + 文档更新，**不需要**再回退代码 ✓（本轮复核确认代码未被改动 ✓）。

#### 需要领导决定

- 无。（P3-1 若希望"AI 页直达手动记账"，属 P4 排期问题，可届时决定。）

#### 独立验证

- 逐行核对 P2 全量 diff（10 文件）与任务书 v4.2 决策 18/21/24/25 及 v4.1②③ 逐条比对。
- 机读：`ai_nav_*` 的布局与代码残留（0 ✓）、`ImportActivity` 全仓调用点（唯一 = `ImportExportActivity` ✓）、
  被删字符串的引用数（0 ✓）、AI 页可点入口清单与目标 ✓、`SecurityActivity` 未在 diff 中 ✓。
- 逐行阅读两条新用例与 `SecurityUiTest` 的新增断言（含视图树遍历助手与 `performClick` + `nextStartedActivity` 断言 ✓）。
- 阅读 PROGRESS 的 P2 段落并与其实现逐条对照 ✓。
- **本机强制重跑全量单测**（先清结果目录；`--rerun-tasks --no-build-cache`）→ 48 类 / **223** / 0 / 0 / 4，
  `BUILD SUCCESSFUL in 3m 37s`、29/29 executed、退出码 0 ✓，由 XML 独立统计 ✓。
- **如实标注**：未做真机/模拟器人工走查（本批为入口收敛，视觉与真机按 P5 计划 ✓）；未推送状态见 P3-3 ✓。

#### 最小修复

- 无（未发现 P0/P1/P2）。

#### 下一步

- **Android 0.1.1 P2 结论：Pass**，允许进入 **P3（首页完整重构：4 模块显隐渲染 + 移除 AI 卡片 + 全局语义色体系）**；
  是否推进由项目负责人决定。

### Review: 2026-09-22 · Android 0.1.1 · P2（入口收敛）· 事后独立审查

- 审查性质：**事后独立审查**（回溯）。原 P2 评审（上一条，2026-09-18，第三方 Reviewer，**Pass**）系**当时**的阶段结论；
  本条为对**同一阶段**的**独立重新审查**，**不继承亦不推翻**原结论。两条记录**并存保留**，原条目不删不改。
- 审查基线：仓库 HEAD `1a272b608697fbdd225415d63d11da46c794b000`；P2 Bundle 冻结 2026-09-22 20:05（`review/p2/`）。
- 审查范围：**P2 阶段**（`b2ea857`）的范围 / 边界 / 基线 / commit / 六项交付实现 / 是否提前进入 P3-P4 /
  测试与构建证据 / 已知问题 / 历史 Pass 复核。**未审 P3–P5**。
- 完整审查记录：`review/p2/P2-REVIEW-REPORT.md`（全部证据、复算命令与逐项核对）。
- 结论计数：**0 Blocker / 0 Major / 1 Minor / 4 Observation**。
- **本记录不给出 P2 的 Pass / Conditional Pass / Fail，不将 P2 标记为 PASS / CLOSED。** 是否接受由 Owner 决定。
- 审查方式：**只读**。未修改 `PROGRESS.md`、Android、Taskbook、Penpot，亦未修改 P0 / P1 / P2 Bundle。

#### 已独立验证（未采信 Bundle 结论，均回到仓库原始来源复算）

**范围与产物**
- `b2ea857` = **10 个文件 / +237 / −79**（2026-09-18 14:20:49）✓
- **逐文件增删与 Bundle §A4 完全吻合**：`PROGRESS.md` +46；`AiEntryActivity.kt` **+3/−15**；`LedgerListActivity.kt` **+4/−2**；
  `activity_ai_entry.xml` **+1/−46**；`activity_ledger_list.xml` **+31/−13**；`strings.xml` **−3**；
  `AiEntryActivityTest.kt` +45；`LedgerUiTest.kt` +37；`SecurityUiTest.kt` +2；`tests-0.1.1-p2.log` +68 ✓
- 改动面仅 3 个 `ui/**` + 1 个 `res/values/strings.xml` + 3 个测试 + `PROGRESS.md` + 1 个 evidence 日志 ✓
- **版本号未变**：`versionCode = 2` / `versionName = "0.1.1"` ✓；**任务书在 P2 期间未改动**（`git diff 3fc08b4..b2ea857` 为空）✓

**六项交付（逐条核对决策 18 / 21 / 24 / 25 与 v4.1②③）**
- **① 流水页删导入** ✓：布局 id 集合 `list_import` **已消失** ✓
- **② 流水页新增右上角「查账」** ✓：新 id **`list_ask`** 出现；`LedgerListActivity.kt` 改接 `list_ask → AskActivity` ✓；
  **布局中无任何搜索类控件**（决策 21 流水搜索不做）✓
- **③ AI 页删除 5 个入口** ✓：布局 `ai_nav_*` 由 **6 → 1**（仅剩 `ai_nav_ledger`），**恰删 5 个**
  （`import` / `report` / `budget` / `security` / `ask`）；`AiEntryActivity.kt` 中**恰有 5 段接线被删除** ✓
- **④ 导入唯一入口保持** ✓：`ImportActivity::class.java` 在**生产代码**中唯一调用点 = `ImportExportActivity.kt:55` ✓
  （表述限定见 F1）
- **⑤ `SecurityActivity` 未改动** ✓：`SecurityActivity.kt` 与 `activity_security.xml` **均不在 P2 diff 中** ✓
- **⑥ 删除无引用文案** ✓：`strings.xml` 逐条删除恰为 **3 条**（`nav_import` / `list_import` / `nav_security`）；
  仍被底部导航使用的 `nav_report` / `nav_budget` **保留** ✓；流水页「新增」入口 `list_add` **保留** ✓

**边界（P2 未发现任何越界）**
- `b2ea857` **未触碰** `core/**`、`data/**`（含 `data/db/**`、`data/prefs/**`、`DraftStore.kt`）、`assets/**`、
  `build.gradle.kts`、`AndroidManifest.xml`、Web（`app/`、`tests/`）、iOS（`ios/`）✓
- **未提前进入 P3/P4**：`HomeActivity` / `ReportActivity` / `BudgetActivity` / `themes.xml` / `colors.xml` /
  任何图表代码**均未出现在 diff 中** ✓；查账 chip 复用既有 `bg_chip`，未做视觉 2.0 ✓
- **未触碰不做事项**：diff 与布局中均无流水搜索 / 待确认账单 / 通知监听相关代码 ✓

**测试证据（可独立支持的部分）**
- **`@Test` 静态计数：P1 `aab54f5` = 220 → P2 `b2ea857` = 222（+2）**，与「新增 2 个用例」方向与幅度一致 ✓；
  测试**类文件数仍为 48**（只新增方法，未新增类）✓
- **新用例断言真实、非文案走过场** ✓：`LedgerUiTest.listDropsImportEntryAndAskChipOpensAskPage` 断言「导入」不存在、
  「查账」存在，并 **`nextStartedActivity.component.className == AskActivity`**（跳转级证据）；
  `AiEntryActivityTest.aiPageKeepsManualAndLedgerEntriesAndDropsTheRest` 断言保留「手动选类目 / 流水 / 确认记账」、
  「导入 / 月报 / 预算 / 数据 / 查账」五个文案**均不出现**，并对「流水」做 `nextStartedActivity == LedgerListActivity` 断言 ✓
- `SecurityUiTest` 增量为 **+2 行**（1 行注释 + 1 条「不得出现导入入口」断言），**加在既有用例内** → 方法数不变 ✓
- **4 个 skipped 的名单可从源码结构佐证**：`Assume.assumeTrue` 门控 @`b2ea857` 恰为 **4 处**，与 P0 / P1 **同址同数**
  （`LiveGatewayIntegrationTest:39,47`、`AskLiveEvalTest:59`、`ImportCrossEndTest:143`）；`@Ignore` = **0** ✓
- 「0 failures / 0 errors」在**归档范围内**可支持：归档日志结尾 `BUILD SUCCESSFUL in 2m 27s` /
  `29 actionable tasks: 29 executed`（无 UP-TO-DATE → 测试真实执行）✓；该日志**不含任何计数行** ✓

**记录与 Bundle 完整性**
- **P2 记录未被改写**：P2 节 at-P2（`b2ea857`）与当前工作区 P2 节**逐字一致** ✓
- **原 P2 Reviewer 条目未被改写**：与 Bundle 冻结快照 `reviewer-p2-excerpt.md` **正文逐字一致** ✓
- **三份 Bundle 完整性全部成立**：P0 **19/19**、P1 **33/33**、P2 **23/23** 文件 SHA-256 与各自 MANIFEST
  **全部一致**（0 changed / 0 missing）✓

**历史 Pass 复核（未直接继承，逐项 ①–⑪ 复核）**
- ① 流水页删导入+加查账 ② AI 页删 5 入口 ③ AI 页保留 3 项 ④ 导入唯一入口 ⑤ `SecurityActivity` 未改
  ⑥ 误删检查（引用数 0 / 在用文案未删 / `list_add` 保留）⑦ 未提前进入 P3-P4 ⑧ 目录级零变更
  ⑨ 全量测试独立复跑 ⑩ 新断言真实且未削弱旧测试 ⑪ PROGRESS 记录真实
  → **实质结论全部与当前证据一致**，**未发现虚报、夸大或提前记录后续阶段成果** ✓
  （唯 ⑨ 的**绝对用例数**无法独立复算，见证据缺口 G1；**增量 +2 可复算**）

#### Minor（1）

- **F1 · 「`ImportActivity` 全仓唯一调用点」的机读表述在字面上不成立。**
  原 P2 条目 ④ 与 Bundle §B3 / §C-R4 均称「**全仓**机读 `ImportActivity::class.java` 的**唯一**调用点是 `ImportExportActivity`」；
  实测 @`b2ea857` 共 **4 处**：`ImportExportActivity.kt:55`（**唯一生产**调用点）+ `ImportExportUiTest.kt:90` +
  `LedgerUiTest.kt:117`、`:138`（3 处测试引用）。
  → **实质结论成立**（生产代码中导入入口唯一，正是决策 4 / 24 要验证的属性）；
  那 3 处测试是**既有**用例直接以 Robolectric 启动 `ImportActivity` 验证导入解析与确认行为（非导航入口），
  在 P2 **未被修改**，**不构成悬空测试**。故属**证据表述过宽**（应为「生产代码唯一」），**不影响 P2 结论**。

#### Observation（4）

- **F2 · `@Test` 与 XML 用例数在 P0 / P1 / P2 三个时点呈恒定 +1 偏移 —— 建议保留。**
  | 时点 | 静态 `@Test`（Reviewer 复算） | 记录值 | 偏移 |
  |---|---|---|---|
  | P0 `427db10` | **197** | **198** | **+1** |
  | P1 `aab54f5` | **220** | **221** | **+1** |
  | P2 `b2ea857` | **222** | **223** | **+1** |
  三点已排除参数化 / 继承 / `@Ignore`；偏移**同向同幅**，**不支持**「记录值算错」，指向一致的计数口径差异，
  但**机制未确认**且无 per-test XML → 绝对用例数仍**无法独立复算**。**该差异应保留**（可复现事实）。
  P2 Bundle 已如实登记（§B5-N2 / §D-D8），未推断、未改数，**处理得当**。
- **F3 · Bundle 内并列出现两个不同的构建耗时 —— 经核实两者都正确。**
  §B1 时间线记 Reviewer 独立复跑 = `3m 37s`；§C-R9 记归档日志 = `2m 27s`。我实测归档日志结尾确为 **`2m 27s`**；
  二者分属**两次不同的运行**（第三方复跑 vs 执行者归档），**均正确、非矛盾**。属可读性提示。
- **F4 · P2 无阶段专属验收条款，但有第三方 Pass 结论作为判据。**
  任务书 §5 的 20 条为**整版 0.1.1 验收**（已于 P0 审查确认）；三个阶段的可判定性不同 ——
  P0 无第三方结论、P1 为 Conditional Pass、**P2 为 Pass（无 P0/P1/P2）**，故 P2「是否达验收」**有判据**，强于 P0。
- **F5 · Bundle 仍将 `Reviewer.md` 描述为「外部 Reviewer 进程」写入，且未登记其「未提交」状态。**
  实测所谓「行号整体下移」的来源是**本项目自身的审查归档动作**（P0 / P1 独立审查记录插入），
  **并非**未具名的外部进程；归因不准确（与 P1 审查 F2 同源）。
  另：该 Bundle **未登记** `Reviewer.md` 处于未提交状态（经 P1 审查确认，其自 `63f4b86` 后约 3190 行审查记录从未提交，
  且 `review/` 目录整体未被 git 跟踪）。**处置本身正确且更完善**（冻结时间点快照并登记 mtime / size / SHA-256），
  快照与现行文件经我验证逐字一致；该问题**不影响 P2 结论**，且已由 P1 审查登记并获 Owner 决定。

#### 证据缺口（保留，不强行补结论）

- **G1（重要）· 用例计数 `223 tests / 0 failures / 0 errors / 4 skipped` 无法独立复算。**
  静态复算 = 222（已排除参数化 / 继承 / `@Ignore`）；归档**无 per-test XML**；恒定 +1 偏移机制未知（F2）。
  **可独立复算的是增量 +2**。→ 保留为证据缺口。
- **G3（重要）· P2 的冻结资产校验（§5-19）无执行证据。**
  校验脚本存在，但 P2 记录与 `evidence/` 中**无 P2 的运行日志** → 无法确认 P2 期间是否运行并全绿。**不补造历史记录。**
- **G6（重要）· P2 Reviewer 条目的持久性**：该条目**未提交**（与 P1 审查 F1 同源），
  其「存在」依赖工作区状态，**无法从 git 独立获取**；仅能由 Bundle 冻结快照佐证。
- 另有 5 项非阻断缺口（G2 skipped 的 Gradle 实际分类 / G4 P2 未推送故远端无证据 /
  G5 P2 无视觉与真机证据 / G7 环境类不可复现 / G8 未实际运行测试观察跳过行为），详见 `review/p2/P2-REVIEW-REPORT.md` §4。

#### 需 Owner 决定（本次审查提出，D1–D5）

- D1 · F1「全仓唯一调用点」表述是否在后续记录中修正（历史条目按规则不得由 Reviewer 擅自修改）。
- D2 · P0/P1/P2 恒定 +1 偏移是否需要在项目级位置集中登记一次。
- D3 · P2 是否具备被接受的条件、以何判据。
- D4 · G3（P2 冻结资产校验无执行证据）是否需登记为已知证据缺口。
- D5 · 本次审查结论是否需回填 `PROGRESS.md` / 本文件。

#### Owner 处理决定（2026-09-23）

- **F1**：历史 `ImportActivity` 表述过宽，**保留，不修改历史条目**。
- **`@Test` / XML 恒定 +1**：**保留事实差异，不修改历史数字**。
- **G1 / G3 / G6**：**保留为证据缺口**。
- **P2 无需修复。**
- **不修改 `PROGRESS.md`**，**暂不标记 P2 PASS / CLOSED**。

#### 结论与保留

- 计数：**0 Blocker / 0 Major / 1 Minor / 4 Observation**；存在 **3 项重要的无法确认事项**（G1 / G3 / G6）。
- P2 的**范围、边界、产物、六项交付实现、测试证据、历史真实性、Bundle 完整性**均已独立验证成立；
  **P2 是 P0–P2 三个阶段中唯一未发现越界的阶段**。
- **历史 Pass 经独立逐项复核后，实质结论成立**，未发现虚报或提前记录后续阶段成果。
- **本记录不给出 P2 的 Pass / Conditional Pass / Fail，不将 P2 标记为 PASS / CLOSED。**
  是否接受 P2、以及上述 D1–D5，**由 Owner 决定**；Reviewer 不代为裁决。
- 未做的事：未修改 `PROGRESS.md`；未修改 Android / Taskbook / Penpot；未修改 P0 / P1 / P2 Bundle；
  未审 P3–P5；未对后续阶段作任何判断。

---

### Review: 2026-09-18 · Android 0.1.1 · P3（首页完整 UI 重构）

- 基线：P3 提交 `7683034`（本地；`origin/master` 仍为 `3f5e0f9`）；任务书 v4.2（决策 7/8/20/21 + v4.1③）
- 审查范围：P3 全量 diff（10 代码/资源/测试文件 + 证据）、`HomeActivity`/`activity_home.xml`/`strings.xml`、
  新增 `HomeP3Test`(8)/`HomeV1Test`/`SettingsUiTest` 改动、P3 证据目录与 release 构建日志，
  以及**本机两次独立强制重跑**的全量单测。**只读，未修改任何代码**（本文件除外）。
- 结论：**NOT PASS**（P0 无；**1 条 P1**；产品侧 P3 实现经核对**正确**，阻断点全在测试门禁与"抖动修复"证据）

#### 逐项核对（独立验证，未采信汇报）

- **① P3 范围** ✓：改动仅 `ui/HomeActivity.kt`、`res/layout/activity_home.xml`、`res/values/strings.xml`、
  3 个测试文件、PROGRESS 与 `evidence/android-0.1.1/**` ✓；**未新增 drawable、未改 `build.gradle.kts`** ✓。
- **② 首页恰好 4 个模块** ✓：布局仅 `home_block_balance` / `home_block_month_expense` / `home_block_budget` /
  `home_block_recent` 四个块 + `home_all_off` ✓，**无第 5 个模块** ✓；顶部品牌/月份不在模块内 ✓。
- **③ 显隐由既有偏好控制** ✓：`applyModuleVisibility()` 对 4 个模块分别读
  `LocalPrefs.homeModuleVisible(…)`（用既有 `MODULE_*` 常量 ✓），全关时
  `LocalPrefs.visibleModuleCount(this) == 0` → 显示 `home_all_off` 统一空态（文案指引「我的 → 设置 → 首页显示内容」✓，
  底部导航保留 ✓）；`onResume` 重新应用 → 从设置返回即时生效 ✓；**`LocalPrefs`/设置页未被改动** ✓。
- **④ 数据来源** ✓：**本月支出** = `ReportService.buildMonthlyReport(dao.transactions(), catalog,
  ReportService.monthKey(today.year, today.monthValue), today).expenseTotalCents` —— **显式传当月 key** ✓
  （这正是本轮修正的实现缺陷：旧代码用 `month = null` = "最近已完成月" ✗，会把首页显示成上月 ✗；core 零改动 ✓）；
  **预算**只读 `BudgetService.budgetProgress(...).total` ✓，**不与本月支出混合推算** ✓（有用例专门断言
  "未设预算时预算模块空态、但本月支出照常显示" ✓）；余额 ← `BalanceService` ✓；流水 ← `listTransactions(5)` ✓。
- **⑤ 预算三态** ✓：未设置 → `—`/`未设置预算`/空进度条 ✓；正常 → 已花/剩余/使用率（`BudgetService.formatG` 同口径 ✓）+ 进度条 ✓；
  **超预算** → 剩余**不截断**（`money(total.remainingCents)` 为负原样输出 ✓）+ 显示「已超支 · x%」✓，
  进度条宽度单独 `coerceIn(0,1)`（仅影响条宽 ✓ 不影响数字 ✓）。
- **⑥ AI 卡片已移除** ✓：布局/代码/字符串中 `home_ai_card` / `home_ai_title` / `home_ai_hint` **引用数均为 0** ✓；
  `HomeV1Test` 由"断言存在 + 点击跳转"改为"**断言不存在**" ✓（符合决策 20 ✓），其余断言保留 ✓。
- **⑦ 无越界** ✓：`core/**`、`data/db/**`、`data/prefs/**`、冻结资产、Web、iOS、**所有 P4 页面**
  （Report/LedgerList/AiEntry/Budget/Security 等）**均未出现在 diff 中** ✓；无 P4/图表内容 ✓。
- **⑧ 测试/构建/证据一致性**：产品侧用例真实有效 ✓（`HomeP3Test` 8 条的断言均为
  "视图文案 + **与 `ReportService`/`BudgetService` 同源复算** + **账本指纹不变**"级 ✓，非走过场 ✓）；
  release 构建日志 `assembleRelease` **BUILD SUCCESSFUL** ✓，且**我在本地复核产物
  `app-release.apk` = 2,963,212 字节**，与汇报逐字节一致 ✓。
  **但测试门禁未可靠通过** ✗ —— 见 P1-1。
- **⑨ "缺陷已修" vs "抖动修复"**：**本月支出缺陷 = 真修** ✓（代码 + 用例双重确认 ✓）；
  **SettingsUiTest 抖动修复 = 未成立** ✗（见 P1-1）。
- 参考稿差异（绿色余额大卡）✓ 已如实登记 ✓，按本次指示**不作为阻断项** ✓（视觉方向留 P4 ✓）。

#### P0

- 无

#### P1

- **P1-1 全量测试门禁未可靠通过，"SettingsUiTest 抖动修复"未成立** ✗
  - **我的独立复跑（本机，先清结果目录，`--rerun-tasks --no-build-cache --no-daemon --max-workers=1`）**：
    - **第 1 次全量** → `BUILD FAILED`，`231 tests completed, 1 failed, 4 skipped` ✗；
      失败用例 = `com.bookkeeper.app.ui.SettingsUiTest.appearanceHasThreeOptionsAndPersistsWithImmediateEffect`，
      异常 `java.lang.IllegalStateException: The specified message queue synchronization barrier token has not been
      posted or has already been removed.`（`ViewRootImpl.unscheduleTraversals ← dispatchDetachedFromWindow ←
      WindowManagerGlobal.removeViewImmediate`）—— 即该用例**声明已修复的同一类 Robolectric 窗口销毁竞态** ✗。
    - **第 2 次全量（干净重跑）** → `BUILD SUCCESSFUL`，**49 类 / 231 / 0 / 0 / 4** ✓。
    - 该用例**单独运行 3/3 通过** ✓（1m48s / 1m47s / 1m54s）。
    - （另有一次被我作废：与单类循环**并发**运行导致 `Couldn't delete R.jar` 基础设施错误 ✗ —— 与代码/测试无关，不计入。）
  - **结论**：该用例在**全量上下文**下仍会偶发失败 ✗（我 2 次有效全量中 1 次失败 ✓/✗），
    因此提交信息与 PROGRESS 所述"**修正后全量测试连续两次通过**、49 类/231/0 failures"**不能作为稳定性质采信** ✗
    （执行者两次构建日志确为 `BUILD SUCCESSFUL` ✓，但同一机器上可复现失败 ✗）。
  - **最小修复方向**：让该用例的拆除路径确定化（例如在 `destroy()` 前后显式 idle 主 looper、
    或改为"重新 launch 校验持久化"而**不做** AppCompat 重建/销毁路径、或整例改用
    `ActivityScenario` 语义）；修复后**在本机连续 ≥3 次全量**通过方可作为门禁证据（单类通过不足以证明 ✗）。
  - **性质说明（避免误判）**：这是**测试稳定性/证据**问题，**不是 P3 产品缺陷** —— P3 的产品实现本身经核对正确 ✓；
    但项目规则以"全量测试通过"为阶段验收硬项，且本轮**明确以"抖动修复"为交付内容之一** ✗，故按 P1 阻塞。

#### P2

- 无

#### P3（记录性；**不建议本批处理**）

- **P3-1 测试日志不含计数**：两次全量日志正文只有 `BUILD SUCCESSFUL` ✓（Gradle 成功时不打印计数 ✓），
  计数来自 README/提交信息 ✓；建议后续把**测试 XML 统计**（类/tests/failures/errors/skipped）一并归档 ✓，
  便于第三方独立复核（本轮我即因缺此而必须自行重跑 ✓）。
- **P3-2 模块显隐为显式引用 4 个常量**（未遍历 `LocalPrefs.HOME_MODULES`）：当前**完全等价** ✓
  （常量即该列表 ✓），仅在"未来新增模块"时需同步改首页（任务书已禁止第 5 个模块 ✓）——记录。
- **P3-3 与参考稿的视觉差异**：本实现把「本月支出」做成独立模块、余额模块保持 `surface` 卡片
  （参考稿为绿色主色余额大卡内嵌本月已花/剩余）✓ —— 按任务书 v4.1③ 结构以任务书为准 ✓，
  **本次不作为阻断项** ✓，是否调整留 P4 视觉方向决策 ✓。
- **P3-4 360×640dp 下第 4 个模块需滚动**（执行者已如实登记 ✓）；截图用 debug 包（`run-as` 注入演示数据 ✓）✓。
- **P3-5 仍未推送**：`origin/master` = `3f5e0f9`，P1/P2/P3 均在本地 ✓（收口时统一推送）。

#### 需要领导决定

- **P1-1 的处置**：是否要求先修测试稳定性并**连续 ≥3 次全量**通过后再判 PASS/收口（Reviewer 建议如此）✓；
- **P3-3**：P4 是否采用参考稿的"绿色余额大卡"方向 ✓（不阻断本轮 ✓）。

#### 独立验证

- 逐行核对 P3 全量 diff（HomeActivity 的取数与显隐、布局的 4 模块、strings 增删、3 个测试文件的增改）。
- 机读：AI 卡片相关 id/字符串引用数（0 ✓）、首页模块块数量（4 ✓）、被删字符串引用数（0 ✓）、
  P4 页面与 core/data/db/data/prefs/资产/Web/iOS 是否出现在 diff（均无 ✓）、是否新增 drawable/依赖（无 ✓）。
- 逐条阅读 `HomeP3Test` 8 条断言（含"与 `ReportService` 同源复算""账本指纹不变""未设预算不影响本月支出"）。
- **本机两次干净全量强制重跑** + 失败用例单类 3 次复跑 + 失败 XML/堆栈定位 + APK 字节复核（2,963,212 ✓）。
- **如实标注**：失败与通过**均出现在我的同机复跑中**（1 失败 / 1 通过）→ 结论是"**抖动仍存在**"而非"必现失败" ✓；
  未做真机人工走查（模拟器证据由执行者提供 ✓）。

#### 最小修复

- P1-1：按上文方向修该用例的确定性，并在本机**连续 ≥3 次全量**通过后重交证据；
- P3-* 保持记录。

#### 下一步

- **Android 0.1.1 P3 结论：NOT PASS**。P1-1 关闭（全量门禁在本机连续多次稳定通过）后，**P3 可关闭**；
  **在此之前不允许进入 P4** ✓（P1 默认阻塞阶段通过）。

### Re-review: 2026-09-18 · Android 0.1.1 · P3 稳定性修复复核（`cba38dd`）

- 复核基线：`cba38dd`（= 本地 HEAD；`origin/master` 仍为 `3f5e0f9`，本批未推送）
- 复核范围：上一轮唯一 P1-1（`SettingsUiTest` 间歇性 Robolectric teardown race）是否已被**正确且稳定**修复，
  以及 scope / 证据 / 独立连续复跑。**只读，未修改任何代码**（本文件除外）。
- 结论：**PASS —— 原 P1-1 关闭；P3 可以正式关闭**

#### 根因与修复验证（独立复核，非采信汇报）

- **根因判断成立** ✓：修复前 `AskUiTest` 对 7 条用例各调一次 `activity.finish()`（我做静态计数：`finish()` **7 次**、
  `destroy()` **0 次**），即**从未走真实销毁生命周期** → 同沙箱残留控制器 ✓；而 `@Config(sdk=[34])` 使 Robolectric
  沙箱跨测试类复用、AppCompat 的 delegate 静态表随之共享，切换夜间模式时框架去重建这些"已结束"窗口 →
  命中 `ViewRootImpl` 同步屏障已移除的竞态 ✓。**旁证**：我对全部使用 `buildActivity` 的测试类逐一计数，
  其余类 `destroy()` 与 `buildActivity` **均平衡或更多**（relaunch 模式），**仅 AskUiTest 为 0** ✓ —— 与汇报的
  "+2（2 个未销毁）"口径一致 ✓。
- **修复打在半径上且未越界** ✓：
  - `AskUiTest`（+17 行）：新增 `controllers` 列表记录本类创建的控制器，`@After` 中
    `forEach { it.pause().stop().destroy() }` + `shadowOf(Looper.getMainLooper()).idle()`，**先销毁再清理依赖注入/数据库** ✓；
    修复后静态计数 = `buildActivity 2 / controllers.add 2 / destroy 循环 1 处（覆盖 2 个）` ✓；
    **7 条用例的断言与语义逐字未改** ✓（diff 仅新增生命周期登记与注释 ✓，无任何 `assert` 行被删改 ✓）。
  - `SettingsUiTest` 外观用例（+40/−13）：①仍**真实渲染并断言三个选项**，并**新增**「跟随系统 / 浅色 / 深色」
    **文案断言** ✓（增强而非削弱 ✓）、默认选中「跟随系统」✓；②让页面走完真实销毁后，再经**同一视图树上真实挂载的
    监听器**依次触发三选一并逐项断言 `LocalPrefs` 落盘值 **与** `AppCompatDelegate.getDefaultNightMode()` 的
    **即时变化** ✓；③持久化改用「**重新打开页面仍选中已保存值**」验证 ✓ —— 四个验证目标（选项数量/渲染、
    选择、持久化、即时生效）**全部保留** ✓，仅不再让 AppCompat 重建存活页面（框架职责，注释已说明 ✓）。
  - **未跳过/禁用/删除任何测试** ✓：本批新增 `@Ignore`/`assume*` 计数 = **0** ✓；测试总数仍 **231** ✓。

#### 独立执行结果（我本机，串行执行避免 Gradle 并发冲突）

命令：`SettingsUiTest` 单类 ×3；随后 `./gradlew clean :app:testDebugUnitTest --rerun-tasks --no-build-cache`
（+ 本机所需 `--no-daemon --max-workers=1` 与 in-process/JVM 参数）×3，每次由测试 XML **独立统计**：

| 运行 | 结论 | 统计 |
|---|---|---|
| SettingsUiTest run1 | BUILD SUCCESSFUL 2m39s | classes=1 tests=5 failures=0 errors=0 skipped=0 |
| SettingsUiTest run2 | BUILD SUCCESSFUL 2m37s | classes=1 tests=5 failures=0 errors=0 skipped=0 |
| SettingsUiTest run3 | BUILD SUCCESSFUL 2m43s | classes=1 tests=5 failures=0 errors=0 skipped=0 |
| clean full run1 | BUILD SUCCESSFUL 3m45s | **classes=49 tests=231 failures=0 errors=0 skipped=4** |
| clean full run2 | BUILD SUCCESSFUL 3m34s | **classes=49 tests=231 failures=0 errors=0 skipped=4** |
| clean full run3 | BUILD SUCCESSFUL 3m08s | **classes=49 tests=231 failures=0 errors=0 skipped=4** |

→ **3/3 单类 + 3/3 全量（含 clean）全部通过** ✓，满足本轮 PASS 判定门槛 ✓；
且**上一轮失败的那条用例未再复现** ✓（上一轮我 2 次有效全量中 1 次失败 ✗，本轮连续 3 次干净全量均通过 ✓）。

#### Scope 检查

- 本批 diff 仅：`PROGRESS.md`、`test/.../ui/AskUiTest.kt`、`test/.../ui/SettingsUiTest.kt`、
  `evidence/android-0.1.1/p3-stability/**`（含 README + 6 份日志）✓ —— **产品代码零改动**：
  `ui/**`（生产）、`res/**`、`core/**`、`data/**`、`AndroidManifest.xml`、`build.gradle.kts` 均**不在 diff** ✓；
  **未新增依赖** ✓；**未进入 P4** ✓（无任何 P4 页面/图表改动 ✓）；测试总数仍 231 ✓。
- 证据与声称一致 ✓：`p3-stability/` 六份日志（settings ×3、full ×3）**均 BUILD SUCCESSFUL** ✓，
  README 的根因说明、统计口径与修改清单与代码事实相符 ✓。

#### 测试结果

- 见上表：我本机独立复跑 = 单类 3/3、全量 3/3，计数**逐次**为 `49 / 231 / 0 / 0 / 4` ✓。

#### P0 / P1 / P3 findings

- **P0：无。P1：无**（原 P1-1 关闭 ✓）。
- **P3（记录性，不影响结论）**：
  - **P3-1 证据日志正文仍不含计数**（Gradle 成功时不打印计数）：本轮我在脚本中对每次运行即时统计 XML 并输出 ✓；
    建议执行者后续把该统计行一并写入归档日志，便于第三方无需重跑即可核对（延续上一轮建议 ✓）。
  - **P3-2 `SettingsUiTest` 现以"已销毁页面上的真实监听器"触发选择**：这是为绕开 AppCompat 重建
    存活页面这条竞态路径而作的**有意选择**（注释已说明 ✓，契约仍被真实验证 ✓）；它依赖 Robolectric 中
    "destroy 后视图树与监听器仍可用"的语义 —— 记录项 ✓，非缺陷 ✓。
  - **P3-3 3 次通过不等于数学上排除极低概率抖动**：但本轮已从**源头**消除残留（AskUiTest 生命周期收口 ✓，
    且其它测试类经我逐一计数均平衡 ✓），配合 3/3 干净全量通过，判定为"已稳定"✓。
  - **P3-4 本批仍未推送**（`origin/master` = `3f5e0f9`）—— 建议在 P3/P4 之间统一推送（记录 ✓）。

#### 是否允许 P3 正式关闭

- **允许**：根因修复合理 ✓、原测试契约完整（无削弱、无跳过/删除）✓、scope 正确 ✓、
  **独立连续 3 次全量稳定通过** ✓ —— 四项 PASS 条件**全部满足** ✓ ⇒ **Android 0.1.1 P3 正式关闭**，
  **允许进入 P4（其余页面 UI 2.0，含月报自绘图表）** ✓。

#### 独立验证

- 逐行阅读 `cba38dd` 全量 diff（2 个测试文件 + PROGRESS + 证据）并逐条核对断言是否被删改（结论：未删改 ✓）。
- 静态计数复核根因：修复前 `AskUiTest` = `finish() 7 / destroy() 0` ✓；修复后 = 2 个控制器全部登记并在 `@After` 销毁 ✓；
  全仓 `buildActivity` vs `destroy()` 逐类对照（仅 AskUiTest 曾失衡 ✓）。
- **本机串行独立复跑**：SettingsUiTest ×3 + `clean + --rerun-tasks --no-build-cache` 全量 ×3，
  每次以测试 XML 独立统计计数 ✓（结果见上表）。
- Scope 核对：diff 文件清单、是否新增依赖、是否触及产品代码/P4 ✓；证据目录 6 份日志 + README 与事实一致性 ✓。
- **如实标注**：未做真机人工走查（本批为测试稳定性修复，无产品行为变化 ✓）；测试计数口径为"测试用例数"（非方法数）✓。

#### 最小修复

- 无（未发现 P0/P1；P3-* 均为记录项）。

#### 下一步

- **P3 正式关闭**，**允许进入 P4**；是否推进由项目负责人决定。

### Review: 2026-09-19 · Android 0.1.1 · P4（其余页面 UI 2.0）

- 基线：`3b9fab5`（= 本地 HEAD；`origin/master` 仍为 `3f5e0f9`，本批未推送）
- 审查范围：P4 全量 diff（`ui/**` 17 个文件 + `res/**` 20 个文件 + 测试 + PROGRESS + 证据）、
  **真机截图逐张目视**（`evidence/android-0.1.1/p4/screens/` 12 张 与 `budget-ai-manual/shots/` 状态图）、
  以及**本机两次独立 clean 全量复跑**。**只读，未修改任何产品代码**（本文件除外）。
- 结论：**PASS**（P0/P1 无；4 条非阻塞 P4 记录项）⇒ **允许正式关闭**

#### 1. Scope（独立核对）

- 本批改动**仅**：`main/java/com/bookkeeper/app/ui/**`、`main/res/**`、`test/**`、`PROGRESS.md`、
  `evidence/android-0.1.1/p4/**` ✓ —— 机读过滤确认**无** `core/**`、`data/**`、`AndroidManifest.xml`、
  `build.gradle.kts`、`app/`（Web）、`tests/`（Web）、`ios/` ✓。
- **未新增依赖** ✓：两张自绘图表（`PieChartView.kt` / `TrendChartView.kt`）导入仅系统/AndroidX
  （`Canvas`/`Paint` 等）✓；`build.gradle.kts` 不在 diff ✓。
- **未进入新业务功能** ✓：月报「支出/收入/总览」分段切换未实现（执行者已如实登记为超出视觉重构范围 ✓）、
  首页搜索入口未实现（决策 21 不做流水搜索 ✓）；**未新增任何导入流程**（见 §6）✓。
- 工作区中 `Reviewer.md` / `BLOCKED.md` 的改动为 **Reviewer 记录与历史遗留**（`BLOCKED.md` 自 P1 前即已修改 ✓），
  **不属于本批** ✓（本批 diff 未包含这两个文件 ✓）。

#### 2. 四张参考图（方向吸收）

- **第一版浅色 / 深色**：卡片化 + 语义色 + 分组行列表的基座在全部页面统一落地 ✓
  （15 个 `Ui*` style + 语义 token，浅深各一套，布局零硬编码色值 ✓）。
- **第二版浅色**：首页升级为「主色英雄卡（余额）+ 信息密度更高的模块」✓（见 §3）✓。
- **第二版「我的」**：身份区与余额**合并为主色英雄卡** ✓（我目视 `06-light-profile.png`：头像/昵称/账本行 +
  当前余额 + 已花/还能花 + 调整余额同卡 ✓），8 条目 + 底部说明卡 + 右上角设置 ✓。
- **允许的自主优化（记录，不算偏离）**：按任务书 v4.1③ 把「本月支出」做成**独立模块**（而非塞进余额卡）✓；
  月报新增自绘饼图与 12 月柱状趋势（参考图未要求，属合理增强）✓。

#### 3. 首页（真机目视 + 代码）

- **余额为最高信息层级** ✓：主色渐变英雄卡 + 全页最大字号 `¥8,426.50` ✓（`01-light-home.png` / `07-dark-home.png`）。
- **本月支出 / 预算与预算进度 / 最近交易** ✓：本月支出独立卡（含「本月累计（1 日至今）」+ **预算使用 72.8% 进度条** +
  `¥2,184 / ¥3,000` ✓）；本月预算卡（已花/还能花/预算 ✓，含分类预算明细 ✓）；最近交易 + 全部流水入口 ✓。
- **AI 助手卡片已移除** ✓（P3 已核验 `home_ai_card`/字符串引用数 0；P4 未复活 ✓）。
- **首页显示设置仍有效** ✓：`P4` 后 `HomeP3Test`（8 条：默认全开 / 逐个关闭 / 全关空态 / **显隐不改账本数据**）
  在本轮全量中继续通过 ✓。

#### 4. 月报 / 预算（代码 + 真机目视）

- **月报**：支出/收入 + 不可比原因（与 `ReportService` 冻结口径一致 ✓）+ **预算使用进度条** ✓ +
  **自绘环形饼图与图例** ✓（`02-light-report.png`）+ 12 月柱状趋势（代码 + 渲染用例 ✓）。
  **数据来源经核对正确**：`ReportService.buildMonthlyReport` / `alertMonthlyCategories` +
  **`BudgetService.budgetProgress(...).total`（注释明示"只读现有 BudgetService；未设置总预算时为 null（不推算）"）** ✓，
  饼图取 `ReportService.expenseByCategory`、趋势取 `ReportService.trend` ✓ → **UI 零计算** ✓。
- **预算**：总预算卡（金额 + 已用% + 进度条 + 已支出/总预算）✓ + 分类预算行（已用/预算 + 百分比 + 进度条）✓；
  **超预算状态经真机目视正确** ✓（`budget-ai-manual/shots/light/light-budget.png`：交通出行「使用率 500%（已超支）」+
  `剩余 ¥-200.00` —— **负数未截断** ✓，进度条走 `bg_progress_overflow` 变红 ✓）；
  未设置 / 正常态由 `BudgetUiTest` / `P4BudgetAiManualUiTest` 覆盖 ✓；「生成调整建议」链路保留 ✓。
- **无新增第三方依赖** ✓（两图均为 `Canvas`/`Paint` 自绘 ✓）。

#### 5. 记 / 手动记账

- **AI 仍为主操作** ✓：`04-light-ai.png` 中全宽主色「解析」按钮为视觉重点 ✓；AI 解析 / 手动选类目 /
  确认记账链路**全部保留** ✓（用例断言 `解析`、`手动选类目`、`确认记账` 均在 ✓）。
- **「手动记账」入口存在、始终可见、易发现** ✓：位于「解析」正下方的次级按钮 + 说明「不用 AI，自己填金额、类目与日期」✓
  （这是 P2 复核时我记的 P3-1"该页无直达手动记账表单入口"的**回归修复** ✓）。
- **点击直接进入既有 `ManualEntryActivity`** ✓：`ai_manual_entry → Intent(this, ManualEntryActivity::class.java)` ✓，
  并有**点击跳转断言**的防回归用例 ✓。
- **原手动记账业务逻辑未删改** ✓：本批对 `ManualEntryActivity.kt` 仅 **+2 行**（页头返回 `finish()`）✓。

#### 6. 底部导航

- 机读确认五项为 **月报｜流水｜记｜预算｜我的** ✓（`home_nav_report/ledger/record/budget/profile` ✓，
  `record → AiEntryActivity` 仍为中心主操作 ✓）；「我的」替代原导入账单入口 ✓；
  **本轮未新增任何导入入口或导入流程** ✓（`ImportExportActivity` 的改动仅为视觉：分隔符/字号/颜色/内边距 ✓）。

#### 7. UI 真机检查结果（**我实际逐张查看**，非依据自评）

| 查看对象 | 结论 |
|---|---|
| `01-light-home.png` / `07-dark-home.png` | 层级清晰（余额英雄卡 → 本月支出 → 预算 → 流水）；无拥挤；浅深结构一致 ✓ |
| `02-light-report.png` | 支出/收入、预算进度条、环形饼图 + 图例渲染正常、可读 ✓ |
| `04-light-ai.png` | 「解析」为主、「手动记账」次级清晰可辨；场景 chips 与空闲态正常 ✓ |
| `05-light-budget.png` + `budget-ai-manual/.../light-budget.png` | 总/分类进度条正常；**超支**红条 + `¥-200.00` 未截断 ✓ |
| `06-light-profile.png` | 身份+余额英雄卡层级合理；8 条目排版整齐、无拥挤 ✓ |

- **未发现阻塞性 UI 问题** ✓（无遮挡、无截断、无错位、无深浅失配）。
- **非阻塞视觉记录项（不阻塞 PASS）**：
  - 深色首页英雄卡内小标签「当前余额」对比度偏弱（同卡其余文字为高对比白 ✓）；
  - **数字格式跨页不统一**：首页/「我的」用 `¥8,426.50`（千分位 + 两位），月报/预算/AI 页用 `¥2184` / `¥2184.00` / `¥8426.5`（无千分位、位数不一）；
  - 预算总卡进度条在浅色下填充与轨道对比偏弱（20% 时尤其明显）；
  - 首页首屏底部「本月预算」卡被底部导航裁切（属可滚动，P3 已登记）。
  以上均为**视觉偏好/一致性问题**，按本次指示不作为阻断项 ✓，建议 P5 收口或后续迭代统一。

#### 8. 回归与测试

- **无删除/跳过/弱化测试** ✓：本批 `@Test` 删除计数 = **0** ✓；既有两个测试文件的改动为布局适配与新基座下的断言更新 ✓；
  新增 `LedgerP4UiTest`(4) / `P4BudgetAiManualRenderTest`(2) / `P4BudgetAiManualUiTest`(10) 及既有类补充用例 ✓，
  用例均为行为级（含点击跳转断言、渲染用例）✓。
- **我本机两次独立 clean 全量复跑**（`./gradlew clean :app:testDebugUnitTest --rerun-tasks --no-build-cache`
  + 本机所需 `--no-daemon --max-workers=1` 与 in-process/JVM 参数，逐次由测试 XML 统计）：

| 运行 | 结论 | 统计 |
|---|---|---|
| run1 | BUILD SUCCESSFUL 2m51s | **classes=54 tests=257 failures=0 errors=0 skipped=4** |
| run2 | BUILD SUCCESSFUL 2m40s | **classes=54 tests=257 failures=0 errors=0 skipped=4** |

→ **2/2 通过**，与汇报逐项一致 ✓（且 P3 的 231 → P4 的 257 = **+26 用例、+5 类**，无下降 ✓）。
- 执行者登记的两处已知限制（月报分段切换、首页搜索入口）经核对**确属范围外** ✓，非掩盖 ✓。

#### P0

- 无

#### P1

- 无

#### P4 findings（非阻塞，记录项）

- **P4-1 数字格式跨页不统一**（首页/「我的」`¥8,426.50` vs 月报/预算/AI `¥2184`/`¥2184.00`/`¥8426.5`）：
  影响一致观感，不影响数值正确性（数值均来自服务层 ✓）。
- **P4-2 深色首页英雄卡内「当前余额」标签对比度偏弱**；**P4-3 预算总卡浅色进度条填充/轨道对比偏弱**。
- **P4-4 证据覆盖**：12 张页面截图均为**页首视口**，月报的 **12 月趋势图**与预算的**未设置态**未在截图中出现
  （前者由 `P4BudgetAiManualRenderTest` 覆盖 ✓、后者由 `BudgetUiTest`/`P4BudgetAiManualUiTest` 覆盖 ✓），
  建议 P5 补 1–2 张滚动到趋势图/未设置态的截图。

#### 需要领导决定

- 无。（P4-1~P4-3 若需统一，建议并入 P5 收口或后续迭代，不阻塞本批。）

#### 独立验证

- `git show --name-only` 全量过滤：确认改动仅 `ui/**`、`res/**`、`test/**`、PROGRESS、evidence ✓，
  且无依赖/Manifest/gradle/core/data/Web/iOS ✓；`@Test` 删除计数 0 ✓。
- 机读月报页数据来源（`ReportService` + `BudgetService.budgetProgress` ✓，注释明示不推算 ✓）、
  图表导入清单（仅系统/AndroidX ✓）、导航五项 id 与目标 ✓、手动记账入口接线与 `ManualEntryActivity` +2 行 ✓、
  `ImportExportActivity` 仅视觉改动 ✓。
- 逐条阅读手动记账防回归用例（含 `performClick` → `ManualEntryActivity` 断言 ✓）。
- **真机截图逐张目视**（首页浅/深、月报、AI、预算、我的、预算超支态），非依据代码或自评 ✓。
- **本机两次独立 clean 全量复跑**并以测试 XML 独立统计 ✓（结果见 §8）。
- **如实标注**：截图由执行者在雷电模拟器（Android 9 / API 28 / 1440×2560）产出 ✓，我未再跑真机；
  视觉结论基于**对提交归档截图的目视检查** ✓（若需更强证据，可在 P5 用同一脚本复拍比对 ✓）。

#### 最小修复

- 无阻塞项。P4-1~P4-4 为可选改进（建议 P5 处理）。

#### 下一步

- **Android 0.1.1 P4 结论：PASS**，**允许 P4 正式关闭**；是否进入 P5（交付取证与收口）由项目负责人决定。

### Final Acceptance: 2026-09-19 · Android 0.1.1 · P5 最终验收（`0915bd6`）

- 基线：`0915bd6`（= 本地 HEAD；未推送，本轮不要求 push）
- 审查范围：P5 提交内容（8 个文档/证据/登记文件）、交付产物 `dist/bookkeeper-0.1.1.apk`、
  **我本机独立执行的全量单测与 Release 重建**、冻结材料、范围与 Git、PROGRESS/BACKLOG 收口记录、
  P4 真机截图与 P5 证据一致性。**只读，未修改任何产品代码/测试/历史 Reviewer 记录**（本文件除外）。
- 结论：**PASS** —— **满足 Android 0.1.1 Final Acceptance**

#### 实际测试结果（我本机独立执行）

```
cd android && ./gradlew clean :app:testDebugUnitTest --rerun-tasks --no-build-cache
（+ 本机所需 --no-daemon --max-workers=1 与 in-process/JVM 参数；每次由测试 XML 独立统计）
```
→ `BUILD SUCCESSFUL in 3m 56s`，**classes=54 / tests=257 / failures=0 / errors=0 / skipped=4** ✓
—— 与 P5 报告**逐项一致** ✓；较 P4（54/257）无下降 ✓；本批 `@Test` 删除计数 **0** ✓（未删除/跳过/弱化）✓。

#### Release / APK / SHA-256 验证结果

- **我独立重建**：`./gradlew clean :app:assembleRelease` → `BUILD SUCCESSFUL in 9m 1s` ✓；
  产物 `app-release.apk` = **2,992,592 字节** ✓（与交付件同尺寸）；**badging 与我重建件一致**
  （`versionCode='2' / versionName='0.1.1' / launchable-activity=…HomeActivity` ✓）。
- **交付件独立核验**（对文件本身重算 ✓，未采信登记值）：
  `dist/bookkeeper-0.1.1.apk` = **2,992,592 字节**，
  **SHA-256 = `8BD0E5AA3C2570FD29F96FA7D624494D86AE487D1608A8557E0F4AF214DBBE19`** ✓
  —— 与 `dist/apk-sha256.txt`、`evidence/android-0.1.1/release-sha256-0.1.1.txt` 登记值**逐字一致** ✓。
- **独立 badging**（我用 SDK `aapt dump badging` 直接读取交付 APK）✓：
  `package com.bookkeeper.app` / `versionCode 2` / `versionName 0.1.1` / `sdkVersion 26` / `targetSdkVersion 34` /
  `launchable-activity com.bookkeeper.app.ui.HomeActivity` —— 与 `dist/apk-badging-0.1.1.txt` **逐行一致** ✓。
- **APK 非位级可复现**（我重建件哈希 `32B09805…` ≠ 交付件 `8BD0E5AA…`，尺寸相同）✓ ——
  这是 `dist/apk-sha256.txt`「构建与取证注意事项 #4」**已明确登记**的已知性质 ✓，
  故以**交付文件本身**的哈希为准 ✓ ⇒ **非问题** ✓（登记与核验口径正确 ✓）。

#### 冻结资产验证结果

- `verify_frozen_assets.py` → **入库资产 28 项通过 / 0 失败** ✓（我本机实跑 ✓）；`verify_schema_parity.py` → OK ✓。
- Android 侧跨端金标用例（golden 各分组）在**我本机全量 257 项**中全部通过 ✓ ⇒
  **冻结资产 / 金标 / Baseline 未被修改** ✓（P5 提交亦不含任何资产文件 ✓）。

#### 范围与 Git 验证结果

- `git show --name-only 0915bd6` = **仅** `BACKLOG.md`、`PROGRESS.md`、`dist/apk-badging-0.1.1.txt`、
  `dist/apk-sha256.txt`、`evidence/android-0.1.1/{badging-0.1.1.txt, release-sha256-0.1.1.txt,
  tests-0.1.1-final.log, release-build-0.1.1-final.log}` ✓
  ⇒ **无产品代码、无测试、无 res、无数据库/核心业务/冻结资产/其他平台改动** ✓；**未新增功能** ✓。
- **未进入后续方向** ✓：提交文本中出现的「自动记账 / 通知监听」等词均出自"**未进入**……"的**声明句**，
  非实现（全提交为文档/证据，无任何源码 ✓）。
- **未动 `Reviewer.md` / `BLOCKED.md`** ✓（该两者在提交中命中数 = 0 ✓）；工作区中的 `M BLOCKED.md`、
  `M Reviewer.md`（Reviewer 记录）及根目录未跟踪的参考图/研究稿，均为**此前遗留或 Reviewer 自身记录**，
  **不归因于本轮 P5** ✓。
- PROGRESS 的「P5 最终收口」段与 BACKLOG 的「Android 0.1.1（P4）非阻塞记录项（A1–A4）」表 ✓
  与实际一致（含未产出的两张截图登记为 A4 ✓）；**历史 Reviewer 记录完整保留** ✓（本文件 P0–P4 条目未被动过 ✓）。

#### P4 截图与 P5 证据一致性

- P4 真机截图 `evidence/android-0.1.1/p4/screens/`（浅/深各 6 页）与 `budget-ai-manual/shots/` 状态图 ✓
  与 P4 报告描述一致 ✓（我已在 P4 复核中逐张目视 ✓）。
- P5 证据：`tests-0.1.1-final.log`（真实执行 ✓）、`release-build-0.1.1-final.log`（**首行 `AI 模式 = user_key`** ✓、
  `BUILD SUCCESSFUL` ✓）、`badging-0.1.1.txt` ✓、`release-sha256-0.1.1.txt` ✓ —— 与报告及我的独立结果一致 ✓。
- **两张未补拍截图**（月报 12 月趋势完整可见 / 预算未设置态）：已在 PROGRESS 与 BACKLOG(A4) **如实登记为非阻塞** ✓；
  我核对**对应功能确已实现**（`TrendChartView` + 月报布局 + 渲染用例；预算空态断言）✓ ⇒
  按本次验收原则**不作为阻断项** ✓。

#### 发现的问题及阻塞级别

- **阻塞项（P0/P1）：无。**
- **非阻塞项**：
  - 两张补充真机截图未产出（已登记 A4 ✓；功能已实现且被自动化覆盖 ✓）。
  - P4 已记录的视觉一致性记录项（数字格式跨页统一、深色首页标签对比度等，见本文件 P4 条目 P4-1~P4-4）✓
    已在 BACKLOG A1–A3 归档 ✓。
- **已知遗留项（不影响本版交付）**：APK 非位级可复现（已登记口径 ✓）；0.1.0 段的旧分发包说明保留 ✓。

#### 是否满足 Android 0.1.1 Final Acceptance

**满足** ✓ —— 测试（54/257/0/0/4）✓、Release 构建与交付件（versionName 0.1.1 / versionCode 2 /
APK 与 SHA-256 独立复算一致 / badging 独立复核一致）✓、冻结资产 28/0 ✓、范围与 Git 干净 ✓、
文档收口与历史记录完整 ✓、无阻塞项 ✓ ⇒ **Android 0.1.1 正式通过最终验收，可交付**。
是否推送与分发由项目负责人决定（本轮不要求 push ✓）。

#### 独立验证

- 本机 `clean + :app:testDebugUnitTest --rerun-tasks --no-build-cache`（真实强制重跑，XML 独立统计）✓
- 本机 `clean + :app:assembleRelease` 重建 ✓ + 对**交付 APK 文件本身**重算 SHA-256 ✓ + SDK `aapt` 独立 dump badging ✓
- `verify_frozen_assets.py` / `verify_schema_parity.py` 实跑 ✓；`git show --name-only` / `git status` 范围核对 ✓
- 阅读 PROGRESS「P5 最终收口」、BACKLOG A1–A4、`dist/apk-sha256.txt`、四份 P5 证据文件并与我的结果逐项比对 ✓
- **如实标注**：未复跑真机截图（沿用执行者归档截图，我已在 P4 逐张目视 ✓）；未 push（本轮不要求 ✓）。

#### 下一步

- **Android 0.1.1 收口完成**；推送、分发与后续阶段（如账单导入、自动记账等新方向）由项目负责人决定。

---

## UI 2.0（Penpot 设计基线）

> 本节与 `## Android 0.1.1` **是两件不同的事**：Android 0.1.1 的 P0–P5 是**应用代码阶段**；
> UI 2.0 的 Phase 1–3 是 **Penpot 设计基线阶段**。二者同名「P3」但不同义（术语重载已多次登记）。

### Review: 2026-09-23 · UI 2.0 · Phase 3（P3-A～F：AI 记账 / 我的 / 流水 / 首页 / 记账 / 账单导入）

- 审查性质：**首次独立第三方审查**。审查前，Penpot UI 2.0 的 `PASS / CLOSED` **仅为 Executor 自述**
  （`PROGRESS.md`），`Reviewer.md` 中不存在任何 UI 2.0 P3 条目（本次已独立复核确认，见下「已独立验证」）。
- 审查基线：仓库 HEAD `1a272b608697fbdd225415d63d11da46c794b000`；冻结 Bundle `review/ui2-p3/`（2026-09-23 16:52）。
- 审查范围：**仅 P3-A～F**（Penpot 设计侧）。未审 Phase 1 / Phase 2、未审 Android 侧、未进入 P4。
- **结论：CONDITIONAL PASS**（详见文末）。**本条目不将 UI 2.0 P3 标记为 PASS / CLOSED。**
- 审查方式：**只读**。未修改 Penpot、UI、Android、任务书、Bundle 或 Freeze 文件；未修复任何 K 项。
  （本文件除外 —— 本次按 Owner 要求追加本条目。）

#### 已独立验证（未采信 Executor 自述与 Bundle 结论，均自行复算/查看）

**Bundle 完整性**
- `P3-MANIFEST.json` 逐文件 SHA-256：**102/102 全部一致**（0 changed / 0 missing）✓

**溯源与评审状态（K10 / K11）**
- `UI-2.0-TASKBOOK.md`、`UI-FIX-TASKBOOK.md` **均未被 git 跟踪**（`git ls-files --error-unmatch` 报错）✓
- `PROGRESS.md` 的 UI 2.0 段为**未提交改动**（`git diff --stat` = **+557 行**）✓
- `Reviewer.md` 中**不存在**针对 Penpot UI 2.0 P3 的评审条目（全文 `Penpot` 仅 2 处命中，均为本次 P0/P1/P2 条目中「未修改 Penpot」的声明）✓ → **K11 属实**

**阶段状态标签（Executor 自述，非验收）**
- `Phase 2 · Final Gate` = PASS / CLOSED；`Phase 3-C/D` = PASS / CLOSED；`Phase 3-E/F` = PASS / CLOSED
- **`Phase 3-A/B` 从未被标记 PASS / CLOSED**，其 §8 仅写「Phase 3-A + 3-B **完成**」✓
  → 「P3-A～F 全部 CLOSED」**不成立**

**逐批目视核验（本次逐板查看 Bundle 内 2026-09-22 导出的 PNG，非仅采信断言）**

| 批次 | 我的独立核验结果 |
|---|---|
| **P3-A** AI 记账 | 主按钮为「**解析**」（非「一键识别」）✓；次级入口「手动记账」在位 ✓；候选区含 金额/日期/支出 + 类目 chip ✓；隐私文案「账本只存本机；仅在你点击解析时把当前输入文本发送到 AI 网络，不发送任何账本内容」= **真实口径**，无「本地解析/不上传」虚假承诺 ✓；无自动入账暗示 ✓ |
| **P3-B** 我的 | **我自行逐行清点 = 恰好 8 个一级入口**（账号·个人信息 / 设置 / 导入·导出 / 隐私与安全 / 权限管理 / 帮助与反馈 / 版本更新 / 关于）✓；余额 Hero「当前余额 ¥12,480」+ 调整余额 ✓；**无虚构 ID**、无登录/注册/账号语义 ✓；版本行「0.1.1（构建号 2）」与 Android 一致 ✓ |
| **P3-C** 流水 | 「查账」chip ✓、筛选（开始/结束日期 + 全部 + 类目）✓、「新增」✓、共 6 条 ✓、每行「删除」✓、上/下一页 + 1/1 ✓；**无法关键词搜索框** ✓ → 决策 D3 七项能力齐备 ✓ ／ **但见阻断项 B1** |
| **P3-D** 首页 | 「当前余额 ¥12,480」✓（无「本月可用」）✓；本月支出 ¥3,520 ✓；预算剩余 ¥4,480 ✓；**使用率 44%** ✓；「调整余额」✓；月份胶囊「9月」✓；无搜索 / 无眼睛 / 无 AI 洞察 ✓ ／ **但见阻断项 B1，另见非阻断 N1（近期流水被画板下边界裁切）** |
| **P3-E** 记账 | 金额 hint「金额（最多两位小数）」—— **无 `¥0.00`** ✓；类目「**餐饮 · 三餐**」= Android 真实一级·叶子 ✓（证实 Executor 所称 4 块 Manual 板已修正）；类型/日期（**无时刻**）/支付方式「现金」/备注 ✓；自动分类 CheckBox **未勾选** ✓；**无九宫格 / 无分段胶囊 / 无账户字段** ✓ |
| **P3-F** 账单导入 | 「选择文件（微信 xlsx / 支付宝 csv）」= **系统文件选择语义，无拖拽** ✓；汇总含 总行数 40 / 支出 26 笔 ¥2,340 / 收入 14 笔 ¥5,000 / 重复 5 笔 / 待分类 3 笔 = Android 真实 5 字段 ✓；无格式 chip、无「待导入」、无导入中心 ✓；金额 `¥2,340` **带千位分隔**（设计侧正确）✓ |

**Android 依据核对（自行读取 `reference/android/` 原文）**
- `CategorySeed.kt` 真实一级类目 = **餐饮 / 交通出行 / 购物消费 / 居住缴费 / 娱乐休闲 / 医疗健康 / 学习工作 / 人情往来 / 其他**（+ 收入类）✓
- **「食品餐饮」「娱乐游戏」在 41 个 Android 依据文件中零命中** ✓
- `ImportActivity.yuan()` = `"¥" + BigDecimal(cents).movePointLeft(2).stripTrailingZeros().toPlainString()` → **无千位分隔** ✓（K3 属实，属 Android 侧）

#### 阻断项（P1，默认阻塞阶段通过）

- **B1 · K1：类目名与 Android 真实类目不符，且落在 P3-C/D 的「已 CLOSED」板上。**
  `流水 Ledger`（Light/Dark 各 1 处）与 `首页 Home`（默认 / 部分关闭 × Light/Dark，共 4 处）出现 **「食品餐饮」**；
  Ledger 另有 **「娱乐游戏」**（真实为「娱乐休闲」）。**同板自相矛盾**：Ledger 上「午餐 = 食品餐饮」而「瑞幸咖啡 = 餐饮」。
  违反 `UI-FIX-TASKBOOK.md` §1「功能语义真实 / UI 不制造不存在的产品能力」与 §22.1 功能真实性。
  Executor 在 P3-E/F 期间已发现并**修正了 4 块 Manual 板**，但以「P3-C/D 已 CLOSED」为由**未改这 6 处**，
  并自行标记 **NEED OWNER DECISION**（`PROGRESS-ui2-section` 第 509 行原文）。
  → **需领导裁决**：回改命名，或明确接受该偏离。**在裁决前 P3-C/D 不具备 CLOSED 条件。**
- **B2 · 存在开放的 NEED OWNER DECISION 项 ⇒ 与「PASS / CLOSED」自述直接冲突。**
  Executor 自身记录含未决决策项，且 **P3-A/B 从未被标记 CLOSED**。
  → 「P3-A～F 已完成并关闭」的表述**不成立**；阶段状态记录需更正。
- **B3 · §7 / Owner 决策 B4 未执行：`月报` 板仍保留「收入」「总览」分段。**
  我两次独立查看 `月报 Month Report · Light` 板，均见「支出 ｜ 收入 ｜ 总览」三段胶囊。
  `UI-FIX-TASKBOOK.md` §7 与决策 B4 明令**删除「收入」与「总览」Tab**。
  该板不在 P3-A～F 六批范围内，但 §7 属 UI 2.0 交付要求 → **归属真空**（详见「证据缺口 / 归属」）。
- **B4 · Canonical 数据一致性未达成（K4 / K5）。**
  - K4：`预算 Budget` 板为 **¥3,000 / ¥1,280 / 42%**，Canonical 为 ¥8,000 / ¥3,520 / **44%**；且板上 1280 ÷ 3000 = 42.7%，与自身标注 42% 亦不符。
  - K5：`月报` 板「预算使用 **43%**」vs Home「**44%**」；3,520 ÷ 8,000 = 44.0%，**43% 为错误值**。
  - 违反 §12.4 全页数据一致性、§22.3「Home / Month Report / Budget 总预算一致」「预算百分比与金额一致」。
  - 同上：板不在六批范围内，但验收条款覆盖这些页面 → **归属真空**。

#### 非阻断项

- **N1 · 36 项断言的证据强度被高估。** 断言为**文本存在性/关键词**检查，不等于验收事实：
  `myEntryCount = 9`，而 P3-B 要求 **8** 个入口，且我实际清点确为 **8** —— 该断言**既不能支持也不能否定**「8 入口」，其值 9 与要求 8 并存于同一份证据中；
  `homeRecent5 = 5` 按文本行计数，而导出板**可见仅 2 条**（第 3–5 条被画板下边界裁切，即 K8 的 `clipContent` 项）。
  → Bundle §E-L4 已如实声明覆盖范围，但 §C 的 R3/R5 仍标「✅ 已确认」，**标注过强**。属证据质量问题，非设计缺陷。
- **N2 · K2** Import 汇总块用卡片 vs Android 纯文本 —— Executor 声明为「有意保留」，属设计取舍，可接受。
- **N3 · K3** Android `ImportActivity.yuan()` 无千位分隔 —— **Android 侧缺陷**，设计侧正确；应转 Android 侧处理。
- **N4 · K8 遗留项**（2 处 emoji 作正式品牌图形、AI 闪光图标未补、微信/支付宝与「生活用品/教育」为近似图标、环图依赖 `createShapeFromSvg` 绕行、Home 视口裁切）—— 已登记，部分已有 Phase 6 归属。
- **N5 · K6** 画布坐标重叠 4 组 —— 我已复核：逐板 `export_shape` **不受影响**（抽验 `首页 Home · 全部关闭 · Light` 导出内容正确）。
- **N6 · K9** Penpot 技术限制 7 条 —— 工具限制，非执行缺陷。

#### 证据缺口

| # | 缺口 | 我的定性 |
|---|---|---|
| G1 | 无 git 版本（两份任务书未跟踪、PROGRESS UI 2.0 段 +557 行未提交、Penpot 不在版本控制） | **可接受的限制** —— 内容可从工作区直接读取并已逐项核对；但**无法证明「P3 当时」的内容此后未被改动** |
| G2 | 无第三方评审（K11） | **非阻断** —— 本次审查即首个第三方结论；但 Executor 的 PASS/CLOSED **不构成验收**（已由 B2 体现） |
| G3 | 现场复核仅到文本层；**颜色 / 间距 / 图层 / 图形未逐对象比对** | **非阻断缺口** —— P3-A～F 验收以语义真实性为主，文本层已覆盖其中大部分；但 Phase 2 的 Design System / Color / Light-Dark 映射声明在**本 Bundle 内无法独立验证** |
| G4 | P3 各批中间导出物在仓库外（`.drops`），未纳入 Bundle | **可接受的限制** —— 收口后 32 板已入 Bundle 且 SHA-256 校验通过 |
| G5 | 无 Android 构建 / 测试证据 | **可接受的限制** —— P3 为设计侧工作，Android 证据属 `review/p0|p1|p2` 与 Android 阶段记录 |
| G6 | Light/Dark `textFnv` 完全相同，**只能证明文本一致**，不能证明结构与颜色一致 | 与 G3 同源；**「Light/Dark 结构一致」在本次复核范围内未获证实** |

#### K1～K11 逐项判断

| K | 是否真实存在 | 严重程度 | 影响 P3 PASS | 类别 | 须修复才能 CLOSED |
|---|---|---|---|---|---|
| K1 | ✅ 真实（我独立复现） | **P1** | **是**（阻塞 P3-C/D） | 设计问题（语义真实性） | **是**（或领导裁决接受） |
| K2 | ✅ 真实 | P3 | 否 | 设计取舍（已声明有意保留） | 否 |
| K3 | ✅ 真实 | P2 | 否 | **Android 侧缺陷** | 否（转 Android 侧） |
| K4 | ✅ 真实（我独立复现） | **P1**（UI 2.0 整体） | 否（批次外） | 设计问题（数据一致性） | 是（UI 2.0 整体验收前） |
| K5 | ✅ 真实（我独立复现） | **P1**（UI 2.0 整体） | 否（批次外） | 设计问题（数据一致性） | 是（UI 2.0 整体验收前） |
| K6 | ✅ 真实（坐标重叠已核） | P3 | 否 | 画布整理 | 否 |
| K7 | ✅ 真实（登记） | P2 | 否 | 未决设计项 | 否（需 Owner 澄清归属） |
| K8 | ✅ 真实（登记） | P2–P3 | 否 | 已知限制 / Phase 6 待办 | 否 |
| K9 | ✅ 真实 | — | 否 | 工具限制 | 否 |
| K10 | ✅ 真实（我已核） | P2 | 否 | 溯源限制 | 否（建议纳入版本控制） |
| K11 | ✅ 真实（我已核） | P2 | 否（本次审查补位） | 流程缺口 | 否 |

> 说明：Bundle 的 K 编号与 `REVIEW-RULE.md` 的 P0–P3 严重级别**不同源**；上表右三列为本 Reviewer 的独立定性。

#### 分项结论

| 批次 | 结论 |
|---|---|
| P3-A AI 记账 | **PASS**（独立核验未见阻断缺陷） |
| P3-B 我的 | **PASS**（8 入口经我独立清点成立；附证据质量异议 N1） |
| P3-C 流水 | **CONDITIONAL PASS**（K1 命名错误阻塞） |
| P3-D 首页 | **CONDITIONAL PASS**（K1 命名错误阻塞 + 近期流水裁切） |
| P3-E 记账 | **PASS**（类目修正已独立确认） |
| P3-F 账单导入 | **PASS**（K3 属 Android 侧） |
| **整体 P3-A～F** | **CONDITIONAL PASS** |

#### 需要领导决定

1. **B1/K1**：6 处「食品餐饮」+ 1 处「娱乐游戏」—— 回改命名，还是明确接受该偏离？
2. **B3**：`月报` 板「收入 / 总览」分段是否本轮删除（§7 / 决策 B4 已明令，但该板未归属任何批次）？
3. **B4/K4·K5**：`预算` 与 `月报` 的 Canonical 数值冲突由**哪个阶段**负责收口？（当前无批次认领 → 归属真空）
4. **归属问题**：`月报` / `预算` 两块板既不在 P3-A～F 内，又受 §7 / §12 / §22 约束 —— 请明确其归属阶段与验收时点。
5. **B2**：`PROGRESS.md` 的「P3-A～F 完成并关闭」表述与「P3-A/B 未标 CLOSED + 存在开放决策项」冲突，是否更正。

#### 最小修复

- **B1**：将 6 处「食品餐饮」改为「餐饮」、1 处「娱乐游戏」改为「娱乐休闲」（纯文本替换，不动结构、不动组件、不动 Token）。
- **B4/K5**：`月报` 的「预算使用 43%」改为 44%（与 Home、与 3,520/8,000 自洽）。K4 的 `预算` 板数值需先由领导裁决口径，再改。
- **B2**：更正 `PROGRESS.md` 的阶段状态表述（**建议由 Executor 执行，Reviewer 不代为修改**）。

#### 下一步

- 上述 1–5 项经领导裁决后，由 Executor 做最小修复 → Reviewer 复审 → 方可判 P3-A～F 是否达成 PASS。
- **在修复与裁决完成前，本 Reviewer 不判定 P3-A～F 为 PASS / CLOSED。**

### Re-review: 2026-09-23 · UI 2.0 · Phase 3（P3-A～F）修复批次 01 复审

- 复审对象：`review/ui2-p3-fix-01/`（CHANGES / VERIFICATION / boards-after / boards-before / `penpot-post-fix-scan.json`），
  对照 `review/ui2-p3/`（修复前冻结，**只读**）。
- 复审性质：对上一轮 `CONDITIONAL PASS`（本文件上一条）所列**阻断项与状态问题**的**逐项复核**。
- 复审方式：**只读**。未修改 Penpot / UI / Android / 任务书 / 旧冻结 Bundle；未修复任何问题；未进入 P4。
- **结论：PASS**（详见文末）。上一轮 4 项阻断 + 1 项状态问题**全部已解决**，**未发现新的阻断问题**。

#### 独立验证方法（未采信 Executor 的扫描结论）

> 本轮未依赖 Executor 的 `penpot-post-fix-scan.json` 或「断言通过」，而是由 Reviewer **自行做像素级比对**：
> 以 `System.Drawing` 直接读取 PNG 像素，对 `boards-after/` 的 12 张板与**冻结基线** `review/ui2-p3/evidence/boards/` 同名板逐像素求差，
> 输出差异像素数、**逐行差分带**与**几何量测**。全部结论基于该独立比对。

#### 上一轮阻断项逐项复核（全部已解决）

| # | 上一轮要求 | 独立复核结果 |
|---|---|---|
| **K1** | `食品餐饮` → `餐饮` | ✅ **已解决**。目视 `流水 Ledger · Light`：5 行副标题现为 餐饮 / 交通出行 / 购物消费 / **娱乐休闲** / 餐饮；像素差分带仅落在**副标题列** x=[122..165]、y=[351..571]，未触及他处 |
| **K1** | `娱乐游戏` → `娱乐休闲` | ✅ **已解决**。Steam 行现为「娱乐休闲」= `CategorySeed.kt` 真实一级类目 |
| **B3** | 月报仅保留「支出」 | ✅ **已解决**。目视月报 L/D 仅剩「支出」胶囊；像素差分**带一 = y 110..143**（即被删的两个 tab 板区域），其余无差异 |
| **K4** | 预算统一 `¥8,000 / ¥3,520 / 44%` | ✅ **已解决**。目视 + **几何实测**：主进度条绿色填充 run-length **128 → 134 px（+6）**，与 310×(44%−41.9%)≈6 px 吻合；文本为 `已用 44%` / `¥8,000` / `¥3,520 / ¥8,000`；分类预算夹具按 §12.5 保留 |
| **K5** | 月报统一 `44%` | ✅ **已解决**。目视「预算使用 **44%**」；像素差分**带二 = y 268..277** 即该文本行；3,520 ÷ 8,000 = 44.0% 自洽 |
| **B2** | Progress 阶段状态不得提前标记 PASS / CLOSED | ✅ **已解决**。`Phase 3-C/D` 与 `Phase 3-E/F` 的**标题 / 结论行 / 当前状态**均改为「执行完成；等待 Reviewer 复审（不得记为 PASS / CLOSED）」；新增的修复批次节亦自述「未通过验收…不得标记 PASS / CLOSED」。残留的 `PASS / CLOSED` 仅属 **Phase 2**（另一阶段，合理保留）。本 Reviewer 上一轮的追加节**未被改写** |

#### 特别检查（逐条）

1. **修复是否只影响预期对象** ✅ —— 独立像素比对显示，12 张 after 板的差异**全部落在**：
   月报 `y=110..143`（tabs）+ `y=268..277`（使用率文本）；预算 `y=132..207`（预算数值 + 主进度条）+ `y=344..351`（餐饮条端点抗锯齿）；
   流水 副标题列 `x=[122..165] y=[351..571]`；首页默认 `y=607..617`、部分关闭 `x=[70..113] y=[361..575]`。
   **`首页 Home · 全部关闭 · Light/Dark` 与冻结基线逐像素完全相同（IDENTICAL）**。未触及卡片、图标、导航、环图、趋势图、按钮。
2. **是否引入新的视觉 / 结构 / 语义回归** ✅ **未见**。差异面积合计约 1.1 万像素（多为文本笔画），无结构性变化。
3. **进度条事故是否已完全恢复并与冻结基线一致** ✅ **是**。
   - 主条：**有意**变更 +6 px（42% → 44%），符合 Canonical。
   - 餐饮条（53%）：绿色填充 run-length **冻结 136 / 修复后 136 —— 几何完全一致**；端点仅 1 px 抗锯齿色差（`#79AE98` vs `#4C9475`），属**重渲染副产物，非几何变化**。
   - 游戏条（100%）：**该区域无任何差异行**，与冻结基线逐像素一致。
4. **Light / Dark 是否保持一致** ✅ **是**。成对修改的差异像素量高度对称（月报 6111/6143、预算 447/446、流水 564/562；首页全部关闭 L/D 均 IDENTICAL），说明修改成对施加、未单侧漂移。
5. **P3-A～F 原验收要求是否仍全部满足** ✅ **是**。目视 `流水 Ledger · Light`（after）：查账 chip / 日期筛选 / 全部类目 / 筛选 / 新增 / 共 6 条 ｜ 第 1/1 页 / 每行删除 / 上·下一页 / **无关键词搜索** 全部在位；其余批次板未出现在任何差分带中。
6. **旧 Freeze 是否保持不变** ✅ **是**。`review/ui2-p3/` 的 `P3-MANIFEST.json` **102/102 逐文件 SHA-256 全部一致**（0 changed / 0 missing）。
7. **是否把非阻断证据缺口重新升级为阻断** ✅ **否**。按 `REVIEW-RULE.md` §6/§10 判定，K2 / K3 / K6–K11 均不构成 P3-A～F 的阻断条件。
8. **K2 / K3 / K6–K11 未处理是否否定本次修复** ✅ **否**。它们不阻塞 P3 PASS（K3 属 Android 侧；K2/K6/K7/K8/K9 为设计取舍、画布整理、已登记遗留或工具限制；K10 为溯源限制；K11 已由本次及前次审查补位）。

#### 新的阻断问题

**无。**

#### 非阻断问题

- **N1（证据质量，沿用上一轮）**：`penpot-post-fix-scan.json` 与 36 项断言仍属**文本存在性**检查（如 `myEntryCount = 9` 而要求为 8）。
  **本轮 Reviewer 已自行以像素级几何核验替代该断言**，故不构成结论依赖；建议后续批次补齐等效的几何/视觉核验。
- **N2**：餐饮进度条端点 1 px 抗锯齿色差（重渲染副产物，几何一致，**非缺陷**）。
- **N3**：`预算` 板静态 AI 建议文案保留 —— 按 Owner 裁决 3（除非 Taskbook / Android 真实能力明确禁止）**保留**；`BudgetActivity` 的真实交互仍是用户点击后生成，**该静态呈现与真实能力的关系未在本次修复中处理**，登记待后续澄清。
- **N4**：`boards-before/` 仅 8 张（缺 首页「部分关闭」「全部关闭」的 before）。**不影响本次复核** —— 冻结 Bundle 提供全部 32 张基线，Reviewer 已直接以冻结基线比对。
- **N5**：K2 / K3 / K6 / K7 / K8 / K9 / K10 / K11 维持原状态（按 Owner 排除）。

#### 当前证据缺口

| # | 缺口 | 定性 |
|---|---|---|
| G1 | 无 git 版本（两份任务书未跟踪；`PROGRESS.md` UI 2.0 段 **+635 行未提交**；Penpot 不在版本控制） | **可接受限制** —— 但仍无法证明「修复当时」的内容此后未被改动 |
| G3 | 现场复核以文本层为主；**颜色 / 间距 / 图层 / 图形未逐对象比对** | **本次已被 Reviewer 的像素级几何核验部分弥补**（覆盖几何与渲染一致性；未覆盖组件/Token 引用关系） |
| G5 | 无 Android 构建 / 测试证据 | **可接受** —— P3 为设计侧工作 |
| G7（新） | 修复后**未做全 32 板重新导出**，仅重导 12 张受影响板；其余 20 板未重新导出 | **非阻断** —— 其余板未出现在任何差分带中，且冻结基线仍可作为其状态证据 |

#### 结论

- **P3-A～F 分项结论**：P3-A **PASS** ｜ P3-B **PASS**（附 N1 证据质量备注）｜ P3-C **PASS** ｜ P3-D **PASS** ｜ P3-E **PASS** ｜ P3-F **PASS**。
- **整体结论**：**PASS**。
- **上一轮 5 项阻断/状态问题**：**全部已解决**（K1×2、B3、K4、K5、B2）。
- **新的阻断问题**：**无**。
- **是否满足 Reviewer PASS 条件**：**是** —— 核心验收满足、阻断项清零、证据充分（本轮由 Reviewer 独立像素级验证，未依赖 Executor 自述）、无 P0/P1。
- **是否可以进入 Owner 最终验收**：**可以**。

#### 需 Owner 知晓（不阻断）

1. `月报` / `预算` 两块板的**阶段归属**仍为流程待决项（上一轮「归属真空」）；按 Owner 裁决 2，**不作为 P3 阻断**。
2. Home「最近流水 5 条」的**视口裁切**按 Owner 裁决 1 **不作要求、未修改**。
3. `预算` 板**静态 AI 建议文案**按 Owner 裁决 3 保留；其与 `BudgetActivity`「点击后生成」真实交互的表述一致性，建议后续澄清。
4. `PROGRESS.md` 的 UI 2.0 段与两份任务书**仍未纳入版本控制**（G1 / K10）。

#### 保留

- 本 Re-review **只读**完成：未修改 Penpot、UI、Android、任务书或旧冻结 Bundle；未修复任何问题；未进入 P4。
- 本条目为**追加**，上一轮 `CONDITIONAL PASS` 记录**原样保留**，未删改。

---

## 后端 API 文档自托管（C2）

### Review: 2026-10-19 · C2 自托管 Swagger UI / ReDoc（`52a055d`）

- 基线：`shared/agent-sync` HEAD = `27fcb3549d54c1bd06e947270a90f9364d99cacc`（ANNOUNCE）；内容提交 `65969859bd0153889e385a3bf4ffe909ee13f6b5`；被审实现 `codex/work@52a055d8ea5dbef5a71bde03f5f7fa0fce4bee76`（上一基线 `59f873e0cbaa275aef1a934522c2b7d8fa9b267e`）
- 任务书：无独立冻结任务书；审查依据为 Owner 本轮指令（六项要求）+ `docs/shared/BACKEND-API-DOCS-ENABLEMENT.md` + `docs/shared/AGENT-COLLABORATION.md` v1.2
- 审查范围：仅 `59f873e..52a055d` 的 13 个文件与内容提交的文档差异；不回溯历史阶段
- 结论：**Conditional Pass**

#### 已确认

- **Git 规范**：`ls-remote` 权威值 `shared/agent-sync` = `27fcb35`、`codex/work` = `52a055d`，与任务给定一致；`git merge-base --is-ancestor 6596985 27fcb35` 为真；内容提交仅改 1 个文档、ANNOUNCE 独立成提交 ⇒ **两步发布结构合规**；无 force-push、无历史改写、`master` 未动
- **默认关闭**：构造器恒 `docs_url=redoc_url=None`，**4 条静态资源路由亦全部包在 `if docs_enabled:` 内**；实测关闭时 `/docs`、`/redoc`、`/openapi.json`、`/docs/oauth2-redirect`、4 个资源、`SOURCES.md` **全部 404**，`/health` 仍 200
- **四路由设计**：采用**显式枚举**而非 `StaticFiles` 目录挂载 ⇒ 从根上消除目录泄漏面；4 路由 200 且 MIME 正确（`text/javascript`/`text/css`/`image/svg+xml`）
- **目录不泄漏（要求 3 核心）**：文档启用状态下 `/static-docs/SOURCES.md`、`/static-docs/licenses/*`（3 个许可证）、`/static-docs/licenses/`、`/static-docs/`、`/static-docs`、`/static-docs/../SOURCES.md`、`%2e%2e`、`./` **全部 404**
- **schema 未污染**：`paths` 仍为 10、无 `static-docs` 条目、`info.title` 仍 `bookkeeper-backend`
- **资源溯源与字节校验（独立复算）**：以 `git ls-tree -l` blob 原始大小 + `core.autocrlf=false` 导出算 SHA-256，`swagger-ui-bundle.js`(1,587,262 / `3861EC4C…BD2F`)、`swagger-ui.css`(186,154 / `1AC324F7…2321`)、`redoc.standalone.js`(2,290,239 / `3F6AA8B1…98B6`) 与 SOURCES.md **逐位一致**；4 个许可证 11,358 / 55 / 4,606 / 1,130 B 亦一致
- **ReDoc 补丁**：`cdn.redoc.ly` 出现 **0 次**、`/static-docs/favicon.svg` **2 次**（原 `logo-mini-full`/`logo-mini` 两分支），本地 2,290,239 < 上游 2,290,276（−37 B），与"短路径替换长 URL"方向一致，披露充分
- **已消除的外部依赖**：`cdn.jsdelivr.net`、`fonts.googleapis.com`、`fonts.gstatic.com`、`fastapi.tiangolo.com`、`unpkg.com`、`cdn.redoc.ly`、`cdnjs.cloudflare.com` 在 3 个 JS/CSS 中**全部 0 次**
- **ESM 判定**：`redoc.standalone.js` 末尾为 `})();export{RedocStandalone,hydrate,init};` ⇒ 确为 ES Module 且导出 `init`，`import { init }` 用法**正确**（本 Reviewer 初始疑点，已排除）
- **业务零影响**：13 文件未触及 `app/api/**`、`security.py`、`rate_limit.py`、`client_ip.py`、`config.py`、`database`、`models`、`migrations`、`schemas`、`services`、`requirements*`；实测 `/health` 200、`/api/v1/users/me` 401 `missing_token`、`/api/v1/auth/login` 405、`transactions`/`candidates` 401 均与基线一致；**无 DB schema 变更**
- **测试独立复跑（实际执行）**：生产同一 venv（Python 3.12.10 / pytest 8.4.2）→ **`100 passed, 1 warning in 37.32s`**，与文档声称 100 passed 一致；唯一 warning 为既有 Starlette/httpx 弃用告警
- **`/docs/oauth2-redirect` 移除**：实测 404；文档已明确"本实现未注册该路由"、网关要求已从 4 条改为 **7 条**精确路径并移除该项 ⇒ **文档与实现一致**，不构成缺陷

#### P0

- 无

#### P1

- **P1-1 `/redoc` 默认启用 ReDoc 遥测，违反"消除运行时外网依赖"目标**
  - 证据（bundle 静态代码分析）：端点常量 `` lce=`https://otel.cloud.redocly.com/v1/traces` ``；收集器 `mj` 以 `otel:{isProd:!0, ...}` 初始化；受管事件含 `com.redocly.page.viewed`/`page.time`/`performanceMetrics.collected`/`error.occurred`/`definition.loadFailed`；门控为 `Sj({...cfg, ...(disableTelemetry ? {disabled:!0} : {})})` ⇒ **不传 `disableTelemetry` 即启用**
  - 本次 `/redoc` 调用 `init("/openapi.json", {apiLogo:{...}}, el)` **未传该选项**
  - 影响：页面加载触发外网上报；外发内容为版本/specType/性能/错误，**不含凭据**；当前大陆网络下该请求大概率失败（本机实测 `cdn.jsdelivr.net` TLS 被重置）；**不阻断渲染**、**不影响默认关闭状态**（关闭时路由不存在）
  - 判 P1 理由：本次变更（C2）唯一目的就是消除运行时外网依赖，该项使**核心目标未完全达成**，且与文档/测试声明矛盾
- **P1-2 文档与测试作出"无残留外部依赖"的过度声明**
  - `BACKEND-API-DOCS-ENABLEMENT.md`：「已知 CDN、Google Fonts、FastAPI 默认 favicon 地址在仓内资源中均无残留」；`server/README.md`：「页面运行时不依赖 jsDelivr、unpkg、Google Fonts 或 ReDoc CDN」
  - 实际 `redoc.standalone.js` 仍含 `otel.cloud.redocly.com`（默认触发）与 `cdn.redocly.com`（条件触发）
  - 新增测试 `external_markers` 仅含 6 项，**不含上述两项** ⇒ **测试通过不构成该声明的证据**

#### P2

- **P2-1** `cdn.redocly.com` 图标基址仍在 bundle 内（`font-awesome`/`code` 两个 base URL，出现 2 次）。本项目 schema 无 `x-tagGroups` ⇒ **不触发**；但与已替换的 `cdn.redoc.ly` 是**不同域名**，属条件性残留
- **P2-2** headless Chrome 验证方法论不足以证明"无外网请求"：DNS 全阻断下请求立即失败，既不报"模块/资源加载错误"也不影响渲染 ⇒ 遥测类请求完全隐形。该验证有效证明了"渲染不依赖外部资源"，但**不能**推导"零外网请求"
- **P2-3** 部署方式风险（**本 Reviewer 实际复现**）：用 `git archive <commit>:server`（子目录 tree）导出时，位于**仓库根**的 `.gitattributes` 未被加载，`-text` 失效，退回 `core.autocrlf=true` 转换 ⇒ `swagger-ui-bundle.js` +1 B、`swagger-ui.css` +2 B、`redoc.standalone.js` **+13,868 B**（恰等于各文件行数），SHA 全部不符。改用整仓归档或 `core.autocrlf=false` 后三者**精确一致**。建议部署清单写明导出方式，并在部署后对 3 个资源复算 SHA-256

#### P3

- **P3-1** ReDoc logo 的 `alt` 文本仍为 `redocly logo`（替换后保留）—— 仅无障碍文本
- **P3-2** `swagger-ui-bundle.js` 含 20 个外部**超链接**域名（`datatracker.ietf.org` 30、`www.w3.org` 26、`rfc-editor.org` 12、`validator.swagger.io` 3 等），均为用户主动点击才访问，**非运行时自动加载** ⇒ 非缺陷，登记以免后续误判
- **P3-3** `application.docs_url = "/docs"` 为构造后赋值，不影响路由（FastAPI 仅构造时用该属性），仅为属性可读/可断言，写法隐晦
- **P3-4** 4 条静态资源路由未设 `Cache-Control`（页面已设 `no-store`）；`FileResponse` 自带 `ETag`/`Last-Modified`，可接受

#### 需要领导决定

1. **D1 P1-1/P1-2 处置方案**：A 最小修复（`disableTelemetry: true` + 测试补 `otel.cloud.redocly.com` + 文档校正）；B 接受现状但文档如实披露；C 对外只提供 `/docs` + `/openapi.json`，`/redoc` 不列入网关转发清单。**是否修复、选哪案由 Owner 决定**（Reviewer 倾向 A，但不代决）
2. **D2 是否批准在 `BK_ENABLE_API_DOCS=false` 下先行部署代码**：技术上 P1-1 风险为零（关闭时 bundle 不加载），但部署动作本身需授权
3. **D3 是否接受 P2-1 不作处理**（严格意义上"零外网引用"不成立）

#### 独立验证

- 远程/提交：`git fetch --prune` + `git ls-remote` + `git merge-base --is-ancestor` + `git log --oneline`（**未假定当前分支**，开场先核对 `dsh/work@175e81c`、工作树 0 条目、`remote.origin.fetch` 通配、shallow/sparse 形态）
- 字节：`git ls-tree -r -l` 取 blob 原始大小；`git -c core.autocrlf=false archive` 导出后 `Get-FileHash -Algorithm SHA256`
- 路由：scratch 树（`git archive` 整仓导出，**不含 `.env`**，67 受控文件 + 3 新增）内 `TestClient` 对 `docs_enabled=True/False` 双态探测 20+ 路径，覆盖目录/许可证/穿越 10 种尝试
- 测试：`D:\bookkeeper-backend\.venv\Scripts\python.exe -m pytest -q`，cwd=scratch/`server` → `100 passed, 1 warning in 37.32s`
- 外网依赖：对 3 个 JS/CSS 做全量 `https?://` 域名提取去重计数 + 对 `redoc.standalone.js` 做 `telemetry`(19)/`otel`(30)/`disableTelemetry`(6)/`otel.cloud.redocly.com`(1)/`cdn.redocly.com`(2) 定位与上下文提取
- 生产只读核对：`BookkeeperAPI` Running、PID **12872**、`.env` 379 B / mtime `2026-10-15 13:14:53` 未变、`D:\bookkeeper-backend\server\app\static-docs` **不存在**

#### 证据边界（宁缺勿错）

- **P1-1 为 bundle 静态代码分析结论**，**未在真实浏览器抓包观察**该请求，也未运行 headless Chrome（本机无浏览器自动化工具链）。准确表述为「代码路径表明默认启用上报；未做网络层实测确认」
- 未验证：资源文件缺失时的降级行为；`.gitattributes` 在其他 Git 客户端/部署工具下的表现（仅复现子目录归档一种）；外部网关链路任何环节
- 所有"域名计数"结论基于**正则文本匹配**，非运行时网络行为

#### 最小修复

- P1-1：`/redoc` 的 `init()` options 追加 `disableTelemetry: true`（1 个键）；`test_docs.py` 增 1 条断言；`external_markers` 增 `otel.cloud.redocly.com`（建议同时增 `cdn.redocly.com`）
- P1-2：随 P1-1 修复后校正措辞；或仅校正措辞并把 ReDoc 遥测如实披露
- P2-3：部署清单写明导出方式 + 部署后复算 3 个资源 SHA-256

#### 下一步

- 执行者按 Owner 对 D1 的决定做最小修复 → 本 Reviewer 复审 → 通过后转 **Pass**
- 本轮**只读**完成：未修改任何 `codex/*` 分支、未改测试、未修复问题、未部署、未重启服务、未改 `.env`/防火墙/网关、未开放公网端口、未合并 `master`

### Re-review: 2026-10-19 · C2 P1 修复复核（`faecfb1`）

- 复核基线：`shared/agent-sync` HEAD = `ffd8b5e1431397f7d3226694f0abf59a6816e21e`（ANNOUNCE）；内容提交 `50ee34cfcbf05e7c2bec6055f2f4ef5b3b864338`；被审修复 `codex/work@faecfb134bb2953719da78db75f9af88c8a1d871`（父提交 `52a055d8ea5dbef5a71bde03f5f7fa0fce4bee76`）
- 任务书：无冻结任务书；依据 Owner 本轮定向复审指令（六项）
- 审查范围：**仅** `52a055d..faecfb1` 的 4 个文件 与 `8916962..ffd8b5e` 的 2 个共享文件；不重做全量 Review、不评估已接受的 P2/P3
- 结论：**PASS**

#### 已确认

- **Git 规范**：`ls-remote` 权威值 `codex/work`=`faecfb1`、`shared/agent-sync`=`ffd8b5e`，与任务给定一致；`merge-base --is-ancestor 50ee34c ffd8b5e` 为真、`8916962→50ee34c` 为真（未改写历史）；`faecfb1^`=`52a055d`（单提交增量、无夹带）；内容提交仅改 1 文档（+29/−8）、ANNOUNCE 仅改 SYNC-LOG（+2）⇒ **两步发布合规**；`master` 与 `dsh/work` 均未变
- **P1-1 已关闭（代码 + 渲染 + 代码路径三重证据）**：
  - `main.py` 净变更 **+1/−0**，仅在 `/redoc` 的 `init()` options 加入 `disableTelemetry: true`
  - 渲染输出实测：`disableTelemetry` 出现 **1 次**、`"disableTelemetry: true"` 存在、`"false"` **不存在**、f-string `{{`→`{` 转义正确；`/docs` **不含**该键（正确，Swagger UI 无遥测）
  - **代码路径**：`sce.init(e){ e.disabled || this.initialized || (this.config=e, this.initialized=!0, this.otelClient.init({...})) }` ⇒ 传 `disabled:true` 时**整段短路**，`config` 保持 `null`、**OTEL 客户端从不初始化**；随后 `send()` 首行 `if(!this.config?.otel.isProd) return;` ⇒ `!undefined`=true ⇒ **立即返回**。三条初始化路径（`R1`/`RedocStandalone`/`init()`）均以 `disableTelemetry` 门控传入 `disabled:!0`
  - **vendor 字节未变**：`redoc.standalone.js` blob `53fe963b…`、`swagger-ui-bundle.js` `a1bbd0b8…`、`swagger-ui.css` `85943ae6…`、4 个 licenses、`favicon.svg` 在 BASE 与 FIX **完全相同** ⇒ 上轮字节/SHA-256 溯源**依然成立**（仅 `SOURCES.md` 2690→3328 B）
- **P1-2 已关闭（文档逐项核实）**：删除原「均无残留」无限定表述；`README.md` 改为「**页面渲染所需**…不依赖」并主动披露「bundle 内仍包含上游代码携带的条件性外部 URL 字符串…不等同于页面运行时会发起网络请求」；`SOURCES.md` 新增 `## Runtime dependency boundary` 三段；共享 enablement 文档目标措辞改为「**页面渲染资源自托管**」、新增「外部依赖口径」4 条（含 `otel.cloud.redocly.com`/`cdn.redocly.com` 举例与「不能据此声称 bundle 内没有任何外部 URL」）、测试表述改为「只守护已登记的不期望 CDN/字体标记」、headless Chrome 段落补「**不等同于抓包证明运行时零外网请求**」、边界章节补相应声明
- **回归测试有效（失败敏感性实测）**：新增 `assert "disableTelemetry: true" in redoc.text` 与 `assert redoc.text.count("disableTelemetry") == 1`；本 Reviewer 在 scratch 副本做两种篡改 —— **删除该行** → `1 failed, 3 passed`；**改为 `false`** → `1 failed, 3 passed`；恢复后正常 ⇒ 可拦截未来回退
- **测试独立复跑（实际执行）**：
  - 文档专项 `pytest tests/test_docs.py -v` → **`4 passed, 1 warning in 0.52s`**
  - 完整后端 `pytest -q` → **`100 passed, 1 warning in 39.95s`**
  - 均用生产同一 venv（`D:\bookkeeper-backend\.venv\Scripts\python.exe`，Python 3.12.10 / pytest 8.4.2）；测试树来自 `core.autocrlf=false` 整仓导出、不含 `.env`；唯一 warning 为既有 Starlette/httpx 弃用告警
- **影响面**：4 个文件**零触及** `app/api/**`、`security.py`、`rate_limit.py`、`client_ip.py`、`config.py`、`database`、`models`、`migrations`、`schemas`、`services`、`requirements*` ⇒ 上轮「业务/认证/限流/DB/默认安全行为零影响」继续成立
- **未扩大范围（要求 6）**：`cdn.redocly.com` 未替换（bundle blob 未变，仅文档披露）、`.gitattributes` 未改、`favicon.svg` 未改、`main.py` 其他行未动 ⇒ 未越界处理已接受的 P2-1/P2-3/P3-1

#### P0

- 无

#### P1

- 无（上轮 P1-1、P1-2 **均已关闭**）

#### P2（剩余风险，非本次缺陷）

- **R1** 上游耦合：`disableTelemetry` 语义依赖 `redoc@3.0.1`；若升级 ReDoc 且选项改名/语义变更，HTML 字面量测试仍会通过而遥测可能重新启用 ⇒ 升级时须复核 `sce.init()` 短路与 `send()` 首行逻辑并复算 bundle SHA-256
- **R2** `cdn.redocly.com` 条件性残留（Owner 已接受；本项目 schema 无 `x-tagGroups` 不触发）
- **R3** 「遥测不发送」结论基于 bundle 静态代码分析 + 渲染输出，**未做浏览器抓包实测**（本机无浏览器自动化工具链）；文档已如实标注该边界
- **R5** 部署时子目录 `git archive` 会丢失根 `.gitattributes` 致资源 CRLF 污染与哈希不符（Owner 已接受，需部署清单约束）
- **R6** 公网 443 网关链路仍未验证（`www.windts.com` 为无关站点、`api.windts.com` 全 502），属部署层阻断项

#### P3

- **R4** 次级路径 `sce.startSpan()` 以 `if(this.config?.disabled)` 短路，`config===null` 时不短路会调用 `otelClient.startSpan()`；因 `otelClient` 从未 init（无 provider）应为安全 no-op 且不产生网络请求，主入口 `send()` 已首行返回 ⇒ 记录备用

#### 需要领导决定

- **无**（本轮 P1 已关闭，判 PASS；R1/R2/R3/R5/R6 均属已登记或既有约定，不新增需裁决事项）

#### 独立验证

- 远程/提交：`git fetch --prune` + `git ls-remote` + `git merge-base --is-ancestor` + `git log --oneline` + `git rev-parse faecfb1^`（开场先核对 `dsh/work@175e81c`、工作树 0 条目、`remote.origin.fetch` 通配、shallow/sparse 形态，**未假定分支位置**）
- 代码路径：对 `redoc.standalone.js` 提取 `mj=class extends sce` 定义、`sce=class` 定义、全部 `config?.disabled` 判断点（4 处）与 `init(e){e.disabled||…}` 短路逻辑、`send()` 首行
- vendor 字节：`git ls-tree -r -l` 对比 BASE/FIX 的 blob 哈希（9 个静态资源全部一致）；`git rev-parse <ref>:<path>` 单独核对 `redoc.standalone.js`
- 渲染验证：`git -c core.autocrlf=false archive faecfb1` 整仓导出（不含 `.env`）→ scratch 内 `TestClient(enable_api_docs=True)` 取 `/redoc`、`/docs`，正则提取 `<script type="module">` 块与 `init(` 调用
- 失败敏感性：在 scratch 副本对 `main.py` 做「删除该行」「改为 false」两次篡改并跑 `pytest tests/test_docs.py`，随后还原并核对
- 测试：`pytest tests/test_docs.py -v`（4 passed）与 `pytest -q`（100 passed），均用生产 venv
- 生产只读核对：`BookkeeperAPI` Running、PID **12872** 存活、`server/.env` **379 B / mtime `2026-10-15 13:14:53` 未变**、`D:\bookkeeper-backend\server\app\static-docs` **不存在**

#### 证据边界（宁缺勿错）

- 「遥测不发送」为 **bundle 静态代码分析**结论，**未在真实浏览器抓包观察**，也未运行 headless Chrome
- HTML 字面量断言不能证明「上游 ReDoc 真的响应该选项」；后者由代码路径分析覆盖，且随上游版本变化（R1）
- 未验证 ReDoc 升级后的行为、未验证实际浏览器最终渲染外观

#### 最小修复

- 无（P1 已关闭，无需进一步修复）
- 建议（非阻断）：ReDoc 升级时把「复核 `sce.init()` 短路 + `send()` 首行 + 复算 bundle SHA-256」写入 `SOURCES.md` 的升级检查项

#### 下一步

- **C2 转 Pass**；仍受部署层阻断（R6 网关未确认）约束，对外启用需 Owner 批准
- 本轮**只读**完成：未修改 `codex/work`、未自行提交修复、未部署、未重启服务、未改生产 `.env`/网关/防火墙/端口、未合并 `master`；失败敏感性篡改仅在 scratch 副本且已还原

---

## 审查历史完整性说明（2026-09-14）

- 本文件已按阶段沉淀 **Stage 1 → Stage 6 → iOS-0 → 规则文件本身 → iOS-1/1a → iOS-1/1b（第一至第七批，含收口小结）→ iOS-2A → iOS-2B → iOS-2C → iOS-3（含修复复核）→ iOS-4（含修复复核）→ iOS-5（含修复复核）→ iOS-6 → iOS-7（含修复复核）→ iOS-8 → iOS-9 → Android 0.1.1 **P0（事后追溯审查，2026-09-22）** → Android 0.1.1 **P1（事后独立审查，2026-09-22）** → Android 0.1.1 P1（原第三方评审，2026-09-18）→ Android 0.1.1 **P2（事后独立审查，2026-09-22）** → Android 0.1.1 P2（原第三方评审，2026-09-18）→ Android 0.1.1 P3（含稳定性修复复核）→ Android 0.1.1 P4 → Android 0.1.1 P5（最终验收）→ **UI 2.0（Penpot）Phase 3（P3-A～F，2026-09-23，首次独立审查，结论 Conditional Pass）→ UI 2.0（Penpot）Phase 3 修复批次 01 复审（2026-09-23，结论 PASS）** → **后端 API 文档自托管（C2）（2026-10-19，首次独立审查结论 Conditional Pass，含 P1-1 遥测与 P1-2 过度声明）→ C2 P1 修复复核（2026-10-19，结论 PASS，原 Conditional Pass 条目并存保留未删改）** ** 的历次 Review 结论，
  包含 **Fail（Stage 3 S3-P0/P1）** 与全部 **Conditional Pass** 记录，未删除、未改写、未提级。
  另：**UI 2.0（Penpot）** 为**独立工作流**（设计基线），与 `## Android 0.1.1`（应用代码阶段）**同名「P3」但不同义**；
  其审查见 `## UI 2.0（Penpot 设计基线）` 节：首次独立审查（2026-09-23）结论 **Conditional Pass**；
  修复批次 01 复审（2026-09-23，同节 `Re-review`）结论 **PASS**，上一轮阻断项与状态问题全部解决。
  两条记录**并存保留**，原 `Conditional Pass` 条目未删未改。
  其中 **Android 0.1.1 P0**、**P1（事后独立审查）** 与 **P2（事后独立审查）** 为**事后回溯审查**，
  是全文件仅有的三条**不给出 Pass/Conditional Pass/Fail** 的记录（均因该阶段无专属验收条款；
  结论计数依次为 0 Blocker / 2 Major / 2 Minor / 4 Observation、0 Blocker / 1 Major / 3 Minor / 2 Observation、
  与 0 Blocker / 0 Major / 1 Minor / 4 Observation；是否接受由 Owner 决定）。
  P1 与 P2 的原第三方评审条目（Conditional Pass 与 Pass）**并存保留，未删未改**。
- **无法确认/证据不足的部分已逐条标注**（主要为：早期条目的日期精度、若干阶段 P2/P3 明细、
  iOS-0 的 macOS CI 复算，以及 Android 0.1.1 的 P0 证据缺口 G1 基线用例数 198 / G6 v4.1 授权记录 / G4 工具链实测输出，
  P1 证据缺口 G1 用例数 221 / G3 冻结资产校验无执行证据 / G6 P1 条目未提交，
  与 P2 证据缺口 G1 用例数 223 / G3 冻结资产校验无执行证据 / G6 P2 条目未提交）。
- 未做的事：**未**复制 `PROGRESS.md` 的开发过程；**未**补齐或推测未归档的原始汇报内容；
  **未**修改任何业务内容（除本文件外无任何项目文件被修改）。

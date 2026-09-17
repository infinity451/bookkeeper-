# iOS-9 · 收口与跨端一致性报告（2026-09-17）

> 基线：`origin/master = f441893`（iOS-8 文档收口）。本阶段**不新增功能、不改代码**，
> 只做最终收口与跨端一致性核对；**未修改** Golden / BLIND / Baseline / Schema / migration / seed / Web / Android。
> 验证方式分两类并逐项标注：**机读**（脚本/测试/正则抽取）与**通读**（源码/文档对照）。

## 〇、结论摘要

- **三端语义一致性：通过**。枚举/默认值三端逐项相同（机读）；与 Web 冻结实现的一致性由
  **机器生成的 6 份跨端金标 + AI 契约快照**在 iOS 侧逐条比对（Core 测试真实执行）。
- **冻结材料零改动：通过**（`verify_frozen_assets.py` 23/23 + 3 个生成/一致性脚本全通过）。
- **需要修复（P0/P1/P2）：0 项**。未发现"已承诺能力与实现不符"或行为不一致的缺陷。
- **已登记并接受的三端差异：8 项**（§三 A）。
- **文档/范围缺口：3 项**（§三 B）——**均已于 2026-09-17 按领导裁决收口**：B-3 补齐哈希基线（见 §六）、
  B-1 账单导入登记为后续独立阶段、B-2 生物识别锁登记为已知能力差异。
- **未实现能力/开放项**：已按裁决统一收口（§四）——B-1 后置、B-2 不实现、使用/验收指引本轮不做；
  6.8 门禁计数与真机证据沿用既登记。
- **AI API Key / 模式（2026-09-17 产品裁决变更）**：**撤销**原"用户不配置 API"的表述 —— 当前**测试阶段**允许用户
  通过**现有 API Key 入口**自行填写**由开发者提供的测试 Key**；"AI 模式用户不可见"保留为**后续产品方向**，
  **API Key 配置入口不再列为当前遗留问题**。据此，Reviewer **P2-1 同步结论**：产品裁决已变更、
  **当前实现符合测试阶段需求，不再作为 P2**（详见 §四-3）。

## 一、验证证据（本机可复现）

| 证据 | 命令 / 方式 | 结果 |
|---|---|---|
| 冻结材料零改动 | `python ios/tools/verify_frozen_assets.py` | **23 项通过 / 0 失败**（按 原样/LF/CRLF 三形态判定） |
| iOS 类目树契约 | `python ios/tools/generate_ios_contract.py --check` | OK（16/75/91 与冻结源一致） |
| AI 契约快照 | `python ios/tools/generate_ai_contract.py --check` | OK（prompt/scope/收入词/错误表/**预算建议 prompt**/**查账意图 prompt** 与 `llm.py`/`gateway.py` 逐字一致） |
| DDL 跨端一致 | `python ios/tools/verify_schema_parity.py --self-test` | OK（表 6 / 索引 3 / 列定义 34 / 版本 4；删列负例报不一致） |
| iOS 测试（真实 macOS CI） | Codemagic build `6aab712bc8d8f482e78c0075`（commit `78c69c6`） | **Core 150/150、App 53/53，0 失败**，10/10 步骤 success |

**金标消费矩阵**（iOS 侧实际消费的冻结金标；机读抽取）：

| 冻结金标 | iOS 消费位置 | 消费方式 |
|---|---|---|
| `crossend/golden.json`（主） | `CrossEndAmountTests`(amount_form/amount_nl)、`CrossEndDateTests`(date)、`CrossEndClassifyTests`(normalize/classify/classify_keywords/classify_user_rules/detect_merchant)、`CrossEndDedupeTests`(dedupe)、`CrossEndModelSemanticsTests`(model_semantics)、`CrossEndDeleteProtectionTests`(delete_protection)、`TransactionServiceTests`(`manual.create`/`update`/`list`) | 逐条字段比对（数值容差 1e-6） |
| `crossend/import/golden_manual.json` | `TransactionServiceTests` | 9 条 create 用例逐条（成功落库字段 / 失败抛领域错误） |
| `crossend/report/golden_report.json` | `ReportCrossEndTests` | 5 报告 + 5 提醒 + 空库提醒，逐项（含 trace/文案） |
| `crossend/budget/golden_budget.json` | `BudgetCrossEndTests` | set 11 + orphan + progress 13 + advice 10，逐项（含 `summary_text` 逐字） |
| `crossend/ask/golden_ask.json` | `AskCrossEndTests` | 45 条用例逐项 + 冻结判卷 10/10 主样本、5/5 澄清正例 |
| `crossend/import/golden_import.json` | **无** | iOS 未实现账单导入（见 §三 B-1） |

## 二、逐项明细（维度 → 基准 → iOS → 结论）

| 维度 | Web / Android 基准 | iOS 实现 | 证据 | 结论 |
|---|---|---|---|---|
| 模型/字段/枚举/默认值 | `TxType{expense,income}`、`CategoryKind{expense,income}`、`PayMethod{现金,微信,支付宝,银行卡,其他}`、`ClassificationSource{manual,builtin_rule,user_rule,unclassified}`、`DeleteBlockReason{8 值}`；默认 `pay_method=其他`、`classification_method=manual` | 同（`Models.swift`） | **机读**枚举 wire 集合逐一相同（iOS↔Android）；Web `PAY_METHODS`/`CLASSIFICATION_SOURCES` 常量集合相同；三端 `create_transaction/createTransaction` 默认值相同 | 一致 |
| 金额 | 整数分；`AmountParser` + 口语金额解析（唯一权威，AI 不得生成/改） | 同 | 主金标 `amount_form`/`amount_nl` 全条通过；AI 路径复用同一解析器 | 一致 |
| 日期 | `DateParser`（歧义→澄清）；`M月D日` 等口径一致 | 同 | 主金标 `date`；月报 `as_of`/部分月截断由 report 金标覆盖 | 一致 |
| 分类 | 规则命中（`user_rule > builtin_rule`）优先；未命中不猜 | 同 | 主金标 `normalize`/`classify`/`classify_keywords`/`classify_user_rules`/`detect_merchant`；iOS-3 P1-1 修复后 App 层已带 UserRule | 一致 |
| 去重 | 金额+日期一致且备注归一化相同/互为子串；空备注永不判重 | 同（`DuplicateDetector`） | 主金标 `dedupe`；iOS-8 备份恢复复用同一去重器 | 一致 |
| 记账（增/改/删） | `create/update/delete` 全套校验；编辑默认不重分类、明确重跑才重分类；UserRule 防误学四条件 | 同（`TransactionService`） | `manual.create`（9 条）/`manual.update`/`delete_protection` 金标 | 一致 |
| 流水（筛选/分页/排序） | 日期闭区间、类目、收支筛选；每页 20；`tx_date DESC, id DESC` | 同（`LedgerDao.listTransactions`） | `manual.list` 金标逐条（含排序键） | 一致 |
| 个人余额 | 未设置不联动（≠0）；收入 + / 支出 −；删除撤销；编辑按差额；手动可改；批量导入不联动 | 同（`BalanceService`） | 无冻结金标：iOS-2 用例按 Android 口径逐条移植；两端实现逐行对照 | 一致（口径来源：Android 用例 + 对照） |
| 月报/异常提醒 | 默认最近已完成月；部分月 `is_partial`+`as_of` 截 today；环比仅已完成月且上月>0；12 月趋势含零；提醒仅支出、严格大于、历史不足/基线 0/当月 0 不触发 | 同（`ReportService`） | `golden_report.json` 逐项（含错误文案/空库） | 一致 |
| 预算/建议 | total 唯一（服务层 upsert）；分类预算仅 expense 一级类目；悬空预算只标记；进度窗口当月 1 日..today、超支=严格大于、level over/near/normal；建议摘要只含聚合、未设预算不调用 LLM | 同（`BudgetService`） | `golden_budget.json` 逐项（含 `summary_text` byte 级） | 一致 |
| AI 记账双模式（Gateway / 用户 Key） | prompt/错误码表/收入词/类目 scope 由服务端冻结实现定义；AI 只给理解结果 | 逐字副本（`AiPrompt`）；两通道共用 `AiHTTP` | AI 契约快照 `--check` OK（6 个字段逐字）；`AiCrossEndTests` | 一致 |
| **AI 仅候选、确认后落库** | 解析阶段绝不写库；只有用户确认才经 `TransactionService` 落账 | 同 | **源码级**：`AiEntryService.swift` 无任何 DAO 访问，唯一 `TransactionService.createTransaction` 调用在 `confirm` 内；`AiEntryViewModel` 不直接调 `TransactionService`（唯一出现是注释）；**测试**：解析后 0 笔、确认后 1 笔 | 一致 |
| 查账 | 四态 ok/clarify/unsupported/error；LLM 只给 `{intent,time_type}`；N/日期/范围/类目本地解析且与 LLM 交叉校验 | 同（`AskService`） | `golden_ask.json` 45 条逐项 + 10/10 + 5/5 | 一致 |
| 导出/恢复 | `bookkeeper-backup` v1：不含本地 id、类目路径、可选 `account_balance`；整体校验→单事务合并→失败整批回滚；合并不删除 | 同（`BackupService`） | 无冻结金标：iOS 用例与 Android `BackupServiceTest` 逐条对应（往返/旧格式/非法零写入/回滚/未知类目/悬空预算/空账本） | 一致（Android 为对照基准） |
| 隐私边界 | Android 6.7：单一网络出口、请求体仅用户输入/聚合摘要、无日志、无统计 SDK | iOS：**唯一出口** `AiHTTP.perform`（6 客户端）、端点精确 4 条、主机仅 `api.deepseek.com`、请求体实测字段固定且不含明细、导出/恢复零网络、生产代码零日志、零第三方依赖 | `LedgerEgressAuditTests`（5 条，机器校验）+ `IOS-8-EVIDENCE.md` | 一致（iOS 侧独立审计通过） |
| 冻结材料 | 边界文档登记 23 项哈希 | 全部一致 | `verify_frozen_assets.py` | 一致 |

## 三、跨端差异清单

### A. 已知且接受（8 项，均有登记位置）

| # | 差异 | 处置/登记 |
|---|---|---|
| A-1 | 生产通道把"模型/网关解析失败（`bad_response`）"映射为 **clarify**（iOS/Android），Web `ask_ledger` 为 **error** | 领导裁决（2026-09-17）**接受并登记**：`PROGRESS.md` iOS-7 段 + 本报告 |
| A-2 | `ReportService.parseMonth` 仅接受 **ASCII 数字**（Web `\d` 另接受 Unicode 数字） | 源码头登记；Reviewer 复核认可（方向更保守），冻结样本不可触发 |
| A-3 | 非法月份（如"13月"）：iOS/Android **澄清**，Web 抛异常（无冻结行为） | 源码头登记；Reviewer 已在 Web 源码确认 |
| A-4 | AI 记账在"金额未确定"时 iOS **不调远端**（Android 会调） | Reviewer iOS-4 P3-1 记录（流程经济性差异，不影响候选≠入账） |
| A-5 | 首页"本月收入/支出"由 iOS VM 本地求和（未走 `ReportService`） | Reviewer iOS-5 P3-6 记录，待领导决定是否改由服务层提供 |
| A-6 | iOS 的 AI 模式为**用户可见切换**（Android 构建期固定） | **已裁决（2026-09-17 产品裁决变更，见 §四-3）**：当前测试阶段保留**用户可自行填写测试 Key** 的入口；"模式用户不可见"保留为**后续产品方向** |
| A-7 | iOS 导出**不含** `gate_counters`（Android 6.8 门禁计数） | `IOS-8-EVIDENCE.md` §五登记；两侧解析均忽略未知字段 → 双向兼容 |
| A-8 | "类目不在冻结树"的处置：`BudgetService`/`AskService` **跳过并计数**（与 Android 同）；`ReportService` **抛错**（与 Web/Android report 同） | 各文件头登记（按各自基准实现，非实现漂移） |

### B. 文档缺失 / 范围缺口（3 项，**未改代码**）

| # | 缺口 | 事实与证据 | 建议处置 |
|---|---|---|---|
| B-1 | **账单导入未实现，且任务书编号与已执行批次不一致** | 任务书 `iOS-3 · 账单导入（对应 6.3 后半）`；但已执行并复核的「iOS-3」= **SwiftUI UI 用户操作层**（`Reviewer.md` iOS-3 条目明确写"任务书 §iOS-2 的 UI 层交付"）。iOS 侧无任何导入解析器/`ImportService`（机读：`ios/**` 无导入相关符号）；`RootView` 的「导入账单」为占位并标注后续阶段 | **需领导裁决**：① 另立阶段补做导入；或 ② 更新任务书/编号对照说明。本轮**不新增功能**，未改动 |
| B-1 | **账单导入未实现，且任务书编号与已执行批次不一致** | 任务书 `iOS-3 · 账单导入（对应 6.3 后半）`；但已执行并复核的「iOS-3」= **SwiftUI UI 用户操作层**（`Reviewer.md` iOS-3 条目明确写"任务书 §iOS-2 的 UI 层交付"）。iOS 侧无任何导入解析器/`ImportService`（机读：`ios/**` 无导入相关符号）；`RootView` 的「导入账单」为占位并标注后续阶段 | **已处置（2026-09-17 领导裁决）**：**登记为后续独立阶段，本轮不开发**（不新增功能、不扩 scope）。 |
| B-2 | **生物识别锁未实现**（Android 6.7 含 `LockGate`/锁屏页） | 机读：`ios/**` 无 `LocalAuthentication`/生物识别相关代码；任务书 iOS-8 范围只列"导出/恢复 + 系统文件选择器 + 账本不出设备审计"，未列锁 | **已处置（2026-09-17 领导裁决）**：**不实现**，仅登记为 **iOS/Android 已知能力差异**（本表即登记位置）。 |
| B-3 | **5 份子金标未纳入哈希基线** | 边界文档仅登记主金标 `crossend/golden.json`（机读：文档中 `crossend` 命中仅 2 行）与 `builtin_rules.json`；iOS `FrozenAssetIntegrityTests` 对其余 5 份只断言"存在 + 合法 JSON"，**未做哈希比对** | **已处置（2026-09-17 领导裁决）**：补齐 5 份 SHA-256 登记（边界文档 §6.1.2）+ iOS 测试改为校验**全部 6 份**；详见 §六「B-3 收口记录」。 |

### C. 需要修复（P0/P1/P2）

- **无**。未发现"已承诺能力与实现不符"、行为不一致或安全边界缺陷。

## 四、未实现能力与开放项（**2026-09-17 领导裁决后的收口状态**）

| # | 项目 | 裁决 / 状态 |
|---|---|---|
| 1 | **账单导入**（= B-1；任务书 iOS-3） | **登记为后续独立阶段，本轮不开发**（不新增功能、不扩 scope） |
| 2 | **生物识别锁**（= B-2；Android 6.7 有） | **不实现**，仅登记为 **iOS/Android 已知能力差异**（见 §三 B-2） |
| 3 | **AI API Key / AI 模式**（= A-6；**2026-09-17 产品裁决变更**） | **撤销**原"用户不配置 API"的裁决表述（原"用户不可见 + 用户不配置 API"不再成立）。<br>**当前测试阶段（生效口径）**：允许用户通过**现有 API Key 入口**（`AiEntryView` 的 `SecureField` → `AiEntryViewModel.saveKey` → 本机 Keychain）**自行填写由开发者提供的测试 Key**；模式 B（App → DeepSeek 直连）即当前测试通道。<br>**"AI 模式用户不可见"保留为后续产品方向**（不撤回）→ 因此**API Key 配置入口不列为当前遗留问题**，也不再要求本轮"最小修复移除入口"。<br>**当前不做 API Key 硬编码、不写入仓库**：源码零凭据（Key 只在 Keychain + `Authorization` 头；不入仓、不进日志/导出）；测试仅用 `InMemoryAiKeyStore(key: "sk-test")` 桩。<br>**后续服务端化（Gateway / 服务端 AI）就绪后再评估**模式收敛与入口处置（正式域名/Token 到位前不启用模式 A）。<br>**Reviewer P2-1 同步结论**：产品裁决已变更 → 当前实现（会话级模式 + 用户可填测试 Key 入口）**符合测试阶段需求**，**不再作为 P2**；Reviewer 要求的"用户可自行配置 API Key"这一半**书面披露由本条补齐** ✓。 |
| 4 | **6.8 门禁计数** | iOS 未实现（故导出不含 `gate_counters`）；沿用既登记（双向兼容） |
| 5 | **真机冒烟证据** | 本机无设备/模拟器：结论来自 Codemagic macOS CI（模拟器）+ 源码/金标复核；真机项后置 |
| 6 | **子金标哈希基线**（= B-3） | **已收口**（见 §六） |
| 7 | **《iOS 使用/验收指引》草稿** | **本轮不做**（依 2026-09-17 裁决；保持未产出状态） |

## 六、B-3 收口记录（2026-09-17）

**修改文件（仅此 2 个，金标 JSON 本身未改）**：

1. `STAGE6-CROSSEND-VALIDATION-BOUNDARY.md` §6.1.2：在既有主金标与规则资产登记之后，追加 **5 份子金标**的
   `路径：SHA-256 哈希` 内联登记（原样/CRLF 形态，与主金标同款判定规则）：
   `ask/golden_ask.json`、`budget/golden_budget.json`、`import/golden_import.json`、
   `import/golden_manual.json`、`report/golden_report.json`。
2. `ios/BookkeeperCore/Tests/BookkeeperCoreTests/FrozenAssetIntegrityTests.swift`：
   `testCrossEndGoldensExistAndMainGoldenMatchesRecordedHash` 由"仅主金标做哈希比对"扩展为
   **对 `RepoPaths.crossEndGoldens` 全部 6 份逐一**：存在 + 合法 JSON + 与边界文档登记哈希**三形态等价**。
   （方法名保留：`IOS-0-EVIDENCE.md` 与归档 CI 日志引用了原名，避免制造文档漂移；已在源码注释说明。）

**连带效果（正向）**：登记进边界文档后，`ios/tools/verify_frozen_assets.py` **自动开始校验这 5 份**
（其期望清单即来自该文档）→ 一处登记同时覆盖 iOS 测试与 Python 冻结门禁。

**校验结果（本机实跑，退出码 0）**：

| 命令 | 结果 |
|---|---|
| `python ios/tools/verify_frozen_assets.py` | 入库资产通过 **28 项**（原 23 + 新增 5），失败 **0** |
| 6 份金标哈希比对（模拟 iOS `expectedHash`/`matchesRecordedHash`） | **6/6 通过**（命中形态：raw/CRLF） |

**未触碰**：5 份金标 JSON 字节、主金标、`builtin_rules.json`、`S3-EVAL-BASELINE.md`、`BASELINE-ALIGN-REVIEW.md`、
`BLIND-REPORT-6M.md`、`samples/*`、`testdata/*`、Web、Android、Schema/migration/seed。

## 五、冻结材料零改动证明（哈希）

| 冻结项 | 边界文档登记 | 当前实际 | 判定 |
|---|---|---|---|
| `android/app/src/test/resources/crossend/golden.json`（主金标） | `eebb8e32b301…` | 原样形态命中 | 一致（未改动） |
| `android/app/src/main/assets/builtin_rules.json` | `893027bc25e6…` | 原样形态命中 | 一致（未改动） |
| 其余 21 项（`app/services/*.py`、`tests/self/*`、`testdata/*`、`samples/*`、评审文档等） | 见边界文档 | `verify_frozen_assets.py` 逐项等价 | 一致（23/23） |
| 5 份子金标（ask/budget/import/manual/report） | **已登记（2026-09-17 补齐，见 §六）** | 存在 + 合法 JSON + **哈希三形态等价**（`verify_frozen_assets.py` 28/28 通过） | 一致（B-3 已收口） |

复现：

```bash
python ios/tools/verify_frozen_assets.py
python ios/tools/generate_ios_contract.py --check
python ios/tools/generate_ai_contract.py --check
python ios/tools/verify_schema_parity.py --self-test
```

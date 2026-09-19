# 进度记录（PROGRESS）

## 开工回执（任务 0 · 第 6 步，≤10 行）

- **理解目标**：当前执行目标 = 阶段 0（数据模型+类目体系）+ 阶段 1（手动记账+纯规则分类）；严格以【公共契约】为对齐基准，不自我扩展。
- **执行顺序**：核对环境 → 建骨架+hello → db(外键) → 数据模型 → 删除保护/seed → 金额解析 → 各自自测。
- **最大风险**：① SQLite 默认关闭外键会令删除保护失效——已用 `PRAGMA foreign_keys=ON`（每个连接）解决并验证；② 金额浮点精度——已用整数分存储 + 拒绝超两位小数（不静默舍入）；③ 内置规则库红线——不得以 samples/ 判卷样本为输入。

## 一、Web 端整体开发

### Stage 0：环境与基础

#### 任务 0：环境 + 骨架
- 项目内独立 venv（`.venv`，Python 3.12.3）；`requirements.txt` 锁定范围（清华源已装：fastapi 0.141.1 / uvicorn 0.52.4 / sqlalchemy 2.0.52 / jinja2 3.1.6 / python-multipart 0.0.32 / pytest 9.1.1）。
- 建【公共契约】目录骨架：`app/`、`app/services/`、`tests/self/`、`samples/`、`tests/`、`data/`。
- `app/main.py` 建 FastAPI 实例 + `run.py` 启动；**验证：`http://127.0.0.1:8000/` 返回 `200 {"message":"hello"}`**。

#### 任务 0.1：数据模型（Category / Transaction / UserRule）
- `app/models.py` 三类模型，字段名/类型按契约；金额整数分、时间 UTC（naive）、`kind` 二级继承一级。
- 枚举校验：`pay_method`(固定集)、`tx_type`、`classification_source`、`kind` 非法即 ValueError。
- 外键/索引：`Transaction.category_id`、`UserRule.category_id` 外键；索引(created: tx_date, category_id)。
- 删除保护：`app/services/category.py: delete_category()`，契约五类阻止（is_system / 非叶子 / 被交易引 / 被用户规则引 / 被内置规则引）并可读提示。
- **测试结果：`tests/self/test_models.py` 17 用例全部通过（pytest，内存 SQLite，每用例独立会话）。**

#### 任务 0.2：类目 seed（幂等）
- `seed_categories()`：一级支出 9 类 + 一级「收入」（含预置二级），`is_system` 兜底（其他/其他收入）标 True；幂等。
- **测试：seed 两次类目不重复；树完整（10 个一级，收入分支齐全）。**

#### 金额解析（0.1 反向验证：非法金额报错）
- `app/services/amount.py: parse_amount_to_cents()`：金额转分，最多两位小数、>0，非法即 ValueError（不四舍五入）。
- **测试：`tests/self/test_amount.py` 11 用例全部通过。**

### Stage 1：手动记账与规则分类

#### 任务 1.1 记账页
- `app/services/classify.py`：实现 `classify()` 基础匹配（归一化/子串/user_rule>builtin/等长歧义→未分类）；`classify()` 契约入口（内部 SessionLocal）+ `_classify(session,...)`（供记账同事务复用）。
- `app/services/transaction.py`：`create_transaction()` 承载入库校验 + 自动分类前置（手动/自动分类/未命中兜底或报错）。
- `app/services/category.py`：新增 `get_category_tree()`（两级类目树，供表单级联）。
- `app/main.py` + `app/templates/add.html`：`GET/POST /add` 记账页（金额/类型/叶子类目/日期默认今天/备注/支付方式/分类方式，类型与分类方式联动，失败回填错误）。
- **验收通过**：Web 录入 10 笔（含收入 2、自动分类 3）全部入库正确，`classification_source` 正确（3×builtin_rule、5×manual 支出、2×manual 收入），金额正确转分（已贴实际输出）。
- 小 bug 修复：POST 成功后 `?ok=1` 的保存成功提示（GET 路由读取 query 参数）。

#### 类目体系调整（领导纪要，2026-09）
- **支出类目**：一级 9 个（餐饮/交通出行/购物消费/居住缴费/娱乐休闲/医疗健康/学习工作/人情往来/其他），各自二级按纪要。
- **收入类目独立（本次新增）**：与支出彻底分开，一级 7 个（工资薪酬/兼职经营/投资理财/资产收入/退款报销/红包礼金/其他收入），各自带二级叶子；不再有单一"收入"根。`is_system` 兜底：支出"其他"→"其他"、收入"其他收入"→"其他"。选收入只展示收入类目、选支出只展示支出类目（`get_category_tree(kind=...)` 过滤，`/add` 联动）。
- **「商户」与「分类」彻底分开（方案 1）**：不新增 Merchant 表（守公共契约，模型仍 Category/Transaction/UserRule 三类）；商户仅为分类识别维度，以 `merchant_token → category_id` 存在于内置规则（`merchant` 字段）与 UserRule。未来真实需求再经新任务书扩展模型。
- 内置规则库为 `merchant → category_path` 输出映射（仅支出命中）：美团/饿了么→餐饮·外卖、星巴克→餐饮·咖啡奶茶、滴滴/高德打车→交通出行·打车、京东→购物消费·数码家电；收入不自动分类（默认归"收入·其他"，可手动调整）。
- 演示库 `data/bookkeeper.db` 已重建：**16 个一级（9 支出 + 7 收入）、共 91 类目**。
- 测试：`tests/self` 57 用例全过（含收入类目迁移与任务 1.2 新增用例）。

#### 任务 1.2 流水列表
- `app/services/transaction.py` 新增：`list_transactions()`（日期**闭区间**含首尾/类目/类型筛选，**每页固定 20 条**，日期倒序）、`update_transaction()`（**编辑默认不自动重新分类**：仅改备注时 category_id 与 classification_source 保持；明确选 `auto` 才重跑规则更新两字段，未命中保留原分类；手动改类目置 `manual`）、`delete_transaction()`。
- `app/main.py` + `app/templates/list.html`、`app/templates/edit.html`：`GET /txs` 列表页（筛选表单/分页/每行编辑删除带确认）；`GET/POST /txs/{id}/edit`（类型只读，默认"手动不重分类"，可选自动）；`POST /txs/{id}/delete`；记账页加导航。
- **测试**：`tests/self/test_listing.py` **12 用例全过**（闭区间边界、每页 20、类目/类型筛选、编辑不重分类、auto 重分类、auto 未命中保留、删除不可见等）。
- **Web 验证**：录入 6 笔演示数据后列表渲染/收入筛选/闭区间 [2026-01-05,2026-01-11]=4 行/类目筛选/编辑仅改备注保持 source/删除后不可见 均通过（领导另有 2 笔浏览器自录数据，保留未动）。

#### 任务 1.3 规则分类引擎（内置规则库扩充 + 准确率基线）
- `classify.py` 内置规则库扩充为 **100 条 merchant→category_path 规则**（按一级类目分组：餐饮/交通出行/购物消费/居住缴费/娱乐休闲/医疗健康/学习工作/人情往来/其他），含别名/平台/品牌词；关键词较长优先、等长歧义→未分类、income 不处理等契约行为不变。
- **中立红线声明（构建时间线）**：规则库与准确率样本均为执行者**按生活常识自建**，samples/ 判卷样本自始至终未注入、未参考；本轮起规则库**冻结为基线**，判卷注入后不得为提分修改（修真实 bug 先写 BLOCKED）。
- 新增 `tests/self/accuracy_data.py`（**50 条支出样本**：46 命中商户 + 4 无规则商户期望未分类；5 条收入备注）与 `tests/self/test_accuracy.py`（空 UserRule + 固定预置 + 固定内置基线）。
- **测试结果**：`[任务1.3 准确率] 50/50 = 100.0%（要求 ≥85%）`；收入样本不触发自动分类（契约返回）；全量 `tests/self` **59 passed**。
- 本次 commit 即**规则库冻结基线**。

#### testdata 真实账单参考（2026-09 领导提供，供阶段 2 导入解析对齐）
- `testdata/支付宝交易明细(20260807-20260907).csv`：**GBK 编码**文本；头部为导出人信息块（姓名/账户/导出信息），明细区列含交易时间、交易分类、交易对方、商品说明、收/支、收付款方式等；一自然月约 115 行。
- `testdata/微信支付账单流水文件(20260807-20260907)_20260907092052.xlsx`：**标准 XLSX**（`sheet1.xml` + `sharedStrings.xml`），微信官方导出格式。
- 隐私：个人真实账单仅本地参考（数据不出本机、不随文档/记忆外传明细）；领导后续会补充更多数据。
- 解析实现与所需依赖（如 xlsx 需 openpyxl）留待**阶段 2 启动**时处理；新增依赖按红线先写 BLOCKED 裁决。
- 说明：以上数据不构成内置规则库输入（规则库已冻结基线，见任务 1.3）。

#### 任务 1.4 纠错反馈学习（防误学）
- `classify.py` 新增 `detect_merchant(remark)`：从备注识别命中的**最长关键词对应内置商户**，等长歧义/未命中返回 None（"只学习可识别商户"判定）。
- `transaction.py`：编辑交易（`update_transaction`）中，仅当**原分类确实来自规则引擎（builtin_rule/user_rule）且被手动改类目推翻**时，按原备注识别商户并 `upsert_user_rule`（merchant_token 唯一、重复纠正**覆盖更新**=保留最近一次用户决定）。纯手选不学、收入不自动不学、备注无法识别商户不学。
- **测试**：`tests/self/test_learning.py` 5 用例全过（推翻后落库一条且同商户再命中新规则；重复纠正覆盖不新增行；纯手选不学；自标 token 不学；收入不学）。
- **Web 端到端**：自动入库 builtin → 编辑推翻 → UserRule(美团→三餐) 落库 1 条 → 同商户再自动分类 source=user_rule 命中三餐；纯手选编辑不新增；验证痕迹已清理。
- 全量 `tests/self` **64 passed**。

#### Review 修复与记录（独立 Review 结论落地，2026-09）
- **【P1-修复】应用启动自动建库与 seed**：`main.py` lifespan 启动时幂等执行 `init_db()` + `seed_categories()`。
  **验证（实际输出）**：删除 `data/bookkeeper.db` 后重启 → 库文件自动生成 → `GET /add` 200 且类目树完整 → POST 记第一笔成功（9.9→990 分，三餐/manual）。验证后已恢复原库（57 笔）。全量 `tests/self` 复跑 64 过。
- **【P1-已满足】** 任务 1.4 已于 commit `6bddf1a` 正式收口（含 test_learning.py 5 用例、PROGRESS 更新、64 passed）；Review 结论基于稍早快照，无需重复动作。
- **【P2-记录，暂不处理】** ① 50/50=100% 为自建中立样本自测结果，不代表真实世界泛化（真实数据待阶段 2 导入后积累真实案例，届时单独规则 Review）；② 内置规则经类目名称路径引用，类目重命名后规则可能失效（启用前评估）；③ UserRule 按 merchant_token 子串匹配，同前缀商户可能互相覆盖，暂接受并记录。
- **【收入分类差异-记录】** 收入类目按领导纪要改为**独立 7 个一级**（工资薪酬/兼职经营/投资理财/资产收入/退款报销/红包礼金/其他收入），与任务书 0.2 示例（单一"收入"一级 + 工资奖金等 5 个二级）不同；属 B1「树可改」+ 领导明确需求。判卷尚未注入、无法确认是否有硬断言；**待判卷注入后核验**，若判卷对收入类目结构有硬断言，按 BLOCKED 上报裁决，不擅自回退。

#### 阶段 1 最终 Review（独立 Review 结论，2026-09）
- **结论：开发侧通过，可进入阶段 2**（1.1 记账/1.2 流水/1.3 规则分类/1.4 纠错学习/全新环境启动/测试均 ✅）。
- **P2 四条记录、不重构**：① 商户 token 子串过宽（如"美团"可能覆盖"美团单车"）；② 收入编辑页仍展示"按备注自动分类"选项（后端已拒收入 auto，仅 UI 提示问题）；③ UserRule 与交易更新非单事务（学习先于交易提交，理论原子性缺口）；④ 100% 准确率为自建样本自测，不代表真实世界泛化（真实案例待阶段 2 导入后积累，单独 Review）。
- **人工用户验证门禁延期**：使用/验收指引 + 反馈收集表 + 朋友试用 **延期至 App 版本**，阶段 1 记为开发指标完成，不阻塞阶段 2。

### Stage 2：账单导入

#### 阶段 2（进行中）：账单导入
- **任务 2.2 支付宝导出解析完成**：编码自适应（utf-8-sig/gbk）、跳信息块、表头定位、收/支方向、金额→整数分、过滤「不计收支/非交易成功」与异常时间行（宁缺勿错）。自测 8 用例过；**真实账单冒烟：42 条有效收支（40 支出 / 2 收入）**，与人工统计一致。
- **任务 2.1 微信导出解析完成**：openpyxl（3.1.5）经领导裁决已加入 requirements.txt（BLOCKED 归档）。解析官方 XLSX（表头定位、收/支+当前状态组合过滤：支出保留 支付成功/对方已收钱/已转账，收入保留 已存入零钱；剔除退款/退还/提现中性）。自测 4 用例过；**真实账单冒烟：134 条（115 支出 / 19 收入）**，与官方汇总扣除退款/提现后预期一致。
- **任务 2.3/2.4/2.5 服务层完成**：`importing.py` 提供 `mark_duplicates`（**去重口径封死：金额+日期一致 且 备注归一化后相同或互为子串**；空备注不判）、`build_preview`、`import_records`（单事务批量：支出命中走规则、未命中落兜底"其他"标 unclassified、收入默认"收入·其他" manual；失败整批回滚）。自测 11 用例过。
- **阶段 2 Web 层完成（上传→解析→预览→确认→单事务入库）**：`main.py` 增加 `/import`（上传/预览/确认/取消），预览数据以 token 暂存 `data/tmp_import/`（gitignore），确认前零写入、取消即丢弃；预览展示 总行数/收支笔数/金额合计/重复行/无法自动分类行（将归入"其他"待确认）。导航新增「导入」。
- **修复记录（开发中发现）**：① mark_duplicates 内部去重曾漏"金额+日期一致"前提（同备注不同金额误判重复）——已修 + 回归用例；② 预览页重复标记因 zip 解包错误全行误标——已修。均已在真实账单 Web 闭环复验。
- **阶段 2 Review 修复（Review 通过无 P0/P1，2026-09）**：③ 损坏/加密 xlsx 上传不再 500——`parse_wechat_xlsx` 将 load/结构异常统一包装为 ValueError，页面可读报错（+回归测试，零写入实测）；④ 导入金额超过两位小数直接拒绝不静默舍入（与手动入口一致，+回归测试）；⑤ 预览金额改为 支出/收入分列且**不含重复行**，重复行金额单列注明"将跳过，金额不计入"（`build_preview` 返回 expense/income/duplicate_sum_cents）。
- **P2/P3 记录（不处理，不扩范围）**：空备注永不判重（设计取舍）；预览 token 无过期清理（遗留文件已本地清理一次，机制留待后续）；收入导入落"其他收入·其他"与预览文案"收入·其他"小差异（展示层）；预览金额 43860 分显示为 438.6（去尾零展示风格，与列表一致）。
- **Web 闭环验证（真实账单）**：支付宝 42 行预览 → 确认导入 41 笔（跳过真实重复 1 笔）→ 同文件重复导入 0 笔全跳过；微信 134 行预览正常（重复 1 行）；坏文件解析失败零写入；取消零写入；库保持/恢复一致。
- 自测全量 `tests/self` **89 passed**。
- **第二轮真实数据 Review 处理（2026-09，结论：主要问题非规则不足，而是平台聚合词"自信错分"；大量未分类属正确不猜）**：
  - **①【已处理】支付宝内部资金流过滤**：`交易分类 == "账户存取"`（小荷包转入/转出等资金池移动）不再作为收支入账，与微信"提现/中性"口径对齐；列为可选（精简/判卷表头兼容）。回归用例 ×2；**真实账单验证：支付宝 42→39（支出 40→38、收入 2→1），微信 134 不变**。全量 `tests/self` **91 passed**。
  - **②【产品候选 · 待裁决，暂不实现】**："未命中 → 用户手动分类 → 用户显式勾选'记住此商户' → 写入 UserRule"（复用 UserRule，不新增 Merchant 表；不得自动学习）。解决真实账单高频本地小店/转账等"信息不足未分类"无学习入口的缺口。
  - **③【暂不修改】**：平台聚合词（美团/京东/苏宁等）默认映射等判卷样本注入并完成当前基线验收后的规则 Review。
  - **④【暂不做】**：不新增 Merchant 表、支付宝专用分类字段、confidence/ML/复杂分类机制。真实数据案例继续记录。
- **待办**：判卷注入后按 samples 对齐解析字段/表头并确认两平台各 100 条解析正确率 ≥95%；**真实账单数据复盘**（下一步：观察分类误判/商户歧义/特殊交易，记录真实案例后单独规则 Review）。

#### Stage 2 Final Acceptance（通过，2026-09 · 正式收口）

- Reviewer 已独立复核通过（22 Batch 全覆盖、逐行复核）。
- **微信：1735/1735 = 100%**；**支付宝：315/315 = 100%**；**0 failure**（目标各平台 ≥95% 达标）。
- 数据源：新一年导出（微信 xlsx / 支付宝 csv）；Gold 私有（testdata/STAGE2-GOLD-*，解析层：收支/日期/金额分，不入 git）；Blind batch 见 samples/。
- 报告与原始证据：`S2-ACCEPT-REPORT.md`、`S2-ACCEPT-RAW.json`；口径见 `STAGE2-FINAL-BLIND-README.md`。
- **观察项（非阻塞，仅记录）**：支付宝新一年另有 **86 行 交易状态=「支付成功」**（与「交易成功」并存的成功表述），当前口径只收「交易成功」故未纳入分母；若未来判卷/验收以"全部成功支付"为期望口径，需另行裁决后再对齐。
- 收口后不再修改代码/解析口径/Gold/Blind/规则。

### 判卷注入现状
- `tests/`、`samples/` 当前均无文件（判卷尚未注入）；自测全部放 `tests/self/`。

### Stage 3：对话记账

#### Stage 3（完成）：对话记账（LLM 轻后端代理）· 依据 STAGE3-TECH-SPEC v2.0 · 经 Reviewer 独立复核通过

- **S3-P0 完成（后端解析服务）**：`app/services/llm.py`——.env 最小配置加载（key 仅后端）、确定性金额解析（唯一才返回；裸整数/超两位/“X块Y”角分口语/多金额→澄清不猜）、确定性日期解析（今天/昨天/显式日期；周几无上下文/多日期→歧义澄清；无日期词默认今天可改）、方向启发、DeepSeek 标准库直调（零新增依赖）、候选校验（仅现有叶子，非法丢弃）、LLM 响应中金额/日期字段服务端丢弃（双保险）、规则优先（命中→success 不调 LLM；未命中→LLM Top≤3+confirm）、三态 success/confirm/error（不写库）、FixedWindowRateLimiter（单机全局窗口、.env 可配、测试不豁免）。
  - `main.py`：`POST /api/ai/parse`（三态 JSON；429 限流；日志不含请求正文）。
  - **测试**：`tests/self/test_llm.py` 用例全过；全量 `tests/self`（各里程碑后 107→114 passed）。
- **S3-P1 完成（对话记账页 + 确认入库）**：`GET /ai` + `POST /api/ai/confirm`（复用 `create_transaction` 的 `source_override`：规则命中→builtin_rule、LLM/手选→manual、未分类→兜底叶+unclassified）；parse 任何状态不落库；P1 修复（候选 source 语义归一、跨日测试注入固定 today）经 Reviewer 二轮通过。
- **S3-P3 完成（50 条自然语言评测集冻结 + REAL 正式跑分）**：
  - 评测集 `tests/self/nl_eval_data.py`（50 条，11 类场景）+ 口径 `NL-EVAL-50.md`；运行器 `tests/self/eval_runner.py`；评测基线记录 `S3-EVAL-BASELINE.md`。
  - **最终结果：Overall 46/50 = 92%**（Report-3，`S3-EVAL-REPORT-3.md`/RAW-SCOPE）；**vocabulary mismatch 17→0**（最小修复：默认真实 LLM 调用注入冻结树叶子清单，commit 382cca6）；Rule/确定性段 27/27、amount/date/type 100%、正确未分类 4/4、error 0。
  - **Reviewer 已独立复核通过，Stage 3 正式收口**：不再修改代码/Prompt/评测答案/Stage 1 规则或继续调优。
  - **后续候选（非 Stage 3 阻塞项，仅记录）**：L06/N02/G01/I03 四条模型叶子语义差异（电影→娱乐活动 vs 影视音乐、水果→零食饮料 vs 买菜、歧义样本单候选、闲鱼→未含兼职收入）；I03 边界观察（模型建议命中默认叶致候选重复；树内含 `/` 叶子名如 资产收入·设备/物品出租 被建议时服务端 format 拒绝）。均留待后续单独 Review，不在 Stage 3 处理。
  - S3-P2 语音暂缓（排 Web MVE 后）。

### Baseline 固化（REALDATA-GOLD-6M 盲测，2026-09 · commit 6f38fc0）

- 盲测结果正式固化为**后续迭代 Baseline**（BLIND/GOLD/判卷结果**不再修改**；本轮起不据其反哺冻结规则库）。
- 指标：Overall Agreement **46.84%** ｜ Gold classified 正确分类覆盖率 **18.04%** ｜ 命中后分类准确率 **79.31%** ｜ Gold unclassified 错误自动分类率 **0.71%** ｜ 正确保持未分类 **99.29%**；verdict = 一致 **185** / 漏分类 **197** / 错分类 **12** / 过度分类 **1**。
- 文档：`BLIND-REPORT-6M.md`（盲测与归因）、`BASELINE-ALIGN-REVIEW.md`（对齐审阅复算）；Gold v2（testdata/，395 支出：classified 255 / unclassified 140）。
- 状态：**Stage 1 ✅、真实数据基线 ✅、Stage 2 ✅（Final Acceptance 通过：微信/支付宝解析各 100%）、Stage 3 ✅（92%，Reviewer 通过）、Stage 4 ✅（正式收口：月报/异常提醒/自然语言查账，见下文收口节）**；后续按任务书推进阶段 5（预算与建议）。

### Stage 4：月报、异常提醒与查账

#### Stage 4.1 月度报告（服务层完成，2026-09 · commit e97bdf0）

- 规划依据：`STAGE4-PLAN.md` v0.2（Reviewer 复核通过）。本轮**只做 4.1 服务层 + pytest，不做 /report 页面、不做 4.2/4.3**。
- 新增 `app/services/report.py`：`build_monthly_report(session, month=None, today=None)` 确定性整数分聚合，输出收支分列合计、一级类目汇总（叶子汇总到一级、含占比，树序）、近 12 个自然月趋势（空月补 0）、分侧环比（支出/收入各自 本月 vs 上月）。
- 关键口径落地（对齐 v0.2）：默认月 = **最近已完成自然月**（当前自然月的上一月，跨年正确）；显式查看未完成当月 → `is_partial=True` + `as_of=today`，统计上界截到 today（"数据截至今日"，未来日期不入账），**不做环比**；环比仅对已完成月，上月合计为 0/不存在 → `comparable=False` 明确不可比（不产出误导百分比）；月份参数严格 `YYYY-MM` 校验。
- 新增 `tests/self/test_report.py`：12 用例，全部固定注入 `today=2026-09-05`（保证确定性）；覆盖分列/汇总/占比/趋势/环比/部分月截断/未来月/非法参数/整数分。
- 测试输出：`tests/self` 全量 **126 passed**（114 基线 + 12 新增），1.3 准确率 50/50 保持。**待 Reviewer 独立复核后**再做 /report 页与 4.2/4.3。

#### Stage 4.2 异常提醒（服务层完成，2026-09 · commit 2f3a273）

- 规划依据：`STAGE4-PLAN.md` v0.2。本轮**只做 4.2 服务层 + pytest，不做 /report、4.3、/ask**；不顺手修复 4.1 遗留 P3 观察项。
- `app/services/report.py` 追加 `alert_monthly_categories(session, month=None, today=None, n=2.0)`：输出 `{month, is_partial, threshold_n, evaluated, reason, alerts[], notes[]}`；alerts 每项 `{category_id, category_name, month_total, baseline_avg, ratio, n}`（按 ratio 降序）。
- 冻结口径落地：目标月与报告同月（默认最近已完成月）；**只检查支出一级类目**（收入不参与）；基线 = 前 3 个完整自然月月均值；N 默认 2 参数化；触发判定用整数比较 `month×3 > n×base_total`（无浮点除法误差，ratio/月均仅展示 round）；**历史不足 3 个完整自然月**（账本最早交易晚于基线首月）/ 部分月 / 未来月 / 无交易 → `evaluated=False` + reason；**基线均值为 0** → notes 提示「近 3 月无支出，暂不预警」不触发；**当月为 0** → 不报；不产出误导性百分比/阈值。
- 新增 `tests/self/test_alerts.py`：12 用例，固定注入 `today=2026-09-05`（默认目标月 2026-08，基线月 2026-05/06/07）；覆盖触发/精确阈值不触发（严格大于，+1 分即触发）/N 参数化与非法 N/历史不足与恰足/基线 0/当月 0/部分月/未来月/无数据/收入不参与/整数分无浮点漂移。
- 测试输出：`tests/self` 全量 **138 passed**（126 + 12 新增），1.3 准确率 50/50 保持。**待 Reviewer 独立复核后**再做 /report 页与 4.3/4.2 提醒展示。

#### Stage 4 /report 页面（展示层完成，2026-09 · commit 295df30）

- 仅做页面展示；**未改 4.1/4.2 服务层口径**，未做 4.3//ask/预算等扩展，未处理已记录 P3。
- 新增 `GET /report`（app/main.py）与 `app/templates/report.html`；base.html 导航新增「月报」。
- 页面内容：月份选择（type=month，默认服务层最近已完成自然月；「最近已完成月」一键重置）；支出/收入合计卡；支出/收入一级类目汇总（占比条，服务层 share_pct）；近 12 个月收支趋势（**ECharts 按冻结口径走 CDN** jsdelivr，`onerror`+纯文本数字 `<details>` 兜底）；环比（支出/收入分侧，涨跌颜色按类目方向，仅展示服务层 pct）；部分月/未来月状态提示（文本源自服务层 is_partial/comparison reason）；4.2 异常提醒（alerts/notes/不评估 reason/无异常，标题展示 N）。
- **展示纪律**：页面只展示服务层 `build_monthly_report` / `alert_monthly_categories` 返回数字；金额一律服务层整数分 → 仅格式化元文本；环比/占比/月均/倍数等在页面层零计算（服务层是唯一事实来源）；ECharts 仅绘制服务层 trend 序列。
- 页面冒烟（真实 uvicorn + HTTP，开发库 57 行）：`GET /report` 200 且含全部区块与 echarts CDN 引用；默认选中月份 = 最近已完成自然月（2026-08）；`month=2026-13` → 200 + 错误回显回退默认；部分月 2026-09 / 未来月 2026-12 → 200 + 状态提示；2026-08 渲染合计 支出 ¥10957.53 / 收入 ¥25959.69、环比 -31.45%、提醒 notes「医疗健康：该类近 3 月无支出，暂不预警」、13 行分类行；全程无 Traceback。临时冒烟脚本已删。
- 测试输出：`tests/self` 全量 **138 passed** 保持（服务层未动）。**待 Reviewer 独立复核**（页面冒烟为真实运行证据，未引入 httpx 等新依赖）。

#### Stage 4.3 自然语言查账（服务层 + 测试/评测完成，2026-09 · commit 7cad921）

- 规划依据：`STAGE4-PLAN.md` v0.2。本轮做**服务层 + 测试/真实评测**；/ask 页面与 /api/ask 下一轮；未做预算/预测/建议等扩展；未改 Stage 1-3/任务书/冻结口径/Gold/BLIND/Baseline；评测后未据结果调 prompt 刷分。
- 新增 `app/services/ask.py`：`ask_ledger(session, text, today=None, llm_call=None, trace=False)`——LLM 输出仅 {intent,time_type} 枚举校验 → 原句本地解析 N/日期端点/类目（映射校验冻结树）→ 确定性 SQL 聚合。返回契约：ok（金额分精确/count）/ clarify / unsupported / error（复用 Stage 3 LLMError 语义）。
- `app/services/llm.py`：提取通用底层 `_chat_completions`（`_chat_json` 委托不变，Stage 3 行为保持）+ `chat_for_ask_intent`（4.3 专用意图识别，仅枚举、不见账务数字）。
- 本地解析覆盖：本月/上月/今天/近 N 天（阿拉伯+汉字数字+近一周）/指定月（YYYY-M、YYYY年M月、bare M月）/起止 range（绝对日期、中文月日、右端 N 日、今天词）；多时间表达/无 N/端点不可解析/LLM 时间类型与本地不一致 → clarify（不猜）。
- 测试：`tests/self/test_ask.py` 31 用例（固定 today=2026-09-05 + 固定库，stub LLM）——冻结 Q01-Q12 全链路 + 空文本/非法枚举/通道错误/多时间/无 N/类目方向矛盾/叶子与一级粒度/跨方向同名/汉字 N/range/bare 月/窗口截断等。
- **真实评测（ASK-EVAL-1.md + ASK-EVAL-RAW.json）**：主样本 **10/10 = 100%（≥80% 达标）**、澄清正例 Q11/Q12 2/2；金额逐条分精确；LLM 全程未生成账务数字。
- 测试输出：`tests/self` 全量 **169 passed**（138 + 31 新增），1.3 准确率 50/50 保持。**待 Reviewer 独立复核后**再做 /ask 页面与 /api/ask 路由。

#### Stage 4.3 /ask 页面 + /api/ask（页面层完成，2026-09 · commit 7aadcd5）

- 复用已 Review 的 `ask_ledger`（服务层/口径**零改动**）；不做扩展/预算/预测；未据评测调优。
- `GET /ask`（app/templates/ask.html + nav「查账」）：输入问句 → POST /api/ask → 结果卡展示四态：
  ok（金额大字/笔数 + 指标 + 时间范围/类目，**数字全来自服务层**，仅分→元文本格式化，前端零账务计算）、
  clarify（澄清原因醒目提示）、unsupported（明确说明预算/预测暂不支持）、error（含限流提示）。
- `POST /api/ask`（app/main.py）：{text} → `ask_ledger`（不写库）；请求体非 JSON 对象/空 text → 400
  （bad_request / empty_text）；**限流复用 Stage 3 同一 `_AI_LIMITER` 全局固定窗口**（429=rate_limited）；
  key 仅 .env；模型不可用 → error+error_code（服务层 LLMError 语义）；日志不含问句正文。
- 冒烟（真实 uvicorn，开发库，真实 DeepSeek）：GET /ask 200 结构齐全无 Traceback；ok 本月支出
  194669 分（period 2026-09-01~09-08）/ 收入 2595969 / 餐饮 112565（真实识别）；clarify / unsupported
  正常；空 text 400；修复一处 Web 层健壮性：非对象 JSON（字符串/数组）原会 500 → 现 400 bad_request。
- 测试输出：`tests/self` 全量 **169 passed** 保持。**待 Reviewer 独立复核**（Stage 4.1/4.2/4.3 服务层与
  /report、/ask 页面均已完成，等待 Stage 4 整体收口意见）。

#### /report 分类 UI 修正（展示层，2026-09 · commit e34c73f）

- 按领导 UI 意见（仅展示层改动，`app/main.py` 视图组装 + `app/templates/report.html`）：
  ① 支出/收入一级类目均按**金额/占比降序**展示（视图层对 share_pct 降序、稳定排序；服务层顺序/金额/share_pct 零改动）；
  ② 占比条**真正按 share_pct 可视化**：fill 宽度 = 服务层 share_pct（与占比文本逐一相等），轨道加高（8→12px）、
     金额与占比贴行尾两行展示（占比小字紧随金额），差距直观可读；
  ③ 未动 Stage 1-3、4.1/4.2 服务层、4.3、评测与任何冻结内容；未做其它顺手优化。
- 页面冒烟（真实 uvicorn，2026-08 开发库）：支出 5 行按 54.9%→31.7%→10.6%→2.6%→0.2% 降序、收入
  82.7%→17.3% 降序，fill 宽度与占比文本逐一相等（fill==pct 全部 True），页面无 Traceback。
- **真实渲染修复（commit 999ec8b）**：上述冒烟只验证 HTML 文本，实际浏览器中占比条仍看不出差异——
  根因 `.fill` 是 inline `<span>`，`width/height` 对 inline 不生效（只剩空轨道）。修复：`.fill` 加
  `display:block`（宽度严格按 share_pct 渲染）+ `min-width:3px`（0.2% 极小占比保底可见）+ 轨道色加深。
  复核改用**真实渲染证据**：headless Edge 截图 8000 实际页面 → 像素扫描条形，支出 5 条实测
  208/118/38/8/2px（≈54.9/31.7/10.6/2.6/0.2%，按比例）、收入 315/63px（82.7/17.3%），逐条递减差异
  肉眼明显、填充红/绿与浅灰轨道对比清晰。
- 回归：`tests/self` 全量 **169 passed** 保持。**待 Reviewer 快速复核**。

#### Stage 4 正式收口（✅ 2026-09 · 经领导确认）

- **状态：Stage 4 ✅ 收口**。三项任务全部完成并经独立复核；/report 分类 UI 修正作为**非阻塞改进保留**。
- 任务书验收对照：
  - **4.1 月度报告**（分类汇总/趋势/环比、收支分列、ECharts）：服务层 `build_monthly_report`（`e97bdf0`，12 用例：分列/一级汇总/12 月趋势/分侧环比/默认最近已完成月/部分月截断/不可比/整数分）+ `/report` 页（`295df30`，ECharts CDN）→ **月报数字与手算一致**（固定库断言逐项精确）。
  - **4.2 异常提醒**（类目支出超近 3 月均值 N 倍）：`alert_monthly_categories`（`2f3a273`，12 用例：触发/严格阈值/N 参数化/历史不足/基线 0/当月 0/部分月/未来月/无数据/收入不参与）→ 触发正确且不产出误导阈值。
  - **4.3 自然语言查账**（仅查本机数据）：`ask_ledger`（`7cad921`，31 用例）+ 真实评测 **主样本 10/10 = 100%**（要求 ≥80%）、澄清正例 Q11/Q12 2/2（`ASK-EVAL-1.md` / `ASK-EVAL-RAW.json`）+ `/ask` 页与 `/api/ask`（`7aadcd5`）；LLM 只出意图枚举、N/日期端点/类目全本地确定性解析、数字仅确定性 SQL 聚合。
- 展示层改进（非阻塞，保留）：分类降序 + 占比条按 share_pct（`e34c73f`）；**真实渲染根因修复** `.fill` inline→`display:block`（`999ec8b`，headless 截图 + 像素扫描复核：支出 208/118/38/8/2px、收入 315/63px）；记录见 `09b5eeb`。
- 质量与纪律：`tests/self` 全量 **169 passed**；1.3 准确率 **50/50** 保持；冻结基线/Gold/BLIND/评测口径/Stage 1-3 全程未改；评测后未据结果调 prompt 刷分；`BLOCKED.md` 无阻塞。
- 交付文档：`STAGE4-PLAN.md` v0.2（口径冻结）、`ASK-EVAL-1.md`、`ASK-EVAL-RAW.json`。
- 后续：阶段 5（预算与建议，按任务书另行推进）；Stage 4 无遗留阻塞项。

### Stage 5：预算与建议

#### Stage 5 规划与存储裁决（仅文档，2026-09 · commit 57ab23a）

- **规划**：`STAGE5-PLAN.md` v0.2（预算设置/进度/页面/LLM 建议四项拆解；口径：自然月窗口 1 日..today、整数分、
  剩余/使用率/严格大于超支、总与分类独立；LLM 仅聚合摘要、不生成修改账务事实、复用 Stage 3 限流/key/不可用语义）。
- **领导裁决（2026-09）**：批准**方案 A —— 新增 `Budget` SQLAlchemy 模型**；该变更属公共契约扩展，已按任务书
  "变更契约先写 BLOCKED.md 经领导同意"纪律在 `BLOCKED.md` 记录并归档（当前无阻塞）。
- **P1 裁决（2026-09，v0.3）**：`Budget.category_id` 采用 **FK + `ON DELETE SET NULL`**——不扩展删除保护；
  删除后 Budget 记录保留、`category_id` 变 NULL；读取标记"类目已删除"并跳过该分类预算计算；`total` 恒 NULL；
  `category` 正常状态必须引用现有 expense 一级类目（`BLOCKED.md` 已归档）。
- **其余待确认项定稿**：月度额度长期有效｜预算必须 >0｜删除保护暂不扩展｜不支持取消预算｜LLM 仅摘要+Top5｜
  不保存建议历史。
- **状态**：规划定稿，**尚未实现任何代码**（Budget 模型亦未创建）；待 Reviewer 快速复核后按实现顺序开工：
  `Budget` 模型 + 5.1 → 5.2 → 5.4 → 5.3 `/budget` 页面 → 真实渲染冒烟 → 收口。

#### Stage 5.1 Budget 模型 + 预算设置服务层（完成，2026-09 · commit ae18af6）

- 范围：**仅 5.1**（模型 + 设置/读取服务层 + 测试）；**未实现** 5.2 进度、5.3 页面、5.4 LLM 建议。
- `app/models.py` 新增 **`Budget`**（阶段 5 契约扩展，方案 A 已获批）：`id`/`scope_type`(枚举 total|category)/`category_id`
  (可空，**FK `categories.id` + `ON DELETE SET NULL`**)/`amount_cents`(整数分，>0 校验)/`created_at`/`updated_at`；
  `UNIQUE(scope_type, category_id)` + `ix_budgets_category_id`；`validates` 校验 scope 枚举与额度 >0（拒绝 bool/float/str/0/负数）。
- `app/services/budget.py`：`set_budget()`（scope/金额/类目校验；total 恒 `category_id=NULL` 且**服务层保证全局仅 1 条**；
  category 仅允许 **expense 一级类目**，收入一级/叶子/不存在 → ValueError；同 scope **覆盖更新不新增行**）+
  `get_budgets()`（返回 `total` / `categories` / `orphans` 三段；悬空记录保留、`category_deleted=True` 且只出现在
  `orphans`，**不参与正常分类预算**）。
- `tests/self/test_budget.py`：**26 用例**覆盖任务清单——total/category 设置与读取、金额精度（0/负数/浮点/字符串/bool/None 拒绝、
  1 分合法、大额整数分）、收入一级/叶子/不存在类目拒绝、total 不允许带类目、category 必须带类目、重复设置覆盖而非新增、
  total 全局唯一、删除被引用一级类目后 **SET NULL**（记录保留 + 悬空标记）、悬空与 total 靠 scope_type 区分、
  删除保护不因预算扩展（阻止理由仍为原规则、不含"预算"）。
- 真实库校验（`init_db` 幂等建表）：`budgets` 表 DDL 含 `ON DELETE SET NULL` 与 `UNIQUE (scope_type, category_id)`，
  索引 `ix_budgets_category_id` 就位（临时校验脚本已删）。
- 测试输出：`tests/self` 全量 **195 passed**（169 + 26 新增），1.3 准确率 50/50 保持。**待 Reviewer 独立复核后**再做 5.2。

#### Stage 5.2 预算进度服务层（完成，2026-09 · commit 2cffc51）

- 范围：**仅 5.2 服务层 + pytest**；未做 5.3 页面、5.4 LLM；未改 Stage 1-4/任务书/冻结内容。
- `app/services/budget.py` 追加 **`budget_progress(session, today=None)`**（复用 5.1 `get_budgets`，5.1 口径零改动）：
  返回 `{month, as_of, total, categories[], orphans[]}`；item = `{scope_type, category_id, category_name,
  budget_cents, spent_cents, remaining_cents, usage_pct, over, level}`。
- 口径落地（v0.3）：窗口 = **当月 1 日 .. today**（未来日期不入账）；**只统计支出**（收入不参与）；
  已支出 `total` = 全部支出、分类 = 该一级**含其全部二级叶子**；金额整数分确定性累加；
  剩余 = 预算 − 已支出（可负）；使用率 = 已支出÷预算×100%（round 1 位，预算 ≤0 → None，仅展示衍生值）；
  **超支 = 已支出严格大于预算**；`level` 仅展示（over 超支 / near 使用率 ≥80% 未超支 / normal 其余）；
  未设置预算 → 不计算不预警；orphan 记录保留但**不参与正常分类预算计算**（只标记 `category_deleted`）。
- 新增 `tests/self/test_budget_progress.py`：**15 用例**覆盖任务清单——总预算、分类（含二级叶子汇总）、
  总与分类并存/仅分类、无预算、当月无支出、刚好用完（不超支、剩余 0、使用率 100%）、超支（剩余负、使用率 >100%）、
  超 1 分即超支、部分月窗口（today 后与上月均不入账、today 前移后口径同步）、类目汇总（total 含未设预算类目）、
  收入不参与、orphan 不参与计算、5.1 预算 >0 规则保持。
- 测试输出：`tests/self` 全量 **210 passed**（195 + 15 新增），1.3 准确率 50/50 保持。
  **待 Reviewer 独立复核后**再做 5.4 LLM 建议与 5.3 `/budget` 页面。

#### Stage 5.4 预算调整建议（服务层完成，2026-09 · commit 027f5d9）

- 范围：**仅 5.4 服务层 + pytest**；未做 5.3 页面；不评估建议文本质量；未改 Stage 1-4/任务书/冻结内容。
- `app/services/llm.py` 新增 **`chat_for_budget_advice(summary_text)`**：prompt 硬约束（只用摘要中已给数字、
  不得声称修改预算/账务、调整须用户自行操作、只输出 JSON `{"advice": "..."}`）。
- `app/services/budget.py` 新增：
  - `build_advice_summary(progress, top_n=5)`——**服务端确定性构造**聚合摘要：`month/as_of/days_left` +
    `total`（预算/已支出/剩余/使用率/是否超支）+ `top_categories`（**超支优先、使用率降序，最多 5 项**）；
    **不含**备注、商户、单笔明细、支付方式、原始账单文本；未设预算分类与 orphan 不出现。
  - `format_advice_summary_text()`——摘要 → 中文文本（金额服务端换元文本）。
  - `budget_advice(session, today, llm_call)`——由调用方在**用户显式点击**时触发；返回
    `{status: ok|empty|error, advice, summary, summary_text, error_code, error}`；**服务端不解析建议中的数字**；
    **全程无写库路径**（不改预算/交易）；未设任何预算 → `empty` 且**不调用 LLM**；
    LLM 不可用/超时/返回异常 → `error` + `error_code`（unconfigured/unavailable/timeout/bad_response），**不降级编建议**。
- 新增 `tests/self/test_budget_advice.py`：**17 用例**——ok 原样返回文本、**无写库副作用**（Budget/Transaction
  行与内容不变、session 无 pending）、摘要**不含敏感明细**（备注/订单号/商户/支付方式/单笔金额均断言不出现）、
  摘要含 total 与使用率、total 未设置文案、**Top5 截断 + 超支优先**、无预算不调用 LLM、不可用/未配置/超时/
  返回形态异常（6 种）→ 对应 error_code、Stage 3 限流器语义复用。
- 真实 DeepSeek 冒烟（内存库，临时脚本已删）：`status=ok`、advice 156 字、摘要无敏感明细、
  **写库计数 before/after 一致（未写库）**；服务端未解析建议中的数字。
- 测试输出：`tests/self` 全量 **227 passed**（210 + 17 新增），1.3 准确率 50/50 保持。
  **待 Reviewer 独立复核后**再做 5.3 `/budget` 页面（含限流接入与真实渲染复核）。

#### Stage 5.3 /budget 页面 + /api/budget/advice（页面层完成，2026-09 · commit 04f3e89）

- 复用 5.1/5.2/5.4 服务层，**口径零改动**；未改 Stage 1-4/任务书/冻结内容；未处理既有 P3。
- `GET /budget`（`app/templates/budget.html` + nav「预算」）：总/分类预算设置表单、总预算与分类预算进度
  （已支出/剩余/使用率/超支标识 + 进度条）、**orphan「类目已删除」标记**、建议按钮；窗口随服务层（1 日..today）。
- `POST /budget/set`：金额经既有 `parse_amount_to_cents` → `set_budget`；**同 scope 覆盖更新**；非法金额回显错误。
- `POST /api/budget/advice`：**显式点击**才触发；**限流复用 Stage 3 同一 `_AI_LIMITER`（未新建 limiter）**，
  超窗 429=rate_limited；LLM 不可用/返回异常 → `error` + `error_code`（不降级编建议）。
- 展示纪律：页面仅格式化服务层数字（分→元文本、进度条宽度 = 服务层 `usage_pct`），**前端零预算计算**；
  `.bar-fill` 显式 `display:block`（沿用 Stage 4 inline 失效教训）。
- **真实渲染冒烟**（临时库 + 真实 uvicorn:8011 + headless Edge 截图 + PowerShell 像素扫描；临时文件已删）：
  初始页 200 + 未设置提示；设置总预算 500 → `¥1000 / ¥500`、已超支、200%；分类预算（餐饮 300 / 交通 1000）→
  餐饮超支、交通 60%；**覆盖更新**总预算 2000 → 旧值消失且总预算行仅 1 行；非法金额 0 → 页面提示"大于 0"；
  **像素扫描**：轨道实测 321px，填充 50%→159px、60%→192px、100%→322px（比例精确，真实渲染而非空轨道）；
  建议接口第一次 `status=ok`（真实 DeepSeek，199 字）、第二次 `429 rate_limited`；无效 key → `error_code=unavailable`
  （HTTP 401），**不降级编建议**。
- 测试输出：`tests/self` 全量 **227 passed** 保持。**待 Reviewer 独立复核**；Stage 5 服务层与页面至此全部完成。

## 二、Android 版本开发

### Stage 6 产品规划（规划完成，未实现，2026-09 · commit e32cf97）

- 交付四份文档（**不含任何实现代码**）：
  - `STAGE6-PLAN.md`：App 产品规划——核心价值（随手记/触达/离线/隐私，目标是"愿意每天记"）、AI-first 手机形态
    （默认入口即 AI 输入、确认 ≤2 步、离线降级手动、AI 不判账）、三入口优先级（P0 AI / P1 手动兜底 / P2 导入）、
    本地优先与多设备分阶段（MVE 纯本地；同步另立任务书）、**真实用户验证进入 Stage 6 且不再延期**（门禁 A/B 量化门槛）、
    继承 Stage 1-5 的九条确定性边界、MVE 范围与禁止扩展项、核心用户目标与验收标准。
  - `STAGE6-TASKBOOK.md`：**阶段 6 新任务书**（v1.0）——前置拍板项（D1/D2/D5 未决不得实现）、App 特有界限
    （账本不出设备、AI 不是账务裁判、不擅自改口径、不新增依赖）、任务分解 6.0-6.9、8 条验收标准
    （含跨端口径一致性、AI 边界审计、用户门禁量化）、完成条件与止损。
  - `STAGE6-REUSE-BOUNDARY.md`：Web→App 复用/迁移边界——**直接继承**（全部口径、契约、冻结材料）、
    **复用契约需重实现**（运行时/存储驱动/接口形态/测试翻译）、**必须重新设计**（语音/通知/隐私/离线/备份/升级/首页交互）、
    **明确不迁移**（Web UI 与前端构建物）；跨端一致性验证要求与迁移风险清单。
  - `STAGE6-DECISIONS.md`：**待领导拍板 10 项**（D1 平台形态、D2 业务逻辑复用方式、D5 LLM 通道为开工前置），
    每项含选项/影响/建议默认/不决后果 + 裁决记录表。
- 状态：**规划与任务书完成，未写任何 App 代码**；开工前需领导拍板 D1/D2/D5（写入裁决记录并按需归档 `BLOCKED.md`）。

### Stage 6 领导裁决落地（2026-09 · commit c9222b9）

- **D1-D10 已全部裁决**，写入 `STAGE6-DECISIONS.md`「裁决记录」：
  D1 Android 单平台先行 ｜ D2 **Android 原生重写 + Web 作冻结基准（跨端一致性用例）** ｜ D3 SQLite ｜
  D4 纯本地（无账号/同步）+ 导出备份 ｜ D5 **App → 现有服务器（仅 AI Gateway）→ DeepSeek** ｜
  D6 **暂不做语音** ｜ D7 小范围 Android 内测 ｜ D8 候选人已有不需重新招募 ｜ D9 独立 Reviewer 复核 ｜
  D10 仅 MVE 必需依赖、逐项登记、禁统计/广告/社交 SDK。
- 同步修订：`STAGE6-TASKBOOK.md` **v1.1**（前置条件改为"已裁决"、6.1/6.2 改为原生重写与文字输入、
  界限加入服务器边界与范围排除、验收/规矩补独立 Reviewer）、`STAGE6-PLAN.md` **v0.2**（语音改文字输入、
  LLM 通道写明经网关、门禁候选人已有、禁止项补语音）、`STAGE6-REUSE-BOUNDARY.md` **v0.2**（运行时/存储/接口按裁决定稿，
  新增 AI 网关调用边界，语音移出范围）。
- **开工前待澄清（非新增架构决策）**：Q1 AI 网关调用鉴权/防滥用方式（D5 只定通道未定鉴权，阻塞网关接入，
  不阻塞本地功能）、Q2 MVE 工期确认、Q3 内测分发渠道。执行者不得自行选择（尤其 Q1 不得引入账号体系）。
- 未改 Stage 1-5 任何代码/口径/冻结材料；未写 App 代码。

### Stage 6 开工前独立审查收口（Reviewer 结论：有条件通过 · 2026-09 · commit 516c3db）

- `STAGE6-TASKBOOK.md` → **v1.2**：① §1.1 明确 **D2 正式覆盖主任务书"尽量避免重写"历史建议**（口径复用 ≠ 代码复用，
  Web 仅作冻结验证基准，不得嵌入/设备内 HTTP/解释器）；② §4 跨端一致性补充 **去重、导入解析、导入预览** 逐项一致；
  ③ 新增 **§4.1 用户门禁指标口径表**（分子/分母/排除项/数据来源/判定人，冻结不得自行解释）；④ §1.2 **Q1 不阻塞
  6.0/6.1/6.3**、6.2 网关接入待 Q1 拍板、不得引入账号/云账本/同步。
- `STAGE6-PLAN.md` → **v0.3**：MVE **基础导出/恢复** 与 6.x **系统分享等增强导出** 明确分离（禁止项同步补充）。
- `STAGE6-DECISIONS.md`：Q1 影响范围限定为**仅阻塞 6.2 网关接入**（不阻塞 6.0/6.1/6.3）。
- `TASKBOOK.md`：Stage 6 历史决策段增加「**已由 STAGE6-TASKBOOK v1.1 覆盖**」注记（**未改 Stage 1-5 内容与冻结契约**）。
- 未写代码；未改冻结材料（规则库/Gold/BLIND/Baseline/评测样本）。

### Stage 6.0 前置与工程骨架（完成，2026-09 · commit c135cc0）

- 范围：**仅 6.0**（前置与工程骨架）；未实现 6.1 起的账务核心、未接 AI 网关（Q1 未决）、未做语音/导入/UI。
- **裁决落地**：D1 Android 单平台、D2 Android 原生重写（Web 仅冻结基准）、D3 SQLite、D4 纯本地、D5 AI 经现有服务器网关、
  D6 不做语音、D10 依赖白名单——均按 `STAGE6-TASKBOOK.md` v1.2 执行，未自行扩展。
- **最小工具链（领导批准选项 1，2026-09-09）**：JDK **17.0.16**（`C:\Program Files\Java\jdk-17`）、Gradle **8.7**（wrapper 固定，
  装在 `.toolchain/gradle-8.7`）、Android SDK Command-line Tools **12.0**（包 11076708）、Platform **android-34**（rev3 / ext7）、
  Build-Tools **34.0.0**、Platform-Tools **37.0.1**；AGP **8.5.2**、Kotlin **1.9.24**；运行时最小 AndroidX：
  core-ktx 1.13.1 / appcompat 1.7.0 / activity-ktx 1.9.0；测试：JUnit 4.13.2 + Robolectric 4.12.2（仅测试）。
  全部逐项登记在 `STAGE6-DEPENDENCIES.md`（D10）；工具链与 Gradle 缓存装在项目内 `.toolchain/`、`.gradle-home/`（gitignored），
  未安装模拟器/系统镜像/Room/Material/Compose/统计广告社交 SDK（记录为“未引入”）。
- **工程骨架**：`android/`（Gradle root + `:app`）——`MainActivity` 启动后打开本地 SQLite 基础库并显示启动自检；
  `LedgerDatabaseHelper`（每连接 `PRAGMA foreign_keys=ON`、schema v1、`app_meta`、未实现迁移必须抛错、降级抛错）；
  `DatabaseHealth` 只读自检；`AndroidManifest` `allowBackup=false`（账本不出设备）。账本四表留 6.1 按冻结契约创建。
- **依赖白名单**：`STAGE6-DEPENDENCIES.md`（工具链/插件/运行时/仅测试/明确未引入/镜像说明/变更规则）。
- **与 Web 基准的验证边界**：`STAGE6-CROSSEND-VALIDATION-BOUNDARY.md`——11 项跨端一致性检查清单（金额/日期/分类/去重/导入解析/
  导入预览/月报/异常提醒/预算/查账/AI 三态）+ 冻结材料 **SHA-256 基线**（classify.py、accuracy_data、nl_eval_data、ask_eval_data、
  Gold/Blind/Baseline 报告等），供 6.9 零改动比对；6.0 只固化边界，一致性用例 6.1 起执行。
- **验证（实际输出）**：
  - `gradlew :app:assembleDebug` **BUILD SUCCESSFUL**（35 tasks）；APK `android/app/build/outputs/apk/debug/app-debug.apk` **3.06MB**；
    `aapt2 dump badging`：`package=com.bookkeeper.app`、`sdkVersion=26`、`targetSdkVersion=34`、`compileSdk=34`、
    `launchable-activity=com.bookkeeper.app.MainActivity`。
  - `gradlew :app:testDebugUnitTest` **5/5 通过、0 失败**：`MainActivityLaunchTest` 真实启动 Activity 并断言自检渲染
    （schema v1 / 外键 ON）；`LedgerDatabaseHelperTest` 4 项（外键 ON、schema v1 落库、库文件名、未实现迁移必须失败）。复跑 20s（缓存后）。
  - **Web 基线未回归**：`tests/self` **227 passed**（1.3 准确率 50/50 输出保持）；Stage 1-5 代码/口径/冻结材料零改动。
- **环境问题（非项目缺陷，已记录）**：Windows 下首次构建 `:app:checkDebugAarMetadata` 报
  `Could not move temporary workspace ... AccessDeniedException`（Gradle transform 缓存目录被句柄/安全软件占用，手动改名同一目录可成功）；
  处理方式与复现说明已写入 `android/README.md`“已知环境问题”。不影响源码、口径与验收。
- **未决/后续**：Q1（AI 网关鉴权）仍待领导裁决，**仅阻塞 6.2 网关接入**；本机无模拟器/真机，6.0 用 Robolectric 验证启动，
  6.3 起的真机证据与 6.8 门禁 A/B 需真机（若无设备按 BLOCKED 上报，不降级）。`UI-notes.md` 已建（暂无意见）。
- 下一步：**6.1 确定性账务核心 + 跨端一致性**（金额/日期/类目/分类规则冻结/去重，逐项与 Web 基准相等）。

### Stage 6.1 确定性账务核心 + 跨端一致性（完成，2026-09 · commit 990d56b）

- 范围：**仅 6.1**；未实现 6.2 及以后；未接 AI 网关（Q1 未决）；**未新增任何依赖**。
- **Android 原生重写（D2；Web 仅冻结基准）**：
  - 数据模型/枚举：`CategoryKind/TxType/PayMethod/ClassificationSource` + Category/Transaction/UserRule 字段语义
    （金额 Long 整数分；交易只引用叶子；kind 由一级继承；枚举非法即拒绝）。
  - 金额：`AmountParser`（表单：全角/千分位/最多两位小数；0/负数/超位拒绝，不静默舍入）+
    `NaturalLanguageAmountParser`（仅唯一金额才返回；歧义/超两位/角分口语 → null）。
  - 日期：`DateParser`（今天/昨天/明天/前天/后天、显式日期、中文月日；周几/多日期 → 歧义；无日期词 → 默认今天由调用方处理）。
  - 类目树：`CategorySeed` 16 一级 + 75 二级（91 节点；is_system 仅“其他/其他”“其他收入/其他”及对应一级）+
    `CategoryCatalog`（叶子解析/路径/一级含二级）。
  - 分类：`Normalizer`（NFKC/小写/标点/空白）+ **116 条冻结规则**（`assets/builtin_rules.json` 只读加载）+
    user_rule > builtin、更长关键词优先、等长歧义 → 未分类、收入不处理、`detectMerchant`。
  - 去重：`DuplicateDetector`（金额+日期一致且备注归一化相同/互为子串；空备注不判；批内/库内一致；不按收支方向过滤）。
  - 字段校验：`LedgerValidators`（枚举/金额/叶子/kind）。
  - 存储：`LedgerSchema` v2（categories/transactions/user_rules + 契约索引 + seed 幂等）、
    `LedgerDatabaseHelper` v1→v2 显式迁移、`LedgerDao`（读写/用户规则 upsert/删除保护）。
- **跨端一致性证据（Web 为唯一基准；金标机器生成、重跑字节一致）**：
  - 生成器 `tests/self/stage6_crossend_export.py` 只读调用 Web 冻结实现，产出
    `android/app/src/test/resources/crossend/golden.json`（SHA-256 `EEBB8E32…C0418F`）与
    `android/app/src/main/assets/builtin_rules.json`（SHA-256 `893027BC…FCFAA27`，116 条）。
  - Android JVM + Robolectric **26 tests / 0 failures**；逐项覆盖：金额表单 27 + 自然语言 29、日期 37、
    类目树 16 一级 + 75 二级、分类 92、**全部 116 条规则的 344 个关键词/上下文用例**、user_rule 7、
    detect_merchant 10、normalize 5、去重 10（另 3 例真实 SQLite 读回复验）、字段语义 31、删除保护 7。
  - 金标完整性：Android 测试断言金标 `_meta` 中 7 个冻结 Web 源文件 SHA-256 与冻结基线一致，
    防止“用被改过的 Web 代码生成金标”。
  - 回归：Web `tests/self` **227 passed**；`assembleDebug` 成功（app-debug.apk 3.12MB）；
    冻结材料（classify/accuracy_data/nl_eval_data/ask_eval_data/Gold/Blind）哈希零改动。
- **文档口径更正（不改代码）**：PROGRESS 早期写“内置规则库 100 条”，实际冻结代码为 **116 条**
  （`5a0307d` 冻结时即 116）；“91 类目”= 16 一级 + 75 二级。均以代码冻结基线为准。
- **未决/后续**：Q1（网关鉴权）仅阻塞 6.2 网关接入；本机无模拟器/真机，6.1 用 Robolectric 验证，
  6.3 起真机证据与 6.8 门禁 A/B 需真机。下一步：6.2（本地确定性部分可做，网关接入待 Q1 拍板）。

#### Stage 6.1 测试证据归档（完成，2026-09 · commit 33f73e1）

- 按 Reviewer 要求，在 **JDK 17.0.16** 环境用 Git Bash **实际运行**
  `./gradlew :app:testDebugUnitTest --rerun-tasks --no-daemon --max-workers=1`：
  `BUILD SUCCESSFUL in 1m 2s`，`27 actionable tasks: 27 executed`（强制重跑，非缓存/UP-TO-DATE）。
- 结果：**26 tests / 0 failures / 0 errors**（11 个测试套件逐项 0 失败）。
- 证据归档：`STAGE6-6.1-TEST-EVIDENCE.md` + `evidence/stage6-6.1/gradle-test-output.txt`
  （SHA-256 `381C0D85…CA0568`）+ `evidence/stage6-6.1/test-results/*.xml`（11 个 XML，逐套件 SHA-256 见证据文档）。
- 纪律：**未修改** 6.1 业务实现、**未修改** Stage 1-5 冻结材料、**未处理** Reviewer P3 边界问题。

### Q1 裁决（AI 网关鉴权，2026-09-10 · 方案 A）

- 领导正式裁决 Q1：**采用方案 A —— App 内置固定 Gateway Token**。
- 边界：Token 仅用于 App → Gateway 基础鉴权；**DeepSeek API Key 只保存在服务器**；服务器**保留限流**；
  Stage 6 **不引入账号、云账本、同步、设备级身份体系**；接受第一批可信用户阶段的有限滥用/费用风险；
  后续正式产品阶段再重新设计鉴权与账号体系。
- 影响：**解除 Q1 对 6.2 网关接入的阻塞**；边界不变（不得因该裁决引入账号/云账本/同步）。
- 记录位置：`STAGE6-DECISIONS.md` 升 **v1.1** 并新增「Q1 裁决」小节 + 同步更新「开工前待澄清」Q1 行；
  **未修改其他产品范围**。

### Stage 6.2 AI 记账入口（完成，2026-09 · commit 5ce9007）

- 范围：**仅 6.2**；未做 6.3 及以后、未做语音/账号/同步/其他输入方式；**未新增依赖**。
- **服务器侧 AI Gateway（新增，D5 + Q1 方案 A）**：`app/services/gateway.py` + `POST /api/gateway/suggest`；
  固定 Gateway Token（App 内置、服务器比对）、复用 Stage 3 限流、**不读不写数据库/不接收账本数据**、
  只透传 `direction/merchant/scene/suggestions`（金额/日期字段一律丢弃）。自测 `tests/self/test_gateway.py` 20 例。
- **Android 侧 AI 入口**：`ui/AiEntryActivity`（首页 launcher，文字输入 + 三态卡片 + 确认 ≤2 步 + 手动选类目兜底 +
  草稿恢复）；`core/ai/AiEntryController`（本地金额/日期解析 → 本地方向启发 → **规则优先命中不调网关** →
  Gateway 只给理解结果 → 候选按本地冻结树校验丢弃非法 → 用户确认 → 经确定性核心入账）；
  `core/ai/HttpGatewayClient`（HttpURLConnection，固定 Token 头，超时/401/429/异常映射）；
  `core/transaction/TransactionService`（金额>0、叶子/kind 校验、未选类目落方向兜底）；
  `data/prefs/SharedPreferencesDraftStore`（离线/失败不丢草稿）。
- **真实端到端（本机网关 + 真实 DeepSeek）**：缺失/错误 Token → **401**；有效 Token → **200**
  （`direction/merchant/scene/suggestions`，**响应无 amount/date**）；live 用例 **2 tests / 0 failures / 0 errors / 0 skipped**。
- **测试**：Android 默认全量 **50 tests / 0 failures / 0 errors / 2 skipped**（live 默认门控）；
  Android live **2/0/0/0**；服务器 `tests/self` **247 passed**（227 基线 + 20 新增）；`assembleDebug` 成功（app-debug.apk 3.38MB）。
- **证据**：`STAGE6-6.2-EVIDENCE.md` + `evidence/stage6-6.2/`（默认全量 XML、live XML、网关实测转录 + 逐项 SHA-256）。
- **纪律**：未改 Stage 1-5 冻结口径与冻结材料（amount/classify/category/importing/llm/models/accuracy_data 哈希与 6.1 一致）；
  未引入账号/云账本/同步/设备身份；未做语音。
- **已知限制（非阻塞）**：真机尚未执行（无设备/模拟器，6.3/6.8 补真机证据）；App 内置 Token 为首批可信用户 dev token
  （Q1 已接受有限滥用风险，正式阶段重设计）；`DEFAULT_BASE_URL` 默认本机开发地址，真机内测需指向已部署服务器。
- 下一步：6.3（手动记账兜底 + 导入）。

### Stage 6.3 手动记账兜底 + 导入（完成，2026-09 · commit bc39ac4）

- 范围：**仅 6.3**；未做 6.4 及以后；**未新增依赖**；未改 Stage 1-5 口径与冻结材料；未改任何 Web 端源码。
- **手动记账**：`TransactionService` 全口径（create manual / auto 命中规则、未命中必须兜底否则报错；
  update 默认不重新分类、明确 auto 才重跑且未命中保留原值、用户改类目 → source=manual 并按 1.4 防误学写 UserRule；
  delete；list 日期闭区间/类目/类型筛选、每页 20、`tx_date DESC, id DESC`）+ `LedgerDao` 事务/查询/增删改；
  UI：`LedgerListActivity`（列表/筛选/分页/删除/入口）、`ManualEntryActivity`（新增/编辑表单）。
- **导入**：Android 零依赖解析——支付宝 CSV（utf-8-sig/gbk 自适应、表头定位、噪音过滤、账户存取剔除）、
  微信 XLSX（最小零依赖读取器：共享/内联字符串 + 单元格列定位 + **Excel 日期序列→日期**、状态组合过滤）、
  金额/CSV 解析、去重（复用 6.1 `DuplicateDetector`）、预览统计、单事务入库 + 整批回滚；
  UI：`ImportActivity`（系统文件选择器 → 解析 → 预览 → 确认导入/取消；确认前零写入）。
- **导入跨端一致性（Web 为基准，机器生成金标）**：解析（微信 5 / 支付宝 5 / GBK 5）逐字段相等；
  预览（总 15 / 支出 12 / 收入 3 / 支出合计 31918 分 / 收入合计 25000 分 / 重复 6 / 待分类 5）逐行相等；
  入库（导入 9 / 跳过 6，类目路径/source/金额/日期逐条）相等；金额超两位、损坏 xlsx、缺表头 均与 Web 一致报错；失败整批回滚 0 写入。
- **手动记账跨端一致性**：新增 9 例 / 编辑 4 例（含 UserRule 学习）/ 列表筛选 5 例 逐项相等。
- **真实账单本地复验（只比对计数与哈希，不提交任何真实数据）**：微信 **1735 条**、支付宝 **315 条**，
  Android 解析规范化哈希与 Web 完全一致（wx `f25664a8…c7d5`、ali `2ce14b6d…baa16`）。
- **测试**：Android 默认全量 **69 tests / 0 failures / 0 errors / 3 skipped**（2 gateway live + 1 真实账单 gated）；
  真实账单 gated 运行 **7/0/0/0**；Web `tests/self` **247 passed**；`assembleDebug` 成功（app-debug.apk 3.40MB）。
- **证据**：`STAGE6-6.3-EVIDENCE.md` + `evidence/stage6-6.3/`（默认全量 XML、真实账单 gated XML、合成 fixture 与金标哈希）。
- **冻结材料零改动**：`importing.py` / `classify.py` / `category.py` / `transaction.py` / `models.py` / `amount.py` / `llm.py` / `accuracy_data.py` 哈希与 6.1 一致。
- **已知限制（非阻塞）**：真机尚未执行（无设备/模拟器，6.8 补真机证据）；导入文件选择器对 xlsx/csv 的 MIME 在个别提供方可能不同（真机内测确认）。
- 下一步：6.4（月报 + 异常提醒）。

### Stage 6.4 月报 + 异常提醒（完成，2026-09 · commit 83cb282）

- 范围：**仅 6.4**；未做 6.5 及以后；**未新增依赖**；未改 Stage 1-5 口径与冻结材料；未改任何 Web 端源码。
- `core/report/ReportService`（口径严格对齐 Web `app/services/report.py`）：
  月报（指定月/默认最近已完成月/部分月 `is_partial`+`as_of` 且统计上界截到 today；收支分列；一级类目汇总含二级与 `share_pct`；
  近 12 月趋势空月记 0；环比仅已完成月且上月合计 >0 才可比）+
  异常提醒（仅支出、已完成月才评估、基线=前 3 个完整自然月月均值、`month×3 > n×base_total` 严格大于、
  历史不足/基线 0/当月 0 不触发）；`ui/ReportActivity` 展示服务层数字（UI 零计算），AI 首页新增「月报」入口。
- **与 Web 基准逐项一致**（合成 25 笔数据集 + Web 机器金标；today 固定 2026-09-15；金标 SHA-256 `9E2723B7…27B2FE`）：
  默认 2026-08（支出 4501 / 收入 100000、4 个一级汇总、环比 +73.12%/0.0%、12 月趋势）、指定月 2026-07、
  部分月 2026-09（`as_of` 且排除未来日期）、未来月 2026-12、非法月 2026-13；
  提醒默认月（交通出行 3.0 倍、学习工作 2.0 倍、购物消费基线 0 note、**餐饮恰好 2 倍不触发**）、2026-07（仅 notes）、
  部分月/未来月/历史不足/空账本/非法 N——全部相等。
- **测试**：Android 默认全量 **74 tests / 0 failures / 0 errors / 3 skipped**（新增 `ReportCrossEndTest` 4、`ReportUiTest` 1）；
  Web `tests/self` **247 passed**；`assembleDebug` 成功（app-debug.apk 3.41MB）。
- **证据**：`STAGE6-6.4-EVIDENCE.md` + `evidence/stage6-6.4/`。
- **冻结材料零改动**：`report.py` / `category.py` / `models.py` / `classify.py` / `accuracy_data.py` / Gold / Blind 哈希不变。
- **已知限制**：真机未执行（无设备/模拟器，6.8 补真机证据）。
- 下一步：6.5（预算 + 建议）。

### Stage 6.5 预算 + 建议（完成，2026-09）

- 范围：**仅 6.5**；未做 6.6 及以后；**未新增依赖**；未改 Stage 1-5 冻结材料、冻结口径与 Web 实现
  （`app/services/budget.py` 哈希不变）；仅为建议通道在 **Stage 6 网关**新增端点
  （`app/services/gateway.py` + `app/main.py`，非 Stage 1-5 冻结材料）。
- **Android**：schema **v3** 新增 `budgets` 表（`category_id` ON DELETE SET NULL、
  `UNIQUE(scope_type, category_id)`）；`core/budget/BudgetService` 口径对齐 Web `app/services/budget.py`：
  金额整数分且必须 > 0（超两位小数拒绝）、total 恒 NULL 且服务层唯一、分类预算只能是 expense 一级类目、
  悬空预算只标记不计算、当月窗口 1 日..today 只统计支出、剩余可负、使用率 round 1 位、
  **超支 = 已支出严格大于预算**、level over/near/normal；`GatewayAdviceClient` 走既有 Gateway
  （固定 Token / 限流 / 错误码）；`ui/BudgetActivity` 展示服务层数字（**UI 零计算**，金额输入复用
  `AmountParser`），AI 首页新增「预算」入口。
- **服务器**：`gateway_budget_advice` + `POST /api/gateway/budget-advice`——只收发聚合摘要文本、
  不落库不读账本、DeepSeek key 只在服务器、复用 Stage 3 限流。
- **与 Web 基准逐项一致**（合成数据集 + Web 机器金标；today 固定 2026-09-05；金标 SHA-256 `2C6DF129…FD81741`，
  连续重跑 3 次字节一致）：设置校验 11 例（含 total 带类目/叶子/收入/不存在/0/负数拒绝、覆盖更新 row_count=1）、
  悬空读取 1 例、进度 13 例（含 **恰好用满不超支**、**+1 分即超支**、收入不计、窗口随 today 移动、
  悬空不参与、总预算含未设预算分类）、建议 10 例（含未设预算 **LLM 调用 0**、含备注明细时**实际发送摘要不含明细**、
  错误码透传、空白/非字符串 → bad_response）。
- **测试**：Android 默认全量 **95 tests / 0 failures / 0 errors / 3 skipped**
  （新增 `BudgetCrossEndTest` 7、`BudgetSchemaTest` 5、`BudgetUiTest` 9）；
  Web `tests/self` **260 passed**（6.4 为 247，新增 13 条网关用例，无回归）；
  `assembleDebug` 成功（app-debug.apk 3.42MB）。
- **证据**：`STAGE6-6.5-EVIDENCE.md` + `evidence/stage6-6.5/`。
- **冻结材料零改动**：15 个登记文件哈希 + 22 批 blind 拼接哈希与 6.0 基线逐项一致。
- **口径说明（非阻塞，待 Reviewer/领导确认）**：① 同 scope 预算列表顺序与建议 Top5 的**并列次序**
  不在冻结口径内（Web 侧 `ORDER BY` 在 created_at 并列时返回顺序实测不稳定）——不改 Web，
  金标做确定性归一（列表按类目名升序；建议夹具改为使用率互不相同并由生成器 guard 拒绝并列），
  Android 侧对并列补确定性次序；冻结口径定义的规则本身逐项一致。② 修复一处真实缺陷：
  摘要文本中 0.3% 曾被 `BigDecimal(double)` 展开为 0.29999…%，改用最短十进制表示后与 Web 逐字一致。
- **已知限制**：真机未执行（无设备/模拟器，6.8 补）；建议通道默认指向本机开发地址，内测前需切到已部署服务器。
- 下一步：6.6（查账）。

### Stage 6.6 自然语言查账（完成，2026-09）

- 范围：**仅 6.6**；未做 6.7 及以后；**未新增依赖**；未改 Stage 1-5 冻结材料与冻结口径
  （`app/services/ask.py`、`tests/self/ask_eval_data.py` 哈希与基线一致）；仅为查账意图通道在
  **Stage 6 网关**新增端点（`app/services/gateway.py` + `app/main.py`）。
- **Android**：`core/ask/AskService` 四态契约（ok/clarify/unsupported/error）——LLM 只给
  `{intent, time_type}` 枚举；N（阿拉伯/汉字/近一周）、日期端点、起止范围、指定月全部**本地确定性解析**；
  与 LLM 时间类型交叉校验、不一致或多表达 → 澄清；类目必须落回冻结类目树（叶子/一级/长名覆盖/
  方向冲突/多候选 → 澄清）；金额（整数分）与笔数只由本地查询聚合产出、不写库；
  `GatewayIntentClient` 走既有 Gateway（固定 Token/限流/错误码归一）；
  `ui/AskActivity` 四态展示（**UI 零计算**），AI 首页新增「查账」入口。
- **服务器**：`gateway_ask_intent` + `POST /api/gateway/ask-intent`——只收发 `intent/time_type`，
  模型输出的金额/日期/N/类目一律丢弃，枚举越界归一为 null（交给 App 澄清）；不落库不读账本。
- **与 Web 基准逐项一致**（冻结评测库 + Web 机器金标；today 固定 2026-09-05；金标 SHA-256
  `F0ACF2E7…D3D9EF12`，连续重跑 3 次字节一致）：45 用例——冻结 10 条主样本 Q01–Q10、
  Q11/Q12 澄清正例（含 4 种枚举）、时间边界 B01–B14（空文本不调 LLM、多表达、汉字 N、近一周、
  今天、绝对范围、起止颠倒、右端 N日/现在、独立 3月、当前月截到 today、两个指定月）、
  类目边界 B15–B20（叶子粒度、方向冲突、跨方向同名、多候选、count/balance+类目）、
  意图/错误边界 B21–B30（非法枚举、字段缺失、不可解析、四类通道错误）；全部逐项相等。
  金标在冻结判卷口径下**主样本 10/10、澄清正例 5/5**。
- **真实模型链路**（App → 本机服务器 → 真实 DeepSeek，`AskLiveEvalTest`，默认跳过）：
  **main=10/10、clarify=2/2**；有效 Token 200、错误 Token 401；原始记录
  `evidence/stage6-6.6/test-results-live/`。
- **测试**：Android 默认全量 **110 tests / 0 failures / 0 errors / 4 skipped**
  （新增 `AskCrossEndTest` 7、`AskUiTest` 7、`AskLiveEvalTest` 1 默认跳过）；
  Web `tests/self` **275 passed**（6.5 为 260，新增 15 条网关用例，无回归）；
  `assembleDebug` 成功（app-debug.apk 3.43MB）。
- **证据**：`STAGE6-6.6-EVIDENCE.md` + `evidence/stage6-6.6/`。
- **冻结材料零改动**：15 个登记文件哈希 + 22 批 blind 拼接哈希与 6.0 基线逐项一致。
- **已知限制**：真机未执行（6.8 补）；查账页默认指向本机开发地址，内测前需切到已部署服务器；
  非法月份（如「13月」）Web 会抛异常（冻结口径未定义），App 选择澄清而非崩溃。
- 下一步：6.7（数据安全/导出/恢复/生物识别锁）。

### Stage 6.7 数据安全与隐私（完成，2026-09）

- 范围：**仅 6.7**；未做 6.8；**未新增依赖**（生物识别用系统指纹能力：`androidx.core` 的
  `FingerprintManagerCompat`，已在白名单）；未改 Stage 1-5 冻结材料与 Web 端代码。
- **本地数据**：SQLite 仍是唯一账本存储；`allowBackup=false` + `fullBackupContent=false` 保持；
  权限清单只有 `INTERNET`/`USE_FINGERPRINT`/`USE_BIOMETRIC`（+ AGP 动态接收器权限）。
- **导出/恢复**（`core/backup/BackupService` + `ui/SecurityActivity`）：
  JSON（`bookkeeper-backup` v1，不含本地 id，类目用「一级·二级」路径）→ 用户点击后经系统文件选择器导出；
  恢复先整体校验（非法即报错、零写入）→ 用户确认 → **单事务合并**（中途失败整批回滚，原账本不变）；
  去重沿用冻结导入口径（金额+日期+备注相同/互为子串；空备注永不判重）；未知类目/悬空预算跳过并计数。
- **生物识别锁**（`core/security` + `ui/LockScreenActivity` + 8 个账本页统一门禁）：
  未验证不得进入账本页面；成功/失败/取消/不可用四路清晰；退后台延迟 700ms 重新上锁；
  锁状态本地持久化，不引入账号。
- **无账本外传审计**：单网络出口（`HttpGatewayClient` 三端点）；请求体实测只有
  `{text,kind}` / `{text}` / `{summary_text}`；服务端 `logging/print` 零命中；依赖与源码中零广告/统计 SDK；
  打开页面不产生文件（只有点击导出才写）。
- **审计发现并修复（P1，真机致命）**：App 此前**未声明 `INTERNET` 权限**（合并清单实测确认），
  真机上三处 AI 调用会因缺少权限全部失败（测试环境不校验权限所以一直未暴露）；已显式声明并加断言防回归。
- **测试**：Android 默认全量 **136 tests / 0 failures / 0 errors / 4 skipped**
  （新增 `BackupServiceTest` 8、`LockGateTest` 8、`NoLedgerLeakTest` 4、`SecurityUiTest` 6；6.1～6.6 无回归）；
  Web `tests/self` **275 passed**；`assembleDebug` 成功（app-debug.apk 3.50MB）。
- **证据**：`STAGE6-6.7-EVIDENCE.md` + `evidence/stage6-6.7/`（含依赖清单）。
- **冻结材料零改动**：15 个登记文件哈希 + 22 批 blind 拼接哈希与 6.0 基线逐项一致。
- **已知限制**：真机未执行（6.8 复验指纹弹窗与系统文件选择器）；生物识别仅覆盖指纹设备
  （人脸解锁需 `androidx.biometric`，属新增依赖，待批准）；恢复为合并口径（不做整库替换）；
  未做 `FLAG_SECURE` 锁屏遮罩与加密存储（不在 6.7 范围，登记为后续候选）。
- 下一步：6.8（真实用户验证）。

### Stage 6.8 真实用户验证（进行中：前置准备，2026-09）

- 范围：**仅 6.8 前置准备**；未开始门禁 A/B（不得用内部测试或模拟器替代真实用户）。
- **可安装的 Release 包**：新增内测签名配置（`android/keystore.properties` + `.toolchain/keystore/`，
  均 gitignored，不入库）；`assembleRelease` 产出**已签名** `app-release.apk`（apksigner v2 通过，
  2.64MB，SHA-256 `82BFCB75…9DD87E0`）；清单边界经 aapt2 复核：`allowBackup=false`、
  `fullBackupContent=false`、权限仅 INTERNET/USE_FINGERPRINT/USE_BIOMETRIC（+AGP 动态接收器）。
- **正式测试服务器地址机制**：改为构建期注入（`-PgatewayBaseUrl` / `-PgatewayToken` → `BuildConfig`
  → `AiEntryDependencies`），源码不硬编码正式地址；已用注入构建实测生效
  （生成的 release BuildConfig 含注入值）。默认值仍为本机开发地址，仅用于开发/自动化测试。
- **雷电模拟器（前置替代环境）打通**：用现有 SDK adb（未安装新工具）`adb connect 127.0.0.1:5555` 成功；
  设备 Android 9（API 28）、x86_64、机型档案 ASUS_AI2401_A；`adb install -r` 成功；
  `am start` 启动成功，`mResumedActivity`/`mCurrentFocus` 均为 `AiEntryActivity`，无应用侧 FATAL/ANR；
  首启截图显示 AI 记账页与「月报/预算/查账/数据」入口正常渲染（截图与记录在
  `evidence/stage6-6.8/ldplayer/`）。**模拟器仅作前置预检，不作为门禁证据**。
- **阻塞（已写入 BLOCKED.md，不自行降低标准）**：① 正式测试服务器地址（HTTPS）+ Gateway Token 未提供
  → 无法验证设备上三条 AI 链路；② 真实设备与真实用户未就位 → 门禁 A/B 无法开始；
  ③ 系统文件选择器与指纹弹窗需真机人工走查。
- 测试：Android 全量仍为 **136/0/0/4**（BuildConfig 改动无回归）。
- 下一步（待阻塞解除）：构建内测包 → 门禁 A（3～5 人：10 笔 + 月报 + 预算）→ 门禁 B（≥3 人 × ≥7 天 × ≥20 笔）。

#### 6.8 前置：门禁 B 本地计数（2026-09-12 裁决 + 实现）

- **裁决**：批准增加"**仅设备本地计数**"机制用于门禁 B 客观取证（完整边界见 `STAGE6-DECISIONS.md`）。
  `BLOCKED.md` 第 4 条据此**解除**。
- **实现（最小集）**：`core/gate/GateCounters` 只存 4 个整数计数器于本机 SharedPreferences——
  `confirm_shown`（分母）/ `confirm_saved`（分子）/ `confirm_abandoned`（仍留分母，单列）/
  `ai_error`（单列，不进分母）；AI 入口按此计法挂点（展示/保存/放弃/AI 不可用）。
  **不记录任何账务正文或敏感明细**（无金额/商户/备注/类目/交易 id/事件序列），不上传、不埋点、
  不经 Gateway、不新增统计 SDK。
- **每日有效记账数不另设计数器**：由参与者主动导出的账本 `transactions[].tx_date` 派生
  （导出只含现存交易 → 天然排除已删除记录），用于 7 天连续记录与 20 笔核对。
- **导出与核对**：「数据」页导出文件新增 `gate_counters`（只读、供 Reviewer 核对），
  该页同时只读展示 4 个计数；**恢复备份时忽略**该字段（它是本机观测值，不跨设备搬运）。
- **测试**：Android 默认全量 **144 / 0 / 0 / 4**（新增 `GateCountersTest` 3、`GateCounterFlowTest` 4、
  `BackupServiceTest` +1）；门禁指标、分子、分母**零改动**。
- **材料同步**：`STAGE6-6.8-GATE-RECORD-TEMPLATE.md`（§2.2/§2.3 改为读取 `gate_counters` 并核对恒等式）、
  `STAGE6-6.8-USAGE-GUIDE.md`（§5.3/§6 说明本机计数与导出）、
  证据 `STAGE6-6.8-GATE-COUNTERS-EVIDENCE.md`。
- **保留阻塞**：正式 HTTPS Gateway 地址 + Token 未提供；真实 Android 设备与真实用户未就位。

#### 6.8 前置：Reviewer P2 修复（2026-09-12）

- **P2-1 onPause 误计 abandoned**：原实现把"放弃"结算放在 `onPause`，导致
  「卡片展示 → 退后台/锁屏 → 返回后仍保存」被先误记一次放弃。已改为在**真正离场时刻**结算：
  ①被新解析替换；②页面 `onDestroy` 且 `isFinishing`（返回键/离开 App）。普通生命周期切换
  （退后台/锁屏/旋转/跳转其它页面）**不结算**，返回后仍可保存并计入分子；
  `saved + abandoned ≤ shown` 恒成立（专门用例）。
  **门禁指标、分子、分母与模板 §2.1 表格逐字未改**，未新增事件日志或额外统计。
  另如实登记一个下界性质：未结算且被系统回收的卡片不计入 abandoned（仅影响信息列下界，不影响分母）。
- **P2-2 测试 XML 证据归档**：与 6.2–6.7 同规格补齐 → `evidence/stage6-6.8/test-results-default/`
  （33 个测试类；未改动任何测试断言以适配结果）。
- **测试**：Android 默认全量 **146 / 0 / 0 / 4**（`GateCounterFlowTest` 由 4 条增至 6 条）。

#### 6.8 前置：双 AI 接入模式（2026-09-12 方向修正）

- **方向修正落地**（不删不改既有方案）：**模式 A（正式方案）完整保留** —— 服务端 `gateway.py` 三端点、
  Android `HttpGatewayClient` / `GatewayAdviceClient` / `GatewayIntentClient`、Q1 固定 Token 方案与
  既有测试全部零改动；**新增模式 B（临时测试）**：App 用**用户自己的 DeepSeek API Key 直连 DeepSeek**
  （`core/ai/DirectDeepSeekClient` 实现既有三个接口，提示词逐字对齐服务端冻结 prompt，并同样注入冻结
  seed 叶子清单做 vocabulary 对齐）。
- **切换方式**：构建参数 `-PaiMode=user_key|gateway` → `BuildConfig.AI_MODE`（构建日志打印实际模式；
  非法值直接构建失败）。**无用户可见模式开关**；「数据」页仅在模式 B 显示只读模式说明 + Key 输入框。
- **真实用户测试包默认模式 B**：`assembleRelease`（默认）即得 `dist/bookkeeper-0.1.0-userkey-20260912.apk`
  （2.79MB，SHA-256 `C0922193…83E5E6`）；**切回模式 A 只需 `-PaiMode=gateway`**（已实测可构建，
  SHA-256 `7F6B7F26…5780F5`），两个包内均同时含两条链路实现（dex 检索：`api.deepseek.com` 与
  `/api/gateway/suggest` 各命中）。
- **Key 安全**：只存本机 App 私有 SharedPreferences；可保存/删除；单测证明**不进账本数据库原始字节、
  不进导出文件、不进门禁计数、不进请求体（只在 Authorization 头）、错误信息不回显 Key、不硬编码**；
  模式 B 未配置 Key 时首次点「解析」给出配置提示且**不清空输入**、不联网；非 AI 功能不受影响。
- **测试**：Android 全量 **168 / 0 / 0 / 4**（新增 `DirectDeepSeekClientTest` 9、`AiModeWiringTest` 6、
  `UserKeyStoreTest` 4、`AiEntryActivityTest` +1、`SecurityUiTest` +2）；
  Web `tests/self` **275 passed**（Web 端零改动，无下降）；`STAGE6-6.8-AI-MODES.md` 为证据文档。
- **BLOCKED 相应更新**：门禁 A/B 的 AI 路径不再被"正式 Gateway 未提供"阻塞；该项仍阻塞**模式 A 的
  正式链路验证与后续切回**。

#### 6.8 真实用户反馈修复（2026-09-12，两条反馈）

##### 反馈 1：深色模式可读性（只补资源，不改布局/风格）

- 主题本身就是 `DayNight`（跟随系统），缺的是 **values-night 颜色**与 hint 颜色：AppCompat 深色下给
  浅色文字，而页面背景仍是自绘的浅色 `paper` → 浅字压浅底。
- 修复：新增 `values-night/colors.xml`（同名语义色：ink #E8EAED / muted #A6ADB4 / paper #121417 /
  status_bar #000000）+ `themes.xml` 显式绑定 `textColorPrimary/Seconday/Hint`；**10 个布局零改动**、
  代码零改动（无程序化硬编码颜色）。
- 验证：`DarkModeTest` 3 条（浅/深两套语义色 + 页面背景 + 正文 + 输入文字 + placeholder + 按钮文字 +
  数据/预算/月报页 + 对比度粗检）、`DarkModeRenderTest` night 渲染图 3 张；
  设备浅色截图 5 张（首页/数据/月报/预算/AI 输入含 placeholder）见 `evidence/stage6-6.8/ui-feedback/`。
- **如实限制**：本机模拟器是 Android 9（API 28），系统级深色主题是 Android 10+ 才有，
  已实测 `cmd uimode night yes` 在 API 28 不改变实际配置 → 无法出"系统深色"实机截图，
  替代证据为 night 限定符的色值断言 + JVM 渲染图；建议在真实用户手机（Android 10+）复核。

##### 反馈 2：首页个人余额（本地 SQLite + 增删改联动 + 导出兼容）

- 数据：SQLite 新表 `account_balance`（schema v3→v4，固定单行、整数分、允许 0/负数）；
  **未设置 = 无该行**，与"余额为 0"区分。
- 规则：未设置时不联动（不用猜测基数）；新增收入 +、支出 −；删除撤销；编辑按差额；手动可改任意值且
  修正后继续联动；批量导入**不联动**（保护既有导入规则，可用手动修正纠正）；金额复用冻结 `AmountParser`
  （仅额外允许 0 与负号），无浮点。
- 首页：只在 AI 记账页加一块「个人余额 + 调整余额」，未重排其它区域。
- 导出/恢复：导出新增可选字段 `account_balance.amount_cents`（版本号不变）；旧导出文件无此字段 →
  正常恢复、不报错、不改动现有余额；字段非法 → 解析报错零写入。
- 验证：`BalanceServiceTest` 14 条（对应 12 项要求逐条覆盖，含重启保持、导出/恢复一致、旧导出兼容、
  导入不联动）、`BalanceUiTest` 2 条；设备实测：调整对话框 → 设为 ¥1234.56 → 记 100 元支出后
  首页变 **¥1134.56**（截图 06/08/09）。
- 既有测试仅一处按事实更新：`BudgetSchemaTest` 由 schema=3 改为 **v4** 并校验余额表（未放宽断言）。

- **测试**：Android 全量 **187 / 0 / 0 / 4**（新增 20 条）；Web `tests/self` **275 passed**（未改 Web）；
  未新增依赖、未改 Gateway、未改任务书。
- 证据：`STAGE6-6.8-UI-FEEDBACK.md` + `evidence/stage6-6.8/ui-feedback/`。

#### 6.8 首页 UI V1（Material 3 / Android 原生风格，2026-09-13）

**范围**：只做 Android 首页 UI（不含品牌图标，用户另行批准后再做）。未改 Web / Gateway / 任务书 /
冻结材料 / 记账·AI·预算·月报·流水·导入·导出业务口径；未新增依赖。

- **新增首页** `ui/HomeActivity.kt` + `res/layout/activity_home.xml` + 首页 token（深浅两套）+ 17 个
  drawable（卡片/进度条/图标底/FAB/chip + 13 个线性图标）+ 3 个底部导航样式。
- **信息结构**（按用户给定 6 段）：品牌+月份 chip → 当前余额（大额+调整入口）→ 本月预算
  （已花/还能花/预算/使用率+横向进度条，不做 Dashboard）→ 最近流水（3～5 条，今天/昨天/MM-DD 分组，
  空态文案）→ AI 账单小助手卡片（在流水下方，不改 AI 逻辑）→ 底部导航 月报｜流水｜【记】｜预算｜导入账单。
- **入口调整（最小）**：`HomeActivity` 设为 LAUNCHER；`AiEntryActivity` 保留为「记」/AI 卡片落地页
  （`exported=false`，AI 逻辑零改动）；生物识别锁解锁后改为进首页。
- **展示纪律**：数字全部来自 `BalanceService` / `BudgetService.budgetProgress` /
  `TransactionService.listTransactions(5)`；使用率复用服务层 `BudgetService.formatG`；UI 零计算，
  未设置预算显示「未设置预算」不做推算。金额展示层加千分位（整数不带小数、有分保留两位）。
- **测试**：Android 全量 **195 / 0 / 0 / 4**（41 类；新增 `HomeV1Test` 7 条，`DarkModeRenderTest` 增首页
  night 渲染；`LockGateTest` 按事实更新解锁落地页 1 处，未放宽断言）；Web `tests/self` **275 passed** 无下降。
- **设备实测**（雷电 Android 9）：浅色/深色 × 390×844、以及 375×812，共 5 张实机截图 + 2 张 JVM night 渲染，
  见 `evidence/stage6-6.8/home-v1/`（含注入演示数据的取证脚本 `seed-demo-data.py`，数据非真实用户数据）。
- **更正上一轮一条结论**：API 28 上 `cmd uimode night yes` 实测**会**让 App 切到 night 资源，
  因此"系统深色实机截图"在本环境可以产出（上一轮写的"无法出系统深色实机截图"已作废）。
- **未做（如实）**：流水行不做"时刻"第二行（冻结模型只有 tx_date，created_at 是记录/导入时间，
  当消费时间显示等于记错）；参考图顶部的"⋮"未加（按用户"不加无关按钮"）。品牌图标仍为占位，待用户批准后单独一轮。
- **P0/P1：无**；P2：品牌图标占位、流水行无时刻（需产品裁决）、空态留白偏大。
- 证据：`STAGE6-6.8-HOME-V1.md` + `evidence/stage6-6.8/home-v1/`。

#### 6.8 品牌图标接入（Launcher Icon + 首页品牌位，2026-09-13）

**范围**：只做品牌资源与既有品牌位的接入。未改记账/余额/预算/AI/Gateway/数据库/导入导出/底部导航等业务逻辑；
未改首页布局；未新增依赖。

- **输入**：用户最终选定的 `bookkeeper.jpeg`（2048×2048、无透明通道）。只读分析：图形本体包围盒
  x 284–1764 / y 448–1712，水印「豆包AI生成」在 y 1936–2008（与图形不重叠）。
- **裁切**：`(184,240,1680,1680)` —— 只裁展示稿留白（含右下角水印），未修改/重绘/修补 Logo 图形。
- **格式转换**：白底是 Logo 负形（与背景同色），不能按颜色抠背景；改为把白底作为背景层保留、
  墨迹提取为前景层（`alpha = 255 − 亮度`）。逐像素校验：全图 maxDiff=14/255（全来自归零的近白噪声），
  **墨迹像素 maxDiff=8/255、avgDiff=0.13/255** ⇒ 图形本身未被改动。默认底色保持原白底，未换品牌色。
- **Launcher Icon（原生 Adaptive Icon）**：新增 `mipmap-anydpi-v26/ic_launcher(.round).xml`
  （背景层 = 白 `@color/ic_launcher_background`，前景层 = Logo）+ 5 档密度
  `ic_launcher.png`(48–192) / `ic_launcher_round.png` / `ic_launcher_foreground.png`(108–432，Logo 占 66% 落在安全区)；
  manifest 补 `android:icon` / `android:roundIcon`（此前项目**没有声明任何 Launcher Icon**）。
- **首页品牌位**：占位圆环图标 → `@drawable/ic_brand_mark`（128px，白色圆角承托 + Logo），
  尺寸/位置/文案不变、布局零改动、去掉 tint（Logo 不得被改色）；白色承托保证深色背景可读。
- **不做（按裁决）**：独立 Splash 与 SplashScreen 依赖；AI 卡片仍用原线性图标（避免同屏两个品牌标识）；
  其它页面未加 Logo。
- **测试**：Android 全量 **198 / 0 / 0 / 4**（42 类；新增 `BrandIconTest` 3 条：manifest 图标声明、
  Adaptive 解析 + 背景白 + 前景有尺寸、首页品牌位存在/有图/未被 tint）。未改既有断言、未新增依赖。
- **设备实测**（雷电 Android 9 / 360×640dp）：浅色首页、系统深色首页、桌面 Launcher 图标（squircle 遮罩，
  未变形/未裁切/无模糊）三张截图 + 成形资源导出，见 `evidence/stage6-6.8/brand-icon/`；
  生成脚本 `generate-brand-assets.ps1` 可复跑。
- **P0/P1：无**；P2：无 Splash（按裁决）、AI 卡片未统一品牌标识（等指示）、26dp 品牌位细节偏密（观察项）。
- 证据：`STAGE6-6.8-BRAND-ICON.md` + `evidence/stage6-6.8/brand-icon/`。

### 版本基线：Bookkeeper 0.1.0（领导 2026-09-13 裁决，仅登记口径，未改业务代码）

- **当前对外测试版本 = 0.1.0**；**当前最新 APK = `dist/bookkeeper-0.1.0.apk`**
  （SHA-256 `53979D98A6C1551919C9EF14546C21997C20F97A7CFAA1E45C80D3391E222E13`，versionCode 1，
  基线 commit 427db10 / 内容基线 8197656）。以后用户测试、下载页、交付说明一律以 0.1.0 为当前版本。
- **0.1.0 已包含且不再随意改动**：Home V1 · 深色模式修复 · 个人余额 · 品牌 Logo ·
  用户自带 API Key 模式（默认）· Gateway 模式完整保留。
- **版本与命名规则**：小修复/小改动 → 0.1.1、0.1.2…；较明显新功能 → 0.2.0；
  **APK 文件名只用版本号**，不再加日期/时间/commit/模式后缀；构建模式不进文件名（模式 A 包属内部产物）。
  收到单条用户反馈先判断是否值得进入下一轮迭代，**不自动改版本、不重定义 0.1.0**；只有开始下一轮正式迭代才升版本。
- **旧产物处理**：`dist/archive-superseded/` 存放已被取代的旧 APK 与旧分发包（含内测 zip/qq-package），
  **不对外分发**、仅作回溯；未删除任何 Git 历史；该目录已加入 `.gitignore`（体积大且非源码），
  其中内容与哈希登记在 `dist/apk-sha256.txt`。
- 登记文件：`dist/apk-sha256.txt`（交付产物登记 = 版本基线 + 命名规则 + 旧产物去向 + 构建取证注意事项）。

### 待优化清单登记（2026-09-13，仅记录，未排期、未执行、未设计）

- 新增 `BACKLOG.md`（待优化清单，唯一登记位置），记录 3 条已确认事项：
  ① **全局 UI 优化**（**首页除外**：Home V1 已冻结）——状态：待后续迭代（未排期）；
  ② **输入 / 记账界面优化**（输入效率、信息层级、按钮布局、反馈状态）——状态：待后续迭代（未排期）；
  ③ **APK 下载速度**——状态：**暂不纳入确定优化项**（现用 Quick Tunnel 临时分发，不作正式体验基准；
  等正式域名/正式部署完成后重测；仅当正式环境仍明显慢才纳入清单）。
- 边界：本清单**不构成任务书**，不作改动 0.1.0 当前功能、Stage 1-5 冻结口径/材料、Stage 6 任务书的依据；
  只有收到新的明确需求并由领导确认进入下一轮正式迭代，才提升版本号（0.1.1 / 0.2.0…）后动手。
- 本轮**未改任何业务代码、未改 UI、未改口径**；0.1.0 基线（`dist/bookkeeper-0.1.0.apk`）保持不变。

## 三、iOS 版本开发（进行中：iOS-0 前置，2026-09-13）

### iOS-0

#### 已完成的链路排查：独立 Reviewer（Claude Code）会话已定位并验证

- **指定 Reviewer 会话（领导手动选中的那个）**：名称 `bookkeeper ai-review`，
  **sessionId = `a0611e88-4bbf-49b1-b983-9333d667403e`**，cwd = `E:\claude-workspace`，
  类型 = **background agent（daemon 托管）**，状态 = idle，pid = 17916，CLI v2.1.231；
  会话记录：`E:\claude-data\projects\E--claude-workspace\a0611e88-….jsonl`（2026-09-13 最后一次写入，含
  Bookkeeper 相关消息 900+ 条）。
- **CLI 存储**：`CLAUDE_CONFIG_DIR=E:\claude-data`（**User 级环境变量**）→ 会话按
  `projects/<编码后的 cwd>/<sessionId>.jsonl` 分项目存放；`C:\Users\22780\.claude` 是**旧的默认库**
  （30 个会话、无任何 Bookkeeper 会话，且缺 `.claude.json`）。**"找不到 Reviewer" 的根因 = 之前的检索落在旧库**。
- **官方发现方式（实测可用）**：`claude agents --all --json`（无需 TTY，脚本可调）→ 返回 `name/sessionId/cwd/kind/status`，
  在 `D:\Learn` 下执行即可看到该会话（发现是全局的，不受 cwd 限制）。
- **绑定方式（实测）**：`claude --resume <sessionId>` 能**正确定位**该会话；但它当前作为 background agent 运行，
  CLI 会拒绝并发 resume 并提示：`Session … is currently running as a background agent (bg). Use claude agents
  to find and attach to it, or add --fork-session to branch off a copy.`
  → **正常路径用 `claude agents`（交互式 agent view）attach 该会话**；若要 `-p` 非交互调用，需先释放该 bg 会话。
  **不要加 `--fork-session`**（会新建 session id，违反"沿用同一 Reviewer 会话"）。
- **非破坏性验证**：上述 resume 尝试**未产生任何写入**（transcript 行数 2456 前后不变、无新增 jsonl 文件）。

#### 当前阻塞：iOS-0 前置环境（本机无 macOS / Xcode）

- **实测（2026-09-13，本机只读探测）**：`xcodebuild`、`xcrun`、`swift`、`swiftc`、`clang`、`pod` **全部 NOT FOUND**；
  WSL 存在但**未安装任何发行版**；`C:\Xcode`、`C:\Program Files\Xcode`、`D:\Xcode`、`\\Mac` 均不存在。
- **结论**：iOS-0 的验收 = "模拟器/真机启动成功 + 自检通过"，而 iOS 编译 / XCTest / 模拟器**全部依赖 macOS + Xcode**；
  在本机**无法产出任何可验证的 iOS 构建或测试结果**。按纪律**不产出未经验证的 iOS 工程/代码、不伪造构建与测试证据**。
- **登记位置**：`BLOCKED.md` 第 5 条（iOS 开发工具链缺失）已完整记录，含三条需要领导提供的选项
  （① 可用 macOS + Xcode 15+；② 可远程访问的 Mac / macOS CI runner（含访问方式）；③ 明确暂缓时间点）。
- **不受阻塞可继续的**：iOS 文档/契约/依赖登记/证据整理（本文件与 `IOS-DEPENDENCIES.md` 已覆盖）。

#### iOS-0 落地（2026-09-13，Windows 侧可交付部分；编译验证待 CI）

按领导裁决"不等 Mac、先把不依赖 macOS 的工作做到可交付"，本轮**已实际产出**（不再只是方案）：

- **`ios/BookkeeperCore`（SwiftPM 包，零第三方）**：`Package.swift`（iOS 16+ / macOS 13+）、
  `Models.swift`（金额=整数分 `Cents`、`LocalDate` 自然日无时区歧义、枚举 wire 与 Web/Android 一致）、
  `CategoryCatalog.swift`（两级类目索引，口径对齐 Web `category.py` / Android `CategoryCatalog`）。
- **类目树用"生成"而非手抄**：`ios/tools/generate_ios_contract.py` 只读 Web `app/services/category.py`
  与 Android `CategorySeed.kt`，**交叉校验两侧一致后**产出 `Categories.generated.swift` 与测试 fixture
  `category_tree_frozen.json`（含两侧源文件 SHA-256 溯源）。实测：16 一级 + 75 二级 = 91，两侧一致。
- **跨端测试（XCTest，待 CI 执行）**：`CategoryTreeCrossEndTests`（数量 16/75/91、逐项名称/顺序/kind/isSystem、
  兜底叶子恰为"其他·其他"与"其他收入·其他"、fixture 溯源哈希与当前冻结源一致、目录索引行为）、
  `FrozenAssetIntegrityTests`（包内规则资产与冻结 Android 资产**字节相同**、116 条规则、
  `_meta.source_sha256` == `classify.py` 哈希、6 份跨端金标存在且主金标哈希与边界文档一致）。
- **冻结资产零改动校验器**：`ios/tools/verify_frozen_assets.py`（解析边界文档里固化的哈希表）。
  **本机实测：通过 23 项 / 失败 0 项**（含 `samples/STAGE2-PARSE-BLIND-*.csv` 22 批"逐文件哈希拼接后再哈希"规则）。
- **规则资产**：iOS 包内 `Resources/builtin_rules.json` 为冻结资产的**字节级复制**
  （SHA-256 `893027BC…FAA27`，与 Android 资产及边界文档记录一致），由测试断言两者恒等。
- **CI（Codemagic 免费 macOS M2）**：仓库根 `codemagic.yaml`（workflow `bookkeeper-ios-core`）：
  工具链信息 → 冻结资产校验 → 生成物未过期校验 → `swift test --parallel`（核心包真实编译+测试）→
  若 Xcode 工程存在则 `xcodebuild ... test`（模拟器、`CODE_SIGNING_ALLOWED=NO`），否则显式 SKIPPED。
  **不含任何凭据**；需要签名/TestFlight 时改用 Codemagic 加密环境变量组。
- **本轮在 Windows 上的实测结果（不是推断）**：
  ① `generate_ios_contract.py` 生成并 `--check` 通过；② `verify_frozen_assets.py` 23/23 通过；
  ③ 6 个 Swift 源文件括号/圆括号平衡检查通过（**仅为结构检查，不等于编译通过**）。
- **明确未验证（必须由 macOS/CI 产出）**：`swift test`、`xcodebuild build/test`、模拟器启动、签名、真机。
  本机无任何 iOS 工具链，**不得声称已编译或已通过测试**。仓库暂无 git remote，故 CI 尚未实际运行。
- **下一步（按序，不依赖领导）**：① iOS-1 确定性核心移植（`Normalizer` → `AmountParser`/`NaturalLanguageAmountParser`
  → `DateParser`/`DirectionDetector` → `Classify`/`BuiltinRuleRepository` → `DuplicateDetector`/`LedgerValidators`，
  逐模块对齐 `golden.json` 各分组）；② SQLite schema v4 + DAO + 事务/余额；③ 报表/预算/查账/导出；
  ④ AI 双模式客户端（User Key 默认、Gateway 保留）+ Keychain；⑤ SwiftUI 应用目标 + Xcode 工程 → 交给 CI 编译。

#### iOS CI 通道：私有 GitHub 仓库已接通（2026-09-13）

- **远端**：`origin = https://github.com/infinity451/bookkeeper-.git`（**Private，已核验**：
  `gh repo view` → `"isPrivate":true / "visibility":"PRIVATE"`；默认分支 `master`）。
- **推送结果**：`master -> master` 成功；`local HEAD == origin/master == f2cfd14`，两侧均 **117 commits**（未改历史）。
- **入库安全审计（在远端树上实测）**：无 `.env` / keystore / `.p12` / `.apk` / `.ipa` / `.zip`；
  未入库 `.venv/`、`.toolchain/`、`dist/archive-superseded/`、`samples/`、`testdata/`、`data/`；远端共 654 个文件。
  （命中 "UserKeyStore" 的只是源码文件名，不是密钥。）
- **`codemagic.yaml` 规范核对（对照 docs.codemagic.io 官方文档）**：`instance_type: mac_mini_m2` 在官方实例表中存在
  （Apple silicon M2 Mac mini）；`xcode: latest` 为官方示例中的合法写法（`# Define latest, edge or version`）；
  未发现明确错误，**故未修改配置**。
- **Codemagic 触发条件**：只差**账号侧接入**（领导操作）——Codemagic 用 GitHub 登录 → 给 Codemagic 授予该私有仓库访问权
  → Add application 选 `infinity451/bookkeeper-` → 选 "Codemagic YAML" → 运行 workflow `bookkeeper-ios-core`（分支 `master`）。
  **不需要签名、不需要公开仓库。**
- **可选的 API 自动化（需领导提供 Codemagic API token；不得入库、不得进聊天记录）**：
  `POST https://api.codemagic.io/apps`（`x-auth-token` 头 + `{"repositoryUrl": "…"}`）添加应用；
  `POST https://api.codemagic.io/builds`（`{"appId": …, "workflowId": "bookkeeper-ios-core", "branch": "master"}`）触发构建
  （官方文档：API 触发时 YAML 的 trigger/branch 配置不生效，须显式传 workflowId + branch）。
  Token 创建位置 = Codemagic 账号/团队设置的 **Integrations → Codemagic API**；只以本机环境变量
  （建议 `CODEMAGIC_API_TOKEN`）提供。

#### iOS-0 收口：真实 macOS CI 已通过（编译 + 10 XCTest）；已按领导裁决收窄范围 —— 等待 Reviewer 复核

**状态**：iOS-0 的"可构建 + 测试框架跑通"部分**已取得真实 macOS 证据**；
**剩余未验证**：SwiftUI 应用目标/模拟器/真机（App 步骤在 CI 中为 SKIPPED，属预期）。

- **CI**：Codemagic **Mac mini M2**，workflow `bookkeeper-ios-core`，分支 `master`，commit **`34fa2f5`**（第 3 次构建）。
  步骤：Toolchain info / Frozen assets unchanged / Generated iOS contracts / **Core (SwiftPM) build + tests = PASS**；App (SwiftUI) = SKIPPED（无 Xcode 工程，预期）。
- **编译**：`Build complete! (16.74s)`；`BookkeeperCore`（含新增 `BookkeeperResources.swift`）、`BookkeeperCoreTests`、`BookkeeperCorePackageTests` 编译链接全部成功、无 `error:`。
- **测试**：日志逐条打印 `[1/10]…[10/10] Testing <类>/<用例>`（CategoryTreeCrossEnd 6 + FrozenAssetIntegrity 4），
  全步骤 **failure/error/XCTAssert/fatal 计数 = 0**；该步骤为 `set -e` + 末条命令 `swift test --parallel` → 步骤通过即 `swift test` 退出 0。
  **对照证据（commit 归属已按实际 CI 顺序更正）**：第 1 次构建（`eb160ae`）= **编译失败**；
  **第 2 次构建（`bacfed3`）= 4 条断言失败**，同一步骤确实失败 → 该门禁对测试失败敏感，非"绿灯即通过"的假象。
  诚实说明：第 1、2 次构建的**原始日志未归档**（只在当时的 CI 页面与本轮转述中），其 commit 归属以「两次 CI 结果 + 相邻 commit 内容」为据，
  不是从原日志复算；**可复算的只有第 3 次（日志已归档）**。
- **`✔ Test run with 0 tests in 0 suites passed after 0.001 seconds.` 的正解**：这是 **swift-testing** 的空汇总
  （同段日志有 `◇ Test run started.` + `Testing Library Version: 1902`）；本项目 10 项全是 `XCTestCase`，故 swift-testing 侧必然 0/0，
  **不代表 XCTest 未执行**。如实限制：`--parallel` 模式不打印经典 XCTest 的 `Executed N tests…` 行，
  故本次"通过"由「逐条 Testing 行 + 零失败 + 退出码 0 + 失败即失败的对照证据」共同支撑。
- **冻结纪律**：CI 的 `Frozen assets unchanged` PASS（干净克隆 18 通过 / 5 SKIP（未入库本地输入）/ 0 失败）、
  `Generated iOS contracts` PASS（16+75=91 与冻结源一致）；本机复跑 23 项通过 0 失败。
- **iOS-0 期间的最小修复（4 个 commit）**：`8a02e47`（入库资产 vs 未入库本地输入的判定分离 + XCTUnwrap）、
  `eb160ae`（行尾无关校验：冻结基线是混合行尾）、`bacfed3`（首个编译错误：`Data` 无 `replacingOccurrences`，改逐字节归一化）、
  `34fa2f5`（新增 core 资源访问器 `BookkeeperResources`；两条冻结哈希断言改按内容等价判定）。
- **证据文件**：`IOS-0-EVIDENCE.md` + `evidence/ios-0/ci-34fa2f5-core-step.log`。
- **领导裁决（2026-09-14，正式生效，同步记录于 `IOS-TASKBOOK.md` §四 iOS-0 与 `IOS-0-EVIDENCE.md` §〇）**：
  iOS-0 正式范围 = 「Swift 核心包可构建 + macOS CI + XCTest + 冻结资产/跨端校验 + 依赖白名单」；
  **Xcode App 工程与 SwiftUI、模拟器/真机启动、SQLite 打开与健康自检 = 有意顺延至 iOS-1**，**不算 iOS-0 验收缺口**。
- **有意提前实现的 iOS-1 内容（记录，不删除/不回退/不重构）**：为**建立 iOS 跨端一致性验证通道**，
  提前落地 91 节点类目树、116 条规则资产副本、`Models.swift`/`CategoryCatalog.swift` 与跨端校验代码
  （`generate_ios_contract.py`、`verify_frozen_assets.py`、`CategoryTreeCrossEndTests`、`FrozenAssetIntegrityTests`）。
- **证据行数更正（P3-1）**：归档日志按换行计为 **35**（实际 36 行文本、末行无尾随换行）——`wc -l` 类工具报 35。
- **Reviewer 状态**：固定独立 Reviewer（`bookkeeper ai-review`）对 iOS-0 的结论（领导转述）= **Conditional Pass**；
  本轮已按领导指定的收尾项完成最小修订（裁决记录、`IOS-DEPENDENCIES.md` 原样入库、有意提前记录、失败构建 commit 归属更正、日志行数更正），
  **等待 Reviewer 复核**；**复核通过前不进入 iOS-1**。
- **按领导指定本轮未处理**：P2-2（冻结扩展哈希）、P2-3（Swift 负例）、P2-4（CI EXIT/汇总增强）。
- **P2-1 已处理（2026-09-14，按领导指令）**：把**项目级审查记录纳入版本控制** ——
  `REVIEW-RULE.md`（Reviewer 工作规则，含 §13「Reviewer.md 记录」）与 `Reviewer.md`（审查历史）
  **保持原内容**入库，**不重写、不优化、不补历史记录**。此后"iOS-0 审查结论只存在于会话、仓库内没有独立审查记录"这一缺口关闭。
- **Reviewer 对本次规则文件改动的复核（领导转述）**：`REVIEW-RULE.md` 改名与 §13 强制落盘要求 = **Pass，无 P0/P1**；
  唯一 P2 即上述 P2-1（本轮已关闭）。
- **仍未处理（保持开放，按此前领导决定顺延）**：iOS-0 的 P2-2（冻结扩展哈希）、P2-3（Swift 负例）、P2-4（CI EXIT/汇总增强）；
  Reviewer 提出的 P3（"约 5200 字"表述、命名偏好、无法确认的历史事实）**按领导指定本轮不处理**。

### iOS-1

#### iOS-1 / 1a 数据层骨架 · 切片 1：schema 结构 + 跨端 DDL 一致性（2026-09-14）

- **新增 `ios/BookkeeperCore/Sources/BookkeeperCore/LedgerSchema.swift`**：schema v4 的 DDL（6 张表：`app_meta` /
  `categories` / `transactions` / `user_rules` / `budgets` / `account_balance`；3 个索引）+ 版本常量
  （`version = 4`、`databaseName = "bookkeeper.db"`）+ **显式迁移计划**（`LedgerMigrationStep`：1→2、2→3、3→4，
  与 Android `onUpgrade` 三段一一对应）+ `supportsMigration(from:to:)`（拒绝降级与未实现区间）。
  本文件**只放结构与迁移计划，不执行任何数据库操作**（打开/迁移/seed 属切片 2 的 `LedgerStore`）。
- **新增 `ios/tools/verify_schema_parity.py`**：Android（`LedgerSchema.kt` + `LedgerDatabaseHelper.kt`）与 iOS 的
  DDL **机器比对**——逐表、逐列（顺序敏感）、索引目标、schema 版本、迁移区间；**含 `--self-test` 失败敏感性检查**
  （临时删一列 → 必须报不一致）。
- **Windows 实测（本次）**：`verify_schema_parity.py --self-test` → `schema parity: OK（表 6 / 索引 3 / 列定义 34 / 版本 4）`、
  `self-test: OK（删列后按预期报不一致）`；逐表明细全部 `与Android一致=True`；迁移步骤 iOS = `[(1,2),(2,3),(3,4)]`。
  既有检查未受影响：`verify_frozen_assets.py` 23 项通过 / 0 失败；`generate_ios_contract.py --check` OK。
- **未做（属切片 2/3）**：`LedgerStore.swift`（打开 / 迁移执行 / `foreign_keys=ON` / seed 幂等 / 健康自检 / 本地优先标记）与
  对应 XCTest；**本轮未新增 Swift 测试**，故 `swift test` 侧暂无新增用例（Swift/XCTest 以 Codemagic/macOS 为唯一权威）。

#### iOS-1 / 1a 数据层骨架 · 切片 2：LedgerStore + 真实迁移/幂等 seed/外键/健康自检 + CI 结构校验（2026-09-14）

- **新增 `ios/BookkeeperCore/Sources/BookkeeperCore/LedgerStore.swift`**（系统 SQLite3，零第三方）：
  打开库 → **每连接 `PRAGMA foreign_keys=ON`** → 读 `app_meta.schema_version` → **按显式计划逐版本真实迁移**
  （1→2 建三表 / 2→3 建 budgets / 3→4 建 account_balance；未实现区间抛 `unsupportedMigration`、版本回退抛
  `downgradeRefused`；**不 drop、不重建、不静默改版本**）→ **幂等 seed**（按 `(name, parent_id, kind)` 查重）→
  **健康自检**（表齐全 / 外键 ON / 版本 4 / 类目 91，不满足即抛 `unhealthy`）；含本地优先：
  `markFilesExcludedFromSystemBackup()`（库 + `-wal`/`-shm`，写后回读确认）与 `applyFileProtectionIfSupported()`
  （iOS 专用 Data Protection；macOS 明确返回 false）。
- **新增 `ios/BookkeeperCore/Tests/BookkeeperCoreTests/LedgerSchemaTests.swift`（11 条用例）**：新建库 v4 + 91 类目；
  **幂等**（第 2/3 次 seed 插入 0、重开后仍 0、按 `(name,parent,kind)` 分组 = 91）；**真实迁移 1→4 / 2→4 / 3→4**
  （用原生 SQLite3 构造历史版本库）；**非法区间 v0 必须失败且不改动原库**；**降级 v5 必须被拒且不改动原库**；
  **真实外键约束**（孤立 `category_id` 插入命中 `SQLITE_CONSTRAINT`，并附"外键 OFF 的对照连接同一 SQL 会成功"，
  证明约束来自 SQLite + PRAGMA 而非本代码）；**健康自检负例**（删空 categories → 报"预置类目数不正确"）；备份排除；文件保护按平台。
- **CI 新增一条步骤**（`codemagic.yaml`，仅 +5 行、未重构其他步骤）：`Schema parity (Android ↔ iOS DDL)` →
  `python3 ios/tools/verify_schema_parity.py --self-test`，让结构一致性在每次构建被强制。
- **Windows 实测（本次，全部通过）**：① `verify_schema_parity.py --self-test` = parity OK（表 6 / 索引 3 / 列定义 34 /
  版本 4）+ 失败敏感性 OK；② `verify_frozen_assets.py` 23 通过 / 0 失败、`generate_ios_contract.py --check` OK；
  ③ 结构检查：`LedgerStore.swift` 花括号 75/75、圆括号 155/155，`LedgerSchemaTests.swift` 53/53、197/197；
  ④ **算法/SQL 等价仿真**（同一份 DDL + 同一套 seed/迁移算法，在 Python `sqlite3` 上复现：26 项全部符合预期）——
  新建库 6 表/版本 4/FK=1/91 类目；幂等 seed ×3 插入 0；FK 违规抛 `IntegrityError` 且 FK OFF 对照成功；
  删空类目后计数 0（健康负例）；v1/v2/v3 → v4 各产生 6 表 + 91 类目；非法区间与降级分别返回对应失败。
- **如实标注**：以上均为 **Windows 侧脚本/结构/算法仿真**，**不等于 Swift 编译或 XCTest 通过**；
  Swift 编译、SQLite 实际运行与 XCTest 以 **Codemagic/macOS** 为唯一权威（本切片已推送，CI 结果待出）。

### iOS-5 月报 + 异常提醒（2026-09-16 · 已完成，Reviewer 结论：PASS）

- **范围**：Core `ReportService`/`ReportModels`（默认最近已完成月；部分月 `is_partial`+`as_of` 且统计上界截到 today；
  收支分列；一级汇总含其下二级明细金额与 `share_pct`；12 月趋势空月记 0；环比仅已完成月且上月 > 0 才可比）、
  `LedgerDao.transactions()`（全量只读）、App 月报页（Swift Charts 趋势图；UI 零业务计算）。
- **提交**：`2b3994b`（主体）+ `c02c898`（`case` 关键字 / `jsonOrNull`）+ `e012f06`（环比基数期望、衍生值容差、
  展示固定小数位）+ `2f73c08`（App 测试 `@MainActor`）+ `293bb15`（P1-1 最小修复：环比保留负号）。
- **CI（Codemagic，真实执行）**：`6aaa4d9a2ab8e4561479ed78`（`2f73c08`）→ Core **91/91**、App **31/31**；
  `6aaa5955d75dfd871f339c3c`（`293bb15`）→ Core **91/91**、App **32/32**（含负环比/零环比回归用例）。
  测试计数：Core 91（较 iOS-4 的 69 增 22）、App 31 → 32（较 iOS-4 的 24 增 7）。
- **Reviewer 结论**：首轮 **Conditional Pass**（P1-1：月报环比下降时显示成正数）→ `293bb15` 最小修复 →
  复审 **Pass（P1-1 CLOSED）** ⇒ iOS-5 关闭。

### iOS-6 预算 + 建议（2026-09-17 · 已完成，Reviewer 结论：PASS）

- **范围**：Core `BudgetService`/`BudgetModels`（`total`/分类 upsert 且 total 全局仅 1 条；分类预算仅限 **expense 一级类目**；
  金额整数分且 > 0；悬空预算（类目删除 `ON DELETE SET NULL`）记录保留、只标记、不参与计算；进度窗口 = 当月 1 日..today、
  只统计支出、分类含其全部二级叶子、剩余可负、使用率 round 1、**超支 = 严格大于**、level `over/near/normal`）、
  建议摘要（只含聚合数字；未设预算**不调用 LLM**；LLM 只回文本、不写库）、`LedgerDao` 预算四方法、
  App `BudgetView`/`BudgetViewModel`（接入「预算」tab；建议仅用户显式点击触发、后台执行；UI 零计算）。
- **提交**：`cdd14c2`（主体）+ `4cbe75f`（测试须用刷新后的目录）+ `49d724d`（App 测试 `@MainActor`）+
  `6f3beba`（分类预算期望单位修正：输入为元 → 分）。
- **CI（Codemagic，真实执行）**：`6aab47ba907b615574da9554`（`6f3beba`）→ Core **113/113**、App **40/40**
  （Core 较 iOS-5 增 22：金标跨端 7 + 服务边界 14 + 契约 prompt 1；App 增 8）。
- **Reviewer 结论**：**Pass**（无 P0/P1/P2；3 条 P3 记录项）⇒ iOS-6 可关闭。

### iOS-7 查账（2026-09-17 · 已完成，Reviewer 结论：Conditional Pass → P2 处置见下）

- **范围**：Core `AskService`/`AskModels`（四态 `ok`/`clarify`/`unsupported`/`error`；LLM 只给 `{intent, time_type}` 枚举、
  越界或缺失即澄清；N/相对月/今天/指定月/起止范围/类目全部本地确定性解析，并与 LLM 时间类型交叉校验；
  类目按冻结树长名覆盖短名、方向冲突/多候选澄清；金额与笔数只由本地账本聚合、**全程不写库**；预算/预测类明确 `unsupported`）、
  查账意图通道（`GatewayAskIntentClient` / `DeepSeekAskIntentClient`，prompt 为服务端逐字副本并纳入 AI 契约快照）、
  App `AskView`/`AskViewModel`（月报页入口；后台执行 + 防重复提交；UI 零计算）。
- **提交**：`81a4677`（单一 commit；本批 CI 一次通过）。
- **CI（Codemagic，真实执行）**：`6aab567c7027dd90c7d0c8f7`（`81a4677`）→ Core **134/134**、App **47/47**
  （Core 较 iOS-6 增 21：金标跨端 7 + 服务边界 13 + 契约 prompt 1；App 增 7）。
- **Reviewer 结论**：**Conditional Pass**（无 P0/P1；2 条 P2 + 4 条 P3）。
- **P2-1 处置（2026-09-17 领导裁决：接受并登记为已知跨端差异，不改代码）**：
  iOS/Android 的**生产通道**把"模型/网关解析失败（`bad_response`）"统一映射为 `IntentOutcome.badResponse` →
  服务层返回 **clarify**（"没能理解你想查什么，请换个说法"）；Web `ask_ledger` 对 `LLMError(bad_response)` 返回 **error**。
  影响范围：模型/网关返回垃圾内容时提示"换个说法"而非报错；**不涉及任何数字正确性**（金额/笔数始终来自本地确定性聚合）。
  冻结金标 B30（LLM 层 `bad_response` → error）在真实链路上**不可达**，只能由测试桩触发；两端（iOS/Android）行为一致、
  与 Web 不同 —— 本项即为此前"3 个取舍"中第 3 条的书面登记（另两条已在源码头注明：ASCII 数字类正则、
  非法月份澄清而非崩溃）。
- **P2-2 处置**：本段（iOS-5/6/7 执行事实、提交与审查结论）即为补记；iOS-2/3/4 的 PROGRESS 条目缺失属历史事实，
  本次不追溯改写。两项 P2 的处置已落地；iOS-7 的最终关闭由 Reviewer 复核确认。

### iOS-8 导出 / 恢复 + 隐私与安全审计（2026-09-17 · 已完成，待 Reviewer 复核）

- **范围**：Core `BackupService`/`BackupModels`（`bookkeeper-backup` v1：**不含本地 id**、类目用「一级·二级」路径、
  可选 `account_balance`；解析 = **整体校验**、预览 = 只读、恢复 = **单事务合并**且失败**整批回滚**；
  未知类目 / 悬空预算跳过并计数；**合并口径**不删除原账本）+ `BackupWriter` 测试注入点 +
  App「数据与安全」页（`DataSecurityView`/`BackupViewModel`：**系统文件选择器** `.fileExporter`/`.fileImporter`；
  恢复必须"校验 → 预览 → **用户确认**"→ 合并）+ `IOS-8-EVIDENCE.md`（隐私审计记录）。
  **未做**：系统分享 / 云上传 / 自动备份 / 整库替换式恢复。
- **提交**：`f96520d`（主体）+ `78c69c6`（审计测试端点清单精确化）。
- **CI（Codemagic，真实执行）**：`6aab6fc69a4678aed7730cc6`（`f96520d`：Core 失败——审计断言误命中源文件文档注释）
  → `6aab712bc8d8f482e78c0075`（`78c69c6`）→ **Core 150/150、App 53/53**（较 iOS-7 的 134/47 增 16/6；
  新增 `BackupServiceTests` 11 + `LedgerEgressAuditTests` 5 + `BackupViewModelTests` 6）。
- **无账本外传审计（机器校验）**：唯一网络出口 `AiHTTP.perform`（6 个 AI 客户端）；
  端点**精确 4 条**（`api/gateway/suggest`、`api/gateway/budget-advice`、`api/gateway/ask-intent`、`chat/completions`×3）；
  主机字面量仅 `api.deepseek.com`；**请求体实测**字段集合固定（`text`/`kind`、`summary_text`、
  `model`+`messages`+`temperature`+`response_format`）且**不含**备注/商户/交易日期等明细；凭据只在请求头；
  导出/恢复**零网络调用**；生产代码**零日志输出**。
- **未解决问题（如实登记，非阻塞）**：① 真机未验证——系统文件选择器与 Keychain 需在真机阶段复验（本机无设备，CI 仅模拟器）；
  ② 备份文件**未加密**（不在 iOS-8 范围，登记为后续候选）；③ iOS 导出**不含** Android 的 `gate_counters`
  （iOS 未实现 6.8 门禁计数；两侧解析均忽略未知字段 → 双向兼容）。

### iOS-9 收口与跨端一致性报告（2026-09-17 · 已完成核对；**遗留项已按领导裁决统一收口**）

- **范围**：只做最终收口与跨端一致性核对（**不新增功能、不改代码**）；产出 `IOS-9-CROSSEND-REPORT.md`
  （逐项明细 + 金标消费矩阵 + 哈希证明 + 差异清单分类）。基线 `f441893`。
- **零改动证明（本机实跑）**：核对阶段 `verify_frozen_assets.py` **23/23 通过 / 0 失败**；
  `generate_ios_contract.py --check` / `generate_ai_contract.py --check` / `verify_schema_parity.py --self-test` 全部 OK；
  主金标与规则资产哈希与边界文档登记**原样形态命中**。未修改 Golden / BLOCKED / Baseline / Schema / Web / Android。
  （B-3 收口后同一命令为 **28/28 通过 / 0 失败**，见下。）
- **逐项核对结论**：**三端语义一致性通过** —— 枚举 wire 集合与默认值（`TxType`/`CategoryKind`/`PayMethod` 5 值/
  `ClassificationSource` 4 值/`DeleteBlockReason` 8 值；默认 `pay_method=其他`、`classification_method=manual`）机读逐一相同；
  金额/日期/分类/去重/记账/流水/月报/预算/查账由**机器生成金标**在 iOS 侧逐条比对（主金标 `golden.json` 7 组 +
  `golden_manual`/`golden_report`/`golden_budget`/`golden_ask`；`golden_import` **无 iOS 消费**）；
  余额与导出/恢复无冻结金标，按 Android 用例口径逐条移植对照；
  **AI「仅候选、确认后落库」源码级验证**：`AiEntryService` 无任何 DAO 访问、唯一 `createTransaction` 调用在 `confirm` 内，
  `AiEntryViewModel` 不直接调 `TransactionService`；隐私边界由 iOS-8 审计用例（单出口 / 4 端点 / 零日志 / 导出恢复零网络）机器校验。
- **需要修复（P0/P1/P2）：0 项**（未发现已承诺能力与实现不符或行为不一致）。
- **已登记并接受的三端差异：8 项**：`bad_response→clarify`（领导裁决接受）、`parseMonth` 仅 ASCII 数字、
  非法月份澄清而非崩溃、iOS 金额未定时不调远端、首页聚合由 VM 求和、**AI 模式切换（已裁决为"用户不可见"，见下）**、
  导出不含 `gate_counters`、"类目不在冻结树"按各自基准跳过/抛错。详见报告 §三 A。
- **遗留项统一收口（2026-09-17 领导裁决）**：
  - **B-3 子金标哈希基线：已收口**。改动仅 2 个文件（5 份金标 JSON 字节未动）：
    ① `STAGE6-CROSSEND-VALIDATION-BOUNDARY.md` §6.1.2 追加 5 份子金标（`ask`/`budget`/`import`/`manual`/`report`）
    的 `路径：SHA-256` 内联登记（原样/CRLF 形态）；② `FrozenAssetIntegrityTests` 由"仅主金标"扩展为
    **全部 6 份逐一**做哈希比对（原样/LF/CRLF 三形态）。连带效果：`verify_frozen_assets.py` **自动开始校验这 5 份**
    → 本机实跑 **28 项通过 / 0 失败**，6/6 金标哈希比对通过。
  - **B-1 账单导入：登记为后续独立阶段，本轮不开发**（不新增功能、不扩 scope；`RootView` 占位保持）。
  - **B-2 生物识别锁：不实现**，仅登记为 **iOS/Android 已知能力差异**（Android 6.7 有锁；任务书 iOS-8 未列入）。
  - **AI API Key / AI 模式：产品裁决变更（2026-09-17，撤销旧表述）** —— **撤销**上一轮"用户不配置 API"的裁决表述。
    **当前测试阶段生效口径**：允许用户通过**现有 API Key 入口**（`AiEntryView` 的 `SecureField` → `AiEntryViewModel.saveKey`
    → 本机 Keychain）**自行填写由开发者提供的测试 Key**；模式 B（App → DeepSeek 直连）即当前测试通道。
    **"AI 模式用户不可见"保留为后续产品方向**（不撤回）⇒ **API Key 配置入口不列为当前遗留问题**，本轮也不再要求
    "移除入口"的最小修复。**当前不做 API Key 硬编码、不写入仓库**：源码零凭据（Key 只在 Keychain 与 `Authorization`
    头；不入仓、不进日志/导出），测试仅用 `InMemoryAiKeyStore(key: "sk-test")` 桩。**后续服务端化（Gateway / 服务端 AI）
    就绪后再评估**模式收敛与入口处置（正式域名/Token 到位前不启用模式 A）。
    **Reviewer P2-1 同步结论**：产品裁决已变更 → 当前实现（会话级模式 + 用户可填测试 Key 入口）**符合测试阶段需求**，
    **不再作为 P2**；Reviewer 要求的"用户可自行配置 API Key"一半的书面披露**由本条补齐**。
  - **《iOS 使用/验收指引》草稿：本轮不做**（保持未产出状态）。
- **其他开放项**：6.8 门禁计数未实现（导出不含 `gate_counters`，两侧解析忽略未知字段 → 双向兼容）；
  无真机冒烟证据（本机无设备，结论来自 Codemagic 模拟器 + 源码/金标复核，真机项后置）。
- **CI 复核依据**：iOS 最近一次全绿构建 `6aab712bc8d8f482e78c0075`（commit `78c69c6`）→ Core **150/150**、
  App **53/53**，10/10 步骤 success。

## 四、Android 版本迭代（迭代中：Android 0.1.1，2026-09-17 起）

### Android 0.1.1

#### Android 0.1.1 · P0 开工前核查与基线确认（2026-09-17 · 已完成 P0，进入 P1）

- **本轮性质**：Android **0.1.1**（`versionCode` 1 → 2 / `versionName` 0.1.0 → 0.1.1）；执行唯一基线 =
  `ANDROID-0.1.1-TASKBOOK.md` **v4**（v4.1 仅含开工前决策层确认的白名单修正与澄清记录）。**iOS 本轮冻结、Web 不动**，
  本轮**只做 Android**。基线 = Android 0.1.0（`dist/bookkeeper-0.1.0.apk`，commit 427db10 / 内容基线 8197656）。
- **首笔文档提交**：`9e25527` —— `ANDROID-0.1.1-TASKBOOK.md` 原文入库（不删不改），使执行基线可追溯；
  其后的 v4.1 修正（§4 白名单 + §10 变更记录）与本节一并提交，**未改任何已锁定的范围 / 验收 / 不做事项**。
- **开工前基线实测（本机真实执行，非引自历史记录）**：
  - **Android 0.1.0 全量单测 = 42 个测试类 / 198 tests / 0 failures / 0 errors / 4 skipped**，
    与任务书 §6 记录**逐项一致**。
    命令：`cd android && .\gradlew.bat :app:testDebugUnitTest --rerun-tasks --no-build-cache '-Pkotlin.compiler.execution.strategy=in-process'`
    （`JAVA_HOME=C:\Program Files\Java\jdk-17`、`GRADLE_USER_HOME=D:\Learn\bookkeeper\.gradle-home`）；
    日志：`evidence/android-0.1.1/baseline-0.1.0-tests.log`。
    4 个 skipped 已逐项核对（**均为既有可选 / 门控用例，非本轮删除**）：`LiveGatewayIntegrationTest` 2、
    `AskLiveEvalTest` 1、`ImportCrossEndTest` 1（`testdata` 门控）。
  - **`dist/bookkeeper-0.1.0.apk` 复算 SHA-256 = `53979D98A6C1551919C9EF14546C21997C20F97A7CFAA1E45C80D3391E222E13`**，
    与 `dist/apk-sha256.txt` 登记**逐字一致**（基线产物未被改动）。
  - 工具链复核：JDK 17.0.16（`C:\Program Files\Java\jdk-17`）在位；`adb` 可用但**当前无设备**；
    雷电模拟器 9 装在 `E:\leidian\LDPlayer9`（实例未启动，配置 1440×2560 / dpi 640 ≈ 360×640dp）→ P5 视觉取证可执行。
- **可复用性核查（"零 core 改动"是否成立）**：`ReportModels` 已提供 `expenseByCategory`（含 `sharePct`）与 12 月
  `trend`（逐月支出 / 收入分）→ 月报自绘饼图与趋势图**无需改 `core/**`**；`BudgetService.budgetProgress` 与
  `BudgetService.formatG`（internal）可直接复用；`PayMethod` 5 值契约枚举在 `core/model`，
  默认支付方式**无需扩展枚举**。
- **任务书与仓库现实的一致性**：**无实质冲突**（0.1.0 基线、测试计数、允许改动目录、`PayMethod` 契约、月报数据结构
  均与任务书一致）。开工前发现 **5 处需澄清项**，已由决策层 2026-09-17 逐条裁决：
  ① 浅色参考稿缺失页按现有设计体系推导；② 允许新增 `data/prefs/LocalPrefs.kt`（并同步修正 §4 白名单）；
  ③ AI 记账页既有「查账」按钮**删除**（查账统一迁至流水页右上角）；④ 首页「本月支出」拆为**独立显隐模块**；
  ⑤ `ANDROID-0.1.1-TASKBOOK.md` 立即作为首笔文档提交入库。**其余按 v4 默认执行**。
- **参考稿核查**：工作区 3 个 PNG 中 `19_52_05` 与 `19_52_20` **字节完全相同**（SHA-256 一致），实际只有
  **深色 8 屏合图 1 张** + **「我的」浅色 2 屏 1 张**；**浅色 8 屏合图缺失**，按决策 ① 以任务书 §3 设计语言推导。
- **环境风险（已解决，非项目缺陷）**：本机空闲内存约 2.8GB，首次按默认参数跑测试时 **Kotlin 守护进程连接被重置**
  （`DaemonCrashedException`，构建中断）；改用 `-Pkotlin.compiler.execution.strategy=in-process` 后**稳定通过**
  （2 分 30 秒）。另：PowerShell 直接传 `-D…=` / `-P…=` 会被 `gradlew.bat` 参数解析拆断，**必须用单引号包裹**。
- **阶段计划（P0–P5）**：**P0 开工核查与基线（本节，已完成）**；P1 本机偏好 + 底部导航改「我的」+「我的」8 条目 +
  新页声明 + 版本号；P2 入口收敛（导入唯一入口 / 隐私与安全收敛 / API Key 迁「设置 → AI 设置」/ 流水页右上角查账）；
  P3 首页完整重构（4 模块显隐 + 移除 AI 卡片 + 全局语义色体系）；P4 其余页面 UI 2.0（含月报自绘饼图与趋势图）；
  P5 取证交付（全量测试 / 浅深截图 / `aapt` badging / Release APK + SHA-256 / 文档收尾 / 冻结资产校验）。
  每阶段结束**先跑对应测试再记录**，不提前标记完成。
- **未做（如实）**：**尚未开始 0.1.1 编码**（P0 只做核查、文档与证据目录）；未改 `core/**`、`data/db/**`、
  `data/prefs/DraftStore.kt`、Web、iOS、冻结材料；未提交前任遗留的 `BLOCKED.md` / `Reviewer.md` 工作区改动，
  也未提交仓库根目录未跟踪的图标设计稿 / 调研文档（均非本轮产物）。

#### Android 0.1.1 · P1 本机偏好 + 「我的」及二级页面 + 底部导航 + 版本号（2026-09-18 · 已完成，待 Reviewer 复核）

**范围**（决策层 2026-09-18 指令：P1 先做本机偏好、我的及其二级页面、底部导航、版本号与对应单测；
**不提前做 P3/P4 的大规模 UI 视觉重构**）：

- **本机偏好层（新增 `data/prefs/LocalPrefs.kt`，v4.1 白名单内唯一新增 prefs 文件）**：4 类偏好 ——
  外观（system/light/dark，非法值忽略）、首页模块显隐（4 个模块，默认全开，未知模块名忽略）、
  本地昵称（trim + 空输入回落 `Bookkeeper`）、默认支付方式（**只存契约固定集 `PayMethod` 的 wire**；
  值非法 / 未设置 → 现金）。全部只写本机 SharedPreferences，不进账本、不进导出、不上传、不参与业务计算。
  `DraftStore.kt` 零改动。
- **底部导航（决策 3 / 4）**：第 5 项 `home_nav_import`「导入账单」→ **`home_nav_profile`「我的」**
  （新图标 `ic_nav_profile`），其余 4 项与「记」中心按钮行为不变；`nav_import_label` 停用并删除；
  `HomeActivity` 点击落地页改为 `ProfileActivity`。
- **「我的」`ProfileActivity`（决策 5 / 22，§8-Q10 / Q12）**：顶部身份区（**默认头像**（新 `ic_avatar_default`，
  不可自定义、无选图入口）+ 本地昵称 + 品牌说明 + 本机账本行）+ **余额卡**（当前余额 / 本月已花 / 剩余 /
  调整余额；数据源与方法同首页：`BalanceService` + `BudgetService.budgetProgress`，调整沿用 §8-Q9 的
  `AlertDialog` + 输入框，不做自定义数字键盘）+ **8 个条目**（账号·个人信息 / 设置 / 导入·导出 / 隐私与安全 /
  权限管理 / 帮助与反馈 / 版本更新 / 关于）+ **底部静态说明卡**（§8-Q12：不可点、无箭头）。
- **账号 / 个人信息 `ProfileAccountActivity`（决策 22）**：默认头像（只读）+ 昵称可改（即时生效、持久化、
  空输入回落默认值）+ 本机账本信息（交易笔数 / 叶子类目数）+ 数据只存本机说明；**无任何登录 / 注册 / 账号字样**；
  §8-Q11「个人偏好」按口径**不实现**。
- **设置 `SettingsActivity`（决策 6 / 23 / 25，4 组齐备）**：①外观三选一（`AppCompatDelegate` +
  既有 `DayNight` 机制，**切换即时生效并持久化**；`BookkeeperApp.onCreate` 启动时按本机偏好应用）；
  ②记账设置「**默认支付方式**」（契约固定集下拉，默认现金，落 `LocalPrefs`）；③AI 设置（接入模式只读 +
  **API Key 唯一落点**：输入 / 保存 / 删除，掩码展示，不显示完整 Key）；④首页显示内容（入口 + 「已显示 x/4」）。
- **首页显示内容 `HomeModulesActivity`（决策 7 / 20）**：4 个模块（当前余额 / 本月支出 / 预算进度 / 近期流水）
  独立开关，默认全开、持久化、允许全部关闭（给出统一空态说明）。**只做显隐**，不做排序 / 尺寸 / 模板。
  （首页按这 4 个开关渲染属 **P3**，本轮只落偏好与设置页；首页当前仍为 Home V1 结构。）
- **导入 / 导出 `ImportExportActivity`（决策 4 / 24）**：**导入账单的唯一入口**（→ `ImportActivity`）+
  导出账本到文件 + 从文件恢复（合并）。导出 / 恢复**代码自 `SecurityActivity` 原样迁入**（逻辑零改动：
  只有用户点击才产生文件、恢复先确认再合并、失败不改动原账本）。
- **隐私与安全 `SecurityActivity` 收敛（决策 24 / 25）**：删除导出 / 恢复入口与 API Key 全部控件，
  只保留隐私边界与数据发送说明、生物识别锁（Stage 6.7 逻辑零改动）、门禁计数（只读）、AI 接入模式只读说明；
  页面用文案指引新落点（「我的 → 导入 / 导出」/「设置 → AI 设置」）。
- **权限管理 / 帮助与反馈 / 版本更新 / 关于 `InfoPageActivity`（§8-Q8 / Q13、决策 22）**：四页共用
  「页头 + 内容容器」布局、正文各自独立：权限管理只读列 `INTERNET` / `USE_FINGERPRINT` / `USE_BIOMETRIC` +
  文件访问走系统选择器（不申请存储权限）+ 锁状态；帮助与反馈=使用要点 + **内测反馈渠道占位常量**（本轮不接后端）；
  版本更新只显示 versionName / versionCode / 构建变体，**不显示「已是最新」**；关于=品牌 + 依赖与开源许可 +
  隐私声明 / 版本信息入口。
- **版本号（§5-18）**：`versionCode 1 → 2`、`versionName 0.1.0 → 0.1.1`（`app/build.gradle.kts` 仅这 2 处）；
  Manifest **仅新增 6 个 Activity 声明**（全部 `exported=false`，launcher 仍为 `HomeActivity`）。

**测试（本机真实执行，`--rerun-tasks --no-build-cache`）**：

- **Android 全量 = 48 个测试类 / 221 tests / 0 failures / 0 errors / 4 skipped**（基线 42 类 / 198 / 0 / 0 / 4 →
  **+6 类 / +23 用例，无下降、无删除、无放宽断言**）。日志：`evidence/android-0.1.1/tests-0.1.1-p1.log`。
- 新增用例（Robolectric，沿用既有 `ui/` 风格）：`LocalPrefsTest` 6（默认值 / 三选一非法值忽略 / 模块独立持久化 +
  未知模块忽略 / 昵称 trim 与空回落 / 默认支付方式非法回落现金 / clear）；`ProfileUiTest` 5（8 条目逐一跳转 +
  信息页 kind 传参 / 头像默认且不可点且「我的」无输入框 / 底部说明卡静态 / 昵称来自本机偏好）；
  `ProfileAccountUiTest` 2（昵称改→重建仍生效→空回落；**导出文件不含昵称与本机偏好键**）；
  `SettingsUiTest` 5（外观三选一即时生效 + 持久化落盘 / 默认支付方式只影响手动记账**新建**初始选中项且
  编辑按原值回填 / **API Key 落点在设置**且掩码不泄全量 / 模式 A 隐藏 Key 输入 / 首页显示内容入口与「已显示 2/4」）；
  `HomeModulesUiTest` 4（默认全开 / 开关持久化且重建后仍生效 / 全部关闭给出统一空态说明 /
  **显隐前后账本指纹完全一致**（笔数 + 每笔金额·日期·支付方式 + 余额））；
  `ImportExportUiTest` 5（导入唯一入口 → `ImportActivity` / 导出仅点击后产文件 / 恢复先确认再合并 /
  取消不写入 / 失败不改动账本）。
- **既有用例按新架构更新（迁移而非放宽）**：`SecurityUiTest` 由 8 → 4 条 —— 4 条导出 / 恢复用例**平移到**
  `ImportExportUiTest`，2 条 API Key 用例**平移到** `SettingsUiTest`，并新增 2 条断言
  「隐私与安全页**不存在**任何输入框与导出 / 恢复按钮」。`HomeV1Test` 按决策 3 / 4 更新导航第 5 项文案与跳转
  （并新增「不得再出现『导入账单』」断言），用例数不变。`DarkModeTest` 的深色断言由已删除的 Key 状态行
  改指同页保留的次级文字行；`NoLedgerLeakTest` 的「无用户操作不得产生导出文件」改在 `ImportExportActivity` 上验证。

**已知限制 / 如实标注**：

- 本轮 **P1 只做功能与信息层级**，未做视觉重构：行组件为「标题 + 副标题 + 右侧值 + 箭头」，
  图标 / 卡片化 / 字号字阶 / 图表等 UI 2.0 内容按计划留到 **P3（首页）/ P4（其余页面）**。
- 「我的」余额卡的「本月已花 / 剩余」取自 `BudgetService`（**未设置总预算时显示 `—` / 「未设置预算」**，
  不做推算）；首页 P3 的「本月支出」独立模块将取 `ReportService` 当月支出合计并与本卡同口径复核。
- 导入入口收敛**只完成了一半**：「我的 → 导入 / 导出」已是唯一入口，但**流水页既有「导入」入口与 AI 记账页
  的 导入 / 月报 / 预算 / 数据 / 查账 跳转仍待 P2 删除**；流水页右上角「查账」入口同属 P2。
- 四张信息页共用 `activity_info_page.xml`（页头 + 内容容器），正文各自实现（不影响 §3.2 的"每页可达 + 内容不占位"）；
  如 Reviewer 要求逐页独立布局，可在 P4 视觉重构时拆分。
- 本机环境：空闲内存偏低，Gradle 测试命令固定加 `-Pkotlin.compiler.execution.strategy=in-process`
  与 `-Dorg.gradle.jvmargs=-Xmx1536m -Dfile.encoding=UTF-8`（PowerShell 下 `-D`/`-P` 必须单引号包裹）。

**未做（如实）**：未改 `core/**`（记账 / AI / 预算 / 月报 / 流水 / 导入 / 导出恢复 / 锁）、`data/db/**`、
`DraftStore.kt`、冻结资产、Web、iOS；未做自动记账 / 通知监听 / 支付捕获 / 待确认账单 / 登录注册 / 流水搜索；
未新增任何依赖（只用到既有 AppCompat / AndroidX）；未动 P2 范围（流水页与 AI 页入口收敛）。

**Reviewer 结论（2026-09-18）**：**Conditional Pass**。

- **无 P0 / P1**；功能与测试均通过。**原始测试事实不变**：**48 个测试类 / 221 tests / 0 failures / 0 errors / 4 skipped**（与本节上文记录一致，未因复核改数字）。
- **唯一 P2-1**：`BookkeeperApp.kt` 中「按本机外观偏好调用 `AppearanceSupport.apply`」的 **2 行启动接线越出任务书 v4.1 的允许改动范围**（属实现落地所需的最小接线，非新增功能）。

**P2-1 处置（决策层裁决 2026-09-18）**：**追认该 2 行、不回退代码**。

- 以任务书 **v4.2** 把 `BookkeeperApp.kt` **补登记进 §4 允许改动范围**，并限定为「**仅允许本轮已有的外观偏好启动应用接线，共 2 行；不得借此扩大修改范围**」，同时在 §10 变更记录登记追认事实与原因。
- **未修改 `BookkeeperApp.kt` 现有 2 行**，未新增功能，未改动其他代码与既有锁定口径。
- **结论：P2-1 关闭 ⇒ P1 正式关闭**（交付内容与本节上文一致，未回退、未重写）。

#### Android 0.1.1 · P2 入口收敛（2026-09-18 · 已完成，待 Reviewer 复核）

**范围**（任务书 v4.2 决策 18 / 24 / 25 与 v4.1②③；P2 只做入口收敛，**不提前做首页与全局 UI 2.0**）：

- **流水页删导入（决策 24）**：`activity_ledger_list.xml` 删除既有「导入」按钮（`list_import`）与
  `LedgerListActivity` 中对应跳转；本页不再提供任何导入入口。
- **流水页右上角新增「查账」入口（决策 18）**：标题行改为「标题 + 右上角查账 chip」（新 id `list_ask`，
  复用既有 `bg_chip` 与语义色，无硬编码色值）→ 点击进 `AskActivity`；**因流水搜索本轮不做（决策 21），
  该位置只承载查账**，未加搜索框。
- **AI 记账页入口收敛（决策 18 / 24 + v4.1②）**：`activity_ai_entry.xml` 删除
  `ai_nav_import`（导入）、`ai_nav_report`（月报）、`ai_nav_budget`（预算）、`ai_nav_security`（数据）、
  `ai_nav_ask`（查账）**五个**入口及其整行按钮阵，并同步删除 `AiEntryActivity` 中五处跳转接线；
  **保留**「手动记账」（`ai_manual`）、「流水」（`ai_nav_ledger`）与既有 **AI 候选确认链路**
  （`ai_submit` / `ai_candidates` / `ai_confirm`，行为零改动）。
- **导入唯一入口保持（决策 4 / 24）**：「我的 → 导入 / 导出 → 导入账单」仍是 App 内唯一导入入口；
  底部导航（月报｜流水｜记｜预算｜我的）、AI 记账页、流水页**均不提供导入**（本阶段删除了最后两处）。
- **隐私与安全定位不变（决策 25）**：`SecurityActivity` **未做任何改动**，仍只承载隐私边界与数据发送说明、
  生物识别锁、门禁计数（只读）、AI 接入模式只读说明；**未恢复导入 / 导出 / 恢复 / API Key**。
- **顺带清理（与入口删除同口径，非新功能）**：删除随入口一并失效、已无任何引用的 3 个文案
  `list_import`、`nav_import`、`nav_security`（与 P1 删除 `nav_import_label` 同一口径；grep 确认删除前
  仅被自身定义引用）。**未删除**仍被底部导航使用的 `nav_report` / `nav_budget` 等文案。

**测试（本机真实执行，`--rerun-tasks --no-build-cache`）**：

- **Android 全量 = 48 个测试类 / 223 tests / 0 failures / 0 errors / 4 skipped**（P1 = 221 → **+2 用例**，
  无下降、无删除、无放宽断言）。日志：`evidence/android-0.1.1/tests-0.1.1-p2.log`。
- 新增用例：`LedgerUiTest.listDropsImportEntryAndAskChipOpensAskPage`（流水页**不存在**「导入」文案 +
  右上角存在「查账」入口 + 点击进 `AskActivity`，用例 5→6）；
  `AiEntryActivityTest.aiPageKeepsManualAndLedgerEntriesAndDropsTheRest`（保留「手动选类目」「流水」「确认记账」+
  **不存在** 导入 / 月报 / 预算 / 数据 / 查账 五个入口 + 「流水」入口跳 `LedgerListActivity`，用例 4→5）。
- 既有用例加强（用例数不变）：`SecurityUiTest.exportRestoreAndApiKeyEntriesAreGone` 增加
  「隐私与安全页不得出现导入入口」断言（与既有「无输入框、无导出 / 恢复按钮」并列）。
- 导入唯一入口的正面用例沿用 P1 的 `ImportExportUiTest.importRowIsTheOnlyImportEntryAndOpensImportPage`
  （「我的 → 导入 / 导出 → 导入账单」→ `ImportActivity`）。

**已知限制 / 如实标注**：

- 本轮**只做入口收敛，不做视觉重构**：查账入口用既有 `bg_chip` chip 呈现，卡片化 / 字号字阶等 UI 2.0 视觉
  仍留到 **P4**；首页与全局 UI 2.0 按指令**未动**。
- 流水页的「新增」（`list_add`）入口**保留**——P2 范围只要求删除「导入」入口，未新增流水搜索（决策 21）。
- AI 记账页的「个人余额 / 调整余额」区块与草稿恢复、模式 B 未配置 Key 的提示等**行为均未改动**。

**未做（如实）**：未改 `core/**`、`data/db/**`、`data/prefs/**`（含 `DraftStore.kt`）、冻结资产、Web、iOS；
未改 `SecurityActivity`；未新增 / 删除任何依赖；未做首页重构、月报自绘图表、全局 UI 2.0（属 P3 / P4）；
未触碰流水搜索、待确认账单、通知监听等不做事项。

#### Android 0.1.1 · P3 首页完整 UI 重构（2026-09-18 · 已完成，待 Reviewer 复核）

**范围**（任务书 v4.2 决策 7 / 8 / 20 / 21 与 v4.1③；决策层 2026-09-18 确认「按 4 个模块执行」）：

- 首页重构为 **4 个可独立显隐的模块**（与既有 `LocalPrefs.HOME_MODULES` 一一对应，**未新增第 5 个模块、未改设置页/LocalPrefs**）：
  ① **当前余额**（`BalanceService`）；② **本月支出**（`ReportService` 当月支出合计，独立口径）；
  ③ **预算模块**（升级为完整展示：本月预算 / 已花 / 还能花 / 使用率 + 进度条，**只读 `BudgetService`**）；
  ④ **近期流水**（`TransactionService.listTransactions(5)`，保留今天/昨天/日期分组）。
- 顶部品牌 + 月份 chip 保持不变（不属于可显隐模块）；**移除原「AI 账单小助手」卡片**（决策 20），AI 记账仍由底部中央「记」进入。
- **显隐真正生效**：`HomeActivity` 现在读取 `LocalPrefs`（P1 只落偏好、未接渲染），进入首页与从设置返回（`onResume`）即时生效；
  4 个模块**全部关闭**时显示统一空态提示（指引「我的 → 设置 → 首页显示内容」），底部导航保留，不会把用户困住。
- **预算模块状态**：未设置总预算 → 空态（「未设置预算」+ 已花 / 还能花「—」+ 空进度条），**不与「本月支出」混合推算**；
  超预算 → 剩余为负**不截断** + 使用率处明确显示「已超支 · x%」。
- 其它空态：余额未设置明说"未设置"；流水为空沿用既有空态文案；**数字全部来自既有服务层（本页零业务计算）**。
- 视觉：沿用 Home V1 语义色 token（绿色强调色 `primary` + `surface`/`surface_variant`/`outline`/`ink`/`muted`/`primary_container`，
  浅色与深色各一套），卡片化圆角 18dp、20dp 内边距、模块间 12dp 节奏；**布局无硬编码色值**；**未新增依赖、未新增 drawable**。

**测试（本机真实执行，`--rerun-tasks --no-build-cache`，连续两次）**：

- **Android 全量 = 49 个测试类 / 231 tests / 0 failures / 0 errors / 4 skipped**（P2 = 48 类 / 223 →
  **+1 类 / +8 用例**，无下降、无删除、无放宽断言）。日志：`evidence/android-0.1.1/tests-0.1.1-p3.log` 与
  `tests-0.1.1-p3-rerun.log`（**两次均通过**）。
- 新增 `ui/HomeP3Test`（8 条）：4 模块默认全开 / 逐个关闭互不影响 / 全关统一空态（含指引文案 + 导航仍可见）/
  **显隐前后账本指纹完全一致**（笔数 + 每笔金额·日期·支付方式 + 余额 + `ReportService` 支出 + `BudgetService` 预算项）/
  本月支出 = `ReportService` 当月支出合计且在未设预算时仍显示 / 预算模块数值与 `BudgetService.formatG` 一致 /
  超预算明确提示且剩余为负 / 首页**无** AI 卡片。
- `HomeV1Test`：原 `homeKeepsSingleLedgerEntryAndNoSeparateAskEntry` → `homeHasNoAiCardAndNoSeparateAskEntry`
  （删除 `home_ai_card` 点击断言，改为断言页面**不存在**「AI 账单小助手」），其余断言（月份 / 余额 / 预算空态 / 流水 /
  导航 / 深色取色）保持不变并继续通过；`DarkModeRenderTest` 重新生成 night 首页渲染图（首页 deep-night 视觉证据）。

**构建（P3 验证）**：`:app:clean :app:assembleRelease` 成功 → `app-release.apk`（2,963,212 字节），构建日志首行
`AI 模式 = user_key`；设备 `dumpsys` 复核 `versionName=0.1.1 / versionCode=2`。**产物未放入 `dist/`**（交付登记属 P5）。

**设备取证（雷电 Android 9 / API 28，1440×2560 @640dpi ≈ 360×640dp）**：`evidence/android-0.1.1/p3-home/`（10 张图 + 说明文档）
覆盖：浅色·深色 × 4 模块全开、近期流水模块、**全关统一空态**、**部分关闭组合**、**超预算**、**预算空态**、JVM night 渲染。
演示数据由**既有取证脚本** `evidence/stage6-6.8/home-v1/seed-demo-data.py` 注入（非真实用户数据）；超预算 / 预算空态
通过模拟器 `run-as` 改本机预算与偏好后取图，**取证后已恢复**（预算回到 300000、模块偏好回到全开）。

**本轮发现并修正的两处问题（如实登记）**：

1. **实现缺陷（已修）**：首页「本月支出」最初按月报默认值取值，而 `ReportService` 的 `month=null` 语义是"**最近已完成月**"，
   会把首页显示成上月支出。已改为**显式传当月 key**（`ReportService.monthKey(today.year, today.monthValue)`，
   部分月统计上界 = today）；`core/**` 未改动。
2. **既有用例抖动（已修，非 P3 功能问题）**：`SettingsUiTest.appearanceHasThreeOptionsAndPersistsWithImmediateEffect`
   在全量运行中偶发 `ViewRootImpl` 同步屏障异常（Robolectric 下"前台页面切换外观触发 AppCompat 重建"与窗口销毁的竞态；
   单独运行必过）。已把该用例改为**页面退到后台后切换外观**——仍验证「写入本机偏好 + 立即改变全局外观模式」契约，
   页面重建交给 AppCompat；修正后**全量测试连续两次通过**。

**已知限制 / 如实标注**：

- 截图使用 **debug 包**（`run-as` 注入演示数据所需）；release 构建另有日志，正式交付取证在 P5。
- 360×640dp 屏幕上第 4 个模块需滚动查看（内容高度所限，属正常滚动，非布局断裂）。
- 本轮是**首页**的 UI 2.0；其余页面 UI 2.0 属 P4，本轮未动任何 P4 页面。
- **与参考稿的差异（如实登记，待决策层裁决）**：P3 进行期间工作区新增了**浅色 8 屏参考稿**
  （`ChatGPT Image 2026年9月18日 16_16_40.png`，即 P0 记录中缺失的那张浅色稿）。该稿的首页把
  「本月已花 / 剩余」放在**绿色主色余额大卡**内、预算卡带分类进度明细；本实现按任务书 v4.1③
  把「本月支出」做成**独立模块**、余额模块保持 `surface` 卡片（绿色强调色由预算模块承担）。
  **结构以任务书为准**（§1.1 决策 16：参考稿仅作视觉方向依据、决策优先）；是否把余额模块改为绿色主色大卡
  属视觉调整，**本轮未擅自改动**，待决策层裁决后再做（也不影响本轮的 4 模块 / 显隐 / 口径验收）。

**未做（如实）**：未改 `core/**`、`data/db/**`、`data/prefs/**`（含 `LocalPrefs` 与「首页显示内容」设置页）、冻结资产、Web、iOS；
未改 AI 记账 / 手动记账 / 流水 / 月报 / 预算 / 导入 / 查账 / 我的 / 设置 / 隐私与安全 / 锁屏等页面；
未新增依赖或 drawable；未做拖拽排序 / 自定义尺寸 / 首页模板 / 流水搜索 / 待确认账单 / 通知监听。

#### Android 0.1.1 · P3 测试稳定性修复（2026-09-18 · 已完成，待 Reviewer 复核）

**性质**：**只修测试稳定性**，产品代码零改动（P3 Reviewer 复现的
`IllegalStateException: ... message queue synchronization barrier token ... already been removed`
→ `ViewRootImpl.unscheduleTraversals / dispatchDetachedFromWindow / WindowManagerGlobal.removeViewImmediate`）。

**根因判断（两项叠加）**：

1. `AppCompatDelegate.setDefaultNightMode(...)` 会遍历**所有存活 delegate** 并重建对应页面，而 AppCompat 的 delegate 表是
   **Robolectric 沙箱内的静态表**（按 `@Config` 复用 → **跨测试类共享**）。
2. `AskUiTest` 只调用 `activity.finish()`、**从未走真实销毁生命周期**（`pause → stop → destroy`）；`finish()` 不会让
   AppCompat 注销 delegate，于是同一沙箱残留 2 个"已结束"窗口。之后 `SettingsUiTest` 切换外观时，AppCompat 去"重建"这些
   已销毁窗口，命中 `ViewRootImpl` 同步屏障已被移除的竞态。
   复核方式：按类统计 `buildActivity(...).setup()` 与 `.destroy()` 的差值 → `AskUiTest` **+2（2 个未销毁）**，
   其余测试类均为 0 或负数（同一用例内多次 relaunch 后统一销毁）。

**修改的测试代码（只 2 个文件；断言未被弱化）**：

- `test/…/ui/AskUiTest.kt`（+17 行）：记录本类创建的 `ActivityController`，在 `@After` 真正执行 `pause().stop().destroy()`
  并 `idle()` 主线程；**7 条用例的语义与断言逐字未改**。
- `test/…/ui/SettingsUiTest.kt`（外观用例重构，+40/−13）：先断言**三个选项真实渲染**（含「跟随系统 / 浅色 / 深色」文案）
  且默认选中「跟随系统」；随后让该页面走完真实销毁生命周期，再通过**同一视图树上真实挂载的监听器**依次触发
  浅色 / 深色 / 跟随系统，逐项断言 `LocalPrefs` 落盘值 **与** `AppCompatDelegate.getDefaultNightMode()` 的即时变化；
  持久化通过**重新打开页面按已保存偏好选中**验证。**验证目标未变**（选项数量 / 选择 / 持久化 / 即时生效四项仍被真实验证，
  并新增选项文案断言），只是不再让 AppCompat 重建"存活页面"（该重建属框架职责、不属本页契约）。
- **未跳过 / 禁用 / 删除任何测试**：测试总数仍为 **231**（与修复前一致）。

**验收证据（`evidence/android-0.1.1/p3-stability/`，均为真实执行）**：

| 运行 | 范围 | 结果 |
|---|---|---|
| `settings-run1/2/3.log` | `:app:testDebugUnitTest --tests com.bookkeeper.app.ui.SettingsUiTest --rerun-tasks --no-build-cache` | **3/3 通过**，每次 `tests=5 / failures=0 / errors=0` |
| `full-run1/2/3.log` | `:app:clean :app:testDebugUnitTest --rerun-tasks --no-build-cache` | **3/3 通过**，每次 `classes=49 / tests=231 / failures=0 / errors=0 / skipped=4` |

说明：AGP 的 `test` 任务会同时执行 debug 与 release 两个变体（统计数字翻倍）；本仓库既有口径与任务书 §6 均以
`:app:testDebugUnitTest` 为全量单测命令，故按该命令执行（`clean` 已包含），逐次统计并保留日志。

**范围**：未改 `ui/**` / `res/**` / `AndroidManifest.xml` / `build.gradle.kts` / `core/**` / `data/**`（产品代码零改动）；
未改 P3 功能范围、未进入 P4；未新增依赖；未动 `BLOCKED.md` / `Reviewer.md`。

#### Android 0.1.1 · P4 其余页面 UI 2.0（2026-09-18 · 已完成，待 Reviewer 复核）

**范围**（任务书 §3.2 页面清单 + 决策 3 / 7 / 8 / 21；四张参考图分别用于 Light/Dark 方向、布局与组件组织、「我的」页）：

- **共享视觉基座**（先行冻结，供所有页面复用）：新增语义 token `primary_gradient_end` / `on_primary_muted` /
  `danger` / `danger_container` / `on_danger_container` / `field`（浅深各一套）；新增 drawable `bg_card_primary`（主色渐变英雄卡）、
  `bg_progress_overflow`（超支）、`bg_field`、`bg_button_primary/secondary`、`ic_settings`；新增 style `UiPageTitle/UiSectionTitle/UiCardTitle/UiCaption/UiValueLarge/UiValueMedium/UiRowTitle/UiRowSubtitle/UiRowValue/UiCard/UiHeroCard/UiProgressTrack/UiChip/UiPrimaryButton/UiSecondaryButton`。
- **首页**：当前余额升级为**主色渐变英雄卡**（卡内按模块开关显示「本月支出 / 预算剩余」摘要 + 保留调整余额入口）；
  「本月支出」独立模块（`ReportService` 当月合计 + 已设预算时的使用进度条与「¥支出 / ¥预算」）；预算模块（本月预算 / 已用 / 剩余 / 使用率 + 进度条 +
  **分类预算明细最多 3 行**，超支用 danger 与超支进度色）；最近交易 + 「全部流水」；4 个模块显隐与全关空态沿用 P3 口径；AI 卡片已移除。
- **月报**：新增「支出 / 预算使用进度条」（未设总预算整块隐藏、不推算；超支 danger + danger 进度色）；新增**自绘环形饼图 + 图例**
  与**自绘 12 个月收支柱状趋势**（`ui/PieChartView.kt`、`ui/TrendChartView.kt`，**零新增依赖**，仅 `Canvas`/`Paint`）；既有文本口径与 id 全部保留。
- **流水**：日期分组头（含当日小计）+ 行（类目图标 / 标题 / 一级类目·支付方式 / 金额）+ 右上角查账 chip；筛选区轻量化、列表去嵌套卡片、
  1dp 分隔线；分页 / 筛选 / 编辑 / 删除 / 新增 / 查账行为不变。
- **预算**：总预算卡（金额 + 已用% + 进度条 + 已支出/总预算）与分类预算行（已用/预算 + 百分比 + 进度条，超支 danger）；添加预算与 AI 建议的输入/校验/保存逻辑一行未改。
- **AI 记账（记）**：输入区与「解析」主按钮为视觉重点；场景 chips；**P4 修正：新增始终可见的「手动记账」次级入口**（`ai_manual_entry` → 既有 `ManualEntryActivity`，AI 仍是主操作，候选链路 `ai_manual`/`ai_confirm` 保留）。
- **我的**：身份区与余额合并为**主色英雄卡**（`on_primary` 系列 token，浅深可读）+ 8 条目 + 底部说明卡 + 右上角设置齿轮入口；昵称/头像/余额口径不变。
- 其它 P4 页面（设置 / 隐私与安全 / 权限管理 / 帮助与反馈 / 版本更新 / 关于 / 导入导出 / 手动记账 / 锁屏）在**同一基座**下完成视觉对齐（含输入框、按钮、卡片、锁屏图标等）。

**测试**：Android 全量 **54 个测试类 / 257 tests / 0 failures / 0 errors / 4 skipped**（P3 = 49 类 / 231 → **+5 类 / +26 用例**，无下降、无删除、无放宽）；
新增页面级用例与渲染用例（`LedgerP4UiTest`、`P4BudgetAiManualUiTest/RenderTest`、`P4ProfilePagesUiTest/RenderTest`）以及
**「记」页手动记账入口用例**（断言入口存在、点击进 `ManualEntryActivity`，且「解析 / 手动选类目 / 确认记账」仍在）；
`P4ProfilePagesUiTest` 的「硬编码色值」检查按项目既有 tint 约定（矢量图标 `#FF000000` + tint）修正为只校验非 tint 色值，未放宽其它断言。

**构建与证据**：`:app:assembleDebug` 成功（3,828,522 字节，`versionName 0.1.1 / versionCode 2`）；
真机（雷电 Android 9 / API 28，1440×2560@640dpi）**浅色 + 深色各 6 页截图**（首页 / 月报 / 流水 / 记 / 预算 / 我的）→
`evidence/android-0.1.1/p4/screens/`（含 README 与说明）。

**本轮修正（用户指出的回归）**：P4 改版后「记」页一度只剩 AI 记账，**手动记账入口丢失**；已在「解析」主按钮下方新增全宽次级按钮
「手动记账」（+ 说明「不用 AI，自己填金额、类目与日期」）指向既有 `ManualEntryActivity`，并补测试防回归；AI 仍保持最高视觉权重，
未新建业务流程、未改手动记账逻辑。

**未做 / 已知限制**：月报「支出/收入/总览」分段切换（参考图第二版）**未实现**——它需要新增筛选交互口径，超出「视觉重构」范围，
本轮保留既有月份输入 + 查看的交互；首页参考图的顶部「搜索」入口未实现（**流水搜索本轮不做**，决策 21）。分页/图表等交互均沿用既有业务口径。

#### Android 0.1.1 · P5 最终收口（2026-09-19 · 已完成，待 Reviewer 最终验收）

**最终测试**（`clean + :app:testDebugUnitTest --rerun-tasks --no-build-cache`，真实执行）：
**54 个测试类 / 257 tests / 0 failures / 0 errors / 4 skipped** —— 与 P4 一致，无删除 / 跳过 / 弱化；日志
`evidence/android-0.1.1/tests-0.1.1-final.log`。

**最终构建**：`:app:clean :app:assembleRelease` 成功（日志 `evidence/android-0.1.1/release-build-0.1.1-final.log`，
首行 `AI 模式 = user_key`）；交付产物 **`dist/bookkeeper-0.1.1.apk`（2,992,592 字节，SHA-256
`8BD0E5AA3C2570FD29F96FA7D624494D86AE487D1608A8557E0F4AF214DBBE19`）**，登记于 `dist/apk-sha256.txt` 新增的「Android 0.1.1」段。
`aapt dump badging` 全文 → `dist/apk-badging-0.1.1.txt`（副本 `evidence/android-0.1.1/badging-0.1.1.txt`）：
`versionName 0.1.1` / `versionCode 2` / minSdk 26 / targetSdk 34 / 自适应图标 `res/BW.xml`。

**冻结材料校验**：`python ios/tools/verify_frozen_assets.py` → **28 项通过 / 0 失败**（未触碰冻结资产 / 金标 / 基线）。

**交付证据**：`evidence/android-0.1.1/`（release-sha256-0.1.1.txt、badging-0.1.1.txt、tests-0.1.1-final.log、
release-build-0.1.1-final.log）+ P4 真机浅色/深色各 6 页截图 `evidence/android-0.1.1/p4/screens/`。

**未完成（如实登记）**：P5 计划补充的两张截图——「月报 12 月趋势完整可见」与「预算未设置态」——**未产出**：
收口时雷电模拟器已退出（`adb` 报 `device not found`），未再重启补拍。二者对应的功能与渲染已由自动化用例覆盖
（`ReportUiTest`、`P4BudgetAiManualRenderTest` 的 night/渲染用例、`P4BudgetAiManualUiTest` 的预算空态断言），
**不影响 P5 的测试 / 构建 / 交付物结论**；如 Reviewer 需要真机补充证据，可在下次模拟器可用时单独补拍。

**范围**：P5 只做测试 → 构建 → 证据 → 文档 → APK → SHA-256 → Git 收口；**未改任何产品代码 / 数据库 / 冻结资产**，
未进入自动记账、通知监听、无障碍、OCR、导入账单等后续方向。

**0.1.1 状态**：**P0 → P4 全部完成**，P5 收口完成，当前进入**最终交付状态**（待 Reviewer 最终验收）。

#### 🧊 Android 0.1.1 正式冻结（2026-09-19 · 决策层冻结指令，仅登记，未改任何代码 / 测试 / 数据库 / 资源 / 冻结资产 / UI）

**最终冻结基线**：

| 项 | 值 |
|---|---|
| 基线 commit | **`0915bd6`**（Android 0.1.1 P5 最终收口提交，`master`） |
| 版本 | `versionName` **0.1.1** ｜ `versionCode` **2** |
| 交付 APK | `dist/bookkeeper-0.1.1.apk`（2,992,592 字节） |
| SHA-256 | **`8BD0E5AA3C2570FD29F96FA7D624494D86AE487D1608A8557E0F4AF214DBBE19`** |

**冻结核验（本机实测）**：`0915bd6` 存在于 `master` 且为当前 HEAD 的祖先；`dist/bookkeeper-0.1.1.apk`
复算 SHA-256 = `8BD0E5AA…DBBE19`、大小 2,992,592 字节，**与冻结值逐字一致**。

**冻结约束（自本记录起生效）**：

1. `0915bd6` 为 Android 0.1.1 的**最终冻结基线**；
2. **不修改**产品代码、测试、数据库、资源、冻结资产、UI；
3. **不进入** UI Polish、自动记账及其他后续方向；
4. **不改写历史提交**（本记录为追加提交，基线提交内容不变）；
5. 保留既有 Reviewer / PROGRESS / BACKLOG 历史记录（只追加，不覆盖、不重写）。

**基线内容**：Android 0.1.1 的 **P0 → P5 全部完成**（「我的」与二级页面 · 本机偏好 4 类 · 全局 UI 2.0 · 首页完整重构与模块显隐 ·
导入唯一入口与 API Key 单一落点 · 流水页查账入口 · 月报自绘饼图与 12 月趋势 · 手动记账兜底入口保留），
最终测试 **54 类 / 257 tests / 0 failures / 0 errors / 4 skipped**，冻结材料校验 **28 通过 / 0 失败**。

## 注意 / 待办
- **规则与产品方向（第三轮真实数据 Review 确认，2026-09；REALDATA-REVIEW.md 为后续规则设计依据）**：
  ① 不继续扩充默认规则库（真实问题=平台聚合词过度匹配，非规则数量不足）；② 支付宝内部资金流过滤保持现状、不扩大；③「记住此商户」= 下一阶段产品候选：未命中→手动分类→**用户显式确认记住**→写 UserRule（不自动学习、不新增 Merchant 表），待裁决后实现；④ 平台聚合词（美团/京东/苏宁等）不改已冻结 1.3 基线，**判卷基线验收完成后**单独规则 Review（重点"减法"）；⑤ 商品说明/场景信息高价值，记为未来规则/AI 输入方向，当前不新增模型字段或复杂 NLP；⑥ 真实误判案例继续记录并按四类归档：规则可解决 / UserRule 可解决 / 应保持未分类 / 未来 AI 更适合。当前不新增 Merchant、confidence、ML 等机制。
- 阶段 1（任务 1.1-1.4）**开发指标完成（独立 Review：开发侧通过，可进入阶段 2）**；**人工用户验证门禁（《使用/验收指引》+ 反馈收集表 + 朋友试用）经领导裁决延期至 App 版本**，不阻塞阶段 2（本项标记「待后续补齐」）。
- **阶段 2（账单导入）✅ Final Acceptance 通过**（微信/支付宝解析各 100%、22 Batch、0 failure，见上文收口节）；**阶段 4（洞察提醒 + 问答查账）✅ 正式收口**（见上文收口节）；后续为阶段 5（预算与建议）。
- 内置规则库已扩充并**冻结为基线**（见任务 1.3）；不得以 samples/ 判卷样本为输入，冻结后不为提分修改。
- 后续：MVE 完成后按 PROGRESS 逐层推进阶段 2（账单导入：testdata 真实账单已备参考，格式要点见上）。
- `BLOCKED.md`：**有阻塞** —— iOS-0 前置：本机无 macOS / Xcode（见 `BLOCKED.md` 第 5 条与上文「iOS 阶段」）；
  Android 0.1.0 / Web 冻结侧无新增阻塞。

# Stage 6.5 · 预算 + 建议 证据（2026-09）

> 范围：仅 6.5。未做 6.6 及以后；**未新增依赖**；未修改 Stage 1-5 冻结材料与冻结口径；
> 未改 Stage 1-5 Web 实现（`app/services/budget.py` 哈希不变）；仅为 6.5 的 LLM 建议通道
> 在 Stage 6 网关文件上新增一个端点（`app/services/gateway.py`、`app/main.py`，属 6.2 已建立的网关，不属 Stage 1-5 冻结材料）。

## 一、交付内容

**Android（Native + SQLite）**

- `data/db/LedgerSchema`：schema **v3** 新增 `budgets` 表
  （`scope_type` ∈ {total, category}；`category_id` 外键 **ON DELETE SET NULL**；
  `amount_cents` 整数分；`UNIQUE(scope_type, category_id)` + `ix_budgets_category_id`），`1→3` 迁移可用。
- `data/db/LedgerDao`：`budgets()` / `findBudget()` / `insertBudget()` / `updateBudgetAmount()`
  （次序 `scope_type, created_at, id`，追加 `id` 只为确定性与展示稳定）。
- `core/budget/BudgetService`（口径严格对齐 Web `app/services/budget.py`）：
  - 设置：金额整数分且 **必须 > 0**（0/负/超两位小数一律拒绝，不静默舍入）；
    `total` 恒 `category_id=NULL` 且**服务层保证全局唯一**（同 scope 覆盖更新，不新增行）；
    `category` 只能是**现有 expense 一级类目**（叶子 / 收入一级 / 不存在 → 拒绝）。
  - 读取：`total` / `categories` / `orphans`；类目被删后记录保留、`category_id=NULL`、
    标记 `category_deleted=true`，只进 `orphans`。
  - 进度：窗口 = 当月 1 日..today；**只统计支出**；分类含其全部二级叶子；剩余可负；
    使用率 = 已支出÷预算×100（round 1 位，预算 ≤0 → 不可计算）；**超支 = 已支出严格大于预算**；
    `level` = over / near(使用率 ≥80% 且未超支) / normal；未设置不出现；orphan 不参与计算。
  - 建议：服务端确定性构造**聚合摘要**（月份/截至/剩余天数/总预算/超支优先+使用率降序 Top5）
    → 只把摘要文本送网关；返回只取文字；无预算 → `empty` 且**不调用 LLM**；失败 → `error`（不降级编建议）。
- `core/budget/GatewayAdviceClient` + `core/ai/HttpGatewayClient.budgetAdvice`
  （`/api/gateway/budget-advice`，固定 `X-Gateway-Token`、超时与错误码映射同 `suggest`）。
- `ui/BudgetActivity` + `res/layout/activity_budget.xml`：总预算/分类预算设置、当月进度
  （已支出/剩余/使用率/超支标记）、悬空预算“类目已删除”标记、建议按钮与建议文本；
  AI 首页新增「预算」入口；Manifest 注册。
  **UI 零计算**：金额与进度全部来自 `BudgetService`，UI 只做分→元文本与百分号格式化；
  金额输入复用冻结的 `AmountParser`（最多两位小数、必须 > 0）。

**服务器（AI Gateway，唯一职责是转发）**

- `gateway_budget_advice(summary_text, token, llm_call, settings)` + `POST /api/gateway/budget-advice`：
  固定 Token 鉴权、复用 Stage 3 `_AI_LIMITER` 限流、**不落库、不读账本、不接触 DeepSeek key**；
  只接收/转发摘要文本，只回建议文字；错误码（unauthorized / rate_limited / timeout /
  unavailable / gateway_unconfigured / llm_unconfigured / bad_response）与既有语义一致。

## 二、与 Web 基准的一致性（合成数据集 + Web 机器金标逐项）

金标：`tests/self/stage6_budget_export.py` **只读调用** Web 冻结实现生成
`android/app/src/test/resources/crossend/budget/golden_budget.json`
（SHA-256 `2C6DF129507CE935378D0E0519E74B578207D552F4FFFCBC97085AF2BFD81741`，
`_meta.web_source_sha256` 记录 budget.py/category.py/models.py 哈希；
其中 `app/services/budget.py` = `734cc8c6…cab735d`，与本机现值一致）。
金标**字节可复现**：连续重跑 3 次哈希完全相同（已剥离本地 UUID，跨端只比语义）。
today 固定 `2026-09-05`。

| 组 | 用例 | 覆盖 | 结果 |
|---|---|---|---|
| 设置（11） | `total_ok` / `category_top_ok` | 正常设置（total=1000 元、餐饮=5 元） | 逐项相等 |
| | `total_with_category` / `category_missing_arg` / `category_not_found` / `category_leaf_rejected` / `category_income_rejected` | total 带类目、缺类目、类目不存在、叶子类目、收入类目 → 全部拒绝 | 相等（同抛错、无残留行） |
| | `amount_zero` / `amount_negative` | 金额必须 > 0 | 相等（拒绝、0 行） |
| | `total_overwrite` / `category_overwrite` | 同 scope 覆盖更新（row_count 仍 = 1） | 逐项相等 |
| 悬空读取（1） | `orphan_case` | total + 餐饮 + 悬空 300 分 → total / categories / orphans 分组与 `category_deleted` | 逐项相等 |
| 进度（13） | `total_only` | 支出 1000、剩余 99000、使用率 1.0、normal（未来日期与上月不计） | 逐项相等 |
| | `category_meal_500` | 餐饮 400/500 → 剩余 100、80.0、near | 逐项相等 |
| | `category_taxi_over` | 交通 600/500 → over、剩余 −100、120.0 | 逐项相等 |
| | `category_exactly_used` | **恰好用满 400/400 → 不超支**（剩余 0、100.0、near） | 逐项相等 |
| | `over_by_one_cent` | **101/100 → 超支（+1 分边界）** | 逐项相等 |
| | `no_budget` | 未设置 → 全 None/空，不计算不预警 | 逐项相等 |
| | `total_and_categories` | 总预算与分类预算独立计算 | 逐项相等 |
| | `income_excluded` | 收入不参与支出预算 | 逐项相等 |
| | `only_category_no_total` | 只有分类预算时 total 为 null | 逐项相等 |
| | `no_spending_this_month` | 当月 0 支出 → 使用率 0.0、normal | 逐项相等 |
| | `partial_window_shifted` | today=2026-09-10 窗口上界随 today 移动（10999） | 逐项相等 |
| | `orphan_not_calculated` | 悬空预算只标记、不进 categories、不影响 total | 逐项相等 |
| | `total_counts_unbudgeted_categories` | 总预算含未设置预算的分类支出 | 逐项相等 |
| 建议（10） | `empty_no_budget` | 未设置预算 → `empty`，**LLM 调用数 0**、`summary_text=null` | 逐项相等 |
| | `ok_total_only` / `ok_category_only` / `ok_top5_over_first` | 摘要结构 + 摘要文本 + Top5（超支优先、使用率降序、第 6 项被截断） | 逐项相等 |
| | `sensitive_details_excluded` | 含“美团外卖订单号 …/楼下早餐摊”备注时，**实际发送的摘要文本不含任何明细**（逐字比对摘要文本） | 逐项相等 |
| | `error_unavailable` / `error_unconfigured` / `error_timeout` | 错误码原样透传、`advice=null`、不降级 | 逐项相等 |
| | `bad_empty_advice` / `bad_non_string` | 模型返回空白 / 非字符串 → `bad_response`，“模型返回无法解析建议” | 逐项相等 |

补充断言（Android 侧，非金标）：建议路径**不改交易、不改预算**（行数逐用例相等）；
无预算时 LLM 调用数为 0；使用率并列时 Android 采用确定性次序并重复运行结果一致。
DB 级语义：`UNIQUE(scope_type, category_id)` 拦截同类别重复设置；SQLite 的 UNIQUE 不约束 NULL
（多条 total / 多条悬空可共存，与 Web 实测一致），`total` 唯一由服务层 upsert 保证。

## 三、测试结果

- **Android 默认全量**：`95 tests / 0 failures / 0 errors / 3 skipped`
  （3 = 2 gateway live + 1 真实账单 gated，按设计默认跳过）。
  - 6.5 新增：`BudgetCrossEndTest` 7、`BudgetSchemaTest` 5、`BudgetUiTest` 9（共 21）。
  - 原始 XML：`evidence/stage6-6.5/test-results-default/`（24 个测试类）。
- **Web 基线**：`tests/self` **260 passed**（6.4 为 247；本次新增 13 条网关预算建议用例，无回归）。
- **构建**：`assembleDebug` 成功，`app-debug.apk` **3.42 MB**。
- **冻结材料零改动**：跨端校验边界登记的 15 个文件哈希 + 22 批 `STAGE2-PARSE-BLIND-*` 拼接哈希
  全部与 6.0 基线一致（本次逐项重算比对）；`app/services/budget.py` 哈希与金标 `_meta` 一致。
- **依赖零新增**：未新增任何 Android/服务端依赖（D10 白名单未变）。

## 四、复现方式

```bash
# 生成预算金标（只读调用 Web 冻结实现；预期输出 set: 11 progress: 13 advice: 10）
cd D:/Learn/bookkeeper && .venv/Scripts/python.exe tests/self/stage6_budget_export.py

# Web 基线
cd D:/Learn/bookkeeper && .venv/Scripts/python.exe -m pytest tests/self -q --no-header -p no:cacheprovider

# Android 默认全量（JDK 17）
cd D:/Learn/bookkeeper/android && JAVA_HOME='C:/Program Files/Java/jdk-17' ./gradlew :app:testDebugUnitTest --no-daemon --max-workers=1
```

## 五、口径说明（非阻塞，供 Reviewer / 领导确认）

1. **同 scope 预算列表顺序、建议 Top5 的并列次序，冻结口径未定义**。
   Web `get_budgets` 用 `ORDER BY scope_type, created_at`；created_at 并列时 SQLite 返回顺序不稳定
   （实测：同一夹具连跑 3 次，0.1% 并列类目的次序、甚至 Top5 第 5 名成员都会变）。
   处理：**不改 Web**；金标对同 scope 列表按「类目名升序、空名最后」归一，建议夹具改为使用率互不相同
   （生成器 `guard_no_tie_ordering` 遇并列即失败，防止把不可验证的断言写进金标）；
   Android 侧对并列补确定性次序（建议 = 超支优先 → 使用率降序 → 类目名升序）并由单测保证稳定。
   **冻结口径所定义的规则（超支优先、使用率降序、Top N、悬空不参与）仍逐项与 Web 一致**。
2. **发现并修复一处真实缺陷**：摘要文本里 0.3% 曾被 `BigDecimal(double)` 打成
   `0.29999999999999998889…%`（与 Web 的 `%g` 不一致）。改为最短十进制表示后再去尾零，
   金标摘要文本逐字相等。该缺陷仅影响发给 LLM 的文本可读性，不影响任何金额/判定。

## 六、已知限制

- 真机尚未执行（本机无设备/模拟器）；预算页与建议入口由 Robolectric 冒烟验证，真机证据按 6.8 补。
- 建议通道默认指向本机开发地址（`AiEntryDependencies.DEFAULT_BASE_URL`），内测前需切到已部署服务器。
- 6.6 及以后未开始；未引入账号/同步/语音；未新增依赖。

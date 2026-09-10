# Stage 6.6 · 自然语言查账 证据（2026-09）

> 范围：仅 6.6。未做 6.7 及以后；**未新增依赖**；未修改 Stage 1-5 冻结材料与冻结口径
> （`app/services/ask.py`、`tests/self/ask_eval_data.py` 哈希与基线一致，未被改动）；
> 仅为查账意图通道在 **Stage 6 网关**新增一个端点（`app/services/gateway.py`、`app/main.py`）。

## 一、交付内容

**Android（Native + SQLite）**

- `core/ask/AskService`（口径严格对齐 Web `app/services/ask.py`）：
  - 四态契约：`ok` / `clarify` / `unsupported` / `error`；
  - LLM 只给 `{intent, time_type}` 枚举；**本地确定性解析** N（阿拉伯/汉字/近一周）、
    日期端点（绝对日期、M月D日、昨天/前天/今天/现在）、起止范围（左端带「从/自」、
    右端支持「N日」与「现在/至今」）、指定月（绝对 YYYY-MM 与独立 M月，取 today 年）；
  - 本地解析与 LLM 时间类型**交叉校验**，不一致 → `clarify`；多时间表达/无法确定 → `clarify`；
  - 类目必须落回**当前冻结类目树**（一级取其全部叶子、叶子取自身；长名覆盖短名；
    方向冲突 / 多候选 / 无叶子 → `clarify`）；
  - 金额（整数分）与笔数只由本地数据库查询聚合产出（expense/income/balance/count）；
    本流程**不写库**。
- `core/ask/GatewayIntentClient` + `core/ai/HttpGatewayClient.askIntent`
  （`/api/gateway/ask-intent`，固定 `X-Gateway-Token`、超时与错误码映射；把网关的
  `llm_unconfigured/llm_unavailable` 归一到 Stage 3 通道语义 `unconfigured/unavailable`）。
- `ui/AskActivity` + `res/layout/activity_ask.xml`：输入问句 → 四态展示（状态 + 结果/澄清问题/
  不支持原因/错误码）；AI 首页新增「查账」入口；Manifest 注册。
  **UI 零计算**：金额与笔数直接来自服务层，页面只做分→元文本格式化与文案。

**服务器（AI Gateway，唯一职责是转发意图）**

- `gateway_ask_intent(text, token, llm_call, settings)` + `POST /api/gateway/ask-intent`：
  固定 Token 鉴权、复用 Stage 3 `_AI_LIMITER` 限流、**不落库不读账本**；
  **只透传 `intent` / `time_type`**——模型即使编出金额/日期/N/类目也被丢弃，枚举越界归一为 `null`
  （由 App 侧澄清，而不是猜）；错误码与既有语义一致。

## 二、与 Web 基准的一致性（冻结评测库 + Web 机器金标逐项）

金标：`tests/self/stage6_ask_export.py` **只读调用** Web 冻结实现生成
`android/app/src/test/resources/crossend/ask/golden_ask.json`
（SHA-256 `F0ACF2E77AA0B7E7F7FA53FC3A7A7AB7941631443457D9509BEB9B01D3D9EF12`；
`_meta` 记录 ask.py / ask_eval_data.py 哈希、冻结评测库数据、冻结判卷成绩）。
**字节可复现**：连续重跑 3 次哈希完全相同。today 固定 `2026-09-05`，LLM 用打桩枚举（不联网）。

| 组 | 用例 | 覆盖 | 结果 |
|---|---|---|---|
| 冻结 10 条主样本 | Q01–Q10 | 本月/上月支出、本月/上月收入、餐饮类目、近 7 天、指定月 2026-03、笔数、结余、预算问题（unsupported） | 逐项相等（金额/笔数/类目/期间/四态） |
| 冻结澄清正例 | Q11、Q12（4 种枚举） | 「从上次发工资到现在」不可本地确定 → 澄清；「这阵子」无论模型怎么答都澄清 | 逐项相等（全部 clarify） |
| 时间边界 | B01–B14 | 空文本（**不调 LLM**）、多时间表达、近 N 无数字、LLM 时间类型与本地冲突、汉字 N（近三天）、近一周、今天、绝对范围、**起止颠倒**、右端仅「N日」、右端「现在」、独立「3月」、指定当前月截到 today、两个指定月 | 逐项相等 |
| 类目边界 | B15–B20 | 叶子粒度（三餐 ≠ 餐饮）、方向冲突（工资问支出）、跨方向同名（红包礼金按收入方向）、多类目命中、**count+类目**、**balance+类目（可为负 −400）** | 逐项相等 |
| 意图/错误边界 | B21–B30 | 非法 intent、非法 time_type、time_type=unsupported、字段缺失、通道返回不可解析、unconfigured/unavailable/timeout/bad_response | 逐项相等（clarify / error + 错误码） |

补充断言（Android 侧）：金标自身在**冻结判卷口径**（`ask_eval_runner.judge`）下
**主样本 10/10、澄清正例 5/5**；金额/笔数与测试内独立聚合结果相等（数字来自本地查询，
不是模型生成）；问句**原样**送意图通道（不含任何账本内容）；跑完全部用例后账本行数不变（只读）。

## 三、真实模型链路评测（App → 本机服务器 → DeepSeek）

- 用例：`AskLiveEvalTest`（默认跳过，`-Dgateway.live=true` 时执行），与 Web
  `tests/self/ask_eval_runner.py` 同口径：意图来自**真实 DeepSeek**，数字仍由本地解析与查询产生。
- 实测（2026-09-10，本机 uvicorn + 真实 DeepSeek + 固定 Token）：

| 样本 | 问句 | 结果 | 判定 |
|---|---|---|---|
| Q01 | 这个月花了多少钱 | ok / expense_total / 1000 分 | PASS |
| Q02 | 上个月支出了多少 | ok / expense_total / 2500 分 | PASS |
| Q03 | 本月收入多少 | ok / income_total / 80000 分 | PASS |
| Q04 | 上个月收入是多少 | ok / income_total / 500000 分 | PASS |
| Q05 | 这个月餐饮花了多少 | ok / expense_total / 400 分（类目 餐饮） | PASS |
| Q06 | 近 7 天支出多少 | ok / expense_total / 1000 分 | PASS |
| Q07 | 2026-03 月支出合计 | ok / expense_total / 400 分 | PASS |
| Q08 | 这个月共记了几笔账 | ok / count / 4 笔 | PASS |
| Q09 | 这个月结余多少 | ok / balance / 79000 分 | PASS |
| Q10 | 我预算还剩多少 | unsupported | PASS |
| Q11 | 从上次发工资到现在花了多少 | clarify | PASS |
| Q12 | 这阵子开销多少 | clarify | PASS |

汇总：**main=10/10，clarify=2/2**（原始记录见
`evidence/stage6-6.6/test-results-live/TEST-com.bookkeeper.app.ask.AskLiveEvalTest.xml`，
其中 `<system-out>` 保留逐条 LIVE 明细）。

- 网关直连校验：有效 Token → `{"ok":true,"intent":"expense_total","time_type":"this_month"}`；
  错误 Token → HTTP 401（`unauthorized`）。

## 四、测试结果

- **Android 默认全量**：`110 tests / 0 failures / 0 errors / 4 skipped`
  （4 = 2 gateway live + 1 真实账单 gated + 1 查账 live 评测，按设计默认跳过）。
  - 6.6 新增：`AskCrossEndTest` 7、`AskUiTest` 7、`AskLiveEvalTest` 1（默认跳过）。
  - 原始 XML：`evidence/stage6-6.6/test-results-default/`（27 个测试类）。
- **Web 基线**：`tests/self` **275 passed**（6.5 为 260；本次新增 15 条网关查账意图用例，无回归）。
- **构建**：`assembleDebug` 成功，`app-debug.apk` **3.43 MB**。
- **冻结材料零改动**：跨端校验边界登记的 15 个文件哈希 + 22 批 `STAGE2-PARSE-BLIND-*` 拼接哈希
  与 6.0 基线逐项一致；`app/services/ask.py` 与 `tests/self/ask_eval_data.py` 未被改动。
- **依赖零新增**：未新增任何 Android/服务端依赖（D10 白名单未变）。

## 五、复现方式

生成金标（只读调用 Web 冻结实现；预期 45 用例、frozen_eval 10/10 与 5/5）：

`cd D:/Learn/bookkeeper && .venv/Scripts/python.exe tests/self/stage6_ask_export.py`

Web 基线（预期 275 passed）：

`cd D:/Learn/bookkeeper && .venv/Scripts/python.exe -m pytest tests/self -q --no-header -p no:cacheprovider`

Android 默认全量（JDK 17；预期 110/0/0/4）：

`cd D:/Learn/bookkeeper/android && JAVA_HOME='C:/Program Files/Java/jdk-17' ./gradlew :app:testDebugUnitTest --no-daemon --max-workers=1`

真实模型链路评测（需先启动服务器并设置 `GATEWAY_TOKEN`）：

`cd D:/Learn/bookkeeper/android && ./gradlew :app:testDebugUnitTest --tests "*AskLiveEvalTest" -Dgateway.live=true -Dgateway.baseUrl=http://127.0.0.1:8012 -Dgateway.token=<token>`

## 六、已知限制

- 真机尚未执行（本机无设备/模拟器）；查账页由 Robolectric 冒烟验证，真机证据按 6.8 补。
- 查账页默认指向本机开发地址（`AiEntryDependencies.DEFAULT_BASE_URL`），内测前需切到已部署服务器。
- 非法月份（如「13月」）：Web 在此输入上会抛异常（**冻结口径未定义该行为**），
  App 选择澄清而不是崩溃（Android 侧单测覆盖）；其余输入口径与 Web 逐项一致。
- 6.7 及以后未开始；未引入账号/同步/语音；未新增依赖。

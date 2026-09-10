# Stage 6.2 · AI 记账入口 证据（2026-09）

> 范围：仅 6.2（文字输入 → 本地确定性解析 + Gateway → DeepSeek → 用户确认/入账）。
> 未做：语音、账号/同步、其他输入方式、额外 AI 能力；未修改 Stage 1-5 冻结口径与冻结材料；未新增依赖。

## 一、交付内容

**服务器侧（AI Gateway，D5 + Q1 方案 A）**

- 新增 `app/services/gateway.py`：Token 校验、按 kind 注入冻结类目 scope、调用 LLM、
  **只透传** `direction/merchant/scene/suggestions`（金额/日期字段一律丢弃）、不读不写数据库。
- 新增路由 `POST /api/gateway/suggest`（`app/main.py`）：Header `X-Gateway-Token`；
  复用 Stage 3 同一限流器；错误码 → HTTP 状态（401/429/503/504/502）；不落库、不接收账本数据。
- 服务器自测 `tests/self/test_gateway.py`（20 例）：Token 缺失/错误/未配置、kind/文本校验、
  scope 按 kind 注入、金额/日期丢弃、建议清洗与上限、LLM 错误码映射、状态映射、无 DB session 依赖。

**Android 侧（AI-first 文字入口）**

- `ui/AiEntryActivity`（首页 launcher）：文字输入 → 解析 → 三态卡片 → 确认入账；草稿恢复提示；
  手动选类目兜底；DB/网络在工作线程执行。
- `core/ai/`：`AiEntryController`（本地金额/日期解析 → 本地方向启发 → 规则优先 → Gateway → 候选本地校验 → 确认 → 确定性入账）、
  `HttpGatewayClient`（`HttpURLConnection`，固定 Token 头，超时/401/429/坏响应映射）、
  `DirectionDetector`（对齐 Web `detect_direction`）。
- `core/transaction/TransactionService`：确认后经确定性核心入账（金额 >0、叶子/kind 校验、未选类目落方向兜底）。
- `data/prefs/SharedPreferencesDraftStore`：离线/网关失败不丢草稿。

## 二、真实端到端证据（本机 Gateway → 真实 DeepSeek）

启动方式：`GATEWAY_TOKEN=<token>` + `uvicorn app.main:app --host 127.0.0.1 --port 8012`（项目 venv）。

`evidence/stage6-6.2/gateway-live-check.txt`（SHA-256 `18A5A064E1C0A780A492D9C6232A0674A38782D4C4E5D1F5CEF035CA28B885DB`）：

```
no token    -> HTTP 401 {"ok": false, "error_code": "unauthorized", "error": "Gateway Token 无效"}
wrong token -> HTTP 401 {"ok": false, "error_code": "unauthorized", "error": "Gateway Token 无效"}
valid token -> HTTP 200 {"ok": true, "direction": "expense", "merchant": "学校门口便利店", "scene": "在学校门口便利店买水", "suggestions": ["餐饮·零食饮料"]}
no amount/date in response: True
```

- 缺失/错误 Token → **401**（未触达 LLM）；有效 Token → **200**（真实 DeepSeek 返回理解结果）；
  **响应不含 amount/date**（金额/日期只由 App 本地解析）。
- 真实调用次数：本次证据共 **1 次**有效 LLM 调用（另 1 次为 App 客户端 live 用例）。

## 三、Android 测试证据

**默认全量**（`./gradlew :app:testDebugUnitTest`，27/27 tasks executed，无缓存）：
**50 tests / 0 failures / 0 errors / 2 skipped**（2 个 live 用例按设计默认跳过）。

| 测试套件 | tests | failures | errors | skipped | XML SHA-256 |
|---|---|---|---|---|---|
| `ai.AiEntryActivityTest` | 3 | 0 | 0 | 0 | `8de54dc5fa783b48071cd5ca4f4887f96a03f87c60f9a0325d3f2627daa009f5` |
| `ai.AiEntryControllerTest` | 13 | 0 | 0 | 0 | `fce1488c0f82a95852abe8e884a8aa082070d138f4daa67008602c49f35243ca` |
| `ai.HttpGatewayClientTest` | 6 | 0 | 0 | 0 | `63e6d2e12357e141fe2cc845917cff62f3bbc0c5d29f4606248907d65e774069` |
| `ai.LiveGatewayIntegrationTest` | 2 | 0 | 0 | 2 | `1cd3a5646b0983b8a7fb556af21aa229bbe54d201b40a991e4673a29d8507216` |
| 其余 11 个套件（6.0/6.1 回归） | 26 | 0 | 0 | 0 | 见 `evidence/stage6-6.2/test-results-default/` |
| **合计** | **50** | **0** | **0** | **2** | — |

**真实网关 live 用例**（`-Dgateway.live=true`，指向本机 8012 网关，真实 DeepSeek）：
**2 tests / 0 failures / 0 errors / 0 skipped**
（`liveGatewayReturnsSuggestionsForExpenseText`、`liveGatewayRejectsWrongToken`）
→ `evidence/stage6-6.2/test-results-live/TEST-com.bookkeeper.app.ai.LiveGatewayIntegrationTest.xml`
（SHA-256 `8dc9f9b5b92f34b09a399537ee67e1b4d4baa09043c9863ba24019ed6ce414c7`）。

**服务器自测**：`tests/self` **247 passed**（227 基线 + 20 新增 gateway 用例）。

**构建**：`assembleDebug` 成功，`app-debug.apk` **3.38 MB**。

## 四、覆盖的 6.2 重点测试项

| 重点项 | 证据 |
|---|---|
| 金额/日期仍由本地确定性解析 | `AiEntryControllerTest.amountAndDateComeFromLocalParsers`；网关响应结构不含金额/日期 |
| LLM 返回异常/超时/不可用/非预期 | `AiEntryControllerTest.gatewayFailuresReturnErrorAndKeepDraft`、`ruleMissCallsGatewayAndDropsInvalidSuggestions`；`HttpGatewayClientTest.maps*` |
| success / confirm / error 三态 | `AiEntryControllerTest` 全套 + `AiEntryActivityTest` |
| 确认后正确写入本地数据库 | `AiEntryControllerTest.confirm*`（builtin_rule/manual/unclassified）+ `AiEntryActivityTest.parsesThenConfirmsAndWritesToLocalDatabase` |
| 离线与网关失败不丢输入 | `AiEntryControllerTest.gatewayFailuresReturnErrorAndKeepDraft`、`AiEntryActivityTest.gatewayFailureKeepsDraftAndAllowsManualCategory`、`restoresDraftOnLaunch` |
| 固定 Token 鉴权生效 | 服务器 401/200 实测（§二）+ `HttpGatewayClientTest.sendsFixedTokenAndOnlyTextKind` + `LiveGatewayIntegrationTest.liveGatewayRejectsWrongToken` |
| confirm 卡片 ≤2 步 / 不猜分类 | 选择候选（或未分类/手动选类目）→ 确认记账；未选类目时确认按钮不可用；非法候选丢弃 |

## 五、复现方式

```bash
# 1) 启动本地网关（复用项目 venv；GATEWAY_TOKEN 与 App 内置值一致）
cd D:/Learn/bookkeeper
GATEWAY_TOKEN=dev-gateway-token-2026 .venv/Scripts/python.exe -m uvicorn app.main:app --host 127.0.0.1 --port 8012

# 2) 默认全量单测（无需网关）
cd android
JAVA_HOME='C:/Program Files/Java/jdk-17' ./gradlew :app:testDebugUnitTest --no-daemon --max-workers=1

# 3) 真实网关端到端（需网关在 8012）
JAVA_HOME='C:/Program Files/Java/jdk-17' ./gradlew cleanTest :app:testDebugUnitTest \
  --tests "*LiveGatewayIntegrationTest" --no-daemon \
  -Dgateway.live=true -Dgateway.baseUrl=http://127.0.0.1:8012 -Dgateway.token=dev-gateway-token-2026
```

## 六、纪律与已知限制

- **冻结口径/冻结材料零改动**：amount/classify/category/importing/llm/models/accuracy_data 源文件 SHA-256 与 6.1 基线一致。
- 未新增任何依赖；未引入账号、云账本、同步、设备级身份（D4/D5）；未做语音（D6）。
- 已知限制（非阻塞）：
  - 真机尚未执行（本机无设备/模拟器）；UI 与端到端在 JVM（Robolectric）与真实本机网关上验证；
    真机证据按 6.3/6.8 要求补。
  - App 内置固定 Gateway Token 为首批可信用户 dev token（Q1 已接受有限滥用/费用风险；正式产品阶段重设计鉴权）。
  - `AiEntryDependencies.DEFAULT_BASE_URL` 默认本机开发地址；真机内测需指向已部署的现有服务器（Q3 分发时确认）。

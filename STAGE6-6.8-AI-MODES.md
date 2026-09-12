# Stage 6.8 · 双 AI 接入模式（模式 A 保留 + 模式 B 临时测试）证据

> 依据：领导 2026-09-12「重要方向修正」——保留既有 Gateway 方案，新增"临时用户自带 API Key 模式"，
> 由构建配置切换，真实用户测试包默认走模式 B。
> **不修改任务书、不修改 Web 端、不删除任何既有实现与测试、不做无关重构。**

## 一、两种模式（同时存在，互不覆盖）

| | 模式 A（**正式方案，必须保留**） | 模式 B（**本次新增，临时测试**） |
|---|---|---|
| 链路 | Android → Bookkeeper Gateway → DeepSeek | Android → 用户自己的 DeepSeek API Key → DeepSeek |
| AI 记账理解 | `HttpGatewayClient`（原样保留） | `DirectDeepSeekClient` |
| 预算建议 | `GatewayAdviceClient`(HttpGatewayClient)（原样保留） | `DirectDeepSeekClient` |
| 查账意图 | `GatewayIntentClient`(HttpGatewayClient)（原样保留） | `DirectDeepSeekClient` |
| 鉴权 | App 内置固定 Gateway Token（Q1 方案 A，保留） | 用户自己的 DeepSeek Key（只存本机） |
| 服务端代码/API | `app/services/gateway.py` + `POST /api/gateway/{suggest,budget-advice,ask-intent}`（**未改动**） | 不经过服务器 |

## 二、切换方式（只有编译配置，无用户可见开关）

```bash
# 模式 B（用户自带 Key；当前默认，真实用户测试包）
cd android && ./gradlew :app:assembleRelease

# 模式 A（正式方案：经 Gateway；切回只需加一个参数，不改代码）
cd android && ./gradlew :app:assembleRelease -PaiMode=gateway
```

- `-PaiMode` → `BuildConfig.AI_MODE`（`user_key` / `gateway`），构建日志会打印 `AI 模式 = …`（可据此确认）；
- 非法取值直接构建失败（`require`），避免"以为切了其实没切"；
- **不做模式选择 UI**：普通用户看不到模式开关；「数据」页只在模式 B 显示**只读模式说明 + 自己的 Key 输入框**。

## 三、模式 B 的安全边界（逐条对照要求）

| 要求 | 实现与证据 |
|---|---|
| Key 只保存在 Android 本机 | `core/ai/UserKeyStore`：仅 App 私有 SharedPreferences（`bookkeeper_user_ai_key`），无任何网络写入 |
| 可修改、可删除 | 「数据」页：保存 Key / 删除 Key；空白输入等于删除（单测覆盖） |
| 不进入交易数据 | 单测 `keyIsNeverWrittenIntoTheLedgerDatabase`：写入 Key 并记一笔后，**直接读 SQLite 文件字节**搜索 Key → 不存在 |
| 不进导出文件 | 单测 `keyIsNeverIncludedInExportedBackup`：导出 JSON 既不含 Key，键集合也仍是 `format/version/exported_at/transactions/user_rules/budgets` |
| 不进普通日志 | `UserKeyStore` 与 `DirectDeepSeekClient` **不做任何日志输出**；错误信息不回显 Key（单测 `errorMessagesNeverEchoTheKey`）；Key 只放在 `Authorization: Bearer` 头，**不进请求体**（单测 `suggestSendsOnlyUserTextAndNeverTheKey`） |
| 不硬编码真实 Key | 源码/构建产物中无任何真实 Key（仓库全局检索 `.env` 只在服务端且 gitignored；APK 内只出现域名与常量名） |
| 请求直发 DeepSeek | `DirectDeepSeekClient` 固定 `https://api.deepseek.com/chat/completions`（HTTPS，TLS 校验由系统默认策略执行） |
| 保留 Stage 3 流程 | AI 记账仍走 `AiEntryController`：本地金额/日期 → 规则优先 → LLM 只给理解 → 候选按冻结树校验 → 用户确认 → 确定性入账（**该类未被改动**） |
| 首次未配置 Key 时提示 | `AiEntryActivity`：模式 B 且无 Key → 显示「还没有配置 DeepSeek API Key」+ 指引，**不清空输入**、不联网（单测覆盖） |
| 非 AI 功能不受影响 | 未触碰记账/导入/月报/预算计算/查账的本地确定性路径；全量单测 168/0/0/4 |

## 四、提示词一致性

模式 B 直连时使用的 system prompt 与模式 A 服务端**逐字对齐**
（`core/ai/DeepSeekPrompts` ↔ 服务端 `app/services/llm.py` 的 `_SYSTEM_TEMPLATE`+`_SCOPE_HINT` /
`_ASK_INTENT_TEMPLATE` / `_BUDGET_ADVICE_TEMPLATE`），并同样注入"冻结 seed 叶子清单"做 vocabulary 对齐
（`AiProviders.categoryScope`，与服务端 `gateway.build_category_scope` 同源同序）。
维护说明：此处是**文本复制**（不改 Web）；若服务端 prompt 变更，需同步评估模式 B。

## 五、测试与证据

**Android 全量**：`168 tests / 0 failures / 0 errors / 4 skipped`（较上轮 146 新增 22 条）

| 新增测试类 | 条数 | 覆盖 |
|---|---|---|
| `DirectDeepSeekClientTest` | 9 | 端点/Authorization 头/请求体形状、Key 不进请求体、错误映射（401/429/5xx/坏 JSON/超时/无 Key）、建议与查账枚举解析与非法值归 null、提示词约束 |
| `AiModeWiringTest` | 6 | 默认模式 B；切回模式 A 后仍用 Gateway 客户端；模式 B 无 Key 快速失败；**既有 override 在两种模式下都优先（既有测试/路径不受影响）**；切换模式不改动账本；vocabulary 清单 |
| `UserKeyStoreTest` | 4 | 保存/掩码/删除；Key 不进账本数据库（原始文件字节核对）；不进导出；不进门禁计数 |
| `AiEntryActivityTest` +1 | 1 | 模式 B 未配置 Key → 提示 + 草稿保留 |
| `SecurityUiTest` +2 | 2 | 模式 B 显示 Key 输入框且**只显示掩码**；模式 A 隐藏 Key 输入框 |

**Web 基线**：`tests/self` **275 passed**（未改动 Web 端任何文件，无下降）。

**双模式 APK 取证**（同一份代码，仅 `AI_MODE` 常量不同；清单见 `dist/apk-sha256.txt`）：

| 包 | 归档路径 | 构建命令 | AI_MODE | SHA-256 | 运行时证据 |
|---|---|---|---|---|---|
| 真实用户测试包（模式 B） | `dist/evidence/bookkeeper-0.1.0-userkey-20260912.apk`（= `dist/bookkeeper-0.1.0-userkey-20260912.apk`） | `:app:clean :app:assembleRelease`（默认 `aiMode=user_key`） | `user_key` | `B87CB17FEF7F5803EF0F199AF3A6CBDAB1BC4F9FF0268DD8DDD049655B1BE660` | 装到设备后「数据」页显示**「模式 B：用户自带 DeepSeek API Key（临时测试）」**且出现 Key 输入框（`dist/evidence/mode-b-datapage.xml`） |
| 模式 A 包（正式方案） | `dist/evidence/bookkeeper-0.1.0-gateway-20260912.apk`（= `dist/bookkeeper-0.1.0-gateway-20260912.apk`） | `:app:clean :app:assembleRelease -PaiMode=gateway` | `gateway` | `12FF56445950E54A289D8BC9337EA2309A12E711DDE17D50B6279373954A7FD3` | 装到设备后「数据」页显示**「模式 A：经 Bookkeeper Gateway（正式方案）」**且**不显示** Key 输入框（`dist/evidence/mode-a-datapage.xml`） |

> **文件位置变更（2026-09-13）**：上表两个 APK 已被后续版本取代，现移至 `dist/archive-superseded/`
> （同名保留；evidence 目录里的那份多一个 `-evidence-copy` 后缀）。当前对外分发文件只有一个：
> `dist/bookkeeper-0.1.0.apk`，见 `dist/apk-sha256.txt`。本文档其余内容为当时轮次的历史记录，未改动。

两个包的 `BuildConfig.AI_MODE` 生成源码已归档（`dist/evidence/BuildConfig-{userkey,gateway}.java.txt`），
构建日志分别打印 `AI 模式 = user_key…` / `AI 模式 = gateway…`；
包内 dex 检索显示两条链路实现**同时存在**（`api.deepseek.com` 与 `/api/gateway/suggest` 均命中），
即模式切换只改变运行期采用哪一条，不删除任何一条。

### 构建与取证注意事项（本轮实测得出）

1. **切换 AI 模式必须 clean 构建**（`:app:clean :app:assembleRelease -PaiMode=…`）：只改 `-PaiMode` 的增量构建
   可能复用上一次模式的产物，导致"日志说 A、产物是 B"。
2. **不要在 Gradle 输出后接会提前终止管道的截断命令**（如 `| Select-Object -First N`）：它会中途结束
   Gradle 进程，留下半成品 APK/BuildConfig（本轮排查中实测到哈希反复即是此因）。
3. **APK 非位级可复现**：同一模式重复构建哈希也会不同（含构建时间戳），故清单中的哈希用于标识**本次分发的具体文件**。
4. **判定 APK 走哪种模式，以运行时「数据」页的模式行为准**（本轮两个包均已用该方式核对）。

## 六、Reviewer 五个重点的对照结论

1. **Gateway 是否完整保留**：服务端 `gateway.py` / `main.py` 的三个端点、Android `HttpGatewayClient`、
   `GatewayAdviceClient`、`GatewayIntentClient`、Q1 固定 Token 方案与 `tests/self/test_gateway.py`
   全部**未改动**；模式 A 的 APK 仍可构建（见上表 SHA）。
2. **两种模式是否真正独立**：装配点集中在 `ui/AiProviders` + `AiEntryDependencies.gateway(context)`；
   业务层（`AiEntryController` / `BudgetService` / `AskService`）只依赖既有接口，不感知模式。
3. **临时用户 Key 是否安全**：见第三节整表（本机、可删、不进账本/导出/日志/请求体、不硬编码）。
4. **默认测试 APK 是否走用户 Key**：默认构建即模式 B；`BuildConfig.AI_MODE="user_key"`、
   包内含直连实现、构建日志可核对。
5. **后续可否无破坏切回 Gateway**：`-PaiMode=gateway`（或删参数前的默认值调整）即可，
   **无需删改任何代码**；模式 A 的 APK 已实测可构建。

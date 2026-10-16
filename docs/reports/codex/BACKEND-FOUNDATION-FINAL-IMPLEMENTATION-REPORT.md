# Bookkeeper Backend Foundation v1.2 · 最终实施报告

> 状态：**Phase 1–5 已实施完成，等待 Owner 统一 Review**
> 执行模式：Continuous Development Mode（本机开发为主；VM 仅一次性环境准备 + Phase 6 部署测试）
> 基线任务书：[`BACKEND-FOUNDATION-TASKBOOK-v1.2.md`](../../taskbooks/BACKEND-FOUNDATION-TASKBOOK-v1.2.md)（Draft / Owner Approved，D1–D6 冻结）
> 执行计划：[`BACKEND-FOUNDATION-EXECUTION-PLAN.md`](../../plans/BACKEND-FOUNDATION-EXECUTION-PLAN.md)
> 报告时间：2026-10-15

---

## 1. 完成内容

本轮一次性完成 Phase 1–5（不含 Phase 6），全部改动落在既有 `server/` 与既有 Android 工程内，
未新建第二套后端工程、未触碰 UI 2.0 主体、未上传任何账本数据、未实现任何真实导入/自动入账能力。

| 阶段 | 目标 | 完成情况 |
|---|---|---|
| Phase 1 后端工程基础 | 服务启动 + `/health` + 配置 + 日志 + Git 收口 | 完成：`BK_*` 环境变量配置、轮转文件日志、`/health` 行为保持、`server/.venv`（Python 3.12）、独立提交 |
| Phase 2 数据库与用户模型 | ORM 6 张表 + 迁移基线 + 类目 seed | 完成：SQLAlchemy 2.x 模型、Alembic `0001_initial`（upgrade/downgrade 均验证）、系统类目 seed（16 一级 / 91 类目，与既有口径同源） |
| Phase 3 认证系统 | 邮箱注册 / 登录 / Token | 完成：bcrypt 密码哈希、JWT（HS256，含 `exp`）、`Authorization: Bearer` 依赖、未授权 401、过期拒绝（有测试） |
| Phase 4 Android 登录/注册（D4） | 新页面族 + 网络层 + 登录态本地保存 | 完成：2 个新增页面、`HttpURLConnection` 网络层（零新增依赖）、本机登录态存储；入口仅「我的」页新增一行；既有 259 用例零回归 |
| Phase 5 Candidate / ImportTask 接口骨架 | 模型可创建/查询 + Worker 仅接口 | 完成：Candidate（含 D6 身份字段）、ImportTask、Transaction 只读接口；Worker 为抽象接口，真实执行器抛 `NotImplementedError` |

**明确未做（冻结清单保持）**：账本上传/同步、账本数据迁移、真实邮件导入（IMAP/转发）、下载/解析/解密流水线、候选自动生成、AI 自动入账、微信/手机号登录、微服务化、Phase 6 部署测试。

### 提交记录（3 个开发批次 + 1 个配置批次 + 文档，未做频繁小提交）

| 提交 | 内容 |
|---|---|
| `ea44841` | `feat(backend): Phase 1+2 后端基础与数据模型（配置/日志/健康检查/迁移/类目 seed）` |
| `7b0a436` | `feat(backend): Phase 3+5 认证系统与 Candidate/ImportTask 接口骨架` |
| `e66b8c8` | `feat(android): Phase 4 登录/注册接入（新增页面 + 单一入口，不改 UI 2.0 主体）` |
| `eb22184` | `docs(backend-foundation): Phase 1-5 最终实施报告（等待统一 Review）` |
| `ab28951` | `feat(config): Backend API 独立地址配置（-PbackendBaseUrl=，端口 8001）与端口口径同步` |
| （其后） | `docs(backend-foundation): 报告更新（8001 端口与地址配置、测试结果、端口决策记录）` —— 即本报告的本次更新 |

> 说明：上表只列出稳定的历史提交哈希；"报告更新"提交与其后续的文档微调提交按提交信息识别
> （`git log --oneline -- docs/BACKEND-FOUNDATION-FINAL-IMPLEMENTATION-REPORT.md`）。

---

## 2. 修改文件列表

### 2.1 后端（`server/`，Phase 1+2，31 个文件）

- 配置与基础设施：`app/core/config.py`、`app/core/logging.py`、`app/database/base.py`、`app/database/connection.py`、`app/main.py`、`alembic.ini`、`migrations/env.py`、`migrations/script.py.mako`、`migrations/versions/0001_initial.py`
- 模型（6 张表）：`app/models/{user,login_identity,category,transaction,candidate,import_task}.py`
- 类目 seed 与测试：`app/data/category_seed.py`、`tests/{conftest,test_health,test_migrations,test_category_seed}.py`
- 依赖与文档：`requirements.txt`、`requirements-dev.txt`、`.env.example`、`README.md`、`.gitignore`（新增 `/server/logs/`、`/server/*.db` 忽略）

### 2.2 后端（`server/`，Phase 3+5，27 个文件）

- 安全与认证：`app/core/security.py`、`app/schemas/auth.py`、`app/services/auth_service.py`、`app/api/v1/auth.py`、`app/api/v1/users.py`
- 骨架接口：`app/api/v1/{candidates,imports,transactions}.py`、`app/schemas/{candidate,import_task,transaction,user}.py`、`app/services/{candidate_service,import_task_service,transaction_service}.py`、`app/api/v1/__init__.py`（路由聚合）
- Worker 接口骨架：`app/workers/base.py`（`ImportWorker` / `EmailImportWorker` / `FileImportWorker`，均不实现执行器）
- 测试：`tests/{helpers,test_auth,test_candidates_import_tasks,test_isolation}.py`

### 2.3 Android（`android/`，Phase 4，19 个文件）

- 新增网络层与登录态：`app/src/main/java/com/bookkeeper/app/core/account/{AccountModels,AccountApi,HttpAccountApi,AccountSession}.kt`
- 新增页面与依赖注入：`app/src/main/java/com/bookkeeper/app/ui/{AccountLoginActivity,AccountRegisterActivity,AccountDependencies}.kt`
- 新增布局：`app/src/main/res/layout/activity_account_{login,register}.xml`
- 既有文件最小改动（4 个）：
  - `ui/ProfileActivity.kt`：`buildEntryRows()` 内**新增一行**「账号与登录」+ `refresh()` 更新该行状态值；
  - `AndroidManifest.xml`：注册 2 个新 Activity（`exported=false`）；
  - `res/values/ids.xml`：新增 15 个 id（无既有 id 语义变更）；
  - `res/values/strings.xml`：新增文案（不改既有文案）。
- 新增测试（5 个类 / 26 个用例）：`test/java/com/bookkeeper/app/account/{AccountSessionTest,HttpAccountApiTest,FakeAccountApi}.kt`、`test/java/com/bookkeeper/app/ui/{AccountLoginUiTest,AccountRegisterUiTest,ProfileLoginEntryTest}.kt`

### 2.4 地址配置调整（2026-10-15 部署约束，独立提交）

- Android 构建配置：`android/app/build.gradle.kts`（新增 `-PbackendBaseUrl=` → `BuildConfig.BACKEND_BASE_URL`；`-PgatewayBaseUrl=` 默认值与行为不变；两套地址口径写入构建注释）
- Android 代码：`core/account/{AccountApi,AccountModels,HttpAccountApi}.kt`（新增 `me()` / `/api/v1/users/me` 请求，Bearer 头；错误码新增 `invalid_token`）、`core/account/AccountSession.kt`（掩码工具公开复用）、`ui/AccountDependencies.kt`（改用 `BACKEND_BASE_URL`）、`ui/AccountLoginActivity.kt`（已登录时尽力而为地校验服务端登录态）
- Android 资源：`res/xml/network_security_config.xml`（注释补端口与「模拟器 10.0.2.2 / 真机白名单」口径）
- Android 测试：新增 `BackendBaseUrlConfigTest.kt`；扩展 `HttpAccountApiTest`（+3）、`AccountLoginUiTest`（+2）、`FakeAccountApi`（`me`）
- 文档与配置：`server/README.md`（端口约定表 + 启动/健康检查改 8001）、`server/.env.example`（端口约定注释）、`docs/BACKEND-FOUNDATION-TASKBOOK-v1.2.md`（防火墙端口 8001）、`docs/BACKEND-VM-PHASE0-DSH-PROMPT.md`（VM 侧：静态站保留 8000、API 绑定 8001、放行 8001、健康检查 8001）、`docs/BACKEND-PHASE0-ENV-REPORT.md`（顶部加端口归属覆盖声明，历史内容不改写）

---

## 3. 数据模型说明

口径与既有 Android/Web 契约一致：**金额整数分、枚举冻结、两级类目（交易只引用叶子）、UTC naive 时间**。

| 表 | 关键字段 | 说明 |
|---|---|---|
| `users` | `id / created_at / updated_at / status` | 账号主体；`status=active` 才可登录 |
| `login_identities` | `id / user_id / type(email\|phone\|wechat) / identifier / password_hash / created_at` | 唯一约束 `(type, identifier)`；**第一阶段只实现 email**，phone/wechat 仅保留枚举位 |
| `categories` | `id / user_id(可空=系统) / parent_id / name / kind / sort_order / is_system` | 复用冻结 seed（16 一级 / 91 类目，两级树，叶子引用） |
| `transactions` | `id / user_id / amount_cents / tx_type / category_id / tx_date / remark / pay_method / classification_source / source / created_at / updated_at` | **D3：本版无写入路径，表为空表起步**；接口只读 |
| `candidates` | `id / user_id / batch_id / source_type / identity_key / identity_level / external_tx_id / merchant_order_id / amount_cents / tx_date / remark / status / created_at / updated_at` | 来自 automation-recon POC v2（L1/L2/L3 身份分层）；`status ∈ {pending, needs_review, confirmed, rejected, error}` |
| `import_tasks` | `id / user_id / type / status / source / created_at / finished_at` | 任务台账；**无任何真实执行器** |

**D6 预留字段**（可空，本版不产生真实数据）：`transactions.candidate_id`（来源候选）、`transactions.external_tx_id`（外部交易单号，未来微信/支付宝查重与身份追踪），并已建索引 `ix_transactions_external_tx_id`。

**隔离策略**：所有业务表含 `user_id`；查询一律经 Service 层按当前登录用户过滤（无全表查询）；Controller 不直连数据库。隔离用例见 `tests/test_isolation.py`。

---

## 4. API 列表

统一前缀：`/api/v1/`（D5）；除注册 / 登录 / 健康检查外均需 `Authorization: Bearer <token>`。
**服务端口（2026-10-15 Owner 定）：Backend API = 8001**（静态网站保留 8000；API 路径不变，Web 侧 `/api/ai/*`、`/api/gateway/*` 及部署地址不变）。

| 方法 | 路径 | 说明 | 主要返回/错误 |
|---|---|---|---|
| GET | `/health` | 健康检查（保留自骨架，无版本前缀） | `{"status":"ok"}` |
| POST | `/api/v1/auth/register` | 邮箱注册（密码 bcrypt 哈希） | `201`；`409 email_taken`；`422`（邮箱格式/密码 <8 位） |
| POST | `/api/v1/auth/login` | 邮箱登录 → JWT | `200 {access_token, token_type, expires_in}`；`401 invalid_credentials` |
| GET | `/api/v1/users/me` | 当前用户 | `200 {id, email, status, created_at}`；无/坏/过期 Token → `401` |
| GET | `/api/v1/transactions`、`/{id}` | 交易**只读**（D3 空表） | `200 {items, total}`；`404 transaction_not_found` |
| POST | `/api/v1/candidates` | 创建候选（测试数据用） | `201` |
| GET | `/api/v1/candidates`、`/{id}` | 候选查询（支持 `status` 过滤 + 分页） | `200`；`404 candidate_not_found` |
| POST | `/api/v1/import-tasks` | 创建任务台账（测试数据用） | `201` |
| GET | `/api/v1/import-tasks`、`/{id}` | 任务查询（分页） | `200`；`404 import_task_not_found` |

设计取舍：不暴露 OpenAPI 文档（`docs_url/redoc_url/openapi_url` 均为 `None`，最小攻击面）；接口层不含 `PUT/DELETE`（本版无写入账本需求）；Worker 仅定义接口，真实执行器一律 `NotImplementedError`。

---

## 5. Android 接入说明

### 5.1 入口（D4：唯一新增入口，主体零改动）

- 「我的」页第一张卡片内新增一行「账号与登录」（位于「账号 / 个人信息」之后，`dividerBefore=true`）；
- 右侧状态值随登录态显示：未登录 → 「未登录」；已登录 → 掩码邮箱（`u***@example.com`）；
- **未改动**：底部导航 5 页结构、既有页面布局、设计系统、既有交互与其他 8 个条目。

### 5.2 页面与网络

| 组件 | 说明 |
|---|---|
| `AccountLoginActivity` | 未登录：邮箱 + 密码 + 「登录」+「注册新账号」；已登录：掩码邮箱 + 「退出登录」；失败展示后端语义化提示 |
| `AccountRegisterActivity` | 邮箱 + 密码（≥8 位）+ 确认密码；客户端校验与后端 Pydantic 同口径；成功后 `RESULT_OK` + 邮箱返回登录页（**不自动登录**） |
| `HttpAccountApi` | `HttpURLConnection`（零新增依赖，与既有 `HttpGatewayClient` 同风格）；只发送 `{email, password}`；**不携带** `X-Gateway-Token`；错误码映射 `email_taken / invalid_credentials / invalid_input / timeout / unavailable / bad_response` |
| `AccountSession` | 登录态本机存储：`access_token` / `email` / 过期时间；**不保存密码**、不写日志、不进账本、不进导出文件；过期判定自动失效 |
| `AccountDependencies` | BaseUrl 沿用构建参数 `-PgatewayBaseUrl=` 注入的 `GATEWAY_BASE_URL`（与 AI 通道同源，不新增构建参数）；`apiOverride` / `asyncRunnerOverride` 仅测试注入 |

### 5.3 边界与纪律

- **不强制登录**：未登录时现有本地记账、导入导出、AI 记账、预算、报表全部照旧（新能力纯增量）；
- **不上传账本**：登录/注册请求体只有邮箱与密码（`NoLedgerLeakTest` 的边界断言继续成立：权限清单、无统计 SDK、无导出副作用）；
- 新页面同样接入 `LedgerLockGate`（与既有页面一致）；
- 视觉复用既有 UI 2.0 组件（`SettingRows` 的卡片 / 输入框 / 主次按钮 / 说明文本）与语义色 token，未新增设计样式。

### 5.4 服务地址配置（新旧对照 · 2026-10-15 部署约束落实）

**两套独立配置，互不影响**（Android 侧同一份构建只解析各自参数）：

| 通道 | 用途 | 构建参数 | BuildConfig 字段 | **本轮默认值** | 端口 |
|---|---|---|---|---|---|
| **AI Gateway** | `/api/ai/*`、`/api/gateway/*`（AI 记账理解 / 预算建议 / 查账意图）；Web 侧路由与部署地址**不变** | `-PgatewayBaseUrl=` | `GATEWAY_BASE_URL` | `http://127.0.0.1:8000`（**保持既有默认，行为未改**） | 8000（静态站点） |
| **Bookkeeper Backend API**（新） | 账号登录 / 注册 / 用户信息 `/api/v1/auth/*`、`/api/v1/users/me` | `-PbackendBaseUrl=` | `BACKEND_BASE_URL` | `http://10.0.2.2:8001`（**新增**） | **8001** |

端口口径（Owner 2026-10-15 定）：**静态网站继续使用 8000**；**Backend API 使用 8001**；API 路径不变（`/health`、`/api/v1/*`）；
Web 侧 `/api/ai/*`、`/api/gateway/*` 路由及其部署地址不变。此前 Phase 0 报告里的「静态站迁 8080 / 8000 让给 API」方案**已作废**（见该报告顶部覆盖声明）。

**地址口径（务必区分，不要把 127.0.0.1 当成模拟器访问 Windows 主机的地址）**：

| 场景 | 应使用的后端地址 | 说明 |
|---|---|---|
| Android 模拟器 → 本机开发机 | `http://10.0.2.2:8001` | `10.0.2.2` 是**模拟器内的宿主机回环别名**；`127.0.0.1` 在模拟器里指向模拟器自身 |
| 真机（USB / 局域网）→ 开发机 | `http://<开发机局域网 IP>:8001` | 需该地址在 `res/xml/network_security_config.xml` 明文白名单内（现含 `127.0.0.1 / localhost / 10.0.2.2`）或改用 HTTPS |
| 真机 / 开发机 → VM 部署 | `https://<域名>`（或 `http://192.168.5.121:8001` + 白名单） | VM 上需放行 8001 入站（限定 `192.168.5.0/24`），属 Phase 6 |
| 纯本机联调（后端与客户端同机，如桌面版/测试） | `http://127.0.0.1:8001` | 只有在同一台机器上才成立 |

**覆盖示例**：

```powershell
# 模拟器 + 本机后端（默认值即可，无需传参）：
.\gradlew.bat :app:assembleDebug

# 指向 VM / 内测：两条通道各自独立传参（改动 AI Gateway 地址不影响后端地址，反之亦然）
.\gradlew.bat :app:assembleRelease `
  -PbackendBaseUrl=https://api.<domain> `
  -PgatewayBaseUrl=https://gw.<domain> -PgatewayToken=<token>
```

**验证证据（实跑）**：

- 默认构建：生成的 `BuildConfig` 为 `BACKEND_BASE_URL = "http://10.0.2.2:8001"`、`GATEWAY_BASE_URL = "http://127.0.0.1:8000"`（两者互不影响）；
- 注入构建：`:app:generateDebugBuildConfig -PbackendBaseUrl=https://api.staging.example.com -PgatewayBaseUrl=https://gw.staging.example.com`
  → 两个字段分别变为注入值，随后已恢复默认口径；
- 账号请求实际落点：`BackendBaseUrlConfigTest` 断言 `AccountDependencies.api()` 构造出的 `HttpAccountApi.baseUrl == BuildConfig.BACKEND_BASE_URL`。

> 真机 / VM 真实链路联调仍未执行（Phase 6 范畴）。

---

## 6. 测试结果

### 6.1 后端（pytest，本机 `server/.venv`）

```
cd D:\Learn\bookkeeper\server
.\.venv\Scripts\python.exe -m pytest -q
→ 18 passed（0 failed），仅 1 条 starlette/httpx 库内弃用告警
```

覆盖：健康检查、类目 seed（16/91 + 幂等）、迁移 upgrade/downgrade、注册/重复注册/校验、登录/错密码、缺失/伪造/过期 Token、用户隔离（A 不可见 B）、Candidate / ImportTask 骨架接口。

### 6.2 后端端到端冒烟（alembic 迁移后的真实库 + 真实 app 配置路径）

在临时 SQLite 上执行 `alembic upgrade head` 后经 `TestClient` 实测：

| 场景 | 结果 |
|---|---|
| `GET /health` | `200` |
| 注册 `alice@example.com` | `201` |
| 重复注册 | `409 email_taken` |
| 非法邮箱注册 | `422` |
| 登录 | `200`（含 `expires_in`） |
| `GET /users/me`（带 Token / 不带 Token） | `200` / `401` |
| 错密码登录 | `401 invalid_credentials` |
| `GET /candidates`、`/import-tasks`、`/transactions` | `200`，均为空表（D3 成立） |

临时数据库与脚本已清理，未留残留文件。

### 6.3 Android（Robolectric + 本地 HTTP stub）

```
cd D:\Learn\bookkeeper\android
.\gradlew.bat :app:testDebugUnitTest
→ BUILD SUCCESSFUL：60 类 / 293 用例 / 0 失败 / 0 错误 / 4 skipped（既有可选 live 用例）
```

| 项 | 数值 |
|---|---|
| 改动前基线 | 54 类 / 259 用例 / 0 失败 |
| 本轮新增 | 6 类 / 34 用例：`AccountSessionTest` 5、`HttpAccountApiTest` 11、`AccountLoginUiTest` 9、`AccountRegisterUiTest` 3、`ProfileLoginEntryTest` 3、`BackendBaseUrlConfigTest` 3（地址配置分离） |
| 既有用例回归 | 259 / 259 通过（无修改、无跳过） |

新增用例覆盖：登录态保存/过期/退出/掩码；请求体只含 `email,password`、路径为 `/api/v1/auth`、不带网关令牌；409/401/422/404/坏 JSON/超时映射；`/api/v1/users/me` 的 Bearer 头与错误映射；账号通道确实绑定 `BACKEND_BASE_URL`（与 `GATEWAY_BASE_URL` 分离）；未登录/已登录两种页面态；表单校验；注册失败保留页面；注册成功返回结果且**不自动登录**；「我的」新增入口存在、可跳转、状态随登录态变化且 8 个既有条目齐全。

> 说明：本轮全量测试首次执行时 `SettingsUiTest.appearanceHasThreeOptionsAndPersistsWithImmediateEffect` 出现过 1 次失败，
> 堆栈为 Robolectric/AppCompat 夜景模式重建的框架级竞态（该用例自身注释已声明此风险）；**隔离重跑通过、全量重跑通过**，与本轮改动无关，记为已知 flake。

### 6.4 Android 打包

```
.\gradlew.bat :app:assembleDebug
→ BUILD SUCCESSFUL；产物 app-debug.apk（约 3.9 MB）
```

---

## 7. 与 Taskbook 差异

> 无冻结决策（D1–D6）变更；以下为需要 Reviewer 知晓的实现层差异。

0. **端口与地址（2026-10-15 Owner 约束，覆盖 Phase 0 报告）**：静态网站保留 8000、Backend API 使用 8001；API 路径不变；Web 侧 `/api/ai/*`、`/api/gateway/*` 路由与部署地址不变；Android 新增独立参数 `-PbackendBaseUrl=`（默认 `http://10.0.2.2:8001`），`-PgatewayBaseUrl=` 行为保持不变。
1. **开发库为 SQLite，PostgreSQL 未实测**：本机未安装 PostgreSQL，Phase 1–5 的模型与迁移在 SQLite 上验证（`requirements.txt` 含 psycopg，连接串由 `BK_DATABASE_URL` 决定）。PG 上的建表/迁移实测顺延至 Phase 6（D1 的 Windows 原生部署形态不变）。
2. **Candidate / ImportTask 提供 POST 创建接口**：任务书 Phase 5 示例为「只读/占位接口」，验收要求「模型可 CRUD（测试数据）」，故实现 `POST + GET(+分页/过滤)`，未提供 `PUT/DELETE`。Worker 仍严格只有接口定义。
3. **`/health` 无版本前缀**：与任务书 API 表一致（`/health` 保留自骨架，其余全部 `/api/v1/`）。
4. **Android 入口落点**：「我的」页既有列表区域新增一行（任务书给出的两个建议之一），未改结构、未改底部导航。
5. **Android 侧新增客户端校验与错误码映射**：为与后端 Pydantic 同口径（邮箱格式 / 密码 ≥8 位）并给出可读提示，属 Phase 4 范围内的小幅增强，未扩大产品范围。
6. **执行模式**：本轮按 Owner 指令采用 Continuous Development Mode（不逐阶段 Review），与执行计划中「阶段验收节点」的表述不同；交付节奏改为「3 个批次提交 + 完成后统一 Review」。
7. **Phase 6 未执行**：任务书/执行计划中的 Windows 服务托管、开机自启、备份恢复等未做，符合本轮「Phase 1–5」范围。

---

## 8. 已知问题

1. **既有文案仍写「无账号」**：`info_help_usage_body`、`info_about_body`、`account_privacy_note` 三处文案描述当前产品边界为「无账号」，与本版新增的可选账号能力不一致。按 D4（不改既有 UI 2.0 页面）本轮**未改动**，建议 Owner 批准后在下一小批次中统一修订文案。
2. **Token 明文存于私有 SharedPreferences**：与既有 `UserKeyStore`（AI Key）同一安全级别，未引入加密存储依赖。若未来账号能力承载敏感数据，建议评估 `EncryptedSharedPreferences`（需新依赖，另行决策）。
3. **无 Token 刷新/续期**：`expires_in` 到期即需重新登录（默认 1440 分钟，由 `BK_TOKEN_TTL_MINUTES` 控制）。
4. **客户端不主动校验 Token 有效性**：登录后不调用 `/users/me` 探测；离线时不会误判登出（有意为之），但服务端吊销场景要等到下次调用才可见。
5. **认证接口无速率限制/锁定策略**：属基础版本范围内的空缺，公网暴露前需补（Phase 6 或后续任务书）。
6. **`BK_TOKEN_SECRET` 开发默认值**：启动时会打警告日志；正式环境必须设置随机密钥（部署检查项）。
7. **Android 真机与真实服务端未联调**：本轮验证为 Robolectric + 本地 HTTP stub + 后端端到端（两侧分别验证）；端到端真机路径留待 Phase 6。
8. **工作区仍有与本轮无关的未提交内容**：`PROGRESS.md` 的既有修改、根目录图标 PNG、`IOS-DEV-WITHOUT-MAC-RESEARCH.md`、`UI-2.0-TASKBOOK.md`、`UI-FIX-TASKBOOK.md` 均**未纳入**本轮提交（按要求不混入、不清理）。

---

## 9. 下一阶段建议

> 以下仅为建议，本轮不执行、不改冻结决策。

1. **Phase 6（部署测试）优先**：在目标 VM 上完成 PostgreSQL 安装与服务化、`alembic upgrade head`（PG 实测）、Windows 服务托管与开机自启、日志留存、备份/恢复演练；随后做一次 Android 真机 → VM 后端（HTTPS 或白名单）登录联调。
2. **文案一致性小批次**：Owner 批准后修订第 8 节第 1 条的三处文案（一次提交、单独验收，避免与功能改动混提）。
3. **认证加固（按需）**：速率限制、失败锁定、Token 刷新/吊销、密钥管理（环境变量注入）。
4. **账号与账本的关系仍保持冻结**：任何「账本上传/同步」都需新的任务书与隐私告知（D3 前置条件：用户告知、最小上传、可撤回、数量/金额校验）。
5. **Candidate 落地方向**：模型与接口已就绪，后续接入应遵循既有原则（AI 只生成候选、确定性代码去重校验、用户确认后才入账），且先补 E5 后台存活验证的结论。
6. **工程卫生**：把未提交的 `PROGRESS.md` 修改与根目录资产按 Owner 意愿归位（提交或归档），避免长期脏工作区影响后续 Review 与 VM 拉取。

---

## 附：本轮边界自检

- 未新建 `bookkeeper-backend` 第二工程；未改动 `deploy/`、`UI-FIX-TASKBOOK.md`、Penpot；
- 未实现账本云同步、真实邮件导入流水线、AI 自动入账、微信/手机号登录；
- 未引入微服务 / Kubernetes / 容器运行时变更（D1 Windows 原生不变）；
- `transactions` 仍为空表且只读；不含任何真实账单数据、密码或密钥。

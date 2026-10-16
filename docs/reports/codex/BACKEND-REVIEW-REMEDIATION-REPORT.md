# Bookkeeper Backend · DSH 总 Review 问题集中整改报告

| 项目 | 值 |
|---|---|
| 报告日期 | 2026-10-15 |
| 整改依据 | `docs/BACKEND-PHASE1-5-REVIEW-REPORT.md`（Phase 1–5 总 Review）<br>`docs/BACKEND-FINAL-REPORT.md`（VM 环境准备 + 源码同步 + 总 Review 完整汇报） |
| 整改基线 | `5cbee0705e85e4dc02421b3c020f549059cc05d5`（本地与 origin/master 一致，无远程新提交） |
| 执行模式 | Continuous Development Mode（一次性完成整改 → 统一测试 → 统一提交/推送 → 统一汇报） |
| 处理范围 | 阻断项 B-1、B-2；重要项 I-1 ～ I-12（**不处理**与本轮无直接关系的建议级 S 系列条目） |
| 冻结决策 | D1–D6 全部保持；未新增第二套后端、未实现任何真实导入/自动入账/账本上传 |
| 端口口径 | 静态网站 8000 ｜ Backend API 8001 ｜ PostgreSQL 5432（仅本机）——本轮未改动 |

---

## 1. 处理总览

| 编号 | 问题（来源报告） | 处理结果 | 关键证据 |
|---|---|---|---|
| **B-1** | `alembic.ini` 中文注释致中文 Windows（cp936）下迁移全链路不可用 | **已修复** | 文件改纯 ASCII；编码回归测试；CLI 实测 heads/upgrade/downgrade 全通 |
| **B-2** | 公开默认 JWT 密钥仅告警 + 未强制 `exp` + 缺 DB URL 静默回落 SQLite | **已修复（口径 A）** | 非 dev 缺密钥/缺 DB URL → 导入即 `ConfigurationError`；`exp`/`iat` 强制；专项回归测试 |
| I-1 | `external_tx_id` 无唯一约束，D6 幂等身份被弱化 | **已修复** | 每用户唯一约束（迁移 `0002`）；NULL 可多条；identity_key / merchant_order_id 明确只建索引 |
| I-2 | SQLite `PRAGMA foreign_keys=0` → CASCADE/SET NULL 失效 | **已修复** | 连接事件开启 PRAGMA；CASCADE/SET NULL 行为测试；反证：修复前留孤儿行 |
| I-3 | `.env` 示例指引"复制为 server/.env"但实际不加载 | **已修复（真实支持 .env）** | UTF-8 .env 加载（进程环境变量优先）；非法行/非 UTF-8 明确报错 |
| I-4 | `CandidateCreate.status` 客户端可自定义，可绕过审核状态机 | **已修复** | Schema 移除 `status`；服务端固定 `pending`；越权请求测试 |
| I-5 | 账号不存在时短路跳过 bcrypt → 时序差可枚举邮箱 | **已修复** | 等成本哑元哈希校验；spy 断言"两条路径都真的跑了 bcrypt" |
| I-6 | 注册冲突 409 + `email_taken` 泄露账号存在性 | **保留风险（不改契约）** | 兼容性评估与后续建议见 §2.7；限流已把枚举速度压到 5 次/分/IP |
| I-7 | 认证接口零限流 | **已修复** | 进程内滑动窗口限流；429 + `Retry-After`；部署边界成文；确定性测试 |
| I-8 | bcrypt 72 字节静默截断 | **已修复** | 按 UTF-8 字节数拒绝超限（注册 422 / 哈希抛错 / 校验 False）；边界测试 |
| I-9 | 邮箱无长度约束，PostgreSQL 上超长会 500 | **已修复** | Schema 限长 255（与列宽一致）；262 字符拒绝、252 字符放行测试 |
| I-10 | D3 只读边界缺测试守护（空表假绿） | **已修复** | 先写入真实交易再断言"读得到 + 写方法 405 + 行数不变" |
| I-11 | engine 缺 `pool_pre_ping` / `pool_recycle` | **已修复（PG 口径）** | 非 SQLite 启用 pre_ping + recycle 1800s；参数注入测试；**长期运行未实测** |
| I-12 | 迁移仅验表名、无模型一致性守护 | **已增强** | 列/索引/外键 ondelete/唯一约束断言 + `compare_metadata` 零差异 + ini 编码回归 |

> 结论：**2 项阻断 + 11 项重要问题已修复/已增强；1 项（I-6）经兼容性评估后保留为显式风险**
> （按任务书要求"不得擅自改变注册状态码与现有 API 契约"处理）。

---

## 2. 逐项处理说明

### 2.1 B-1 · `alembic.ini` 编码（已修复）

- **根因确认（本机复现）**：`alembic` 以 `encoding="locale"` 读取 `alembic.ini`，中文 Windows 的 locale 为 cp936。
  本机 locale 为 `cp65001`（UTF-8），故此前未暴露；直接按 cp936 解码原始文件即可复现完全相同的报错：
  `'gbk' codec can't decode byte 0xa7 in position 120`。
- **修复**：`server/alembic.ini` 第 5–7 行改为纯 ASCII 英文注释（**只改注释，不改任何配置语义**），并补一行"保持纯 ASCII"的约束说明。
- **回归测试**：`tests/test_migrations.py::test_alembic_ini_is_pure_ascii_and_decodable_as_cp936`
  ① 断言文件全字节 < 128；② 断言 `raw.decode("cp936")` 成功；③ 用 `configparser.read(..., encoding="cp936")` 复刻 alembic 的读取动作并解析出 `script_location`。
- **判别力反证**：对 `HEAD` 版本的同名文件跑同一断言 → 非纯 ASCII、cp936 解码失败（即修复前该测试会红）。
- **CLI 实测（本机）**：`alembic heads` → `0002_identity_constraints (head)`；`upgrade head` → `0001 → 0002`；
  `downgrade base` → `0002 → 0001 → 空库`；再次 `upgrade head` 成功（可重复）。
- **仅能在 VM 完成的部分**：真实中文 Windows + PostgreSQL 上执行同一套迁移命令（见 §6）。

### 2.2 B-2 · 生产密钥 / Token / 数据库基线（已修复，口径 A）

- **启动即失败**（`app/core/config.py`）：`BK_ENV != dev` 时
  - 仍使用仓库公开默认 `BK_TOKEN_SECRET` → `ConfigurationError`；
  - `BK_TOKEN_SECRET` UTF-8 长度小于 32 字节 → `ConfigurationError`；
  - 未显式配置 `BK_DATABASE_URL` → `ConfigurationError`（禁止静默回落 SQLite；**显式**写 SQLite 视为使用者的明确选择）。
  校验发生在 `load_settings()` 内，`app.main` / `app.database.connection` 的导入期即触发。
- **JWT 强制声明**（`app/core/security.py`）：`jwt.decode(..., options={"require": ["exp", "iat"]})`；
  缺失 `exp` / `iat` → 拒绝；过期 → 拒绝；未来 `iat` → 拒绝（PyJWT 2.15.1 抛 `ImmatureSignatureError`，本轮以回归测试锁定）；
  `alg=none` 与 `HS384` 等非白名单算法 → 拒绝。
- **测试**：
  - `tests/test_config_baseline.py`：dev 默认可用、生产缺密钥 / 缺 DB URL / 短密钥必须失败、生产完整基线可用、`.env` 加载与优先级、非法行与非 UTF-8 报错、相对 SQLite 路径锚定、非法限流数值报错。
  - `tests/test_security_tokens.py`：声明缺失 / 过期 / 未来 iat / 无 sub / 算法不符 / 异钥 / 正常往返 / 72 字节边界 / 哑元哈希合法性。
- **测试配置不被削弱**：`tests/conftest.py` 新增 autouse 夹具，把 `BK_ENV` 显式 pin 到 `dev` 并清空限流状态；
  生产基线由专门用例显式覆盖，而不是依赖开发机环境变量（对应 S-12 的"测试假绿"批评）。
- **CLI 实测（本机）**：`BK_ENV=production` + 默认密钥 → 导入 `app.main` 抛 `ConfigurationError`（提示含 `BK_TOKEN_SECRET`）；
  只给密钥不给 DB URL → 抛 `ConfigurationError`（提示含 `BK_DATABASE_URL`）；三项齐全 → `import OK`；
  dev 默认 → `env=dev / uses_default_secret=True / db_configured=False`。
- **仅能在 VM 完成的部分**：以该基线真实拉起 uvicorn 并做健康检查（见 §6）。

### 2.3 I-1 · D6 外部交易身份约束（已修复）

按字段实际语义分别处理（**没有**把弱匹配身份当成确定唯一身份）：

| 字段 | 语义 | 处理 |
|---|---|---|
| `transactions.external_tx_id` | 外部交易单号（确定身份） | **UNIQUE(user_id, external_tx_id)**；NULL 不参与唯一（可多条） |
| `candidates.external_tx_id` | 同上（L1 身份） | **UNIQUE(user_id, external_tx_id)**；NULL 可多条 |
| `candidates.identity_key` | L1/L2/L3 复合身份串，其中 L3 为**弱指纹**（T4 回放已证实"同日期 + 同金额 + 同备注"的多笔真实交易可相同） | 只建索引（新增 `(user_id, identity_key)` 复合索引），**绝不加唯一约束** |
| `candidates.merchant_order_id` | 商户单号仅在商户维度内唯一 | 只建索引（新增 `(user_id, merchant_order_id)`），不加唯一约束 |

- 模型与迁移同步：`models/transaction.py`、`models/candidate.py` 增加 `UniqueConstraint`；
  新增迁移 `migrations/versions/0002_identity_constraints.py`（使用 `batch_alter_table`，同时兼容 PostgreSQL 与 SQLite）。
- 接口影响（不破坏既有契约，仅新增错误码）：重复创建同一 `external_tx_id` 的候选由数据库唯一约束拦截，
  `POST /api/v1/candidates` 返回 **409 `candidate_identity_conflict`**（此前该场景会 500）。
- 测试：约束真实生效（同用户重复 → `IntegrityError`；不同用户同名 → 允许；NULL 多条 → 允许），接口层 409 用例。

### 2.4 I-2 · SQLite 外键（已修复）

- `app/database/connection.py`：`make_engine()` 对 SQLite 连接注册 `connect` 事件执行 `PRAGMA foreign_keys=ON`；
  测试夹具改用同一引擎工厂，保证测试库行为与生产一致。
- 行为测试（不只是检查配置代码）：`tests/test_sqlite_foreign_keys.py` 断言 PRAGMA 读到 1，删除用户后
  `login_identities` / `candidates` / `import_tasks` / `transactions` 全部级联清空，`categories.user_id` 置 NULL。
- 判别力反证：不装监听器的 SQLite 引擎删除用户后残留 1 条孤儿 `login_identities`；装上后为 0。

### 2.5 I-3 · `.env` 配置（已修复，选择"真实支持"）

- 采用**最小可靠实现**：在 `config.py` 内实现极简 .env 解析（不引入 python-dotenv 等新依赖），
  优先级 **进程环境变量 → `server/.env` → 代码默认值**；Windows 服务部署仍推荐进程环境变量 / 服务参数。
- **不允许静默失效**：非 `KEY=VALUE` 行、缺变量名、非 UTF-8 编码一律抛 `ConfigurationError` 并指出行号或原因。
- 安全前提不变：`.env` 提供的值同样要过 B-2 的生产基线校验；`.env` 已被 `.gitignore` 忽略，仓库内不含任何真实密钥。
- 文档同步：`server/.env.example` 增加加载规则与安全基线说明；`server/README.md` 增加优先级、UTF-8 要求与 Windows 服务建议。

### 2.6 I-4 · Candidate 初始状态（已修复）

- `schemas/candidate.py` 移除 `status` 字段；`services/candidate_service.py` 固定写入 `INITIAL_STATUS = "pending"`。
- 测试：请求体带 `status=confirmed` → 落库仍为 `pending`，且 `?status=confirmed` 查询为空（`total == 0`）。
- 兼容性：既有客户端仍可携带该字段（Pydantic 忽略未知字段）不报错，行为是"服务端决定"，与冻结语义一致。

### 2.7 I-5 / I-6 · 登录时序与账号枚举

**I-5（已修复）**：账号不存在时不再短路，而是用预生成的**哑元 bcrypt 哈希**执行一次同成本校验，再统一返回 `401 invalid_credentials`。
测试用 spy 断言：未知邮箱与已知邮箱两条路径**都真的调用了 bcrypt**（`len(seen_hashes) == 2`，未知路径使用 `DUMMY_PASSWORD_HASH`）；
另有测试确认哑元哈希本身是合法 bcrypt 哈希（否则"等成本"会退化为快速失败）。按要求**未**断言具体毫秒数。

**I-6（保留风险，未改契约）**：

| 项 | 内容 |
|---|---|
| 现状 | `POST /api/v1/auth/register` 对已存在邮箱返回 **409 + `detail="email_taken"`**，可用于探测邮箱是否已注册 |
| 兼容性评估 | 该状态码与错误码已写入冻结任务书验收口径，Android `HttpAccountApi` 也已按 `email_taken` 映射文案；改为"统一 201 / 邮件确认"会**改变既有 API 语义**并牵连客户端，属需要 Owner 决策的契约变更 |
| 本轮缓解 | ① I-7 限流把注册探测压到 **5 次/分/IP**；② I-5 消除登录侧时序侧信道；③ 邮箱长度/格式校验前置 |
| 建议（后续） | 若 Owner 认可，可评估"注册统一 201 + 异步邮件告知占用"或"注册即需邮箱验证"；届时同步更新 Android 映射与任务书契约 |

### 2.8 I-7 · 认证限流（已修复）

- 新增 `app/core/rate_limit.py`：进程内**滑动窗口**计数（`deque` + 锁），`hit(key, limit, window)` 返回 `(是否放行, Retry-After 秒)`。
- 接入 `POST /api/v1/auth/register`（默认 **5 次/分/IP**）与 `POST /api/v1/auth/login`（默认 **10 次/分/IP**），
  超限返回 **429 + `detail="rate_limited"` + `Retry-After`**；可用 `BK_AUTH_LOGIN_RATE_LIMIT` / `BK_AUTH_REGISTER_RATE_LIMIT` 调整。
- **部署边界（已写入代码注释与 README）**：计数保存在**单进程内存**，适配 D1 的单实例 Windows 服务；
  多 worker / 多实例或前置反向代理时需要外部共享存储与 `X-Forwarded-For` 口径（**本轮不引入** Redis 等组件）。
- 测试（确定性，不依赖真实等待）：配额触发 429、注册与登录作用域互不影响、`reset()` 恢复、键隔离、注入可控时钟验证窗口过期后恢复。
- 客户端配套：Android `HttpAccountApi` 新增 `429 / rate_limited → "尝试过于频繁，请稍后再试"` 映射与测试。

### 2.9 I-8 · bcrypt 72 字节（已修复）

- 口径明确为 **UTF-8 编码后的字节数**：`MAX_PASSWORD_BYTES = 72`（`app/core/security.py`）。
- 三处防线：注册 Schema（超限 → 422）、`hash_password()`（超限 → `ValueError`，绝不截断）、`verify_password()`（超限 → `False`，避免"截断后相等"的假通过）。
- 边界测试：24 个中文字符（= 72 字节）允许；25 个（= 75 字节）拒绝；`"a" * 72` 可注册并正常登录，`"a" * 73` 登录返回 422（不因截断而与 72 字节等价）。

### 2.10 I-9 · 邮箱长度（已修复）

- `RegisterRequest` / `LoginRequest` 均限制 `EMAIL_MAX_LENGTH = 255`，与 `login_identities.identifier String(255)` 对齐；超长请求在进入数据库前返回 422。
- 登录侧**不新增邮箱格式校验**，避免把既有的 401 语义改成 422（兼容性保护）。
- 测试：262 字符邮箱注册 / 登录均 422；252 字符注册 201。

### 2.11 I-10 · D3 只读边界测试（已修复）

新增 `tests/test_transactions_read_only.py`：

1. 先用 ORM/Session **真实写入 1 条交易**（不经 HTTP）；
2. 断言 `GET /api/v1/transactions` 能看到它（`total == 1`、金额一致）——排除"空表假绿"与"漏 `user_id` 过滤"；
3. 断言 `POST / PUT / PATCH / DELETE` 均为 **405**；
4. 回查行数与内容未变（真实越界写入会被识别）；
5. 另一用户在同一非空表上仍为 `total == 0`（隔离）。

### 2.12 I-11 · 连接池（已修复，PG 长期运行待实测）

- 非 SQLite 引擎启用 `pool_pre_ping=True`、`pool_recycle=1800`（常量 `POOL_PRE_PING` / `POOL_RECYCLE_SECONDS`）；
  SQLite 走本地连接参数（`check_same_thread=False`）与 PRAGMA，不套用服务端池化参数。
- 测试：`tests/test_db_engine_config.py` 通过 spy 断言 PostgreSQL URL 确实带上两个池参数、SQLite 不带（不建立真实 PG 连接）。
- **如实说明**：本机无 PostgreSQL，**未**做 PG 长期运行 / 空闲断连实测；该项属 §6 的 DSH 复核范围。

### 2.13 I-12 · 迁移测试增强（已增强）

`tests/test_migrations.py` 现在覆盖：

1. `alembic.ini` 纯 ASCII + cp936 可读（B-1 回归）；
2. `upgrade head` 建 6 张业务表、`downgrade base` 全部删除（保留原有断言）；
3. **列级断言**：6 张表列集合与模型完全一致；
4. **索引断言**：各表关键索引（含本轮新增的候选复合索引）；
5. **外键 ondelete 断言**：`users → CASCADE`、`categories.user_id → SET NULL`、`categories.parent_id → CASCADE` 等；
6. **唯一约束断言**：`login_identities(type, identifier)`、`transactions(user_id, external_tx_id)`、`candidates(user_id, external_tx_id)`；
7. **约束真实生效**：重复 `(user_id, external_tx_id)` 触发 `IntegrityError`，NULL 与跨用户重复允许；
8. **模型 ↔ 迁移一致性**：`compare_metadata(compare_type=True, compare_server_default=True)` 结果必须为空
   （并先断言 metadata 确实注册了 6 张表，防止空跑假绿）。

> 仍**只在 SQLite 上验证**；PostgreSQL 方言下的列类型 / 约束 / DDL 由 DSH 在 VM 上复核（§6）。

---

## 3. 测试与验证结果（全部为本机实跑）

### 3.1 后端 pytest

```
cd D:\Learn\bookkeeper\server
.\.venv\Scripts\python.exe -m pytest -q
→ 63 passed, 1 warning
```

- 对比整改前：本机 `18 passed`；DSH 在中文 Windows 上 `1 failed, 17 passed`（失败项即 B-1）。
- 本轮新增 45 个用例：配置基线 11、Token/密码 13（含 4 组参数化）、认证限流 5、只读边界 2、
  SQLite 外键 1、引擎参数 2、迁移 4、认证输入边界 4、候选边界 3。
- 唯一告警：`starlette.testclient` 的 httpx 弃用提示（库内部，非本轮引入）。

### 3.2 CLI 级证据（本机）

| 场景 | 命令 | 结果 |
|---|---|---|
| 迁移头 | `python -m alembic heads` | `0002_identity_constraints (head)` |
| 升级 | `python -m alembic upgrade head`（空库） | `0001_initial` → `0002_identity_constraints` 成功 |
| 回滚 | `python -m alembic downgrade base` | `0002` → `0001` → 空库 成功 |
| 再升级 | `python -m alembic upgrade head` | 成功（可重复执行） |
| 生产缺密钥 | `BK_ENV=production python -c "import app.main"` | `ConfigurationError`：BK_TOKEN_SECRET 仍是仓库内公开的开发默认值 |
| 生产缺 DB URL | 同上（给密钥不给 URL） | `ConfigurationError`：未显式配置 BK_DATABASE_URL |
| 生产完整基线 | 同上（三项齐全） | `import OK` |
| dev 默认 | `python -c "load_settings()"` | `env=dev` / `uses_default_secret=True` / `db_configured=False` |
| B-1 反证 | 对 `HEAD:server/alembic.ini` 按 cp936 解码 | 失败：`'gbk' codec can't decode byte 0xa7 in position 120` |
| I-2 反证 | 无 PRAGMA 的 SQLite 删除用户 | 残留 1 条孤儿 `login_identities`（修复后为 0） |

### 3.3 Android

```
cd D:\Learn\bookkeeper\android
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --console=plain
→ BUILD SUCCESSFUL
   测试：60 类 / 294 用例 / 0 失败 / 0 错误 / 4 skipped（既有可选 live 用例）
   构建：app-debug.apk（4,007,366 字节）
```

Android 侧本轮唯一改动：`HttpAccountApi` 新增 429 / `rate_limited` 映射（配合 I-7）与 1 个新测试；
UI 2.0 主体、底部导航与既有页面结构均未改动（D4 保持）。

---

## 4. 本轮修改文件清单与提交

### 4.1 后端（`server/`）

| 类别 | 文件 |
|---|---|
| 修复（代码） | `alembic.ini`（B-1）；`app/core/config.py`（B-2 / I-3 / 限流配置）；`app/core/security.py`（B-2 / I-8）；`app/schemas/auth.py`（I-8 / I-9）；`app/services/auth_service.py`（I-5）；**新增** `app/core/rate_limit.py`（I-7）；`app/api/v1/auth.py`（I-7）；`app/schemas/candidate.py` + `app/services/candidate_service.py` + `app/api/v1/candidates.py`（I-4 / I-1）；`app/models/transaction.py` + `app/models/candidate.py`（I-1）；`app/database/connection.py`（I-2 / I-11）；**新增** `migrations/versions/0002_identity_constraints.py`（I-1） |
| 测试 | `tests/conftest.py`、`tests/helpers.py`、`tests/test_auth.py`、`tests/test_candidates_import_tasks.py`、`tests/test_migrations.py`；**新增** `tests/test_config_baseline.py`、`tests/test_security_tokens.py`、`tests/test_auth_rate_limit.py`、`tests/test_transactions_read_only.py`、`tests/test_sqlite_foreign_keys.py`、`tests/test_db_engine_config.py` |
| 文档 / 配置 | `server/README.md`、`server/.env.example` |

### 4.2 Android

`android/app/src/main/java/com/bookkeeper/app/core/account/HttpAccountApi.kt`、
`android/app/src/test/java/com/bookkeeper/app/account/HttpAccountApiTest.kt`

### 4.3 文档入库

`docs/BACKEND-PHASE1-5-REVIEW-REPORT.md`、`docs/BACKEND-FINAL-REPORT.md`（DSH 交付的两份依据报告，随本轮入库便于追溯）、
本报告 `docs/BACKEND-REVIEW-REMEDIATION-REPORT.md`。

### 4.4 提交

| 提交 | 内容 |
|---|---|
| `9927e7e` | `fix(backend): 总 Review 整改（B-1/B-2 阻断项 + I-1~I-12 重要项）与回归测试` |
| （其后） | `docs(backend): 总 Review 整改报告（处理结果与验证证据）` —— 即本报告 |

> 未提交项：`PROGRESS.md`（既有未提交修改）、根目录图标 PNG、`IOS-DEV-WITHOUT-MAC-RESEARCH.md`、
> `UI-2.0-TASKBOOK.md`、`UI-FIX-TASKBOOK.md` —— 与本轮整改无关，按纪律不混入、不清理。

---

## 5. 尚未解决的问题与原因

| # | 事项 | 原因 / 现状 | 建议 |
|---|---|---|---|
| 1 | **I-6：注册仍以 409 + `email_taken` 暴露账号存在性** | 属既有 API 契约（冻结任务书验收口径）并与 Android 文案映射绑定；本轮无兼容性风险方案 | 由 Owner 决策是否引入"注册即需邮箱验证"等方案，届时同步任务书与 Android |
| 2 | **PostgreSQL 侧零实测**（建表、约束、列类型、`varchar(255)`、级联行为） | 本机未安装 PostgreSQL；SQLite 与 PG 存在行为差异 | 见 §6（DSH 在 VM 复核） |
| 3 | **连接池长期运行未验证**（pre_ping / recycle 仅参数级验证） | 同上：无 PG 环境 | 见 §6 |
| 4 | **限流为单进程内存计数** | 适配 D1 单实例部署；多 worker / 多实例或前置代理后失效 | 多实例化时引入共享存储 + 可信代理口径（另行决策） |
| 5 | **无 Token 撤销 / 登出**（S-3） | 本版靠 TTL（默认 1440 分钟）自然过期 | 后续评估 refresh / revoke 机制 |
| 6 | S 系列其余条目（S-2 并发注册 500、S-5 错误结构统一、S-6 分页稳定性、S-9 CORS、S-10 `/health` 探活、S-15/S-16 时区与 FK 删除语义、S-17 导入副作用、S-20 seed 用户维度等） | 不在本轮任务范围（任务书明确"不要求解决全部建议级问题"） | 排期处理；本轮未擅自扩大改动 |
| 7 | 仓库根 `logs/` 忽略规则（S-14） | 与本次修复无直接关系；`.gitignore` 已含 `/server/logs/`、`/server/*.db` | 若出现根目录 `logs/` 运行产物再补 |

> 本轮**未**引入任何真实邮件导入、候选自动生成、自动入账、账本上传 / 云同步、微信 / 手机号登录；
> `transactions` 仍无任何写入路径，并已有测试守护（I-10）。

---

## 6. 需要 DSH 在目标 VM 上继续验证的项目

> 以下项目**本机无法执行**，本轮**不作"已通过"结论**，请 DSH 在 VM（DESKTOP-7I6UMLR / 192.168.5.121）独立复核。

1. **PostgreSQL 迁移全链路（B-1 的真实环境面）**：在中文 Windows + `postgresql-x64-16` 上执行
   `alembic heads` / `upgrade head` / `downgrade base` / 再次 `upgrade head`，确认不再出现 cp936 解码错误。
2. **PG 方言约束落地**：用 `psql` 或离线 DDL 核对 `uq_transactions_user_external_tx_id`、
   `uq_candidates_user_external_tx_id`、候选复合索引与各 FK 的 `ON DELETE`；并**实际插入**重复
   `(user_id, external_tx_id)` 验证唯一性拦截。
3. **PG 上的输入边界**：262 字符邮箱注册应 422（而非 500）；72 / 73 字节密码边界行为一致。
4. **连接池长期运行**：服务化后观察空闲连接回收（`pool_recycle=1800`）与 `pool_pre_ping` 是否消除 PG 空闲断连报错。
5. **限流真实表现**：确认单实例口径下 429 + `Retry-After` 生效（默认 10 次/分/IP 登录、5 次/分/IP 注册）。
6. **Windows 服务托管与网络**：NSSM / 计划任务包装 uvicorn（`--host 0.0.0.0 --port 8001`）、开机自启、崩溃重启、日志落盘；
   8001 入站仅放行 `192.168.5.0/24`；**重启 PostgreSQL 服务**使 `listen_addresses='localhost'` 生效，确认 5432 不对局域网开放。
7. **生产安全基线真实行为**：VM 上故意以 `BK_ENV=production` + 默认密钥（或缺 `BK_DATABASE_URL`）启动 → 必须**拒绝启动**；
   补齐配置后正常启动并跑健康检查。
8. **`.env` 与服务化路径**：确认 `server/.env`（UTF-8）在服务启动路径下被读取、进程环境变量优先，且无密钥入库。
9. **备份 / 恢复演练**：`pg_dump` / 恢复 dry-run（Phase 6 范围，本轮未涉及）。

---

## 7. 冻结决策一致性自检

| 决策 | 本轮结论 |
|---|---|
| D1 Windows 原生部署 | ✅ 未引入容器 / 云依赖；B-1 修复正是为该路径扫清障碍 |
| D2 复用 `server/` | ✅ 全部改动落在既有 `server/` 内，未新建第二套后端 |
| D3 不上传 / 同步账本数据 | ✅ `transactions` 仍无写路径且新增守护测试；未新增任何上传能力 |
| D4 不改 UI 2.0 主体 | ✅ Android 仅改网络层错误码映射 + 测试 |
| D5 `/api/v1/` 与 `/health` | ✅ 路径未变；仅新增两个错误码：`429 rate_limited`、`409 candidate_identity_conflict` |
| D6 外部交易身份设计 | ✅ 唯一约束与索引落地；弱指纹（L3 `identity_key`）明确**不**作唯一身份 |
| 端口口径（8000 静态站 / 8001 API / 5432 仅本机） | ✅ 未改动；本轮未操作 VM 与端口配置 |

---

## 8. 复核状态（2026-10-15 追加 · DSH 整改后独立复核）

> 本节为**追加记录**，不修改上文任何历史结论。
> 复核原文见 [`BACKEND-PHASE1-5-REREVIEW-REPORT.md`](../dsh/BACKEND-PHASE1-5-REREVIEW-REPORT.md)；
> 状态汇总见 [`BACKEND-PHASE1-5-STATUS.md`](./BACKEND-PHASE1-5-STATUS.md)。

> **更新（2026-10-15 追加）**：Phase 6（Windows 部署测试）已完成并通过部署验收（**PASS**）。
> 上表 ④（I-11 长时间运行）、⑨（备份/恢复）等 Phase 6 范围事项的**最终状态**见
> [`BACKEND-V1.2-STATUS.md`](./BACKEND-V1.2-STATUS.md) 与 [`BACKEND-PHASE6-DEPLOYMENT-REPORT.md`](../dsh/BACKEND-PHASE6-DEPLOYMENT-REPORT.md)。

- **结论：Phase 1–5 最终 PASS**（附 1 项待观察 + 1 项保留风险）；复核未发现整改后仍需阻断的新缺陷。
- **复核基线**：`ecb692ccd579078aee7c70fc8a36a6f566aad017`（本地 = `origin/master`；VM 工作区与远程 **1569/1569** 文件 blob SHA 一致）。
- **本文 §6「待 DSH 验证」清单的关闭情况**：

| §6 条目 | 复核结果 |
|---|---|
| 1. PG 迁移全链路（中文 Windows + PostgreSQL 16.10） | ✅ 已关闭：`heads` → `upgrade` → `downgrade` → 再 `upgrade` 全部 exit=0，无 cp936 报错；该环境 `pytest -q` = **63 passed**（整改前同环境 `1 failed, 17 passed`） |
| 2. PG 方言约束落地与重复唯一键拦截 | ✅ 已关闭：`uq_transactions_user_external_tx_id` / `uq_candidates_user_external_tx_id` 存在；`identity_key` 的 UNIQUE 索引数 = 0；同用户重复插入被拒（SQLSTATE 23505）且回查仍 1 条；跨用户同名与 NULL 多条允许 |
| 3. PG 上的输入边界（262 字符邮箱 / 72·73 字节密码） | ✅ 已关闭：`LONG_EMAIL_STATUS=422`、`PWD72_STATUS=201`、`PWD73_STATUS=422`；候选落库 `pending`、重复 409 `candidate_identity_conflict` |
| 4. 连接池长期运行 | ⏳ **未关闭**：仅参数级通过（`pre_ping=True` / `recycle=1800`）；长期空闲回收留 Phase 6 补证 |
| 5. 限流真实表现 | ✅ 已关闭：登录第 11 次 **429**（Retry-After=57）、注册第 6 次 **429**（Retry-After=59） |
| 6. Windows 服务托管与网络 | 🟡 部分关闭：8001 入站仅 `192.168.5.0/24` ✅、5432 已收敛为 `::1` / `127.0.0.1` ✅、静态站 8000 正常（HTTP 200 / 26451 bytes）✅；**服务托管本身仍未执行**（Phase 6） |
| 7. 生产安全基线拒绝启动 | ✅ 已关闭：7 场景（含密钥 31/32 字节精确边界）全部符合预期，且生产基线不破坏正常注册/登录 |
| 8. `.env` 服务化路径读取 | 🟡 部分关闭：`.env` 加载 9 项通过（BOM 可读、进程环境变量优先、非法行报错并给出行号、非 UTF-8 报错）；**服务启动路径下的实际读取**仍留 Phase 6 |
| 9. 备份 / 恢复演练 | ⏳ 未执行（Phase 6 范围） |

- **复核过程说明（留痕）**：首轮 PG 专项的 2 个 FAIL 经逐一查证**均为复核脚本自身问题**
  （`subprocess` 捕获含中文的 psql 输出未指定 UTF-8 解码；外层格式化字符串占位符冲突），修正脚本后全部转为 PASS；实现侧无缺陷。
- **I-6 保留风险与 I-11 待观察项**：状态与缓解措施见 §2.7 / §2.12 及状态记录文件；两者均**不影响** PASS 判定。

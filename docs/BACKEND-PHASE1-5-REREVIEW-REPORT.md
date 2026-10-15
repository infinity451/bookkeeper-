# Bookkeeper Backend Foundation v1.2 · 整改后独立复核报告

| 项 | 值 |
|---|---|
| 报告日期 | 2026-10-15 |
| 目标 VM | **DESKTOP-7I6UMLR** / **192.168.5.121**（Windows 10 专业版 22H2 / Build 19045.6466，**locale = cp936**） |
| 复核基线 | GitHub `infinity451/bookkeeper-` master @ **`ecb692ccd579078aee7c70fc8a36a6f566aad017`** |
| 被复核提交 | `9927e7e7672c37ab91d5448644cb3f5b63a35e17`（fix：B-1/B-2 + I-1~I-12 与回归测试）、`ecb692c`（整改报告） |
| 执行者 | DSH Agent（会话 session-135bf5bb-a58e-4334-b5e2-5122d8eea705） |
| 复核方式 | 源码 blob SHA 级同步核对 + 静态审查 + **本机动态实测**（pytest / alembic CLI / TestClient / 真实 PostgreSQL 16.10 临时验证库） |
| 只读边界 | 未修改任何业务代码、未 git commit/push/建分支、未触碰业务库与真实账本数据 |

---

# 〇、复核结论速览

| # | 项 | 结论 |
|---|---|---|
| 1 | **已通过** | **B-1、B-2 两项阻断全部通过**；**I-1 ~ I-10、I-12 全部通过**；**I-11 参数级通过**；整体验收（Android 边界 + 端口/防火墙）**全部通过** |
| 2 | **复核失败** | **0 项**（首轮出现的 2 个 FAIL 经查证均为**我方复核脚本自身的编码/格式化 bug**，非实现缺陷，已用修正脚本复测并全部转为 PASS） |
| 3 | **尚缺证据** | **1 项**：I-11 的「PG 长期运行 / 空闲断连」实测（需服务化后长时间观察，本轮无法证实）；另有 Phase 6 范围事项（服务托管、开机自启、崩溃恢复、备份恢复演练）按任务要求**不在本轮**执行 |
| 4 | **测试命令与实际输出** | 见 §5（全部为本机真实执行记录） |
| 5 | **最终源码 SHA** | **`ecb692ccd579078aee7c70fc8a36a6f566aad017`**（工作区与远程 1569/1569 文件逐字节一致） |
| 6 | **Phase 1–5 最终 PASS 建议** | **建议 PASS（附 1 项待观察项与 1 项保留风险）** |
| 7 | **进入 Phase 6 前仍需完成** | 见 §7（4 项，均为部署/运维侧，非代码缺陷） |

---

# 一、复核基线校准

## 1.1 远程版本与提交关系（GitHub REST API）

| 项 | 实测值 |
|---|---|
| master HEAD | **`ecb692ccd579078aee7c70fc8a36a6f566aad017`**（2026-10-15T03:33:57Z，`docs(backend): 总 Review 整改报告（处理结果与验证证据）`） |
| `9927e7e` | **存在于 master 历史**（`compare = ahead, ahead_by=1, behind_by=0`），内容：`fix(backend): 总 Review 整改（B-1/B-2 阻断项 + I-1~I-12 重要项）与回归测试` |
| `ecb692c` | **`identical`**（即 HEAD） |
| 与上一轮基线关系 | 相对 `5cbee070`（上一轮复核基线）**前进 2 个提交** |
| 仓库分支 | 仅 `master` |

## 1.2 工作区同步（安全快照流程，未 `git init`）

采用 API 增量同步（远程 tree → 本地 blob SHA 逐文件比对 → 仅下载差异文件）：

```
[target]  master HEAD = ecb692ccd579078aee7c70fc8a36a6f566aad017
[tree]    remote blobs = 1569
[compare] identical = 1537 , to fetch = 32
[result]  fetched ok = 32 , failed = 0
复核后二次比对：identical = 1569 , to fetch = 0
```

- **保留**：`.venv`、`logs`、`server/logs`、`.pytest_cache`、本机配置与运行时产物（`robocopy /E` 不带 `/PURGE`；增量同步只写差异文件）
- **未执行**：`git init`、`commit`、`push`、建分支；未修改任何业务代码
- **依赖核对**：`server/requirements.txt` 与上一轮**完全一致**（无新增第三方依赖，无需重装）
- **本轮新增文件**（32 个差异文件中的关键项）：`server/migrations/versions/0002_identity_constraints.py`、`server/app/core/rate_limit.py`、`server/tests/test_{config_baseline,security_tokens,auth_rate_limit,transactions_read_only,sqlite_foreign_keys,db_engine_config}.py`、`docs/BACKEND-REVIEW-REMEDIATION-REPORT.md`

---

# 二、已通过项（逐项 · 含实测证据）

## 2.1 阻断项 B-1 · `alembic.ini` 编码 —— **通过**

**问题回顾**：原 `alembic.ini` 含中文注释（UTF-8），而 alembic 1.20 在 `alembic/util/compat.py:130` 硬编码 `encoding="locale"` 读取；中文 Windows 的 locale 为 cp936 → 所有 alembic 命令崩溃，迁移部署路径不可用。

| 验证点 | 命令 / 方法 | 实际结果 | 判定 |
|---|---|---|---|
| 触发环境确认 | `python -c "import locale,sys; print(locale.getencoding(), sys.flags.utf8_mode)"` | `cp936 0` | ✅ 本机确为触发环境 |
| 文件编码 | 读取 `server/alembic.ini` 字节统计 | 909 bytes，**非 ASCII 字节数 = 0**，前 3 字节 `91,97,108`（无 BOM） | ✅ 已纯 ASCII |
| 全量回归 | `python -m pytest -q`（**默认环境，未设 UTF8 开关**） | **`63 passed, 1 warning`**（整改前为 `1 failed, 17 passed`） | ✅ 全绿 |
| CLI 全链路（SQLite 临时库） | `alembic heads` → `upgrade head` → `downgrade base` → `upgrade head` | `0002_identity_constraints (head)`；`0001_initial → 0002`；`0002 → 0001 → 空库`；再次 upgrade 成功；**全部 exit=0** | ✅ |
| **CLI 全链路（真实 PostgreSQL 16.10）** | 同上，在独立临时库 `bk_verify_*` 上执行 | `Context impl PostgresqlImpl`；`upgrade head rc=0`、`downgrade base rc=0`、再次 `upgrade head rc=0`；**无任何 `UnicodeDecodeError` / cp936 相关报错** | ✅ **PG 真实环境面通过** |

> 说明：整改报告称其开发机 locale 为 `cp65001`(UTF-8) 故此前未暴露，与本 VM 的 `cp936` 形成对照 —— 该缺陷确属**只在中文 Windows 暴露的平台相关配置缺陷**，本轮已消除。

## 2.2 阻断项 B-2 · 生产密钥 / Token / DB 基线 —— **通过**

**修复口径**：口径 A（非 dev 环境不满足安全基线则**导入即失败**）+ JWT 强制 `exp`/`iat` + 算法白名单。

### 2.2.1 配置基线（独立子进程逐场景，测试用临时值非生产密钥）

| 场景 | 期望 | 实际结果 | 判定 |
|---|---|---|---|
| `BK_ENV=production` + 默认公开密钥 | 拒绝启动 | `REJECTED ConfigurationError`（BK_TOKEN_SECRET 仍是仓库内公开的开发默认值） | ✅ |
| `production` + 10 字节密钥 | 拒绝启动 | `REJECTED`（BK_TOKEN_SECRET 少于 32 字节） | ✅ |
| `production` + 缺 `BK_DATABASE_URL` | 拒绝启动 | `REJECTED`（未显式配置 BK_DATABASE_URL，禁止静默回落 SQLite） | ✅ |
| `production` + 配置齐全 | 正常启动 | `STARTED_OK env=production secret_is_default=False` | ✅ |
| `dev` 默认 | 正常启动 | `STARTED_OK env=dev secret_is_default=True` | ✅ |
| 密钥恰好 **32** 字节 | 通过 | `STARTED_OK` | ✅ 边界精确 |
| 密钥 **31** 字节 | 拒绝 | `REJECTED` | ✅ 边界精确 |

### 2.2.2 JWT 声明与算法（13 项，TOTAL FAILURES = 0）

| 场景 | 期望 | 实际 | 判定 |
|---|---|---|---|
| 正常 `exp`+`iat` | accept | `'u1'` | ✅ |
| 缺 `exp` / 缺 `iat` / 两者皆缺 | reject | `None` | ✅ |
| 已过期 | reject | `None` | ✅ |
| 未来 `iat` | reject | `None` | ✅ |
| 无 `sub` / 空 `sub` | reject | `None` | ✅ |
| `HS384` / `HS512` / `alg=none` | reject | `None` | ✅ 算法白名单有效 |
| 异钥签名 | reject | `None` | ✅ |
| 正常往返 | accept | `sub='user-abc'` | ✅ |

### 2.2.3 PG 上以生产基线真实运行

在真实 PostgreSQL 上以完整配置启动应用并完成注册/登录（见 §2.3 I-9 与 §5），`LOGIN_STATUS=200` —— 生产基线未破坏正常功能 ✅

## 2.3 重要项 I-1 ~ I-12 —— **12 项中 11 项通过，1 项部分通过**

| # | 问题 | 整改主张 | 独立复核证据 | 判定 |
|---|---|---|---|---|
| **I-1** | `external_tx_id` 无唯一约束（D6 弱化） | 每用户唯一约束（迁移 0002）；弱指纹 `identity_key` 只建索引 | **PG 方言 DDL**：`uq_transactions_user_external_tx_id UNIQUE (user_id, external_tx_id)`、`uq_candidates_user_external_tx_id` 均生成。**PG 实库**：两条约束存在；`identity_key` **UNIQUE 索引数 = 0**；`ix_candidates_user_identity_key`、`ix_candidates_user_merchant_order` 存在。**行为实测**：同用户重复 → `rc=1 \| 错误: 重复键违反唯一约束"uq_transactions_user_external_tx_id"`，且**拒绝后仍只有 1 条**；跨用户同名**允许**；NULL **可多条**；接口层 → **409 `candidate_identity_conflict`** | ✅ **通过** |
| **I-2** | SQLite `PRAGMA foreign_keys=0` 致级联失效 | connect 事件开启 PRAGMA；行为测试 | SQLite：`PRAGMA foreign_keys = 1`。**PG 实库**：`login_identities` FK `confdeltype=c`(CASCADE)、`categories.user_id` FK `n`(SET NULL)；**实际 DELETE 用户后** `login_identities`/`transactions` 均 `remaining=0`、`categories.user_id` 置 NULL | ✅ **通过** |
| **I-3** | `.env` 未加载但示例要求复制 | 真实支持 `.env`（UTF-8、进程环境变量优先、非法即报错） | 9 项全过：无 `.env` 回落默认；`.env` 被读取；**进程环境变量优先**；非法行报错并**指出行号**；**非 UTF-8 报错**；UTF-8 BOM 可读（`utf-8-sig`）；`.env` 提供的生产配置**同样过安全基线**；引号正确剥离 | ✅ **通过** |
| **I-4** | `CandidateCreate.status` 客户端可自定义 | Schema 移除 `status`；服务端固定 `pending` | SQLite：传 `status=confirmed` 创建 → 201 且落库 **`pending`**，`?status=confirmed` 查询为空。**PG**：`CAND_STATUS_IN_DB=pending` | ✅ **通过** |
| **I-5** | 登录时序枚举（34× 差异） | 等成本哑元 bcrypt 校验 | 实测未知 vs 已知账号：**336.6ms vs 349.2ms，比值 1.04**（整改前 523.9ms vs 15.5ms） | ✅ **通过**（侧信道消除） |
| **I-6** | 注册 409 泄露账号存在性 | **保留风险，不改契约**（按任务要求） | 实测仍返回 `409` + `detail=email_taken`；缓解：I-7 限流压至 5 次/分/IP + I-5 消除登录侧时序 | ✅ **按指示保留**（见 §7 保留风险） |
| **I-7** | 认证接口零限流 | 进程内滑动窗口；429 + `Retry-After` | **登录**：连续 10 次 401 后第 11 次 **429**（`Retry-After=57`）—— 配额 10/分/IP；**注册**：5 次 201 后第 6 次 **429**（`Retry-After=59`）—— 配额 5/分/IP | ✅ **通过** |
| **I-8** | bcrypt 72 字节静默截断 | 按 UTF-8 字节数拒绝超限 | SQLite：72B→201、73B→422、**73B 登录→422（不因截断假通过）**、72B 登录→200、24 汉字(=72B)→201、25 汉字(=75B)→422。**PG**：`PWD72_STATUS=201`、`PWD73_STATUS=422` | ✅ **通过** |
| **I-9** | 邮箱无长度约束（PG 上 500） | Schema 限长 255 | SQLite：262 字符→**422**、252 字符→201。**PG**：`LONG_EMAIL_STATUS=422`、`NORMAL_REGISTER_STATUS=201` | ✅ **通过**（PG 上不再 500） |
| **I-10** | D3 只读边界测试假绿 | 先写真实交易再断言 | `GET /api/v1/transactions` → 200；**POST/PUT/PATCH/DELETE 全部 405** | ✅ **通过** |
| **I-11** | engine 缺 `pool_pre_ping`/`pool_recycle` | 非 SQLite 启用 `pre_ping=True`、`recycle=1800` | **PG 实库**：引擎参数实测 `pre_ping= True recycle= 1800` | ⚠️ **参数级通过**；**长期运行/空闲断连实测尚缺证据**（见 §3） |
| **I-12** | 迁移仅验表名、无一致性守护 | 列/索引/FK/唯一约束断言 + `compare_metadata` | SQLite：pytest 全绿。**PG 实库**：`TABLES_IN_METADATA=6`、**`TOTAL_DIFFS=0`**（`compare_type=True, compare_server_default=True`） | ✅ **通过**（PG 上零差异） |

## 2.4 整体验收（Android 边界 + 端口/防火墙）—— **通过**

### 2.4.1 Android Phase 4 关键边界

| 检查项 | 证据 | 判定 |
|---|---|---|
| `BACKEND_BASE_URL` 与 `GATEWAY_BASE_URL` **独立** | `android/app/build.gradle.kts`：两个独立 `buildConfigField`；`defaultGatewayBaseUrl="http://127.0.0.1:8000"`、`defaultBackendBaseUrl="http://10.0.2.2:8001"`；可分别用 `-PgatewayBaseUrl=` / `-PbackendBaseUrl=` 覆盖 | ✅ |
| API 用 **8001**、静态网站用 **8000** | 同上；构建脚本注释明确「端口约定：静态站点 8000 ｜ Backend API 8001」 | ✅ |
| 未登录仍可使用原有本地记账 | `AccountSession.kt:11`：「未登录或令牌过期 → `isLoggedIn` 为 false，**不影响任何本地记账功能（不强制登录）**」 | ✅ |
| **未新增账本上传或同步** | 全仓检索 `upload\|上传\|sync\|同步` 命中 63 处，**全部为边界声明注释**（如 `AccountLoginActivity.kt:29`「不实现任何账本同步/上传（D3）」、`AccountSession.kt:9`「不上传、不进账本、不进导出文件」、`BackupService.kt:20`「不做云上传、自动备份、云同步」），**无任何实现代码** | ✅ |

### 2.4.2 端口与防火墙（实测终态）

| 项 | 实测值 | 判定 |
|---|---|---|
| **PostgreSQL 5432** | 监听 **`::1, 127.0.0.1`** | ✅ **只监听本机，已达标**（重启服务后 `listen_addresses='localhost'` 生效） |
| 5432 入站防火墙 | `netsh` 全量检索：**无任何 5432 放行规则** | ✅ |
| `pg_hba.conf` | 全部条目限 `local` / `127.0.0.1/32` / `::1/128`，认证 `scram-sha-256` | ✅ |
| **API 8001 入站** | `Allow / Direction=In / Profiles=Domain,Private / RemoteIP=192.168.5.0/24 / LocalPort=8001` | ✅ **仅允许 192.168.5.0/24** |
| **静态网站 8000** | 监听中（PID 16468），`GET /` → **HTTP 200 / 26451 bytes** | ✅ 正常运行 |
| 8001 当前监听 | 未监听（API 未启动，符合本轮不提前部署的要求） | ✅ |

---

# 三、复核失败项

**0 项。**

首轮 PG 专项出现的 2 个 FAIL，经逐一查证**均为我方复核脚本自身的 bug**，与本轮整改实现无关；已用修正脚本复测，**全部转为 PASS**：

| 首轮 FAIL | 真实原因（我方脚本 bug） | 复测结果 |
|---|---|---|
| 「同用户重复 `external_tx_id` 被 PG 拒绝」→ 误报 `no error` | 我用 `subprocess.run(..., text=True)` 读取 psql 的**UTF-8 中文错误消息**，却按系统默认 **gbk** 解码 → 读取线程抛 `UnicodeDecodeError: 'gbk' codec can't decode byte 0xaf in position 4` → `err` 变为空串 → 判定逻辑误判。**实现侧无问题** | 改用 `encoding='utf-8', errors='replace'` + 以 **SQLSTATE 23505** 判定：`rc=1 \| 错误: 重复键违反唯一约束"uq_transactions_user_external_tx_id"`，且回查库中**仍只有 1 条** → **PASS** |
| 「PG 上 `compare_metadata` 零差异」→ FAIL | 上一版脚本把内层 `'TOTAL_DIFFS=%d' % len(d)` 的 `%d` 误当外层 `% (SERVER, url)` 占位符，抛 `TypeError: not enough arguments for format string`；同时子进程输出同样受 gbk 解码影响 → 判定失败。**实现侧无问题** | 改用**独立脚本 + `argv` 传参**（彻底规避格式化陷阱）：`TABLES_IN_METADATA=6`、**`TOTAL_DIFFS=0`** → **PASS** |

> 方法论留痕：本 VM 的 Python 默认编码为 cp936，凡用 `subprocess` 捕获含非 ASCII 的外部程序输出，**必须显式指定 `encoding='utf-8'`**，否则会出现「静默空输出 / 线程异常」进而导致**误判**。此坑已记入项目记忆。

---

# 四、尚缺证据项（不以推断宣布 PASS）

| # | 事项 | 为何尚缺证据 | 建议补齐方式 |
|---|---|---|---|
| **1** | **I-11 的「PG 长期运行 / 空闲连接回收」实测** | 需服务化后长时间（> `pool_recycle=1800s`）观察空闲断连与重连行为；本轮仅完成**参数级**验证（`pre_ping=True`、`recycle=1800` 已确实注入 PG 引擎）。**参数正确 ≠ 长期运行已验证** | 进入 Phase 6 服务化后，让服务空闲运行 ≥ 2× recycle 周期，检查日志无 `OperationalError` 且连接被回收重建 |
| **2** | Phase 6 范围事项：Windows 服务托管（NSSM/计划任务）、开机自启、崩溃恢复、日志落盘、备份/恢复演练 | 按任务要求「本轮不提前完成完整业务部署」，**明确不在本轮范围** | Phase 6 单独执行 |
| **3** | Android 侧 `429/rate_limited` 文案映射的**真机/模拟器运行**验证 | 本轮为静态边界检查；Gradle 单测需 Android 工具链，非本 VM 后端复核范围 | 由 Android 侧既有 CI/开发机验证（整改报告称已 `BUILD SUCCESSFUL`，60 类/294 用例；本轮**未独立复跑**） |

---

# 五、具体测试命令与实际输出

## 5.1 基线同步

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File D:\project\gh-sync-incremental.ps1
# [target]  master HEAD = ecb692ccd579078aee7c70fc8a36a6f566aad017
# [tree]    remote blobs = 1569
# [compare] identical = 1537 , to fetch = 32
# [result]  fetched ok = 32 , failed = 0
# 二次比对：identical = 1569 , to fetch = 0
```

## 5.2 B-1

```powershell
# 触发环境
python -c "import locale,sys; print(locale.getencoding(), sys.flags.utf8_mode)"
#   cp936 0

# 全量回归（默认环境）
cd D:\bookkeeper-backend\server
& ..\.venv\Scripts\python.exe -m pytest -q
#   63 passed, 1 warning in 30.38s          (整改前同环境为 1 failed, 17 passed)

# CLI 全链路（SQLite 临时库）
$env:BK_DATABASE_URL = "sqlite:///$env:TEMP\bk-verify-migrate.db"
python -m alembic heads          # 0002_identity_constraints (head)      exit=0
python -m alembic upgrade head   # 0001_initial -> 0002_identity_constraints  exit=0
python -m alembic downgrade base # 0002 -> 0001 -> 空库                   exit=0
python -m alembic upgrade head   # 再次成功                              exit=0

# 文件编码
#   alembic.ini: 909 bytes, 非 ASCII 字节数 = 0, 前3字节 91,97,108 (无 BOM)
```

## 5.3 B-2

```powershell
# 配置基线（7 场景，独立子进程；测试用临时值，非生产密钥）
#   production + 默认密钥      -> REJECTED ConfigurationError（BK_TOKEN_SECRET 仍是仓库公开默认值）
#   production + 10 字节密钥   -> REJECTED（少于 32 字节）
#   production + 缺 DB URL     -> REJECTED（禁止静默回落 SQLite）
#   production + 配置齐全      -> STARTED_OK env=production secret_is_default=False
#   dev 默认                   -> STARTED_OK env=dev secret_is_default=True
#   密钥 32 字节               -> STARTED_OK
#   密钥 31 字节               -> REJECTED

# JWT 声明与算法（13 项）
& ..\.venv\Scripts\python.exe D:\project\verify_jwt_claims.py
#   缺 exp / 缺 iat / 两者皆缺 / 已过期 / 未来 iat / 无 sub / 空 sub -> None (reject)
#   HS384 / HS512 / alg=none -> None (reject)
#   异钥 -> None (reject)   正常往返 -> 'user-abc' (accept)
#   TOTAL FAILURES = 0
```

## 5.4 I 系列（独立行为验证，SQLite 临时库 + TestClient）

```powershell
& ..\.venv\Scripts\python.exe D:\project\verify_remediation_independent.py
#   [PASS] PRAGMA foreign_keys = 1                        got 1
#   [PASS] 262 字符邮箱 -> 422 / 252 字符邮箱 -> 201
#   [PASS] 72 字节密码 -> 201 / 73 字节密码 -> 422 / 73 字节登录 -> 422 / 72 字节登录 -> 200
#   [PASS] 24 汉字(=72 字节) -> 201 / 25 汉字(=75 字节) -> 422
#   [PASS] 带 status=confirmed 创建 -> 201 / 落库状态为 pending / ?status=confirmed 查询为空
#   [PASS] 首次创建 -> 201 / 同用户重复 external_tx_id -> 409 candidate_identity_conflict / NULL 可多条
#   [PASS] 登录超限 429 codes=[401×10, 429] Retry-After='57'
#   [PASS] 注册超限 429 codes=[201×5, 429]  Retry-After='59'
#   [PASS] POST/PUT/PATCH/DELETE /transactions -> 405 (全四项)
#   [PASS] 未知/已知账号耗时同量级  unknown=336.6ms known=349.2ms ratio=1.04
#   PASS = 28, FAIL = 0

# .env 加载（9 项，monkeypatch 指向临时目录，不碰仓库文件）
& ..\.venv\Scripts\python.exe D:\project\verify_env_loading.py
#   PASS = 9, FAIL = 0
```

## 5.5 PostgreSQL 专项（真实 PG 16.10，独立临时验证库，结束自动 DROP）

```powershell
$pw = Read-Host "postgres 密码" -AsSecureString
$env:PGPASSWORD_SUPER = [Runtime.InteropServices.Marshal]::PtrToStringAuto([Runtime.InteropServices.Marshal]::SecureStringToBSTR($pw))
& "D:\bookkeeper-backend\.venv\Scripts\python.exe" "D:\project\verify_pg_special.py"
Remove-Item Env:\PGPASSWORD_SUPER
```

**第一轮（18 PASS / 2 FAIL，其中 2 FAIL 已查明为脚本 bug）关键输出：**

```
[PASS] 创建临时验证库 bk_verify_93f44516
[PASS] alembic heads（无 cp936 解码错误）        0002_identity_constraints (head)
[PASS] upgrade head（0001 -> 0002）              ok
[PASS] downgrade base（回到空库）                 ok
[PASS] 再次 upgrade head（可重复）                ok
[PASS] transactions 唯一约束存在                  uq_transactions_user_external_tx_id
[PASS] candidates 唯一约束存在                    uq_candidates_user_external_tx_id
[PASS] 候选复合索引存在                            ix_candidates_user_identity_key ix_candidates_user_merchant_order
[PASS] identity_key 无 UNIQUE（弱指纹）           unique index count=0
[PASS] 跨用户相同 external_tx_id 允许             ok
[PASS] NULL external_tx_id 可多条                 ok
[PASS] login_identities FK 为 CASCADE(c)         login_identities_user_id_fkey|c
[PASS] categories.user_id FK 为 SET NULL(n)      confdeltype=n
[PASS] 删除用户后 login_identities 级联清空        remaining=0
[PASS] 删除用户后 transactions 级联清空            remaining=0
[PASS] 删除用户后 categories.user_id 置 NULL      user_id=''
[PASS] PG 引擎启用 pool_pre_ping + pool_recycle   pre_ping= True recycle= 1800
DROP DATABASE bk_verify_93f44516 -> rc=0
```

**第二轮修正脚本（确认唯一约束真实拦截）：**

```
[PASS] 同用户重复 external_tx_id 被拒绝   rc=1 | 错误: 重复键违反唯一约束"uq_transactions_user_external_tx_id"
[PASS] 拒绝后库中仍只有 1 条 TX-A         count=1
DROP DATABASE bk_verify2_a89b23bb -> rc=0
```

**第三轮修正脚本（PG 上一致性 + 输入边界 + 候选行为）：**

```
=== 建临时库 bk_verify3_495907a3 === rc=0
=== 在 PG 上 upgrade head === rc=0
    INFO  [alembic.runtime.migration] Context impl PostgresqlImpl.
    INFO  [alembic.runtime.migration] Will assume transactional DDL.
    INFO  ... Running upgrade  -> 0001_initial, Backend Foundation v1.2 ...
    INFO  ... Running upgrade 0001_initial -> 0002_identity_constraints, D6 external transaction identity constraints ...

TABLES_IN_METADATA=6
TOTAL_DIFFS=0

LONG_EMAIL_STATUS=422
NORMAL_REGISTER_STATUS=201
PWD73_STATUS=422
PWD72_STATUS=201
DUP_REGISTER_STATUS=409 DETAIL=email_taken
LOGIN_STATUS=200
CAND_CREATE_STATUS=201
CAND_STATUS_IN_DB=pending
CAND_DUP_STATUS=409 DETAIL=candidate_identity_conflict

=== 清理：DROP 临时库 ===
  DROP DATABASE bk_verify3_495907a3 -> rc=0
```

## 5.6 端口与防火墙

```powershell
Get-NetTCPConnection -State Listen -LocalPort 8000,8001,5432
#   8000 = 监听 [::]            by python (PID 16468)
#   8001 = 未监听
#   5432 = 监听 [::1, 127.0.0.1] by postgres (PID 14076)      <-- 仅本机，已达标

netsh advfirewall firewall show rule name=all
#   Bookkeeper API 8001 (LAN 192.168.5.0/24): Enabled=Yes Direction=In Profiles=Domain,Private
#                                             RemoteIP=192.168.5.0/24 LocalPort=8001
#   5432: 无任何入站放行规则

Invoke-WebRequest http://127.0.0.1:8000/ -UseBasicParsing
#   HTTP 200 / 26451 bytes
```

---

# 六、最终源码 SHA

| 项 | 值 |
|---|---|
| **最终源码 SHA** | **`ecb692ccd579078aee7c70fc8a36a6f566aad017`** |
| 提交时间 | 2026-10-15T03:33:57Z |
| 包含的整改提交 | `9927e7e7672c37ab91d5448644cb3f5b63a35e17`（fix，`ahead_by=1`） |
| 工作区一致性 | 与远程 master **1569 / 1569 文件 blob SHA 逐字节一致**，`to fetch = 0` |
| 工作区 `.git` | **无**（未 `git init`，未伪造历史，符合要求） |

---

# 七、Phase 1–5 最终 PASS 建议

## **建议：PASS（附 1 项待观察 + 1 项保留风险）**

**依据**

1. **两项阻断项均已彻底消除并获双环境验证**：B-1 在**真实中文 Windows + PostgreSQL 16.10** 上完成迁移全链路（此前该路径完全不可用）；B-2 在配置与 Token 两个层面共 **20 项**（7 配置 + 13 JWT）全部符合预期，且生产基线不破坏正常功能。
2. **12 项重要项中 11 项完全通过、1 项（I-11）参数级通过**，其唯一未证部分属**运行时观察类**证据缺口，不构成代码缺陷。
3. **全部关键结论均以动态实测支撑**，且**未发现任何新的实现缺陷**；本轮所有 FAIL 经查证**均系我方复核脚本自身问题**，已修正复现。
4. **整体验收（Android 边界 + 端口/防火墙）全部达标**，其中 PostgreSQL **5432 已收敛为 `::1, 127.0.0.1`**，满足「仅本机监听」要求。
5. 冻结决策 **D1–D6 未被破坏**：D3 只读边界经四方法（POST/PUT/PATCH/DELETE=405）+ 新增守护测试；D5 前缀与端口口径未变（仅新增两个错误码 `409 candidate_identity_conflict`、`429 rate_limited`）；D6 唯一约束落地且**弱指纹 `identity_key` 未被误加唯一约束**（此点处理得当）。

**附条件（不影响 PASS 判定，但需在后续阶段闭环）**

- **待观察**：I-11 的 PG 长期运行/空闲回收实测（Phase 6 服务化后补证）。
- **保留风险（按指令）**：**I-6 注册接口仍以 `409 email_taken` 暴露账号存在性** —— 按任务要求「不自行修改对外 API 契约」，本轮**维持现状并记录为保留风险**。已有限流（5 次/分/IP）与登录侧时序消除作为缓解；若要根治需 Owner 决策（如「注册统一 201 + 邮箱验证」），届时需同步 Android 文案映射与任务书验收口径。

---

# 八、进入 Phase 6 前仍需完成的事项

| # | 事项 | 责任方 | 说明 |
|---|---|---|---|
| 1 | **Windows 服务正式托管**：以 NSSM 或任务计划程序包装 uvicorn（`--host 0.0.0.0 --port 8001`），配置开机自启、崩溃自动重启、stdout/stderr 落盘到 `logs/` | Phase 6 | 本轮**未执行**（按任务要求不提前部署）。NSSM 当前**未安装** |
| 2 | **备份 / 恢复演练**：`pg_dump` + 恢复 dry-run，验证数据目录 `D:\pgsql\data` 的备份可用性 | Phase 6 | 本轮**未涉及** |
| 3 | **补证 I-11**：服务化后让服务空闲运行 ≥ 2 × `pool_recycle`(1800s) 周期，确认无 `OperationalError` 且连接被回收重建 | Phase 6 | 本轮**参数级已通过**，运行证据待补 |
| 4 | **部署环境变量落地方式定稿**：Windows 服务场景建议用服务参数/进程环境变量而非 `server/.env`（`.env` 已真实支持且经 9 项验证，但服务化下环境变量优先级更高更稳）；确认 `BK_ENV=production` + 32 字节以上随机 `BK_TOKEN_SECRET` + 显式 `BK_DATABASE_URL` | Phase 6 | 本轮已验证该基线会**拒绝启动**不满足的配置 |

**无需在本轮处理**：S 系列建议项（按任务要求「不擅自扩大范围」）；`.env`/密钥文件入库风险（仓库内已确认**不存在任何真实密钥**，`.gitignore` 覆盖 `.env`、`config.local.*`、`*.key`、`server/logs/`、`server/*.db`）。

---

# 九、声明

- 本报告**不含**任何真实密码、密钥或令牌。所有配置测试均使用**显式临时值**（如 `VERIFY-ONLY-test-secret-32bytes-min!!`）；PostgreSQL 超级用户密码由 Owner 在本机终端以 `Read-Host -AsSecureString` 输入，**仅存在于本机进程内存**，未进入对话、报告或任何日志文件。
- 数据库专项**全部在独立临时验证库**（`bk_verify_*` / `bk_verify2_*` / `bk_verify3_*`）中进行，**每个库在验证结束均已 `DROP DATABASE`**（rc=0）；**未创建任何业务库/业务表、未执行账本导入、未触碰真实账单数据**。
- 全程**未修改任何业务代码**；未执行 `git commit/push`、未建分支、未 `git init`；工作区仅保留本机运行时产物（`.venv`、`logs`、`server/logs`、`.pytest_cache`）。
- 所有「已通过」结论均由本机**实际执行**产生；无法实测的事项已在 §4 明确标记为**尚缺证据**，**未以推断宣布 PASS**。

**报告结束** — 执行者：DSH Agent ｜ 基线 SHA：`ecb692ccd579078aee7c70fc8a36a6f566aad017`

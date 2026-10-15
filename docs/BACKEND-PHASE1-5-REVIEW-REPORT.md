# BACKEND-PHASE1-5-REVIEW-REPORT.md

**Bookkeeper Backend Foundation v1.2 · Phase 1–5 总 Review 报告**

| 项目 | 值 |
|---|---|
| 报告日期 | 2026-10-15（本地时间） |
| Review 基线 | GitHub master **`5cbee0705e85e4dc02421b3c020f549059cc05d5`**（本地已校准为逐字节一致，1558/1558 blob SHA 匹配） |
| 审查范围 | `server/` 全部 56 个文件（api / core / models / schemas / services / database / workers / migrations / tests） |
| 审查方式 | 三线并行静态审查 + **动态复现验证**（真实 HTTP 请求、pytest、alembic CLI、内存 SQLite/TestClient 实测） |
| 执行者 | DSH Agent（会话 session-135bf5bb-a58e-4334-b5e2-5122d8eea705） |
| 只读边界 | **未修改任何受审源码文件**、未 git 提交/建分支、未创建业务库表、未执行真实迁移、未导入任何数据 |

---

## 一、总体结论

**代码工程质量整体良好**：分层清晰、D3/D5/Phase 5 三条冻结边界经动态实测均成立、模型与迁移零差异、越权防护到位。**但存在 2 项必须在部署前处理的阻断级问题**，其中 `alembic.ini` 编码缺陷会直接使 D1 的迁移部署路径在目标 VM 上不可用。

| 级别 | 数量 | 是否阻断部署 |
|---|---|---|
| **阻断** | **2** | 是（B-1 阻断迁移；B-2 阻断生产安全基线） |
| **重要** | **10** | 否，但应在最终部署测试前处理 |
| **建议** | **13** | 否，可排期 |

**测试基线实况**：`pytest -q` → **`1 failed, 17 passed`**。失败项即阻断级 B-1，属配置缺陷而非测试缺陷。**当前交付验证无法全绿。**

---

## 二、阻断级问题（2 项）

### B-1 · `alembic.ini` 中文注释导致目标 VM 上迁移全链路不可用 ★最高优先

| 项 | 内容 |
|---|---|
| **位置** | `server/alembic.ini:5-6`（两行中文注释） |
| **机制** | 文件为 UTF-8（含 66 个非 ASCII 字节、无 BOM）；alembic 1.20 在 `alembic/util/compat.py:130` **硬编码** `file_config.read(file_argument, encoding="locale")`；`locale` 在中文 Windows 上为 **cp936** → `UnicodeDecodeError: 'gbk' codec can't decode byte 0xa7 in position 120` |
| **影响面** | **不只是测试问题**：`alembic heads` / `alembic upgrade head` 等**所有** alembic CLI 命令同样崩溃。D1 冻结的「Windows 原生 + PostgreSQL + 迁移」部署路径在目标 VM 上**不可执行** |
| **复现证据** | ① `pytest tests/test_migrations.py` → `1 failed`；② `python -m alembic heads` → 同一 `UnicodeDecodeError`（堆栈落于 `command.py:645 in heads`）；③ `PYTHONUTF8=1` **无效**（`encoding="locale"` 走 `locale.getencoding()`，实测仍为 cp936，与实验一致） |
| **反证** | 将 `alembic.ini` 复制为纯 ASCII 后，`alembic -c <副本> heads` **立即成功** → `0001_initial (head)`，exit 0 |
| **为何 Codex 侧未暴露** | 若开发机为英文 Windows（cp1252），它能"解码"任意字节（仅乱码不报错）；**cp936 才会抛异常**。属**只在中文 Windows 暴露的平台相关缺陷** |
| **最小修复** | 把 `alembic.ini:5-6` 两行中文注释改为纯 ASCII 英文（**仅改注释，不改任何配置语义**）。备选：项目约定强制 UTF-8 运行环境（但对 alembic 的 `encoding="locale"` 不生效，**不可行**，故必须改文件） |

### B-2 · 公开默认 JWT 密钥 + 未强制 `exp` → 生产误配置时认证可被绕过

| 项 | 内容 |
|---|---|
| **位置** | `server/app/core/config.py:18,56`（默认密钥）；`server/app/main.py:36-39`（仅 WARNING）；`server/app/core/security.py:44-51`（`decode_token` 不强制 exp） |
| **机制** | ① 默认密钥 `dev-insecure-secret-change-me-...`（40 字节）是**仓库内公开常量**；② 非 dev 环境使用默认密钥**只打 warning、不阻断启动**；③ `decode_token` 未 `require` exp，**无 exp 的 token 会被接受** |
| **复现证据（我独立复现）** | 用公开默认密钥签发 `{"sub":"any-user-id-i-did-not-authenticate","iat":...}`（**无 exp**）→ `decode_token` 返回该 sub，**被接受 = True**。对照组：过期 token 被正确拒绝（None）→ 证明 exp 校验存在但**非强制** |
| **实际可利用性（如实说明）** | `User.id` 为 `String(32)` 随机 `new_id`，**不可枚举**，故攻击者难以直接冒充他人；危害主要在「生产忘记设置 `BK_TOKEN_SECRET`」这一**运维误配置**场景下认证体系失去意义 |
| **为何仍判阻断** | 安全默认值原则：密钥非秘密 + 不强制过期 + 仅告警，三者叠加使「一次配置疏忽 = 认证失效」，属发布前必须消除的失败模式 |
| **正向对照（已做对的部分）** | 算法固定**有效**：`alg=none` 与 `HS384` 构造的 token 均被拒绝（实测均为 None） |

**修复口径建议（二选一，供裁决）**
- **口径 A（推荐，强约束）**：`env != dev` 且使用默认密钥时**启动即 raise 拒绝运行**；同时 `decode_token` 增加 `options={"require": ["exp","iat"]}`。
- **口径 B（宽松）**：保留 warning，但强制所有 token 必须带 `exp`，并将启动日志升级为 ERROR 且纳入 `/health` 的 degraded 状态。

---

## 三、重要级问题（10 项）

| # | 位置 | 问题 | 证据 / 影响 |
|---|---|---|---|
| I-1 | `server/app/models/transaction.py`、`candidate.py` | **`external_tx_id` 无唯一约束** —— D6 的幂等身份设计被弱化 | **PostgreSQL 方言 DDL 实证**（alembic 离线模式，未连库未建表）：`transactions.external_tx_id VARCHAR(64)` 仅有普通索引 `ix_transactions_external_tx_id`（**非 UNIQUE**）；`candidates.external_tx_id` **无索引亦无约束**；**全库唯一约束仅 1 个**（`uq_login_identity_type_identifier`）。无法在数据库层阻止同一笔外部交易重复入库 |
| I-2 | `server/app/database/connection.py` | SQLite 下 `PRAGMA foreign_keys=0`（未开启）→ **级联删除失效**（`ondelete="CASCADE"` 形同虚设），且与 PostgreSQL 行为不一致 | 双栈行为分叉，测试结果无法代表生产 |
| I-3 | `server/app/core/config.py` vs `server/.env.example:3` | **`.env` 未实现加载**（无 dotenv、无手工解析），但示例文件指引「复制为 server/.env」→ 用户照做后**配置静默失效** | grep 确认全仓无 `load_dotenv`/`.env` 解析；README:61 的启动命令亦无 `--env-file` |
| I-4 | `server/app/schemas/candidate.py:24` | **`CandidateCreate.status` 客户端可自定义** → 审核状态机可被绕过 | 实测传 `status=confirmed` **落库 201**；应服务端强制初始状态 |
| I-5 | `server/app/services/auth_service.py:66` | **登录时序枚举**：账号不存在时**短路跳过 bcrypt 校验** | 实测 **523.9ms vs 15.5ms（34× 差异）**；可用于批量探测已注册邮箱 |
| I-6 | `server/app/api/v1/auth.py:21` | 注册冲突返回 **409 + 明文 `email_taken`** → 泄露账号存在性 | 与 I-5 叠加构成完整账号枚举面 |
| I-7 | 全局 | **零速率限制**（注册/登录无任何限流或锁定） | 配合 I-5/I-6 可被批量爆破；对外暴露后风险放大 |
| I-8 | `server/app/core/security.py:19-27` | **bcrypt 72 字节静默截断** | 实测 `a*72`、`a*73`、`a*100` **均可通过同一哈希校验**；长密码用户以为更安全实则无效 |
| I-9 | `server/app/schemas/auth.py:15` vs `login_identity.py:24` | 请求体 `email` **无 `max_length`**，而 DB 列为 `String(255)` | SQLite 下超长邮箱 201 通过；**PostgreSQL 将报 value too long → 500**（目标环境必现） |
| I-10 | `server/tests/test_candidates_import_tasks.py:62` | **D3 只读边界缺测试守护**：`test_transactions_empty_and_read_only` 仅断言 GET 返回空列表，无写方法拒绝的断言 | 虽实测写方法返回 405，但无回归保护，未来易被破坏 |

---

## 四、建议级问题（13 项）

| # | 位置 | 建议 |
|---|---|---|
| S-1 | `security.py:44` | `jwt.decode` 增加 `require: ["exp","iat"]`，并校验 `typ`/`aud`（当前算法固定有效，但缺少声明级约束） |
| S-2 | `auth_service.py` 注册路径 | 并发注册未捕获 `IntegrityError` → 高并发下可能 500 而非 409 |
| S-3 | 全局 | 无 token 撤销/登出机制（仅靠 TTL 过期）→ **改密码后旧 token 在 24h 内仍有效** |
| S-4 | `schemas/*.py` | 枚举字段缺 `Literal`/`Enum` 校验（如 status、type） |
| S-5 | 各 `api/v1/*.py` | 错误响应结构不一致（有的 `{"detail": str}`，有的 422 数组） |
| S-6 | 列表接口 | 分页排序未加 `id` 兜底 → 同值排序结果不稳定 |
| S-7 | `services/*.py` | service 层直接 `commit`，冲突未映射为 409（HTTP 语义泄漏到 service） |
| S-8 | `services/import_task_service.py` | 创建 import task 时携带副作用，骨架阶段宜纯化 |
| S-9 | `main.py` | 未配置 CORS（若 Android/Web 跨域直连需明确策略） |
| S-10 | `main.py` `/health` | 不探测数据库连通性（当前仅进程存活；建议保留轻量但可选 DB 探活） |
| S-11 | `server/README.md` | 部分路径/步骤与实际（如 `.env` 加载、8001 端口）已过时 |
| S-12 | `tests/test_auth.py:66-69`、`tests/conftest.py:18-23` | **测试假绿**：仅断言 401 而不校验 `detail`/`WWW-Authenticate`；未覆盖禁用用户、超长密码、默认密钥、限流；conftest 用 SQLite 掩盖 PG 列长与并发约束差异，且沿用真实 `load_settings` → **永不暴露密钥缺失** |
| S-13 | `migrations/env.py` | 建议显式声明 `compare_type=True` 等校验选项，防模型/迁移悄悄漂移 |
| S-14 | `.gitignore` | **`server/logs/`（`config.py` 默认日志目录）与仓库根 `logs/` 未被忽略**（`.gitignore` 仅覆盖 `deploy/logs/`）→ 运行日志会被 git 视为未跟踪文件；建议补忽略规则（本轮 Review 已实际产生 `server/logs/backend.log`，实测未被忽略） |
| S-15 | `migrations/versions/0001_initial.py` | PG DDL 实测所有时间列为 **`TIMESTAMP WITHOUT TIME ZONE`**，而模型层用 `utcnow` 写入 UTC → 建议统一时区语义（`TIMESTAMP WITH TIME ZONE` 或明确全链路 UTC 约定），避免跨时区/夏令时误算 |
| S-16 | `migrations/versions/0001_initial.py` | `transactions.category_id` 外键为 `NOT NULL` 且**无 ON DELETE 策略**（默认 NO ACTION，删除 category 会被拒绝），与 `candidates.user_id` 的 `CASCADE`、`categories.user_id` 的 `SET NULL` 策略不一致；建议明确各 FK 的删除语义 |

---

## 五、已验证通过项（正向结论，勿在整改中破坏）

| 项 | 验证方式与结果 |
|---|---|
| **D3 数据边界** | `transactions` **无任何写路径**；对写方法实测返回 **405** ✓ |
| **D5 路径前缀** | 12 条业务路由**全部**位于 `/api/v1`，**无重复前缀**（如 `/api/v1/api/v1`）✓ |
| **Phase 5 骨架边界** | `workers/base.py` 仅 ABC + `NotImplementedError`；全 `app/` **无网络库引用、无后台任务** ✓ |
| **越权防护** | 三处 `get_*` 单条查询均带 `user_id` 过滤；services 层 list/get **全部**带 `user_id` ✓ |
| **分层纪律** | api 层**无**直接 ORM 查询（均经 service）✓ |
| **模型 ↔ 迁移一致性** | `compare_metadata` 实测 **0 差异**；`downgrade` 对称可回滚 ✓ |
| **JWT 算法防护** | `alg=none`、`HS384` 均被拒绝 ✓；**未来 `iat` 亦被拒绝** ✓ |
| **禁用用户拦截** | 实测：被禁用用户携有效 token 访问返回 **401** ✓ |
| **路由注册** | 12 个业务端点 + `/health` 全部注册且可访问（404 对照组、422 校验、401 鉴权均符合预期）✓ |
| **应用可运行** | `uvicorn app.main:app` 启动正常，`/health` → 200 `{"status":"ok"}`，version `0.1.0-foundation` ✓ |

---

## 六、与 D1–D6 冻结决策的一致性

| 决策 | 结论 |
|---|---|
| D1 Windows 原生部署 | ⚠️ 架构符合，但 **B-1 使迁移路径在 Windows 中文环境不可用** |
| D2 复用现有 `server/` | ✅ 符合（未新建工程） |
| D3 不上传账本数据 | ✅ 符合（实测无写路径；但见 I-10 缺测试守护） |
| D4 Android 登录 UI | 属 android/ 范围，本轮未审 |
| D5 `/api/v1/` 前缀 | ✅ 完全符合 |
| D6 `external_tx_id` 身份设计 | ⚠️ 字段保留，但**唯一约束缺失**（I-1）弱化了幂等语义 |

---

## 七、修复优先级建议

1. **B-1（必做，改动极小）**：`alembic.ini:5-6` 中文注释改 ASCII → 迁移链路恢复，测试转全绿
2. **B-2（必做）**：按口径 A 或 B 加固密钥与 exp
3. **I-1 / I-2 / I-9（必做）**：这三项**只在 PostgreSQL 上暴露**，直接关系目标环境正确性
4. **I-3（必做）**：要么实现 `.env` 加载，要么修正文档，避免配置静默失效
5. **I-4 ~ I-8、I-10（应做）**：安全与边界加固
6. S 系列：排期处理

---

## 八、验证方法与可复现证据（审计用）

```powershell
# 测试基线（复现 B-1）
cd D:\bookkeeper-backend\server
& ..\.venv\Scripts\python.exe -m pytest -q                      # -> 1 failed, 17 passed
& ..\.venv\Scripts\python.exe -m pytest tests/test_migrations.py -q   # 失败点
& ..\.venv\Scripts\python.exe -m alembic heads                  # 同一 UnicodeDecodeError（CLI 亦崩）
$env:PYTHONUTF8="1"; & ..\.venv\Scripts\python.exe -m pytest tests/test_migrations.py -q   # 仍失败（证明非 locale 开关可解）
# 反证：ASCII 副本可正常工作（未改原文件）
# -> alembic -c <ASCII 副本> heads  =>  0001_initial (head)

# HTTP 端点实测
# GET /health -> 200 {"status":"ok"}；GET /api/v1/nonexistent -> 404；
# POST /api/v1/auth/register|login -> 422；其余业务端点 -> 401 missing_token

# 安全证据（独立复现，仅内存操作）
# 用公开默认密钥签发无 exp token -> decode_token 接受（永不过期）
# bcrypt: a*72 / a*73 / a*100 均通过同一哈希校验
```

**本地只读核查脚本与证据**：`D:\project\gh-sync-check.ps1`、`gh-sync-incremental.ps1`、`check_routes2.py`、`http_probe.py`、`verify_security_findings.py`

---

## 九、声明

- 本报告**不含**任何密码、密钥、令牌的真实值（B-2 中引用的默认密钥为**仓库内公开的不安全常量**，列出以便定位，非秘密）。
- 全程**未修改任何受审源码文件**；未执行 `git add/commit/push`、未建分支；未创建业务库表、未执行真实迁移、未导入账本数据。
- 审查中的动态验证使用**内存 SQLite 与 pytest `tmp_path` 临时库**，以及本机回环 HTTP 请求，未触碰任何真实数据。
- 审查过程触发 `setup_logging` 向 `server/logs/backend.log` 追加了运行日志（属运行产物，非源码改动）。

**报告结束** — 基线 `5cbee0705e85e4dc02421b3c020f549059cc05d5`｜执行者：DSH Agent

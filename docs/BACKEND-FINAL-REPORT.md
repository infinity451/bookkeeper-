# Bookkeeper Backend · VM 环境准备 + 源码同步核实 + Phase 1–5 总 Review · 完整汇报

| 项 | 值 |
|---|---|
| 汇报日期 | 2026-10-15（本地时间） |
| 目标 VM | **DESKTOP-7I6UMLR** / **192.168.5.121** |
| 执行者 | DSH Agent（会话 session-135bf5bb-a58e-4334-b5e2-5122d8eea705） |
| 源码基线 | GitHub `infinity451/bookkeeper-` master @ **`5cbee0705e85e4dc02421b3c020f549059cc05d5`** |
| 本汇报覆盖 | ① VM 环境准备（含 PostgreSQL）② 源码同步核实 ③ Phase 1–5 总 Review ④ 待办与交付物 |
| 执行边界 | 全程未修改任何业务代码、未 git 提交/建分支、未创建业务库表、未执行真实迁移、未导入任何账本数据 |

---

# 第一部分 · 目标 VM 环境准备结果

## 1.1 硬件与系统（实测）

| 项 | 实测值 | 与任务书基线 |
|---|---|---|
| 主机名 / IP | DESKTOP-7I6UMLR / **192.168.5.121**（/24，网关 192.168.5.254） | ✅ IP 逐字一致 |
| 操作系统 | Windows 10 **专业版** 22H2，Build **19045.6466**（x64），Client 安装类型 | ⚠️ 基线未指定版本 |
| 虚拟化 | QEMU（i440FX + PIIX），HypervisorPresent=True | — |
| CPU | Intel Xeon Gold 6133 @2.50GHz，**2 路 × 2 核 = 4 逻辑处理器** | ⚠️ 数值达基线，**物理核仅 2 核** |
| 内存 | **32.00 GB**（汇报时可用 22.86 GB），2×16GB QEMU | ✅ 完全一致 |
| 磁盘 | C: 119.35GB（**可用 47.25GB**）／D: 179.98GB（**可用 154.36GB**），合计 **299.33GB** | ⚠️ 总量一致，**双盘分布** |
| 补丁 | KB5126256(2026-09-09)、KB5071982 / KB5071959(2026-08-31) 等，近期持续更新 | ✅ 健康 |
| 端口保留段 | 仅 5357 / 5985 / 47001（8000/8001/8080 均不受限） | — |

## 1.2 Python 运行环境

| 项 | 值 |
|---|---|
| 解释器 | **Python 3.12.10** — `C:\Program Files\Python312\python.exe`（另有 3.9.13，PATH 含 WindowsApps 别名占位符） |
| 调用规约 | 一律用 `py -3.12` 或绝对路径，**避免误用 3.9 / Store 别名** |
| venv | **`D:\bookkeeper-backend\.venv`**（Python 3.12.10） |
| 运行依赖（`server/requirements.txt`） | fastapi **0.141.1**｜uvicorn **0.52.4**｜sqlalchemy **2.0.54**｜alembic **1.20.0**｜pyjwt **2.15.1**｜bcrypt **4.3.0**｜psycopg[binary] **3.3.6** |
| 传递依赖 | starlette 1.8.0｜pydantic 2.14.1｜pydantic-core 2.50.1｜anyio 4.15.1｜h11 0.16.0｜click 8.5.0｜idna 3.20｜typing-extensions 4.16.0｜typing-inspection 0.4.4｜annotated-types 0.8.0｜annotated-doc 0.0.5｜Mako 1.4.3｜MarkupSafe 3.0.4｜greenlet 3.5.6｜tzdata 2026.5 |
| 测试依赖（`server/requirements-dev.txt`，仅 Review 用） | pytest **8.4.2**｜httpx **0.28.1**（仓库明确说明 VM 运行环境不需要） |

## 1.3 PostgreSQL（已安装并验证）

| 项 | 实测值 |
|---|---|
| 版本 | **PostgreSQL 16.10**（EDB 官方包，Authenticode 签名有效，签名者 `CN=EnterpriseDB Corporation`） |
| 安装包 | `D:\pgsql-installer\postgresql-16.10-1-windows-x64.exe`（340.87 MB / 357,432,712 字节） |
| 程序目录 | `C:\Program Files\PostgreSQL\16` |
| 数据目录 | **`D:\pgsql\data`**（规避 C 盘仅余 47GB 的风险） |
| Windows 服务 | **`postgresql-x64-16`** / Status=**Running** / StartType=**Automatic** |
| 服务账号 | **`.\pgservice`** — 专用低权本地账号（创建后显式移出 Administrators，并授予 `SeServiceLogonRight`；未使用 NetworkService/LocalSystem） |
| 监听配置 | `postgresql.conf` → `listen_addresses = 'localhost'`（**无 BOM** UTF-8 写出；原文件备份为 `postgresql.conf.bak-dsh`） |
| **生效状态** | ⚠️ 配置已写入但**尚未生效**：实际仍监听 `0.0.0.0` / `::`，需执行 `Restart-Service postgresql-x64-16` |
| `pg_hba.conf` | 4 条 host 条目**全部限本机**（`local` / `127.0.0.1/32` / `::1/128`），认证方式 `scram-sha-256` |
| 本机可达性 | ✅ `127.0.0.1:5432` TCP 可达 |
| 密码处理 | 全部经 `Read-Host -AsSecureString` 交互输入，二次确认 + 最多 3 次重试；**不落盘、不入日志、不进报告** |

## 1.4 端口与网络（实测终态）

| 端口 | 用途 | 监听状态 | 入站防火墙规则 | 来源限制 |
|---|---|---|---|---|
| **8000** | 静态站点（`C:\bookkeeper-site`） | ✅ 运行中（PID 16468，HTTP 200 / 26451 字节） | `Bookkeeper Website 8000`（Allow / 全 Profile） | Any |
| **8001** | **Backend API** | ✅ 空闲待用（冒烟测试后已释放） | `Bookkeeper API 8001 (LAN 192.168.5.0/24)`（Allow / Domain,Private） | **192.168.5.0/24** |
| **5432** | PostgreSQL | ⚠️ 监听 `0.0.0.0`/`::`（待重启收敛） | **无任何 Allow 规则** ✅ | — |
| 8080 | — | 空闲（过渡期曾用，已释放） | — | — |
| 80 / 443 | 后续 HTTPS 预留 | 空闲 | 无 | — |

- **IP / 网关**：192.168.5.121 / 192.168.5.254（ping 2/2 通，0ms），网络类别 Private
- **远程通道**：`sshd`(22) Running/Automatic｜`WinRM`(5985) Running/Automatic｜`TermService`(3389) Running
- **5432 实际可达性判定**：局域网**不可访问**（无防火墙放行 + `pg_hba` 仅本机条目，两层拦截有效）；重启服务后 `listen_addresses` 再收敛为单层本机绑定

## 1.5 日志、配置与服务托管

| 项 | 结论 |
|---|---|
| 日志目录 | `D:\bookkeeper-backend\logs`（已验证可写，冒烟日志实际落盘）；`config.py` 默认 `BK_LOG_DIR=./logs` → 解析为 `server/logs/`，实测运行产生 `server/logs/backend.log` |
| 配置方式 | 环境变量驱动（前缀 `BK_`）：`BK_ENV` / `BK_DATABASE_URL` / `BK_TOKEN_SECRET` / `BK_TOKEN_TTL_MINUTES` / `BK_LOG_DIR` / `BK_LOG_LEVEL`；模板见 `server/.env.example` |
| ⚠️ 配置注意事项 | `config.py` **只读环境变量、不加载 `.env` 文件**，但 `.env.example` 指引"复制为 `server/.env`" → 照做后**配置静默失效**（见 Review I-3） |
| 仓库密钥审计 | ✅ 仓库内**不存在**任何真实 `.env` 或密钥文件（仅 `.env.example` 占位符）；`.gitignore` 已忽略 `.env` / `deploy/.env` / `config.local.*` / `*.key` |
| 服务托管（建议） | **推荐 NSSM**（未安装）：包装 uvicorn 为 Windows 服务，支持开机自启 + 崩溃重启 + 日志重定向。**备选（零依赖）**：任务计划程序「启动时 + 无论是否登录 + 最高权限」。`sc.exe` 可用；**本阶段均未安装/未注册** |

---

# 第二部分 · 源码同步核实结果

## 2.1 远程仓库权威状态

| 项 | 值 |
|---|---|
| 仓库 | `infinity451/bookkeeper-`（**private**，默认分支 master，仅 1 个分支） |
| **当前 master HEAD** | **`5cbee0705e85e4dc02421b3c020f549059cc05d5`** |
| HEAD 提交时间 | 2026-10-15T02:09:18Z |
| HEAD 提交信息 | `docs(backend-foundation): 报告提交记录改为稳定引用（避免自引用哈希漂移）` |
| 仓库 `pushed_at` | 2026-10-15T02:09:21Z |
| tags | `v0.1.2` → `0c61f104537b` |

## 2.2 Codex 实现提交的历史关系（compare API 判定，非仅看名称）

| 提交 | 时间(UTC) | 在 master 历史中 | compare 结果 | 内容 |
|---|---|---|---|---|
| `ea44841` | 10-14T16:08:38Z | ✅ **是** | `ahead`（ahead_by=3, behind_by=0） | feat(backend): Phase 1+2 后端基础与数据模型 |
| `7b0a436` | 10-14T16:11:06Z | ✅ **是** | `ahead`（ahead_by=2, behind_by=0） | feat(backend): Phase 3+5 认证系统与 Candidate/ImportTask 接口骨架 |
| `e66b8c8` | 10-14T16:20:23Z | ✅ **是** | `ahead`（ahead_by=1, behind_by=0） | feat(android): Phase 4 登录/注册接入 |
| `eb22184` | 10-14T16:21:18Z | ✅ **是** | `identical`（曾是 HEAD） | docs: Phase 1-5 最终实施报告 |
| `ab28951f` | 10-15T02:07:55Z | ✅ 是 | — | feat(config): Backend API 独立地址配置（端口 **8001**） |
| `0dec68d1` | 10-15T02:08:47Z | ✅ 是 | — | docs: 报告更新（8001 端口与地址配置） |
| `5cbee070` | 10-15T02:09:18Z | ✅ **HEAD** | `identical` | docs: 报告提交记录改为稳定引用 |

**结论**：四个目标提交构成**单一线性链**，`behind_by` 全为 0，**无分叉、无未推送孤儿提交**。核查期间远程又前进 3 个提交（含 8001 端口决策落地），已同步跟进。

## 2.3 VM 快照同步（情况 B：远程已含实现、快照较旧）

**同步前差距（blob SHA 逐文件比对）**：`server/` 远程 56 个文件，本地**缺 50 个**（api/v1、models、schemas、services、migrations、tests 全缺）；3 个文件内容不同（`app/main.py`、`README.md`、`requirements.txt`）；应用版本 `0.0.1-skeleton` → `0.1.0-foundation`。

**根因**：原快照取自 codeload tarball，取数时点**早于实现推送**，属快照时点问题，**非代码缺陷**。

**同步过程（两步，均保护本机产物）**：
1. 下载当时 HEAD（`eb22184`）tarball 至临时目录逐文件校验 100% 一致后，用 `robocopy /E`（**不带 `/PURGE`**）覆盖同步
2. 发现远程前进到 `5cbee070` 后，用 **API 增量拉取**（比对 blob SHA → 仅下载差异文件）同步 184 个文件，**0 失败**，每次写入后回算 blob SHA 校验通过

**同步后验证（决定性）**：`remote blobs = 1558`｜`identical = 1558`｜`to fetch = 0`｜`local-only = 0` → **`D:\bookkeeper-backend` 为 master@`5cbee070` 的精确副本**。

**本机产物保护**：`.venv`、`logs`、`server/logs`、`__pycache__`、本机配置全部保留；**未** `git init`、**未**提交、**未**建分支、**未**伪造历史。

**额外清理**：删除 166 个 `review/**/*.png` 乱码名冗余副本（tar 解压时 GBK 误解码 UTF-8 文件名所致；远程 201 个 png 正确名称版本零缺失）。

**依赖跟进**：同步后补装 5 项新运行依赖（sqlalchemy / alembic / pyjwt / bcrypt / psycopg）。

## 2.4 路由注册核实（任务第 4 点）

**重要方法论纠正**：FastAPI 0.141.1 采用 `_IncludedRouter` **延迟路由解析**，`include_router()` 不再把子路由平铺到 `app.routes`。此前「`app.main` 只注册了 `/health`」的观察是**遍历方法与框架版本不匹配**所致，**不是实现缺陷**。

**递归展开后的真实路由表（12 个业务端点）**：

```
/api/v1   POST /auth/register        POST /auth/login
/api/v1   GET  /users/me
/api/v1   GET  /transactions         GET  /transactions/{transaction_id}
/api/v1   POST /candidates           GET  /candidates      GET /candidates/{candidate_id}
/api/v1   POST /import-tasks         GET  /import-tasks    GET /import-tasks/{task_id}
          GET  /health
```

**真实 HTTP 实测**（服务实起于 `127.0.0.1:8001`，version `0.1.0-foundation`）：

| 方法 | 路径 | 状态码 | 判读 |
|---|---|---|---|
| GET | `/health` | **200** | `{"status":"ok"}` |
| GET | `/api/v1/nonexistent-route` | **404** | **对照组**，排除"全路径同码"假象 |
| POST | `/api/v1/auth/register`、`/login` | **422** | 路由存在、请求体校验生效 |
| GET/POST | `/api/v1/users/me`、`transactions`、`candidates`、`import-tasks` | **401** | 路由存在、鉴权生效（`missing_token`） |

---

# 第三部分 · Phase 1–5 总 Review 结论

**审查范围**：`server/` 全部 56 个文件｜**方式**：三线并行静态审查 + 动态复现（HTTP 实测、pytest、alembic CLI、离线 DDL、内存 SQLite）
**测试基线实况**：`pytest -q` → **`1 failed, 17 passed`**（失败项即阻断级 B-1，属配置缺陷而非测试缺陷；**当前交付验证无法全绿**）

## 3.1 阻断级（2 项）

### 🔴 B-1 · `alembic.ini` 中文注释导致目标 VM 上迁移全链路不可用 ★最高优先

- **位置**：`server/alembic.ini:5-6`（两行中文注释，文件为 UTF-8、含 66 个非 ASCII 字节、无 BOM）
- **机制**：alembic 1.20 在 `alembic/util/compat.py:130` **硬编码** `file_config.read(file_argument, encoding="locale")`；中文 Windows 的 `locale` 为 **cp936** → `UnicodeDecodeError: 'gbk' codec can't decode byte 0xa7 in position 120`
- **影响面**：**不只是测试** —— `alembic heads` / `alembic upgrade head` 等**所有** alembic CLI 命令同样崩溃 → **D1 冻结的「Windows 原生 + PostgreSQL + 迁移」部署路径在目标 VM 上不可执行**
- **复现证据**：① `pytest tests/test_migrations.py` → `1 failed`；② `python -m alembic heads` → 同一 `UnicodeDecodeError`（堆栈落于 `command.py:645 in heads`）；③ `PYTHONUTF8=1` **无效**（`encoding="locale"` 走 `locale.getencoding()`，实测仍为 cp936）
- **反证**：将 `alembic.ini` 复制为纯 ASCII 后，`alembic -c <副本> heads` **立即成功** → `0001_initial (head)`，exit 0
- **为何 Codex 侧未暴露**：英文 Windows（cp1252）能"解码"任意字节（仅乱码不报错），**cp936 才抛异常** → 属**只在中文 Windows 暴露的平台相关缺陷**
- **最小修复**：两行中文注释改为纯 ASCII 英文（**仅改注释，不改任何配置语义**）

### 🔴 B-2 · 公开默认 JWT 密钥 + 未强制 `exp`

- **位置**：`server/app/core/config.py:18,56`（默认密钥）；`server/app/main.py:36-39`（仅 WARNING）；`server/app/core/security.py:44-51`（`decode_token` 不强制 exp）
- **机制**：默认密钥 `dev-insecure-secret-change-me-0123456789`（40 字节）是**仓库内公开常量**；非 dev 环境使用它**只告警不阻断启动**（`env` 值无任何校验）；`decode_token` 未 `require` exp；另：忘设 `BK_DATABASE_URL` 会**静默回落到 SQLite**，违背 D1 的 PostgreSQL 部署前提
- **复现证据（独立复现）**：用公开默认密钥签发 `{"sub":"any-user-id-i-did-not-authenticate","iat":...}`（**无 exp**）→ `decode_token` 返回该 sub，**被接受**；对照组：过期 token 被正确拒绝（说明 exp 校验存在但**非强制**）
- **实际可利用性（如实说明）**：`User.id` 为随机 `String(32)`（`new_id`），**不可枚举**，攻击者难以直接冒充他人；危害主要在「生产忘记设置 `BK_TOKEN_SECRET`」的**运维误配置**场景下认证失去意义
- **为何仍判阻断**：安全默认值原则——密钥非秘密 + 不强制过期 + 仅告警，三者叠加属发布前必须消除的失败模式
- **修复口径（二选一）**：
  - **口径 A（推荐）**：`env != dev` 且使用默认密钥时**启动即 raise 拒绝运行**；同时 `decode_token` 增加 `options={"require": ["exp","iat"]}`
  - **口径 B**：保留 warning，但强制所有 token 必须带 `exp`，启动日志升 ERROR 并纳入 `/health` degraded 状态

## 3.2 重要级（10 项）

| # | 位置 | 问题 | 证据 / 影响 |
|---|---|---|---|
| I-1 | `models/transaction.py`、`models/candidate.py` | **`external_tx_id` 无唯一约束** → D6 幂等身份设计被弱化 | **PostgreSQL 方言 DDL 实证**（alembic 离线模式，未连库未建表）：`transactions.external_tx_id VARCHAR(64)` 仅有普通索引 `ix_transactions_external_tx_id`（**非 UNIQUE**）；`candidates.external_tx_id` **无索引亦无约束**；**全库唯一约束仅 1 个**（`uq_login_identity_type_identifier`）→ 数据库层无法阻止同一笔外部交易重复入库。**建议修复**：`UniqueConstraint("user_id","external_tx_id")`（NULL 不参与唯一，兼容未提供值）；另 `candidates.identity_key`（`0001:90`）同样仅普通索引 |
| I-2 | `database/connection.py` | SQLite 下 **`PRAGMA foreign_keys=0`**（未开启）→ 级联删除失效（`ondelete="CASCADE"` 形同虚设），且与 PostgreSQL 行为不一致 | 双栈行为分叉，测试结果无法代表生产（`0001:32/49/73/98/115` 的 CASCADE/SET NULL 在 SQLite 静默失效）。**建议修复**：connect 事件执行 `PRAGMA foreign_keys=ON` |
| I-3 | `core/config.py` vs `server/.env.example:3` | **`.env` 未实现加载**（无 dotenv、无手工解析），但示例指引"复制为 `server/.env`" → 用户照做后**配置静默失效** | 全仓 grep 无 `load_dotenv`/`.env` 解析、requirements 无 python-dotenv；`README.md:61` 启动命令亦无 `--env-file`。**已排除**：不存在 .env 读取路径，故**无 GBK 编码坑** |
| I-4 | `schemas/candidate.py:24` | **`CandidateCreate.status` 客户端可自定义** → 审核状态机可被绕过 | 实测传 `status=confirmed` **落库 201**；应服务端强制初始状态 |
| I-5 | `services/auth_service.py:66` | **登录时序枚举**：账号不存在时**短路跳过 bcrypt 校验** | 实测 **523.9ms vs 15.5ms（34× 差异）** → 可批量探测已注册邮箱 |
| I-6 | `api/v1/auth.py:21` | 注册冲突返回 **409 + 明文 `email_taken`** → 泄露账号存在性 | 与 I-5 叠加构成完整账号枚举面 |
| I-7 | 全局 | **零速率限制**（注册/登录无限流、无失败锁定） | 实测 5 次错误密码无退避；配合 I-5/I-6 可被批量爆破 |
| I-8 | `core/security.py:19-27` | **bcrypt 72 字节静默截断** | 实测 `a*72`、`a*73`、`a*100` **均可通过同一哈希校验** → 长密码用户误以为更安全 |
| I-9 | `schemas/auth.py:15` vs `models/login_identity.py:24` | 请求体 `email` **无 `max_length`**，而 DB 列为 `String(255)` | 实测 300+ 字符邮箱在 SQLite 返回 **201**；**PostgreSQL 将 DataError → 500**（目标环境必现） |
| I-10 | `tests/test_candidates_import_tasks.py:62-67` | **D3 只读边界缺测试守护（假绿）** | 名为 `read_only` 却只断言 GET 返回空列表、**未断言写方法被拒**；且 `total==0` 在空表下即使不过滤 `user_id` 也必通过（**无鉴别力**）；虽实测写方法返回 405，但无回归保护 |
| I-11 | `database/connection.py:21` | **engine 缺 `pool_pre_ping` / `pool_recycle`** | D1 以 Windows 服务长跑时，PostgreSQL 空闲断连会导致 `OperationalError`（SQLite 下不显现）→ Windows 服务化后必现的稳定性问题 |
| I-12 | `tests/test_migrations.py:24,28,32` | **迁移仅经 SQLite 验证且只校验表名** | PostgreSQL 路径**零覆盖**（FK 强制、varchar 长度、Boolean、DateTime 行为）；列/索引/FK/唯一约束**均无断言** → 模型与迁移的一致性（实测 0 差异）**无测试守护**，未来易悄悄漂移 |

## 3.3 建议级（16 项）

| # | 位置 | 建议 |
|---|---|---|
| S-1 | `security.py:44` | `jwt.decode` 增加 `require: ["exp","iat"]`，并校验 `typ`/`aud` |
| S-2 | `auth_service.py` 注册路径 | 并发注册未捕获 `IntegrityError` → 高并发下可能 500 而非 409 |
| S-3 | 全局 | 无 token 撤销/登出机制（仅靠 TTL）→ **改密码后旧 token 在 24h 内仍有效** |
| S-4 | `schemas/*.py` | 枚举字段缺 `Literal`/`Enum` 校验 —— 实测 `candidates?status=BOGUS` 仍返回 **200** |
| S-5 | `api/v1/*.py` | 错误响应结构不一致（`{"detail": str}` vs 422 数组） |
| S-6 | 列表接口 | 分页排序未加 `id` 兜底 → 同值排序结果不稳定；且 `total`/`items` 为**两次独立查询**，非同一快照，高并发下可能出现总数与条目不一致 |
| S-7 | `services/*.py` | service 层直接 `commit`，冲突未映射 409（HTTP 语义泄漏到 service） |
| S-8 | `schemas/import_task.py` | `ImportTaskCreate` **静默忽略未知字段** —— 实测传入 `status=succeeded` 仍落 `pending`（应 `extra="forbid"` 或显式报错） |
| S-9 | `main.py` | 未配置 CORS —— 实测 `app.user_middleware` 为空（Android 原生不受影响，**Web 直连 8001 会被浏览器拦截**） |
| S-10 | `main.py` `/health` | 不探测数据库连通性 |
| S-11 | `server/README.md` | 示例路径仍为 `D:\Learn\bookkeeper\server`（与本机实际不符）；且未记录 401 各 `detail` 码与分页 `limit` 上限 |
| S-12 | `tests/test_auth.py:66-69`、`tests/conftest.py:18-23` | **测试假绿**：仅断言 401 而不校验 `detail`/`WWW-Authenticate`；未覆盖禁用用户、超长密码、默认密钥、限流；conftest 用 SQLite 掩盖 PG 列长与并发约束差异，且沿用真实 `load_settings` → **永不暴露密钥缺失** |
| S-13 | `migrations/env.py` | 建议显式声明 `compare_type=True` 等校验选项 |
| S-14 | `.gitignore` | **`server/logs/` 与仓库根 `logs/` 未被忽略**（仅覆盖 `deploy/logs/`）→ 运行日志会被视为未跟踪文件（本轮已实际产生 `server/logs/backend.log`） |
| S-15 | `migrations/versions/0001_initial.py` | PG DDL 实测所有时间列为 **`TIMESTAMP WITHOUT TIME ZONE`**，模型层写 UTC → 建议统一时区语义 |
| S-16 | `migrations/versions/0001_initial.py` | `transactions.category_id` FK 为 `NOT NULL` 且**无 ON DELETE 策略**（默认 NO ACTION），与 `candidates.user_id` 的 CASCADE、`categories.user_id` 的 SET NULL 不一致 |
| S-17 | `main.py` | **导入即产生副作用**：`load_settings()` / `setup_logging()` 在模块导入时执行（早于 `lifespan`）→ 任何 import（含测试收集）都会初始化日志；建议收敛到 `lifespan` 或工厂函数 |
| S-18 | `migrations/versions/0001_initial.py` | DDL **无 `server_default`**（默认值仅 Python 端，见 `transaction.py:35-38`、`category.py:30-31`、`user.py:20`）→ 未来原生 SQL / ETL 写入会因 NOT NULL 失败 |
| S-19 | `migrations/env.py:50` | 未开启 `render_as_batch` → 后续 ALTER 类迁移在 SQLite 上会失败 |
| S-20 | `data/category_seed.py:52-58,73-78` | 查重**未限定 `user_id IS NULL`** → 用户私有同名类目会被误当系统类目复用致种子缺失；且无唯一约束兜底，并发 SELECT-then-INSERT 可重复插入（现有幂等测试仅覆盖单 session 重入） |
| S-21 | `core/config.py:57` | 非法 `BK_TOKEN_TTL_MINUTES` 在 **import 期**抛 `ValueError`，无友好提示（与 S-17 的导入副作用叠加） |
| S-22 | `migrations/versions/0001_initial.py:39` | 唯一键 `(type, identifier)` **大小写敏感**，仅靠 `auth_service.py:21` 的 `.lower()` 在应用层兜住，数据库层无保障 |

## 3.4 已验证通过项（整改时勿破坏）

| 项 | 验证方式与结果 |
|---|---|
| **D3 数据边界** | `transactions` **无任何写路径**；对写方法实测返回 **405** ✅ |
| **D5 路径前缀** | 12 条业务路由**全部**位于 `/api/v1`，**无重复前缀** ✅ |
| **Phase 5 骨架边界** | `workers/base.py` 仅 ABC + `NotImplementedError`；全 `app/` **无网络库引用、无后台任务** ✅ |
| **越权防护** | 三处 `get_*` 单条查询均带 `user_id` 过滤；services 层 list/get **全部**带 `user_id` ✅ |
| **分层纪律** | api 层**无**直接 ORM 查询（均经 service）✅ |
| **模型 ↔ 迁移一致性** | `compare_metadata(compare_type=True, compare_server_default=True)` 实测 **TOTAL DIFFS: 0**；`downgrade` 对称可回滚 ✅（注：该一致性**无测试守护**，见 I-12） |
| **JWT 算法防护** | `alg=none`、`HS384` 均被拒绝 ✅；**未来 `iat` 亦被拒绝** ✅ |
| **禁用用户拦截** | 被禁用用户携有效 token 访问返回 **401** ✅ |
| **最小攻击面** | `/docs`、`/openapi.json` 实测均 **404**（`docs_url/redoc_url/openapi_url=None` 生效）✅ |
| **无重复前缀** | `/api/v1/api/v1/*` 实测 **404** ✅ |
| **分页上限** | 三处分页均设 `le=200`，无大结果集风险 ✅ |
| **越权测试覆盖** | `test_isolation.py:25` 已覆盖；实测 B 读 A 的候选 → **404** ✅ |
| **Schema 无字段泄漏** | 响应 Schema 不含 `user_id` 等内部字段 ✅ |
| **路由注册** | 12 个业务端点 + `/health` 全部注册且可访问（404 对照组、422 校验、401 鉴权均符合预期）✅ |
| **应用可运行** | `uvicorn app.main:app` 启动正常，`/health` → 200 `{"status":"ok"}`，version `0.1.0-foundation` ✅ |

## 3.5 与 D1–D6 冻结决策的一致性

| 决策 | 结论 |
|---|---|
| D1 Windows 原生部署 | ⚠️ 架构符合，但 **B-1 使迁移路径在中文 Windows 不可用** |
| D2 复用现有 `server/` | ✅ 符合（未新建工程） |
| D3 不上传账本数据 | ✅ 符合（实测无写路径；但 I-10 缺测试守护） |
| D4 Android 登录 UI | 属 `android/` 范围，本轮未审 |
| D5 `/api/v1/` 前缀 | ✅ 完全符合 |
| D6 `external_tx_id` 身份设计 | ⚠️ 字段保留，但**唯一约束缺失**（I-1）弱化幂等语义 |

---

# 第四部分 · 待办与交付物

## 4.1 待办（按责任方）

| # | 事项 | 责任方 | 方式 |
|---|---|---|---|
| 1 | **重启 PostgreSQL 服务**使 `listen_addresses='localhost'` 生效（彻底收敛 5432） | Owner | 管理员 PowerShell 执行 `Restart-Service postgresql-x64-16` |
| 2 | **修复阻断项 B-1**：`alembic.ini:5-6` 中文注释改 ASCII | Codex | 按报告最小修复方案 |
| 3 | **修复阻断项 B-2**：按口径 A 或 B 加固密钥与 exp | Codex | 二选一 |
| 4 | 处理重要级 I-1 / I-2 / I-9（**仅 PostgreSQL 暴露**，与目标环境直接相关） | Codex | — |
| 5 | 处理 I-3（实现 `.env` 加载或修正文档，消除配置静默失效） | Codex | — |
| 6 | I-4 ~ I-8、I-10 与 S 系列 | Codex | 排期 |
| 7 | 可选：安装 NSSM 或注册计划任务，落实 API 服务托管与开机自启 | Owner/部署阶段 | 本阶段未安装 |
| 8 | 可选：更深的真实建表复测（实证 I-2 级联、I-9 的 PG 500） | Owner 授权后由 DSH 执行 | 需创建独立验证库 + postgres 密码 |

**DSH 侧当前无到期未完成待办。**

## 4.2 交付物清单

| 文件 | 位置 | 说明 |
|---|---|---|
| `BACKEND-PHASE0-ENV-REPORT.md` | `D:\project\`（环境准备版）＋ 备份 `.envprep-2026-10-15.md` | 环境准备汇报（含审计命令全集与脱敏声明） |
| `BACKEND-PHASE0-ENV-REPORT.readonly-check-v1.md` | `D:\project\` | 首轮只读环境核查版（存档） |
| `BACKEND-SOURCE-SYNC-REPORT.md` | `D:\project\` | 源码同步核实专报（含 blob SHA 比对方法与证据） |
| **`BACKEND-PHASE1-5-REVIEW-REPORT.md`** | `D:\project\` | **Phase 1–5 总 Review 报告**（分级清单 + D1–D6 一致性 + 修复优先级 + 可复现命令） |
| `BACKEND-FINAL-REPORT.md` | `D:\project\` | **本份完整汇报** |
| `prepare-backend-env.ps1` | `D:\project\` | **需管理员运行**的环境脚本（PG 安装 + 低权账号 + 监听收紧 + 8001 放行 + 5432 不开放 + 自检；密码全交互输入不落盘；**UTF-8 with BOM**） |
| `pg-ddl-0001.sql` | `D:\project\` | PostgreSQL 方言迁移 DDL（离线生成，Review 证据） |
| `gh-sync-check.ps1`、`gh-sync-incremental.ps1` | `D:\project\` | 全量/增量源码比对与同步（blob SHA 级） |
| `verify_security_findings.py`、`http_probe.py`、`check_routes2.py` | `D:\project\` | 安全、HTTP、路由验证脚本 |
| `verify-fetch.ps1`、`fetch-via-codeload.ps1`、`probe-cred.ps1`、`fetch-repo.ps1` | `D:\project\` | 取数相关脚本 |

> 说明：报告均放在 `D:\project` 而非仓库 `docs/`，以保持「仓库 = 远程基线」严格一致；如需入库，建议与 Codex 的修复提交一并提交。

---

# 第五部分 · 关键踩坑与方法论（供后续复用）

| # | 结论 |
|---|---|
| 1 | **非提权会话下 `Get-NetFirewallRule -Direction Inbound` 恒返回 0 条（假阴性）** —— 实测 netsh 显示 299 条。查防火墙必须用 `netsh advfirewall firewall show rule name=all` |
| 2 | **`Start-Process -ArgumentList` 传数组时用空格连接且不自动加引号** —— 含空格路径（`C:\Program Files\...`）必须显式加引号，否则安装器立即 exit 1（本轮 PG 安装首败即此因） |
| 3 | **`New-LocalUser -Description` 上限 48 字符**（超出报参数验证失败） |
| 4 | **含中文的 `.ps1` 必须存为 UTF-8 with BOM** —— 本机 DSH 实际执行 Windows PowerShell 5.1，无 BOM 会按 GBK 误解码并报语法错误；且 `edit`/`write` 工具会丢失 BOM，每次编辑后需检查前 3 字节 `239,187,191` |
| 5 | 本机执行策略禁止运行 `.ps1` —— 须用 `powershell -ExecutionPolicy Bypass -File <path>`；且 `pwsh` 不在 PATH |
| 6 | **`PYTHONUTF8=1` 不能规避 alembic 的 `encoding="locale"`**（后者走 `locale.getencoding()`） |
| 7 | **alembic 离线模式 `alembic upgrade head --sql`** 可在**不连库、不建表**前提下生成指定方言（`Context impl PostgresqlImpl`）的 DDL → 验证 PostgreSQL 约束/列定义的干净手段 |
| 8 | **`github.com` 的 git 端点从该 VM 不可达**（TCP 443 对 20.205.243.166 超时，`git clone` 反复 `early EOF`）；**`codeload.github.com` / `api.github.com` 稳定可用** → 取数走 codeload tarball（支持 Range 断点续传）+ api 增量 |
| 9 | FastAPI 0.141.1 的 `_IncludedRouter` 延迟路由解析 —— 判断路由须递归展开或发真实 HTTP 请求，**不可用 `app.routes` 静态遍历下结论** |
| 10 | Windows PowerShell 5.1 的 `Set-Content -Encoding UTF8` **会写入 BOM** —— 给 PostgreSQL 等外部程序写配置文件须用 `[System.IO.File]::WriteAllText` + `UTF8Encoding($false)` |

---

# 第六部分 · 声明

- 本汇报**不含**任何密码、密钥、令牌的真实值。B-2 中引用的默认密钥为**仓库内公开的不安全常量**，列出仅为便于定位，非秘密。
- 全程**未修改任何业务代码**；未执行 `git add/commit/push`、未建分支；**未创建业务库表、未执行真实数据库迁移、未导入任何账本数据**；未接触真实账单或用户数据。
- 动态验证仅使用**内存 SQLite、pytest `tmp_path` 临时库、本机回环 HTTP 请求**与 **alembic 离线 DDL 生成**，未触碰任何真实数据。
- Review 过程触发 `setup_logging` 向 `server/logs/backend.log` 追加运行日志（属运行产物，非源码改动）；复核确认仓库源码仍与远程基线 **1558/1558 逐字节一致**。

**汇报结束** — 执行者：DSH Agent ｜ 主机：DESKTOP-7I6UMLR ｜ 基线：`5cbee0705e85e4dc02421b3c020f549059cc05d5`

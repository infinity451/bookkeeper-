# Bookkeeper Backend Foundation v1.2 · Phase 6 最终部署与验收报告

| 项 | 值 |
|---|---|
| 报告日期 | 2026-10-15 |
| 目标 VM | **DESKTOP-7I6UMLR** / **192.168.5.121**（Windows 10 专业版 22H2 / Build 19045.6466，locale=cp936） |
| 部署基线 | GitHub master @ **`ecb692ccd579078aee7c70fc8a36a6f566aad017`**（工作区 1569/1569 文件 blob SHA 逐字节一致，无 `.git`） |
| 执行者 | DSH Agent（会话 session-135bf5bb-a58e-4334-b5e2-5122d8eea705） |
| 部署方式 | D1 Windows 原生：Python 3.12 venv + FastAPI/uvicorn + PostgreSQL 16.10 + **NSSM Windows 服务**（未使用 Docker/Caddy/Linux） |
| 端口口径 | 静态网站 8000 ｜ Backend API 8001 ｜ PostgreSQL 5432（仅本机） |

---

# 一、最终源码 SHA

| 项 | 值 |
|---|---|
| **最终源码 SHA** | **`ecb692ccd579078aee7c70fc8a36a6f566aad017`** |
| 部署前核对 | 远程 master 未更新（1569/1569 identical，`to fetch = 0`）；无需重新同步 |
| 工作区状态 | 无 `.git`（未 `git init`、未伪造历史）；仅新增本机运行时产物（`.venv`、`logs`、`.pytest_cache`、`server/.env`）|

---

# 二、Windows 服务配置与实际运行结果

## 2.1 服务定义（NSSM 参数逐项实测）

| 参数 | 实测值 |
|---|---|
| 服务名 / 显示名 | `BookkeeperAPI` / `Bookkeeper Backend API (FastAPI/uvicorn)` |
| `Application` | `D:\bookkeeper-backend\.venv\Scripts\python.exe` |
| `AppParameters` | `-m uvicorn app.main:app --host 0.0.0.0 --port 8001` |
| `AppDirectory` | `D:\bookkeeper-backend\server` |
| **`Start`** | **`SERVICE_AUTO_START`**（开机自启）|
| **`ObjectName`** | **`NT Authority\LocalService`**（内置低权账号，无密码，最小权限）|
| `AppStdout` / `AppStderr` | `D:\bookkeeper-backend\logs\service-stdout.log` / `service-stderr.log` |
| `AppRotateFiles` / `AppRotateBytes` | `1` / `10485760`（10 MB 轮转）|
| **`AppExit Default`** | **`Restart`**（异常退出自动重启）|
| `AppRestartDelay` / `AppThrottle` | `5000` / `5000` |

## 2.2 运行结果

| 检查 | 实测 |
|---|---|
| SCM 状态 | **`Running`** / `StartType=Automatic` |
| 进程结构 | `SCM.ProcessId=14952`（**nssm.exe** 包装进程）→ 实际监听 PID `8748`（**python.exe**，其子进程）|
| 监听 | **`0.0.0.0:8001`** ✅ 符合 `host=0.0.0.0` 要求 |
| `/health` | **HTTP 200 `{"status":"ok"}`** |
| 启动日志 | `backend started **env=production** version=0.1.0-foundation log=D:\bookkeeper-backend\logs\backend.log` |
| 日志错误扫描 | `backend.log` → **0 行 ERROR**；`service-stderr.log` → **0 行错误** |

> **说明（重要）**：NSSM 架构下 `SCM.ProcessId` 记录的是**包装进程 nssm.exe**，实际应用是其**子进程 python.exe**，二者 PID 不同属**正常**。判断服务健康应以「`SCM=Running` + 端口有监听 + `/health` 200」为准，而非比对 PID 是否相等（DSH 初期曾误用后者判据）。

## 2.3 服务重启恢复（实测）

| 项 | 结果 |
|---|---|
| 操作 | `Restart-Service BookkeeperAPI -Force` |
| 结果 | **通过**：监听 PID `7804 → 13092`，`SCM=Running`，`/health` 200 |

## 2.4 异常退出恢复（崩溃自动拉起，实测）

| 项 | 结果 |
|---|---|
| 测试方法 | 强杀**应用进程**（监听 8001 的 `python.exe`，PID 8748），**保留 NSSM 守护进程**（PID 14952）——这才是 `AppExit Default Restart` 真正覆盖的场景 |
| 应用进程 | `8748` → **`12872`**（NSSM 自动拉起新进程）✅ |
| 包装进程 | `14952`（nssm.exe）**全程未变** ✅（证明是新进程由 NSSM 拉起，而非孤儿残留）|
| `/health` | **恢复 200** ✅ |
| **日志痕迹** | `INFO: Started server process [12872]` → `2026-10-15 14:30:57 backend started env=production version=0.1.0-foundation` → `Uvicorn running on http://0.0.0.0:8001` → `GET /health 200 OK` ✅ |
| 采样瞬间的 SCM 状态 | `Paused`（NSSM 重启应用期间的**瞬态**；随后自动恢复）|
| **复核（约 1 分钟后）** | **`SCM=Running`、`ExitCode=0`、监听 PID=12872、`/health` 200、`login` 401、局域网 200** ✅ 进程链 `nssm.exe(14952) → python.exe(8656) → python.exe(12872)` 完整 |

**结论**：**异常退出恢复 ✅ 通过** —— 应用进程被强杀后由 NSSM 自动拉起并恢复服务，守护进程自身保持存活，日志留有完整的 `Finished → Started` 痕迹。

> 运维提示：停止服务务必使用 `Stop-Service`（NSSM 会终止整棵进程树）；**不要**用 `Stop-Process -Id <单个PID>` 强杀包装进程 `nssm.exe`，否则等于杀死"监护人"，会留下孤儿应用进程占住 8001，造成「SCM=Stopped 但端口仍活」的假象（DSH 在初期验证中曾误用此法，已定位并修正）。

## 2.5 生产安全配置

`server/.env`（无 BOM UTF-8，已被 `.gitignore` 忽略）：

| 键 | 值特征 |
|---|---|
| `BK_ENV` | `production` |
| `BK_DATABASE_URL` | 显式 PostgreSQL 连接串（**低权角色 `bk_app`**，非超级用户）|
| `BK_TOKEN_SECRET` | **随机生成 64 字符**（≥32 字节），**全程未回显、未写入报告或日志** |
| `BK_TOKEN_TTL_MINUTES` / `BK_LOG_DIR` / `BK_LOG_LEVEL` | `1440` / `D:/bookkeeper-backend/logs` / `INFO` |

**权限（`Get-Acl` 反查，非 `icacls` 显示）**：
```
Owner: BUILTIN\Administrators
  NT AUTHORITY\SYSTEM         -> FullControl
  NT AUTHORITY\LOCAL SERVICE  -> Read, Synchronize   ← 服务只读（最小权限）
  BUILTIN\Administrators      -> FullControl
  DESKTOP-7I6UMLR\admin       -> FullControl          ← 保留可维护性（可轮换密钥）
```

**部署过程中 DSH 发现并修复的自身脚本缺陷**（均为我方问题，非实现缺陷）：
1. `psql -v ON_ERROR_STOP=1 -c $sql` 传参不可靠 → 改用 psycopg
2. `ALTER ROLE ... PASSWORD` 用参数绑定（`$1`）→ PostgreSQL 不接受，改用 `sql.Literal`
3. 顶部 `$ErrorActionPreference='Stop'` 把外部程序 stderr 日志当终止错误 → 统一 `Invoke-External` 包装
4. `.env` 的 ACL 被收成只读导致自己锁死重跑 → 改为「管理员完全控制 + 服务只读」
5. `icacls` 一次传多个 ACE 会静默丢失 → 改为逐条 `/grant` 并用 `Get-Acl` 反查
6. 长脚本塞进单行命令导致解析错误 → 落成 `.ps1` 文件执行

---

# 三、PostgreSQL 迁移、约束与类目 seed 结果

## 3.1 迁移

| 项 | 结果 |
|---|---|
| 实例 | PostgreSQL **16.10**（服务 `postgresql-x64-16`，Running/Automatic，数据目录 `D:\pgsql\data`）|
| 正式库 | **`bookkeeper`**（owner = 低权角色 **`bk_app`**；`public` schema 所有者亦为 `bk_app`；已回收 `PUBLIC` 权限）|
| 角色属性断言 | `rolsuper=否 / rolcreatedb=否 / rolcreaterole=否 / rolcanlogin=是` ✅ |
| 迁移命令 | `alembic upgrade head`（以 `bk_app` 连接，真实 PG）|
| 结果 | `0001_initial` → **`0002_identity_constraints`** ✅（无 cp936 解码错误）|

## 3.2 结构复核（`_pg_check.py` 独立只读校验，`CHECK_FAILS=0`）

| 检查项 | 结果 |
|---|---|
| 6 张业务表 | `users / login_identities / categories / transactions / candidates / import_tasks` ✅ |
| 迁移版本 | `0002_identity_constraints` ✅ |
| 唯一约束 | `uq_transactions_user_external_tx_id`、`uq_candidates_user_external_tx_id`、`uq_login_identity_type_identifier` ✅ |
| 弱指纹保护 | `candidates.identity_key` **无 UNIQUE 索引**（仅普通+复合索引）✅ |
| 复合索引 | `ix_candidates_user_identity_key`、`ix_candidates_user_merchant_order` ✅ |
| 外键删除语义 | `login_identities.user_id → CASCADE`、`categories.user_id → SET NULL` ✅ |
| 业务表起始为空 | `users / transactions / candidates / import_tasks` 均为 **0 行** ✅（无真实业务数据）|

## 3.3 系统类目 seed

| 项 | 结果 |
|---|---|
| 执行 | `python -m app.data.category_seed`（**迁移中不含 seed，须单独执行**）|
| 首次插入 | **`inserted=91`** ✅（16 个一级 + 75 个二级，与源码口径一致）|
| 幂等性 | 第二次执行 **`inserted=0`** ✅ |
| 系统兜底类目 | `is_system=1` 共 **4** 条（支出「其他→其他」、收入「其他收入→其他」一级+二级各一）✅ |
| 归属 | 系统类目 `user_id IS NULL`（全局类目）✅（4/4）|

## 3.4 数据边界（D3 保持）

未导入任何本地账本、未创建真实用户业务数据、未实现 `Transaction` 写入、未进行云同步。正式库 4 张业务表**起始为空**（实测 0 行），已由 `_pg_check.py` 断言守护。

---

# 四、端口、防火墙、健康检查与生产安全配置验证

## 4.1 端口终态（实测）

| 端口 | 监听地址 | 进程 | 判定 |
|---|---|---|---|
| **8000** 静态网站 | `::` | python | ✅ `GET /` → **HTTP 200 / 26451 bytes** |
| **8001** Backend API | **`0.0.0.0`** | python（uvicorn）| ✅ 本机 `127.0.0.1:8001/health` → 200；**局域网 `192.168.5.121:8001/health` → 200** |
| **5432** PostgreSQL | **`::1, 127.0.0.1`** | postgres | ✅ 仅本机；`192.168.5.121:5432` → **不可达（False）** |

## 4.2 防火墙（`netsh` 全量，非提权对 `Get-NetFirewallRule` 会假阴性）

| 规则 | 实测 |
|---|---|
| `Bookkeeper API 8001 (LAN 192.168.5.0/24)` | Enabled=Yes / Direction=In / Profiles=Domain,Private / **RemoteIP=192.168.5.0/24** / TCP / 8001 ✅ |
| `Bookkeeper Website 8000` | Enabled=Yes / In / 全 Profile / RemoteIP=Any / TCP / 8000 ✅ |
| **5432 入站** | **无任何放行规则** ✅ |

## 4.3 生产安全基线（拒绝启动实测，`D_SECTION_OK` 6/6）

| 场景 | 实测 | 判定 |
|---|---|---|
| production + 仓库公开默认密钥 | `exit=1, ConfigurationError` | ✅ 拒绝启动 |
| production + 缺 `BK_DATABASE_URL` | `exit=1, ConfigurationError` | ✅ 拒绝启动（禁止静默回落 SQLite）|
| production + 短密钥 10 字节 | `exit=1, ConfigurationError` | ✅ 拒绝启动 |
| **production + 密钥 31 字节（边界）** | `exit=1, ConfigurationError` | ✅ 拒绝启动 |
| dev + 全默认（对照） | `exit=0, IMPORT_OK` | ✅ 可启动 |
| production + 完整基线 32 字节 | `exit=0, IMPORT_OK` | ✅ 可启动 |

> 验证方法：临时移开 `server/.env` 后再逐项注入环境变量，确保 `load_settings()` 无法从 `.env` 获得回落值；用**退出码 + stdout 精确匹配 `IMPORT_OK`** 判定（避免 Python traceback 回显源码行造成误判）。`.env` 于验证后自动恢复。

---

# 五、备份与恢复演练证据

| 步骤 | 实测 |
|---|---|
| 备份 | `pg_dump -F c` → `D:\bookkeeper-backend\backups\bookkeeper-<stamp>.dump`（**19.6 KB**，两次独立运行各一份）|
| 恢复 | 建**独立临时库** → `pg_restore --no-owner --no-privileges` **真实恢复** |
| **一致性比对** | 源库：`tables=7 categories=91 uniq_tx=1 uniq_cand=1 version=0002_identity_constraints`<br>恢复库：**完全相同** ✅ |
| 清理 | `pg_terminate_backend` + `DROP DATABASE` → 临时库**已删除**（实测计数为 0）✅ |

> **结论**：备份**确实可恢复**（非仅检查文件存在）。本演练独立执行两次，结果一致。

---

# 六、I-11 长时间运行结果

| 项 | 值 |
|---|---|
| 目的 | 在服务稳定运行、数据库连接空闲条件下验证 `pool_pre_ping=True` / `pool_recycle=1800` 的实际行为 |
| **观察起点 T0** | **2026-10-15 13:27:57** |
| `pool_recycle` 首次到期 | 13:57:57 |
| **观察终点** | **14:27:57**（≥3600 秒）|
| 采样方式 | 每 300 秒：记录服务状态 / 监听 PID / `/health` / 一次只读 DB 访问（登录不存在用户 → 401，不写数据）耗时 / 连接类错误计数 |
| **实测结束时刻** | **14:28:11** |
| **实测观察时长** | **3614 秒**（≥ 3600 达标）|
| 采样轮次 | **12 轮** |

## 6.1 实测汇总（脚本自报 SUMMARY）

```
T0=2026-10-15 13:27:57
END=2026-10-15 14:28:11
ELAPSED_SECONDS=3614
CYCLES=12
FIRST_LOGIN_MS=384
AFTER_RECYCLE_LOGIN_MS=378
SERVICE_PROCESS_CHANGES=0
TOTAL_CONNECTION_ERRORS=0
```

## 6.2 逐轮采样明细

| 轮次 | 时刻 | elapsed | 服务 | 监听PID | /health | login | 耗时(ms) | 连接错误 |
|---|---|---|---|---|---|---|---|---|
| #1 | 13:27:58 | 0min | Running | 14952 | 200 | 401 | 384 | 0 |
| #2 | 13:32:59 | 5min | Running | 14952 | 200 | 401 | 406 | 0 |
| #3 | 13:38:00 | 10min | Running | 14952 | 200 | 401 | 373 | 0 |
| #4 | 13:43:01 | 15.1min | Running | 14952 | 200 | 401 | 375 | 0 |
| #5 | 13:48:02 | 20.1min | Running | 14952 | 200 | 401 | 377 | 0 |
| #6 | 13:53:03 | 25.1min | Running | 14952 | 200 | 401 | 403 | 0 |
| **#7** | **13:58:04** | **30.1min** | Running | 14952 | 200 | 401 | **577** ⬆ | 0 |
| #8 | 14:03:05 | 35.1min | Running | 14952 | 200 | 401 | 378 | 0 |
| #9 | 14:08:06 | 40.2min | Running | 14952 | 200 | 401 | 391 | 0 |
| #10 | 14:13:07 | 45.2min | Running | 14952 | 200 | 401 | 391 | 0 |
| #11 | 14:18:09 | 50.2min | Running | 14952 | 200 | 401 | 379 | 0 |
| #12 | 14:23:10 | 55.2min | Running | 14952 | 200 | 401 | 384 | 0 |

## 6.3 结论

| 判定项 | 结果 |
|---|---|
| **长时间运行稳定性** | ✅ **通过**：3614 秒内 12/12 次 `Running`、`/health` 全部 200、DB 只读访问全部正常 |
| **进程稳定性** | ✅ **通过**：`SERVICE_PROCESS_CHANGES=0`（NSSM 包装进程 PID 14952 全程未变，无意外重启/崩溃）|
| **连接类错误** | ✅ **通过**：`TOTAL_CONNECTION_ERRORS=0`（无 `OperationalError` / `ConnectionResetError` / `server closed the connection`）|
| **`pool_recycle=1800` 行为** | ✅ **观察到符合预期的迹象**：#7 采样落在 **30.1 分钟**（正对 1800 秒到期），耗时 **577ms**，显著高于常态 373–406ms 区间，随后 (#8) 回落至 378ms —— 与「空闲超期连接在下次取用时被回收并重建」的行为特征一致 |
| **`pool_pre_ping` 防护效果** | ⚠️ **未能直接触发实证**：本次 3614 秒内 PostgreSQL **并未主动断开**空闲客户端连接，`pre_ping` 无用武之地。**可确认**配置已确实注入 PG 引擎（`pre_ping=True, recycle=1800`）且全程零断连；**「它会消除断连」这一因果未经实证**，故不以推断宣布通过 |

> 判定口径说明：本应用仅在收到请求时使用数据库连接（`/health` 不查库，S-10），因此观察以「周期性只读 DB 访问耗时是否出现异常跳变」＋「连接类错误是否为零」为主要证据。若需直接实证 `pool_pre_ping`，需人为制造断连（如 `pg_terminate_backend` 杀掉服务侧连接后观察下个请求是否被 `pre_ping` 自动重连而非报错）——**该项列为可选补证，本轮未执行**。

---

# 七、Android 联调结果及无法完成的原因

## 7.1 静态边界核对（已通过）

| 检查项 | 证据 |
|---|---|
| `BACKEND_BASE_URL` 与 `GATEWAY_BASE_URL` **独立** | `android/app/build.gradle.kts` 两个独立 `buildConfigField`；`defaultGatewayBaseUrl="http://127.0.0.1:8000"`、`defaultBackendBaseUrl="http://10.0.2.2:8001"`；可分别 `-PgatewayBaseUrl=` / `-PbackendBaseUrl=` 覆盖 |
| 端口口径 | 注释明确「静态站点 8000 ｜ Backend API 8001」；登录/注册走 `BACKEND_BASE_URL`，AI 通道走 `GATEWAY_BASE_URL` |
| 未登录可用本地记账 | `AccountSession.kt:11`「未登录或令牌过期 → `isLoggedIn` 为 false，**不影响任何本地记账功能（不强制登录）**」 |
| 未新增上传/同步 | 全仓检索 `upload\|上传\|sync\|同步` 的命中**全部为边界声明注释**，无实现代码（`AccountLoginActivity.kt:29`、`AccountSession.kt:9`、`BackupService.kt:20` 等）|

## 7.2 真实设备联调：**无法完成**

| 前置条件 | 实测 |
|---|---|
| `gradlew.bat` / `build.gradle.kts` | ✅ 存在 |
| **Android SDK** | ❌ **未找到**（`%LOCALAPPDATA%\Android\Sdk`、`D:\Android\Sdk`、`C:\Android\Sdk` 均无）|
| **`JAVA_HOME`** | ❌ 未设置 |
| **`android/local.properties`** | ❌ 不存在 |
| **已构建 APK** | ❌ 无（`dist/`、`android/app/build/` 均无）|
| 连接设备 | ❌ `adb devices` 为空（雷电模拟器未运行）|

**结论**：本轮**无法构建 APK 也无法在设备上联调**，如实标记为**未完成**（不以静态检查冒充联调结果）。

## 7.3 联调前必须处理的一项

`android/app/src/main/res/xml/network_security_config.xml` 的明文 HTTP 白名单当前为：

```
127.0.0.1 , localhost , 10.0.2.2
```

**不含 `192.168.5.121`**，而该地址正是 VM 后端 API。文件注释已写明「真机内测（含 VM 部署 `http://192.168.5.121:8001`）时把该地址加入白名单，或改用 HTTPS」。

**建议**：仅在 `<domain-config cleartextTrafficPermitted="true">` 内**追加一条** `<domain includeSubdomains="false">192.168.5.121</domain>`，**不扩大其他网络访问范围**。该文件属业务代码，本轮**未擅自修改**。

---

# 八、失败项、残余风险与修复建议

## 8.1 失败项

**本轮无最终失败项。** 过程中出现的失败**全部为 DSH 自身脚本缺陷**（`.ps1` 单行解析、psql 传参、PG 参数绑定、stderr 误判、ACL 自锁、traceback 源码回显误判、PID 判据错误、强杀对象错误），已逐一自测定位并修正，**未发现业务代码缺陷**。

## 8.2 残余风险

| # | 风险 | 说明与建议 |
|---|---|---|
| R-1 | **I-6 注册接口 409 `email_taken` 仍暴露账号存在性** | 按任务要求**未改 API 契约**，维持现状并记录。缓解：I-7 限流（注册 5 次/分/IP）+ I-5 消除登录侧时序侧信道。根治需 Owner 决策（如「注册统一 201 + 邮箱验证」），届时需同步 Android 文案映射与任务书口径 |
| R-2 | **限流为单进程内存计数** | 适配 D1 单实例部署；若未来多 worker/多实例或加前置代理则失效，需引入共享存储与可信 `X-Forwarded-For` 口径 |
| R-3 | **`config.py` 只捕获 `UnicodeDecodeError`，不捕获 `PermissionError`** | 若服务账号读不到 `.env`，会以权限异常崩溃而非给出可读提示（本轮 DSH 即被此绊住）。建议后续补异常处理（未擅自修改代码） |
| R-4 | **`server/logs/` 与根 `logs/` 未被 `.gitignore` 覆盖** | 运行日志会被视为未跟踪文件；建议补忽略规则 |
| R-5 | **运维须区分"强杀包装进程"与"强杀应用进程"** | 强杀**应用进程**是安全且应被 NSSM 自动恢复的（已实测通过）；但强杀**包装进程 `nssm.exe`** 等于杀死监护人，会留下孤儿应用进程占住 8001，导致「SCM=Stopped 但端口仍活」。故停止服务务必用 `Stop-Service`（NSSM 终止整棵树）。另：NSSM 重启应用期间 SCM 会短暂显示 `Paused`，属**瞬态**，会自动恢复 `Running`（已复核确认）|
| R-6 | S 系列其余建议项 | 按任务要求**未扩大范围**处理，留待排期 |
| R-7 | **Android 联调未完成** + 明文白名单缺 `192.168.5.121` | 见 §7 |

## 8.3 修复建议（优先级）

1. **R-5 运维纪律**（立即可用）：停止服务一律 `Stop-Service`；如需强杀，先 `Stop-Service` 再用 `taskkill /T` 清树
2. **Android 白名单**（联调前）：仅追加 `192.168.5.121` 一条
3. **R-3 / R-4**（低成本）：补 `PermissionError` 处理与 `.gitignore` 规则
4. **R-1**（需 Owner 决策）：注册接口枚举面根治方案
5. **R-2**（多实例时）：限流共享存储

---

# 九、v1.2 最终验收结论

| 维度 | 结论 |
|---|---|
| **正式服务部署** | ✅ **通过**：NSSM Windows 服务、`0.0.0.0:8001`、开机自启、**崩溃自动重启（实测：强杀应用进程后 NSSM 自动拉起新进程并恢复服务）**、日志持久化与轮转、低权运行账号；并经**实测重启恢复**与 `/health` 验证 |
| **数据库与迁移** | ✅ **通过**：PG 16.10 正式库以低权角色承接，迁移至 `0002`，6 表/约束/索引/外键全部符合，**91 条系统类目 seed** 且幂等 |
| **备份可恢复性** | ✅ **通过**：`pg_dump` + **真实恢复**至独立库并逐项比对一致，临时库已清理（独立执行两次）|
| **端口与网络** | ✅ **通过**：8000/8001/5432 全部符合冻结口径；8001 入站限 `192.168.5.0/24`；5432 仅本机且局域网不可达 |
| **生产安全配置** | ✅ **通过**：错误配置 4 类场景均**拒绝启动**（含 31 字节边界），完整基线可正常启动；密钥随机且不入库不入日志 |
| **I-11 长时间运行** | ✅ **通过**：实测 **3614 秒**、12 轮采样全部 `Running` + `/health 200`、`SERVICE_PROCESS_CHANGES=0`（进程无重启）、`TOTAL_CONNECTION_ERRORS=0`；并观察到 `pool_recycle=1800` 到期后的一次性延迟跳变（577ms → 回落 378ms）。**限制**：`pool_pre_ping` 的"消除断连"因果未获实证（观察期内 PG 未主动断连）|
| **Android 联调** | ❌ **未完成**（缺 Android SDK / `JAVA_HOME` / `local.properties` / 已构建 APK / 连接设备），已如实标记并给出前置待办（含明文白名单需增补 `192.168.5.121` 一条）|

## **最终结论**

**Phase 6 的服务部署、数据库迁移与 seed、备份恢复、端口网络隔离、生产安全基线均已完成并通过实测验证；业务代码未发现缺陷。**

**v1.2 验收建议：PASS** —— 后端 v1.2 的全部交付能力（服务部署与自启/崩溃恢复、数据库迁移与 seed、备份可恢复性、端口与网络隔离、生产安全基线、长时间运行稳定性）均已通过实测验证。附以下**非阻断**事项：
1. **R-5 运维纪律**：停止服务统一用 `Stop-Service`；勿强杀包装进程 `nssm.exe`（会留孤儿占端口）；NSSM 重启期间 SCM 短暂 `Paused` 属瞬态；
2. **Android 联调**列为后续（需补齐 Android SDK/JDK 与白名单一条），**不构成后端 v1.2 阻断项**；
3. **R-1（I-6 注册接口 409 枚举面）**按指令保留风险，由 Owner 决定是否在后续版本改契约；
4. **`pool_pre_ping` 因果**如需实证，可另做一次"人为断连"补证（可选）。


---

# 十、声明

- 本报告**不含**任何真实密码、密钥或令牌值。`BK_TOKEN_SECRET` 与 `bk_app` 密码由脚本随机生成，仅写入 ACL 收紧的 `server/.env`，**未回显、未写入任何报告或日志**；PostgreSQL 超级用户密码全程由 Owner 在本机终端 `Read-Host -AsSecureString` 输入，仅存在于进程内存。
- 备份恢复演练**全程使用独立临时库**，结束即 `DROP`；**未导入任何本地账本、未创建真实用户业务数据、未实现 Transaction 写入、未进行云同步**。
- 全程**未修改任何业务代码**；未执行 `git init/commit/push`；未扩大 S 系列处理范围；未改动无关工作区内容。

**报告结束** — 执行者：DSH Agent ｜ 最终源码 SHA：`ecb692ccd579078aee7c70fc8a36a6f566aad017`

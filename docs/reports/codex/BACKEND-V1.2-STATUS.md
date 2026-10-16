# Bookkeeper Backend Foundation v1.2 · 总状态记录（Phase 1–6）

> 本文件是 **v1.2 的当前状态单一入口**：汇总 Phase 1–5（独立 Review）与 Phase 6（部署验收）的最终结论、
> 未完成事项与保留风险，并索引全部证据报告。
> 各阶段报告均为**原文保留**，本文件不改写任何历史结论；本轮仅新增/更新文档，**未改动任何代码**。

| 项目 | 值 |
|---|---|
| **Phase 1–5** | ✅ **PASS**（DSH 整改后独立复核，2026-10-15） |
| **Phase 6** | ✅ **PASS**（DSH 后端部署与最终验收，2026-10-15） |
| 代码基线 | **`ecb692ccd579078aee7c70fc8a36a6f566aad017`**（Phase 6 部署与两次复核均以此为准；VM 工作区 1569/1569 文件 blob SHA 逐字节一致） |
| 本轮归档 | 仅**文档**增量（Phase 6 报告入库 + 本状态记录 + Phase 1–5 状态快照加注），代码内容仍与 `ecb692c` 一致 |
| 未完成（非后端阻断） | **Android 真机端到端联调未完成**（见 §三）；I-6 保留风险；I-11 的 `pool_pre_ping` 因果补证（可选） |

---

## 一、最终状态总表

| 维度 | 结论 | 依据 |
|---|---|---|
| Phase 1–5（工程基础 / 数据模型 / 认证 / Android 接入 / 接口骨架） | ✅ PASS | 整改后独立复核：B-1、B-2 与 I-1～I-10、I-12 全部通过，I-11 参数级通过 |
| **Windows 服务托管** | ✅ 通过 | NSSM 服务 `BookkeeperAPI`（`SERVICE_AUTO_START`、`NT Authority\LocalService` 低权运行、stdout/stderr 落盘 + 10 MB 轮转）；`SCM=Running`、监听 `0.0.0.0:8001`、`/health` 200 |
| **开机自启** | ✅ 通过 | 服务 `StartType=Automatic`（NSSM `Start=SERVICE_AUTO_START`） |
| **崩溃自动恢复** | ✅ 通过 | `AppExit Default=Restart`；实测强杀应用进程（PID 8748 → 12872），包装进程 nssm.exe（14952）不变，`/health` 恢复 200；另经 `Restart-Service` 重启恢复实测（PID 7804 → 13092） |
| **PostgreSQL 迁移** | ✅ 通过 | PG 16.10 正式库 `bookkeeper`（低权 owner `bk_app`：`rolsuper/rolcreatedb/rolcreaterole=否`）执行 `alembic upgrade head` → `0002_identity_constraints`（无 cp936 解码错误） |
| **结构复核** | ✅ 通过 | 6 张业务表；3 条唯一约束（含本轮新增两条）；`identity_key` **无 UNIQUE**（弱指纹保护）；复合索引与外键 `CASCADE`/`SET NULL` 全部符合；业务表起始 **0 行**（D3 保持） |
| **系统类目 seed** | ✅ 通过 | `python -m app.data.category_seed` → **`inserted=91`**（16 个一级 + 75 个二级）；二次执行 `inserted=0`（幂等）；`is_system=1` 兜底 4 条、`user_id IS NULL` 4/4 |
| **备份 / 恢复** | ✅ 通过 | `pg_dump -F c`（19.6 KB）→ 独立临时库 `pg_restore` **真实恢复**，逐项比对一致（`tables=7 / categories=91 / uniq_tx=1 / uniq_cand=1 / version=0002`），临时库已 `DROP`；独立执行两次结果一致 |
| **端口口径** | ✅ 通过 | 8000 静态站（`GET /` 200 / 26451 bytes）｜8001 API（本机 + 局域网 `192.168.5.121:8001/health` 均 200）｜5432 仅 `::1`、`127.0.0.1`，局域网不可达 |
| **防火墙** | ✅ 通过 | 8001 入站仅 `192.168.5.0/24`（Domain,Private）；8000 常规放行；**5432 无任何入站放行规则** |
| **生产安全基线** | ✅ 通过 | 6/6 场景：production + 默认密钥 / 缺 `BK_DATABASE_URL` / 10 字节密钥 / **31 字节边界** → 全部 `exit=1 ConfigurationError`；dev 默认与 production + 32 字节完整基线 → 正常启动；密钥随机 64 字符、不入库不入日志 |
| **I-11 长时间运行** | ✅ 通过（含 1 项未实证） | 实测 **3614 秒 / 12 轮**：全部 `Running` + `/health` 200、`SERVICE_PROCESS_CHANGES=0`、`TOTAL_CONNECTION_ERRORS=0`；`pool_recycle=1800` 到期处观察到一次性延迟跳变（30.1min 577ms → 下轮回落 378ms）。**限制**：`pool_pre_ping` 的"消除断连"因果未获直接实证（观察期内 PG 未主动断连） |
| **Android 真机端到端联调** | ❌ **未完成** | 见 §三（不构成后端 v1.2 阻断项） |

**v1.2 最终验收建议：PASS**（非阻断附条件见 §三）。DSH 报告明确：本轮**无最终失败项**，过程中的失败**全部为其自身脚本缺陷**（psql 传参、PG 参数绑定、stderr 误判、ACL 自锁、PID 判据、强杀对象等），**未发现业务代码缺陷**。

---

## 二、关键实测证据（摘自 Phase 6 报告，供快速索引）

| 项 | 关键数值 |
|---|---|
| 服务 | `BookkeeperAPI` / Running / Automatic / `ObjectName=NT Authority\LocalService` / `AppExit=Restart` / 10 MB 日志轮转 |
| 崩溃恢复 | 应用进程 8748 → 12872（NSSM 自动拉起）；包装进程 14952 全程未变；`/health` 200 |
| 数据库 | PG 16.10，服务 `postgresql-x64-16`（Running/Automatic），数据目录 `D:\pgsql\data`，正式库 `bookkeeper`（owner `bk_app`） |
| 迁移版本 | `0002_identity_constraints` |
| 类目 seed | `inserted=91`（幂等：第二次 `inserted=0`） |
| 备份 | `D:\bookkeeper-backend\backups\bookkeeper-<stamp>.dump`（19.6 KB） |
| I-11 观察 | T0 `13:27:57` → END `14:28:11`，`ELAPSED_SECONDS=3614`，`CYCLES=12` |

> 复核方法学留痕：VM 的 Python 默认编码为 **cp936**，凡用 `subprocess` 捕获含非 ASCII 的外部程序输出必须显式 `encoding='utf-8'`，否则会出现"静默空输出 → 误判"。
> 非提权会话下 `Get-NetFirewallRule` 恒返回 0 条（假阴性），查防火墙必须用 `netsh advfirewall firewall show rule name=all`。

---

## 三、未完成事项与保留风险

### 3.1 未完成：Android 真机端到端联调（**不构成后端阻断项**）

| 项 | 状态 |
|---|---|
| 静态边界核对（已通过） | `BACKEND_BASE_URL` 与 `GATEWAY_BASE_URL` 独立、端口 8000/8001 口径正确、未登录不影响本地记账、全仓无上传/同步实现代码（命中的 `upload/上传/sync/同步` 均为边界声明注释） |
| 真机/模拟器实测 | ❌ **未完成**：VM 上缺 Android SDK、未设 `JAVA_HOME`、无 `android/local.properties`、无已构建 APK、`adb devices` 为空（雷电模拟器未运行）——**如实标记未完成，未以静态检查冒充联调结果** |
| 联调前置（1 项） | `android/app/src/main/res/xml/network_security_config.xml` 明文白名单当前为 `127.0.0.1 / localhost / 10.0.2.2`，**不含 `192.168.5.121`**；联调前需**仅追加一条** `<domain include-subdomains="false">192.168.5.121</domain>`（或改用 HTTPS）。属业务代码，**本轮未修改** |
| 本机侧既有证据 | Android 单测与构建在本机通过：**60 类 / 294 用例 / 0 失败 / 4 skipped** + `assembleDebug` 成功（见整改报告 §3.3）——但**不等于真机联调** |

### 3.2 保留风险（按 Phase 6 报告 §8.2 登记，附本机核实）

| # | 风险 | 现状与建议 | 本机核实 |
|---|---|---|---|
| **R-1 / I-6** | 注册接口 **409 `email_taken`** 暴露账号存在性 | 按指令**未改 API 契约**；缓解：注册限流 5 次/分/IP + 登录侧时序侧信道已消除（比值 1.04）。根治需 Owner 决策（如"注册统一 201 + 邮箱验证"），届时同步 Android 文案与任务书口径 | 与整改报告 §2.7 一致 |
| R-2 | 限流为**单进程内存计数** | 适配 D1 单实例；多 worker / 多实例或加前置代理后失效，需共享存储 + 可信 `X-Forwarded-For` | 与整改报告 §2.8 一致 |
| R-3 | `config.py` 只捕获 `UnicodeDecodeError`，未捕获 **`PermissionError`** | 服务账号读不到 `.env` 时会以权限异常崩溃，而非给出可读提示；建议后续补异常处理（**本轮未改代码**） | 新增发现（Phase 6） |
| R-4 | 运行日志未纳入 `.gitignore` | 报告称"`server/logs/` 与根 `logs/` 均未覆盖"。**本机实测更正**：`server/logs/` **已被覆盖**（`.gitignore:71`），**实际未覆盖的只有仓库根 `logs/`**；建议统一时补一条 `/logs/` | 已用 `git check-ignore -v` 核实 |
| R-5 | **运维纪律**：停止服务必须用 `Stop-Service` | 强杀**应用进程**是安全的（NSSM 会拉起，已实测）；强杀**包装进程 `nssm.exe`** 等于杀死监护人，会留孤儿进程占住 8001（"SCM=Stopped 但端口仍活"）。NSSM 重启应用期间 SCM 短暂 `Paused` 属瞬态 | 与 Phase 6 报告一致 |
| R-6 | S 系列建议项（S-2/S-5/S-6/S-9/S-10/S-15/S-16/S-17/S-20 等） | 按任务要求**未扩大范围**处理，留待排期 | 与整改报告 §5 一致 |
| R-7 | Android 联调未完成 + 白名单缺 `192.168.5.121` | 见 §3.1；**列为后续事项，不作为后端 v1.2 阻断项** | — |
| **I-11（补充）** | `pool_pre_ping` 因果未实证 | 参数已确实注入 PG 引擎且 3614 秒零连接错误；如需直接实证，可另做"人为断连"补证（`pg_terminate_backend` 后观察下次请求是否被 `pre_ping` 自动重连）——**可选，未执行** | 与 Phase 6 报告 §6.3 一致 |

---

## 四、证据索引（全部原文保留，互不覆盖）

| 文件 | 性质 |
|---|---|
| [`BACKEND-FOUNDATION-TASKBOOK-v1.2.md`](../../taskbooks/BACKEND-FOUNDATION-TASKBOOK-v1.2.md) | 需方基线（Owner Approved） |
| [`BACKEND-FOUNDATION-EXECUTION-PLAN.md`](../../plans/BACKEND-FOUNDATION-EXECUTION-PLAN.md) | 执行计划 |
| [`BACKEND-PHASE0-ENV-REPORT.md`](../dsh/BACKEND-PHASE0-ENV-REPORT.md) | Phase 0 环境核实（含端口归属覆盖声明） |
| [`BACKEND-FOUNDATION-FINAL-IMPLEMENTATION-REPORT.md`](./BACKEND-FOUNDATION-FINAL-IMPLEMENTATION-REPORT.md) | Phase 1–5 实施报告 |
| [`BACKEND-PHASE1-5-REVIEW-REPORT.md`](../dsh/BACKEND-PHASE1-5-REVIEW-REPORT.md) | **整改前** Review（未通过结论，历史保留） |
| [`BACKEND-FINAL-REPORT.md`](../dsh/BACKEND-FINAL-REPORT.md) | VM 环境准备 + 源码同步 + **整改前**总 Review 完整汇报 |
| [`BACKEND-REVIEW-REMEDIATION-REPORT.md`](./BACKEND-REVIEW-REMEDIATION-REPORT.md) | 集中整改报告（含 §8 复核状态） |
| [`BACKEND-PHASE1-5-REREVIEW-REPORT.md`](../dsh/BACKEND-PHASE1-5-REREVIEW-REPORT.md) | **整改后**独立复核报告（PASS） |
| [`BACKEND-PHASE1-5-STATUS.md`](./BACKEND-PHASE1-5-STATUS.md) | Phase 1–5 阶段状态快照（其"Phase 6 尚未开始"为该时点口径） |
| [`BACKEND-PHASE6-DEPLOYMENT-REPORT.md`](../dsh/BACKEND-PHASE6-DEPLOYMENT-REPORT.md) | **Phase 6 最终部署与验收报告（PASS）** |
| 本文件 | v1.2 总状态记录（Phase 1–6） |

---

## 五、本轮（归档）变更范围

- **仅文档**：Phase 6 报告入库（DSH 原文，未改一字）+ 本总状态记录 + Phase 1–5 状态快照加注"后续状态见本文件"。
- **未改动**：`server/`、`android/`（代码基线仍为 `ecb692c`）；未重做 Phase 1–6；未改 D1–D6；未扩大 S 系列或 R 系列整改范围。
- **未纳入**：`PROGRESS.md`（含与该工作流无关的未提交改动）与其他无关工作区文件（图标 PNG、`IOS-DEV-WITHOUT-MAC-RESEARCH.md`、`UI-2.0-TASKBOOK.md`、`UI-FIX-TASKBOOK.md`）。

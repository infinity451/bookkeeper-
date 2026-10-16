# Bookkeeper Backend Foundation v1.2 · Phase 1–5 状态记录

> **后续状态（2026-10-15 追加）**：Phase 6 已完成并通过部署验收（PASS）。
> v1.2 的**当前总状态**见 [`BACKEND-V1.2-STATUS.md`](./BACKEND-V1.2-STATUS.md)；
> 本文件保留为 **Phase 1–5 阶段的历史状态快照**——其中"Phase 6 尚未开始""Phase 6 前置事项"等表述均为**该时点口径**，不随后续进展改写。

> 本文件只做**状态登记**：记录 Phase 1–5 的复核结论、源码基线、保留风险与待观察项。
> **不改写任何既往结论**（整改前的 Review 结论按原文保留在其自身报告中，见 §六 证据索引）。
> 本文件的建立**不伴随任何代码改动**。

| 项目 | 值 |
|---|---|
| 状态 | **Phase 1–5：PASS**（DSH 整改后独立复核，2026-10-15） |
| 复核依据 | [`BACKEND-PHASE1-5-REREVIEW-REPORT.md`](../dsh/BACKEND-PHASE1-5-REREVIEW-REPORT.md)（DSH《整改后独立复核报告》，原文入库） |
| 源码基线（代码） | **`ecb692ccd579078aee7c70fc8a36a6f566aad017`**（DSH 复核时对齐的代码提交；VM 工作区与远程 **1569/1569 文件 blob SHA 逐字节一致**） |
| 本次状态登记 | 仅**文档增量**（`docs/` 三个文件），不改变任何源码；代码内容仍与 `ecb692c` 一致 |
| 基线包含提交 | `9927e7e`（B-1/B-2 + I-1～I-12 集中整改与回归测试）、`ecb692c`（整改报告） |
| 当前阶段 | Phase 1–5 完成并通过复核；**Phase 6（Windows 部署测试）尚未开始** |
| 附条件 | **1 项待观察**（I-11 PG 长期运行）+ **1 项保留风险**（I-6 注册接口账号存在性）——均不影响 PASS 判定 |

---

## 一、复核结论（按复核报告原文口径）

> **建议：Phase 1–5 最终 PASS（附 1 项待观察 + 1 项保留风险）**
> 复核未发现任何整改后仍需阻断 Phase 1–5 通过的新缺陷；首轮 PG 专项出现的 2 个 FAIL 经查证**均为 DSH 复核脚本自身问题**（外部进程输出按 gbk 解码 / 格式化字符串 bug），修正脚本后全部转为 PASS。

已通过项：

- **B-1（阻断）**：在**真实中文 Windows（locale = cp936）+ PostgreSQL 16.10** 上完成迁移全链路
  （`alembic heads` → `upgrade head` → `downgrade base` → 再 `upgrade head`，全部 exit=0，无 `UnicodeDecodeError`）；
  全量 `pytest -q` 在该环境为 **63 passed**（整改前同环境为 `1 failed, 17 passed`）。
- **B-2（阻断）**：配置基线 7 场景（含密钥 31/32 字节精确边界）+ JWT 声明与算法 13 项，全部符合预期；
  生产基线未破坏正常注册/登录。
- **I-1 ～ I-10、I-12**：在 SQLite 与**真实 PostgreSQL 临时验证库**上均通过
  （唯一约束与弱指纹处理、级联/SET NULL、`.env` 加载 9 项、候选状态服务端决定、登录时序比 1.04、限流 429+`Retry-After`、
  72/73 字节密码与 262 字符邮箱边界、D3 四方法 405、`compare_metadata` 在 PG 上 `TOTAL_DIFFS=0`）。
- **I-11（部分）**：PG 引擎参数实测 `pre_ping=True`、`recycle=1800` ✅；长期运行/空闲回收**尚缺证据**（见 §四）。
- **整体验收**：Android `BACKEND_BASE_URL` / `GATEWAY_BASE_URL` 分离与 8000/8001 端口口径正确、未登录本地功能与 D3 边界保持；
  静态网站 8000 正常（HTTP 200 / 26451 bytes）；API 8001 入站仅放行 `192.168.5.0/24`；
  PostgreSQL 5432 已收敛为**仅监听 `::1` / `127.0.0.1`** 且无入站放行规则。
- **冻结决策 D1–D6 未被破坏**（D6 的弱指纹 `identity_key` 未被误加唯一约束，复核方明确认可该处理）。

---

## 二、历史脉络（既往结论按原文保留，不作改写）

| 阶段 | 证据（提交 / 文件） | 当时的结论（原文口径） |
|---|---|---|
| Phase 1–5 实施 | `ea44841` / `7b0a436` / `e66b8c8` / `eb22184` / `ab28951` / `0dec68d` / `5cbee07` | 实施完成，等待统一 Review（[实施报告](./BACKEND-FOUNDATION-FINAL-IMPLEMENTATION-REPORT.md)） |
| **整改前** Review | `5cbee07`；[`BACKEND-PHASE1-5-REVIEW-REPORT.md`](../dsh/BACKEND-PHASE1-5-REVIEW-REPORT.md)、[`BACKEND-FINAL-REPORT.md`](../dsh/BACKEND-FINAL-REPORT.md) | **未通过**：2 项阻断（B-1 迁移链路不可用 / B-2 生产安全基线）+ 重要项（首份报告记 10 项，完整版记 I-1～I-12）+ 建议项（13 / 22 项，两版口径）；测试实况 `1 failed, 17 passed`。**该结论作为历史记录保留** |
| 集中整改 | `9927e7e`、`ecb692c`；[`BACKEND-REVIEW-REMEDIATION-REPORT.md`](./BACKEND-REVIEW-REMEDIATION-REPORT.md) | B-1、B-2 与 I-1～I-12 修复/增强；I-6 保留风险（不改契约）；S 系列未处理 |
| **整改后**独立复核 | `ecb692c`；[`BACKEND-PHASE1-5-REREVIEW-REPORT.md`](../dsh/BACKEND-PHASE1-5-REREVIEW-REPORT.md) | **PASS**（附 1 项待观察 + 1 项保留风险）——即本状态记录的依据 |

> 说明：上表的"未通过 → PASS"是**同一基线上的前后两次独立结论**，不是对历史结论的覆盖；两份报告均原文保留在 `docs/`。

---

## 三、保留风险：I-6（注册接口账号存在性）

| 项 | 内容 |
|---|---|
| 现状 | `POST /api/v1/auth/register` 对已注册邮箱返回 **409 + `detail="email_taken"`**，可用于探测账号是否存在（复核实测确认保留） |
| 本轮处理 | **按指令维持现状**（不擅自变更对外 API 契约）；已在整改报告 §2.7 记录兼容性评估 |
| 现有缓解 | ① 注册限流 **5 次/分/IP**；② 登录侧时序侧信道已消除（实测未知 vs 已知 = 336.6ms vs 349.2ms，比值 1.04）；③ 邮箱长度/格式校验前置 |
| 根治路径（需 Owner 决策） | 评估"注册统一 201 + 异步邮件告知占用"或"注册即需邮箱验证"等方案；届时需同步 Android 文案映射与任务书验收口径 |
| 责任方 / 时机 | Owner 决策 → 另行任务书（不属 Phase 6 部署范围） |

---

## 四、待观察项：I-11（PG 长期运行 / 空闲连接回收）

| 项 | 内容 |
|---|---|
| 已证部分 | PG 引擎参数实测 `pre_ping=True`、`recycle=1800`（真实 PostgreSQL 16.10 上核对）；SQLite 不套用池化参数 |
| 未证部分 | 服务化后**长时间空闲**（≥ 2 × `pool_recycle` = 3600s）的连接回收与重连行为，需观察日志无 `OperationalError` 且连接被回收重建 |
| 为什么未证 | 需服务先长期运行，属 Phase 6 部署测试范围（复核方明确标记为"尚缺证据"，未以推断宣布通过） |
| 补证时机 | **Phase 6**：服务托管后空闲运行 ≥ 2 × 1800s，检查日志与连接状态 |

---

## 五、Phase 6 前置事项（复核报告 §8，未执行）

| # | 事项 | 说明 |
|---|---|---|
| 1 | **Windows 服务正式托管** | NSSM（当前未安装）或任务计划程序包装 `uvicorn --host 0.0.0.0 --port 8001`，配置开机自启、崩溃重启、stdout/stderr 落盘到 `logs/` |
| 2 | **备份 / 恢复演练** | `pg_dump` + 恢复 dry-run，验证 `D:\pgsql\data` 的备份可用性 |
| 3 | **补证 I-11** | 服务化后空闲运行 ≥ 2 × `pool_recycle`(1800s)，确认无 `OperationalError` 且连接被回收重建 |
| 4 | **部署环境变量落地方式定稿** | 建议服务参数/进程环境变量（优先级高于 `server/.env`）；确认 `BK_ENV=production` + ≥32 字节随机 `BK_TOKEN_SECRET` + 显式 `BK_DATABASE_URL`（该基线已验证会拒绝不满足的配置） |

> 职责分工（本状态记录成文时的口径）：**Codex** 已完成 Phase 1–5 实施与整改；**DSH** 已完成独立复核，下一步负责 VM 上的 Phase 6 部署测试；**Owner** 已同意按既定路线继续推进。

---

## 六、证据索引与范围说明

### 6.1 证据文件（均在 `docs/`，互不覆盖）

| 文件 | 性质 |
|---|---|
| [`BACKEND-FOUNDATION-TASKBOOK-v1.2.md`](../../taskbooks/BACKEND-FOUNDATION-TASKBOOK-v1.2.md) | 需方基线（Owner Approved） |
| [`BACKEND-FOUNDATION-EXECUTION-PLAN.md`](../../plans/BACKEND-FOUNDATION-EXECUTION-PLAN.md) | 执行计划 |
| [`BACKEND-FOUNDATION-FINAL-IMPLEMENTATION-REPORT.md`](./BACKEND-FOUNDATION-FINAL-IMPLEMENTATION-REPORT.md) | Phase 1–5 实施报告 |
| [`BACKEND-PHASE1-5-REVIEW-REPORT.md`](../dsh/BACKEND-PHASE1-5-REVIEW-REPORT.md) | **整改前** Review（未通过结论，历史保留） |
| [`BACKEND-FINAL-REPORT.md`](../dsh/BACKEND-FINAL-REPORT.md) | VM 环境准备 + 源码同步 + **整改前**总 Review 完整汇报 |
| [`BACKEND-REVIEW-REMEDIATION-REPORT.md`](./BACKEND-REVIEW-REMEDIATION-REPORT.md) | 集中整改报告（含 §8 复核状态追加） |
| [`BACKEND-PHASE1-5-REREVIEW-REPORT.md`](../dsh/BACKEND-PHASE1-5-REREVIEW-REPORT.md) | **整改后**独立复核报告（DSH 原文） |
| 本文件 | Phase 1–5 状态记录（结论/SHA/风险/待观察项） |

### 6.2 本轮（状态同步）变更范围

- **仅文档**：新增本状态记录、复核报告原文入库、整改报告追加"复核状态"小节；**未改动任何业务代码、未重跑或重做 Phase 1–5**。
- **测试口径说明**：DSH 的复核范围是后端（其 §4 明确"Android 侧 `429/rate_limited` 映射未独立复跑"）；
  Android 测试结果来自本机实跑（`60 类 / 294 用例 / 0 失败 / 4 skipped` + `assembleDebug` 成功，见整改报告 §3.3）。
- **`PROGRESS.md` 未改动**：该文件当前含**与本工作流无关**的未提交改动（自动化记账停摆登记等），
  按"不混入无关工作"的纪律本轮不修改、不提交；Backend 状态记录以本目录后端文档为准（如需并入 `PROGRESS.md`，由 Owner 决定提交时机）。

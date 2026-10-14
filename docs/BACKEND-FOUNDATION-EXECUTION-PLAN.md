# Bookkeeper Backend Foundation · 执行计划（v1.2 配套）

**状态**：Draft / Owner Review（待 Owner 批准后进入实施）
**依据**：《Bookkeeper Backend Foundation Taskbook v1.2》（Draft / Owner Approved，D1–D6 冻结）
**日期**：2026-10-14
**管理方式**：**大阶段管理**——共 7 个阶段（Phase 0–6），不做微任务拆分；阶段内工作自然拆分，但**验收与 Git 提交以阶段为单位**。

---

## 0. 总览

| 阶段 | 一句话目标 | 主要产出 | 依赖 |
|---|---|---|---|
| Phase 0 | VM 环境核实 + 仓库收口 | `BACKEND-PHASE0-ENV-REPORT.md`；干净的开工基线 | — |
| Phase 1 | 后端工程基础（复用 `server/`） | 可启动的 FastAPI 服务（配置/日志/`/health`） | Phase 0 |
| Phase 2 | 数据库与多用户模型 | PostgreSQL + 6 张表 + 迁移基线 | Phase 1 |
| Phase 3 | 认证系统 | 邮箱注册/登录/Token | Phase 2 |
| Phase 4 | Android 登录接入（D4） | 登录/注册页面族 + 网络层 + 登录态 | Phase 3 |
| Phase 5 | Candidate / ImportTask 接口骨架 | 模型与最小接口（无真实导入） | Phase 3（可与 Phase 4 并行，由 Owner 决定） |
| Phase 6 | Windows 部署测试（D1） | 服务托管/自启/日志/备份与恢复 | Phase 1–5 |

**通用纪律（全阶段适用）**

1. **不扩展范围**：不实现任务书 §10 冻结清单中的任何内容；账本不上云（D3）；不改 UI 2.0 主体（D4）。
2. **不引入多余复杂度**：不新建第二套工程（D2）；不启用 Docker（D1）；不拆微服务。
3. **证据纪律**：每阶段验收需"命令 + 输出"证据，建议归档到 `evidence/backend-foundation/`（沿用项目既有证据惯例）。
4. **提交纪律**：每阶段验收通过后**提交一次主提交**（提交信息见各阶段"Git 提交节点"）；**不 push**，除非 Owner 明确指示。
5. **基线纪律**：Android 现测基线 **54 类 / 259 用例 / 0 失败 / 4 跳过**在每阶段结束时保持全绿。
6. **阶段门禁**：每阶段验收完成后向 Owner 汇报；**Owner 确认后**方可进入下一阶段。

**工作模式（Owner 调整，2026-10-14；D1–D6 不变）**

- **本机（开发机）为主开发环境**：Codex 负责 Phase 1–5 的代码实现、必要的单元测试/集成测试与代码检查；**按较大工作批次推进**，不逐小阶段停下等待 Owner 单独验收；必要时按本计划进行 Review 与里程碑汇报。
- **虚拟机仅做一次环境准备**（拉取最新已推送项目 + 配置后端运行环境；提示词：`docs/BACKEND-VM-PHASE0-DSH-PROMPT.md`）；完成并汇报后保持待命。本机开发期间，**不要求** DSH 每个 Phase 拉取新代码、部署或验证。
- **Phase 6 统一部署最终版本**至虚拟机，完成运行测试、重启恢复、日志、备份与恢复验证。
- 各阶段的目标、修改范围与验收标准保持本计划下文不变（不修改任务书冻结内容）。

---

## Phase 0 · 环境核实

**阶段目标**
在目标 Windows VM 上完成环境核实（由 DSH Agent 执行），产出《BACKEND-PHASE0-ENV-REPORT.md》；同时完成仓库收口，形成干净开工基线。

**修改范围**
- 只读检查为主；
- 允许新增：`docs/BACKEND-PHASE0-ENV-REPORT.md`（报告回收落盘）、必要的忽略规则补充；
- **不得**修改 `server/` 代码、不得建库建表、不得安装 PostgreSQL、不得改动架构决策。

**前置条件**
- Taskbook v1.2（Owner Approved）与本文档已落盘；
- DSH 提示词已交付（`docs/BACKEND-VM-PHASE0-DSH-PROMPT.md`）；
- 可登录目标 VM（192.168.5.121）。

**验收标准**
1. Phase 0 检查清单全部有实测记录（系统 / CPU / 内存 / 磁盘 / Python / venv 条件 / Git / PostgreSQL / Windows 服务方案 / 网络与防火墙 / 端口规划）；
2. 与任务书环境描述的**差异项**逐条列明；
3. 阻塞项与建议方案明确（含 PostgreSQL 安装方式、服务托管方式、端口占用结论）；
4. 仓库收口：`master` 领先的 2 个未推送提交已按 Owner 指示处理；既有未提交项的处置已记录。

**Git 提交节点**
`docs: Backend Foundation Phase 0（环境报告 + 文档落盘）`
（提交时机：Owner 确认环境报告后）

---

## Phase 1 · 后端工程基础

**阶段目标**
在现有 `server/` 上完成"可启动、可配置、可观测"的工程基础；不新增任何业务路由。

**修改范围**
- `server/app/main.py`（保留 `/health`）、`server/app/core/`（config/logging）；
- `server/requirements.txt`（锁定可复现依赖）、`server/README.md`（运行说明）；
- 不动 `android/`、`app/`、`ios/`、`deploy/`。

**前置条件**
- Phase 0 通过；
- VM Python venv 可用（Phase 0 已确认）；
- PostgreSQL 方案已定（本阶段不建库）。

**验收标准**
1. venv 中可复现安装依赖，服务可启动；
2. `GET /health` 返回 `{"status":"ok"}`；重启后可再次启动；
3. 日志按配置落盘（路径、级别可配置）；
4. 无业务路由（`/api/v1` 挂载点可保留但为空）；
5. Git 提交完成（不含任何密钥/凭据）。

**Git 提交节点**
`feat(backend): Phase 1 后端工程基础（配置/日志/健康检查）`

---

## Phase 2 · 数据库与用户模型

**阶段目标**
落地 PostgreSQL（Windows 服务）+ ORM 模型 + 迁移基线（可建表、可回滚）。

**修改范围**
- `server/app/models/`、`server/app/database/`（连接与迁移）、`server/tests/`；
- 连接配置走环境变量/本地配置（不入库、不含明文密钥）；
- 建表范围：User / LoginIdentity / Category / Transaction / Candidate / ImportTask（结构见任务书 §5）。

**前置条件**
- Phase 1 通过；
- VM 上 PostgreSQL 按 Phase 0 方案完成安装/初始化（服务方式）。

**验收标准**
1. 空库可执行"建表 → 迁移 → 回滚"全流程；
2. 6 张表结构与任务书 §5 一致（金额整数分、UTC、枚举、两级类目）；
3. `LoginIdentity` 唯一约束 `(type, identifier)` 生效；User↔业务表外键关系正确；
4. Category 可按冻结 seed 口径灌入（两级树、叶子引用）；
5. 数据隔离测试用例通过（A 用户不可见 B 用户数据）；
6. **业务表为空表起步**（仅测试数据，无任何真实账本数据，D3）。

**Git 提交节点**
`feat(backend): Phase 2 PostgreSQL 与多用户模型`

---

## Phase 3 · 认证系统

**阶段目标**
实现第一版账号体系：邮箱注册 / 邮箱登录 / Token 认证（`/api/v1/auth/*`）。

**修改范围**
- `server/app/api/v1/auth.py`、`server/app/services/auth_service.py`、`server/app/core/security.py`、`server/tests/`；
- 不实现微信登录 / 手机验证码 / 找回密码。

**前置条件**
- Phase 2 通过；`/api/v1` 路由基线就绪。

**验收标准**
1. 邮箱注册成功（含唯一性校验与最小校验规则）；
2. 登录返回 Token；Token 过期机制生效；
3. 未授权访问被拒绝（401）；
4. 密码仅存哈希（bcrypt/argon2 择一）；日志不出现凭据；
5. 隔离测试在认证语境下仍通过。

**Git 提交节点**
`feat(backend): Phase 3 邮箱账号与 Token 认证`

---

## Phase 4 · Android 登录接入（D4）

**阶段目标**
Android 新增登录/注册流程（新页面族 + 网络层 + 登录态本地保存）；**不影响 UI 2.0 主体结构**。

**修改范围**
- Android 新增：登录页、注册页（新文件/新布局）、网络层、Token 本地存储、登录态管理；
- 入口最小化：仅在"我的"页既有列表区域**新增一行**（或"设置"内一行）；
- **不改**：底部导航（5 页结构）、既有页面布局、设计系统与既有交互；
- **不做**：账本同步/上传（D3）、强制登录。

**前置条件**
- Phase 3 通过；
- Android 端**不在**本阶段改动任何账本与记账逻辑；
- 若最小入口不得不调整"我的"页结构 → **先回报 Owner**。

**验收标准**
1. 登录/注册可用；Token 持久化；重启 App 后登录态保持；
2. 未登录可正常使用原功能（不强制登录）；
3. 现有 Android 测试全绿（基线 54 类/259 用例），新增测试单独统计；
4. UI 2.0 主体结构零改动（有 diff 证据）。

**Git 提交节点**
`feat(android): Phase 4 登录/注册接入（不影响 UI 2.0 主体）`

---

## Phase 5 · Candidate / ImportTask 接口骨架

**阶段目标**
服务端具备 Candidate / ImportTask 的模型与最小接口（可创建/查询测试数据）；**无真实导入链路**。

**修改范围**
- `server/app/api/v1/candidates.py`、`server/app/api/v1/imports.py`、`server/app/models/`、`server/app/schemas/`、`server/app/services/`、`server/app/workers/`（仅接口定义）、`server/tests/`。

**前置条件**
- Phase 3 通过（模型与认证就绪）；与 Phase 4 的先后/并行由 Owner 决定。

**验收标准**
1. `GET /api/v1/candidates`、`GET /api/v1/import-tasks` 可访问；测试数据可 CRUD；
2. Candidate 含 D6 身份字段（`identity_key` / `identity_level` / `external_tx_id` / `merchant_order_id`）；
3. Worker 仅存在接口骨架（无真实执行器）；
4. **无任何真实邮件/文件导入、无自动入账**。

**Git 提交节点**
`feat(backend): Phase 5 Candidate/ImportTask 接口骨架`

---

## Phase 6 · Windows 部署测试（D1）

**阶段目标**
目标 VM 上的长期运行能力：Windows 服务托管、开机自启、日志、备份与恢复。

**修改范围**
- `server/` 运行配置与原生部署脚本/说明（新增 `docs/` 运维说明可）；
- 复用 `deploy/` 中 backup/restore/health-check 的**设计思路**（原生实现）；
- **不启用** Docker / docker-compose / Caddy 资产。

**前置条件**
- Phase 1–5 验收通过；
- VM 服务托管与备份路径已按 Phase 0 结论确认。

**验收标准**
1. 服务注册为 Windows 服务（或等价常驻方案），**重启后自动恢复**；
2. `/health` 可被监控脚本调用；日志留存与轮转可用；
3. 备份产物生成；在测试库上完成一次恢复演练；
4. 全程不启用 `deploy/` 容器资产。

**Git 提交节点**
`chore(deploy): Phase 6 Windows 原生部署与运行验证`

---

## 附 · 阶段门禁与变更控制

1. **门禁**：每阶段完成后提交"验收证据 + 差异/风险说明"，Owner 确认后进入下一阶段；
2. **提交**：每阶段一个主提交（如上）；不 push，除非 Owner 指示；
3. **变更**：任务书 v1.2 内容已冻结；任何范围/决策变更需 Owner 批准并升版（v1.3+），执行侧不得自行调整 D1–D6；
4. **例外上报**：出现以下情况立即停止并上报 Owner——① VM 条件与任务书不符；② 入口/UI 需要结构性改动；③ PostgreSQL 或服务托管在 VM 上不可行；④ 发现需要引入新依赖/新架构的诉求。

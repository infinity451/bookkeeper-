# Bookkeeper Backend Foundation Taskbook v1.2

**版本性质**：基础架构建设版本
**状态**：**Draft / Owner Approved**（Owner Review 已通过；D1–D6 决策冻结生效）
**修订基线**：v1（Owner 提供）→ v1.1（实际核查修订）→ v1.2（Owner 决策冻结）
**修订日期**：2026-10-14
**修订原则**：保留原目标；不扩大范围；不提前实现业务功能；不引入不必要复杂度

---

## 0. 修订摘要

### 0.1 v1 → v1.1（已完成的核查修订）

| # | v1 原文表述 | 实际核查 | v1.1 处理 |
|---|---|---|---|
| 1 | "当前 Windows 未安装 Docker"故不采用 Docker | 不实：开发机已装 Docker Desktop 28.3.2；`deploy/` 已本地验证 | 更正事实（部署形态后由 D1 冻结） |
| 2 | "当前无 JDK 环境" | 不准确：JDK 17 存在（固定路径）；PATH 默认 java 为 JDK 8 | 更正选型理由 |
| 3 | "Node 仅存在于 DSH 运行环境" | 开发机已装 Node v24.19.0；目标 VM 未核实 | 更正为"避免运行时叠加" |
| 4 | 环境基线 = Windows 10 专业版 VM / 192.168.5.121 | 本机不是该 VM，且与该 VM 网络不可达 | 新增 Phase 0 前置核实 + VM 检查清单 |
| 5 | 新建 `bookkeeper-backend/` | 仓库已有 `server/`（FastAPI 骨架 + `/health`）与 `deploy/` | 增设决策点（后由 D2 冻结） |
| 6 | Transaction 字段 `amount/date/type/category/remark/source` | 与既有契约不一致（应为整数分、category_id、pay_method、classification_source、UTC） | 数据模型按现有契约重写 |
| 7 | Candidate 模型 | 产品仓库不存在候选账单体；体系来自 `automation-recon` POC（已 T4 验证） | 标注来源；本版只落模型与接口骨架 |
| 8 | 迁移（上传账本→云端模式） | 与"账本默认只存设备、不做云同步"的既有口径冲突 | 增设决策点（后由 D3 冻结） |
| 9 | Android 接入未说明与 UI 2.0 的关系 | UI 2.0 已冻结 | 增设决策点（后由 D4 冻结） |

### 0.2 v1.1 → v1.2（Owner 决策冻结，本版生效）

| ID | 决策 | 冻结结论 |
|---|---|---|
| **D1** | 部署形态 | **Windows 原生部署**：Python + FastAPI + PostgreSQL + Windows 服务；不采用 Docker 作为本版运行形态（`deploy/` 容器资产保留、不启用） |
| **D2** | 工程落点 | **复用现有 `server/`**；不新建 `bookkeeper-backend`，不做双份工程 |
| **D3** | 账本上云 | **本版不上传账本数据**；仅建设后端基础与账号体系（迁移方案存档，移出本版范围） |
| **D4** | Android 登录 UI | **本版实现登录/注册流程**（新增页面族），**不影响现有 UI 2.0 主体结构**，范围单独控制、避免扩散 |
| **D5** | API 路径 | 统一使用 **`/api/v1/`**（`server/` 中预留的 `/v1` 挂载点在实现时对齐为 `/api/v1`） |
| **D6** | 身份追踪设计 | **保留 `external_tx_id` 设计**（含 `merchant_order_id` / `identity_key` / `identity_level`），为后续微信/支付宝查重与身份追踪准备 |

---

## 1. 版本目标（保留原目标）

**目标**：将 Bookkeeper 从单用户本地 Android 记账 App，升级为具备**后端服务、多用户账号体系、云端数据隔离、自动导入任务基础能力**的服务化架构。

本版本**只建设基础设施**；AI 不裁决、用户确认后入账等既有原则不变。

```
当前： Android → SQLite（本地单用户）
目标： Android → Backend API（/api/v1） → PostgreSQL（多用户隔离，空表起步）
                     ↘ Worker 任务框架（接口骨架）
                        ↘ Candidate（模型与身份设计预留）
```

本版本解决：
1. 后端服务基础（基于现有 `server/`）；
2. 多用户数据模型（PostgreSQL）；
3. 账号体系基础（邮箱注册/登录/Token）；
4. Android 与后端通信 + **登录/注册 UI**（D4）；
5. Transaction / Candidate / ImportTask 的**服务端模型与最小接口**；
6. 为自动邮件导入提供服务端运行基础（**不实现**）。

本版本不解决（冻结）：
- 自动入账、AI 自动决策、微信登录、手机验证码、商业化账号体系、大规模分布式架构；
- 真实邮件接入（转发/IMAP/规则转发）及下载/解析/解密流水线；
- **账本数据上传/迁移/云同步（D3）**；
- 对现有 UI 2.0 主体结构的任何改动（D4 边界）。

---

## 2. 环境与前置核实

### 2.1 目标环境（沿用 v1）

Windows 10 专业版虚拟机（PVE）/ 4 vCPU / 32GB / 300GB / 内网 `192.168.5.121`；作为 Backend 运行、测试与 Worker 环境。不更换虚拟机、不新建 Linux 服务器、不改动 PVE 架构。

### 2.2 Phase 0：前置核实（前置条件）

> 依据 2026-10-14 核查：当前开发机不是该 VM，且与其网络不可达；**VM 侧条件必须在 VM 上重新核实**。

**开发机已核实事实（参考，不等价于 VM）**：Lenovo 笔记本 / Windows 11 家庭版 / 12 逻辑核 / 16GB / 磁盘 C 24GB·D 56GB·E 140GB·F 70GB；Docker 28.3.2 已装；Python 3.12.4（系统）与 3.12.3（bookkeeper `.venv`）；Node v24.19.0；JDK 17 存在；**PostgreSQL 未安装**。

**VM 上必须执行的检查清单（Phase 0 验收项）**：

1. 系统与资源：系统版本 / 4 vCPU / 32GB / 300GB 与任务书一致；
2. 网络：`ipconfig` 为 `192.168.5.121`；开发机与 Android 测试机可连通；防火墙放行规划（**Backend API 端口 8001**，2026-10-15 Owner 定：静态站点保留 8000 / API 使用 8001，Web 侧 `/api/ai/*`、`/api/gateway/*` 路由与部署地址不变；HTTPS 后续再定）；
3. Python 3.12 可用，创建独立 venv；
4. **PostgreSQL 安装方案确认**（官方 Windows 安装包，服务方式运行）；
5. **Windows 服务托管方案确认**（NSSM 或等价工具 / 计划任务），确保开机自启；
6. 备份与恢复：路径、频率、恢复演练方式（可复用 `deploy/backup.sh`、`restore.sh` 的设计思路）；
7. 仓库收口：推送 `master` 领先的 2 个未推送提交（server/deploy 基建 + 域名文档），清理既有未提交项（`PROGRESS.md`、`.gitignore` 等），确保开工基线干净。

**Phase 0 验收**：以上 7 项均有实测记录（命令 + 输出），全部通过后方可进入 Phase 1。

---

## 3. 技术路线（D1/D5 冻结）

### 3.1 后端框架

**Python + FastAPI**（保留 v1 选择）。
理由：目标环境已有 Python 3.12；仓库已有 FastAPI 资产可复用（`server/` 骨架、现有 Web 应用与 AI Gateway 同生态）；迭代快、结构清晰、适合单机规模；后续可迁移 Linux。
不选 Java Spring Boot / Node：非"环境缺失"（JDK、Node 均存在），而是**避免与既有栈叠加、控制维护成本**。

### 3.2 数据库

- 正式 Backend：**PostgreSQL**（Windows 服务方式安装）；
- 开发/局部测试：允许 SQLite；
- Phase 2 首项交付：数据库安装/初始化 + 连接配置 + 迁移基线（空库可建表、可回滚）。

### 3.3 部署方式（D1 冻结）

**Windows 原生部署**：

```
Python venv + FastAPI 进程
   + PostgreSQL（Windows 服务）
   + FastAPI 进程托管（NSSM 或等价 / Windows 计划任务，开机自启）
```

- 不采用 Docker 作为本版运行形态；`deploy/`（compose/Caddy/脚本）**保留不启用**，作为未来部署演进选项（如未来启用，另行任务书，不做并行建设）；
- 目标 VM 无需依赖嵌套虚拟化。

### 3.4 API 设计（D5 冻结）

- REST + 版本前缀：**`/api/v1/`**；
- 现有 `server/` 的 `/health` 保留（机器可读健康检查）；预留挂载点实现时对齐为 `/api/v1`；
- 与现有 Web 应用 `/api/ai/*`、`/api/gateway/*` 职责分离：本版不迁移、不改动其路由。

示例：`POST /api/v1/auth/register`、`POST /api/v1/auth/login`、`GET /api/v1/transactions`、`GET /api/v1/candidates`、`GET /api/v1/import-tasks`。

---

## 4. 后端工程基线（D2 冻结）

### 4.1 工程落点

**复用现有 `server/` 作为后端工程根**（已含 FastAPI 骨架、`/health`、Dockerfile、README）。
不新建 `bookkeeper-backend/`，不建立双份工程；若未来需要独立仓库，再一次性迁移，避免长期并存。

### 4.2 目录结构（在 `server/` 基础上扩展）

```
server/
  app/
    main.py              # 现有：FastAPI 实例 + /health（保留）
    api/v1/              # 新增：auth.py / users.py / transactions.py / candidates.py / imports.py
    core/                # config.py / security.py
    models/              # user.py / login_identity.py / category.py / transaction.py / candidate.py / import_task.py
    schemas/
    services/            # auth_service / transaction_service（基础读写；不搬业务规则）
    workers/             # 仅接口骨架（不实现真实导入）
    database/            # connection.py / migration/
  tests/
  requirements.txt       # 现有（扩展时增补依赖，不引入多余依赖）
  Dockerfile             # 现有（保留，不启用；见 D1）
deploy/                  # 现有（保留，不启用；见 D1）
```

保持单体；不拆微服务。

---

## 5. 核心数据模型（对齐既有契约；D3/D6 冻结）

> **总原则**：与 Android/Web/iOS 现有契约一致——金额整数分、枚举冻结、两级类目（交易只引用叶子）、UTC 时间；并通过既有跨端口径验证。

### 5.1 User
`id / created_at / updated_at / status`；一个 User 拥有多个 LoginIdentity / Transaction / Candidate / ImportTask。

### 5.2 LoginIdentity
`id / user_id / type(email|phone|wechat) / identifier / password_hash / created_at`；**唯一约束 (type, identifier)**；第一阶段只实现 email（枚举位保留，不实现 phone/wechat）。

### 5.3 Category（最小对齐）
`id / user_id(可空=系统类目) / parent_id / name / kind(expense|income) / sort_order / is_system`；
类目数据复用既有冻结 seed 口径（两级树、叶子引用），不新增业务语义。

### 5.4 Transaction（对齐契约 + D6 预留）
`id / user_id / amount_cents(整数分) / tx_type / category_id(叶子 FK) / tx_date / remark / pay_method / classification_source / source / created_at / updated_at`
**D6 预留字段（可空，本版不产生真实数据）**：`candidate_id`（来源候选）、`external_tx_id`（外部交易单号，用于未来查重与身份追踪）。

规则：必须属于 User；只能由用户确认 Candidate 后产生；**本版无任何写入路径（D3：不上传、不导入、不入账），表为空表起步（仅测试数据）**。

### 5.5 Candidate（POC v2 设计，D6 冻结身份字段）
`id / user_id / batch_id / source_type / identity_key / identity_level / external_tx_id / merchant_order_id / amount_cents / tx_date / remark / status(pending|needs_review|confirmed|rejected|error)`

说明：该模型来自 `automation-recon` POC（v2 身份分层 + T4 回放验证：交易单号 = L1 身份、重复导入 156/156 EXACT、弱匹配一律 needs_review）；产品仓库此前不存在候选实体。本版只落模型与接口骨架。

### 5.6 ImportTask
`id / user_id / type / status / source / created_at / finished_at`；任务台账。本版**不实现任何真实执行器**。

---

## 6. 用户数据隔离（保留）

- 所有业务表必须含 `user_id`；查询必须基于当前登录用户过滤；禁止全表查询；
- 禁止 Controller 直接操作数据库，统一 Service 层访问；
- 第一阶段：应用层隔离；数据库级隔离（RLS）列为后续方向；
- 验收：隔离测试用例（A 用户不可见 B 用户数据）纳入 Phase 2/3。

---

## 7. 迁移方案（D3 冻结：移出本版）

- **本版不做账本迁移、不上传任何账本数据、不切换云端模式**；
- 原"导出 → 转换 → 上传 API → 生成 Backend 数据"方案**存档**，作为未来版本指引；
- 未来启用时的前置：Owner 批准 + 用户告知与最小上传 + 可随时撤回 + 数量/金额校验（另行任务书）。

---

## 8. 阶段规划（v1.2）

### Phase 0 · 前置核实
- 目标：完成 §2.2 的 7 项 VM/仓库检查；确认 `server/` 基线可用。
- 不做什么：不写后端代码。
- 验收：检查清单全部有实测记录。

### Phase 1 · 后端工程基础
- 目标：在现有 `server/` 上跑通"服务启动 + `/health` + 配置 + 日志 + Git"。
- 范围：venv、配置管理、日志、健康检查、Git 收口；不新增业务路由。
- 验收：`/health` 可访问；重启可再启动；有提交记录。

### Phase 2 · 数据库与用户模型
- 目标：PostgreSQL（Windows 服务）+ ORM 模型 + 迁移基线。
- 范围：User / LoginIdentity / Category / Transaction / Candidate / ImportTask 建表；迁移工具（建表/回滚）。
- **不做什么**：无账本数据迁入（D3）；无导入流水线。
- 验收：空库可建表；User 创建成功；LoginIdentity 唯一约束生效；Category 树可 seed；隔离测试通过；回滚可用；**业务表为空表（仅测试数据）**。

### Phase 3 · 认证系统
- 目标：邮箱注册 / 邮箱登录 / Token 认证。
- 不实现：微信登录、手机验证码、找回密码（如需，单独决策）。
- 验收：注册成功；登录返回 Token；未授权被拒；Token 过期机制生效。

### Phase 4 · Android 登录/注册（D4 冻结）
- **目标**：Android 新增**登录/注册流程**（新页面族 + 网络层 + 登录态本地保存）。
- **范围控制（严格）**：
  1. 新增独立页面（如登录页、注册页），视觉遵循既有 UI 2.0 设计规范（复用既有组件与语义色），作为**新增页面**单独审查；
  2. 入口最小化：仅新增**一个入口点**（建议置于"我的"页的既有列表区域新增一行"账号与登录"或"设置"内），**不得改动**底部导航（5 页结构）、既有页面布局、设计系统与既有交互；
  3. 不实现账本同步/上传（D3）；
  4. 未登录不影响现有本地记账流程（不强制登录）。
- **升级为改动的条件**：若最小入口不得不调整"我的"页结构，**先回报 Owner**，不得擅自改动 UI 2.0 主体。
- 验收：登录/注册可用；Token 持久化；未登录可用原功能；Android 现有测试全绿（基线 54 类 / 259 用例），新增测试单独统计。

### Phase 5 · ImportTask / Candidate 接口骨架
- 目标：任务台账与候选模型可创建、可查询（API 骨架）。
- 范围：模型 + `GET /api/v1/candidates`、`GET /api/v1/import-tasks` 等只读/占位接口；Worker 仅接口定义。
- 不实现：真实邮件接入（转发/IMAP）、下载/解析/解密、候选自动生成流水线、自动入账。
- 验收：接口可访问；模型可 CRUD（测试数据）；**无任何真实导入链路**。

### Phase 6 · Windows 部署测试（D1 冻结）
- 目标：目标 VM 上长期运行。
- 范围：Windows 服务托管与开机自启；日志留存；`/health` 监控；备份脚本与恢复演练（复用 `deploy/` 设计思路，原生实现）。
- 验收：重启后服务自动恢复；数据库可用；备份产物存在且可恢复（dry-run 或测试库验证）。

---

## 9. 风险分析（v1.2）

1. **目标 VM 未核实（前置风险）**：网络不可达、系统/资源未确认 → Phase 0 未通过不进入 Phase 1。
2. **账本上云的产品口径（已决策，转为后续风险）**：D3 冻结"本版不上传"；未来启用需重新评估隐私影响。
3. **UI 范围扩散（D4 相关，重点）**：登录 UI 可能诱发对"我的"页/设置页的结构性改动 → 以"新增页面 + 单一入口 + 先回报后改动"为纪律控制。
4. **双份工程（已决策，转为执行纪律）**：D2 冻结复用 `server/`；禁止新建 `bookkeeper-backend` 或保留两套后端。
5. **契约漂移**：金额分/枚举/类目/UTC 必须对齐三端契约；验收含口径核对。
6. **用户数据隔离遗漏**：Service 层统一访问 + 隔离测试。
7. **认证安全**：密码哈希（bcrypt/argon2 择一）、Token 过期、日志不含凭据。
8. **Windows 部署维护**：Windows 服务/计划任务的监控、日志轮转、备份与恢复演练；Windows 更新后的回归检查。

---

## 10. 暂不实现（冻结清单）

- 微信登录、手机验证码、支付系统、商业会员体系、RBAC、微服务、Kubernetes、多服务器、云厂商迁移；
- AI 自动入账、自动修改 Transaction；
- 真实邮件接入（转发 / IMAP / 规则转发）及其下载/解析/解密；
- Candidate 自动生成流水线 / Worker 真实执行器；
- **账本数据上传、迁移与云同步（D3 冻结，本版范围外）**；
- 对现有 UI 2.0 主体结构、底部导航、设计系统的改动（D4 边界）。

---

## 11. 最终验收标准（v1.2）

1. 后端服务在目标 VM 运行正常（`/health` 可访问、重启可恢复）；
2. PostgreSQL 运行正常（建库/建表/回滚验证）；
3. 支持邮箱账号体系（注册/登录/Token）；
4. 支持用户数据隔离（含隔离测试用例）；
5. **Android 登录/注册可用**（新增页面族；不影响 UI 2.0 主体结构；不强制登录；不含账本同步）；
6. Transaction / Candidate / ImportTask 具备服务端模型与最小接口（**不含业务流水线；业务表为空表起步**）；
7. `external_tx_id` 等身份字段设计保留（D6）；
8. 自动导入仅具备 Worker 接口骨架（无真实链路）；
9. 模型与 Android/Web/iOS 既有契约一致（金额分、枚举、两级类目、UTC）；
10. Git 提交完整（含文档与证据），Owner Review 通过。

---

## 12. 后续扩展方向（保留 v1）

- 第二阶段：自动导入服务正式化（基于本版模型与接口骨架）；
- 第三阶段：邮箱接入（转发/IMAP，另立任务书决策）；
- 第四阶段：微信登录 / 手机号登录；
- 第五阶段：AI 辅助分析与预算智能化（AI 不裁决原则不变）。

---

## 附录 · 已冻结决策与遗留问题

| ID | 决策（已冻结） |
|---|---|
| D1 | Windows 原生部署：Python + FastAPI + PostgreSQL + Windows 服务 |
| D2 | 复用现有 `server/`；不新建 `bookkeeper-backend` |
| D3 | 本版不上传账本数据；仅建设后端基础与账号体系 |
| D4 | 实现 Android 登录/注册 UI；不影响 UI 2.0 主体结构；单独控制范围 |
| D5 | API 路径统一 `/api/v1/` |
| D6 | 保留 `external_tx_id` 设计（身份追踪与后续查重准备） |

**本版无待决事项。** 实施期内若出现新问题（如"我的"页入口需要结构性调整、PostgreSQL/服务托管方案在 VM 上不可行），按流程回报 Owner 后再行动。

---

*本文档为 Owner Approved 版本（2026-10-14）；内容冻结，变更需 Owner 批准并升版。*

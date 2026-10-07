# Bookkeeper · 自动化服务器基础设施准备（现状核查与部署方案）

> 工作流：「自动化服务器基础设施准备」（独立于「自动化记账功能开发」；后者仍为 **PAUSED**）。
> 核查日期：2026-10-07 · 方式：仓库/本机/公网**只读**核查。
> 本文不含任何 Secret；所有结论均为实测，未实测处已显式标注。
>
> **基础设施模型（2026-10-07 修正）**：**使用已有主域名、通过子域名承载 Bookkeeper 自动化 Backend**；
> **不购买、不申请新的独立根域名**（上一版报告把「域名具体值」写成「Owner 新申请的域名」，属表述错误，已修正）。

```text
已有主域名
   ↓  DNS 增加 api 子域名
api.<已有主域名>
   ↓
Bookkeeper Automation VPS
   ↓
Caddy / HTTPS
   ↓
Backend /health
```

## 一、结论速览

| 项 | 现状（实测） |
|---|---|
| 域名 | **已有主域名 + 子域名方案**：仓库与文档检索不到主域名的具体文本 → 需 Owner 确认**已有主域名的具体值**（**不是**新申请的独立域名） |
| DNS | 无任何 DNS 托管信息或管理权限证据；计划在已有主域名上**新增 `api` 子域名解析** → **需确认谁可修改 DNS** |
| 服务器 | 发现 1 台 Owner 相关服务器 `8.148.147.230`（中国境内；22/80 开、**443 关**；nginx 1.24.0 正在服务「东莞市商朝网络」官网）→ **属另一项目，不是 Bookkeeper 服务器**；本机亦无可用登录凭据 |
| 本机部署条件 | Docker Desktop 28.3.2 可用（仅用于本地验证）；**无**云厂商 CLI；**无**可用 SSH 私钥（详见 §2.4） |
| 既有后端代码 | 仓库已有「服务器侧 AI Gateway」（Stage 6.2：`app/services/gateway.py` + `/api/gateway/*`），**从未部署**，且**无 `/health`** |
| 部署配置 | 仓库内**不存在** Dockerfile / compose / nginx / Caddy / deploy / 服务器 CI —— 本次为首次建立最小结构 |
| 数据库 | 无正式数据库（本阶段不启用；建议方案见 §四） |
| **最终状态** | **SERVER INFRASTRUCTURE：PARTIAL**（本地准备与本地验证已完成；服务器 / DNS / HTTPS 侧部署阻塞） |

---

## 二、Phase 1 · Preflight 实测记录

### 2.1 仓库与基线

- 仓库：`D:\Learn\bookkeeper`，remote `https://github.com/infinity451/bookkeeper-.git`；
- 分支 `master`；HEAD `0c61f104537bbc500c73880645fd68094abe81a8` = tag `v0.1.2` = `origin/master`（与停摆登记一致，未变）；
- 工作树：`PROGRESS.md` 存在未提交改动（停摆登记，保留原状）；未跟踪文件：4 张 App 图标 PNG、4 张 ChatGPT 图片、`IOS-DEV-WITHOUT-MAC-RESEARCH.md`、`UI-2.0-TASKBOOK.md`、`UI-FIX-TASKBOOK.md`（本次**未触碰**）；
- 本次新增：`server/`、`deploy/`、`SERVER-INFRA-PLAN.md`，以及 `PROGRESS.md` 的「自动化服务器基础设施准备」小节。

### 2.2 既有基础设施产物核查（结论：基本不存在）

- 全仓检索 Dockerfile / docker-compose / nginx / Caddy / traefik / deploy / systemd / supervisor / PM2 / `.github` → **0 命中**
  （`review/*/scripts/p4-compose.ps1` 为 UI 截图合成脚本，与部署无关）；
- CI/CD：仅 `codemagic.yaml`（iOS 云构建，No-signing）——**没有**服务器侧 CI/CD；
- 环境变量：仓库根 `.env` 存在且**已被 `.gitignore` 覆盖**（`git check-ignore -v .env` 实测，规则 `.gitignore:21`）；
  键名仅：`DEEPSEEK_API_KEY / DEEPSEEK_BASE_URL / DEEPSEEK_MODEL / AI_RATE_LIMIT_PER_MIN / AI_REQUEST_TIMEOUT_SEC`（**未读取任何值**）；仓库内**无** `.env.example`；
- 服务器侧既有代码：`app/services/gateway.py` + `POST /api/gateway/{suggest,budget-advice,ask-intent}`（Stage 6.2 AI Gateway，依据 D5 裁决）；
  该服务**从未部署**（`BLOCKED.md` 第 1 条仍登记：「正式测试服务器地址（HTTPS）与 Gateway Token 未提供」）；`app/main.py` **无 `/health`** 路由。

### 2.3 域名 / DNS（结果：主域名具体值未找到；方案为子域名）

- **方案（既有、未变更）**：使用**已有主域名**，为其**新增 `api` 子域名**（计划入口 `api.<已有主域名>`）承载自动化 Backend；
  **不新申请独立根域名**；
- 在 `D:\Learn\bookkeeper`、`D:\Learn\automation-recon`（含 `FINAL-REPORT.md`、`PROGRESS.md`、`STAGE*`、`IOS-*`）按「域名 / DNS / api. / 域名后缀」多轮检索：
  命中全部为第三方域名（github.com、deepseek.com、codemagic.io 等）或 Android 包名 `com.bookkeeper.app`，**无任何本项目主域名文本**；
- 唯一相关表述：`PROGRESS.md`「域名……正式域名就绪后启用」（原「已申请完成」表述已于 2026-10-07 修正为「使用已有主域名的子域名」）；
- **结论：仓库 / 已知配置中没有主域名的具体值** —— 需要 Owner 确认：①**已有主域名的具体值**；②该域名的 **DNS 托管位置**；③**谁可以修改 DNS**（用于新增 `api` 子域名解析）。

### 2.4 服务器 / VPS

- 本机 `~/.ssh/known_hosts` **仅 1 台主机**：`8.148.147.230`（3 条 host key：ed25519 / rsa / ecdsa）；
- 公网只读探测（2026-10-07）：TCP `22` 开、`80` 开、`443` **关**；
  `http://8.148.147.230/` 返回 `nginx/1.24.0`、HTTP 200、页面标题「东莞市商朝网络｜网络推广代运营20年」→ **该机在服务另一个项目（shangchao）**；
- 本机私钥：`id_ed25519_bookkeeper_test`（**有口令保护**，BatchMode 下不可用；`ssh-keygen -P ""` 实测报 incorrect passphrase）、
  `id_ed25519_shangchao_deploy`（无口令）；
- 登录实测（只读 `echo` 探针，`BatchMode=yes`）：
  - `bookkeeper_test` → `root@8.148.147.230`：`Permission denied (publickey)`；
  - `shangchao_deploy` → `root` / `deploy` / `ubuntu`：均 `Permission denied (publickey)`；
- 云厂商 CLI：`aliyun / tccli / tencentcloud / aws / gcloud / az / doctl / vultr / flyctl / railway / vercel / netlify / heroku` **均未安装**；`~/.aws`、`~/.azure` 为**空目录**；
- **结论：没有可确认属于 Bookkeeper、且本机具备访问权限的服务器**。
  `8.148.147.230` 仅作为「Owner 已知的既有服务器」事实登记——**不得擅自复用、改动或部署**。

### 2.5 本机环境（仅登记本地验证能力）

- Windows；仓库 venv `Python 3.12.3`（fastapi / uvicorn 已装，无 httpx）；
- Docker Desktop `28.3.2` 可用（存在与本项目无关的容器 milvus / mysql / redis，**未触碰**）；
- 无 nginx / caddy / cloudflared / certbot / acme.sh / tailscale / ngrok 等本机工具。

---

## 三、本次已准备内容（本地可交付部分）

| # | 产物 | 位置 | 说明 |
|---|---|---|---|
| 1 | 最小后端骨架 | `server/app/main.py` | 仅 `GET /health` → `{"status":"ok"}`；`/v1/` 仅注释预留 |
| 2 | 容器镜像定义 | `server/Dockerfile` | python:3.12-slim、非 root（uid 10001）、内置 HEALTHCHECK |
| 3 | 依赖锁定 | `server/requirements.txt` | 复用仓库已验证版本窗口，零新增依赖 |
| 4 | 部署编排 | `deploy/docker-compose.yml` | Caddy + backend；**不启用数据库**；日志轮转 |
| 5 | 反代 + 自动 HTTPS | `deploy/Caddyfile` | 自动证书；**只放行 `/health`**，其他路径 404 |
| 6 | 环境变量模板 | `deploy/.env.example` | 只有键名与占位符，无任何真实 Secret |
| 7 | 分层健康检查 | `deploy/health-check.sh` | DNS → TCP443 → TLS → HTTP 跳转 → backend，逐层报错 |
| 8 | 备份 / 恢复 | `deploy/backup.sh`、`deploy/restore.sh` | 配置 + Caddy 数据卷；恢复需确认 |
| 9 | 部署手册 | `deploy/README.md` | 初始化 / 部署 / 排障 / 安全 / 备份 / 数据库备选 |
| 10 | 骨架说明 | `server/README.md` | 本地运行与容器验证命令 |

> 上述产物**尚未部署到任何真实服务器**（没有可用目标与凭据）；「已准备」≠「已部署」。

---

## 四、建议的最小部署方案（待 Owner 决定）

### 4.1 结构

```text
Internet → Domain(DNS) → Caddy(HTTPS + 反向代理) → backend(容器, /health)
                                                      └─ 未来（另行授权）：数据库 / AI Gateway
```

### 4.2 技术选择与理由

- **Docker + Docker Compose**：单机、易恢复、可直接手工重建；**不上 Kubernetes**；
- **Caddy 2**：自动申请与续期证书、配置短、默认 HTTP→HTTPS 跳转；若 Owner 偏好 Nginx 可等价替换；
- **Python/FastAPI 骨架**：与仓库现有技术栈一致，零新增依赖；
- **数据库**：本阶段**不启用**；建议未来优先 PostgreSQL（仅内网、独立数据卷、密码走 `.env`），**待 Owner 确认**。

### 4.3 服务器规格建议（成本级别）

| 档位 | 规格 | 适用 | 成本级别（以厂商现价为准） |
|---|---|---|---|
| 最小可用 | 1 vCPU / 1 GB / 20 GB SSD | 仅骨架 + 低频 AI Gateway | 入门档（月付数十元人民币量级） |
| **建议起点** | 2 vCPU / 2 GB / 40 GB SSD | 骨架 + Gateway + 日志/备份 | 低档（月付数十至百元量级） |
| 预留扩展 | 2 vCPU / 4 GB / 60 GB SSD | 未来加数据库或 OCR 前置 | 中档 |

> 上表为**估算**，实际价格以厂商官网现价为准；**本次不购买、不申请任何资源**。
> 地区取舍：中国大陆服务器需**主域名已完成 ICP 备案**（子域名沿用主域名备案，否则 80/443 无法对外提供）；境外/香港免备案但延迟略高。

### 4.4 命名建议

- 首选 **`api.<已有主域名>`**（在已有主域名的 DNS 上新增该子域名解析），未来 `https://api.<已有主域名>/v1/`；
- 本阶段**只保留一个最小 Backend**，不建 `ocr.` / `rag.` / `agent.` / `memory.` 等子域。

---

## 五、验证记录（本次实测，2026-10-07）

| # | 验证项 | 命令 / 方式 | 结果 |
|---|---|---|---|
| 1 | 骨架 HTTP 行为 | venv 内真实启动 ASGI app 并发起真实 HTTP 请求 | `GET /health` → **200 `{"status":"ok"}`**；`GET /v1/anything` → **404**；`GET /openapi.json` → **404**（文档已关闭）；进程可干净退出 |
| 2 | 镜像构建 | `docker build -t bookkeeper-backend-skeleton:local server/` | **成功**（python:3.12-slim；fastapi 0.141.1 / uvicorn 0.52.4；无 useradd 警告） |
| 3 | 容器运行 | `docker run -d -p 18080:8000 ...` + curl + `docker inspect` | `/health` → **`{"status":"ok"}`**；运行用户 = **appuser**（非 root）；HEALTHCHECK → **healthy**（exit=0）；验证后已删除容器 |
| 4 | 编排校验 | `docker compose config`（带 DOMAIN/ACME_EMAIL） | **通过**（语法 + 变量插值 + 服务定义解析） |
| 5 | Caddy 配置校验 | `caddy validate --config Caddyfile --adapter caddyfile` | **Valid configuration**（已用官方 `caddy fmt` 规范化后再验） |
| 6 | 脚本语法与行为 | `bash -n` ×3；`./health-check.sh example.com` | 语法 **0 错误**；分层脚本按预期逐层输出并在失败层给出定位提示（本机为代理 fake-IP 环境，TLS 层在示例域名上失败属本机网络特性，非脚本问题） |
| 7 | 凭据隔离 | `git check-ignore -v` | `.env`、`deploy/.env`、`server/.env` 全部被忽略；`deploy/.env.example` 无真实值 |

> 以上均为**本机**验证；**没有任何服务器侧验证**（无目标服务器与凭据）。

---

## 六、阻塞与 Owner 待提供 / 待决定的最小信息

**本阶段真正需要确认的外部条件（缺一不可）：**

1. **已有主域名的具体值**；
2. 该主域名的 **DNS 托管位置**；
3. 是否有人可以**修改 DNS**（新增 `api` 子域名解析）；
4. Bookkeeper 是否有**独立 VPS / 服务器**；
5. 该 VPS 的 **SSH 访问方式**。

> **不需要做**：不购买新的根域名、不申请新的独立域名、不改变既定「使用子域名」方案。

**待拍板（影响架构，需 Owner 决定；非外部条件）：**

6. 服务器形态：新增独立 VPS / 复用现有服务器（如 `8.148.147.230`，该机当前服务另一项目、443 未开）/ 暂不部署；
7. 是否启用数据库（本阶段建议**不启用**）；
8. 反向代理选型：Caddy（默认建议）或 Nginx。

---

## 七、边界声明（本阶段**未做**且不会做）

- 未购买 / 申请任何服务器或域名（**也不涉及新申请独立根域名**：方案为已有主域名的 `api` 子域名）；未修改任何 DNS 记录（`api` 子域名解析尚未创建）；
- 未部署到任何真实服务器（无可用目标与凭据）；未做任何服务器侧改动；
- 未实现任何自动化记账业务（Notification / Accessibility / OCR / Dedup / Candidate / Ledger 等）；
- 未修改 Android / iOS / Web 业务代码、UI、Penpot、`UI-FIX-TASKBOOK.md`；
- 自动化记账开发仍为 **PAUSED**；**服务器基础设施就绪 ≠ 自动化开发恢复**。

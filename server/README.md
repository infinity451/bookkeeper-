# Bookkeeper · 后端服务（server/）

> Backend Foundation v1.2（Draft / Owner Approved）。
> 基线：`docs/BACKEND-FOUNDATION-TASKBOOK-v1.2.md`；执行方式：本机开发为主，VM 仅做一次性环境准备与最终部署测试。

## 本目录是什么

- FastAPI 服务入口：`GET /health`（保留自最小骨架）+ `/api/v1/*`（账号体系与基础模型接口，D5 冻结前缀）；
- SQLAlchemy 2.x 模型 + Alembic 迁移（首次建模 6 张表）；
- 系统类目 seed（与 Web/Android 冻结口径一致：16 个一级 / 91 个类目）。

## 端口约定（2026-10-15 Owner 定）

| 服务 | 端口 | 说明 |
|---|---|---|
| Bookkeeper 静态网站 | **8000** | 保持原样，不迁移、不停用 |
| Bookkeeper Backend API（本目录） | **8001** | `/health` 与 `/api/v1/*` 路径不变 |

> Web 侧 `/api/ai/*`、`/api/gateway/*` 路由及其部署地址**不变**（属既有 Web/Gateway 通道，与本服务是不同入口）。
> Android 侧对应构建参数：本服务用 `-PbackendBaseUrl=`，AI Gateway 仍用 `-PgatewayBaseUrl=`。

## API 一览（/api/v1）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/health` | 健康检查（无版本前缀，保留自骨架） |
| POST | `/api/v1/auth/register` | 邮箱注册（唯一约束；密码 bcrypt 哈希存储） |
| POST | `/api/v1/auth/login` | 邮箱登录 → JWT（含过期时间） |
| GET | `/api/v1/users/me` | 当前用户信息（Bearer Token） |
| GET | `/api/v1/transactions` / `/{id}` | 交易只读接口（D3：本版为空表） |
| POST/GET | `/api/v1/candidates` / `/{id}` | 候选账单骨架接口（含 D6 身份字段） |
| POST/GET | `/api/v1/import-tasks` / `/{id}` | 导入任务台账（无真实执行器） |

> 鉴权：除注册/登录/健康检查外，均需 `Authorization: Bearer <token>`。
> Worker：`app/workers/base.py` 仅定义接口骨架，任何真实导入/下载/解析执行器均未实现（D3/Phase 5 边界）。

## 边界（D1–D6 冻结）

- 不上传账本数据（D3）：`transactions` 仅只读接口，表为空表起步；
- 不实现真实邮件导入流水线（Phase 5 仅接口骨架）；
- 不实现 AI 自动入账、微信/手机号登录；
- 部署形态为 Windows 原生（D1）：Python 3.12 + FastAPI + PostgreSQL + Windows 服务（容器资产保留不启用）。

## 本机开发（Windows PowerShell）

```powershell
cd D:\Learn\bookkeeper\server

# 1) 创建 venv 并安装依赖（开发含测试依赖）
py -3.12 -m venv .venv
.\.venv\Scripts\python.exe -m pip install -U pip
.\.venv\Scripts\python.exe -m pip install -r requirements-dev.txt

# 2) 数据库迁移（开发默认 SQLite；正式环境用 BK_DATABASE_URL 指向 PostgreSQL）
.\.venv\Scripts\python.exe -m alembic upgrade head

# 3) 初始化系统类目（幂等）
.\.venv\Scripts\python.exe -m app.data.category_seed

# 4) 启动服务（Backend API 端口 8001；静态网站在 8000，两者互不影响）
.\.venv\Scripts\python.exe -m uvicorn app.main:app --host 127.0.0.1 --port 8001

# 5) 健康检查
curl.exe -s http://127.0.0.1:8001/health   # {"status":"ok"}
```

## 测试

```powershell
cd D:\Learn\bookkeeper\server
.\.venv\Scripts\python.exe -m pytest -q
```

## 配置（环境变量，见 `.env.example`）

**加载优先级（高 → 低）**：进程环境变量 → `server/.env` → 代码内默认值。
`server/.env` **必须保存为 UTF-8**（其它编码会明确报错，不会静默忽略）；该文件已被 `.gitignore` 忽略，不得入库。
Windows 服务（NSSM / 计划任务）部署建议直接用进程环境变量。

| 变量 | 说明 | 默认 |
|---|---|---|
| `BK_ENV` | 运行环境标识（`dev` 之外的任何值都按"非 dev"执行安全基线） | `dev` |
| `BK_DATABASE_URL` | 数据库连接串（SQLite/PostgreSQL 均可） | `sqlite:///./bookkeeper-dev.db` |
| `BK_TOKEN_SECRET` | Token 签名密钥（非 dev 必须显式设置且 ≥32 字节） | 开发默认值 |
| `BK_TOKEN_TTL_MINUTES` | Token 有效期（分钟） | `1440` |
| `BK_LOG_DIR` / `BK_LOG_LEVEL` | 日志目录与级别 | `./logs` / `INFO` |
| `BK_ENABLE_API_DOCS` | 是否启用 `/docs`、`/redoc`、`/openapi.json`（**仅测试期显式开启**） | `false` |
| `BK_AUTH_LOGIN_RATE_LIMIT` | 登录限流：每 IP 每 60 秒允许的尝试次数 | `10` |
| `BK_AUTH_REGISTER_RATE_LIMIT` | 注册限流：每 IP 每 60 秒允许的尝试次数 | `5` |
| `BK_TRUSTED_PROXIES` | **可信反向代理**（逗号分隔 IP/CIDR）。默认空 = **不信任任何请求头**；详见下方「限流与可信代理」 | 空 |

### 交互式 API 文档（测试期）

默认 `BK_ENABLE_API_DOCS=false`，文档页面、OpenAPI schema 和本地静态资源路由均不存在。仅在测试阶段显式设置：

```dotenv
BK_ENABLE_API_DOCS=true
```

启用后可访问：

| 路径 | 内容 |
|---|---|
| `/docs` | Swagger UI（支持 Authorize Bearer JWT 调试） |
| `/redoc` | ReDoc |
| `/openapi.json` | 完整 OpenAPI schema（包含全部 `/api/v1/*` 与 `/health`） |

Swagger UI 与 ReDoc 页面渲染所需的脚本、样式和图标由本仓库
`app/static-docs/` 提供，不依赖 jsDelivr、unpkg、Google Fonts 或 ReDoc
CDN；ReDoc 初始化时显式设置 `disableTelemetry: true`，不会发送遥测请求。
bundle 内仍包含上游代码携带的条件性外部 URL 字符串，例如 ReDoc 的遥测
端点；这些字符串不等同于页面运行时会发起网络请求。固定版本、许可证、
来源和 SHA-256 见 `app/static-docs/SOURCES.md`。启用文档时，外部网关除
页面和 schema 外，还需允许以下四个静态资源路径：

```text
/static-docs/swagger-ui-bundle.js
/static-docs/swagger-ui.css
/static-docs/redoc.standalone.js
/static-docs/favicon.svg
```

对外访问必须继续通过现有 HTTPS 域名的 443 入口，由外部网关只读转发这些
路径到 VM 的 8001；**不要开放公网 8001**。未确定外部 nginx 的源地址和
代理规则前，不应把文档路径直接暴露给公网。正式环境默认关闭；若未来需要
长期公开，需另行增加网关认证、IP 限制或关闭开关。

### 安全基线（B-2 口径 A：启动即失败，不降级为告警）

`BK_ENV != dev` 时，以下任一情况会让应用**拒绝启动**：

- `BK_TOKEN_SECRET` 仍是仓库内公开的开发默认值，或少于 32 字节；
- 未显式配置 `BK_DATABASE_URL`（禁止静默回落到 SQLite）。

Token 侧同时强制要求 `exp` 与 `iat` 声明（缺失、过期、未来 `iat`、非 HS256 算法一律拒绝）。
密码按 **UTF-8 字节数** 限制在 bcrypt 的 72 字节内，超限请求返回 422（不静默截断）。

### 限流与连接池（部署边界）

- 认证限流是**进程内**计数（单进程 uvicorn 口径），超出返回 `429 rate_limited` 并带 `Retry-After`；
  若将来多 worker / 多实例或前置反向代理，需要外部共享存储与 `X-Forwarded-For` 口径（另行决策）；
- SQLite 连接开启 `PRAGMA foreign_keys=ON`（与 PostgreSQL 的 CASCADE / SET NULL 行为一致）；
- PostgreSQL 连接启用 `pool_pre_ping` 与 `pool_recycle=1800s`，适配 Windows 服务长期运行；
  **尚未在真实 PostgreSQL 上做过长期运行验证**（属目标 VM 的部署测试范围）。

#### 限流与可信代理（`BK_TRUSTED_PROXIES`）

限流的计数键是「客户端 IP」。经反向代理（如 Caddy）后必须显式配置可信代理，否则**所有用户共享一个限流桶**：

| 变量 / 参数 | 作用 |
|---|---|
| `BK_TRUSTED_PROXIES` | 仅当 **TCP 对端**命中该列表（精确 IP 或 CIDR）时，才采信 `X-Forwarded-For`；解析口径为**从右向左取第一个不可信地址**（与 uvicorn 内置算法一致）。默认空 = 完全不信任请求头 |
| uvicorn `--no-proxy-headers` | **推荐**：关闭 uvicorn 自身对 `X-Forwarded-For` 的解析，使应用层成为唯一解析口径。即使未加该参数，两层算法一致、结果也一致，但口径应保持单一 |

生产链路（外部 nginx → Caddy :8000 → 127.0.0.1:8001）的配置要求与当前阻塞项见
`deploy/caddy/README.md` §6（**外部 nginx 源 IP 未确认前不得填写该变量**；严禁使用 `*`、盲信私网段或取 XFF 第一个地址）。

回归测试：`tests/test_client_ip.py`（解析规则）与 `tests/test_auth_rate_limit.py`（端点级：未可信来源无法伪造身份、可信来源按真实客户端分桶）。

## 容器（保留，不启用；D1）

`Dockerfile` / `../deploy/*` 为早期基础设施资产，本版按 D1 使用 Windows 原生部署，容器编排保留为未来选项。

## 验证记录

实现与验证证据见 `docs/reports/codex/BACKEND-FOUNDATION-FINAL-IMPLEMENTATION-REPORT.md`（最终实施报告）；
总 Review 的整改记录见 `docs/reports/codex/BACKEND-REVIEW-REMEDIATION-REPORT.md`（B-1 / B-2 / I-1 ～ I-12）。

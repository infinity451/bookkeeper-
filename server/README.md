# Bookkeeper · 后端服务（server/）

> Backend Foundation v1.2（Draft / Owner Approved）。
> 基线：`docs/BACKEND-FOUNDATION-TASKBOOK-v1.2.md`；执行方式：本机开发为主，VM 仅做一次性环境准备与最终部署测试。

## 本目录是什么

- FastAPI 服务入口：`GET /health`（保留自最小骨架）+ `/api/v1/*`（账号体系与基础模型接口，D5 冻结前缀）；
- SQLAlchemy 2.x 模型 + Alembic 迁移（首次建模 6 张表）；
- 系统类目 seed（与 Web/Android 冻结口径一致：16 个一级 / 91 个类目）。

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

# 4) 启动服务（默认 127.0.0.1:8000）
.\.venv\Scripts\python.exe -m uvicorn app.main:app --host 127.0.0.1 --port 8000

# 5) 健康检查
curl.exe -s http://127.0.0.1:8000/health   # {"status":"ok"}
```

## 测试

```powershell
cd D:\Learn\bookkeeper\server
.\.venv\Scripts\python.exe -m pytest -q
```

## 配置（环境变量，见 `.env.example`）

| 变量 | 说明 | 默认 |
|---|---|---|
| `BK_ENV` | 运行环境标识 | `dev` |
| `BK_DATABASE_URL` | 数据库连接串（SQLite/PostgreSQL 均可） | `sqlite:///./bookkeeper-dev.db` |
| `BK_TOKEN_SECRET` | Token 签名密钥（正式环境必须替换） | 开发默认值 |
| `BK_TOKEN_TTL_MINUTES` | Token 有效期（分钟） | `1440` |
| `BK_LOG_DIR` / `BK_LOG_LEVEL` | 日志目录与级别 | `./logs` / `INFO` |

## 容器（保留，不启用；D1）

`Dockerfile` / `../deploy/*` 为早期基础设施资产，本版按 D1 使用 Windows 原生部署，容器编排保留为未来选项。

## 验证记录

实现与验证证据见 `docs/BACKEND-FOUNDATION-FINAL-IMPLEMENTATION-REPORT.md`（最终实施报告）。

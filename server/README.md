# Bookkeeper · 后端最小骨架（server/）

> 属于「自动化服务器基础设施准备」工作流。
> **不是自动化记账业务**：自动化开发当前为 **PAUSED**，本目录只提供基础设施所需的最小能力。

## 本目录是什么

- 一个最小 FastAPI 服务：只暴露 `GET /health`，返回 `{"status": "ok"}`；
- 一个最小容器镜像定义（`Dockerfile`）：非 root 用户运行 + Docker 层 HEALTHCHECK；
- 未来 API namespace `/v1/` 仅在 `app/main.py` 注释中预留，**未注册任何路由**。

## 明确不做（本阶段）

- 不实现任何自动化记账业务接口（`/events`、`/parse`、`/candidate`、`/confirm` 等）；
- 不实现账本存储 / 账号 / 同步；
- 不接入数据库（如未来确认需要，见 `../deploy/README.md` 的 PostgreSQL 备选说明）。

## 本地运行（验证用）

```powershell
# 复用仓库已有 venv（已含 fastapi / uvicorn；不新增依赖）
D:\Learn\bookkeeper\.venv\Scripts\python.exe -m uvicorn app.main:app `
  --host 127.0.0.1 --port 8020 --app-dir D:\Learn\bookkeeper\server

# 另开终端验证：
curl.exe -s http://127.0.0.1:8020/health
# 期望输出： {"status":"ok"}
```

## 容器构建与运行（验证用）

```powershell
docker build -t bookkeeper-backend-skeleton:local D:\Learn\bookkeeper\server
docker run --rm -d --name bk-skeleton-test -p 18080:8000 bookkeeper-backend-skeleton:local
curl.exe -s http://127.0.0.1:18080/health
docker inspect --format "{{.State.Health.Status}}" bk-skeleton-test
docker rm -f bk-skeleton-test
```

## 验证记录（本机实测）

见仓库根目录 `PROGRESS.md` 的「自动化服务器基础设施准备」小节与 `SERVER-INFRA-PLAN.md`。

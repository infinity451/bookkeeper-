"""Bookkeeper · 后端最小骨架（「自动化服务器基础设施准备」工作流）。

本服务当前只提供基础设施所需的最小能力：

- ``GET /health``：机器可读健康检查（供 Docker / 反向代理 / 监控 / CI 使用）。

边界（本阶段明确不实现，见仓库根目录 ``SERVER-INFRA-PLAN.md``）：

- 不实现任何自动化记账业务接口（``/events``、``/parse``、``/candidate``、``/confirm`` 等）；
- 不实现账本存储、账号、同步；
- 未来 API namespace 预留在 ``/v1/``（**当前不注册任何路由**，仅保留挂载点注释）。
"""

from fastapi import FastAPI

APP_VERSION = "0.0.1-skeleton"

app = FastAPI(
    title="bookkeeper-backend",
    version=APP_VERSION,
    # 骨架阶段不暴露交互式文档与 OpenAPI（最小攻击面；后续按需放开）
    docs_url=None,
    redoc_url=None,
    openapi_url=None,
)

# ---------------------------------------------------------------------------
# 预留：未来 API namespace 挂载点
#
#   from fastapi import APIRouter
#   api_v1 = APIRouter(prefix="/v1")
#   app.include_router(api_v1)
#
# 本阶段不注册任何 /v1 业务路由（自动化记账业务仍为 PAUSED）。
# ---------------------------------------------------------------------------


@app.get("/health")
def health() -> dict:
    """最小健康检查：只回答「进程存活」。

    返回固定结构 ``{"status": "ok"}``，供 Docker HEALTHCHECK、反向代理与
    部署后验证脚本使用。未来若接入数据库，可在此追加 DB connectivity 检查
    （必须是可机器判读的简单状态）。
    """
    return {"status": "ok"}

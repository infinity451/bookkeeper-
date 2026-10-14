"""Bookkeeper · 后端服务入口（Backend Foundation v1.2）。

本服务提供：
- ``GET /health``：机器可读健康检查（保留自最小骨架，行为不变）；
- ``/api/v1/*``：账号体系与基础模型接口（D5 冻结前缀）。

边界（D1–D6 冻结）：
- 不上传账本数据（D3）；transactions 仅有只读接口，且表为空表起步；
- 不实现真实邮件导入流水线（Phase 5 仅接口骨架）；
- 不实现 AI 自动入账、微信/手机号登录。

说明：与骨架时期一致，不暴露交互式文档与 OpenAPI（最小攻击面）。
"""

from __future__ import annotations

import logging
from contextlib import asynccontextmanager

from fastapi import FastAPI

from app.api.v1 import api_v1
from app.core.config import load_settings
from app.core.logging import setup_logging

settings = load_settings()
log_file = setup_logging(settings.log_dir, settings.log_level)
logger = logging.getLogger("bookkeeper.backend")


@asynccontextmanager
async def lifespan(_: FastAPI):
    logger.info(
        "backend started env=%s version=%s log=%s", settings.env, settings.app_version, log_file
    )
    if settings.uses_default_secret:
        logger.warning(
            "BK_TOKEN_SECRET 使用开发默认值：仅限本机开发/测试；正式环境必须设置随机密钥"
        )
    yield


app = FastAPI(
    title="bookkeeper-backend",
    version=settings.app_version,
    docs_url=None,
    redoc_url=None,
    openapi_url=None,
    lifespan=lifespan,
)

app.include_router(api_v1)


@app.get("/health")
def health() -> dict:
    """最小健康检查：只回答「进程存活」（保留自骨架子，行为不变）。"""
    return {"status": "ok"}

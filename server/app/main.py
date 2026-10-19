"""Bookkeeper · 后端服务入口（Backend Foundation v1.2）。

本服务提供：
- ``GET /health``：机器可读健康检查（保留自最小骨架，行为不变）；
- ``/api/v1/*``：账号体系与基础模型接口（D5 冻结前缀）。

边界（D1–D6 冻结）：
- 不上传账本数据（D3）；transactions 仅有只读接口，且表为空表起步；
- 不实现真实邮件导入流水线（Phase 5 仅接口骨架）；
- 不实现 AI 自动入账、微信/手机号登录。

说明：交互式文档与 OpenAPI 由 ``BK_ENABLE_API_DOCS`` 控制，默认关闭。
"""

from __future__ import annotations

import logging
from contextlib import asynccontextmanager

from fastapi import FastAPI
from fastapi.openapi.utils import get_openapi

from app.api.v1 import api_v1
from app.core.config import Settings, load_settings
from app.core.logging import setup_logging

settings = load_settings()
log_file = setup_logging(settings.log_dir, settings.log_level)
logger = logging.getLogger("bookkeeper.backend")

_EXTRA_RESPONSES = {
    ("/api/v1/auth/register", "post"): {
        "409": "Email already registered (email_taken)",
        "429": "Rate limited; retry after the Retry-After interval",
    },
    ("/api/v1/auth/login", "post"): {
        "401": "Invalid email or password (invalid_credentials)",
        "429": "Rate limited; retry after the Retry-After interval",
    },
    ("/api/v1/candidates", "post"): {
        "409": "Candidate identity conflict",
    },
    ("/api/v1/candidates/{candidate_id}", "get"): {
        "404": "Candidate not found",
    },
    ("/api/v1/import-tasks/{task_id}", "get"): {
        "404": "Import task not found",
    },
    ("/api/v1/transactions/{transaction_id}", "get"): {
        "404": "Transaction not found",
    },
}


def _custom_openapi(application: FastAPI) -> dict:
    """Add the real Bearer JWT contract without changing runtime auth behavior."""
    if application.openapi_schema:
        return application.openapi_schema

    schema = get_openapi(
        title=application.title,
        version=application.version,
        description=application.description,
        routes=application.routes,
    )
    components = schema.setdefault("components", {})
    components.setdefault("securitySchemes", {})["BearerAuth"] = {
        "type": "http",
        "scheme": "bearer",
        "bearerFormat": "JWT",
        "description": "Login access_token; send Authorization: Bearer <access_token>.",
    }

    for path, methods in schema.get("paths", {}).items():
        for method, operation in methods.items():
            if not isinstance(operation, dict):
                continue
            parameters = operation.get("parameters", [])
            has_authorization_header = any(
                parameter.get("in") == "header"
                and parameter.get("name", "").lower() == "authorization"
                for parameter in parameters
            )
            for status, description in _EXTRA_RESPONSES.get((path, method), {}).items():
                operation.setdefault("responses", {}).setdefault(
                    status, {"description": description}
                )
            if not has_authorization_header:
                continue
            operation["security"] = [{"BearerAuth": []}]
            operation["parameters"] = [
                parameter
                for parameter in parameters
                if not (
                    parameter.get("in") == "header"
                    and parameter.get("name", "").lower() == "authorization"
                )
            ]
            operation.setdefault("responses", {}).setdefault(
                "401", {"description": "Missing or invalid Bearer token"}
            )

    application.openapi_schema = schema
    return schema


def create_app(settings_override: Settings | None = None) -> FastAPI:
    """Build an app with the configured docs exposure; tests use this factory."""
    current = settings_override or settings
    app_log_file = setup_logging(current.log_dir, current.log_level)

    @asynccontextmanager
    async def lifespan(_: FastAPI):
        logger.info(
            "backend started env=%s version=%s log=%s",
            current.env,
            current.app_version,
            app_log_file,
        )
        if current.uses_default_secret:
            logger.warning(
                "BK_TOKEN_SECRET 使用开发默认值：仅限本机开发/测试；正式环境必须设置随机密钥"
            )
        yield

    docs_enabled = current.enable_api_docs
    application = FastAPI(
        title="bookkeeper-backend",
        version=current.app_version,
        docs_url="/docs" if docs_enabled else None,
        redoc_url="/redoc" if docs_enabled else None,
        openapi_url="/openapi.json" if docs_enabled else None,
        lifespan=lifespan,
    )
    application.include_router(api_v1)

    @application.get("/health")
    def health() -> dict:
        """最小健康检查：只回答「进程存活」（保留自骨架子，行为不变）。"""
        return {"status": "ok"}

    application.openapi = lambda: _custom_openapi(application)
    return application


app = create_app(settings)

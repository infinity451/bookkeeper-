"""API v1 路由聚合（D5：统一前缀 /api/v1）。

Backend Foundation 各阶段在本模块逐步挂载路由：
- Phase 3：auth / users
- Phase 5：transactions / candidates / import-tasks
"""

from fastapi import APIRouter

api_v1 = APIRouter(prefix="/api/v1")

__all__ = ["api_v1"]

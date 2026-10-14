"""API v1 路由聚合（D5：统一前缀 /api/v1）。"""

from fastapi import APIRouter

from app.api.v1 import auth, candidates, imports, transactions, users

api_v1 = APIRouter(prefix="/api/v1")
api_v1.include_router(auth.router)
api_v1.include_router(users.router)
api_v1.include_router(transactions.router)
api_v1.include_router(candidates.router)
api_v1.include_router(imports.router)

__all__ = ["api_v1"]

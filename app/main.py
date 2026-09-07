"""Bookkeeper 的 FastAPI 应用入口。

职责：创建 FastAPI 实例，承载 HTTP 入口；后续阶段在此挂载记账/流水等页面与 API 路由。
主要入口：/ 握手接口；阶段 0 先验证 Web 服务可启动、可访问。
依赖边界：仅依赖 FastAPI/Starlette；数据访问由 app.db 提供（阶段 0 起）。
业务链路位置：Web 层最外层，接收请求、调用服务层、返回响应。
"""

from fastapi import FastAPI

# FastAPI 应用实例：判卷测试与 uvicorn 均以 app.main:app 作为 ASGI 入口。
app = FastAPI(title="Bookkeeper", description="AI 记账助手")


@app.get("/")
def read_root() -> dict:
    """根路径握手接口。

    返回 {"message": "hello"}，用于验证服务可启动、可通过浏览器访问。
    """
    return {"message": "hello"}

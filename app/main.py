"""Bookkeeper 的 FastAPI 应用入口。

职责：创建 FastAPI 实例，承载 HTTP 入口；阶段 1 挂载记账页，后续挂载流水等页面与 API。
主要入口：
- GET  /       握手接口（验证服务可启动）。
- GET  /add    记账表单页。
- POST /add    处理记账提交（自动分类在入库前完成），失败回填错误。
依赖边界：仅依赖 FastAPI/Starlette/Jinja2 与服务层；数据访问经 app.db 的 SessionLocal 与会话注入。
业务链路位置：Web 层最外层，接收请求、调用服务层、返回响应。
"""

from datetime import date, datetime
from pathlib import Path

from fastapi import FastAPI, Form, Request
from fastapi.responses import HTMLResponse, RedirectResponse
from fastapi.templating import Jinja2Templates

from app.db import SessionLocal
from app.models import PAY_METHODS
from app.services.amount import parse_amount_to_cents
from app.services.category import get_category_tree
from app.services.transaction import create_transaction

# FastAPI 应用实例：判卷测试与 uvicorn 均以 app.main:app 作为 ASGI 入口。
app = FastAPI(title="Bookkeeper", description="AI 记账助手")

# 模板目录位于 app/templates。
_BASE_DIR = Path(__file__).resolve().parent
templates = Jinja2Templates(directory=str(_BASE_DIR / "templates"))


def _render_add(request: Request, error: str | None = None, form: dict | None = None, ok: bool = False):
    """渲染记账表单页（含支出/收入类目树、默认今天、错误回填）。"""
    form = form or {}
    with SessionLocal() as session:
        expense_tree = get_category_tree(session, "expense")
        income_tree = get_category_tree(session, "income")
    return templates.TemplateResponse(
        request,
        "add.html",
        {
            "expense_tree": expense_tree,
            "income_tree": income_tree,
            "pay_methods": sorted(PAY_METHODS),
            "today": date.today().isoformat(),
            "error": error,
            "ok": ok,
            "form": form,
        },
    )


@app.get("/")
def read_root() -> dict:
    """根路径握手接口。返回 {"message": "hello"}，用于验证服务可启动、可通过浏览器访问。"""
    return {"message": "hello"}


@app.get("/add", response_class=HTMLResponse)
def add_form(request: Request):
    """记账表单页：渲染支出/收入叶子类目，日期默认今天；`?ok=1` 时显示保存成功提示。"""
    ok = request.query_params.get("ok") == "1"
    return _render_add(request, ok=ok)


@app.post("/add", response_class=HTMLResponse)
def add_submit(
    request: Request,
    amount: str = Form(...),
    tx_type: str = Form("expense"),
    classification_method: str = Form("manual"),
    category_id: str | None = Form(None),
    fallback_category_id: str | None = Form(None),
    tx_date: str | None = Form(None),
    pay_method: str = Form("其他"),
    remark: str | None = Form(None),
):
    """处理记账提交：自动分类在入库前完成，成功后重定向并提示，失败回填错误。"""
    form = {
        "amount": amount, "tx_type": tx_type, "classification_method": classification_method,
        "pay_method": pay_method, "remark": remark or "", "tx_date": tx_date or "",
    }
    try:
        if tx_type == "income" and classification_method == "auto":
            raise ValueError("收入不支持自动分类，请手动选择类目")
        amount_cents = parse_amount_to_cents(amount)
        tx_date_obj = date.today()
        if tx_date:
            tx_date_obj = datetime.strptime(tx_date, "%Y-%m-%d").date()
        with SessionLocal() as session:
            create_transaction(
                session,
                amount=amount_cents,
                tx_type=tx_type,
                tx_date=tx_date_obj,
                remark=remark,
                pay_method=pay_method,
                classification_method=classification_method,
                category_id=category_id or None,
                fallback_category_id=fallback_category_id or None,
            )
        return RedirectResponse("/add?ok=1", status_code=303)
    except ValueError as exc:
        return _render_add(request, error=str(exc), form=form)

"""Bookkeeper 的 FastAPI 应用入口。

职责：创建 FastAPI 实例，承载 HTTP 入口；阶段 1 挂载记账页与流水页。
主要入口：
- GET  /                    握手接口（验证服务可启动）。
- GET  /add、POST /add      记账表单页与提交（自动分类在入库前完成）。
- GET  /txs                 流水列表页（日期闭区间/类目/类型筛选，每页 20 条）。
- GET/POST /txs/{id}/edit   编辑流水（默认不自动重新分类）。
- POST /txs/{id}/delete     删除流水（列表页带确认）。
依赖边界：仅依赖 FastAPI/Starlette/Jinja2 与服务层；数据访问经 app.db 的 SessionLocal 与会话注入。
业务链路位置：Web 层最外层，接收请求、调用服务层、返回响应。
设计要点：应用启动（lifespan）时幂等执行 init_db() + seed_categories()——
全新环境或删除 data/*.db 后重启即可自动建库与预置类目，页面不会因缺表 500。
"""

from contextlib import asynccontextmanager
from datetime import date, datetime
from pathlib import Path

from fastapi import FastAPI, Form, Request
from fastapi.responses import HTMLResponse, RedirectResponse
from fastapi.templating import Jinja2Templates

from app.db import SessionLocal, init_db
from app.models import Category, PAY_METHODS
from app.services.amount import parse_amount_to_cents
from app.services.category import get_category_tree, seed_categories
from app.services.transaction import (
    create_transaction,
    delete_transaction,
    get_transaction,
    list_transactions,
    update_transaction,
)


@asynccontextmanager
async def _lifespan(_app: FastAPI):
    """应用生命周期：启动时自动初始化数据库与预置类目。

    实现思路：init_db() 建表（幂等），再 seed_categories() 补齐预置两级类目（幂等）。
    关键原因：本地优先应用应"删库即可重置"，全新环境/删除 data 库后重启无需手工建库，
    否则页面因缺表 500（Review P1 修复项）。
    """
    init_db()
    with SessionLocal() as session:
        seed_categories(session)
    yield


# FastAPI 应用实例：判卷测试与 uvicorn 均以 app.main:app 作为 ASGI 入口。
app = FastAPI(title="Bookkeeper", description="AI 记账助手", lifespan=_lifespan)

# 模板目录位于 app/templates。
_BASE_DIR = Path(__file__).resolve().parent
templates = Jinja2Templates(directory=str(_BASE_DIR / "templates"))

# 分类来源 → 展示名。
_SOURCE_LABELS = {
    "manual": "手动",
    "builtin_rule": "内置规则",
    "user_rule": "用户规则",
    "unclassified": "未分类",
}


def _cents_to_yuan_text(cents: int) -> str:
    """分 → 元展示文本（去无意义尾零：1200→'12'、1255→'12.55'）。仅用于展示，存储仍为整数分。"""
    return f"{cents / 100:.2f}".rstrip("0").rstrip(".")


def _category_labels(session) -> dict:
    """叶子类目 id → '一级·二级' 展示文本（列表/编辑页展示用）。"""
    labels: dict = {}
    for leaf in session.query(Category).filter(Category.parent_id.isnot(None)).all():
        top = session.get(Category, leaf.parent_id)
        if top is not None:
            labels[leaf.id] = f"{top.name}·{leaf.name}"
    return labels


def _parse_date(text: str | None):
    """'YYYY-MM-DD' → date；空/None → None；格式非法抛 ValueError。"""
    if not text:
        return None
    return datetime.strptime(text, "%Y-%m-%d").date()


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
            "active": "add",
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


@app.get("/txs", response_class=HTMLResponse)
def txs_list(
    request: Request,
    start: str = "",
    end: str = "",
    category_id: str = "",
    tx_type: str = "",
    page: int = 1,
):
    """流水列表页：日期范围（闭区间）/类目/类型筛选，每页固定 20 条。"""
    msg = request.query_params.get("msg", "")
    start_d = end_d = None
    try:
        start_d, end_d = _parse_date(start), _parse_date(end)
        if start_d and end_d and start_d > end_d:
            raise ValueError("开始日期不能晚于结束日期")
        with SessionLocal() as session:
            items, total, cur_page, pages = list_transactions(
                session, start=start_d, end=end_d,
                category_id=category_id or None, tx_type=tx_type or None, page=page,
            )
            labels = _category_labels(session)
            expense_tree = get_category_tree(session, "expense")
            income_tree = get_category_tree(session, "income")
    except ValueError as exc:
        items, total, cur_page, pages = [], 0, 1, 1
        labels, expense_tree, income_tree = {}, [], []
        msg = str(exc)

    rows = [
        {
            "id": t.id,
            "tx_date": t.tx_date.isoformat(),
            "tx_type": t.tx_type,
            "amount_text": _cents_to_yuan_text(t.amount),
            "category_label": labels.get(t.category_id, "?"),
            "remark": t.remark or "",
            "pay_method": t.pay_method,
            "source_label": _SOURCE_LABELS.get(t.classification_source, t.classification_source),
            "source_class": t.classification_source,
        }
        for t in items
    ]
    return templates.TemplateResponse(
        request,
        "list.html",
        {
            "rows": rows,
            "total": total,
            "page": cur_page,
            "pages": pages,
            "filters": {"start": start, "end": end, "category_id": category_id, "tx_type": tx_type},
            "expense_tree": expense_tree,
            "income_tree": income_tree,
            "msg": msg,
            "active": "txs",
        },
    )


def _render_edit(request: Request, tx, amount_text: str, error: str | None = None):
    """渲染编辑页（类目下拉按交易类型展示）。"""
    with SessionLocal() as session:
        tree = get_category_tree(session, tx.tx_type)
    return templates.TemplateResponse(
        request,
        "edit.html",
        {"tx": tx, "amount_text": amount_text, "tree": tree,
         "pay_methods": sorted(PAY_METHODS), "error": error, "active": "txs"},
    )


@app.get("/txs/{tx_id}/edit", response_class=HTMLResponse)
def txs_edit_form(request: Request, tx_id: str):
    """编辑表单页：回填原值；类型只读；默认不自动重分类（选"自动"才重跑）。"""
    with SessionLocal() as session:
        tx = get_transaction(session, tx_id)
        if tx is None:
            return RedirectResponse("/txs?msg=记录不存在", status_code=303)
    return _render_edit(request, tx, _cents_to_yuan_text(tx.amount))


@app.post("/txs/{tx_id}/edit", response_class=HTMLResponse)
def txs_edit_submit(
    request: Request,
    tx_id: str,
    amount: str = Form(...),
    tx_date: str = Form(...),
    remark: str | None = Form(None),
    pay_method: str = Form("其他"),
    category_id: str | None = Form(None),
    classification_method: str = Form("manual"),
):
    """保存编辑：默认不重分类（即使改备注，原类目与来源保持不变）；选'auto'才重跑规则。"""
    try:
        amount_cents = parse_amount_to_cents(amount)
        tx_date_obj = _parse_date(tx_date)
        if tx_date_obj is None:
            raise ValueError("日期格式非法")
        with SessionLocal() as session:
            update_transaction(
                session, tx_id,
                amount=amount_cents, tx_date=tx_date_obj, remark=remark,
                pay_method=pay_method, category_id=category_id or None,
                classification_method=classification_method,
            )
        return RedirectResponse("/txs?msg=已保存", status_code=303)
    except ValueError as exc:
        with SessionLocal() as session:
            tx = get_transaction(session, tx_id)
            if tx is None:
                return RedirectResponse("/txs?msg=记录不存在", status_code=303)
        return _render_edit(request, tx, amount, error=str(exc))


@app.post("/txs/{tx_id}/delete", response_class=HTMLResponse)
def txs_delete(request: Request, tx_id: str):
    """删除流水（列表页删除按钮带 confirm 确认）。"""
    with SessionLocal() as session:
        if delete_transaction(session, tx_id):
            return RedirectResponse("/txs?msg=已删除", status_code=303)
    return RedirectResponse("/txs?msg=记录不存在", status_code=303)

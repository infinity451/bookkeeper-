"""Bookkeeper 的 FastAPI 应用入口。

职责：创建 FastAPI 实例，承载 HTTP 入口；阶段 1 挂载记账页与流水页，阶段 2 挂载账单导入。
主要入口：
- GET  /                    握手接口（验证服务可启动）。
- GET  /add、POST /add      记账表单页与提交（自动分类在入库前完成）。
- GET  /txs                 流水列表页（日期闭区间/类目/类型筛选，每页 20 条）。
- GET/POST /txs/{id}/edit   编辑流水（默认不自动重新分类）。
- POST /txs/{id}/delete     删除流水（列表页带确认）。
- GET/POST /import 等       账单导入：上传 → 解析 → 预览 → 确认 → 单事务入库（阶段 2）。
依赖边界：仅依赖 FastAPI/Starlette/Jinja2 与服务层；数据访问经 app.db 的 SessionLocal 与会话注入。
业务链路位置：Web 层最外层，接收请求、调用服务层、返回响应。
设计要点：
- 应用启动（lifespan）时幂等执行 init_db() + seed_categories()——全新环境或删除 data/*.db 后
  重启即可自动建库与预置类目，页面不会因缺表 500。
- 账单导入复用服务层（importing.py）：解析/去重/分类/事务一律不在此层重实现；
  预览数据以 token 暂存 data/tmp_import/（用户确认前不写入任何正式交易，取消即丢弃）。
"""

import json
import re
import uuid
from contextlib import asynccontextmanager
from datetime import date, datetime
from pathlib import Path

from fastapi import FastAPI, File, Form, Request, UploadFile
from fastapi.responses import HTMLResponse, JSONResponse, RedirectResponse
from fastapi.templating import Jinja2Templates
from urllib.parse import quote

from app.db import SessionLocal, init_db
from app.models import Category, PAY_METHODS
from app.services import llm as llm_svc
from app.services import gateway as gateway_svc
from app.services.amount import parse_amount_to_cents
from app.services.ask import ask_ledger
from app.services.budget import budget_advice, budget_progress, set_budget
from app.services.category import get_category_tree, seed_categories
from app.services.classify import _classify
from app.services.importing import (
    build_preview,
    import_records,
    parse_alipay_csv,
    parse_wechat_xlsx,
)
from app.services.report import alert_monthly_categories, build_monthly_report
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


def _cents_f_to_yuan_text(cents_float: float) -> str:
    """服务层 round 后的浮点分（如月均 11111.33 分）→ 元展示文本；仅格式化，不重算。"""
    return f"{cents_float / 100:.2f}".rstrip("0").rstrip(".")


def _fmt_pct_change(pct: float | None) -> str | None:
    """环比百分比 → 展示文本：+50% / -12.5% / 持平；None → None。仅格式化服务层 pct。"""
    if pct is None:
        return None
    if pct == 0:
        return "持平"
    text = f"{pct:.2f}".rstrip("0").rstrip(".")
    return ("+" if not text.startswith("-") else "") + text + "%"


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


# ---------------------------------------------------------------------------
# 阶段 4 · 月度报告页：月份选择/收支合计/一级类目汇总/近 12 月趋势/环比/异常提醒
# 展示纪律：页面只展示 build_monthly_report / alert_monthly_categories 服务层返回的数字；
# 金额一律由服务层给整数分，此处仅做"分 → 元文本"格式化（_cents_to_yuan_text 等），
# 环比/占比/月均/倍数等账务数字不在页面层重新计算（服务层是唯一事实来源）。
# ---------------------------------------------------------------------------

def _report_view(report: dict, alerts: dict) -> dict:
    """报告/提醒服务层返回 → 页面展示视图（仅文本格式化与结构整理，不重算任何账务数字）。"""
    comparison = report["comparison"]

    def side(name: str, side_dict: dict) -> dict:
        """单侧环比展示：涨跌颜色按类目方向（支出涨=红、收入涨=绿），仅展示样式。"""
        comparable = side_dict["comparable"]
        pct = side_dict["pct"] if comparable else None
        cls = None
        if comparable and pct != 0:
            rising = pct > 0
            cls = ("red" if rising else "green") if name == "支出" else ("green" if rising else "red")
        return {
            "name": name,
            "this_text": _cents_to_yuan_text(side_dict["this"]),
            "last_text": _cents_to_yuan_text(side_dict["last"]),
            "change": _fmt_pct_change(pct),
            "cls": cls,
            "note": None if comparable else side_dict["reason"],
        }

    def cats(items: list) -> list:
        """一级类目 → 展示行（金额/占比按 share_pct 降序；服务层 share_pct 原样不改）。

        金额与占比同单调（share = amount/total），降序即金额大在前；稳定排序保持同占比的树序。
        """
        rows = [
            {
                "name": it["name"],
                "amount_text": _cents_to_yuan_text(it["amount"]),
                "share": it["share_pct"],
                "share_text": f"{it['share_pct']:g}%",
            }
            for it in items
        ]
        rows.sort(key=lambda r: r["share"], reverse=True)
        return rows

    # 部分月/未来月状态提示（依据服务层 is_partial 与 comparison reason，文本服务层来源）。
    status_note = None
    if report["is_partial"]:
        status_note = f"部分月：数据截至 {report['as_of']}，本页未做环比与异常提醒"
    elif not comparison["applicable"] and "尚未开始" in (comparison["reason"] or ""):
        status_note = "该月尚未开始，暂无账务数据"

    alert_items = [
        {
            "name": a["category_name"],
            "month_text": _cents_to_yuan_text(a["month_total"]),
            "avg_text": _cents_f_to_yuan_text(a["baseline_avg"]),
            "ratio_text": f"{a['ratio']:g} 倍",
        }
        for a in alerts["alerts"]
    ]
    alert_notes = [{"name": n["category_name"], "reason": n["reason"]} for n in alerts["notes"]]

    return {
        "active": "report",
        "month": report["month"],
        "is_partial": report["is_partial"],
        "status_note": status_note,
        "expense_total_text": _cents_to_yuan_text(report["expense_total"]),
        "income_total_text": _cents_to_yuan_text(report["income_total"]),
        "expense_cats": cats(report["expense_by_category"]),
        "income_cats": cats(report["income_by_category"]),
        "trend_json": json.dumps(report["trend"], ensure_ascii=False),
        "comp_note": None if comparison["applicable"] else comparison["reason"],
        "comp_expense": side("支出", comparison["expense"]),
        "comp_income": side("收入", comparison["income"]),
        "alert_view": {
            "evaluated": alerts["evaluated"],
            "reason": alerts["reason"],
            "n": f"{alerts['threshold_n']:g}",
            "rows": alert_items,
            "notes": alert_notes,
        },
    }


@app.get("/report", response_class=HTMLResponse)
def report_page(request: Request, month: str = ""):
    """月度报告页（Stage 4）：月份选择 + 收支合计 + 一级汇总 + 12 月趋势 + 环比 + 异常提醒。

    默认展示最近已完成自然月（服务层口径）；显式 month 查看部分月/未来月 → 页面状态提示。
    month 格式非法 → 顶部提示并回退最近已完成自然月（不 500）。
    """
    error = ""
    with SessionLocal() as session:
        try:
            report = build_monthly_report(session, month=month or None)
        except ValueError as exc:
            error = str(exc)
            report = build_monthly_report(session)  # 非法月份回退默认（最近已完成自然月）
        alerts = alert_monthly_categories(session, month=report["month"])
    view = _report_view(report, alerts)
    view["error"] = error or None
    return templates.TemplateResponse(request, "report.html", view)


# ---------------------------------------------------------------------------
# 阶段 2 · 账单导入 Web 层：上传 → 解析 → 预览 → 确认（单事务入库）/ 取消
# 复用 importing.py 服务层；确认前只写 data/tmp_import/{token}.json（临时预览数据），
# 不产生任何正式交易；解析失败/取消/预览过期均不会部分入库。
# ---------------------------------------------------------------------------

_TMP_IMPORT_DIR = _BASE_DIR.parent / "data" / "tmp_import"
_TOKEN_RE = re.compile(r"^[0-9a-f]{32}$")


def _save_token_records(records) -> str:
    """预览记录落临时 JSON（含日期序列化），返回 token。"""
    _TMP_IMPORT_DIR.mkdir(parents=True, exist_ok=True)
    token = uuid.uuid4().hex
    payload = json.dumps(records, ensure_ascii=False, default=str)
    (_TMP_IMPORT_DIR / f"{token}.json").write_text(payload, encoding="utf-8")
    return token


def _load_token_records(token: str | None):
    """按 token 读取预览记录；token 非法/文件不存在返回 None（预览过期）。"""
    if not token or not _TOKEN_RE.fullmatch(token):
        return None
    p = _TMP_IMPORT_DIR / f"{token}.json"
    if not p.exists():
        return None
    records = json.loads(p.read_text(encoding="utf-8"))
    for rec in records:
        rec["tx_date"] = date.fromisoformat(rec["tx_date"])
    return records


def _drop_token(token: str) -> None:
    """丢弃预览数据（确认/取消后调用）。"""
    if token and _TOKEN_RE.fullmatch(token):
        (_TMP_IMPORT_DIR / f"{token}.json").unlink(missing_ok=True)


def _detect_platform(filename: str) -> str:
    """按文件名/扩展名判断平台：微信（xlsx）或支付宝（csv）。"""
    lower = (filename or "").lower()
    if lower.endswith(".xlsx") or "微信" in filename:
        return "wechat"
    return "alipay"


@app.get("/import", response_class=HTMLResponse)
def import_page(request: Request, error: str = "", msg: str = ""):
    """导入入口页：上传微信 xlsx / 支付宝 csv（解析成功仅预览，不自动入库）。"""
    return templates.TemplateResponse(
        request, "import.html",
        {"active": "import", "error": error, "msg": msg},
    )


@app.post("/import/upload", response_class=HTMLResponse)
async def import_upload(request: Request, file: UploadFile = File(...)):
    """上传并解析：解析失败 → 原页报错（零写入）；成功 → 预览 token。"""
    content = await file.read()
    if not content:
        return import_page(request, error="文件为空，请选择账单文件后上传")
    platform = _detect_platform(file.filename or "")
    suffix = ".xlsx" if platform == "wechat" else ".csv"
    try:
        _TMP_IMPORT_DIR.mkdir(parents=True, exist_ok=True)
        tmp_file = _TMP_IMPORT_DIR / f"{uuid.uuid4().hex}{suffix}"
        tmp_file.write_bytes(content)
        if platform == "wechat":
            records = parse_wechat_xlsx(str(tmp_file))
        else:
            records = parse_alipay_csv(str(tmp_file))
    except ValueError as exc:
        return import_page(request, error=f"解析失败：{exc}。未写入任何数据，请检查文件后重试。")
    finally:
        tmp_file.unlink(missing_ok=True)  # 解析完成即删原始上传（后续用 token JSON）
    if not records:
        return import_page(request, error="文件中没有可导入的有效收支记录（退款/中性交易等已自动排除）。")
    token = _save_token_records(records)
    return RedirectResponse(f"/import/preview?token={token}", status_code=303)


@app.get("/import/preview", response_class=HTMLResponse)
def import_preview(request: Request, token: str = ""):
    """预览页：总行数/收支笔数与金额/重复行/无法自动分类行；确认前不写正式数据。"""
    records = _load_token_records(token)
    if records is None:
        return import_page(request, error="预览已失效（可能已确认或取消），请重新上传文件。")
    with SessionLocal() as session:
        preview = build_preview(session, records)
        labels = _category_labels(session)
        rows_out = []
        for rec, prow in zip(records, preview["rows"]):
            dup = prow["duplicate"]
            if rec["tx_type"] == "income":
                status = "收入·其他"
                pending = False
            else:
                result = _classify(session, rec["remark"], rec["amount_cents"], "expense")
                if result.get("category_id") and result.get("is_unclassified") is False:
                    status = labels.get(result["category_id"], "?")
                    pending = False
                else:
                    status = "无法自动分类"
                    pending = True  # 导入时落"其他"并标 unclassified（待用户确认）
            rows_out.append({
                "tx_date": rec["tx_date"].isoformat(),
                "tx_type": rec["tx_type"],
                "amount_text": _cents_to_yuan_text(rec["amount_cents"]),
                "remark": rec["remark"],
                "duplicate": dup,
                "status": status,
                "pending": pending,
            })
    pending_n = sum(1 for x in rows_out if x["pending"])
    return templates.TemplateResponse(
        request, "preview.html",
        {"active": "import", "token": token, "pv": preview, "rows": rows_out,
         "expense_sum_text": _cents_to_yuan_text(preview["expense_sum_cents"]),
         "income_sum_text": _cents_to_yuan_text(preview["income_sum_cents"]),
         "duplicate_sum_text": _cents_to_yuan_text(preview["duplicate_sum_cents"]),
         "pending_n": pending_n},
    )


@app.post("/import/confirm", response_class=HTMLResponse)
def import_confirm(request: Request, token: str = Form(...)):
    """用户确认导入：单事务入库（服务层），随后丢弃预览数据。"""
    records = _load_token_records(token)
    if records is None:
        return import_page(request, error="预览已失效，请重新上传文件（本次未写入任何数据）。")
    try:
        with SessionLocal() as session:
            result = import_records(session, records)
    except ValueError as exc:
        return import_page(request, error=f"导入失败：{exc}（已整批回滚，未写入任何数据）。")
    finally:
        _drop_token(token)
    msg = f"导入成功 {result['imported']} 笔" + (f"，跳过重复 {result['skipped']} 笔" if result["skipped"] else "")
    return RedirectResponse(f"/txs?msg={quote(msg)}", status_code=303)


@app.post("/import/cancel", response_class=HTMLResponse)
def import_cancel(request: Request, token: str = Form(...)):
    """取消导入：仅丢弃预览数据，不写任何交易。"""
    _drop_token(token)
    return RedirectResponse("/import?msg=已取消，未写入任何数据", status_code=303)


# ---------------------------------------------------------------------------
# Stage 3 · 对话记账代理（S3-P0）：POST /api/ai/parse
# 三态 success/confirm/error；任何状态都不直接写 Transaction（确认后走 /add）。
# key 仅后端 .env；限流单机全局窗口；日志不含请求正文。
# ---------------------------------------------------------------------------

_AI_LIMITER = llm_svc.FixedWindowRateLimiter(
    int(llm_svc.load_settings()["AI_RATE_LIMIT_PER_MIN"])
)


@app.post("/api/ai/parse")
async def ai_parse(request: Request):
    """自然语言 → 三态解析结果（不落库）。

    输入 JSON：{"text": "..."}；输出见 llm.parse_natural_language 的契约。
    限流超窗 → HTTP 429（rate_limited）。
    """
    if not _AI_LIMITER.allow():
        return JSONResponse(
            status_code=429,
            content={"status": "error", "error_code": "rate_limited",
                     "error": "请求过于频繁，请稍后再试", "remark": None, "candidates": []},
        )
    try:
        payload = await request.json()
    except Exception:
        return JSONResponse(content={"status": "error", "error_code": "bad_request",
                                     "error": "请求体须为 JSON", "remark": None, "candidates": []})
    text = (payload or {}).get("text")
    if not isinstance(text, str) or not text.strip():
        return JSONResponse(content={"status": "error", "error_code": "empty_text",
                                     "error": "text 不能为空", "remark": text, "candidates": []})
    with SessionLocal() as session:
        result = llm_svc.parse_natural_language(session, text)
    # 日志纪律：不记录请求正文/解析明细，仅计数（FastAPI 访问日志天然只含路径/状态）。
    return JSONResponse(content=result)


@app.get("/ai", response_class=HTMLResponse)
def ai_page(request: Request):
    """对话记账页（S3-P1）：输入一句记账口语 → 解析候选 → 用户确认后经 /api/ai/confirm 入库。"""
    return templates.TemplateResponse(request, "ai.html", {"active": "ai"})


@app.post("/api/ai/confirm")
async def ai_confirm(request: Request):
    """对话记账确认入库：用户确认后才调用 create_transaction()（parse 任何状态本身不落库）。

    输入 JSON：{amount_cents:int, tx_type, tx_date:'YYYY-MM-DD', remark,
               category_id:str|null, source: builtin_rule|user_rule|manual|unclassified}。
    category_id 为空 → 落对应方向兜底类目并记 unclassified（宁缺勿错，后续可编辑改分）。
    """
    try:
        payload = await request.json()
    except Exception:
        return JSONResponse(status_code=400, content={"ok": False, "error": "请求体须为 JSON"})
    amount = payload.get("amount_cents")
    tx_type = payload.get("tx_type")
    tx_date = payload.get("tx_date")
    remark = payload.get("remark") or ""
    category_id = payload.get("category_id") or None
    source = payload.get("source", "manual")
    if not isinstance(amount, int) or amount <= 0:
        return JSONResponse(status_code=400, content={"ok": False, "error": "金额非法（须为大于 0 的整数分）"})
    if tx_type not in ("expense", "income"):
        return JSONResponse(status_code=400, content={"ok": False, "error": "类型非法"})
    if source not in ("builtin_rule", "user_rule", "manual", "unclassified"):
        return JSONResponse(status_code=400, content={"ok": False, "error": "分类来源非法"})
    try:
        tx_date_obj = datetime.strptime(tx_date, "%Y-%m-%d").date() if tx_date else None
        if tx_date_obj is None:
            return JSONResponse(status_code=400, content={"ok": False, "error": "日期非法"})
        with SessionLocal() as session:
            if category_id is None:
                fb = llm_svc.fallback_leaf(session, tx_type)  # 选"未分类"→ 落方向兜底叶子
                category_id = fb.id
                if source != "unclassified":
                    source = "unclassified"
            create_transaction(
                session,
                amount=amount,
                tx_type=tx_type,
                tx_date=tx_date_obj,
                remark=remark,
                pay_method="其他",
                classification_method="manual",
                category_id=category_id,
                source_override=source,
            )
    except ValueError as exc:
        return JSONResponse(status_code=400, content={"ok": False, "error": str(exc)})
    return JSONResponse(content={"ok": True})


# ---------------------------------------------------------------------------
# 阶段 6.2 · AI Gateway：App → 本服务 → DeepSeek（仅转发用户输入文本）
# 鉴权：App 携带固定 Gateway Token（Q1 裁决方案 A）；DeepSeek key 只在服务器；
# 限流复用 Stage 3 同一 _AI_LIMITER；不落库、不接收账本数据、不返回金额/日期。
# ---------------------------------------------------------------------------

@app.post("/api/gateway/suggest")
async def gateway_suggest_endpoint(request: Request):
    """App 侧 AI 记账入口的 LLM 理解代理（不落库）。

    请求头：`X-Gateway-Token: <固定 Token>`；请求体：`{"text": "...", "kind": "expense|income"}`。
    响应：`{ok:true, direction, merchant, scene, suggestions[]}` 或
         `{ok:false, error_code, error}`（状态码由 gateway_svc.status_for 映射）。
    """
    if not _AI_LIMITER.allow():
        return JSONResponse(
            status_code=429,
            content={"ok": False, "error_code": "rate_limited", "error": "请求过于频繁，请稍后再试"},
        )
    token = request.headers.get("X-Gateway-Token", "")
    try:
        payload = await request.json()
    except Exception:
        return JSONResponse(
            status_code=400,
            content={"ok": False, "error_code": "bad_request", "error": "请求体须为 JSON"},
        )
    if not isinstance(payload, dict):
        return JSONResponse(
            status_code=400,
            content={"ok": False, "error_code": "bad_request", "error": "请求体须为 JSON 对象"},
        )
    result = gateway_svc.gateway_suggest(
        text=payload.get("text"),
        kind=payload.get("kind", "expense"),
        token=token,
    )
    if result.get("ok"):
        return JSONResponse(content=result)
    return JSONResponse(status_code=gateway_svc.status_for(result.get("error_code")), content=result)


@app.post("/api/gateway/budget-advice")
async def gateway_budget_advice_endpoint(request: Request):
    """预算调整建议代理（Stage 6.5）：只转发聚合摘要文本，返回建议文本（不落库）。

    请求头：`X-Gateway-Token`；请求体：`{"summary_text": "..."}`（服务端构造的聚合摘要）。
    """
    if not _AI_LIMITER.allow():
        return JSONResponse(
            status_code=429,
            content={"ok": False, "error_code": "rate_limited", "error": "请求过于频繁，请稍后再试"},
        )
    token = request.headers.get("X-Gateway-Token", "")
    try:
        payload = await request.json()
    except Exception:
        return JSONResponse(
            status_code=400,
            content={"ok": False, "error_code": "bad_request", "error": "请求体须为 JSON"},
        )
    if not isinstance(payload, dict):
        return JSONResponse(
            status_code=400,
            content={"ok": False, "error_code": "bad_request", "error": "请求体须为 JSON 对象"},
        )
    result = gateway_svc.gateway_budget_advice(
        summary_text=payload.get("summary_text"),
        token=token,
    )
    if result.get("ok"):
        return JSONResponse(content=result)
    return JSONResponse(status_code=gateway_svc.status_for(result.get("error_code")), content=result)


@app.post("/api/gateway/ask-intent")
async def gateway_ask_intent_endpoint(request: Request):
    """自然语言查账的意图识别代理（Stage 6.6）：只回 intent/time_type 两个枚举（不落库）。

    请求头：`X-Gateway-Token`；请求体：`{"text": "这个月花了多少钱"}`。
    响应：`{ok:true, intent, time_type}` 或 `{ok:false, error_code, error}`。
    **只透传意图枚举**：模型输出里的金额/日期/N/类目等字段一律丢弃；账务数字只由 App 本地
    确定性解析 + 数据库查询产生（LLM 不生成任何账务事实）。
    """
    if not _AI_LIMITER.allow():
        return JSONResponse(
            status_code=429,
            content={"ok": False, "error_code": "rate_limited", "error": "请求过于频繁，请稍后再试"},
        )
    token = request.headers.get("X-Gateway-Token", "")
    try:
        payload = await request.json()
    except Exception:
        return JSONResponse(
            status_code=400,
            content={"ok": False, "error_code": "bad_request", "error": "请求体须为 JSON"},
        )
    if not isinstance(payload, dict):
        return JSONResponse(
            status_code=400,
            content={"ok": False, "error_code": "bad_request", "error": "请求体须为 JSON 对象"},
        )
    result = gateway_svc.gateway_ask_intent(text=payload.get("text"), token=token)
    if result.get("ok"):
        return JSONResponse(content=result)
    return JSONResponse(status_code=gateway_svc.status_for(result.get("error_code")), content=result)


# ---------------------------------------------------------------------------
# 阶段 4.3 · 自然语言查账：GET /ask 页 + POST /api/ask
# 展示纪律：结果卡只展示 ask_ledger 服务层返回（ok 的金额为分、count 为整数、period 为服务层区间）；
# 页面仅做"分→元"文本格式化与文案，不进行任何账务聚合/换算/比较；LLM 不生成账务数字。
# 限流/key/不可用语义沿用 Stage 3：同一 _AI_LIMITER 全局固定窗口；key 仅 .env；日志不含正文。
# ---------------------------------------------------------------------------

@app.get("/ask", response_class=HTMLResponse)
def ask_page(request: Request):
    """自然语言查账页：输入问句 → /api/ask 返回 ok/clarify/unsupported/error 并展示。"""
    return templates.TemplateResponse(request, "ask.html", {"active": "ask"})


@app.post("/api/ask")
async def api_ask(request: Request):
    """查账接口：{text} → ask_ledger 确定性结果（不写库）。

    限流超窗 → 429（error_code=rate_limited）；模型不可用/未配置 key → error + error_code
    （服务层 ask_ledger 复用 Stage 3 LLMError 语义，不降级编数字）。
    """
    if not _AI_LIMITER.allow():
        return JSONResponse(
            status_code=429,
            content={"status": "error", "error_code": "rate_limited",
                     "error": "请求过于频繁，请稍后再试"},
        )
    try:
        payload = await request.json()
    except Exception:
        return JSONResponse(status_code=400,
                            content={"status": "error", "error_code": "bad_request",
                                     "error": "请求体须为 JSON"})
    if not isinstance(payload, dict):
        return JSONResponse(status_code=400,
                            content={"status": "error", "error_code": "bad_request",
                                     "error": "请求体须为 JSON 对象"})
    text = payload.get("text")
    if not isinstance(text, str) or not text.strip():
        return JSONResponse(status_code=400,
                            content={"status": "error", "error_code": "empty_text",
                                     "error": "text 不能为空"})
    with SessionLocal() as session:
        result = ask_ledger(session, text)
    # 日志纪律：不记录问句正文/查询明细，仅计数（FastAPI 访问日志只含路径/状态）。
    return JSONResponse(content=result)

# ---------------------------------------------------------------------------
# 阶段 5.3 · 预算页与建议接口：GET /budget + POST /budget/set + POST /api/budget/advice
# 展示纪律：页面只展示 budget_progress / get_budgets / budget_advice 服务层返回的数字，
# 金额一律服务层整数分 → 仅格式化元文本；进度条宽度用服务层 usage_pct；前端零预算计算。
# 限流：复用 Stage 3 现有 _AI_LIMITER（同一实例，不新建 limiter）。
# ---------------------------------------------------------------------------

def _budget_view(progress: dict) -> dict:
    """预算进度服务层返回 → 页面展示视图（仅文本格式化与进度条宽度，不重算任何预算数字）。"""

    def item(p: dict) -> dict:
        usage = p["usage_pct"]
        return {
            **p,
            "budget_text": _cents_to_yuan_text(p["budget_cents"]),
            "spent_text": _cents_to_yuan_text(p["spent_cents"]),
            "remaining_text": _cents_to_yuan_text(p["remaining_cents"]),
            "usage_text": f"{usage:g}%" if usage is not None else "不可计算",
            "bar_width": min(usage, 100) if usage is not None else 0,  # 仅裁剪条宽，不改数字
        }

    return {
        "month": progress["month"],
        "as_of": progress["as_of"],
        "total": item(progress["total"]) if progress["total"] is not None else None,
        "categories": [item(c) for c in progress["categories"]],
        "orphans": [
            {"budget_text": _cents_to_yuan_text(o["budget_cents"])}
            for o in progress["orphans"]
        ],
    }


@app.get("/budget", response_class=HTMLResponse)
def budget_page(request: Request, msg: str = "", error: str = ""):
    """预算页：设置总/分类预算，展示当月进度（已支出/剩余/使用率/超支）与 orphan 标记。"""
    with SessionLocal() as session:
        progress = budget_progress(session)
        expense_tree = get_category_tree(session, "expense")
    view = _budget_view(progress)
    view.update({"active": "budget", "msg": msg, "error": error, "expense_tree": expense_tree})
    return templates.TemplateResponse(request, "budget.html", view)


@app.post("/budget/set", response_class=HTMLResponse)
def budget_set(
    request: Request,
    scope_type: str = Form("total"),
    amount: str = Form(...),
    category_id: str = Form(""),
):
    """保存预算（总/分类）：金额经既有 parse_amount_to_cents（两位小数内），同 scope 覆盖更新。"""
    try:
        amount_cents = parse_amount_to_cents(amount)
        with SessionLocal() as session:
            set_budget(session, scope_type, amount_cents, category_id=category_id or None)
    except ValueError as exc:
        return RedirectResponse("/budget?error=" + quote(str(exc)), status_code=303)
    return RedirectResponse("/budget?msg=" + quote("预算已保存"), status_code=303)


@app.post("/api/budget/advice")
async def api_budget_advice(request: Request):
    """生成当月预算调整建议（用户显式点击触发；只读，不写库）。

    限流复用 Stage 3 同一 _AI_LIMITER（超窗 429=rate_limited）；LLM 不可用/返回异常 →
    error + error_code（服务层 budget_advice 语义），不降级编建议。
    """
    if not _AI_LIMITER.allow():
        return JSONResponse(
            status_code=429,
            content={"status": "error", "error_code": "rate_limited",
                     "error": "请求过于频繁，请稍后再试", "advice": None},
        )
    with SessionLocal() as session:
        result = budget_advice(session)
    return JSONResponse(content=result)

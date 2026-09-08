"""Stage 4.3 自然语言查账服务（app/services/ask.py）。

职责：一句中文查账问句 → LLM 识别意图枚举 + 本地确定性解析（N/日期端点/类目）→
SQLAlchemy 确定性聚合 → 返回数字。LLM 不生成、不看到任何账务数字（其输出仅意图枚举）。
依赖边界：依赖 app.models（Category/Transaction）与 app.services.llm（LLMError、chat_for_ask_intent）。
业务链路位置：/api/ask、/ask 页数据源（本轮先落服务层 + 测试/评测，页面后做）。
关键纪律（STAGE4-PLAN v0.2，冻结口径）：
- LLM 输出仅 {intent, time_type}，服务端枚举校验；非法/缺失 → clarify；
- 时间类型、N（近 N 天）、具体日期端点、类目全部由原句**本地确定性解析**；解析失败/歧义 → clarify（绝不猜）；
- 本地解析结果与 LLM 时间类型不一致 → clarify（不猜不答非所问）；
- 类目必须映射并校验到当前冻结树（不存在/跨方向歧义/多候选 → clarify）；
- 账务数字仅由确定性 SQL 聚合产出（金额整数分，balance 可为负）；
- 复用 Stage 3 LLM 通道语义：key 只存 .env；unconfigured/unavailable/timeout/bad_response → status=error + error_code；
- 不支持意图（预算/预测/建议等）→ status=unsupported（明确拒绝，不编造）。
"""

import re
from collections import defaultdict
from datetime import date, timedelta
from typing import Callable, Dict, List, Optional, Tuple

from sqlalchemy.orm import Session

from app.models import Category, Transaction
from app.services import llm as llm_svc

# 契约枚举（冻结）：LLM 输出仅允许这两个集合内的取值。
INTENTS = {"expense_total", "income_total", "balance", "count", "unsupported"}
TIME_TYPES = {"this_month", "last_month", "today", "recent_days", "month", "range", "unsupported"}

# 意图 → 收支方向（balance/count 无方向；仅 expense_total/income_total 有）。
_INTENT_DIRECTION = {"expense_total": "expense", "income_total": "income"}

# 相对时间词
_THIS_MONTH_WORDS = ("这个月", "本月", "这月")
_LAST_MONTH_WORDS = ("上个月", "上月")
_TODAY_WORDS = ("今天", "今日")
_REL_DAYS = {"昨天": -1, "昨日": -1, "前天": -2, "明天": 1, "后天": 2}

_CN_NUM = {"一": 1, "二": 2, "两": 2, "三": 3, "四": 4, "五": 5,
           "六": 6, "七": 7, "八": 8, "九": 9, "十": 10}
_N_DAYS_RE = re.compile(r"(?:近|最近|过去|这)\s*([0-9]+|[一二两三四五六七八九十]+)\s*天")
_WEEK_DAYS = {"近一周": 7, "近两周": 14, "最近一周": 7, "最近两周": 14, "这一周": 7}

_ABS_DATE_RE = re.compile(r"(\d{4})[-/年](\d{1,2})[-/月](\d{1,2})[日号]?")
_ABS_MONTH_RE = re.compile(r"(\d{4})[-/年](\d{1,2})")
_BARE_MONTH_RE = re.compile(r"(?<![\d月])(\d{1,2})月")
_CN_DATE_RE = re.compile(r"(\d{1,2})月(\d{1,2})[日号]?")
_BARE_DAY_RE = re.compile(r"(?:^|[^\d])(\d{1,2})[日号]$")


def _last_day_of(year: int, month: int) -> date:
    """该自然月末日（本月/上月/指定月窗口上界；随后统一 min(…, today) 截断）。"""
    y, m = (year, month + 1) if month < 12 else (year + 1, 1)
    return date(y, m, 1) - timedelta(days=1)


# ---------------- 本地确定性时间解析（N / 指定月 / 相对月 / 今天 / 起止端点） ----------------

def _parse_n_days(text: str) -> Optional[int]:
    """'近 N 天' 的 N（阿拉伯或常见汉字数字）→ 天数；无/无法确定 → None（澄清）。"""
    m = _N_DAYS_RE.search(text)
    if m:
        token = m.group(1)
        n = int(token) if token.isdigit() else _CN_NUM.get(token)
        if n and n > 0:
            return n
        return None
    for word, days in _WEEK_DAYS.items():
        if word in text:
            return days
    return None


def _date_from_token(token: str, today: date) -> Optional[date]:
    """时间端点 token → date：绝对日期 / 中文 M月D日 / 相对日 / 今天词；不可解析 → None。"""
    token = token.strip()
    if not token:
        return None
    for word, delta in _REL_DAYS.items():
        if token.startswith(word):
            return today + timedelta(days=delta)
    if token in ("今天", "今日", "现在", "至今", "目前"):
        return today
    m = _ABS_DATE_RE.search(token)
    if m:
        try:
            return date(int(m.group(1)), int(m.group(2)), int(m.group(3)))
        except ValueError:
            return None
    m = _CN_DATE_RE.search(token)
    if m:
        try:
            return date(today.year, int(m.group(1)), int(m.group(2)))
        except ValueError:
            return None
    return None


def _parse_range(text: str, today: date) -> Optional[Tuple[date, date]]:
    """起止范围端点（'从 A 到 B / A 至 B / A~B'）：两端都须本地确定；否则 None → 澄清。

    右端支持仅 'N日'（沿用左端年月）与 '现在/至今'（=today）；左端可带 '从/自' 前缀。
    次序颠倒（from > to）→ None（澄清）。
    """
    match = None
    for sep in ("到", "至", "～", "~", "—", "－"):
        idx = text.find(sep)
        if idx >= 0:
            match = (idx, sep)
            break
    if match is None:
        return None
    idx, sep = match
    left = text[:idx].strip()
    right = text[idx + len(sep):].strip()
    # 截断到句末标点
    right = re.split(r"[，。；,!?？]", right)[0]
    left = re.sub(r"^(从|自)", "", left).strip()
    if not left or not right:
        return None
    start = _date_from_token(left, today)
    end = _date_from_token(right, today)
    if end is None:
        m = _BARE_DAY_RE.search(right)
        if m and start is not None:
            try:
                end = date(start.year, start.month, int(m.group(1)))
            except ValueError:
                end = None
    if start is None or end is None:
        return None
    if end < start:
        return None  # 起止颠倒 → 澄清
    return start, end


# ---------------- 类目本地解析（映射并校验到当前冻结树） ----------------

def _category_index(session: Session):
    """一次取全树：top id → 叶子 id 列表；节点名 → [(node…)]（top 与叶子均登记，含 kind）。"""
    cats = session.query(Category).all()
    by_parent: Dict[str, List[Category]] = defaultdict(list)
    names: Dict[str, List[Category]] = defaultdict(list)
    for c in cats:
        names[c.name].append(c)
        if c.parent_id is not None:
            by_parent[c.parent_id].append(c)
    return by_parent, names


def _resolve_category(
    session: Session, text: str, direction: Optional[str]
) -> Tuple[Optional[List[str]], Optional[str], Optional[str]]:
    """按冻结树匹配原句类目名（本地权威）。

    返回 (leaf_ids|None, name|None, clarify_reason|None)：
    - 命中一级 → 其全部叶子 id；命中叶子 → 单叶子 id；
    - 同名嵌套（短名被长名包含）→ 取长名；kind 与方向冲突 → 澄清；
    - 多个不同类目 / 方向无关时的跨方向同名 → 澄清（宁缺勿错）。
    """
    _, names = _category_index(session)
    hits = [(n, nds) for n, nds in names.items() if n and n in text]
    if not hits:
        return None, None, None
    # 长名覆盖短名（如 '红包礼金' 覆盖其子串 '红包'）
    hits.sort(key=lambda h: len(h[0]), reverse=True)
    kept: List[Tuple[str, List[Category]]] = []
    for name, nds in hits:
        if any(kname != name and name in kname for kname, _ in kept):
            continue
        kept.append((name, nds))
    original_names = [k[0] for k in kept]

    if direction in ("expense", "income"):
        kept = [(n, [c for c in nds if c.kind == direction]) for n, nds in kept]
        kept = [k for k in kept if k[1]]
        if not kept:
            shown = "、".join(original_names[:2])
            return None, None, f"“{shown}”与本次查询的收支方向不一致，请确认类目"
    if len(kept) > 1:
        shown = "、".join(n for n, _ in kept[:2])
        return None, None, f"“{shown}”同时指向多个类目，请明确要查哪一个"

    name, nodes = kept[0]
    by_parent, _ = _category_index(session)  # 树索引（含 children 映射）
    leaf_ids: List[str] = []
    for node in nodes:
        if node.parent_id is None:
            leaf_ids.extend(c.id for c in by_parent.get(node.id, []))
        else:
            leaf_ids.append(node.id)
    if not leaf_ids:
        return None, None, f"类目“{name}”没有可统计的叶子类目"
    return leaf_ids, name, None


# ---------------- 主流程 ----------------

def ask_ledger(
    session: Session,
    text: str,
    today: Optional[date] = None,
    llm_call: Optional[Callable] = None,
    trace: bool = False,
) -> dict:
    """一句中文查账问句 → 确定性查询结果（本函数**不写库**）。

    参数：llm_call 可注入（默认真实 llm.chat_for_ask_intent；测试打桩不联网）；
        trace=True 时附 "_trace"（LLM 原始枚举 + 本地解析 spec + 类目，评测诊断用）。
    返回契约：
        ok:          {"status":"ok","kind":"ask","intent","period_from","period_to",
                      "category_name","amount_cents","count"}
        clarify:     {"status":"clarify","kind":"ask","question","intent","time_type"}
        unsupported: {"status":"unsupported","kind":"ask","reason","intent"}
        error:       {"status":"error","kind":"ask","error_code","error"}（LLM 通道不可用等）
    判卷口径（STAGE4-PLAN v0.2）：主样本必须 ok/unsupported 且数字精确（分）；Q11/Q12 必须 clarify；
    主样本若返回 clarify/error 判失败。
    """
    text = (text or "").strip()
    today = today or date.today()
    if not text:
        return _clarify("请描述你想查的内容，如：本月支出了多少", None, None)

    try:
        llm_data = (llm_call or llm_svc.chat_for_ask_intent)(text)
    except llm_svc.LLMError as exc:
        return {"status": "error", "kind": "ask", "error_code": exc.code, "error": str(exc)}
    if not isinstance(llm_data, dict):
        return _clarify("没能理解你想查什么，请换个说法", None, None)

    intent = llm_data.get("intent")
    time_type = llm_data.get("time_type")
    if intent not in INTENTS:
        return _clarify("没能理解你想查什么，请换个说法（如：本月支出了多少）", intent, time_type)
    if intent == "unsupported":
        return {"status": "unsupported", "kind": "ask",
                "reason": "预算/预测/建议类问题暂不支持（预算属后续阶段），仅支持查账事实", "intent": "unsupported"}
    if time_type not in TIME_TYPES or time_type == "unsupported":
        return _clarify("没能确定查询的时间范围，请说明（如：本月 / 上月 / 近 7 天 / 2026-03）",
                        intent, time_type)

    direction = _INTENT_DIRECTION.get(intent)

    # ---- 时间：本地权威解析（与 LLM 时间类型交叉校验，不一致 → 澄清） ----
    spec = _resolve_time(text, today, time_type)
    if spec is None:
        return _clarify("没能确定查询的时间范围，请说明（如：本月 / 上月 / 近 7 天 / 2026-03）",
                        intent, time_type)
    local_type, from_d, to_d, n_days, ym = spec
    if local_type != time_type:
        return _clarify("时间范围没看明白，请明确（如：本月 / 上月 / 近 7 天 / 指定起止日期）",
                        intent, time_type)

    # ---- 类目：本地映射并校验到冻结树 ----
    leaf_ids, category_name, cat_reason = _resolve_category(session, text, direction)
    if cat_reason is not None:
        return _clarify(cat_reason, intent, time_type)

    # ---- 账务事实：确定性 SQL 聚合（金额整数分） ----
    rows = (
        session.query(Transaction)
        .filter(Transaction.tx_date >= from_d, Transaction.tx_date <= to_d)
        .all()
    )
    if leaf_ids:
        rows = [r for r in rows if r.category_id in set(leaf_ids)]
    expense_total = sum(r.amount for r in rows if r.tx_type == "expense")
    income_total = sum(r.amount for r in rows if r.tx_type == "income")

    result = {
        "status": "ok",
        "kind": "ask",
        "intent": intent,
        "period_from": from_d.isoformat(),
        "period_to": to_d.isoformat(),
        "category_name": category_name,
        "amount_cents": None,
        "count": None,
    }
    if intent == "expense_total":
        result["amount_cents"] = expense_total
    elif intent == "income_total":
        result["amount_cents"] = income_total
    elif intent == "balance":
        result["amount_cents"] = income_total - expense_total
    else:  # count
        result["count"] = len(rows)
    if trace:
        result["_trace"] = {
            "llm": {"intent": intent, "time_type": time_type},
            "time": {"type": local_type, "from": from_d.isoformat(), "to": to_d.isoformat()},
            "category": category_name,
        }
    return result


def _resolve_time(
    text: str, today: date, llm_time_type: str
) -> Optional[Tuple[str, date, date, Optional[int], Optional[Tuple[int, int]]]]:
    """本地确定性时间窗口：返回 (type, from_d, to_d, n_days, ym) 或 None（无法确定 → 澄清）。

    类型集合与 LLM 枚举一致；range 仅在 LLM 声明 range 且端点本地可解析时成立。
    """
    cands: List[Tuple[str, Optional[int], Optional[Tuple[int, int]]]] = []

    if any(w in text for w in _THIS_MONTH_WORDS):
        cands.append(("this_month", None, None))
    if any(w in text for w in _LAST_MONTH_WORDS):
        cands.append(("last_month", None, None))
    if any(w in text for w in _TODAY_WORDS):
        cands.append(("today", None, None))
    n_days = _parse_n_days(text)
    if n_days:
        cands.append(("recent_days", n_days, None))
    for ym in _month_candidates(text, today):
        cands.append(("month", None, ym))

    # range：仅 LLM 声明 range 才解析端点；端点本地确定唯一窗口。
    if llm_time_type == "range":
        if cands:
            return None  # 与其它时间表达混杂 → 澄清
        rng = _parse_range(text, today)
        if rng is None:
            return None
        start, end = rng
        return ("range", start, min(end, today), None, None)

    if not cands:
        return None
    if len(cands) > 1:
        return None  # 多个不同时间表达（如"上月和这个月"）→ 澄清
    typ, n, ym = cands[0]
    if typ == "this_month":
        return typ, date(today.year, today.month, 1), today, None, None
    if typ == "last_month":
        y, m = (today.year, today.month - 1) if today.month > 1 else (today.year - 1, 12)
        return typ, date(y, m, 1), min(_last_day_of(y, m), today), None, None
    if typ == "today":
        return typ, today, today, None, None
    if typ == "recent_days":
        return typ, today - timedelta(days=n_days - 1), today, n_days, None
    if typ == "month":
        y, m = ym
        return typ, date(y, m, 1), min(_last_day_of(y, m), today), None, ym
    return None


def _month_candidates(text: str, today: date) -> List[Tuple[int, int]]:
    """指定月候选：绝对 YYYY[-/年]M（排除完整日期）优先；否则独立 'M月'（取 today 年）。"""
    out: List[Tuple[int, int]] = []
    for m in _ABS_MONTH_RE.finditer(text):
        rest = text[m.end():]
        if re.match(r"^-\d{1,2}", rest):
            continue
        y, mon = int(m.group(1)), int(m.group(2))
        if 1 <= mon <= 12:
            out.append((y, mon))
    if not out:
        for m in _BARE_MONTH_RE.finditer(text):
            mon = int(m.group(1))
            out.append((today.year, mon))
    return out


def _clarify(question: str, intent, time_type) -> dict:
    return {"status": "clarify", "kind": "ask", "question": question,
            "intent": intent if intent in INTENTS else None,
            "time_type": time_type if time_type in TIME_TYPES else None}

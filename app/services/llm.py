"""Stage 3 轻后端 LLM 代理（services/llm.py）。

职责：
- 配置加载（.env：DEEPSEEK_API_KEY / BASE_URL / MODEL / AI_RATE_LIMIT_PER_MIN / TIMEOUT）；
- 确定性金额 / 日期 / 方向解析（本地权威，LLM 不得生成/修改/覆盖这两个字段，收到即丢弃）；
- DeepSeek HTTP 直调（标准库 urllib，零新增运行依赖）；
- 候选校验（仅允许现有叶子类目）+ 三态主流程 parse_natural_language()。

依赖边界：仅标准库 + app.services.classify（规则命中判断）。
业务链路位置：/api/ai/parse 的服务层；任何状态都不直接写 Transaction，
入库仍走 Stage 1 create_transaction（用户确认后）。
关键纪律（STAGE3-TECH-SPEC v2.0）：
- 规则命中（builtin/user）→ 直接返回规则结果，不调用 LLM；仅未命中才调 LLM；
- LLM 建议 ≤3 个现有叶子类目，服务端二次校验，非法丢弃；候选恒含显式"未分类"；
- 金额/日期仅能唯一确定才返回，否则进入 confirm 澄清（不猜）；
- 单元测试全程打桩不联网；key 不进代码/日志/测试数据/git。
"""

import json
import os
import re
import threading
import urllib.error
import urllib.request
from datetime import date, timedelta
from pathlib import Path
from typing import Dict, List, Optional

from app.models import Category
from app.services.classify import _classify, normalize

# ---------------- 配置 ----------------

_ENV_PATH = Path(__file__).resolve().parent.parent.parent / ".env"
_DEFAULTS = {
    "DEEPSEEK_API_KEY": "",
    "DEEPSEEK_BASE_URL": "https://api.deepseek.com",
    "DEEPSEEK_MODEL": "deepseek-chat",
    "AI_RATE_LIMIT_PER_MIN": "20",
    "AI_REQUEST_TIMEOUT_SEC": "10",
}


def load_settings() -> Dict[str, str]:
    """读取 .env（若存在）+ 环境变量覆盖，返回全部配置。key 仅在此读取，绝不写入代码/日志。"""
    values: Dict[str, str] = dict(_DEFAULTS)
    if _ENV_PATH.exists():
        for line in _ENV_PATH.read_text(encoding="utf-8").splitlines():
            line = line.strip()
            if not line or line.startswith("#") or "=" not in line:
                continue
            k, _, v = line.partition("=")
            values[k.strip()] = v.strip()
    for k in _DEFAULTS:
        if os.environ.get(k):
            values[k] = os.environ[k]
    return values


def is_llm_configured() -> bool:
    """是否已配置 DeepSeek key（未配置时 AI 相关接口返回 llm_unconfigured，其余功能可用）。"""
    return bool(load_settings()["DEEPSEEK_API_KEY"])


class LLMError(Exception):
    """LLM 调用受控错误：code ∈ {unconfigured, unavailable, timeout, bad_response}。"""

    def __init__(self, code: str, message: str):
        super().__init__(message)
        self.code = code


# ---------------- 确定性金额解析（本地权威） ----------------

# 金额数字 token：前后不得是数字/小数点（防 "30.555" 截出 "555"）；
# 有效性=带 ¥/￥、含两位内小数、或后跟单位(元/块/块钱/角)；"X块Y(角分口语)" 单位后紧跟数字 → 整句歧义。
_TOKEN_RE = re.compile(r"(?<![\d.])(¥|￥)?(\d+(?:\.\d{1,2})?)(?!\d)")
_UNIT_RE = re.compile(r"\s*(元|块|块钱|角)")  # 单位本身（尾随空格不吞入，供"紧邻数字"判定）


def parse_amount_from_text(text: str) -> Optional[int]:
    """从文本解析金额（分）。仅当出现**恰一个唯一金额**才返回；无/歧义/超两位/角分口语返回 None（澄清）。

    设计原因（STAGE3 v2.0）：金额由本地确定性解析权威负责；任何不确定一律进澄清，绝不让模型猜测。
    """
    cents_set: set = set()
    for m in _TOKEN_RE.finditer(text):
        prefix, num = m.group(1), m.group(2)
        tail = text[m.end():]
        um = _UNIT_RE.match(tail)
        # 角分口语仅指单位后**无空格紧邻**数字（如 "30块5"）；"35元 2026-09-05" 中空格分隔的
        # 独立数字串是其它信息（日期），不构成金额歧义。
        if um and tail[um.end():].startswith(tuple("0123456789")):
            return None  # 单位后紧跟数字（角分口语）→ 无法唯一确定
        unit = um.group(1) if um else None
        whole_s, _, frac_s = num.partition(".")
        if not (prefix or frac_s or unit):
            continue  # 裸整数（如 "3个人"）不是金额
        if unit == "角":
            if frac_s:
                return None
            cents_set.add(int(whole_s) * 10)  # 角 → 分
        else:
            cents = int(whole_s) * 100 + int((frac_s or "").ljust(2, "0") or "0")
            cents_set.add(cents)
    if len(cents_set) == 1:
        return cents_set.pop()
    return None  # 无金额 或 多个不同金额（歧义）


# ---------------- 确定性日期解析（本地权威，仅唯一确定） ----------------

_DATE_ABS = re.compile(r"(\d{4})-(\d{1,2})-(\d{1,2})")
_DATE_CN = re.compile(r"(\d{1,2})[月/](\d{1,2})[日号]?")
# "周几/星期X/礼拜X" 无"本周/下周"限定即无法唯一确定 → 必须澄清
_WEEKDAY_RE = re.compile(r"周[一二三四五六日天]|星期[一二三四五六日天]|礼拜[一二三四五六日天]")


def parse_date_from_text(text: str, today: Optional[date] = None):
    """从文本解析日期，返回 (date|None, ambiguous)。

    date：唯一确定的日期；None 表示文本无明确日期（调用方按默认今天处理）。
    ambiguous=True：出现无法唯一确定的日期表达（周几无上下文/多个不同日期）→ 调用方须澄清，不猜。
    """
    today = today or date.today()
    if _WEEKDAY_RE.search(text):
        return None, True  # 周几无上下文 → 歧义（宁缺勿错）
    found: set = set()
    for m in _DATE_ABS.finditer(text):
        try:
            found.add(date(int(m.group(1)), int(m.group(2)), int(m.group(3))))
        except ValueError:
            continue
    for m in _DATE_CN.finditer(text):
        try:
            found.add(date(today.year, int(m.group(1)), int(m.group(2))))
        except ValueError:
            continue

    rel = {
        "今天": 0, "今日": 0, "昨天": -1, "昨日": -1, "明天": 1, "明日": 1,
        "前天": -2, "后天": 2,
    }
    for word, delta in rel.items():
        if word in text:
            found.add(today + timedelta(days=delta))

    if not found:
        return None, False  # 无日期词 → 调用方默认今天
    if len(found) == 1:
        return found.pop(), False
    return None, True  # 多个不同日期 → 歧义澄清


# ---------------- 方向启发（建议，非权威） ----------------

_INCOME_HINT = ("收到", "收款", "工资", "奖金", "报销到账", "退款到账", "红包到账", "转入到账")


def detect_direction(text: str) -> str:
    """方向启发：命中明确收入语义词 → income，否则 expense（默认，可在确认卡修改）。"""
    norm = normalize(text)
    return "income" if any(k in norm for k in _INCOME_HINT) else "expense"


# ---------------- LLM 调用（标准库直调，零新依赖） ----------------

_SYSTEM_TEMPLATE = (
    "你是本地记账助手。给定用户的一句记账口语，输出 JSON（不要输出任何其他内容），格式："
    '{"direction":"expense|income|unknown","merchant":"商户或收款方","scene":"一句话场景",'
    '"suggestions":["一级·二级",...]}。'
    "约束：suggestions 至多 3 个；严禁输出金额、日期、账单号等字段；不确定时 suggestions 给空数组。"
)
# vocabulary 对齐（最小修复，2026-09）：给出清单时，suggestions 必须只从中选择、名称一字不差。
_SCOPE_HINT = (
    "\n可选类目清单（若给出，suggestions 必须只从该清单中选择，格式与名称一字不差，形如“一级·二级”；"
    "清单内无合适项时 suggestions 给空数组）：\n{scope}"
)


def _category_scope(session, kind: str) -> str:
    """当前冻结类目树中某 kind（expense/income）的全部叶子路径清单（不扩树，仅读取）。

    供默认真实 LLM 调用注入，用于对齐模型输出 vocabulary 与本树叶子命名。
    """
    parts: List[str] = []
    tops = (
        session.query(Category)
        .filter(Category.parent_id.is_(None), Category.kind == kind)
        .order_by(Category.sort_order)
        .all()
    )
    for top in tops:
        leaves = (
            session.query(Category)
            .filter(Category.parent_id == top.id)
            .order_by(Category.sort_order)
            .all()
        )
        for leaf in leaves:
            parts.append(f"{top.name}·{leaf.name}")
    return "、".join(parts)


def _build_system_prompt(scope: str) -> str:
    if not scope:
        return _SYSTEM_TEMPLATE
    return _SYSTEM_TEMPLATE + _SCOPE_HINT.format(scope=scope)


def _chat_json(settings: Dict[str, str], user_text: str, scope: str = "") -> dict:
    """调用 DeepSeek /chat/completions（OpenAI 兼容）并返回解析后的 JSON dict。

    scope：本树叶子清单（可选）；非空时要求 suggestions 只从清单中选择（vocabulary 对齐）。
    失败按 LLMError(code) 抛出（unconfigured/unavailable/timeout/bad_response）。
    实现：委托通用底层 _chat_completions（记账候选专用 system 模板），签名与行为保持兼容。
    """
    return _chat_completions(settings, _build_system_prompt(scope), user_text)


def _chat_completions(settings: Dict[str, str], system_content: str, user_text: str) -> dict:
    """DeepSeek JSON 对话通用底层：自定义 system、temperature=0、强制 JSON 对象输出。

    失败按 LLMError(code) 抛出（unconfigured/unavailable/timeout/bad_response）。
    Stage 3 记账候选（_chat_json）与 Stage 4.3 查询意图（chat_for_ask_intent）共用本底层；
    key 仅来自 settings（.env），绝不写入代码/日志。
    """
    key = settings["DEEPSEEK_API_KEY"]
    if not key:
        raise LLMError("unconfigured", "未配置 DEEPSEEK_API_KEY")
    body = {
        "model": settings["DEEPSEEK_MODEL"],
        "messages": [
            {"role": "system", "content": system_content},
            {"role": "user", "content": user_text},
        ],
        "temperature": 0,
        "response_format": {"type": "json_object"},
    }
    req = urllib.request.Request(
        settings["DEEPSEEK_BASE_URL"].rstrip("/") + "/chat/completions",
        data=json.dumps(body).encode("utf-8"),
        headers={"Content-Type": "application/json", "Authorization": f"Bearer {key}"},
        method="POST",
    )
    try:
        with urllib.request.urlopen(req, timeout=int(settings["AI_REQUEST_TIMEOUT_SEC"])) as resp:
            payload = json.loads(resp.read().decode("utf-8"))
    except urllib.error.HTTPError as exc:
        raise LLMError("unavailable", f"DeepSeek HTTP {exc.code}") from exc
    except urllib.error.URLError as exc:
        raise LLMError("unavailable", f"网络错误: {exc.reason}") from exc
    except TimeoutError as exc:
        raise LLMError("timeout", "请求超时") from exc
    try:
        content = payload["choices"][0]["message"]["content"]
        data = json.loads(content)
    except (KeyError, IndexError, json.JSONDecodeError) as exc:
        raise LLMError("bad_response", "模型返回无法解析") from exc
    return data


def chat_for_suggestions(user_text: str, scope: str = "") -> dict:
    """为给定文本请求方向/商户/场景与类目建议（真实调用；scope=本树清单，可选）。

    测试打桩替换本函数（单参文本即可，scope 缺省为空保持兼容）。
    """
    return _chat_json(load_settings(), user_text, scope=scope)


# ---------------- Stage 4.3 · 查询意图识别（仅意图枚举，不见账务数字） ----------------

_ASK_INTENT_TEMPLATE = (
    "你是本地记账助手的查询意图识别器。给定用户一句中文查账问句，输出 JSON（只输出 JSON，无其他内容），"
    '格式：{"intent": "...", "time_type": "..."}。'
    "intent 取值与含义：expense_total=问支出合计；income_total=问收入合计；balance=问结余（收入-支出）；"
    "count=问交易笔数；unsupported=预算/预测/建议/比较他人等本系统不支持的问题。"
    "time_type 取值与含义：this_month=本月；last_month=上月；today=今天；recent_days=近 N 天；"
    "month=指定某月（某年某月）；range=起止日期范围；unsupported=配合 intent=unsupported。"
    "约束：严禁输出任何数字、金额、日期；N、具体年月日、类目等一律不识别，由系统自行从原句解析；"
    "不确定时 intent 用 unsupported。"
    '示例：问“这个月花了多少”→ {"intent":"expense_total","time_type":"this_month"}；'
    '问“我预算还剩多少”→ {"intent":"unsupported","time_type":"unsupported"}。'
)


def chat_for_ask_intent(user_text: str) -> dict:
    """Stage 4.3 真实调用：识别查账问句的 {intent, time_type}（输出仅意图枚举，不含账务数字）。

    测试打桩替换本函数（单参文本）。
    """
    return _chat_completions(load_settings(), _ASK_INTENT_TEMPLATE, user_text)


# ---------------- Stage 5.4 · 预算调整建议（只生成文本，不改任何账务事实） ----------------

_BUDGET_ADVICE_TEMPLATE = (
    "你是本地记账助手的预算建议助手。用户会给你一段**当月预算摘要**（由系统计算，只含聚合数字，"
    "不含交易明细/备注/商户）。请基于该摘要给出简短、具体、可执行的中文调整建议，最多 5 条，每条一句话。"
    "硬性约束：① 只能使用摘要中已给出的数字，严禁编造摘要中不存在的数字或事实；"
    "② 不得声称已修改预算/账务，也不得要求系统自动修改；调整须由用户自行在预算页操作；"
    "③ 不输出表格、代码或任何非建议内容；只输出 JSON：{\"advice\": \"建议文本\"}。"
)


def chat_for_budget_advice(summary_text: str) -> dict:
    """Stage 5.4 真实调用：由聚合摘要生成预算调整建议（返回 JSON 中的 advice 文本）。

    测试打桩替换本函数（单参文本）；返回值仅用于展示，服务端不解析其中数字。
    """
    return _chat_completions(load_settings(), _BUDGET_ADVICE_TEMPLATE, summary_text)


def _drop_forbidden_fields(llm_data: dict) -> dict:
    """防御（STAGE3 v2.0）：丢弃 LLM 响应中任何金额/日期字段（LLM 不得生成/修改/覆盖）。"""
    allowed = {"direction", "merchant", "scene", "suggestions"}
    return {k: v for k, v in llm_data.items() if k in allowed}


# ---------------- 候选校验 ----------------

def resolve_leaf(session, category_path: str, kind: str) -> Optional[Category]:
    """按 "一级·二级" 路径解析叶子；类目不存在/非叶子/kind 不符 → None（非法丢弃）。"""
    if not category_path:
        return None
    parts = category_path.strip().replace("／", "·").replace("/", "·").split("·")
    if len(parts) != 2:
        return None
    top_name, leaf_name = parts
    top = session.query(Category).filter(
        Category.name == top_name, Category.parent_id.is_(None), Category.kind == kind
    ).first()
    if top is None:
        return None
    leaf = session.query(Category).filter(
        Category.name == leaf_name, Category.parent_id == top.id
    ).first()
    return leaf if leaf is not None else None


def fallback_leaf(session, kind: str) -> Category:
    """兜底叶子：expense → 其他·其他；income → 其他收入·其他（收入默认归"收入·其他"）。"""
    top_name = "其他" if kind == "expense" else "其他收入"
    top = session.query(Category).filter(
        Category.name == top_name, Category.parent_id.is_(None), Category.kind == kind
    ).first()
    leaf = session.query(Category).filter(
        Category.name == "其他", Category.parent_id == top.id
    ).first()
    if leaf is None:
        raise ValueError(f"缺少 {kind} 兜底类目")
    return leaf


def _suggestion_reason(session, raw: str, kind: str) -> Optional[str]:
    """判定一条 LLM 原始建议被丢弃的原因（仅观测/诊断用，与 resolve_leaf 同一判定路径）。

    返回 None=可通过；否则原因 ∈ {format_invalid, not_in_tree, kind_mismatch}。
    """
    text = (raw or "").strip()
    if not text:
        return "format_invalid"
    parts = [p.strip() for p in re.split(r"[·/／]", text)]
    if len(parts) != 2 or not all(parts):
        return "format_invalid"
    top = session.query(Category).filter(
        Category.name == parts[0], Category.parent_id.is_(None)
    ).first()
    if top is None:
        return "not_in_tree"
    if top.kind != kind:
        return "kind_mismatch"
    leaf = session.query(Category).filter(
        Category.name == parts[1], Category.parent_id == top.id
    ).first()
    if leaf is None:
        return "not_in_tree"
    return None


# ---------------- 三态主流程 ----------------

def parse_natural_language(
    session,
    text: str,
    today: Optional[date] = None,
    llm_call=None,
    trace_llm: bool = False,
) -> dict:
    """解析一句记账口语 → 三态结构（success / confirm / error）。本函数**不写库**。

    参数：llm_call 可注入（默认 chat_for_suggestions；测试打桩不联网）；
        trace_llm=True 时在返回 dict 附 "_trace"（仅 LLM 候选可观测性诊断用：原始建议/标准化/丢弃原因/最终，
        不含请求正文与 key），默认关闭，不影响既有接口与行为。
    返回：{"status", "need", "tx_type", "amount_cents", "tx_date", "date_note",
           "remark", "candidates", "error_code", "error"}
    """
    text = (text or "").strip()
    if not text:
        return _error("empty_text", "文本为空")

    today = today or date.today()
    # 注意：llm_call 为 None 时不在此处替换为默认——LLM 段会按 tx_type 构造"带冻结树 scope"的默认真实调用；
    # 外部注入（测试 stub / 显式调用）保持其原语义。

    # 1) 金额（权威）：不能唯一确定 → confirm 澄清
    amount_cents = parse_amount_from_text(text)
    if amount_cents is None:
        return _confirm("amount", "未能唯一确定金额，请补充金额（如“30.5 元”）", text)

    # 2) 方向（本地启发，先于日期：澄清返回须携带已确定的金额与类型）
    tx_type = detect_direction(text)

    # 3) 日期（权威）：歧义（周几/多日期）→ confirm 澄清，但保留已确定的金额与类型
    tx_date, date_ambiguous = parse_date_from_text(text, today)
    if date_ambiguous:
        return _confirm("date", "日期无法唯一确定，请明确日期（如 9 月 8 日 / 2026-09-08）",
                        text, tx_type=tx_type, amount_cents=amount_cents)
    date_note = None
    if tx_date is None:
        tx_date = today
        date_note = "默认今天（可修改）"

    # 4) 规则优先：expense 命中规则 → success（不调 LLM）
    if tx_type == "expense":
        rule_result = _classify(session, text, amount_cents, "expense")
        if rule_result.get("category_id") and rule_result.get("is_unclassified") is False:
            leaf = session.get(Category, rule_result["category_id"])
            candidates = [{
                "category_id": leaf.id,
                "category_path": _leaf_path(session, leaf),
                "source": rule_result["source"],
                "default": True,
            }]
            return _success(text, tx_type, amount_cents, tx_date, date_note, candidates)

    # 5) 未命中（expense）或 income → LLM 建议 ≤3 叶子 + 显式未分类候选
    #    候选 source 一律为"可直接提交 confirm 的入库语义"（builtin_rule/user_rule/manual/unclassified）：
    #    收入默认候选与 LLM 建议经用户确认 → 记 manual（用户决定）；规则命中走 success（见步骤 4）。
    candidates: List[dict] = []
    if tx_type == "income":
        # income 默认候选 = 收入·其他（任务书默认，不依赖 LLM 也可用；确认后语义 manual）
        fb = fallback_leaf(session, "income")
        candidates.append({
            "category_id": fb.id, "category_path": _leaf_path(session, fb),
            "source": "manual", "default": True,
        })
    # vocabulary 对齐（最小修复）：默认真实调用注入当前 kind 的冻结树叶子清单；
    # 若外部注入 llm_call（测试 stub / 旧调用），保持其单参语义不加清单。
    if llm_call is None:
        _scope = _category_scope(session, tx_type)
        llm_call = lambda _t, __scope=_scope: _chat_json(load_settings(), _t, scope=__scope)  # noqa: E731

    # LLM 增强：支出未命中必须依赖 LLM（失败 → error）；income 失败降级为仅默认候选的 confirm
    try:
        llm_data = _drop_forbidden_fields(llm_call(text))
    except LLMError as exc:
        if tx_type == "income":
            return _confirm("category", "请选择类目（默认 收入·其他）", text,
                            tx_type=tx_type, amount_cents=amount_cents, tx_date=tx_date,
                            date_note=date_note, candidates=candidates)
        return _error(exc.code, str(exc), text, tx_type=tx_type,
                      amount_cents=amount_cents, tx_date=tx_date, date_note=date_note)

    direction = llm_data.get("direction", "unknown")
    if direction == "income" and tx_type == "expense":
        tx_type = "income"  # LLM 明确收入语义 → 以 income 建议候选（仍须确认）
        fb = fallback_leaf(session, "income")
        candidates.append({
            "category_id": fb.id, "category_path": _leaf_path(session, fb),
            "source": "manual", "default": True,
        })

    trace = None
    if trace_llm:
        trace = {"raw": list(llm_data.get("suggestions") or []),
                 "standardized": [], "dropped": [], "final": []}

    for sug in (llm_data.get("suggestions") or [])[:3]:
        raw_sug = str(sug)
        reason = _suggestion_reason(session, raw_sug, tx_type) if trace is not None else None
        leaf = None if reason is not None else resolve_leaf(session, raw_sug, tx_type)
        if leaf is None:
            if trace is not None:
                trace["dropped"].append({"suggestion": raw_sug,
                                         "reason": reason if reason is not None else "service_reject"})
            continue
        candidates.append({
            "category_id": leaf.id, "category_path": _leaf_path(session, leaf),
            "source": "manual",  # LLM 建议经用户确认 → manual（用户决定）
            "default": False,
        })
        if trace is not None:
            trace["standardized"].append({"suggestion": raw_sug, "category_path": _leaf_path(session, leaf)})
            trace["final"].append(_leaf_path(session, leaf))

    result = _confirm("category", "请选择类目（可直接选“未分类”）", text,
                      tx_type=tx_type, amount_cents=amount_cents, tx_date=tx_date,
                      date_note=date_note, candidates=candidates)
    if trace is not None:
        result["_trace"] = trace
    return result


def _leaf_path(session, leaf: Category) -> str:
    top = session.get(Category, leaf.parent_id)
    return f"{top.name}·{leaf.name}" if top else leaf.name


def _success(text, tx_type, amount_cents, tx_date, date_note, candidates):
    return {"status": "success", "need": None, "tx_type": tx_type,
            "amount_cents": amount_cents, "tx_date": tx_date.isoformat(),
            "date_note": date_note, "remark": text, "candidates": candidates,
            "error_code": None, "error": None}


def _confirm(need, message, text, tx_type="expense", amount_cents=None,
             tx_date=None, date_note=None, candidates=None):
    return {"status": "confirm", "need": need, "tx_type": tx_type,
            "amount_cents": amount_cents,
            "tx_date": tx_date.isoformat() if tx_date else None,
            "date_note": date_note, "remark": text, "candidates": candidates or [],
            "error_code": None, "error": message}


def _error(code, message, text="", tx_type="expense", amount_cents=None,
           tx_date=None, date_note=None):
    return {"status": "error", "need": None, "tx_type": tx_type,
            "amount_cents": amount_cents,
            "tx_date": tx_date.isoformat() if tx_date else None,
            "date_note": date_note, "remark": text, "candidates": [],
            "error_code": code, "error": message}


# ---------------- 限流（单机全局固定窗口） ----------------

class FixedWindowRateLimiter:
    """固定窗口限流：每个分钟窗口最多 max_per_min 次命中；可配置、单机全局、测试不豁免。"""

    def __init__(self, max_per_min: int):
        self.max_per_min = max(1, int(max_per_min))
        self._lock = threading.Lock()
        self._window = 0
        self._count = 0

    def allow(self) -> bool:
        now = int(__import__("time").time()) // 60
        with self._lock:
            if now != self._window:
                self._window = now
                self._count = 0
            if self._count >= self.max_per_min:
                return False
            self._count += 1
            return True

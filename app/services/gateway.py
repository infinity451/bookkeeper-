"""Stage 6.2 · AI Gateway（服务器侧）：App → 本服务 → DeepSeek。

职责：只接收用户当前输入文本（+ 方向 hint），校验固定 Gateway Token，按 kind 注入
冻结类目树清单后调用 LLM，返回"理解结果"（direction / merchant / scene / suggestions）。

边界（D5 / Q1 裁决）：
- 服务器仅作 AI Gateway：**不接收、不返回、不存储任何账本数据**，不做账号/同步/云账本；
- DeepSeek API Key 只在服务器（`llm.load_settings` 读取 .env），不下发设备；
- 金额/日期由 App 本地确定性解析，本接口**不解析、不返回、不透传**金额/日期字段（服务端二次过滤）；
- 未知/非法建议由 App 侧按本地冻结树校验后丢弃（本接口只做基础清洗）。
"""

import os
from typing import Callable, Dict, List, Optional

from app.services import llm as llm_svc
from app.services.category import SEED_CATEGORIES

# 请求/响应限制（防滥用；不改变任何账务口径）
MAX_TEXT_LENGTH = 200
MAX_SUGGESTIONS = 3
MAX_ADVICE_TEXT_LENGTH = 2000
ALLOWED_KEYS = ("direction", "merchant", "scene", "suggestions")

# Stage 6.6 查账意图：**只允许这两个枚举字段**通过（模型输出里的任何数字/日期一律丢弃）。
ASK_INTENT_KEYS = ("intent", "time_type")
ASK_INTENTS = {"expense_total", "income_total", "balance", "count", "unsupported"}
ASK_TIME_TYPES = {"this_month", "last_month", "today", "recent_days", "month", "range",
                  "unsupported"}

# 错误码 → HTTP 状态（路由层使用）
_ERROR_STATUS = {
    "bad_request": 400,
    "empty_text": 400,
    "unauthorized": 401,
    "rate_limited": 429,
    "gateway_unconfigured": 503,
    "llm_unconfigured": 503,
    "llm_unavailable": 503,
    "timeout": 504,
    "bad_response": 502,
}

_LLM_ERROR_CODE = {
    "unconfigured": "llm_unconfigured",
    "unavailable": "llm_unavailable",
    "timeout": "timeout",
    "bad_response": "bad_response",
}


def status_for(error_code: Optional[str]) -> int:
    """错误码 → HTTP 状态码（未知错误按 502 处理）。"""
    return _ERROR_STATUS.get(error_code or "", 502)


def configured_gateway_token(settings: Optional[Dict[str, str]] = None) -> str:
    """读取服务器侧固定 Gateway Token（.env 或环境变量）；空 = 未配置。"""
    values = settings if settings is not None else llm_svc.load_settings()
    return str(values.get("GATEWAY_TOKEN") or os.environ.get("GATEWAY_TOKEN") or "").strip()


def build_category_scope(kind: str) -> str:
    """按 kind 从**冻结预置树**生成叶子清单（与 Stage 3 `_category_scope` 同格式）。

    不读数据库、不含用户账本数据；Web 与 App 使用同一冻结 seed，词汇一致。
    """
    parts: List[str] = []
    for top_name, top_kind, _is_system, leaves in SEED_CATEGORIES:
        if top_kind != kind:
            continue
        for leaf_name in leaves:
            parts.append(f"{top_name}·{leaf_name}")
    return "、".join(parts)


def _error(code: str, message: str) -> Dict:
    return {"ok": False, "error_code": code, "error": message}


def gateway_suggest(
    text: Optional[str],
    kind: str = "expense",
    token: str = "",
    llm_call: Optional[Callable[..., Dict]] = None,
    settings: Optional[Dict[str, str]] = None,
) -> Dict:
    """校验 Token → 调 LLM → 返回仅含理解结果的响应（不落库、不含金额/日期）。

    参数：text 用户当前输入；kind 'expense'|'income'；token App 携带的固定 Token；
        llm_call 可注入（测试打桩；签名 `(text, scope)`，默认 `llm.chat_for_suggestions`）；
        settings 可注入（测试用）。
    返回：成功 {"ok": True, "direction", "merchant", "scene", "suggestions"}；
        失败 {"ok": False, "error_code", "error"}（状态码由 `status_for` 映射）。
    """
    if kind not in ("expense", "income"):
        return _error("bad_request", "kind 必须为 expense 或 income")
    if not isinstance(text, str) or not text.strip():
        return _error("empty_text", "text 不能为空")
    text = text.strip()
    if len(text) > MAX_TEXT_LENGTH:
        return _error("bad_request", f"text 过长（上限 {MAX_TEXT_LENGTH} 字）")

    expected_token = configured_gateway_token(settings)
    if not expected_token:
        return _error("gateway_unconfigured", "服务器未配置 GATEWAY_TOKEN")
    if not token or token != expected_token:
        return _error("unauthorized", "Gateway Token 无效")

    scope = build_category_scope(kind)
    call = llm_call or llm_svc.chat_for_suggestions
    try:
        data = call(text, scope)
    except llm_svc.LLMError as exc:
        code = _LLM_ERROR_CODE.get(getattr(exc, "code", ""), "llm_unavailable")
        return _error(code, str(exc))
    if not isinstance(data, dict):
        return _error("bad_response", "模型返回无法解析")

    # 仅透传允许字段（金额/日期等一律丢弃；服务端二次过滤，LLM 不得生成账务数字）。
    filtered = {key: data.get(key) for key in ALLOWED_KEYS}
    suggestions = filtered.get("suggestions")
    if not isinstance(suggestions, list):
        suggestions = []
    suggestions = [item for item in suggestions if isinstance(item, str)][:MAX_SUGGESTIONS]
    direction = filtered.get("direction")
    if direction not in ("expense", "income", "unknown"):
        direction = "unknown"
    return {
        "ok": True,
        "direction": direction,
        "merchant": filtered.get("merchant") if isinstance(filtered.get("merchant"), str) else None,
        "scene": filtered.get("scene") if isinstance(filtered.get("scene"), str) else None,
        "suggestions": suggestions,
    }


def gateway_budget_advice(
    summary_text: Optional[str],
    token: str = "",
    llm_call: Optional[Callable[..., Dict]] = None,
    settings: Optional[Dict[str, str]] = None,
) -> Dict:
    """预算调整建议代理（Stage 6.5）：只接收**聚合摘要文本**，返回建议文本；不落库、不接收账本明细。

    参数：summary_text 服务端构造的聚合摘要（App 侧生成，仅含预算/已支出/使用率等聚合数字）；
        token App 携带的固定 Gateway Token；llm_call 可注入（测试打桩，签名 `(summary_text)`）。
    返回：成功 {"ok": True, "advice": "..."}；失败 {"ok": False, "error_code", "error"}。
    """
    if not isinstance(summary_text, str) or not summary_text.strip():
        return _error("empty_text", "summary_text 不能为空")
    text = summary_text.strip()
    if len(text) > MAX_ADVICE_TEXT_LENGTH:
        return _error("bad_request", f"summary_text 过长（上限 {MAX_ADVICE_TEXT_LENGTH} 字）")

    expected_token = configured_gateway_token(settings)
    if not expected_token:
        return _error("gateway_unconfigured", "服务器未配置 GATEWAY_TOKEN")
    if not token or token != expected_token:
        return _error("unauthorized", "Gateway Token 无效")

    call = llm_call or llm_svc.chat_for_budget_advice
    try:
        data = call(text)
    except llm_svc.LLMError as exc:
        code = _LLM_ERROR_CODE.get(getattr(exc, "code", ""), "llm_unavailable")
        return _error(code, str(exc))
    if not isinstance(data, dict):
        return _error("bad_response", "模型返回无法解析")
    advice = data.get("advice")
    if not isinstance(advice, str) or not advice.strip():
        return _error("bad_response", "模型返回无法解析建议")
    return {"ok": True, "advice": advice.strip()}


def gateway_ask_intent(
    text: Optional[str],
    token: str = "",
    llm_call: Optional[Callable[..., Dict]] = None,
    settings: Optional[Dict[str, str]] = None,
) -> Dict:
    """查账意图识别代理（Stage 6.6）：只接收用户问句，只返回 {intent, time_type} 两个枚举。

    硬边界（STAGE6 6.6 / Stage 4.3 冻结口径）：
    - 服务端**只透传** intent / time_type；模型若输出金额、日期、N、类目等任何字段一律丢弃
      （App 侧还会按本地冻结枚举与类目树二次校验，LLM 不生成任何账务事实）；
    - 枚举值不在冻结集合内 → 归一为 None（App 侧据此澄清，而不是猜）；
    - 不接收、不返回、不存储任何账本数据；不落库；DeepSeek key 只在服务器。
    """
    if not isinstance(text, str) or not text.strip():
        return _error("empty_text", "text 不能为空")
    text = text.strip()
    if len(text) > MAX_TEXT_LENGTH:
        return _error("bad_request", f"text 过长（上限 {MAX_TEXT_LENGTH} 字）")

    expected_token = configured_gateway_token(settings)
    if not expected_token:
        return _error("gateway_unconfigured", "服务器未配置 GATEWAY_TOKEN")
    if not token or token != expected_token:
        return _error("unauthorized", "Gateway Token 无效")

    call = llm_call or llm_svc.chat_for_ask_intent
    try:
        data = call(text)
    except llm_svc.LLMError as exc:
        code = _LLM_ERROR_CODE.get(getattr(exc, "code", ""), "llm_unavailable")
        return _error(code, str(exc))
    if not isinstance(data, dict):
        return _error("bad_response", "模型返回无法解析")

    intent = data.get("intent")
    time_type = data.get("time_type")
    return {
        "ok": True,
        "intent": intent if intent in ASK_INTENTS else None,
        "time_type": time_type if time_type in ASK_TIME_TYPES else None,
    }

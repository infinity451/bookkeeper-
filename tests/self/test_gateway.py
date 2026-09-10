"""Stage 6.2 · AI Gateway 服务器侧自测（不联网、不落库）。

覆盖：Token 校验（缺失/错误/未配置）、kind/文本校验、按 kind 注入冻结类目 scope、
LLM 响应只透传理解字段（金额/日期被丢弃）、建议清洗与上限、LLM 错误码映射、HTTP 状态映射。
"""

import inspect

import pytest

from app.services import gateway as gateway_svc
from app.services import llm as llm_svc


SETTINGS = {"GATEWAY_TOKEN": "test-token-123"}


def _ok_llm(payload):
    return lambda _text, _scope="": payload


def test_gateway_unconfigured_when_server_has_no_token():
    result = gateway_svc.gateway_suggest("午饭 30 元", token="anything", settings={"GATEWAY_TOKEN": ""})
    assert result["ok"] is False
    assert result["error_code"] == "gateway_unconfigured"
    assert gateway_svc.status_for(result["error_code"]) == 503


@pytest.mark.parametrize("token", ["", "wrong-token", "TEST-TOKEN-123"])
def test_gateway_rejects_missing_or_wrong_token(token):
    result = gateway_svc.gateway_suggest("午饭 30 元", token=token, settings=SETTINGS)
    assert result["ok"] is False
    assert result["error_code"] == "unauthorized"
    assert gateway_svc.status_for(result["error_code"]) == 401


def test_gateway_rejects_bad_kind():
    result = gateway_svc.gateway_suggest("午饭 30 元", kind="transfer", token="test-token-123", settings=SETTINGS)
    assert result["error_code"] == "bad_request"
    assert gateway_svc.status_for(result["error_code"]) == 400


@pytest.mark.parametrize(
    "text,expected",
    [("", "empty_text"), ("   ", "empty_text"), ("x" * (gateway_svc.MAX_TEXT_LENGTH + 1), "bad_request"), (None, "empty_text")],
)
def test_gateway_rejects_empty_or_too_long_text(text, expected):
    result = gateway_svc.gateway_suggest(text, token="test-token-123", settings=SETTINGS)
    assert result["error_code"] == expected


def test_gateway_returns_only_allowed_fields_and_drops_amount_date():
    payload = {
        "direction": "expense",
        "merchant": "某便利店",
        "scene": "买日用品",
        "suggestions": ["购物消费·日用品"],
        "amount_cents": 1,
        "tx_date": "2020-01-01",
    }
    result = gateway_svc.gateway_suggest(
        "便利店 12.5 元", token="test-token-123", settings=SETTINGS, llm_call=_ok_llm(payload)
    )
    assert result == {
        "ok": True,
        "direction": "expense",
        "merchant": "某便利店",
        "scene": "买日用品",
        "suggestions": ["购物消费·日用品"],
    }
    assert "amount_cents" not in result and "tx_date" not in result


def test_gateway_caps_and_cleans_suggestions():
    payload = {"direction": "expense", "suggestions": ["a", 123, "b", "c", "d"]}
    result = gateway_svc.gateway_suggest(
        "某笔消费 10 元", token="test-token-123", settings=SETTINGS, llm_call=_ok_llm(payload)
    )
    assert result["suggestions"] == ["a", "b", "c"]


def test_gateway_normalizes_invalid_direction():
    payload = {"direction": "sideways", "suggestions": []}
    result = gateway_svc.gateway_suggest(
        "某笔消费 10 元", token="test-token-123", settings=SETTINGS, llm_call=_ok_llm(payload)
    )
    assert result["direction"] == "unknown"


def test_gateway_scope_matches_kind_and_uses_frozen_seed():
    captured = {}

    def capture(text, scope=""):
        captured["scope"] = scope
        return {"direction": "expense", "suggestions": []}

    gateway_svc.gateway_suggest("午饭 30 元", kind="expense", token="test-token-123",
                                settings=SETTINGS, llm_call=capture)
    assert "餐饮·外卖" in captured["scope"]
    assert "工资薪酬·工资" not in captured["scope"]

    gateway_svc.gateway_suggest("收到工资 10000 元", kind="income", token="test-token-123",
                                settings=SETTINGS, llm_call=capture)
    assert "工资薪酬·工资" in captured["scope"]
    assert "餐饮·外卖" not in captured["scope"]


@pytest.mark.parametrize(
    "llm_code,expected_code,expected_status",
    [
        ("unconfigured", "llm_unconfigured", 503),
        ("unavailable", "llm_unavailable", 503),
        ("timeout", "timeout", 504),
        ("bad_response", "bad_response", 502),
    ],
)
def test_gateway_maps_llm_errors(llm_code, expected_code, expected_status):
    def boom(_text, _scope=""):
        raise llm_svc.LLMError(llm_code, f"打桩错误: {llm_code}")

    result = gateway_svc.gateway_suggest(
        "午饭 30 元", token="test-token-123", settings=SETTINGS, llm_call=boom
    )
    assert result["ok"] is False
    assert result["error_code"] == expected_code
    assert gateway_svc.status_for(expected_code) == expected_status


def test_gateway_handles_non_dict_llm_response():
    result = gateway_svc.gateway_suggest(
        "午饭 30 元", token="test-token-123", settings=SETTINGS,
        llm_call=lambda _t, _s="": ["not-a-dict"],
    )
    assert result["error_code"] == "bad_response"


def test_gateway_has_no_database_session_dependency():
    """网关不接收 session（不读/不写账本）；以签名固化该边界。"""
    assert "session" not in inspect.signature(gateway_svc.gateway_suggest).parameters


def test_status_for_unknown_code_defaults_to_502():
    assert gateway_svc.status_for("something_new") == 502


# ---------------- Stage 6.5 预算建议代理 ----------------

SUMMARY = "【当月预算摘要】2026-09（数据截至 2026-09-05，剩余 25 天）\n总预算：1000.00 元..."


def test_budget_advice_token_and_text_validation():
    assert gateway_svc.gateway_budget_advice(SUMMARY, token="x", settings={"GATEWAY_TOKEN": ""})["error_code"] == "gateway_unconfigured"
    assert gateway_svc.gateway_budget_advice(SUMMARY, token="", settings=SETTINGS)["error_code"] == "unauthorized"
    assert gateway_svc.gateway_budget_advice("", token="test-token-123", settings=SETTINGS)["error_code"] == "empty_text"
    long_text = "x" * (gateway_svc.MAX_ADVICE_TEXT_LENGTH + 1)
    assert gateway_svc.gateway_budget_advice(long_text, token="test-token-123", settings=SETTINGS)["error_code"] == "bad_request"


def test_budget_advice_returns_text_and_passes_only_summary():
    captured = {}

    def stub(text):
        captured["text"] = text
        return {"advice": "建议减少餐饮支出。", "extra": "ignored"}

    result = gateway_svc.gateway_budget_advice(
        SUMMARY, token="test-token-123", settings=SETTINGS, llm_call=stub
    )
    assert result == {"ok": True, "advice": "建议减少餐饮支出。"}
    assert captured["text"] == SUMMARY  # 只转发聚合摘要文本
    assert "amount_cents" not in result and "tx_date" not in result


@pytest.mark.parametrize("bad", [{}, {"advice": ""}, {"advice": "   "}, {"advice": 123}, "not-a-dict", None])
def test_budget_advice_bad_response_shapes(bad):
    result = gateway_svc.gateway_budget_advice(
        SUMMARY, token="test-token-123", settings=SETTINGS, llm_call=lambda _t: bad
    )
    assert result["error_code"] == "bad_response"


@pytest.mark.parametrize(
    "llm_code,expected_code",
    [("unconfigured", "llm_unconfigured"), ("unavailable", "llm_unavailable"),
     ("timeout", "timeout"), ("bad_response", "bad_response")],
)
def test_budget_advice_maps_llm_errors(llm_code, expected_code):
    def boom(_text):
        raise llm_svc.LLMError(llm_code, f"打桩错误: {llm_code}")

    result = gateway_svc.gateway_budget_advice(
        SUMMARY, token="test-token-123", settings=SETTINGS, llm_call=boom
    )
    assert result["error_code"] == expected_code


def test_budget_advice_has_no_database_session_dependency():
    assert "session" not in inspect.signature(gateway_svc.gateway_budget_advice).parameters


# ---------------- Stage 6.6 查账意图代理 ----------------

QUESTION = "这个月餐饮花了多少"


def test_ask_intent_token_and_text_validation():
    assert gateway_svc.gateway_ask_intent(QUESTION, token="x", settings={"GATEWAY_TOKEN": ""})["error_code"] == "gateway_unconfigured"
    assert gateway_svc.gateway_ask_intent(QUESTION, token="", settings=SETTINGS)["error_code"] == "unauthorized"
    assert gateway_svc.gateway_ask_intent("", token="test-token-123", settings=SETTINGS)["error_code"] == "empty_text"
    assert gateway_svc.gateway_ask_intent(None, token="test-token-123", settings=SETTINGS)["error_code"] == "empty_text"
    long_text = "x" * (gateway_svc.MAX_TEXT_LENGTH + 1)
    assert gateway_svc.gateway_ask_intent(long_text, token="test-token-123", settings=SETTINGS)["error_code"] == "bad_request"


def test_ask_intent_returns_only_enums_and_drops_numbers_dates_categories():
    """模型即使编出金额/日期/类目，也只允许 intent/time_type 通过（LLM 不产生账务事实）。"""
    captured = {}

    def stub(text):
        captured["text"] = text
        return {
            "intent": "expense_total",
            "time_type": "this_month",
            "amount_cents": 123456,
            "count": 7,
            "period_from": "2020-01-01",
            "category_name": "餐饮",
            "n": 30,
        }

    result = gateway_svc.gateway_ask_intent(
        QUESTION, token="test-token-123", settings=SETTINGS, llm_call=stub
    )
    assert result == {"ok": True, "intent": "expense_total", "time_type": "this_month"}
    assert captured["text"] == QUESTION  # 只转发用户问句，不发账本内容


@pytest.mark.parametrize(
    "raw,expected",
    [
        ({"intent": "foo", "time_type": "this_month"}, {"intent": None, "time_type": "this_month"}),
        ({"intent": "expense_total", "time_type": "every_month"},
         {"intent": "expense_total", "time_type": None}),
        ({"intent": 123, "time_type": None}, {"intent": None, "time_type": None}),
        ({}, {"intent": None, "time_type": None}),
    ],
)
def test_ask_intent_normalizes_unknown_enums_to_none(raw, expected):
    """枚举越界不猜：归一为 None，由 App 侧澄清。"""
    result = gateway_svc.gateway_ask_intent(
        QUESTION, token="test-token-123", settings=SETTINGS, llm_call=lambda _t: raw
    )
    assert result["ok"] is True
    assert result["intent"] == expected["intent"]
    assert result["time_type"] == expected["time_type"]


@pytest.mark.parametrize("bad", ["not-a-dict", None, 42, []])
def test_ask_intent_bad_response_shapes(bad):
    result = gateway_svc.gateway_ask_intent(
        QUESTION, token="test-token-123", settings=SETTINGS, llm_call=lambda _t: bad
    )
    assert result["error_code"] == "bad_response"
    assert gateway_svc.status_for(result["error_code"]) == 502


@pytest.mark.parametrize(
    "llm_code,expected_code",
    [("unconfigured", "llm_unconfigured"), ("unavailable", "llm_unavailable"),
     ("timeout", "timeout"), ("bad_response", "bad_response")],
)
def test_ask_intent_maps_llm_errors(llm_code, expected_code):
    def boom(_text):
        raise llm_svc.LLMError(llm_code, f"打桩错误: {llm_code}")

    result = gateway_svc.gateway_ask_intent(
        QUESTION, token="test-token-123", settings=SETTINGS, llm_call=boom
    )
    assert result["error_code"] == expected_code


def test_ask_intent_has_no_database_session_dependency():
    assert "session" not in inspect.signature(gateway_svc.gateway_ask_intent).parameters

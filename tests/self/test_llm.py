"""Stage 3 · S3-P0 自测（判卷注入前）：确定性金额/日期解析、三态主流程（LLM 打桩不联网）。

覆盖：金额唯一/歧义/超位拒绝；日期 今天/昨天/显式/周几歧义/多日期歧义/无词默认今天；
方向启发（income）；规则优先命中→success 且不调 LLM；未命中→LLM 建议→confirm（含未分类语义）；
LLM 响应含金额/日期字段被丢弃；非法候选丢弃；LLM 未配置错误；限流窗口。
"""

from datetime import date

import pytest

from app.models import Category
from app.services import llm as llm_svc


# ---------- 金额 ----------

def test_amount_basic():
    assert llm_svc.parse_amount_from_text("美团外卖 30.5元") == 3050
    assert llm_svc.parse_amount_from_text("今天打车 ¥18") == 1800
    assert llm_svc.parse_amount_from_text("买了 200 元的东西") == 20000


def test_amount_absent_or_ambiguous():
    assert llm_svc.parse_amount_from_text("在楼下便利店买了东西") is None
    assert llm_svc.parse_amount_from_text("两笔 30.5元 和 20元") is None  # 多金额歧义


def test_amount_three_decimals_rejected():
    # 超两位小数 / "X块Y"角分口语 → 无法唯一确定 → None（不静默舍入/不猜）
    assert llm_svc.parse_amount_from_text("30.555元") is None
    assert llm_svc.parse_amount_from_text("30块5") is None


def test_amount_unit_then_space_number_not_ambiguous():
    """P1-1 回归：单位后空格分隔的独立数字串（如日期）不构成金额歧义。"""
    assert llm_svc.parse_amount_from_text("星巴克咖啡 35元 2026-09-05") == 3500
    # 真正的角分口语（单位紧邻数字）仍歧义；多金额仍歧义
    assert llm_svc.parse_amount_from_text("30块5") is None
    assert llm_svc.parse_amount_from_text("35元 和 20元") is None


# ---------- 日期 ----------

def test_date_relative_and_explicit():
    today = date(2026, 9, 7)
    assert llm_svc.parse_date_from_text("昨天吃饭", today) == (date(2026, 9, 6), False)
    assert llm_svc.parse_date_from_text("明天坐车", today) == (date(2026, 9, 8), False)
    assert llm_svc.parse_date_from_text("2026-09-01 的订单", today) == (date(2026, 9, 1), False)
    assert llm_svc.parse_date_from_text("9月5日聚餐", today) == (date(2026, 9, 5), False)


def test_date_ambiguous_or_absent():
    today = date(2026, 9, 7)
    assert llm_svc.parse_date_from_text("周五和朋友吃饭", today) == (None, True)  # 周几无上下文 → 澄清
    assert llm_svc.parse_date_from_text("今天和明天各一笔", today) == (None, True)  # 多日期
    assert llm_svc.parse_date_from_text("中午吃饭", today) == (None, False)  # 无日期词 → 默认今天


# ---------- 三态主流程（LLM 打桩） ----------

def _llm_stub(data):
    return lambda text: data


def test_date_confirm_keeps_determined_amount(session):
    """P1-2 回归：金额已唯一确定但日期需澄清时，confirm 保留 amount_cents 与 tx_type。"""
    def boom(_text):  # 日期澄清应在 LLM 之前返回，此 stub 不应被调用
        raise AssertionError("日期澄清不应触发 LLM")

    result = llm_svc.parse_natural_language(
        session, "周五和朋友吃饭 100元", today=date(2026, 9, 7), llm_call=boom,
    )
    assert result["status"] == "confirm"
    assert result["need"] == "date"
    assert result["amount_cents"] == 10000  # 保留已确定金额
    assert result["tx_type"] == "expense"
    assert result["tx_date"] is None


def test_rule_hit_success_no_llm(session):
    """规则命中 → success（候选=规则结果），不调用 LLM。"""
    called = {"n": 0}

    def stub(_text):
        called["n"] += 1
        return {"direction": "expense", "suggestions": ["餐饮·咖啡奶茶"]}

    result = llm_svc.parse_natural_language(
        session, "美团外卖 30.5元 明天", today=date(2026, 9, 7), llm_call=stub,
    )
    assert result["status"] == "success"
    assert result["amount_cents"] == 3050
    assert result["tx_date"] == "2026-09-08"
    assert result["candidates"][0]["category_path"] == "餐饮·外卖"
    assert result["candidates"][0]["source"] == "builtin_rule"
    assert called["n"] == 0  # 规则命中不调 LLM


def test_rule_miss_llm_suggest_confirm(session):
    """规则未命中 → LLM 建议 → confirm choose_category（候选 ≤3 + 显式未分类语义）。"""
    result = llm_svc.parse_natural_language(
        session, "同事还我吃饭钱 200元 昨天",
        llm_call=_llm_stub({"direction": "expense", "suggestions": ["人情往来·红包礼金"]}),
    )
    assert result["status"] == "confirm"
    assert result["need"] == "category"
    paths = [c["category_path"] for c in result["candidates"]]
    assert paths == ["人情往来·红包礼金"]


def test_income_direction_default_and_llm(session):
    """收入方向：候选默认 收入·其他 + LLM 收入叶子建议（规则不参与收入）。"""
    result = llm_svc.parse_natural_language(
        session, "收到工资 10000元",
        llm_call=_llm_stub({"direction": "income", "suggestions": ["工资薪酬·工资"]}),
    )
    assert result["status"] == "confirm"
    assert result["tx_type"] == "income"
    paths = [c["category_path"] for c in result["candidates"]]
    assert "其他收入·其他" in paths and "工资薪酬·工资" in paths


def test_missing_amount_confirm(session):
    result = llm_svc.parse_natural_language(session, "在楼下便利店买了点东西", llm_call=_llm_stub({}))
    assert result["status"] == "confirm"
    assert result["need"] == "amount"


def test_ambiguous_date_confirm(session):
    result = llm_svc.parse_natural_language(session, "周五买咖啡 20元", llm_call=_llm_stub({}))
    assert result["status"] == "confirm"
    assert result["need"] == "date"


def test_llm_forbidden_fields_dropped(session):
    """LLM 响应含金额/日期字段 → 服务端丢弃（不生成/修改/覆盖）。"""
    result = llm_svc.parse_natural_language(
        session, "打车去机场 60元",
        llm_call=_llm_stub({"direction": "expense", "suggestions": ["交通出行·打车"],
                            "amount_cents": 1, "tx_date": "2020-01-01"}),
    )
    assert result["amount_cents"] == 6000  # 仍来自本地解析，不被 LLM 覆盖
    assert result["candidates"][0]["category_path"] == "交通出行·打车"


def test_invalid_suggestion_dropped(session):
    """LLM 建议非法/不存在类目 → 丢弃；仅保留合法候选与澄清。"""
    result = llm_svc.parse_natural_language(
        session, "超市买东西 45元",
        llm_call=_llm_stub({"direction": "expense", "suggestions": ["不存在·叶子", "购物消费·日用品"]}),
    )
    paths = [c["category_path"] for c in result["candidates"]]
    assert paths == ["购物消费·日用品"]


def test_llm_unconfigured_error(session):
    """规则未命中且 LLM 不可用 → error llm_unconfigured（可读，不落库）。"""
    from app.services.llm import LLMError

    def raise_unconf(_text):
        raise LLMError("unconfigured", "未配置 DEEPSEEK_API_KEY")

    result = llm_svc.parse_natural_language(session, "陌生小摊买了点吃的 15元", llm_call=raise_unconf)
    assert result["status"] == "error"
    assert result["error_code"] == "unconfigured"


def test_empty_text_error(session):
    result = llm_svc.parse_natural_language(session, "   ", llm_call=_llm_stub({}))
    assert result["status"] == "error"
    assert result["error_code"] == "empty_text"


def test_candidate_sources_are_confirm_semantics(session):
    """候选 source 契约：income 默认与 LLM 建议均归 manual；候选 source 均可提交 confirm。"""
    confirmable = {"builtin_rule", "user_rule", "manual", "unclassified"}
    from app.services.llm import LLMError

    def unconf(_text):
        raise LLMError("unconfigured", "no key")

    # income 无 LLM（降级）：默认候选 其他收入·其他 → source=manual
    r = llm_svc.parse_natural_language(session, "收到工资 10000元", llm_call=unconf)
    assert r["status"] == "confirm" and r["tx_type"] == "income"
    assert r["candidates"][0]["source"] == "manual"
    assert r["candidates"][0]["category_path"] == "其他收入·其他"

    # LLM 建议（expense）→ source=manual
    r2 = llm_svc.parse_natural_language(
        session, "同事还我吃饭钱 200元 昨天",
        llm_call=_llm_stub({"direction": "expense", "suggestions": ["人情往来·红包礼金"]}),
    )
    assert r2["candidates"][0]["source"] == "manual"

    for r3 in (r, r2):
        for c in r3["candidates"]:
            assert c["source"] in confirmable, c["source"]


def test_trace_llm_records_drops_and_final(session):
    """trace_llm=True（默认关闭）：记录原始建议、丢弃原因（不含请求正文/key）、最终候选；不影响业务行为。"""
    r = llm_svc.parse_natural_language(
        session, "小卖部买了点零食 12元",
        llm_call=_llm_stub({"direction": "expense",
                            "suggestions": ["不存在·叶子", "餐饮·快餐简餐", "购物消费·日用品"]}),
        trace_llm=True,
    )
    assert "_trace" in r
    tr = r["_trace"]
    assert tr["raw"] == ["不存在·叶子", "餐饮·快餐简餐", "购物消费·日用品"]
    reasons = {d["suggestion"]: d["reason"] for d in tr["dropped"]}
    assert reasons.get("不存在·叶子") == "not_in_tree"      # 一级不存在
    assert reasons.get("餐饮·快餐简餐") == "not_in_tree"     # 一级存在但该叶子不存在
    assert tr["standardized"] == [{"suggestion": "购物消费·日用品", "category_path": "购物消费·日用品"}]
    assert tr["final"] == ["购物消费·日用品"]
    assert [c["category_path"] for c in r["candidates"]] == ["购物消费·日用品"]

    # 默认关闭时无 _trace
    r2 = llm_svc.parse_natural_language(
        session, "小卖部买了点零食 12元",
        llm_call=_llm_stub({"direction": "expense", "suggestions": ["购物消费·日用品"]}),
    )
    assert "_trace" not in r2
def test_category_scope_lists_tree_leaves(session):
    """vocabulary 对齐：scope 列出对应 kind 的叶子（不扩树）；expense 不含收入叶、income 反之。"""
    escope = llm_svc._category_scope(session, "expense")
    iscope = llm_svc._category_scope(session, "income")
    assert "餐饮·外卖" in escope and "其他收入·其他" not in escope
    assert "工资薪酬·工资" in iscope and "其他收入·其他" in iscope
    assert "餐饮·外卖" not in iscope


def test_build_system_prompt_scope():
    """有 scope 时提示词要求从清单选择；无 scope 走原模板。"""
    p1 = llm_svc._build_system_prompt("餐饮·外卖、餐饮·三餐")
    assert "餐饮·外卖、餐饮·三餐" in p1 and "只从该清单中选择" in p1
    p0 = llm_svc._build_system_prompt("")
    assert p0 == llm_svc._SYSTEM_TEMPLATE


def test_default_call_injects_scope(monkeypatch, session):
    """默认真实调用（llm_call=None）必须注入冻结树 scope；注入 stub 则不加。"""
    seen = {}

    def fake_chat(_settings, text, scope=""):
        seen["scope"] = scope
        return {"direction": "expense", "suggestions": []}

    monkeypatch.setattr(llm_svc, "_chat_json", fake_chat)
    llm_svc.parse_natural_language(session, "小卖部买了点零食 12元")  # llm_call=None → 默认带 scope
    assert seen.get("scope") and "购物消费·日用品" in seen["scope"]

    seen2 = {}
    monkeypatch.setattr(llm_svc, "_chat_json", lambda _s, t, scope="": seen2.setdefault("scope", scope) or {})
    llm_svc.parse_natural_language(session, "小卖部买了点零食 12元", llm_call=_llm_stub({"suggestions": []}))
    assert not seen2  # 外部注入的 llm_call 不会触达 _chat_json（保持其单参语义，不注入 scope）


# ---------- 限流 ----------

def test_rate_limiter_window():
    lim = llm_svc.FixedWindowRateLimiter(max_per_min=2)
    assert lim.allow() and lim.allow()
    assert not lim.allow()
    # 模拟下一分钟窗口 → 恢复
    import time as _t
    lim._window = int(_t.time()) // 60 - 1
    lim._count = lim.max_per_min
    assert lim.allow()

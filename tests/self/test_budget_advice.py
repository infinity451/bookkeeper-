"""Stage 5.4 预算调整建议服务自测（判卷注入前，STAGE5-PLAN v0.3 §三）。

覆盖：显式调用才触发；服务端构造聚合摘要（含总预算与 Top 5 分类，超支优先）；摘要**不含**
备注/商户/单笔明细/支付方式/原始账单；LLM 只出文本且服务端不解析其中数字；无写库副作用；
无预算时不调用 LLM（empty）；LLM 错误/异常返回 → error + error_code（不降级编建议）；
限流语义复用 Stage 3 限流器（路由层接入）；days_left 口径。
测试确定性：固定 today=2026-09-05；LLM 一律打桩（不联网）；金额整数分。
"""

from datetime import date

import pytest

from app.models import Budget, Category, Transaction
from app.services import llm as llm_svc
from app.services.budget import budget_advice, set_budget
from app.services.transaction import create_transaction

TODAY = date(2026, 9, 5)


def _top(session, name, kind="expense"):
    top = session.query(Category).filter(
        Category.name == name, Category.parent_id.is_(None), Category.kind == kind
    ).first()
    assert top is not None, f"一级类目缺失: {name}"
    return top


def _leaf(session, leaf_name, top_name, kind="expense"):
    top = _top(session, top_name, kind=kind)
    leaf = session.query(Category).filter(
        Category.name == leaf_name, Category.parent_id == top.id
    ).first()
    assert leaf is not None, f"叶子类目缺失: {top_name}/{leaf_name}"
    return leaf


def _add(session, amount, d, leaf, tx_type="expense", remark=None, pay_method="其他"):
    return create_transaction(
        session, amount=amount, tx_type=tx_type, tx_date=d, remark=remark,
        pay_method=pay_method, classification_method="manual", category_id=leaf.id,
    )


def _stub(response=None, error=None):
    """打桩 LLM：记录调用次数与输入文本。"""
    box = {"calls": 0, "text": None}

    def _call(text):
        box["calls"] += 1
        box["text"] = text
        if error is not None:
            raise error
        return response

    return _call, box


def _seed(session):
    """当月支出：餐饮 400（三餐300+外卖100）、交通 600。"""
    meal = _leaf(session, "三餐", "餐饮")
    takeout = _leaf(session, "外卖", "餐饮")
    taxi = _leaf(session, "打车", "交通出行")
    _add(session, 300, date(2026, 9, 1), meal)
    _add(session, 100, date(2026, 9, 3), takeout)
    _add(session, 600, date(2026, 9, 4), taxi)
    return meal, takeout, taxi


# ---------- ok 路径 / 不解析数字 / 无写库副作用 ----------

def test_advice_ok_returns_text_verbatim(session):
    """stub 返回 advice → status ok；文本原样返回（服务端不解析其中数字）。"""
    _seed(session)
    set_budget(session, "total", 100000)
    stub, box = _stub({"advice": "本月餐饮支出偏高，建议减少外卖；交通已超支，建议压缩打车。"})
    res = budget_advice(session, today=TODAY, llm_call=stub)
    assert res["status"] == "ok" and res["kind"] == "budget_advice"
    assert res["advice"] == "本月餐饮支出偏高，建议减少外卖；交通已超支，建议压缩打车。"
    assert box["calls"] == 1
    assert res["error_code"] is None and res["error"] is None


def test_advice_has_no_write_side_effect(session):
    """调用前后 Budget / Transaction 行数与内容不变（不写库、不改预算、不改交易）。"""
    _seed(session)
    set_budget(session, "total", 100000)
    set_budget(session, "category", 500, category_id=_top(session, "餐饮").id)
    before_budgets = [(b.id, b.scope_type, b.category_id, b.amount_cents) for b in session.query(Budget).all()]
    before_txs = [(t.id, t.amount, t.tx_date, t.category_id) for t in session.query(Transaction).all()]
    stub, _ = _stub({"advice": "建议。"})
    budget_advice(session, today=TODAY, llm_call=stub)
    after_budgets = [(b.id, b.scope_type, b.category_id, b.amount_cents) for b in session.query(Budget).all()]
    after_txs = [(t.id, t.amount, t.tx_date, t.category_id) for t in session.query(Transaction).all()]
    assert before_budgets == after_budgets
    assert before_txs == after_txs
    assert not session.new and not session.dirty and not session.deleted


# ---------- 摘要边界 ----------

def test_summary_excludes_sensitive_details(session):
    """摘要不含备注/商户/单笔明细/支付方式/原始账单文本。"""
    meal = _leaf(session, "三餐", "餐饮")
    _add(session, 300, date(2026, 9, 1), meal,
         remark="美团外卖订单号 2026090112345678", pay_method="微信")
    _add(session, 100, date(2026, 9, 3), meal, remark="楼下早餐摊", pay_method="现金")
    set_budget(session, "total", 100000)
    stub, box = _stub({"advice": "建议。"})
    res = budget_advice(session, today=TODAY, llm_call=stub)
    text = res["summary_text"]
    for leaked in ("美团", "订单号", "2026090112345678", "早餐摊", "微信", "现金"):
        assert leaked not in text, f"摘要泄露了敏感明细: {leaked}"
    # 单笔金额（3.00/1.00 元）不应出现，只出现合计
    assert "3.00" not in text and "1.00" not in text
    assert "4.00" in text          # 合计 400 分 = 4.00 元
    assert box["text"] == text      # 打桩收到的就是该摘要文本


def test_summary_includes_total_and_usage(session):
    _seed(session)
    set_budget(session, "total", 100000)
    stub, _ = _stub({"advice": "建议。"})
    res = budget_advice(session, today=TODAY, llm_call=stub)
    summary = res["summary"]
    assert summary["month"] == "2026-09"
    assert summary["as_of"] == "2026-09-05"
    assert summary["days_left"] == 25            # 9 月 30 天，不含今天
    assert summary["total"]["budget_cents"] == 100000
    assert summary["total"]["spent_cents"] == 1000
    assert summary["total"]["remaining_cents"] == 99000
    assert summary["total"]["usage_pct"] == pytest.approx(1.0)


def test_total_not_set_text_marks_unset(session):
    """只设分类预算：摘要 total=None，文本标注"总预算：未设置"。"""
    _seed(session)
    set_budget(session, "category", 500, category_id=_top(session, "餐饮").id)
    stub, _ = _stub({"advice": "建议。"})
    res = budget_advice(session, today=TODAY, llm_call=stub)
    assert res["summary"]["total"] is None
    assert "总预算：未设置" in res["summary_text"]


def test_top_categories_limited_to_five_over_first(session):
    """最多 5 项；超支优先、使用率降序。"""
    # 6 个分类预算：交通超支（600/500=120%）、餐饮 80%、其余 4 个低使用率
    meal = _leaf(session, "三餐", "餐饮")
    _add(session, 400, date(2026, 9, 1), meal)
    taxi = _leaf(session, "打车", "交通出行")
    _add(session, 600, date(2026, 9, 2), taxi)
    for name, leaf_name in (("购物消费", "日用品"), ("居住缴费", "水电燃气"),
                            ("娱乐休闲", "游戏"), ("医疗健康", "医疗")):
        _add(session, 100, date(2026, 9, 3), _leaf(session, leaf_name, name))
    set_budget(session, "category", 500, category_id=_top(session, "交通出行").id)
    set_budget(session, "category", 500, category_id=_top(session, "餐饮").id)
    for name in ("购物消费", "居住缴费", "娱乐休闲", "医疗健康"):
        set_budget(session, "category", 100000, category_id=_top(session, name).id)

    stub, box = _stub({"advice": "建议。"})
    res = budget_advice(session, today=TODAY, llm_call=stub)
    cats = res["summary"]["top_categories"]
    assert len(cats) == 5                                  # 6 个 → 截断为 5
    assert cats[0]["category_name"] == "交通出行" and cats[0]["over"] is True
    assert cats[1]["category_name"] == "餐饮"
    # 超支项必须排在未超支项之前
    over_flags = [c["over"] for c in cats]
    assert over_flags == sorted(over_flags, reverse=True)
    # 文本中的分类条目行数 ≤ 5
    assert sum(1 for line in res["summary_text"].splitlines() if line.startswith("- ")) == 5
    assert box["calls"] == 1


# ---------- empty / error 路径 ----------

def test_no_budget_empty_and_llm_not_called(session):
    """未设置任何预算 → status=empty，且不调用 LLM。"""
    _seed(session)
    stub, box = _stub({"advice": "不应被调用"})
    res = budget_advice(session, today=TODAY, llm_call=stub)
    assert res["status"] == "empty"
    assert res["advice"] is None and res["summary_text"] is None
    assert box["calls"] == 0
    assert "尚未设置预算" in res["error"]


def test_llm_unavailable_reports_error_without_fallback(session):
    """LLM 不可用 → error + error_code，不降级编建议。"""
    _seed(session)
    set_budget(session, "total", 100000)
    stub, box = _stub(error=llm_svc.LLMError("unavailable", "DeepSeek HTTP 503"))
    res = budget_advice(session, today=TODAY, llm_call=stub)
    assert res["status"] == "error"
    assert res["error_code"] == "unavailable"
    assert res["advice"] is None
    assert box["calls"] == 1
    assert res["summary_text"]        # 仍回传摘要（便于页面展示依据），但不产出建议


def test_unconfigured_key_reports_error(session):
    _seed(session)
    set_budget(session, "total", 100000)
    stub, _ = _stub(error=llm_svc.LLMError("unconfigured", "未配置 DEEPSEEK_API_KEY"))
    res = budget_advice(session, today=TODAY, llm_call=stub)
    assert res["status"] == "error" and res["error_code"] == "unconfigured"


@pytest.mark.parametrize("bad", [{}, {"advice": ""}, {"advice": "   "}, {"advice": 123}, "not-a-dict", None])
def test_bad_response_shapes_reported(session, bad):
    """模型返回无 advice / 非字符串 / 非 dict → bad_response（不编建议）。"""
    _seed(session)
    set_budget(session, "total", 100000)
    stub, _ = _stub(bad)
    res = budget_advice(session, today=TODAY, llm_call=stub)
    assert res["status"] == "error" and res["error_code"] == "bad_response"
    assert res["advice"] is None


def test_timeout_error_semantics(session):
    _seed(session)
    set_budget(session, "total", 100000)
    stub, _ = _stub(error=llm_svc.LLMError("timeout", "请求超时"))
    res = budget_advice(session, today=TODAY, llm_call=stub)
    assert res["status"] == "error" and res["error_code"] == "timeout"


# ---------- 限流语义复用 ----------

def test_rate_limiter_semantics_reused_from_stage3(session):
    """复用 Stage 3 固定窗口限流器（服务层不自行限流，接入在路由层 5.3）。"""
    limiter = llm_svc.FixedWindowRateLimiter(1)
    assert limiter.allow() is True
    assert limiter.allow() is False

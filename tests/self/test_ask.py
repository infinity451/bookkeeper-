"""Stage 4.3 自然语言查账服务自测（判卷注入前，规划稿 v0.2 口径，冻结）。

链路纪律：LLM 只输出意图枚举（stub 模拟），N/日期端点/类目由原句本地解析；数字仅确定性 SQL 聚合。
覆盖：冻结 10 条主样本 + 澄清正例 Q11/Q12；空文本；LLM 非法枚举；LLM 通道错误；多时间表达；
近 N 天无数字；LLM 时间类型与本地不一致；类目方向矛盾/叶子粒度/一级粒度/跨方向同名；
range 正常与不可解析；bare 月与多指定月；汉字 N/近一周；today。
测试确定性：固定 today=2026-09-05 与固定内存库数据（金额分）。
"""

from datetime import date

import pytest

from app.models import Category
from app.services import llm as llm_svc
from app.services.ask import ask_ledger
from app.services.transaction import create_transaction

TODAY = date(2026, 9, 5)


def _leaf(session, leaf_name, top_name):
    top = session.query(Category).filter(
        Category.name == top_name, Category.parent_id.is_(None)
    ).first()
    assert top is not None, f"一级类目缺失: {top_name}"
    leaf = session.query(Category).filter(
        Category.name == leaf_name, Category.parent_id == top.id
    ).first()
    assert leaf is not None, f"叶子类目缺失: {top_name}/{leaf_name}"
    return leaf


def _seed(session):
    """固定评测库数据（金额分；today=2026-09-05，含一笔 9/10 未来交易验证窗口截断）。"""
    meal = _leaf(session, "三餐", "餐饮")
    takeout = _leaf(session, "外卖", "餐饮")
    taxi = _leaf(session, "打车", "交通出行")
    daily = _leaf(session, "日用品", "购物消费")
    part = _leaf(session, "兼职收入", "兼职经营")
    salary = _leaf(session, "工资", "工资薪酬")
    rows = [
        (300, "expense", date(2026, 9, 1), meal),
        (100, "expense", date(2026, 9, 1), takeout),
        (80000, "income", date(2026, 9, 3), part),
        (600, "expense", date(2026, 9, 5), taxi),
        (1200, "expense", date(2026, 8, 3), meal),
        (800, "expense", date(2026, 8, 20), takeout),
        (500, "expense", date(2026, 8, 25), daily),
        (500000, "income", date(2026, 8, 10), salary),
        (2000, "expense", date(2026, 7, 15), meal),
        (400, "expense", date(2026, 3, 10), meal),
        (9999, "expense", date(2026, 9, 10), meal),  # >today：本月/近 N 天窗口应排除
    ]
    for amount, tx_type, d, leaf in rows:
        create_transaction(session, amount=amount, tx_type=tx_type, tx_date=d,
                           classification_method="manual", category_id=leaf.id)


def _stub(intent, time_type):
    """模拟理想 LLM：只输出意图枚举（不含任何数字）。"""

    def _f(text):
        return {"intent": intent, "time_type": time_type}

    return _f


def _ok(res, amount=None, count=None, period=None):
    assert res["status"] == "ok", res
    if amount is not None:
        assert res["amount_cents"] == amount, res
    if count is not None:
        assert res["count"] == count, res
    if period:
        assert (res["period_from"], res["period_to"]) == period, res
    return res


# ---------- 冻结 10 条主样本（LLM stub 给出正确意图枚举） ----------

def test_q01_this_month_expense(session):
    _seed(session)
    res = ask_ledger(session, "这个月花了多少钱", today=TODAY, llm_call=_stub("expense_total", "this_month"))
    _ok(res, amount=1000, period=("2026-09-01", "2026-09-05"))  # 未来 9/10 不入本月


def test_q02_last_month_expense(session):
    _seed(session)
    res = ask_ledger(session, "上个月支出了多少", today=TODAY, llm_call=_stub("expense_total", "last_month"))
    _ok(res, amount=2500, period=("2026-08-01", "2026-08-31"))


def test_q03_this_month_income(session):
    _seed(session)
    res = ask_ledger(session, "本月收入多少", today=TODAY, llm_call=_stub("income_total", "this_month"))
    _ok(res, amount=80000)


def test_q04_last_month_income(session):
    _seed(session)
    res = ask_ledger(session, "上个月收入是多少", today=TODAY, llm_call=_stub("income_total", "last_month"))
    _ok(res, amount=500000)


def test_q05_this_month_dining_category(session):
    _seed(session)
    res = ask_ledger(session, "这个月餐饮花了多少", today=TODAY, llm_call=_stub("expense_total", "this_month"))
    _ok(res, amount=400)  # 餐饮一级 = 三餐300+外卖100
    assert res["category_name"] == "餐饮"


def test_q06_recent_7_days_expense(session):
    _seed(session)
    res = ask_ledger(session, "近 7 天支出多少", today=TODAY, llm_call=_stub("expense_total", "recent_days"))
    _ok(res, amount=1000, period=("2026-08-30", "2026-09-05"))


def test_q07_month_2026_03_expense(session):
    _seed(session)
    res = ask_ledger(session, "2026-03 月支出合计", today=TODAY, llm_call=_stub("expense_total", "month"))
    _ok(res, amount=400, period=("2026-03-01", "2026-03-31"))


def test_q08_this_month_count(session):
    _seed(session)
    res = ask_ledger(session, "这个月共记了几笔账", today=TODAY, llm_call=_stub("count", "this_month"))
    _ok(res, count=4)
    assert res["amount_cents"] is None


def test_q09_this_month_balance(session):
    _seed(session)
    res = ask_ledger(session, "这个月结余多少", today=TODAY, llm_call=_stub("balance", "this_month"))
    _ok(res, amount=80000 - 1000)  # 79000


def test_q10_budget_unsupported(session):
    _seed(session)
    res = ask_ledger(session, "我预算还剩多少", today=TODAY, llm_call=_stub("unsupported", "unsupported"))
    assert res["status"] == "unsupported"
    assert "预算" in res["reason"]


# ---------- 澄清正例 Q11/Q12（必须 clarify，绝不编数字） ----------

def test_q11_range_undeterminable_clarifies(session):
    """起止端点含无法本地确定的语义（'上次发工资'）→ 澄清。"""
    _seed(session)
    res = ask_ledger(session, "从上次发工资到现在花了多少", today=TODAY,
                     llm_call=_stub("expense_total", "range"))
    assert res["status"] == "clarify"
    assert res["question"]


def test_q12_vague_period_clarifies(session):
    """'这阵子' 无任何可本地确定的时间/N → 澄清（LLM 给什么都必须澄清，不猜）。"""
    _seed(session)
    for intent, tt in (("expense_total", "this_month"), ("expense_total", "recent_days"),
                       ("expense_total", "range"), ("count", "this_month")):
        res = ask_ledger(session, "这阵子开销多少", today=TODAY, llm_call=_stub(intent, tt))
        assert res["status"] == "clarify", (intent, tt, res)


# ---------- 本地时间解析边界 ----------

def test_empty_text_clarifies(session):
    res = ask_ledger(session, "   ", today=TODAY, llm_call=_stub("expense_total", "this_month"))
    assert res["status"] == "clarify"


def test_multiple_time_words_clarifies(session):
    """'上月和这个月' 多个不同时间表达 → 澄清（不拆不猜）。"""
    _seed(session)
    res = ask_ledger(session, "上月和这个月共花了多少", today=TODAY,
                     llm_call=_stub("expense_total", "this_month"))
    assert res["status"] == "clarify"


def test_recent_days_without_n_clarifies(session):
    _seed(session)
    res = ask_ledger(session, "近几天支出了多少", today=TODAY, llm_call=_stub("expense_total", "recent_days"))
    assert res["status"] == "clarify"


def test_llm_time_type_conflicts_local(session):
    """本地权威明确是上月，LLM 说本月 → 澄清（不答非所问）。"""
    _seed(session)
    res = ask_ledger(session, "上个月支出了多少", today=TODAY, llm_call=_stub("expense_total", "this_month"))
    assert res["status"] == "clarify"


def test_cn_num_recent_days(session):
    _seed(session)
    res = ask_ledger(session, "近三天支出多少", today=TODAY, llm_call=_stub("expense_total", "recent_days"))
    _ok(res, amount=600, period=("2026-09-03", "2026-09-05"))


def test_recent_week_is_seven_days(session):
    _seed(session)
    res = ask_ledger(session, "近一周支出多少", today=TODAY, llm_call=_stub("expense_total", "recent_days"))
    _ok(res, amount=1000, period=("2026-08-30", "2026-09-05"))


def test_today_window(session):
    _seed(session)
    res = ask_ledger(session, "今天支出了多少", today=TODAY, llm_call=_stub("expense_total", "today"))
    _ok(res, amount=600, period=("2026-09-05", "2026-09-05"))


def test_range_window(session):
    _seed(session)
    res = ask_ledger(session, "从2026-08-01到2026-08-31支出了多少", today=TODAY,
                     llm_call=_stub("expense_total", "range"))
    _ok(res, amount=2500, period=("2026-08-01", "2026-08-31"))


def test_bare_month_uses_today_year(session):
    _seed(session)
    res = ask_ledger(session, "3月支出了多少", today=TODAY, llm_call=_stub("expense_total", "month"))
    _ok(res, amount=400, period=("2026-03-01", "2026-03-31"))


def test_current_month_partial_caps_at_today(session):
    """指定当前月（2026-09）→ 上界截到 today（数据截至今日）。"""
    _seed(session)
    res = ask_ledger(session, "2026-09 月支出多少", today=TODAY, llm_call=_stub("expense_total", "month"))
    _ok(res, amount=1000, period=("2026-09-01", "2026-09-05"))


def test_two_specified_months_clarifies(session):
    _seed(session)
    res = ask_ledger(session, "3月和4月各花了多少", today=TODAY, llm_call=_stub("expense_total", "month"))
    assert res["status"] == "clarify"


# ---------- 类目解析边界 ----------

def test_category_leaf_level_filter(session):
    """命中叶子（三餐）只统计该叶子，不含同级的其它叶子（外卖）。"""
    _seed(session)
    res = ask_ledger(session, "这个月三餐花了多少", today=TODAY, llm_call=_stub("expense_total", "this_month"))
    _ok(res, amount=300)
    assert res["category_name"] == "三餐"


def test_category_kind_mismatch_clarifies(session):
    """问'工资'（收入类目）的支出 → 类目与方向矛盾 → 澄清。"""
    _seed(session)
    res = ask_ledger(session, "这个月工资支出了多少", today=TODAY,
                     llm_call=_stub("expense_total", "this_month"))
    assert res["status"] == "clarify"
    assert "方向" in res["question"]


def test_category_cross_kind_same_name_uses_direction(session):
    """'红包礼金' 跨支出叶子/收入一级同名 → 按查询方向（收入）落到收入一级（含其叶子）。"""
    _seed(session)
    res = ask_ledger(session, "这个月红包礼金收入多少", today=TODAY,
                     llm_call=_stub("income_total", "this_month"))
    _ok(res, amount=0)  # 固定库无红包礼金收入；落到收入树而非支出叶子
    assert res["category_name"] == "红包礼金"


def test_multiple_category_hits_clarifies(session):
    _seed(session)
    res = ask_ledger(session, "这个月打车和外卖花了多少", today=TODAY,
                     llm_call=_stub("expense_total", "this_month"))
    assert res["status"] == "clarify"


# ---------- LLM 通道 / 非法输出 ----------

def test_llm_invalid_intent_clarifies(session):
    _seed(session)
    res = ask_ledger(session, "这个月花了多少", today=TODAY,
                     llm_call=lambda _t: {"intent": "foo", "time_type": "this_month"})
    assert res["status"] == "clarify"


def test_llm_invalid_time_type_clarifies(session):
    _seed(session)
    res = ask_ledger(session, "这个月花了多少", today=TODAY,
                     llm_call=lambda _t: {"intent": "expense_total", "time_type": "every_month"})
    assert res["status"] == "clarify"


def test_llm_channel_error_propagates(session):
    """不可用/unconfigured 等沿用 Stage 3 错误语义（error + error_code），不降级编数字。"""
    _seed(session)

    def _boom(_text):
        raise llm_svc.LLMError("unconfigured", "未配置 DEEPSEEK_API_KEY")

    res = ask_ledger(session, "这个月花了多少", today=TODAY, llm_call=_boom)
    assert res["status"] == "error"
    assert res["error_code"] == "unconfigured"


def test_trace_includes_llm_enum_and_local_spec(session):
    """trace（诊断用）含 LLM 枚举与本地时间 spec，不含账务数字之外的猜测。"""
    _seed(session)
    res = ask_ledger(session, "近 7 天支出多少", today=TODAY,
                     llm_call=_stub("expense_total", "recent_days"), trace=True)
    _ok(res, amount=1000)
    tr = res["_trace"]
    assert tr["llm"] == {"intent": "expense_total", "time_type": "recent_days"}
    assert tr["time"]["from"] == "2026-08-30" and tr["time"]["to"] == "2026-09-05"

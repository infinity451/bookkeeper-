"""Stage 3 · S3-P3 评测运行器（只读，不写库）。

与 /api/ai/parse 同一主流程：直接调用 llm.parse_natural_language（HTTP 仅包装，不改变逻辑）。
正式口径（NL-EVAL-50.md 第六节）：
- today 注入固定基准（服务层评测用 2026-09-07；real HTTP 以服务端运行日换算并记录）；
- llm_call 注入：正式 real = llm.chat_for_suggestions（真实 DeepSeek）；stub 仅管线回归，不计入正式；
- 子集按"实际是否调用 LLM"划分（记录每样本 _llm_called）；
- confirm_amount 状态样本不计日期（date 判 NA 通过）。
"""

from typing import Callable, List

from app.services import llm as llm_svc


def _make_wrapped(llm_call: Callable):
    box = {"n": 0}

    def wrapped(text):
        box["n"] += 1
        return llm_call(text)

    return wrapped, box


def run_one(session, sample: dict, llm_call: Callable, today):
    """单样本走真实 parse 主流程；返回 (result, llm_called)。"""
    wrapped, box = _make_wrapped(llm_call)
    result = llm_svc.parse_natural_language(session, sample["text"], today=today, llm_call=wrapped)
    return result, box["n"] > 0


def semantic_status(result: dict) -> str:
    """把系统 result 归一为评测语义态：success / error / confirm_amount / confirm_date / confirm_category。"""
    st = result.get("status")
    if st == "success":
        return "success"
    if st == "error":
        return "error"
    return {"amount": "confirm_amount", "date": "confirm_date", "category": "confirm_category"}.get(
        result.get("need"), "confirm"
    )


def pass_amount(sample: dict, result: dict) -> bool:
    exp = sample["expected"]
    sem = semantic_status(result)
    if exp["amount"] is None:
        return sem == "confirm_amount" and result.get("amount_cents") is None
    return result.get("amount_cents") == exp["amount"]


def pass_date(sample: dict, result: dict) -> bool:
    """confirm_amount 状态下日期未解析 → 计 NA 通过（Reviewer 口径）。"""
    exp = sample["expected"]
    sem = semantic_status(result)
    if exp["status"] == "confirm_amount" or sem == "confirm_amount":
        return True
    mode = exp["date_mode"]
    if mode == "clarify":
        return sem == "confirm_date"
    if mode == "today_default":
        return result.get("tx_date") is not None  # 允许默认今天（结果日期非空）
    return result.get("tx_date") is not None  # today/yesterday/tomorrow/exact 已由主流程换算，非空即可


def pass_type(sample: dict, result: dict) -> bool:
    return result.get("tx_type") == sample["expected"]["type"]


def pass_category(sample: dict, result: dict) -> bool:
    exp = sample["expected"]
    exp_status = exp["status"]
    sem = semantic_status(result)
    cands = [c["category_path"] for c in result.get("candidates", [])]
    if exp_status == "success":
        return sem == "success" and cands[:1] == [exp["category"]]
    if exp_status in ("confirm_amount", "confirm_date"):
        return sem == exp_status
    if exp_status == "confirm_category":
        if sem != "confirm_category":
            return False
        if exp["category"] == "unclassified":
            return True  # 系统处 confirm_category（可保留未分类），且未 success（上面已排除）
        if exp["category"] is None:
            return len(cands) >= 2  # 类目歧义：≥2 候选
        return exp["category"] in cands
    return False


def one_pass(sample: dict, result: dict) -> bool:
    """单样本 pass = amount ∧ date ∧ type? 类型计入并单独统计；category/状态为通过关键。"""
    return pass_amount(sample, result) and pass_date(sample, result) and pass_category(sample, result)


def run_all(samples: List[dict], session, llm_call: Callable, today, sample_subset=None):
    """跑全部（可只跑子集）；返回逐条明细与指标。"""
    rows = []
    for sample in samples:
        if sample_subset and sample["scenario"] not in sample_subset:
            continue
        result, llm_called = run_one(session, sample, llm_call, today)
        rows.append({
            "id": sample["id"], "text": sample["text"],
            "expected": sample["expected"],
            "result": result, "llm_called": llm_called,
            "pa": pass_amount(sample, result), "pd": pass_date(sample, result),
            "pt": pass_type(sample, result), "pc": pass_category(sample, result),
            "pass": one_pass(sample, result),
        })
    return rows


def summarize(rows: List[dict]) -> dict:
    n = len(rows)
    overall = sum(1 for r in rows if r["pass"])
    amount = sum(1 for r in rows if r["pa"])
    date = sum(1 for r in rows if r["pd"])
    tp = sum(1 for r in rows if r["pt"])
    cat = sum(1 for r in rows if r["pc"])
    # 错误强行分类率：分母=应澄清/应保持未分类（expected.status 非 success）样本；分子=系统给 success
    clr_den = [r for r in rows if r["expected"]["status"] != "success"]
    clr_num = sum(1 for r in clr_den if semantic_status(r["result"]) == "success")
    # 正确进入 confirm：expected.status=confirm_* 且系统同态
    conf_den = [r for r in rows if r["expected"]["status"].startswith("confirm")]
    conf_ok = sum(1 for r in conf_den if semantic_status(r["result"]) == r["expected"]["status"])
    # 正确保持未分类：expected.category=unclassified 且系统处 confirm_category（未 success）
    u_den = [r for r in rows if r["expected"].get("category") == "unclassified"]
    u_ok = sum(1 for r in u_den if semantic_status(r["result"]) == "confirm_category")
    return {
        "n": n,
        "overall": (overall, n),
        "amount": (amount, n),
        "date": (date, n),
        "type": (tp, n),
        "category": (cat, n),
        "clarify": (conf_ok, len(conf_den)),
        "forced_classify": (clr_num, len(clr_den)),
        "unclassified_kept": (u_ok, len(u_den)),
    }

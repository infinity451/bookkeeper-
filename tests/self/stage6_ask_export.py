"""Stage 6.6 跨端金标生成器（自然语言查账四态口径）。

用 Web 冻结实现（`app/services/ask.py`）在**冻结评测库**（`tests/self/ask_eval_data.py`，
today 固定 2026-09-05）上生成 `android/app/src/test/resources/crossend/ask/golden_ask.json`：
冻结 10 条主样本 + Q11/Q12 澄清正例 + 时间/类目/四态边界用例。

纪律：
- 只读调用 Web 实现与冻结评测库；不修改任何冻结材料；
- LLM 一律用**打桩枚举**（= 冻结 `tests/self/test_ask.py` 中的理想 LLM 输出），
  金标不依赖真实联网，保证可复现；真实 DeepSeek 的评测另有 runner（ASK-EVAL-1.md）；
- 金标同时带上金标自身在冻结判卷口径下的成绩（主样本 10/10、澄清 2/2）。
"""

import hashlib
import importlib.util
import json
import sys
from datetime import date
from pathlib import Path

PROJECT_ROOT = Path(__file__).resolve().parents[2]
if str(PROJECT_ROOT) not in sys.path:
    sys.path.insert(0, str(PROJECT_ROOT))

from app.models import Category, Transaction  # noqa: E402
from app.services.ask import ask_ledger  # noqa: E402

OUT_DIR = PROJECT_ROOT / "android" / "app" / "src" / "test" / "resources" / "crossend" / "ask"
WEB_SOURCES = ["app/services/ask.py", "tests/self/ask_eval_data.py"]
TODAY = date(2026, 9, 5)


def _load(name, relative_path):
    path = PROJECT_ROOT / relative_path
    spec = importlib.util.spec_from_file_location(name, path)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


eval_data = _load("ask_eval_data", "tests/self/ask_eval_data.py")
eval_runner = _load("ask_eval_runner", "tests/self/ask_eval_runner.py")


def _sha256(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def ok(intent, time_type):
    return {"kind": "ok", "intent": intent, "time_type": time_type}


# 冻结 12 条样本的 LLM 打桩枚举（= tests/self/test_ask.py 的理想枚举；Q12 覆盖多种枚举都须澄清）
SAMPLE_STUBS = {
    "Q01": ok("expense_total", "this_month"),
    "Q02": ok("expense_total", "last_month"),
    "Q03": ok("income_total", "this_month"),
    "Q04": ok("income_total", "last_month"),
    "Q05": ok("expense_total", "this_month"),
    "Q06": ok("expense_total", "recent_days"),
    "Q07": ok("expense_total", "month"),
    "Q08": ok("count", "this_month"),
    "Q09": ok("balance", "this_month"),
    "Q10": ok("unsupported", "unsupported"),
    "Q11": ok("expense_total", "range"),
}

# 扩展边界用例（口径边界；数字全部由冻结实现产出）
BOUNDARY_CASES = [
    {"id": "B01_empty_text", "text": "   ", "stub": ok("expense_total", "this_month")},
    {"id": "B02_multiple_time_words", "text": "上月和这个月共花了多少",
     "stub": ok("expense_total", "this_month")},
    {"id": "B03_recent_days_without_n", "text": "近几天支出了多少",
     "stub": ok("expense_total", "recent_days")},
    {"id": "B04_llm_time_conflicts_local", "text": "上个月支出了多少",
     "stub": ok("expense_total", "this_month")},
    {"id": "B05_cn_num_recent_days", "text": "近三天支出多少",
     "stub": ok("expense_total", "recent_days")},
    {"id": "B06_recent_week_is_seven_days", "text": "近一周支出多少",
     "stub": ok("expense_total", "recent_days")},
    {"id": "B07_today_window", "text": "今天支出了多少", "stub": ok("expense_total", "today")},
    {"id": "B08_range_absolute", "text": "从2026-08-01到2026-08-31支出了多少",
     "stub": ok("expense_total", "range")},
    {"id": "B09_range_reversed", "text": "从2026-09-05到2026-08-01支出了多少",
     "stub": ok("expense_total", "range")},
    {"id": "B10_range_bare_day_right", "text": "从2026-08-01到31日支出了多少",
     "stub": ok("expense_total", "range")},
    {"id": "B11_range_to_now", "text": "从2026-09-01到现在支出了多少",
     "stub": ok("expense_total", "range")},
    {"id": "B12_bare_month_uses_today_year", "text": "3月支出了多少",
     "stub": ok("expense_total", "month")},
    {"id": "B13_specified_current_month_caps_at_today", "text": "2026-09 月支出多少",
     "stub": ok("expense_total", "month")},
    {"id": "B14_two_months_clarifies", "text": "3月和4月各花了多少",
     "stub": ok("expense_total", "month")},
    {"id": "B15_category_leaf_level", "text": "这个月三餐花了多少",
     "stub": ok("expense_total", "this_month")},
    {"id": "B16_category_kind_mismatch", "text": "这个月工资支出了多少",
     "stub": ok("expense_total", "this_month")},
    {"id": "B17_category_cross_kind_same_name", "text": "这个月红包礼金收入多少",
     "stub": ok("income_total", "this_month")},
    {"id": "B18_multiple_category_hits", "text": "这个月打车和外卖花了多少",
     "stub": ok("expense_total", "this_month")},
    {"id": "B19_count_with_category", "text": "这个月餐饮记了几笔",
     "stub": ok("count", "this_month")},
    {"id": "B20_balance_with_category", "text": "这个月餐饮结余多少",
     "stub": ok("balance", "this_month")},
    {"id": "B21_last_month_boundary", "text": "上个月一共花了多少",
     "stub": ok("expense_total", "last_month")},
    {"id": "B22_llm_invalid_intent", "text": "这个月花了多少",
     "stub": {"kind": "ok", "intent": "foo", "time_type": "this_month"}},
    {"id": "B23_llm_invalid_time_type", "text": "这个月花了多少",
     "stub": {"kind": "ok", "intent": "expense_total", "time_type": "every_month"}},
    {"id": "B24_llm_unsupported_time_type", "text": "这个月花了多少",
     "stub": ok("expense_total", "unsupported")},
    {"id": "B25_llm_missing_fields", "text": "这个月花了多少", "stub": {"kind": "ok"}},
    {"id": "B26_llm_bad_response_shape", "text": "这个月花了多少",
     "stub": {"kind": "bad", "value": "not-a-dict"}},
    {"id": "B27_llm_error_unconfigured", "text": "这个月花了多少",
     "stub": {"kind": "error", "code": "unconfigured"}},
    {"id": "B28_llm_error_unavailable", "text": "这个月花了多少",
     "stub": {"kind": "error", "code": "unavailable"}},
    {"id": "B29_llm_error_timeout", "text": "这个月花了多少",
     "stub": {"kind": "error", "code": "timeout"}},
    {"id": "B30_llm_error_bad_response", "text": "这个月花了多少",
     "stub": {"kind": "error", "code": "bad_response"}},
]


def make_llm(stub):
    """与冻结 test_ask.py 同形状的打桩：ok / bad（非 dict）/ error（LLMError）。"""
    from app.services import llm as llm_svc

    if stub["kind"] == "ok":
        payload = {k: v for k, v in stub.items() if k != "kind"}
        return lambda _text: dict(payload)
    if stub["kind"] == "bad":
        return lambda _text: stub["value"]
    code = stub["code"]
    return lambda _text: (_ for _ in ()).throw(llm_svc.LLMError(code, f"打桩错误: {code}"))


def run_case(session, case):
    result = ask_ledger(session, case["text"], today=TODAY, llm_call=make_llm(case["stub"]),
                        trace=True)
    document = dict(result)
    if "_trace" in document:
        document["trace"] = document.pop("_trace")
    return document


def dataset_json(session):
    """冻结评测库内容（跨端两侧必须铺同一份数据）。"""
    tops = {c.id: c.name for c in session.query(Category).filter(Category.parent_id.is_(None)).all()}
    leaves = {c.id: c for c in session.query(Category).all() if c.parent_id is not None}
    rows = []
    for tx in session.query(Transaction).order_by(Transaction.tx_date, Transaction.amount).all():
        leaf = leaves[tx.category_id]
        rows.append({
            "tx_date": tx.tx_date.isoformat(),
            "tx_type": tx.tx_type,
            "amount_cents": tx.amount,
            "category_path": f"{tops[leaf.parent_id]}·{leaf.name}",
        })
    return rows


def build_document():
    reference = eval_data.build_session()
    cases = []
    for sample in eval_data.SAMPLES:
        sample_id = sample["id"]
        stubs = ([SAMPLE_STUBS[sample_id]] if sample_id != "Q12"
                 else [ok("expense_total", "this_month"), ok("expense_total", "recent_days"),
                       ok("expense_total", "range"), ok("count", "this_month")])
        for index, stub in enumerate(stubs):
            case_id = sample_id if len(stubs) == 1 else f"{sample_id}_{index + 1}"
            case = {"id": case_id, "text": sample["text"], "stub": stub,
                    "frozen_expected": sample["expected"]}
            case["expected"] = run_case(reference, case)
            cases.append(case)
    for case in BOUNDARY_CASES:
        item = dict(case)
        item["expected"] = run_case(reference, case)
        cases.append(item)

    judged = [{"id": c["id"], "pass": eval_runner.judge(c["expected"], c["frozen_expected"])}
              for c in cases if "frozen_expected" in c]
    main_ids = {s["id"] for s in eval_data.SAMPLES if s["id"] not in ("Q11", "Q12")}
    main = [j for j in judged if j["id"] in main_ids]
    clarify = [j for j in judged if j["id"] in ("Q11", "Q12_1", "Q12_2", "Q12_3", "Q12_4")]
    document = {
        "_meta": {
            "generated_by": "tests/self/stage6_ask_export.py",
            "today": TODAY.isoformat(),
            "dataset": dataset_json(reference),
            "frozen_eval": {
                "judge": "tests/self/ask_eval_runner.py:judge",
                "main": [sum(1 for j in main if j["pass"]), len(main)],
                "clarify": [sum(1 for j in clarify if j["pass"]), len(clarify)],
            },
            "llm": "打桩枚举（= tests/self/test_ask.py 的理想 LLM 输出，不联网）",
            "web_source_sha256": {p: _sha256(PROJECT_ROOT / p) for p in WEB_SOURCES},
        },
        "cases": cases,
    }
    reference.close()
    return document


def main():
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    document = build_document()
    (OUT_DIR / "golden_ask.json").write_text(
        json.dumps(document, ensure_ascii=False, indent=1, default=str) + "\n", encoding="utf-8"
    )
    print("written:", OUT_DIR / "golden_ask.json")
    print("cases:", len(document["cases"]),
          "frozen_eval:", document["_meta"]["frozen_eval"])


if __name__ == "__main__":
    main()

"""Stage 4.3 真实评测运行器（只读，不写正式库）：10 主样本 + Q11/Q12 澄清正例。

- llm_call = llm.chat_for_ask_intent（真实 DeepSeek，非 stub；不 mock 被测对象）；
- today 注入固定 2026-09-05（与样本/固定评测库同步冻结）；
- 判卷口径（STAGE4-PLAN v0.2）：主样本必须 ok（金额分精确）/unsupported；返回 clarify/error 判失败；
  Q11/Q12 必须 clarify；冻结后不得据结果调 prompt 刷分；
- 结果 raw JSON 写 ASK-EVAL-RAW.json；摘要打印。
"""

import importlib.util
import json
import sys
from datetime import date
from pathlib import Path

_PROJECT_ROOT = Path(__file__).resolve().parents[2]
if str(_PROJECT_ROOT) not in sys.path:
    sys.path.insert(0, str(_PROJECT_ROOT))

from app.services import llm as llm_svc  # noqa: E402
from app.services.ask import ask_ledger  # noqa: E402

_RAW_PATH = _PROJECT_ROOT / "docs" / "evidence" / "ASK-EVAL-RAW.json"

# tests/self 非包目录：按文件路径加载冻结样本/固定库模块。
_DATA_PATH = Path(__file__).resolve().parent / "ask_eval_data.py"
_spec = importlib.util.spec_from_file_location("ask_eval_data", _DATA_PATH)
ask_eval_data = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(ask_eval_data)
SAMPLES = ask_eval_data.SAMPLES
TODAY = ask_eval_data.TODAY
build_session = ask_eval_data.build_session


def judge(result: dict, expected: dict) -> bool:
    """单样本判卷（冻结口径）：ok 精确数字 / unsupported / clarify。"""
    exp_status = expected["status"]
    if exp_status == "unsupported":
        return result.get("status") == "unsupported"
    if exp_status == "clarify":
        return result.get("status") == "clarify"
    if result.get("status") != "ok":
        return False
    if result.get("intent") != expected["metric"]:
        return False
    if "amount_cents" in expected and result.get("amount_cents") != expected["amount_cents"]:
        return False
    if "count" in expected and result.get("count") != expected["count"]:
        return False
    if "category" in expected and result.get("category_name") != expected["category"]:
        return False
    return True


def main() -> int:
    session = build_session()
    rows = []
    for sample in SAMPLES:
        result = ask_ledger(session, sample["text"], today=TODAY,
                            llm_call=llm_svc.chat_for_ask_intent, trace=True)
        rows.append({
            "id": sample["id"],
            "text": sample["text"],
            "expected": sample["expected"],
            "result": result,
            "pass": judge(result, sample["expected"]),
        })
    session.close()

    main_ids = [s["id"] for s in SAMPLES if s["id"] not in ("Q11", "Q12")]
    main_rows = [r for r in rows if r["id"] in main_ids]
    clarify_rows = [r for r in rows if r["id"] in ("Q11", "Q12")]
    main_pass = sum(1 for r in main_rows if r["pass"])
    clarify_pass = sum(1 for r in clarify_rows if r["pass"])

    summary = {
        "today": TODAY.isoformat(),
        "llm": "real chat_for_ask_intent",
        "main_accuracy": [main_pass, len(main_rows)],
        "clarify_positive": [clarify_pass, len(clarify_rows)],
        "rows": rows,
    }
    _RAW_PATH.write_text(json.dumps(summary, ensure_ascii=False, indent=1), encoding="utf-8")

    print(f"主样本(10 条)准确率: {main_pass}/{len(main_rows)}")
    print(f"澄清正例: {clarify_pass}/{len(clarify_rows)}")
    for r in rows:
        st = r["result"].get("status")
        detail = ""
        if st == "ok":
            detail = f"intent={r['result'].get('intent')} amt={r['result'].get('amount_cents')} count={r['result'].get('count')}"
        elif st == "clarify":
            detail = f"question={r['result'].get('question')}"
        elif st == "unsupported":
            detail = f"reason={r['result'].get('reason')}"
        else:
            detail = f"error={r['result'].get('error_code')}"
        print(f"  {r['id']} {'PASS' if r['pass'] else 'FAIL'} | {st} | {detail}")
    print("raw:", _RAW_PATH)
    return 0


if __name__ == "__main__":
    sys.exit(main())

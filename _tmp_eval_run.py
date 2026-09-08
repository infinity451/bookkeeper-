"""S3-P3 正式跑分执行（只读，today=2026-09-07，记录环境/commit；跑完删）。"""
import sys
from datetime import date
from pathlib import Path

sys.path.insert(0, r"D:\Learn\bookkeeper")
sys.path.insert(0, r"D:\Learn\bookkeeper\tests\self")

from sqlalchemy import create_engine, event
from sqlalchemy.orm import sessionmaker
from sqlalchemy.pool import StaticPool

from app.models import Base
from app.services.category import seed_categories
from app.services import llm as llm_svc
from nl_eval_data import NL_EVAL_SAMPLES
from eval_runner import run_all, summarize

engine = create_engine("sqlite:///:memory:", connect_args={"check_same_thread": False}, poolclass=StaticPool)


@event.listens_for(engine, "connect")
def _fk(c, r):
    cur = c.cursor()
    cur.execute("PRAGMA foreign_keys=ON")
    cur.close()


Base.metadata.create_all(engine)
s = sessionmaker(bind=engine)()
seed_categories(s)

TODAY = date(2026, 9, 7)
rows = run_all(NL_EVAL_SAMPLES, s, llm_svc.chat_for_suggestions, TODAY)

rule_rows = [r for r in rows if not r["llm_called"]]
llm_rows = [r for r in rows if r["llm_called"]]

print("== 环境 ==")
print("git commit:", Path(r"D:\Learn\bookkeeper\.git\HEAD").read_text().strip() if False else "见 git log")
print("today(real 口径):", TODAY, "| LLM key 已配置:", llm_svc.is_llm_configured())

print("\n== 50 行逐条 ==")
for r in rows:
    res = r["result"]
    cat = [c["category_path"] for c in res.get("candidates", [])]
    print(f"{r['id']} llm={int(r['llm_called'])} st={res.get('status'):18} amt={res.get('amount_cents')} "
          f"date={res.get('tx_date')} type={res.get('tx_type')} cat={cat[:3]} "
          f"P={int(r['pass'])} (A{int(r['pa'])}/D{int(r['pd'])}/T{int(r['pt'])}/C{int(r['pc'])}) "
          f"exp={r['expected']['status']}:{r['expected'].get('category')}")

print("\n== 指标汇总（全 50 / rule 段(未调LLM) / LLM 段(尝试调用，含失败)）==")
for label, rr in (("ALL", rows), ("RULE(no-llm)", rule_rows), ("LLM(called)", llm_rows)):
    if not rr:
        print(label, ": 空")
        continue
    m = summarize(rr)
    print(f"{label:16} n={m['n']} overall={m['overall'][0]}/{m['overall'][1]} "
          f"amount={m['amount'][0]}/{m['amount'][1]} date={m['date'][0]}/{m['date'][1]} "
          f"type={m['type'][0]}/{m['type'][1]} category={m['category'][0]}/{m['category'][1]} "
          f"clarify={m['clarify'][0]}/{m['clarify'][1]} forced={m['forced_classify'][0]}/{m['forced_classify'][1]} "
          f"unclass_keep={m['unclassified_kept'][0]}/{m['unclassified_kept'][1]}")

print("\n== LLM 段状态分布 ==")
from collections import Counter
c = Counter(r["result"].get("error_code") or r["result"].get("status") for r in llm_rows)
print(dict(c))
print("\nEVAL-DONE")

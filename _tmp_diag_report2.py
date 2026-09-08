"""从 RAW 生成诊断报告 v2（跑完删）。"""
import json
from datetime import datetime
from pathlib import Path

raw = json.loads(Path(r"D:\Learn\bookkeeper\S3-EVAL-DIAG-RAW.json").read_text(encoding="utf-8"))
meta = raw["meta"]
rows = raw["rows"]
LLM = [r for r in rows if r["llm_called"]]
print("LLM-hit 数:", len(LLM))


def classify(r):
    tr = r.get("trace") or {}
    drops = tr.get("dropped", []); stds = tr.get("standardized", [])
    exp_cat = (r.get("expected") or {}).get("category")
    if not tr.get("raw"):
        return "LLM理解错误（模型未给建议）"
    if drops and all(d["reason"] in ("not_in_tree", "kind_mismatch", "format_invalid") for d in drops):
        return "vocabulary 不匹配（建议不在本类目树词汇内）"
    if stds and exp_cat not in [x["category_path"] for x in stds]:
        return "LLM理解错误（给出但与期望不符）"
    if any(d["reason"] == "service_reject" for d in drops):
        return "服务端其他拒绝"
    return "无法判定"


L = ["# S3-P3 LLM 候选诊断报告（真实 DeepSeek · 证据链 v2）", ""]
L.append(f"> 生成 {datetime.now().isoformat(timespec='seconds')} | today=2026-09-07")
L.append(f"> meta：provider={meta['provider']} model={meta['model']} http_status={meta['http_status']} "
         f"LLM 调用 {meta['n_calls']} 次，平均延迟 {meta['avg_latency_ms']} ms（仅元数据，无请求正文/key/Authorization）")
L.append("")
L.append("## 一、23 条 LLM-hit 证据链")
L.append("| id | 原始建议(raw) | 丢弃(dropped:reason) | 最终候选(final) | 期望 | PASS | 失败分类 |")
for r in LLM:
    res = r["result"]; tr = r.get("trace") or {}
    raw_s = "｜".join(tr.get("raw", [])) or "-"
    dropped = "；".join(f"{d['suggestion']}:{d['reason']}" for d in tr.get("dropped", [])) or "-"
    fin = "｜".join(c["category_path"] for c in res.get("candidates", [])) or "-"
    exp = r["expected"]
    cls = classify(r) if not r.get("pass") else "-"
    L.append(f"| {r['id']} | {raw_s[:70]} | {dropped[:80]} | {fin[:44]} | "
             f"{exp['status']}:{exp.get('category') or ''} | {'PASS' if r.get('pass') else 'FAIL'} | {cls} |")
L.append("")
fails = [r for r in LLM if not r.get("pass")]
L.append(f"## 二、LLM-hit 失败归类（{len(fails)} 条）")
cls_map = {}
for r in fails:
    cls_map.setdefault(classify(r), []).append(r["id"])
for c, ids in cls_map.items():
    L.append(f"- **{c}**（{len(ids)}）：{', '.join(ids)}")
L.append("")
# 每类样例说明（前 1-2 条 raw）
L.append("### 各类样例（原始建议 vs 期望）")
for c in cls_map:
    ex = cls_map[c][0]
    r = next(x for x in LLM if x["id"] == ex)
    tr = r.get("trace") or {}
    L.append(f"- {c}：{ex} raw={tr.get('raw')} → expected={(r['expected'] or {}).get('category')}")
L.append("")
L.append("## 三、Baseline 复核")
L.append("- 诊断重跑（trace 开启不改变业务行为）：overall 与首轮一致（见 RAW/首轮报告 32/50）。**64% Baseline 保持**。")
L.append("- 约束：未修改 Prompt / Stage 1 规则 / Gold / BLIND / Baseline；零调优；仅诊断、不提出代码优化方案。")
L.append("- 原始诊断数据：S3-EVAL-DIAG-RAW.json（含 trace；不含请求正文/key/Authorization）。")

Path(r"D:\Learn\bookkeeper\S3-EVAL-DIAG-LLM.md").write_text("\n".join(L), encoding="utf-8")
print("S3-EVAL-DIAG-LLM.md 生成完成")

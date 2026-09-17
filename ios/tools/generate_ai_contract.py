#!/usr/bin/env python3
"""从服务端真实源码导出 **仅供测试校验** 的 AI 契约快照（只读产物，不是业务真源）。

为什么：Swift 侧不应去解析 Python 源码（易错且脆）。这里用 Python AST 精确取字面量，
输出 JSON 夹具；Swift 测试只做"内容相等"断言。真源始终是服务端代码本身。

用法：python ios/tools/generate_ai_contract.py   （CI 里可加 --check 做漂移校验）
"""

from __future__ import annotations

import ast
import io
import json
import pathlib
import sys

REPO = pathlib.Path(__file__).resolve().parents[2]
OUT = REPO / "ios/BookkeeperCore/Tests/BookkeeperCoreTests/Fixtures/ai_contract.json"


def literal(path: str, name: str):
    source = io.open(REPO / path, encoding="utf-8").read()
    for node in ast.parse(source).body:
        target = None
        if isinstance(node, ast.Assign) and node.targets:
            target = getattr(node.targets[0], "id", None)
        elif isinstance(node, ast.AnnAssign):
            target = getattr(node.target, "id", None)
        if target == name:
            return ast.literal_eval(node.value)
    raise SystemExit(f"未找到常量 {name}（{path}）")


def find_seed_categories():
    for path in ("app/services/category.py", "app/services/seed.py", "app/seed.py", "app/models.py"):
        file = REPO / path
        if not file.exists():
            continue
        source = io.open(file, encoding="utf-8").read()
        if "SEED_CATEGORIES =" not in source:
            continue
        for node in ast.parse(source).body:
            target = getattr(node.targets[0], "id", None) if isinstance(node, ast.Assign) and node.targets else None
            if target == "SEED_CATEGORIES":
                return path, ast.literal_eval(node.value)
    return None, None


def build() -> dict:
    contract = {
        "_meta": {
            "note": "由 ios/tools/generate_ai_contract.py 从服务端源码导出，仅供测试校验；不是业务真源。",
            "sources": ["app/services/llm.py", "app/services/gateway.py"],
        },
        "system_template": literal("app/services/llm.py", "_SYSTEM_TEMPLATE"),
        "scope_hint": literal("app/services/llm.py", "_SCOPE_HINT"),
        "income_hints": list(literal("app/services/llm.py", "_INCOME_HINT")),
        "budget_advice_template": literal("app/services/llm.py", "_BUDGET_ADVICE_TEMPLATE"),
        "ask_intent_template": literal("app/services/llm.py", "_ASK_INTENT_TEMPLATE"),
        "error_status": literal("app/services/gateway.py", "_ERROR_STATUS"),
    }
    path, seed = find_seed_categories()
    if seed is not None:
        contract["_meta"]["seed_source"] = path
        for kind in ("expense", "income"):
            parts = []
            for top_name, top_kind, *_rest in seed:
                if top_kind != kind:
                    continue
                leaves = _rest[-1]
                parts.extend(f"{top_name}·{leaf}" for leaf in leaves)
            contract[f"{kind}_scope"] = "、".join(parts)
    return contract


def main() -> int:
    contract = build()
    text = json.dumps(contract, ensure_ascii=False, indent=1, sort_keys=True) + "\n"
    if "--check" in sys.argv:
        current = OUT.read_text(encoding="utf-8") if OUT.exists() else ""
        if current != text:
            print("AI 契约快照已过期：请运行 python ios/tools/generate_ai_contract.py")
            return 1
        print("AI 契约快照与服务端源码一致")
        return 0
    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_text(text, encoding="utf-8", newline="\n")
    print("已生成", OUT.relative_to(REPO))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

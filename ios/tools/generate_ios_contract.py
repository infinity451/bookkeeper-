#!/usr/bin/env python3
"""从**冻结源**生成 iOS 侧类目树，并双向校验 Web 与 Android 口径一致。

为什么用生成而不是手抄：
- 类目树是跨端契约（16 一级 + 75 二级 = 91 节点），手抄必错；
- 冻结源有两份等价实现：Web `app/services/category.py`（口径基准）与
  Android `CategorySeed.kt`（已验证与 Web 一致）；
- 本脚本**只读**这两份文件，交叉校验后产出 Swift 种子与测试用 fixture；
  任何不一致会直接失败（不静默取其一）。

输出（均为生成物，禁止手改）：
- ios/BookkeeperCore/Sources/BookkeeperCore/Categories.generated.swift
- ios/BookkeeperCore/Tests/BookkeeperCoreTests/Fixtures/category_tree_frozen.json

用法：python ios/tools/generate_ios_contract.py [--check]
  --check 只校验不写文件（CI/本地预检用）
"""

from __future__ import annotations

import argparse
import ast
import hashlib
import json
import re
import sys
from pathlib import Path

REPO = Path(__file__).resolve().parents[2]
WEB_CATEGORY = REPO / "app" / "services" / "category.py"
ANDROID_SEED = (
    REPO
    / "android"
    / "app"
    / "src"
    / "main"
    / "java"
    / "com"
    / "bookkeeper"
    / "app"
    / "core"
    / "category"
    / "CategorySeed.kt"
)
SWIFT_OUT = REPO / "ios" / "BookkeeperCore" / "Sources" / "BookkeeperCore" / "Categories.generated.swift"
FIXTURE_OUT = (
    REPO
    / "ios"
    / "BookkeeperCore"
    / "Tests"
    / "BookkeeperCoreTests"
    / "Fixtures"
    / "category_tree_frozen.json"
)


def sha256_bytes(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def sha256_normalized(path: Path) -> str:
    """行尾无关的哈希（CRLF→LF 后计算）。

    为什么必须归一化：Windows 工作树与 macOS/Linux CI 克隆的行尾可能不同，若直接对原始字节取哈希，
    同一份冻结源在两个平台会得出不同值，导致 iOS 生成物在 CI 上被判"过期"。
    """
    return sha256_bytes(path.read_bytes().replace(b"\r\n", b"\n"))


def parse_web_tree() -> list[dict]:
    """从 category.py 的 SEED_CATEGORIES 字面量构建树（不改其内容）。"""
    source = WEB_CATEGORY.read_text(encoding="utf-8")
    tree = ast.parse(source)
    seed_node = None
    for node in tree.body:
        if isinstance(node, ast.Assign) and any(
            isinstance(t, ast.Name) and t.id == "SEED_CATEGORIES" for t in node.targets
        ):
            seed_node = node.value
            break
    if seed_node is None:
        raise SystemExit("未在 category.py 找到 SEED_CATEGORIES")
    raw = ast.literal_eval(seed_node)

    system_leaves = {("其他", "其他"), ("其他收入", "其他")}
    tops: list[dict] = []
    for top_index, (top_name, kind, top_system, leaves) in enumerate(raw):
        tops.append(
            {
                "name": top_name,
                "kind": kind,
                "isSystem": bool(top_system),
                "sortOrder": top_index,
                "leaves": [
                    {
                        "name": leaf_name,
                        "kind": kind,
                        "isSystem": (top_name, leaf_name) in system_leaves,
                        "sortOrder": leaf_index,
                    }
                    for leaf_index, leaf_name in enumerate(leaves)
                ],
            }
        )
    return tops


TOP_RE = re.compile(
    r'SeedTop\(\s*"([^"]+)"\s*,\s*CategoryKind\.(EXPENSE|INCOME)\s*,\s*(true|false)\s*,\s*listOf\(',
    re.S,
)
LEAF_RE = re.compile(r'SeedLeaf\(\s*"([^"]+)"\s*(?:,\s*true\s*)?\)')


def parse_android_tree() -> list[dict]:
    """从 CategorySeed.kt 解析同一棵树（用于交叉校验）。"""
    source = ANDROID_SEED.read_text(encoding="utf-8")
    matches = list(TOP_RE.finditer(source))
    if not matches:
        raise SystemExit("未在 CategorySeed.kt 找到 SeedTop")
    tops: list[dict] = []
    for index, match in enumerate(matches):
        end = matches[index + 1].start() if index + 1 < len(matches) else len(source)
        block = source[match.end() : end]
        leaves: list[dict] = []
        for leaf_index, leaf in enumerate(LEAF_RE.finditer(block)):
            leaves.append(
                {
                    "name": leaf.group(1),
                    "kind": match.group(2).lower(),
                    "isSystem": leaf.group(0).rstrip(")").rstrip().endswith("true"),
                    "sortOrder": leaf_index,
                }
            )
        tops.append(
            {
                "name": match.group(1),
                "kind": match.group(2).lower(),
                "isSystem": match.group(3) == "true",
                "sortOrder": index,
                "leaves": leaves,
            }
        )
    return tops


def canonical(tops: list[dict]) -> list[tuple]:
    """用于比较与断言的规范化形式（含 kind / isSystem / 顺序）。"""
    return [
        (
            top["name"],
            top["kind"],
            top["isSystem"],
            top["sortOrder"],
            tuple(
                (leaf["name"], leaf["kind"], leaf["isSystem"], leaf["sortOrder"])
                for leaf in top["leaves"]
            ),
        )
        for top in tops
    ]


def swift_string(value: str) -> str:
    return '"' + value.replace("\\", "\\\\").replace('"', '\\"') + '"'


def render_swift(tops: list[dict], source_sha_web: str, source_sha_android: str) -> str:
    lines: list[str] = []
    lines.append("// 本文件由 ios/tools/generate_ios_contract.py 生成，禁止手改。")
    lines.append("// 口径来源（只读）：app/services/category.py（Web 基准，与 Android CategorySeed.kt 交叉校验一致）")
    lines.append(f"//   category.py     sha256 = {source_sha_web}")
    lines.append(f"//   CategorySeed.kt sha256 = {source_sha_android}")
    lines.append("")
    lines.append("import Foundation")
    lines.append("")
    lines.append("/// 预置两级类目树（16 一级 + 75 二级 = 91 节点，与冻结实现逐项一致）。")
    lines.append("public enum CategorySeed {")
    lines.append("")
    lines.append("    public struct Leaf: Sendable, Equatable {")
    lines.append("        public let name: String")
    lines.append("        public let isSystem: Bool")
    lines.append("        public init(name: String, isSystem: Bool) {")
    lines.append("            self.name = name")
    lines.append("            self.isSystem = isSystem")
    lines.append("        }")
    lines.append("    }")
    lines.append("")
    lines.append("    public struct Top: Sendable, Equatable {")
    lines.append("        public let name: String")
    lines.append("        public let kind: CategoryKind")
    lines.append("        public let isSystem: Bool")
    lines.append("        public let leaves: [Leaf]")
    lines.append("        public init(name: String, kind: CategoryKind, isSystem: Bool, leaves: [Leaf]) {")
    lines.append("            self.name = name")
    lines.append("            self.kind = kind")
    lines.append("            self.isSystem = isSystem")
    lines.append("            self.leaves = leaves")
    lines.append("        }")
    lines.append("    }")
    lines.append("")
    lines.append("    /// 顺序即 sort_order（一级按本数组下标、二级按各自 leaves 下标）。")
    lines.append("    public static let tops: [Top] = [")
    for top in tops:
        lines.append(
            "        Top(name: %s, kind: .%s, isSystem: %s, leaves: ["
            % (swift_string(top["name"]), top["kind"], "true" if top["isSystem"] else "false")
        )
        for leaf in top["leaves"]:
            lines.append(
                "            Leaf(name: %s, isSystem: %s),"
                % (swift_string(leaf["name"]), "true" if leaf["isSystem"] else "false")
            )
        lines.append("        ]),")
    lines.append("    ]")
    lines.append("")
    lines.append("    /// 节点总数（一级 + 二级），用于自检与跨端断言。")
    lines.append("    public static var nodeCount: Int { tops.count + tops.reduce(0) { $0 + $1.leaves.count } }")
    lines.append("}")
    lines.append("")
    return "\n".join(lines)


def render_fixture(tops: list[dict], source_sha_web: str, source_sha_android: str) -> str:
    payload = {
        "provenance": {
            "generator": "ios/tools/generate_ios_contract.py",
            "web_source": "app/services/category.py",
            "web_source_sha256": source_sha_web,
            "android_source": "android/app/src/main/java/com/bookkeeper/app/core/category/CategorySeed.kt",
            "android_source_sha256": source_sha_android,
            "note": "两侧口径交叉校验一致后生成；iOS 侧断言自己的种子与本 fixture 完全相等。",
        },
        "tops": tops,
        "counts": {
            "tops": len(tops),
            "leaves": sum(len(top["leaves"]) for top in tops),
            "nodes": len(tops) + sum(len(top["leaves"]) for top in tops),
        },
    }
    return json.dumps(payload, ensure_ascii=False, indent=2, sort_keys=False) + "\n"


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--check", action="store_true", help="只校验，不写文件")
    args = parser.parse_args()

    web_tops = parse_web_tree()
    android_tops = parse_android_tree()

    if canonical(web_tops) != canonical(android_tops):
        print("FAIL: Web 与 Android 类目树不一致（不接受静默取其一）", file=sys.stderr)
        for index, (web_top, android_top) in enumerate(zip(web_tops, android_tops)):
            if canonical([web_top]) != canonical([android_top]):
                print(f"  - 第 {index} 个一级不一致: web={web_top['name']} android={android_top['name']}", file=sys.stderr)
        return 2

    counts = {
        "tops": len(web_tops),
        "leaves": sum(len(top["leaves"]) for top in web_tops),
    }
    counts["nodes"] = counts["tops"] + counts["leaves"]
    if counts != {"tops": 16, "leaves": 75, "nodes": 91}:
        print(f"FAIL: 类目树数量与冻结口径不符（期望 16/75/91，实际 {counts}）", file=sys.stderr)
        return 3

    # 溯源哈希一律使用"行尾归一化"形式，保证 Windows/macOS 生成结果一致（--check 在两端都能通过）。
    sha_web = sha256_normalized(WEB_CATEGORY)
    sha_android = sha256_normalized(ANDROID_SEED)
    swift_text = render_swift(web_tops, sha_web, sha_android)
    fixture_text = render_fixture(web_tops, sha_web, sha_android)

    if args.check:
        ok = True
        for path, expected in ((SWIFT_OUT, swift_text), (FIXTURE_OUT, fixture_text)):
            if not path.exists() or path.read_text(encoding="utf-8") != expected:
                print(f"FAIL: 生成物过期或缺失：{path.relative_to(REPO)}", file=sys.stderr)
                ok = False
        print("OK: 类目树 16/75/91，生成物与冻结源一致" if ok else "生成物需要重新生成")
        return 0 if ok else 4

    SWIFT_OUT.parent.mkdir(parents=True, exist_ok=True)
    FIXTURE_OUT.parent.mkdir(parents=True, exist_ok=True)
    SWIFT_OUT.write_text(swift_text, encoding="utf-8", newline="\n")
    FIXTURE_OUT.write_text(fixture_text, encoding="utf-8", newline="\n")
    print(
        "生成完成：%s / %s（16 一级 + 75 二级 = 91）"
        % (SWIFT_OUT.relative_to(REPO), FIXTURE_OUT.relative_to(REPO))
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

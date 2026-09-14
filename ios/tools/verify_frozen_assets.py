#!/usr/bin/env python3
"""校验冻结材料零改动（Stage 1-5 冻结源 + 跨端金标 + 规则资产）。

哈希基线以 `STAGE6-CROSSEND-VALIDATION-BOUNDARY.md` 中已固化的表格为准（只读解析，不修改文档）。
iOS 侧任何阶段开跑前/收口前都应执行本脚本；CI（Codemagic macOS）也会执行。

两类冻结输入（判定规则不同，**不得混同**）：
1. **入库的冻结资产**（`app/services/*.py`、金标、`builtin_rules.json`、评审/基线文档等）：
   必须存在且哈希一致 —— 缺失或改动都是**失败**；
2. **本地只读输入**（`testdata/`、`samples/`，按 IOS-TASKBOOK §6.3 已 gitignored、不得入库）：
   在 CI 克隆里**本来就不存在**，此时记为 SKIP（不是失败）；若本地存在则同样要求哈希一致。

用法：python ios/tools/verify_frozen_assets.py
退出码：0 = 入库资产全部一致（本地输入可 SKIP）；1 = 有不一致或入库资产缺失（打印明细）
"""

from __future__ import annotations

import hashlib
import re
import sys
from pathlib import Path

REPO = Path(__file__).resolve().parents[2]
BOUNDARY_DOC = REPO / "STAGE6-CROSSEND-VALIDATION-BOUNDARY.md"

# 已 gitignored、只在本地存在的只读输入（IOS-TASKBOOK §6.3 明确"不得入库"）。
LOCAL_ONLY_PREFIXES = ("testdata/", "samples/")

PATH_IN_ROW_RE = re.compile(r"^`([^`]+)`")
HASH_IN_CELL_RE = re.compile(r"`([0-9a-fA-F]{64})`")
INLINE_RE = re.compile(r"`([^`]+)`：SHA-256\s*\n?\s*`([0-9A-Fa-f]{64})`")


def sha256_file(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as handle:
        for chunk in iter(lambda: handle.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def collect_expectations() -> list[tuple[str, str]]:
    """返回 [(路径或 glob 模式, 期望哈希)]；批次行按"逐文件哈希拼接后再哈希"处理。"""
    text = BOUNDARY_DOC.read_text(encoding="utf-8")
    expectations: list[tuple[str, str]] = []
    for raw_line in text.splitlines():
        line = raw_line.strip()
        if not line.startswith("|"):
            continue
        cells = [cell.strip() for cell in line.strip("|").split("|")]
        if len(cells) < 2:
            continue
        path_match = PATH_IN_ROW_RE.match(cells[0])
        hash_match = HASH_IN_CELL_RE.search(cells[-1])
        if path_match and hash_match:
            expectations.append((path_match.group(1), hash_match.group(1).lower()))
    for match in INLINE_RE.finditer(text):
        expectations.append((match.group(1), match.group(2).lower()))
    # 去重（同一文件可能在多处出现）：保留首次出现的期望值
    seen: set[str] = set()
    unique: list[tuple[str, str]] = []
    for item in expectations:
        if item[0] not in seen:
            seen.add(item[0])
            unique.append(item)
    return unique


def verify_glob(pattern: str, expected: str) -> tuple[bool, str]:
    """按冻结文档口径：文件按名称排序 → 逐文件 sha256 → 十六进制拼接 → 再 sha256。"""
    files = sorted(REPO.glob(pattern))
    if not files:
        return False, f"缺失：{pattern}（0 个文件）"
    joined = "".join(sha256_file(path) for path in files)
    actual = hashlib.sha256(joined.encode("utf-8")).hexdigest()
    return (actual == expected), f"{len(files)} 个文件 → {actual}"


def main() -> int:
    expectations = collect_expectations()
    if not expectations:
        print("FAIL: 未能从边界文档解析出任何哈希基线", file=sys.stderr)
        return 1

    failures: list[str] = []
    checked = 0
    skipped: list[str] = []
    for pattern, expected in expectations:
        is_local_only = pattern.startswith(LOCAL_ONLY_PREFIXES)
        if "*" in pattern:
            if is_local_only and not list(REPO.glob(pattern)):
                skipped.append(pattern)
                continue
            ok, detail = verify_glob(pattern, expected)
            if not ok:
                failures.append(f"{pattern}: {detail}（期望 {expected}）")
            else:
                checked += 1
            continue
        path = REPO / pattern
        if not path.exists():
            if is_local_only:
                skipped.append(pattern)
                continue
            failures.append(f"{pattern}: 文件不存在")
            continue
        actual = sha256_file(path)
        if actual != expected:
            failures.append(f"{pattern}: 哈希不一致\n    期望 {expected}\n    实际 {actual}")
        else:
            checked += 1

    print(
        "冻结材料校验：入库资产通过 {0} 项，本地只读输入 SKIP {1} 项，失败 {2} 项".format(
            checked, len(skipped), len(failures)
        )
    )
    for item in skipped:
        print(f"  · SKIP（未入库的本地输入，CI 上属预期缺失）：{item}")
    for item in failures:
        print("  - " + item, file=sys.stderr)
    return 0 if not failures else 1


if __name__ == "__main__":
    raise SystemExit(main())

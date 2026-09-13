#!/usr/bin/env python3
"""校验冻结材料零改动（Stage 1-5 冻结源 + 跨端金标 + 规则资产）。

哈希基线以 `STAGE6-CROSSEND-VALIDATION-BOUNDARY.md` 中已固化的表格为准（只读解析，不修改文档）。
iOS 侧任何阶段开跑前/收口前都应执行本脚本；CI（Codemagic macOS）也会执行。

用法：python ios/tools/verify_frozen_assets.py
退出码：0 = 全部一致；1 = 有不一致或缺失（打印明细）
"""

from __future__ import annotations

import hashlib
import re
import sys
from pathlib import Path

REPO = Path(__file__).resolve().parents[2]
BOUNDARY_DOC = REPO / "STAGE6-CROSSEND-VALIDATION-BOUNDARY.md"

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
    for pattern, expected in expectations:
        if "*" in pattern:
            ok, detail = verify_glob(pattern, expected)
            if not ok:
                failures.append(f"{pattern}: {detail}（期望 {expected}）")
            else:
                checked += 1
            continue
        path = REPO / pattern
        if not path.exists():
            failures.append(f"{pattern}: 文件不存在")
            continue
        actual = sha256_file(path)
        if actual != expected:
            failures.append(f"{pattern}: 哈希不一致\n    期望 {expected}\n    实际 {actual}")
        else:
            checked += 1

    print(f"冻结材料校验：通过 {checked} 项，失败 {len(failures)} 项")
    for item in failures:
        print("  - " + item, file=sys.stderr)
    return 0 if not failures else 1


if __name__ == "__main__":
    raise SystemExit(main())

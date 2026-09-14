#!/usr/bin/env python3
"""校验 iOS 与 Android 的账本 SQLite 结构一致（逐表 / 逐列 / 索引 / 约束 / 版本 / 迁移计划）。

为什么必须做这个校验：iOS-1 要求"schema v4 对齐"。手抄 DDL 极易漂移，本脚本把两侧 DDL **机器比对**，
在 Windows（无 Swift 工具链）与 CI 上都能跑；任何一侧改动而另一侧没跟上，脚本立即失败。

比对口径：
- 语句集合：两侧的 `CREATE TABLE ...` / `CREATE INDEX ...`（SQL 注释与空白归一化、大小写折叠后比较）；
- 逐表列定义：列名 / 类型 / 约束文本按**顺序**比较；
- 索引：按"索引名 → 表名(列)"比较；
- 版本常量与迁移计划：Android `onUpgrade` 的三段区间 vs Swift `migrationSteps`。

用法：python ios/tools/verify_schema_parity.py [--self-test]
  --self-test 额外做失败敏感性检查：临时篡改 Swift DDL（删一列），要求脚本必须报不一致。
退出码：0 = 一致；1 = 不一致（打印明细）
"""

from __future__ import annotations

import argparse
import re
import sys
import tempfile
from pathlib import Path

REPO = Path(__file__).resolve().parents[2]
ANDROID_FILES = [
    REPO / "android/app/src/main/java/com/bookkeeper/app/data/db/LedgerSchema.kt",
    REPO / "android/app/src/main/java/com/bookkeeper/app/data/db/LedgerDatabaseHelper.kt",
]
SWIFT_FILE = REPO / "ios/BookkeeperCore/Sources/BookkeeperCore/LedgerSchema.swift"

TRIPLE_QUOTED = re.compile(r'"""(.*?)"""', re.S)
QUOTED_SQL = re.compile(r'"\s*(CREATE\s+(?:TABLE|INDEX)[^"]*?)"', re.S | re.I)
CREATE_TABLE = re.compile(r"CREATE\s+TABLE\s+(?:IF\s+NOT\s+EXISTS\s+)?([A-Za-z_][A-Za-z0-9_]*)", re.I)
CREATE_INDEX = re.compile(
    r"CREATE\s+INDEX\s+(?:IF\s+NOT\s+EXISTS\s+)?([A-Za-z_][A-Za-z0-9_]*)\s+ON\s+([A-Za-z_][A-Za-z0-9_]*)\s*\(([^)]*)\)",
    re.I,
)


def normalize_sql(sql: str) -> str:
    text = re.sub(r"\s+", " ", sql).strip()
    text = text.rstrip(";").strip()
    return text.casefold()


def extract_statements(text: str) -> list[str]:
    statements: list[str] = []
    for block in TRIPLE_QUOTED.findall(text):
        if re.search(r"CREATE\s+(TABLE|INDEX)", block, re.I):
            statements.append(block)
    for literal in QUOTED_SQL.findall(text):
        statements.append(literal)
    return statements


def parse_columns(create_table_sql: str) -> list[str]:
    """返回按顺序的列定义（去掉表级约束项以外的列名/类型/约束文本已包含在元素里）。"""
    body = create_table_sql[create_table_sql.index("(") + 1 : create_table_sql.rindex(")")]
    parts: list[str] = []
    depth = 0
    current = ""
    for char in body:
        if char == "(":
            depth += 1
        elif char == ")":
            depth -= 1
        if char == "," and depth == 0:
            parts.append(current)
            current = ""
        else:
            current += char
    if current.strip():
        parts.append(current)
    return [re.sub(r"\s+", " ", part).strip().casefold() for part in parts if part.strip()]


def collect(paths: list[Path]) -> dict:
    tables: dict[str, list[str]] = {}
    indexes: dict[str, str] = {}
    for path in paths:
        for statement in extract_statements(path.read_text(encoding="utf-8")):
            table = CREATE_TABLE.search(statement)
            if table and "CREATE TABLE" in statement.upper():
                tables[table.group(1).casefold()] = parse_columns(statement)
                continue
            index = CREATE_INDEX.search(statement)
            if index:
                columns = re.sub(r"\s+", "", index.group(3)).casefold()
                indexes[index.group(1).casefold()] = f"{index.group(2).casefold()}({columns})"
    return {"tables": tables, "indexes": indexes}


def collect_migrations_android(text: str) -> set[tuple[int, int]]:
    steps = set()
    # Android 写法：`if (oldVersion < N && newVersion >= N)` ⇒ 该步语义是 (N-1 → N)。
    for match in re.finditer(r"oldVersion\s*<\s*(\d+)\s*&&\s*newVersion\s*>=\s*(\d+)", text):
        upper = int(match.group(1))
        lower = int(match.group(2))
        if lower != upper:
            raise SystemExit(f"unexpected android migration guard: <{upper} && >={lower}")
        steps.add((upper - 1, upper))
    return steps


def collect_migrations_swift(text: str) -> set[tuple[int, int]]:
    steps = set()
    for match in re.finditer(r"LedgerMigrationStep\(\s*fromVersion:\s*(\d+)\s*,\s*toVersion:\s*(\d+)", text):
        steps.add((int(match.group(1)), int(match.group(2))))
    return steps


def compare(android: dict, ios: dict, android_migrations: set, ios_migrations: set, android_version: int, ios_version: int) -> list[str]:
    problems: list[str] = []
    if android_version != ios_version:
        problems.append(f"schema 版本不一致：android={android_version} ios={ios_version}")
    if android["tables"] != ios["tables"]:
        for table in sorted(set(android["tables"]) | set(ios["tables"])):
            if table not in ios["tables"]:
                problems.append(f"iOS 缺少表：{table}")
            elif table not in android["tables"]:
                problems.append(f"iOS 多出表：{table}")
            elif android["tables"][table] != ios["tables"][table]:
                problems.append(f"表 {table} 列定义不一致：\n    android={android['tables'][table]}\n    ios    ={ios['tables'][table]}")
    if android["indexes"] != ios["indexes"]:
        for name in sorted(set(android["indexes"]) | set(ios["indexes"])):
            if name not in ios["indexes"]:
                problems.append(f"iOS 缺少索引：{name}")
            elif name not in android["indexes"]:
                problems.append(f"iOS 多出索引：{name}")
            elif android["indexes"][name] != ios["indexes"][name]:
                problems.append(f"索引 {name} 目标不一致：android={android['indexes'][name]} ios={ios['indexes'][name]}")
    if android_migrations != ios_migrations:
        problems.append(f"迁移计划不一致：android={sorted(android_migrations)} ios={sorted(ios_migrations)}")
    return problems


def run(swift_path: Path) -> list[str]:
    android_text = "\n".join(path.read_text(encoding="utf-8") for path in ANDROID_FILES)
    swift_text = swift_path.read_text(encoding="utf-8")

    android = collect(ANDROID_FILES)
    ios = collect([swift_path])
    android_version = int(re.search(r"const val VERSION = (\d+)", android_text).group(1))
    ios_version = int(re.search(r"static let version = (\d+)", swift_text).group(1))
    return compare(
        android,
        ios,
        collect_migrations_android(android_text),
        collect_migrations_swift(swift_text),
        android_version,
        ios_version,
    )


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--self-test", action="store_true", help="额外验证失败敏感性（篡改后必须报不一致）")
    args = parser.parse_args()

    problems = run(SWIFT_FILE)
    if problems:
        print("FAIL: iOS 与 Android schema 不一致", file=sys.stderr)
        for problem in problems:
            print("  - " + problem, file=sys.stderr)
        return 1

    tables = collect([SWIFT_FILE])["tables"]
    columns = sum(len(value) for value in tables.values())
    print(f"schema parity: OK（表 {len(tables)} / 索引 {len(collect([SWIFT_FILE])['indexes'])} / 列定义 {columns} / 版本 {re.search(r'static let version = (\d+)', SWIFT_FILE.read_text(encoding='utf-8')).group(1)}）")

    if args.self_test:
        text = SWIFT_FILE.read_text(encoding="utf-8")
        tampered = text.replace("        remark TEXT,\n", "", 1)
        if tampered == text:
            print("FAIL: self-test 无法构造篡改样本（未找到待删列）", file=sys.stderr)
            return 1
        with tempfile.TemporaryDirectory() as tmp:
            path = Path(tmp) / "LedgerSchema.swift"
            path.write_text(tampered, encoding="utf-8")
            problems = run(path)
        if not problems:
            print("FAIL: self-test 期望报不一致，但脚本判定一致（失败敏感性不足）", file=sys.stderr)
            return 1
        print(f"self-test: OK（删列后按预期报不一致，命中 {len(problems)} 条）")

    return 0


if __name__ == "__main__":
    raise SystemExit(main())

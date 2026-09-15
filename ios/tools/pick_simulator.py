#!/usr/bin/env python3
"""挑选一个可用的 iPhone 模拟器，打印其 UDID（供 CI 的 xcodebuild -destination 使用）。

为什么需要：CI 镜像上可用的模拟器名称会随 Xcode 版本变化（例如 `iPhone 15` 在较新镜像上已不存在），
写死设备名会让 App 步骤在环境变化时莫名失败。这里改为运行时从 `simctl` 里挑最新的可用 iPhone，
并把候选列表打到 stderr，便于日志排查。
"""

from __future__ import annotations

import json
import subprocess
import sys


def main() -> int:
    try:
        raw = subprocess.check_output(["xcrun", "simctl", "list", "devices", "available", "-j"])
    except Exception as error:  # pragma: no cover - 只在 macOS CI 上运行
        print(f"无法读取模拟器列表：{error}", file=sys.stderr)
        return 1

    data = json.loads(raw)
    candidates: list[tuple[str, str, str]] = []
    for runtime in sorted(data.get("devices", {}), reverse=True):
        for device in data["devices"][runtime]:
            if device.get("isAvailable") and device.get("name", "").startswith("iPhone"):
                candidates.append((runtime, device["name"], device["udid"]))

    if not candidates:
        print("没有可用的 iPhone 模拟器", file=sys.stderr)
        return 1

    print("候选 iPhone 模拟器（运行时 / 名称 / UDID）：", file=sys.stderr)
    for runtime, name, udid in candidates[:10]:
        print(f"  - {runtime} / {name} / {udid}", file=sys.stderr)

    runtime, name, udid = candidates[0]
    print(f"选中：{runtime} / {name}", file=sys.stderr)
    print(udid)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

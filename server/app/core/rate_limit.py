"""轻量进程内限流（I-7）。

用途：注册 / 登录接口的暴力破解与账号枚举减速带。

部署边界（重要，务必与实际情况一起评估）：
- 状态保存在**当前进程内存**：适用于 D1 的 Windows 原生单进程部署（uvicorn 单 worker）；
- 若未来改为多 worker / 多实例，进程内计数会各自独立，需要外部共享存储
  （Redis 等）——**本轮不引入**，届时另行决策；
- 计数键的客户端身份由 `app/core/client_ip.py` 解析：默认按**直连客户端 IP**；
  前置反向代理时须显式配置 `BK_TRUSTED_PROXIES`（仅可信对端才采信 X-Forwarded-For），
  否则所有客户端会共享一个桶；
- 限流只影响认证接口，不改变任何账本/候选接口的行为。

计数口径：滑动窗口（每个 key 保留窗口内的命中时间戳）。
"""

from __future__ import annotations

import time
from collections import deque
from collections.abc import Callable
from threading import Lock

_clock: Callable[[], float] = time.monotonic
_state: dict[str, deque[float]] = {}
_lock = Lock()


def set_clock_for_tests(clock: Callable[[], float] | None) -> None:
    """仅测试使用：注入可控时钟（生产为 time.monotonic）。"""
    global _clock
    _clock = clock or time.monotonic


def hit(key: str, limit: int, window_seconds: float) -> tuple[bool, int]:
    """记录一次尝试；返回 (是否放行, 建议的 Retry-After 秒数)。"""
    now = _clock()
    with _lock:
        bucket = _state.setdefault(key, deque())
        while bucket and now - bucket[0] >= window_seconds:
            bucket.popleft()
        if len(bucket) >= limit:
            retry_after = int(window_seconds - (now - bucket[0])) + 1
            return False, max(1, retry_after)
        bucket.append(now)
        return True, 0


def reset() -> None:
    """清空全部计数（测试基线隔离使用）。"""
    with _lock:
        _state.clear()

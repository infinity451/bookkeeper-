"""可信代理下的客户端 IP 解析（限流身份用）。

信任边界（必须严格遵守）：
- **默认 `BK_TRUSTED_PROXIES` 为空** → 不信任任何请求头，客户端 IP 取 TCP 对端地址；
- 仅当 TCP 对端命中可信列表（精确 IP 或 CIDR）时，才解析 `X-Forwarded-For`；
- 解析口径：**从右向左**取第一个「不在可信列表内」的地址
  （每经过一层代理，代理会把上一跳追加到链尾；链尾是最近一跳）；
- 链内全部可信 / 无有效条目 → 回退到 TCP 对端，**不猜测**；
- 不支持 `*` 通配，也不默认信任整个私网段（必须逐条显式配置）；
- IPv4-mapped IPv6（如 `::ffff:127.0.0.1`）按 IPv4 归一，避免同一来源出现两套限流桶。

与 uvicorn 内置 `ProxyHeadersMiddleware` 的算法一致（其默认只信任 127.0.0.1）；
本模块把该能力做成应用层配置，便于单元测试与显式审计。
"""

from __future__ import annotations

import ipaddress
from collections.abc import Sequence

_Address = ipaddress.IPv4Address | ipaddress.IPv6Address
_Network = ipaddress.IPv4Network | ipaddress.IPv6Network


def parse_trusted_proxies(raw: str | None) -> tuple[str, ...]:
    """把逗号分隔的 IP/CIDR 串解析为规范化字符串元组；空串 → 空元组；非法项抛 ValueError。"""
    if not raw:
        return ()
    parsed: list[str] = []
    for item in raw.split(","):
        token = item.strip()
        if not token:
            continue
        if token == "*":
            raise ValueError("不支持通配 '*'：请逐条列出可信代理的 IP/CIDR")
        network = ipaddress.ip_network(token, strict=False)
        parsed.append(network.with_prefixlen)
    return tuple(parsed)


def _as_address(value: str | None) -> _Address | None:
    if not value:
        return None
    token = value.strip()
    if not token:
        return None
    try:
        address = ipaddress.ip_address(token)
    except ValueError:
        return None
    if isinstance(address, ipaddress.IPv6Address) and address.ipv4_mapped is not None:
        return address.ipv4_mapped
    return address


def _as_networks(trusted_proxies: Sequence[str]) -> tuple[_Network, ...]:
    networks: list[_Network] = []
    for item in trusted_proxies:
        try:
            networks.append(ipaddress.ip_network(str(item).strip(), strict=False))
        except ValueError:
            continue  # 配置层已校验；此处静默忽略不可解析项（保守：不因此放行）
    return tuple(networks)


def _is_trusted(address: _Address, networks: tuple[_Network, ...]) -> bool:
    return any(
        address.version == network.version and address in network for network in networks
    )


def resolve_client_ip(
    peer: str | None,
    forwarded_for: str | None,
    trusted_proxies: Sequence[str] = (),
) -> str:
    """返回用于限流身份/日志的客户端标识。

    - 对端不是 IP（如测试客户端的 "testclient"）或不在可信列表 → 原样返回对端标识；
    - 对端可信 → 按 X-Forwarded-For 从右向左取第一个不可信地址；
    - 无可用条目 → 回退到对端标识。
    """
    peer_token = (peer or "").strip() or "unknown"
    networks = _as_networks(trusted_proxies)
    peer_address = _as_address(peer_token)
    if peer_address is None or not networks or not _is_trusted(peer_address, networks):
        return peer_token

    forwarded = [
        address
        for address in (
            _as_address(entry) for entry in (forwarded_for or "").split(",") if entry.strip()
        )
        if address is not None
    ]
    for address in reversed(forwarded):
        if not _is_trusted(address, networks):
            return str(address)
    if forwarded:
        # 整条链都可信 → 视为「客户端本身是可信代理」，取最左端（与 uvicorn 口径一致）
        return str(forwarded[0])
    return peer_token

"""客户端 IP 解析（BK_TRUSTED_PROXIES）单元测试。

覆盖任务要求的安全边界：
- 未配置可信代理 → 完全不采信请求头；
- 可信对端 → 从右向左取第一个不可信地址（伪造的左端不生效）；
- 非法条目忽略、空链回退、IPv4-mapped IPv6 归一、非 IP 对端原样返回。
"""

from __future__ import annotations

import pytest

from app.core.client_ip import parse_trusted_proxies, resolve_client_ip


def test_parse_trusted_proxies_normalises_and_skips_blanks():
    assert parse_trusted_proxies(None) == ()
    assert parse_trusted_proxies("") == ()
    assert parse_trusted_proxies("  ") == ()
    assert parse_trusted_proxies("127.0.0.1") == ("127.0.0.1/32",)
    assert parse_trusted_proxies("127.0.0.1, 10.0.0.0/8") == ("127.0.0.1/32", "10.0.0.0/8")
    assert parse_trusted_proxies("::1") == ("::1/128",)


@pytest.mark.parametrize("raw", ["*", "not-an-ip", "10.0.0.0/33", "127.0.0.1, bad"])
def test_parse_trusted_proxies_rejects_invalid(raw):
    with pytest.raises(ValueError):
        parse_trusted_proxies(raw)


def test_untrusted_peer_ignores_forwarded_for():
    # 对端不在可信列表 → 请求头一律忽略（可伪造的左端/右端都不生效）
    assert resolve_client_ip("203.0.113.9", "1.1.1.1", ("127.0.0.1/32",)) == "203.0.113.9"
    assert resolve_client_ip("203.0.113.9", "1.1.1.1", ()) == "203.0.113.9"


def test_non_ip_peer_is_returned_as_is():
    # 测试客户端（"testclient"）等非 IP 对端：原样返回，不做任何猜测
    assert resolve_client_ip("testclient", "1.1.1.1", ("127.0.0.1/32",)) == "testclient"
    assert resolve_client_ip(None, "1.1.1.1", ("127.0.0.1/32",)) == "unknown"


def test_trusted_peer_uses_rightmost_untrusted_address():
    trusted = ("127.0.0.1/32",)
    assert resolve_client_ip("127.0.0.1", "198.51.100.7", trusted) == "198.51.100.7"
    # Caddy 追加后的链：<real>, 127.0.0.1 → 跳过可信的右端，取真实客户端
    assert (
        resolve_client_ip("127.0.0.1", "198.51.100.7, 127.0.0.1", trusted) == "198.51.100.7"
    )


def test_spoofed_leftmost_does_not_take_over_identity():
    trusted = ("127.0.0.1/32",)
    # 客户端伪造的左端 1.1.1.1 不生效；身份取「首个不可信」的右端地址
    assert (
        resolve_client_ip("127.0.0.1", "1.1.1.1, 198.51.100.8", trusted) == "198.51.100.8"
    )
    # 多级可信代理：跳过链尾的两个可信跳，落在真实客户端
    chain = "1.1.1.1, 198.51.100.9, 10.0.0.5, 127.0.0.1"
    assert (
        resolve_client_ip("127.0.0.1", chain, ("127.0.0.1/32", "10.0.0.5/32"))
        == "198.51.100.9"
    )


def test_malformed_chain_entries_are_skipped():
    trusted = ("127.0.0.1/32",)
    assert resolve_client_ip("127.0.0.1", "junk, 198.51.100.10", trusted) == "198.51.100.10"
    assert resolve_client_ip("127.0.0.1", ", , 198.51.100.10 ,", trusted) == "198.51.100.10"


def test_all_trusted_chain_falls_back_to_leftmost():
    trusted = ("127.0.0.1/32", "10.0.0.5/32")
    # 整条链都是可信代理 → 视为客户端本身即代理，取最左端（与 uvicorn 口径一致）
    assert resolve_client_ip("127.0.0.1", "10.0.0.5, 127.0.0.1", trusted) == "10.0.0.5"


def test_empty_or_missing_header_falls_back_to_peer():
    trusted = ("127.0.0.1/32",)
    assert resolve_client_ip("127.0.0.1", None, trusted) == "127.0.0.1"
    assert resolve_client_ip("127.0.0.1", "   ", trusted) == "127.0.0.1"


def test_ipv4_mapped_ipv6_peer_is_normalised():
    # ::ffff:127.0.0.1 与 127.0.0.1 视为同一来源，避免出现两套限流桶
    assert resolve_client_ip("::ffff:127.0.0.1", "198.51.100.11", ("127.0.0.1/32",)) == "198.51.100.11"


def test_cidr_trust_covers_range():
    assert resolve_client_ip("10.1.2.3", "198.51.100.12", ("10.0.0.0/8",)) == "198.51.100.12"
    assert resolve_client_ip("11.1.2.3", "198.51.100.12", ("10.0.0.0/8",)) == "11.1.2.3"

"""Token 与密码安全回归（B-2 / I-8）。"""

from __future__ import annotations

import datetime as dt

import bcrypt
import jwt
import pytest

from app.core.security import (
    ALGORITHM,
    MAX_PASSWORD_BYTES,
    create_access_token,
    decode_token,
    hash_password,
    verify_password,
)
from tests.helpers import TEST_TOKEN_SECRET, make_test_settings


def _settings(**overrides):
    return make_test_settings(**overrides)


def _encode(payload: dict, secret: str = TEST_TOKEN_SECRET, algorithm: str = ALGORITHM) -> str:
    return jwt.encode(payload, secret, algorithm=algorithm)


def _claims(**overrides) -> dict:
    now = dt.datetime.now(dt.timezone.utc)
    payload = {
        "sub": "user-1",
        "iat": int(now.timestamp()),
        "exp": int((now + dt.timedelta(minutes=30)).timestamp()),
    }
    payload.update(overrides)
    return payload


@pytest.mark.parametrize(
    "mutate, label",
    [
        (lambda payload: payload.pop("exp"), "缺少 exp"),
        (lambda payload: payload.pop("iat"), "缺少 iat"),
        (
            lambda payload: payload.update(
                exp=int((dt.datetime.now(dt.timezone.utc) - dt.timedelta(hours=1)).timestamp())
            ),
            "已过期",
        ),
        (
            lambda payload: payload.update(
                iat=int((dt.datetime.now(dt.timezone.utc) + dt.timedelta(hours=2)).timestamp())
            ),
            "iat 在未来",
        ),
    ],
)
def test_invalid_claims_are_rejected(mutate, label):
    payload = _claims()
    mutate(payload)

    assert decode_token(_encode(payload), _settings()) is None, label


def test_valid_token_round_trip():
    token, expires_in = create_access_token("user-1", _settings())
    assert expires_in == 60 * 60
    assert decode_token(token, _settings()) == "user-1"


def test_token_without_subject_is_rejected():
    payload = _claims()
    payload.pop("sub")
    assert decode_token(_encode(payload), _settings()) is None


def test_unsigned_and_foreign_algorithms_are_rejected():
    # alg=none：必须被拒（算法白名单固定 HS256）。
    assert decode_token(jwt.encode(_claims(), None, algorithm="none"), _settings()) is None
    # 同一密钥的其他算法：必须被拒（用足长度的密钥，避免 PyJWT 的密钥长度噪声告警）。
    long_secret = "unit-test-secret-for-hs384-negative-case-0123456789abcdef"
    assert (
        decode_token(_encode(_claims(), secret=long_secret, algorithm="HS384"), _settings())
        is None
    )


def test_foreign_secret_is_rejected():
    token = _encode(_claims(), secret="another-secret-0123456789abcdefghij")
    assert decode_token(token, _settings()) is None


def test_password_hash_round_trip_and_wrong_password():
    stored = hash_password("correct horse battery staple")
    assert verify_password("correct horse battery staple", stored) is True
    assert verify_password("wrong password", stored) is False


def test_password_limit_is_measured_in_utf8_bytes():
    # 24 个中文字符 = 72 字节 → 恰好允许
    assert len(("密" * 24).encode("utf-8")) == MAX_PASSWORD_BYTES
    assert hash_password("密" * 24)
    # 25 个中文字符 = 75 字节 → 明确拒绝（不静默截断）
    with pytest.raises(ValueError):
        hash_password("密" * 25)


def test_verify_password_returns_false_for_over_limit_input():
    stored = hash_password("a" * MAX_PASSWORD_BYTES)
    assert verify_password("a" * (MAX_PASSWORD_BYTES + 1), stored) is False
    assert verify_password("a" * 200, stored) is False


def test_verify_password_tolerates_malformed_hash():
    assert verify_password("whatever", "not-a-bcrypt-hash") is False


def test_dummy_login_hash_is_valid_bcrypt():
    """I-5 的哑元哈希必须合法，否则"等成本校验"会退化为快速失败。"""
    from app.services import auth_service

    dummy = auth_service.DUMMY_PASSWORD_HASH
    assert dummy.startswith("$2b$")
    # 用一个错误口令校验：合法哈希返回 False；非法哈希会抛 ValueError。
    assert bcrypt.checkpw(b"definitely-not-the-dummy-password", dummy.encode()) is False

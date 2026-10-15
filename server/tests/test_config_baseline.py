"""配置基线与 .env 加载（B-2 口径 A / I-3）。"""

from __future__ import annotations

import pytest

from app.core import config
from app.core.config import (
    DEFAULT_DEV_TOKEN_SECRET,
    ConfigurationError,
    load_settings,
)

STRONG_SECRET = "unit-test-production-secret-0123456789abcdef"
PG_URL = "postgresql+psycopg://bk_app:secret@127.0.0.1:5432/bookkeeper"

ENV_NAMES = (
    "BK_ENV",
    "BK_DATABASE_URL",
    "BK_TOKEN_SECRET",
    "BK_TOKEN_TTL_MINUTES",
    "BK_AUTH_LOGIN_RATE_LIMIT",
    "BK_AUTH_REGISTER_RATE_LIMIT",
    "BK_LOG_DIR",
    "BK_LOG_LEVEL",
)


@pytest.fixture()
def isolated_server_dir(monkeypatch, tmp_path):
    """把 server/ 目录指向临时目录（避免读到仓库真实 .env）并清空 BK_* 环境变量。"""
    monkeypatch.setattr(config, "SERVER_DIR", tmp_path)
    for name in ENV_NAMES:
        monkeypatch.delenv(name, raising=False)
    return tmp_path


def test_dev_defaults_are_allowed(isolated_server_dir):
    settings = load_settings()
    assert settings.is_dev
    assert settings.uses_default_secret
    assert settings.database_url_configured is False
    assert settings.token_secret == DEFAULT_DEV_TOKEN_SECRET
    assert settings.auth_login_rate_limit == config.DEFAULT_AUTH_LOGIN_RATE_LIMIT
    assert settings.auth_register_rate_limit == config.DEFAULT_AUTH_REGISTER_RATE_LIMIT


def test_production_rejects_public_default_secret(isolated_server_dir, monkeypatch):
    monkeypatch.setenv("BK_ENV", "production")
    monkeypatch.setenv("BK_DATABASE_URL", PG_URL)

    with pytest.raises(ConfigurationError) as error:
        load_settings()
    assert "BK_TOKEN_SECRET" in str(error.value)


def test_production_requires_explicit_database_url(isolated_server_dir, monkeypatch):
    monkeypatch.setenv("BK_ENV", "production")
    monkeypatch.setenv("BK_TOKEN_SECRET", STRONG_SECRET)

    with pytest.raises(ConfigurationError) as error:
        load_settings()
    assert "BK_DATABASE_URL" in str(error.value)


def test_production_rejects_short_secret(isolated_server_dir, monkeypatch):
    monkeypatch.setenv("BK_ENV", "production")
    monkeypatch.setenv("BK_DATABASE_URL", PG_URL)
    monkeypatch.setenv("BK_TOKEN_SECRET", "too-short")

    with pytest.raises(ConfigurationError):
        load_settings()


def test_production_accepts_full_baseline(isolated_server_dir, monkeypatch):
    monkeypatch.setenv("BK_ENV", "production")
    monkeypatch.setenv("BK_DATABASE_URL", PG_URL)
    monkeypatch.setenv("BK_TOKEN_SECRET", STRONG_SECRET)

    settings = load_settings()
    assert settings.is_dev is False
    assert settings.uses_default_secret is False
    assert settings.database_url == PG_URL
    assert settings.database_url_configured is True


def test_env_file_is_loaded_when_present(isolated_server_dir):
    (isolated_server_dir / ".env").write_text(
        "# 本机开发配置\n"
        "BK_ENV=production\n"
        f"BK_DATABASE_URL={PG_URL}\n"
        f"BK_TOKEN_SECRET={STRONG_SECRET}\n"
        "BK_LOG_LEVEL=DEBUG\n",
        encoding="utf-8",
    )

    settings = load_settings()
    assert settings.env == "production"
    assert settings.database_url == PG_URL
    assert settings.log_level == "DEBUG"


def test_process_env_wins_over_env_file(isolated_server_dir, monkeypatch):
    (isolated_server_dir / ".env").write_text("BK_LOG_LEVEL=DEBUG\n", encoding="utf-8")
    monkeypatch.setenv("BK_LOG_LEVEL", "WARNING")

    assert load_settings().log_level == "WARNING"


def test_env_file_must_be_utf8(isolated_server_dir):
    (isolated_server_dir / ".env").write_bytes("BK_LOG_LEVEL=信息\n".encode("gbk"))

    with pytest.raises(ConfigurationError) as error:
        load_settings()
    assert "UTF-8" in str(error.value)


def test_env_file_invalid_line_is_reported_not_ignored(isolated_server_dir):
    (isolated_server_dir / ".env").write_text("BK_ENV dev\n", encoding="utf-8")

    with pytest.raises(ConfigurationError) as error:
        load_settings()
    assert "KEY=VALUE" in str(error.value)


def test_relative_sqlite_path_is_anchored_to_server_dir(isolated_server_dir):
    settings = load_settings()
    assert settings.database_url.startswith(
        f"sqlite:///{(isolated_server_dir / 'bookkeeper-dev.db').as_posix()}"
    )


def test_invalid_rate_limit_value_is_reported(isolated_server_dir, monkeypatch):
    monkeypatch.setenv("BK_AUTH_LOGIN_RATE_LIMIT", "abc")

    with pytest.raises(ConfigurationError):
        load_settings()

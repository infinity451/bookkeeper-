"""迁移工具验证（I-12 + B-1）：建表/回滚、列/索引/唯一约束/外键、模型↔迁移一致性、ini 编码。

说明：本机无 PostgreSQL，因此这里验证的是 **SQLite 路径**；
PostgreSQL 上的建表/约束行为由目标 VM 上的 DSH 复核（见整改报告"待 DSH 验证"清单）。
"""

from __future__ import annotations

import configparser
from pathlib import Path

import pytest
from alembic import command
from alembic.autogenerate import compare_metadata
from alembic.config import Config
from alembic.migration import MigrationContext
from sqlalchemy import create_engine, inspect, text
from sqlalchemy.exc import IntegrityError

import app.models  # noqa: F401  # 注册全部模型到 Base.metadata
from app.database.base import Base
from app.database.connection import make_engine

SERVER_DIR = Path(__file__).resolve().parents[1]

BUSINESS_TABLES = {
    "users",
    "login_identities",
    "categories",
    "transactions",
    "candidates",
    "import_tasks",
}

EXPECTED_COLUMNS = {
    "users": {"id", "created_at", "updated_at", "status"},
    "login_identities": {
        "id", "user_id", "type", "identifier", "password_hash", "created_at",
    },
    "categories": {
        "id", "user_id", "parent_id", "name", "kind", "sort_order", "is_system",
        "created_at",
    },
    "candidates": {
        "id", "user_id", "batch_id", "source_type", "identity_key", "identity_level",
        "external_tx_id", "merchant_order_id", "amount_cents", "tx_date", "remark",
        "status", "created_at", "updated_at",
    },
    "import_tasks": {
        "id", "user_id", "type", "status", "source", "created_at", "finished_at",
    },
    "transactions": {
        "id", "user_id", "amount_cents", "tx_type", "category_id", "tx_date", "remark",
        "pay_method", "classification_source", "source", "candidate_id", "external_tx_id",
        "created_at", "updated_at",
    },
}

# 至少应存在这些索引（不断言"仅这些"，避免与实现细节耦合）。
EXPECTED_INDEXES = {
    "login_identities": {"ix_login_identities_user_id"},
    "categories": {"ix_categories_user_id", "ix_categories_kind_parent"},
    "candidates": {
        "ix_candidates_user_status",
        "ix_candidates_identity_key",
        "ix_candidates_user_identity_key",
        "ix_candidates_user_merchant_order",
    },
    "import_tasks": {"ix_import_tasks_user_status"},
    "transactions": {
        "ix_transactions_user_date",
        "ix_transactions_category_id",
        "ix_transactions_external_tx_id",
    },
}

EXPECTED_FK_ON_DELETE = {
    "login_identities": {"users": "CASCADE"},
    "categories": {"users": "SET NULL", "categories": "CASCADE"},
    "candidates": {"users": "CASCADE"},
    "import_tasks": {"users": "CASCADE"},
    "transactions": {"users": "CASCADE"},
}

EXPECTED_UNIQUE_COLUMNS = {
    "login_identities": ["type", "identifier"],
    "transactions": ["user_id", "external_tx_id"],
    "candidates": ["user_id", "external_tx_id"],
}


def _config(tmp_path: Path) -> tuple[Config, Path]:
    db_file = tmp_path / "migrate.db"
    config = Config(str(SERVER_DIR / "alembic.ini"))
    config.set_main_option("script_location", str(SERVER_DIR / "migrations"))
    config.set_main_option("sqlalchemy.url", f"sqlite:///{db_file}")
    return config, db_file


def test_alembic_ini_is_pure_ascii_and_decodable_as_cp936():
    """B-1 回归：alembic 用 encoding="locale" 读该文件，中文 Windows（cp936）下非 ASCII 会崩。"""
    raw = (SERVER_DIR / "alembic.ini").read_bytes()
    assert all(byte < 128 for byte in raw), "alembic.ini 必须是纯 ASCII（见 B-1）"
    raw.decode("cp936")  # 中文 Windows 的 locale 编码：必须能解码

    # 与 alembic 内部 `file_config.read(path, encoding="locale")` 等价的一步（locale=cp936）：
    parser = configparser.ConfigParser()
    parser.read(SERVER_DIR / "alembic.ini", encoding="cp936")
    assert parser.get("alembic", "script_location") == "migrations"


def test_upgrade_creates_all_tables_and_downgrade_drops_them(tmp_path):
    config, db_file = _config(tmp_path)

    command.upgrade(config, "head")
    inspector = inspect(create_engine(f"sqlite:///{db_file}"))
    assert BUSINESS_TABLES <= set(inspector.get_table_names())

    command.downgrade(config, "base")
    inspector_after = inspect(create_engine(f"sqlite:///{db_file}"))
    assert BUSINESS_TABLES.isdisjoint(set(inspector_after.get_table_names()))


def test_migration_creates_expected_columns_indexes_and_foreign_keys(tmp_path):
    config, db_file = _config(tmp_path)
    command.upgrade(config, "head")

    engine = create_engine(f"sqlite:///{db_file}")
    with engine.connect() as connection:
        inspector = inspect(connection)

        for table, expected in EXPECTED_COLUMNS.items():
            actual = {column["name"] for column in inspector.get_columns(table)}
            assert actual == expected, table

        for table, expected in EXPECTED_INDEXES.items():
            actual = {index["name"] for index in inspector.get_indexes(table)}
            assert expected <= actual, (table, expected - actual)

        for table, expected in EXPECTED_FK_ON_DELETE.items():
            actual = {
                fk["referred_table"]: (fk.get("options") or {}).get("ondelete")
                for fk in inspector.get_foreign_keys(table)
            }
            for referred, ondelete in expected.items():
                assert actual.get(referred) == ondelete, (table, referred, actual)

        # 唯一约束必须落在建表 DDL 上（SQLite batch 重建后同样可见）。
        for table, columns in EXPECTED_UNIQUE_COLUMNS.items():
            ddl = connection.execute(
                text("SELECT sql FROM sqlite_master WHERE type='table' AND name=:name"),
                {"name": table},
            ).scalar()
            for column in columns:
                assert column in ddl, (table, column)
    engine.dispose()


def test_user_scoped_unique_constraints_are_enforced(tmp_path):
    """I-1：每用户唯一约束真的生效；NULL 不参与唯一（可多条）。"""
    engine = make_engine(f"sqlite:///{tmp_path / 'unique.db'}")
    Base.metadata.create_all(engine)

    insert_user = (
        "INSERT INTO users (id, created_at, updated_at, status) "
        "VALUES (:id, '2026-10-15 00:00:00', '2026-10-15 00:00:00', 'active')"
    )
    insert_candidate = (
        "INSERT INTO candidates (id, user_id, source_type, identity_key, identity_level, "
        "external_tx_id, amount_cents, tx_date, status, created_at, updated_at) "
        "VALUES (:id, :user_id, 'test', :identity_key, 'L1', :external_tx_id, 100, "
        "'2026-10-01', 'pending', '2026-10-15 00:00:00', '2026-10-15 00:00:00')"
    )

    with engine.begin() as connection:
        connection.execute(text(insert_user), {"id": "u1"})
        connection.execute(text(insert_user), {"id": "u2"})
        connection.execute(
            text(insert_candidate),
            {"id": "c1", "user_id": "u1", "identity_key": "wx:A", "external_tx_id": "wx:A"},
        )
        for candidate_id in ("c2", "c3"):  # NULL 可多条
            connection.execute(
                text(insert_candidate),
                {
                    "id": candidate_id,
                    "user_id": "u1",
                    "identity_key": f"fp:{candidate_id}",
                    "external_tx_id": None,
                },
            )

    with engine.begin() as connection:
        with pytest.raises(IntegrityError):  # 同一用户重复 external_tx_id → 拒绝
            connection.execute(
                text(insert_candidate),
                {"id": "c4", "user_id": "u1", "identity_key": "wx:A2", "external_tx_id": "wx:A"},
            )

    with engine.begin() as connection:  # 不同用户同名单号 → 允许
        connection.execute(
            text(insert_candidate),
            {"id": "c5", "user_id": "u2", "identity_key": "wx:A", "external_tx_id": "wx:A"},
        )
    engine.dispose()


def test_model_metadata_matches_migration(tmp_path):
    """模型 ↔ 迁移一致性（有测试守护，防未来悄悄漂移）。"""
    config, db_file = _config(tmp_path)
    command.upgrade(config, "head")

    # 防空跑：metadata 必须真的注册了 6 张业务表，否则"零差异"没有意义。
    assert BUSINESS_TABLES <= set(Base.metadata.tables)

    engine = create_engine(f"sqlite:///{db_file}")
    with engine.connect() as connection:
        context = MigrationContext.configure(
            connection,
            opts={"compare_type": True, "compare_server_default": True},
        )
        diffs = compare_metadata(context, Base.metadata)
    engine.dispose()

    assert diffs == []

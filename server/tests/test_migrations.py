"""迁移工具验证：空库可升级（建表）并可回滚（删表）。"""

from pathlib import Path

from alembic import command
from alembic.config import Config
from sqlalchemy import create_engine, inspect

SERVER_DIR = Path(__file__).resolve().parents[1]
BUSINESS_TABLES = {
    "users",
    "login_identities",
    "categories",
    "transactions",
    "candidates",
    "import_tasks",
}


def test_upgrade_creates_all_tables_and_downgrade_drops_them(tmp_path):
    db_file = tmp_path / "migrate.db"
    config = Config(str(SERVER_DIR / "alembic.ini"))
    config.set_main_option("script_location", str(SERVER_DIR / "migrations"))
    config.set_main_option("sqlalchemy.url", f"sqlite:///{db_file}")

    command.upgrade(config, "head")
    inspector = inspect(create_engine(f"sqlite:///{db_file}"))
    assert BUSINESS_TABLES <= set(inspector.get_table_names())

    command.downgrade(config, "base")
    inspector_after = inspect(create_engine(f"sqlite:///{db_file}"))
    assert BUSINESS_TABLES.isdisjoint(set(inspector_after.get_table_names()))

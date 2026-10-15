"""D6 external transaction identity constraints + candidate lookup indexes.

Revision ID: 0002_identity_constraints
Revises: 0001_initial
Create Date: 2026-10-15

Scope (I-1):
- transactions.external_tx_id  -> UNIQUE (user_id, external_tx_id); NULL stays repeatable
- candidates.external_tx_id    -> UNIQUE (user_id, external_tx_id); NULL stays repeatable
- candidates.identity_key      -> plain index only (L3 fingerprint collisions are legitimate)
- candidates.merchant_order_id -> plain index only (merchant-scoped, not globally unique)

NOTE: this file is intentionally pure ASCII as well -- migrations are read as Python
source (UTF-8 by default), but keeping the migration codepage-neutral avoids surprises
when the same DDL is pasted into Windows tools (see B-1 for the alembic.ini case).
"""

from alembic import op

revision = "0002_identity_constraints"
down_revision = "0001_initial"
branch_labels = None
depends_on = None


def upgrade() -> None:
    # batch_alter_table: PostgreSQL 直接 ALTER；SQLite 自动走"重建表"路径。
    with op.batch_alter_table("transactions") as batch_op:
        batch_op.create_unique_constraint(
            "uq_transactions_user_external_tx_id", ["user_id", "external_tx_id"]
        )
    with op.batch_alter_table("candidates") as batch_op:
        batch_op.create_unique_constraint(
            "uq_candidates_user_external_tx_id", ["user_id", "external_tx_id"]
        )
    op.create_index(
        "ix_candidates_user_identity_key", "candidates", ["user_id", "identity_key"]
    )
    op.create_index(
        "ix_candidates_user_merchant_order", "candidates", ["user_id", "merchant_order_id"]
    )


def downgrade() -> None:
    op.drop_index("ix_candidates_user_merchant_order", table_name="candidates")
    op.drop_index("ix_candidates_user_identity_key", table_name="candidates")
    with op.batch_alter_table("candidates") as batch_op:
        batch_op.drop_constraint("uq_candidates_user_external_tx_id", type_="unique")
    with op.batch_alter_table("transactions") as batch_op:
        batch_op.drop_constraint("uq_transactions_user_external_tx_id", type_="unique")

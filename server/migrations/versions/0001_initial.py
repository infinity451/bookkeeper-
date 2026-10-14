"""Backend Foundation v1.2 · 初始建模（6 张表）。

Revision ID: 0001_initial
Revises:
Create Date: 2026-10-15
"""

from alembic import op
import sqlalchemy as sa

revision = "0001_initial"
down_revision = None
branch_labels = None
depends_on = None


def upgrade() -> None:
    op.create_table(
        "users",
        sa.Column("id", sa.String(32), primary_key=True, nullable=False),
        sa.Column("created_at", sa.DateTime(), nullable=False),
        sa.Column("updated_at", sa.DateTime(), nullable=False),
        sa.Column("status", sa.String(16), nullable=False),
    )

    op.create_table(
        "login_identities",
        sa.Column("id", sa.String(32), primary_key=True, nullable=False),
        sa.Column(
            "user_id",
            sa.String(32),
            sa.ForeignKey("users.id", ondelete="CASCADE"),
            nullable=False,
        ),
        sa.Column("type", sa.String(16), nullable=False),
        sa.Column("identifier", sa.String(255), nullable=False),
        sa.Column("password_hash", sa.String(255), nullable=False),
        sa.Column("created_at", sa.DateTime(), nullable=False),
        sa.UniqueConstraint("type", "identifier", name="uq_login_identity_type_identifier"),
    )
    op.create_index("ix_login_identities_user_id", "login_identities", ["user_id"])

    op.create_table(
        "categories",
        sa.Column("id", sa.String(32), primary_key=True, nullable=False),
        sa.Column(
            "user_id",
            sa.String(32),
            sa.ForeignKey("users.id", ondelete="SET NULL"),
            nullable=True,
        ),
        sa.Column(
            "parent_id",
            sa.String(32),
            sa.ForeignKey("categories.id", ondelete="CASCADE"),
            nullable=True,
        ),
        sa.Column("name", sa.String(64), nullable=False),
        sa.Column("kind", sa.String(16), nullable=False),
        sa.Column("sort_order", sa.Integer(), nullable=False),
        sa.Column("is_system", sa.Boolean(), nullable=False),
        sa.Column("created_at", sa.DateTime(), nullable=False),
    )
    op.create_index("ix_categories_user_id", "categories", ["user_id"])
    op.create_index("ix_categories_kind_parent", "categories", ["kind", "parent_id"])

    op.create_table(
        "candidates",
        sa.Column("id", sa.String(32), primary_key=True, nullable=False),
        sa.Column(
            "user_id",
            sa.String(32),
            sa.ForeignKey("users.id", ondelete="CASCADE"),
            nullable=False,
        ),
        sa.Column("batch_id", sa.String(32), nullable=True),
        sa.Column("source_type", sa.String(32), nullable=False),
        sa.Column("identity_key", sa.String(128), nullable=False),
        sa.Column("identity_level", sa.String(4), nullable=False),
        sa.Column("external_tx_id", sa.String(64), nullable=True),
        sa.Column("merchant_order_id", sa.String(64), nullable=True),
        sa.Column("amount_cents", sa.Integer(), nullable=False),
        sa.Column("tx_date", sa.Date(), nullable=False),
        sa.Column("remark", sa.Text(), nullable=True),
        sa.Column("status", sa.String(16), nullable=False),
        sa.Column("created_at", sa.DateTime(), nullable=False),
        sa.Column("updated_at", sa.DateTime(), nullable=False),
    )
    op.create_index("ix_candidates_user_status", "candidates", ["user_id", "status"])
    op.create_index("ix_candidates_identity_key", "candidates", ["identity_key"])

    op.create_table(
        "import_tasks",
        sa.Column("id", sa.String(32), primary_key=True, nullable=False),
        sa.Column(
            "user_id",
            sa.String(32),
            sa.ForeignKey("users.id", ondelete="CASCADE"),
            nullable=False,
        ),
        sa.Column("type", sa.String(32), nullable=False),
        sa.Column("status", sa.String(16), nullable=False),
        sa.Column("source", sa.String(64), nullable=True),
        sa.Column("created_at", sa.DateTime(), nullable=False),
        sa.Column("finished_at", sa.DateTime(), nullable=True),
    )
    op.create_index("ix_import_tasks_user_status", "import_tasks", ["user_id", "status"])

    op.create_table(
        "transactions",
        sa.Column("id", sa.String(32), primary_key=True, nullable=False),
        sa.Column(
            "user_id",
            sa.String(32),
            sa.ForeignKey("users.id", ondelete="CASCADE"),
            nullable=False,
        ),
        sa.Column("amount_cents", sa.Integer(), nullable=False),
        sa.Column("tx_type", sa.String(16), nullable=False),
        sa.Column(
            "category_id", sa.String(32), sa.ForeignKey("categories.id"), nullable=False
        ),
        sa.Column("tx_date", sa.Date(), nullable=False),
        sa.Column("remark", sa.Text(), nullable=True),
        sa.Column("pay_method", sa.String(16), nullable=False),
        sa.Column("classification_source", sa.String(16), nullable=False),
        sa.Column("source", sa.String(32), nullable=True),
        sa.Column("candidate_id", sa.String(32), nullable=True),
        sa.Column("external_tx_id", sa.String(64), nullable=True),
        sa.Column("created_at", sa.DateTime(), nullable=False),
        sa.Column("updated_at", sa.DateTime(), nullable=False),
    )
    op.create_index("ix_transactions_user_date", "transactions", ["user_id", "tx_date"])
    op.create_index("ix_transactions_category_id", "transactions", ["category_id"])
    op.create_index("ix_transactions_external_tx_id", "transactions", ["external_tx_id"])


def downgrade() -> None:
    op.drop_table("transactions")
    op.drop_table("import_tasks")
    op.drop_table("candidates")
    op.drop_table("categories")
    op.drop_table("login_identities")
    op.drop_table("users")

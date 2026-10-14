"""类目 seed：数量口径与幂等性（16 一级 / 91 总数；兜底 is_system）。"""

from sqlalchemy import func, select

from app.data.category_seed import seed_system_categories
from app.models.category import Category


def test_seed_counts_and_idempotency(session_factory):
    with session_factory() as session:
        first = seed_system_categories(session)
        second = seed_system_categories(session)

        tops = session.scalar(
            select(func.count()).select_from(Category).where(Category.parent_id.is_(None))
        )
        total = session.scalar(select(func.count()).select_from(Category))
        expense_tops = session.scalar(
            select(func.count())
            .select_from(Category)
            .where(Category.parent_id.is_(None), Category.kind == "expense")
        )
        income_tops = session.scalar(
            select(func.count())
            .select_from(Category)
            .where(Category.parent_id.is_(None), Category.kind == "income")
        )
        system_tops = session.scalar(
            select(func.count())
            .select_from(Category)
            .where(Category.parent_id.is_(None), Category.is_system.is_(True))
        )
        system_leaves = session.scalar(
            select(func.count())
            .select_from(Category)
            .where(Category.parent_id.is_not(None), Category.is_system.is_(True))
        )

    assert first == 91
    assert second == 0
    assert tops == 16
    assert total == 91
    assert expense_tops == 9
    assert income_tops == 7
    assert system_tops == 2
    assert system_leaves == 2


def test_seed_leaf_kind_inherits_top(session_factory):
    with session_factory() as session:
        seed_system_categories(session)
        leaves = session.scalars(
            select(Category).where(Category.parent_id.is_not(None))
        ).all()
        tops = {
            c.id: c for c in session.scalars(select(Category).where(Category.parent_id.is_(None)))
        }
        assert leaves
        assert all(leaf.kind == tops[leaf.parent_id].kind for leaf in leaves)

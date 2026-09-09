"""Stage 5.1 预算设置服务自测（判卷注入前，STAGE5-PLAN v0.3 冻结口径）。

覆盖：total / category 设置与读取；金额 >0 与整数精度（拒绝 0/负数/浮点/字符串/bool）；
收入一级 / 叶子 / 不存在类目拒绝；total 不允许带类目、category 必须带类目；
重复设置覆盖而非新增；total 全局唯一；FK ON DELETE SET NULL 后记录保留并标记悬空；
悬空与 total 的区分；删除保护不因预算扩展（阻止理由与预算无关）。
测试确定性：每用例独立内存库 + 固定预置类目（conftest），金额一律整数分。
"""

import pytest
from sqlalchemy import func

from app.models import Budget, Category
from app.services.budget import get_budgets, set_budget
from app.services.category import delete_category


def _top(session, name, kind="expense"):
    top = session.query(Category).filter(
        Category.name == name, Category.parent_id.is_(None), Category.kind == kind
    ).first()
    assert top is not None, f"一级类目缺失: {name}"
    return top


def _leaf(session, leaf_name, top_name):
    top = _top(session, top_name)
    leaf = session.query(Category).filter(
        Category.name == leaf_name, Category.parent_id == top.id
    ).first()
    assert leaf is not None, f"叶子类目缺失: {top_name}/{leaf_name}"
    return leaf


def _count(session, scope_type=None):
    q = session.query(func.count(Budget.id))
    if scope_type:
        q = q.filter(Budget.scope_type == scope_type)
    return q.scalar()


# ---------- 设置与读取 ----------

def test_set_and_get_total_budget(session):
    """总预算：category_id 恒 NULL；读取落在 total。"""
    row = set_budget(session, "total", 100000)
    assert row.scope_type == "total" and row.category_id is None
    assert row.amount_cents == 100000
    data = get_budgets(session)
    assert data["total"]["amount_cents"] == 100000
    assert data["total"]["category_id"] is None
    assert data["total"]["category_deleted"] is False
    assert data["categories"] == [] and data["orphans"] == []


def test_set_and_get_category_budget(session):
    """分类预算：引用 expense 一级类目，读取带类目名。"""
    dining = _top(session, "餐饮")
    row = set_budget(session, "category", 50000, category_id=dining.id)
    assert row.scope_type == "category" and row.category_id == dining.id
    data = get_budgets(session)
    assert data["total"] is None
    assert len(data["categories"]) == 1
    item = data["categories"][0]
    assert item["category_name"] == "餐饮"
    assert item["amount_cents"] == 50000
    assert item["category_deleted"] is False
    assert data["orphans"] == []


def test_multiple_category_budgets(session):
    """多个一级类目各一条，互不覆盖。"""
    set_budget(session, "category", 30000, category_id=_top(session, "餐饮").id)
    set_budget(session, "category", 20000, category_id=_top(session, "交通出行").id)
    data = get_budgets(session)
    names = sorted(i["category_name"] for i in data["categories"])
    assert names == ["交通出行", "餐饮"]
    assert _count(session, "category") == 2


def test_get_budgets_empty(session):
    """未设置任何预算 → 三段均为空。"""
    assert get_budgets(session) == {"total": None, "categories": [], "orphans": []}


# ---------- 金额校验 ----------

@pytest.mark.parametrize("bad", [0, -1, -100000, 1.5, 100.0, "100", True, None])
def test_amount_must_be_positive_integer_cents(session, bad):
    """金额必须为 > 0 的整数分；0/负数/浮点/字符串/bool/None 一律拒绝。"""
    with pytest.raises(ValueError):
        set_budget(session, "total", bad)


def test_amount_one_cent_allowed(session):
    """最小合法额度 1 分。"""
    row = set_budget(session, "total", 1)
    assert row.amount_cents == 1


def test_amount_is_stored_as_integer_cents(session):
    """额度按整数分存储，不做元/分换算。"""
    row = set_budget(session, "total", 123456789)
    assert row.amount_cents == 123456789
    assert isinstance(row.amount_cents, int)


# ---------- scope / 类目校验 ----------

def test_reject_invalid_scope_type(session):
    with pytest.raises(ValueError):
        set_budget(session, "monthly", 10000)


def test_total_rejects_category_id(session):
    """total 预算不允许指定类目（恒 NULL）。"""
    dining = _top(session, "餐饮")
    with pytest.raises(ValueError):
        set_budget(session, "total", 10000, category_id=dining.id)


def test_category_requires_category_id(session):
    for missing in (None, ""):
        with pytest.raises(ValueError):
            set_budget(session, "category", 10000, category_id=missing)


def test_reject_income_top_category(session):
    """收入一级类目不能设分类预算。"""
    salary_top = _top(session, "工资薪酬", kind="income")
    with pytest.raises(ValueError):
        set_budget(session, "category", 10000, category_id=salary_top.id)


def test_reject_leaf_category(session):
    """叶子（二级）类目不能设分类预算。"""
    breakfast = _leaf(session, "三餐", "餐饮")
    with pytest.raises(ValueError):
        set_budget(session, "category", 10000, category_id=breakfast.id)


def test_reject_unknown_category(session):
    with pytest.raises(ValueError):
        set_budget(session, "category", 10000, category_id="not-exist-id")


# ---------- 覆盖更新 / 唯一性 ----------

def test_repeat_set_total_overwrites(session):
    """同 scope 重复设置 = 覆盖更新（不新增行）。"""
    first = set_budget(session, "total", 100000)
    second = set_budget(session, "total", 250000)
    assert first.id == second.id
    assert second.amount_cents == 250000
    assert _count(session, "total") == 1
    assert get_budgets(session)["total"]["amount_cents"] == 250000


def test_repeat_set_category_overwrites(session):
    dining = _top(session, "餐饮")
    first = set_budget(session, "category", 10000, category_id=dining.id)
    second = set_budget(session, "category", 8000, category_id=dining.id)
    assert first.id == second.id
    assert _count(session, "category") == 1
    assert get_budgets(session)["categories"][0]["amount_cents"] == 8000


def test_total_globally_single_row(session):
    """total 预算全局仅 1 条（多次设置不产生多行）。"""
    for amount in (1000, 2000, 3000, 4000):
        set_budget(session, "total", amount)
    assert _count(session, "total") == 1
    assert _count(session) == 1


# ---------- 类目删除 → ON DELETE SET NULL / 悬空标记 ----------

def test_deleted_category_keeps_budget_and_marks_orphan(session):
    """被预算引用的一级类目删除后：Budget 记录保留、category_id 变 NULL、标记悬空。"""
    medical_top = _top(session, "医疗健康")
    row = set_budget(session, "category", 60000, category_id=medical_top.id)
    row_id = row.id

    session.delete(medical_top)  # 绕过 UI 删除保护，模拟类目被删除（DB 层 FK 动作生效）
    session.commit()
    session.expire_all()

    kept = session.get(Budget, row_id)
    assert kept is not None, "预算记录必须保留"
    assert kept.category_id is None, "FK ON DELETE SET NULL 应把 category_id 置 NULL"
    assert kept.amount_cents == 60000

    data = get_budgets(session)
    assert data["categories"] == []          # 不参与正常分类预算
    assert len(data["orphans"]) == 1
    orphan = data["orphans"][0]
    assert orphan["category_deleted"] is True
    assert orphan["category_name"] is None
    assert orphan["amount_cents"] == 60000


def test_orphan_and_total_are_distinguished_by_scope_type(session):
    """悬空分类预算与 total 预算同为 category_id=NULL，靠 scope_type 区分。"""
    set_budget(session, "total", 300000)
    orphan_src = _top(session, "娱乐休闲")
    set_budget(session, "category", 20000, category_id=orphan_src.id)
    session.delete(orphan_src)
    session.commit()
    session.expire_all()

    data = get_budgets(session)
    assert data["total"]["scope_type"] == "total"
    assert data["total"]["category_id"] is None
    assert data["total"]["category_deleted"] is False   # total 不是悬空
    assert len(data["orphans"]) == 1
    assert data["orphans"][0]["scope_type"] == "category"
    assert data["orphans"][0]["category_deleted"] is True


def test_delete_protection_not_extended_by_budget(session):
    """删除保护不因预算引用扩展：阻止理由仍是原有规则（与预算无关）。"""
    dining = _top(session, "餐饮")
    set_budget(session, "category", 10000, category_id=dining.id)
    ok, message = delete_category(session, dining.id)
    assert ok is False
    assert "二级类目" in message      # 原规则：一级类目仍有二级
    assert "预算" not in message      # 预算不参与删除保护判定
    assert _count(session, "category") == 1

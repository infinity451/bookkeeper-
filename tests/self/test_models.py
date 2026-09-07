"""阶段 0.1 模型与类目业务自测（判卷注入前使用，放 tests/self/）。

覆盖：SQLAlchemy 模型增删改查、枚举校验、外键约束、类目删除保护（四类引用 + is_system + 非叶子）、
seed 幂等、两级树查询。
测试契约：每个用例独立内存 SQLite 会话（fixture），测试间不共享运行时状态。
"""

from datetime import date

import pytest
from sqlalchemy.exc import IntegrityError

from app.models import Category, Transaction, UserRule
from app.services.category import delete_category, seed_categories


def _cat(session, name, parent_name=None):
    """按名称查类目；不带 parent_name 时匹配任意层级，带则限定其父一级名。"""
    q = session.query(Category).filter(Category.name == name)
    if parent_name is not None:
        top = session.query(Category).filter(Category.name == parent_name, Category.parent_id.is_(None)).first()
        if top is None:
            return None
        q = q.filter(Category.parent_id == top.id)
    return q.first()


# ---- 建表 / 增删改查 ----

def test_create_leaf_category(session):
    """新增二级叶子类目，字段与 kind 继承正确。"""
    top = _cat(session, "餐饮")
    leaf = Category(name="咖啡", parent_id=top.id, sort_order=9, kind="expense", is_system=False)
    session.add(leaf)
    session.commit()
    got = session.query(Category).filter(Category.name == "咖啡", Category.parent_id == top.id).first()
    assert got is not None
    assert got.kind == "expense"  # 二级继承一级
    assert got.is_system is False


def test_category_crud_rename(session):
    """重命名类目生效。"""
    leaf = _cat(session, "三餐")
    leaf.name = "三餐(改名)"
    session.commit()
    session.refresh(leaf)
    assert leaf.name == "三餐(改名)"


def test_query_children_by_parent(session):
    """按一级查询其全部二级，结果勿混入其他一级。"""
    top = _cat(session, "餐饮")
    children = session.query(Category).filter(Category.parent_id == top.id).all()
    names = {c.name for c in children}
    assert "外卖" in names and "三餐" in names
    # 交通下的"打车"不应出现在餐饮下
    assert "打车" not in names


# ---- 枚举校验 ----

def test_invalid_pay_method_rejected(session):
    """非法支付方式应拒绝（契约固定集）。"""
    leaf = _cat(session, "三餐")
    with pytest.raises(ValueError):
        Transaction(amount=100, tx_type="expense", category_id=leaf.id,
                    pay_method="信用卡", classification_source="manual", tx_date=date(2026, 1, 1))


def test_invalid_tx_type_rejected(session):
    """非法交易类型应拒绝。"""
    leaf = _cat(session, "三餐")
    with pytest.raises(ValueError):
        Transaction(amount=100, tx_type="transfer", category_id=leaf.id,
                    pay_method="现金", classification_source="manual", tx_date=date(2026, 1, 1))


def test_invalid_classification_source_rejected(session):
    """非法分类来源应拒绝（契约枚举）。"""
    leaf = _cat(session, "三餐")
    with pytest.raises(ValueError):
        Transaction(amount=100, tx_type="expense", category_id=leaf.id,
                    pay_method="现金", classification_source="auto", tx_date=date(2026, 1, 1))


def test_invalid_kind_rejected(session):
    """非法类目 kind 应拒绝。"""
    with pytest.raises(ValueError):
        Category(name="临时", parent_id=None, sort_order=99, kind="balance", is_system=False)


# ---- 外键约束 ----

def test_transaction_category_foreign_key(session):
    """交易引用不存在的类目应被外键约束拒绝。"""
    with pytest.raises(IntegrityError):
        t = Transaction(amount=100, tx_type="expense", category_id="不存在的类目",
                        pay_method="现金", classification_source="manual", tx_date=date(2026, 1, 1))
        session.add(t)
        session.commit()


# ---- 类目删除保护 ----

def test_delete_category_by_transaction_blocked(session):
    """被交易引用的类目应禁删，提示可读。"""
    leaf = _cat(session, "三餐")
    session.add(Transaction(amount=100, tx_type="expense", category_id=leaf.id,
                            pay_method="现金", classification_source="manual", tx_date=date(2026, 1, 1)))
    session.commit()
    ok, msg = delete_category(session, leaf.id)
    assert ok is False
    assert "交易" in msg
    # 类目仍在库中
    assert session.get(Category, leaf.id) is not None


def test_delete_category_by_user_rule_blocked(session):
    """被用户规则引用的类目应禁删，提示可读。"""
    leaf = _cat(session, "三餐")
    session.add(UserRule(merchant_token="某商户", category_id=leaf.id))
    session.commit()
    ok, msg = delete_category(session, leaf.id)
    assert ok is False
    assert "用户规则" in msg


def test_delete_category_by_builtin_rule_blocked(session):
    """被内置规则库引用的类目（外卖）应禁删，提示可读。"""
    leaf = _cat(session, "外卖")
    ok, msg = delete_category(session, leaf.id)
    assert ok is False
    assert "内置规则" in msg


def test_delete_category_is_system_blocked(session):
    """系统预置类目（收入·其他，即 其他收入→其他）应禁删，提示可读。"""
    leaf = _cat(session, "其他", "其他收入")
    assert leaf is not None and leaf.is_system is True
    ok, msg = delete_category(session, leaf.id)
    assert ok is False
    assert "系统" in msg


def test_delete_category_non_leaf_blocked(session):
    """非叶子类目（一级，仍挂二级）应禁删，提示可读。"""
    top = _cat(session, "餐饮")
    ok, msg = delete_category(session, top.id)
    assert ok is False
    assert "二级" in msg


def test_delete_category_leaf_ok(session):
    """无任何引用且非系统的叶子类目可成功删除。"""
    top = _cat(session, "餐饮")
    leaf = Category(name="临时子类", parent_id=top.id, sort_order=99, kind="expense", is_system=False)
    session.add(leaf)
    session.commit()
    ok, msg = delete_category(session, leaf.id)
    assert ok is True
    assert msg == "删除成功"
    assert session.get(Category, leaf.id) is None


def test_delete_nonexistent_category(session):
    """删除不存在的类目应返回可读失败提示。"""
    ok, msg = delete_category(session, "不存在的类目")
    assert ok is False
    assert "不存在" in msg


# ---- seed 幂等 ----

def test_seed_idempotent(session):
    """seed 重复执行不产生重复类目。"""
    before = session.query(Category).count()
    seed_categories(session)
    after = session.query(Category).count()
    assert before == after


def test_seed_tree_complete(session):
    """预置树完整：支出 9 个一级 + 收入 7 个一级（收入独立、不混用'收入'根）；收入分支含二级。"""
    tops = session.query(Category).filter(Category.parent_id.is_(None)).all()
    top_names = {t.name for t in tops}
    assert "收入" not in top_names  # 不再有单一"收入"根节点
    assert len(top_names) == 16  # 9 支出 + 7 收入
    for required_top in ("工资薪酬", "兼职经营", "投资理财", "资产收入", "退款报销", "红包礼金", "其他收入"):
        assert required_top in top_names
    salary = _cat(session, "工资薪酬")
    salary_leaves = {c.name for c in session.query(Category).filter(Category.parent_id == salary.id).all()}
    assert "工资" in salary_leaves and "津贴补贴" in salary_leaves

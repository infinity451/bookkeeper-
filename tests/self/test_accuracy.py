"""任务 1.3 准确率基线测试。

测试契约（任务书）：空 UserRule 库 + 固定预置类目（session fixture seed）+ 固定内置规则基线执行；
测试间不共享运行时状态（每用例独立会话）。样本为执行者自建中立样本（accuracy_data.py）。
验证：50 条支出样本分类准确率 ≥85%；收入样本不触发自动分类。
"""

import pytest

from app.models import Category
from app.services.classify import _classify

from accuracy_data import EXPENSE_SAMPLES, INCOME_REMARKS


def _label_map(session) -> dict:
    """叶子 id → (一级名, 二级名)。"""
    labels: dict = {}
    for leaf in session.query(Category).filter(Category.parent_id.isnot(None)).all():
        top = session.get(Category, leaf.parent_id)
        if top is not None:
            labels[leaf.id] = (top.name, leaf.name)
    return labels


def _resolve(session, path) -> str:
    """沿 (一级, 二级) 定位叶子 id。"""
    top = session.query(Category).filter(
        Category.name == path[0], Category.parent_id.is_(None)
    ).first()
    leaf = session.query(Category).filter(
        Category.name == path[1], Category.parent_id == top.id
    ).first()
    assert leaf is not None, f"样本类目不存在: {path}"
    return leaf.id


def test_expense_accuracy_ge_85(session, capsys):
    """50 条支出样本（干净状态）准确率 ≥85%，逐条输出。"""
    labels = _label_map(session)
    total = len(EXPENSE_SAMPLES)
    ok_n = 0
    fails = []
    for remark, expected in EXPENSE_SAMPLES:
        result = _classify(session, remark, 1000, "expense")
        if expected is None:
            good = result["is_unclassified"] is True and result["category_id"] is None
        else:
            good = result["category_id"] == _resolve(session, expected)
        if good:
            ok_n += 1
        else:
            fails.append((remark, expected, result))
    acc = ok_n / total
    with capsys.disabled():
        print(f"\n[任务1.3 准确率] {ok_n}/{total} = {acc:.1%}（要求 ≥85%）")
        for remark, expected, result in fails:
            exp = "未分类" if expected is None else "·".join(expected)
            got = "未分类" if result["category_id"] is None else "·".join(labels.get(result["category_id"], ("?", "?")))
            print(f"  误判: {remark!r} 期望={exp} 实际={got} hit={result['hit_rule']!r} source={result['source']}")
    assert ok_n >= total * 0.85, f"准确率 {acc:.1%} 未达 85%"


def test_income_never_auto_classified(session):
    """收入样本不触发自动分类（契约返回：引擎未处理收入）。"""
    for remark in INCOME_REMARKS:
        result = _classify(session, remark, 100, "income")
        assert result == {
            "category_id": None,
            "hit_rule": None,
            "source": "unclassified",
            "is_unclassified": False,
        }, remark

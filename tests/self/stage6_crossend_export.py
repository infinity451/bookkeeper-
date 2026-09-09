"""Stage 6.1 跨端一致性金标生成器（只读调用 Stage 1-5 冻结实现）。

用途：用 **Web 冻结实现** 跑固定输入集，生成：
1. `android/app/src/main/assets/builtin_rules.json`（100 条冻结内置规则，供 App 加载）；
2. `android/app/src/test/resources/crossend/golden.json`（跨端期望值，供 Android 测试逐项比对）。

纪律：
- 本脚本**只读** Web 实现（amount/classify/category/importing/llm/models），不修改任何冻结材料；
- 金标由机器生成，不得手改；Reviewer 可重跑本脚本并 `git diff` 验证金标未漂移；
- `_meta.web_source_sha256` 记录生成时的 Web 源文件哈希，Android 测试会断言其与冻结基线一致，
  防止“用改过的 Web 代码生成金标”。

运行：`python tests/self/stage6_crossend_export.py`（项目根目录，使用已装 sqlalchemy 的 Python）。
"""

import hashlib
import json
import sys
from datetime import date
from pathlib import Path

PROJECT_ROOT = Path(__file__).resolve().parents[2]
if str(PROJECT_ROOT) not in sys.path:
    sys.path.insert(0, str(PROJECT_ROOT))
if str(Path(__file__).resolve().parent) not in sys.path:
    sys.path.insert(0, str(Path(__file__).resolve().parent))

from sqlalchemy import create_engine, event  # noqa: E402
from sqlalchemy.orm import sessionmaker  # noqa: E402
from sqlalchemy.pool import StaticPool  # noqa: E402

from app.models import Base, Category, Transaction, UserRule  # noqa: E402
from app.services import classify as classify_svc  # noqa: E402
from app.services import llm as llm_svc  # noqa: E402
from app.services.amount import parse_amount_to_cents  # noqa: E402
from app.services.category import SEED_CATEGORIES, delete_category, seed_categories  # noqa: E402
from app.services.importing import _dup_remarks, mark_duplicates  # noqa: E402

ASSETS_OUT = PROJECT_ROOT / "android" / "app" / "src" / "main" / "assets" / "builtin_rules.json"
GOLDEN_OUT = PROJECT_ROOT / "android" / "app" / "src" / "test" / "resources" / "crossend" / "golden.json"

WEB_SOURCES = [
    "app/services/amount.py",
    "app/services/classify.py",
    "app/services/category.py",
    "app/services/importing.py",
    "app/services/llm.py",
    "app/models.py",
    "tests/self/accuracy_data.py",
]


def _sha256(path: Path) -> str:
    return hashlib.sha256(path.read_bytes()).hexdigest()


def fresh_session():
    """独立的 in-memory SQLite + 固定预置类目（与 Web 自测同口径）。"""
    engine = create_engine(
        "sqlite:///:memory:",
        connect_args={"check_same_thread": False},
        poolclass=StaticPool,
    )

    @event.listens_for(engine, "connect")
    def _fk(conn, _record):
        conn.cursor().execute("PRAGMA foreign_keys=ON")

    Base.metadata.create_all(engine)
    session = sessionmaker(bind=engine)()
    seed_categories(session)
    return session


def leaf(session, top_name, leaf_name):
    top = (
        session.query(Category)
        .filter(Category.name == top_name, Category.parent_id.is_(None))
        .first()
    )
    return (
        session.query(Category)
        .filter(Category.name == leaf_name, Category.parent_id == top.id)
        .first()
    )


def path_of(session, category_id):
    if category_id is None:
        return None
    leaf_obj = session.get(Category, category_id)
    if leaf_obj is None:
        return None
    top = session.get(Category, leaf_obj.parent_id)
    return f"{top.name}·{leaf_obj.name}" if top is not None else leaf_obj.name


def class_result(session, remark, tx_type="expense", user_rules=None):
    """跑 Web `_classify`，把 category_id 归一为类目路径（跨端 ID 不同，只比语义）。"""
    if user_rules:
        for token, cat_id in user_rules:
            session.add(UserRule(merchant_token=token, category_id=cat_id))
        session.commit()
    result = classify_svc._classify(session, remark, 0, tx_type)
    return {
        "category_path": path_of(session, result["category_id"]),
        "source": result["source"],
        "hit_rule": result["hit_rule"],
        "is_unclassified": result["is_unclassified"],
    }


def build_category_tree(session):
    tops = (
        session.query(Category)
        .filter(Category.parent_id.is_(None))
        .order_by(Category.sort_order)
        .all()
    )
    tree = []
    for top in tops:
        leaves = (
            session.query(Category)
            .filter(Category.parent_id == top.id)
            .order_by(Category.sort_order)
            .all()
        )
        tree.append({
            "name": top.name,
            "kind": top.kind,
            "is_system": bool(top.is_system),
            "sort_order": top.sort_order,
            "leaves": [
                {
                    "name": item.name,
                    "kind": item.kind,
                    "is_system": bool(item.is_system),
                    "sort_order": item.sort_order,
                }
                for item in leaves
            ],
        })
    return tree


def build_rules_asset():
    return {
        "_meta": {
            "source": "app/services/classify.py:BUILTIN_RULES",
            "source_sha256": _sha256(PROJECT_ROOT / "app" / "services" / "classify.py"),
            "count": len(classify_svc.BUILTIN_RULES),
            "note": "Stage 1.3 冻结规则库的只读导出；不得手工修改，重跑 stage6_crossend_export.py 生成。",
        },
        "rules": classify_svc.BUILTIN_RULES,
    }


def amount_form_cases():
    return [
        ("str", "10"), ("str", "10.5"), ("str", "10.55"), ("str", "0.01"),
        ("double", 12.34), ("str", "１，２３４.５"), ("str", "-5"), ("str", "10.555"),
        ("str", "abc"), ("str", ""), ("str", "0"), ("str", "+5"), ("str", "10."),
        ("str", ".5"), ("str", " 10.55 "), ("str", "1,234.56"), ("str", "0.00"),
        ("str", "0001"), ("str", "１0"), ("str", "10，55"), ("str", "1e3"),
        ("str", "   "), ("str", "10,000"), ("int", 0), ("double", 0.0),
        ("bool", True), ("null", None),
    ]


def amount_nl_cases():
    return [
        "美团外卖 30.5元", "今天打车 ¥18", "买了 200 元的东西", "在楼下便利店买了东西",
        "两笔 30.5元 和 20元", "30.555元", "30块5", "星巴克咖啡 35元 2026-09-05",
        "35元 和 20元", "30元", "30块", "30块钱", "5角", "5角5", "3个人",
        "¥30", "￥30", "30.5", "30.", "0元", "0.00元", "1,234.56元", "30元30",
        "30 元", "30 块 5", "30块 5", "30元 2026-09-05", "３０元", "30块５",
    ]


def date_cases():
    return [
        "昨天吃饭", "明天坐车", "2026-09-01 的订单", "9月5日聚餐", "周五和朋友吃饭",
        "今天和明天各一笔", "中午吃饭", "今天", "今日", "前天", "后天", "昨日", "明日",
        "9/5", "2026/09/05", "2026-13-01", "13月1日", "2月30日", "2026-09-08 昨天",
        "9月5日和9月6日", "下周三", "星期六", "礼拜天", "2026年9月5日",
        "2026-09-05 2026-09-05", "1月1日", "12/31", "", "周", "周日",
        "2026-02-30", "09-05", "9月5号", "９月５日", "２０２６-０９-０５",
        "今天昨天", "今天今天",
    ]


def classify_cases(session):
    from accuracy_data import EXPENSE_SAMPLES, INCOME_REMARKS  # noqa: E402

    cases = []
    for idx, (remark, _expected) in enumerate(EXPENSE_SAMPLES, start=1):
        cases.append({
            "id": f"frozen-expense-{idx:02d}",
            "remark": remark,
            "tx_type": "expense",
            "expected": class_result(session, remark, "expense"),
        })
    for idx, remark in enumerate(INCOME_REMARKS, start=1):
        cases.append({
            "id": f"frozen-income-{idx:02d}",
            "remark": remark,
            "tx_type": "income",
            "expected": class_result(session, remark, "income"),
        })

    extra = [
        "美团", "美团外卖", "美团单车", "某某便利店", "", "  ＭＥＩＴＵＡＮ 美团 ",
        "美团，外卖；", "医院", "云大医院美宜佳便利店", "沃尔玛", "零食很忙沃尔玛店",
        "steam 买游戏", "STEAM", "b站大会员", "KFC", "12306", "中石化", "微信红包",
        "发红包", "手续费扣款", "服务费", "罚款", "违章罚款", "聚餐", "海底捞",
        "医院药店", "美团滴滴", "京东苏宁", "中国联通", "中国移动", "高德打车",
        "沙县小吃", "肯德基", "星巴克", "瑞幸咖啡", "蜜雪冰城", "叮咚买菜",
    ]
    for idx, remark in enumerate(extra, start=1):
        cases.append({
            "id": f"extra-{idx:02d}",
            "remark": remark,
            "tx_type": "expense",
            "expected": class_result(session, remark, "expense"),
        })
    return cases


def keyword_cases(session):
    cases = []
    seen = set()
    for rule in classify_svc.BUILTIN_RULES:
        for keyword in rule["keywords"]:
            for style, remark in (("bare", keyword), ("context", f"xq {keyword} zt")):
                key = (style, remark)
                if key in seen:
                    continue
                seen.add(key)
                cases.append({
                    "keyword": keyword,
                    "style": style,
                    "remark": remark,
                    "expected": class_result(session, remark, "expense"),
                })
    return cases


def user_rule_cases(session):
    cases = []

    def run(remark, rules):
        s = fresh_session()
        resolved = [(token, leaf(s, *path.split("·")).id) for token, path in rules]
        expected = class_result(s, remark, "expense", user_rules=resolved)
        return {
            "remark": remark,
            "user_rules": [{"token": token, "category_path": path} for token, path in rules],
            "expected": expected,
        }

    cases.append(run("美团外卖", [("美团", "餐饮·三餐")]))
    cases.append(run("美团外卖", [("美团外卖", "餐饮·三餐")]))
    cases.append(run("美团外卖", [("MEITUAN", "餐饮·三餐")]))
    cases.append(run("商户A商户B", [("商户A", "餐饮·三餐"), ("商户B", "交通出行·打车")]))
    cases.append(run("商户A", [("商户A", "餐饮·三餐")]))
    cases.append(run("某小店", [("不存在商户", "餐饮·三餐")]))
    # 覆盖更新（同一 token 只保留最近一次）：同一会话内先写 A 再覆盖为 B。
    s = fresh_session()
    breakfast = leaf(s, "餐饮", "三餐")
    taxi = leaf(s, "交通出行", "打车")
    classify_svc_user_rule(s, "美团", breakfast.id)
    classify_svc_user_rule(s, "美团", taxi.id)
    result = classify_svc._classify(s, "美团外卖", 0, "expense")
    cases.append({
        "remark": "美团外卖",
        "user_rules": [{"token": "美团", "category_path": "交通出行·打车", "note": "覆盖更新后"}],
        "expected": {
            "category_path": path_of(s, result["category_id"]),
            "source": result["source"],
            "hit_rule": result["hit_rule"],
            "is_unclassified": result["is_unclassified"],
        },
    })
    return cases


def classify_svc_user_rule(session, token, category_id):
    """调用 Web 的 upsert_user_rule（同 token 覆盖更新）。"""
    from app.services.transaction import upsert_user_rule

    return upsert_user_rule(session, token, category_id)


def detect_merchant_cases():
    return [
        "美团外卖", "美团单车", "医院药店", "某某", "kfc", "STEAM", "微信红包",
        "违章罚款", "中国联通", "b站大会员",
    ]


def dedupe_cases():
    return [
        {
            "id": "same-remark",
            "existing": [{"date": "2026-03-01", "amount_cents": 3000, "remark": "美团外卖 午餐"}],
            "records": [{"date": "2026-03-01", "amount_cents": 3000, "remark": "美团外卖 午餐", "tx_type": "expense"}],
        },
        {
            "id": "substring",
            "existing": [{"date": "2026-03-01", "amount_cents": 3000, "remark": "美团外卖"}],
            "records": [{"date": "2026-03-01", "amount_cents": 3000, "remark": "美团外卖 午餐订单", "tx_type": "expense"}],
        },
        {
            "id": "different-amount-or-date",
            "existing": [{"date": "2026-03-01", "amount_cents": 3000, "remark": "美团外卖"}],
            "records": [
                {"date": "2026-03-01", "amount_cents": 3100, "remark": "美团外卖", "tx_type": "expense"},
                {"date": "2026-03-02", "amount_cents": 3000, "remark": "美团外卖", "tx_type": "expense"},
            ],
        },
        {
            "id": "inner-duplicate",
            "existing": [],
            "records": [
                {"date": "2026-03-01", "amount_cents": 1000, "remark": "同一笔", "tx_type": "expense"},
                {"date": "2026-03-01", "amount_cents": 1000, "remark": "同一笔", "tx_type": "expense"},
                {"date": "2026-03-01", "amount_cents": 1000, "remark": "另一笔", "tx_type": "expense"},
            ],
        },
        {
            "id": "empty-remark",
            "existing": [],
            "records": [
                {"date": "2026-03-01", "amount_cents": 1000, "remark": "", "tx_type": "expense"},
                {"date": "2026-03-01", "amount_cents": 1000, "remark": "", "tx_type": "expense"},
            ],
        },
        {
            "id": "same-remark-different-amount",
            "existing": [],
            "records": [
                {"date": "2026-03-01", "amount_cents": 1000, "remark": "收钱码收款", "tx_type": "expense"},
                {"date": "2026-03-01", "amount_cents": 2000, "remark": "收钱码收款", "tx_type": "expense"},
                {"date": "2026-03-02", "amount_cents": 1000, "remark": "收钱码收款", "tx_type": "expense"},
                {"date": "2026-03-01", "amount_cents": 1000, "remark": "收钱码收款", "tx_type": "expense"},
            ],
        },
        {
            "id": "existing-empty-remark",
            "existing": [{"date": "2026-03-01", "amount_cents": 1000, "remark": ""}],
            "records": [{"date": "2026-03-01", "amount_cents": 1000, "remark": "", "tx_type": "expense"}],
        },
        {
            "id": "normalization",
            "existing": [{"date": "2026-03-01", "amount_cents": 1000, "remark": "美团，外卖"}],
            "records": [{"date": "2026-03-01", "amount_cents": 1000, "remark": "美团 外卖", "tx_type": "expense"}],
        },
        {
            "id": "substring-after-normalization",
            "existing": [{"date": "2026-03-01", "amount_cents": 1000, "remark": "ＭＥＩＴＵＡＮ 美团"}],
            "records": [{"date": "2026-03-01", "amount_cents": 1000, "remark": "meituan 美团 午餐", "tx_type": "expense"}],
        },
        {
            "id": "cross-type-ignored",
            "existing": [{"date": "2026-03-01", "amount_cents": 1000, "remark": "a", "tx_type": "income"}],
            "records": [{"date": "2026-03-01", "amount_cents": 1000, "remark": "a", "tx_type": "expense"}],
        },
    ]


def run_dedupe(session, case):
    for idx, item in enumerate(case["existing"], start=1):
        cat = leaf(session, "餐饮", "三餐")
        session.add(Transaction(
            amount=item["amount_cents"],
            tx_type=item.get("tx_type", "expense"),
            category_id=cat.id,
            tx_date=date.fromisoformat(item["date"]),
            remark=item["remark"],
            pay_method="其他",
            classification_source="manual",
        ))
    session.commit()
    records = [
        {
            "tx_date": date.fromisoformat(item["date"]),
            "amount_cents": item["amount_cents"],
            "tx_type": item["tx_type"],
            "remark": item["remark"],
            "source": "golden",
        }
        for item in case["records"]
    ]
    return mark_duplicates(session, records)


def model_semantics_cases(session):
    cases = []

    def enum_actual(check, value):
        """真实调用 Web 模型 validates（不落库，仅触发枚举校验）。"""
        try:
            if check == "pay_method":
                Transaction(amount=100, tx_type="expense", category_id="x",
                            pay_method=value, classification_source="manual",
                            tx_date=date(2026, 1, 1))
            elif check == "tx_type":
                Transaction(amount=100, tx_type=value, category_id="x",
                            pay_method="现金", classification_source="manual",
                            tx_date=date(2026, 1, 1))
            elif check == "classification_source":
                Transaction(amount=100, tx_type="expense", category_id="x",
                            pay_method="现金", classification_source=value,
                            tx_date=date(2026, 1, 1))
            elif check == "kind":
                Category(name="临时", parent_id=None, sort_order=99, kind=value, is_system=False)
            return "ok"
        except ValueError:
            return "error"

    for check, values in (
        ("pay_method", ("现金", "微信", "支付宝", "银行卡", "其他", "信用卡", "")),
        ("tx_type", ("expense", "income", "transfer", "")),
        ("classification_source", ("manual", "builtin_rule", "user_rule", "unclassified", "auto", "")),
        ("kind", ("expense", "income", "balance", "")),
    ):
        for value in values:
            actual = enum_actual(check, value)
            cases.append({"check": check, "value": value, "expected": actual})

    for value in (100, 1, 0, -1, 1.5, "100"):
        actual = "ok" if isinstance(value, int) and value > 0 else "error"
        cases.append({"check": "amount", "value": value, "expected": actual})

    from app.services.transaction import _ensure_leaf

    def ensure_leaf_case(top, name, tx_type):
        cat = leaf(session, top, name) if name else (
            session.query(Category).filter(Category.name == top, Category.parent_id.is_(None)).first()
        )
        try:
            if cat is None:
                raise ValueError("类目不存在")
            _ensure_leaf(session, cat.id, tx_type)
            actual = "ok"
        except ValueError:
            actual = "error"
        cases.append({
            "check": "ensure_leaf",
            "category_path": f"{top}·{name}" if name else top,
            "tx_type": tx_type,
            "expected": actual,
        })

    ensure_leaf_case("餐饮", "三餐", "expense")
    ensure_leaf_case("餐饮", None, "expense")          # 非叶子
    ensure_leaf_case("工资薪酬", "工资", "expense")     # kind 不一致
    ensure_leaf_case("餐饮", "不存在", "expense")       # 不存在
    return cases


def delete_protection_cases():
    cases = []

    def reason_category(msg):
        if "删除成功" in msg:
            return "none"
        if "系统" in msg:
            return "system"
        if "二级" in msg:
            return "non_leaf"
        if "交易" in msg:
            return "transaction"
        if "用户规则" in msg:
            return "user_rule"
        if "内置规则" in msg:
            return "builtin_rule"
        if "不存在" in msg:
            return "not_found"
        return "other"

    # is_system
    s = fresh_session()
    ok, msg = delete_category(s, leaf(s, "其他收入", "其他").id)
    cases.append({"id": "is_system", "expected": {"ok": ok, "reason": reason_category(msg)}})
    # non-leaf
    s = fresh_session()
    ok, msg = delete_category(s, leaf(s, "餐饮", "三餐").parent_id)
    cases.append({"id": "non_leaf", "expected": {"ok": ok, "reason": reason_category(msg)}})
    # referenced by transaction
    s = fresh_session()
    cat = leaf(s, "餐饮", "三餐")
    s.add(Transaction(amount=100, tx_type="expense", category_id=cat.id,
                      tx_date=date(2026, 1, 1), remark="x", pay_method="其他",
                      classification_source="manual"))
    s.commit()
    ok, msg = delete_category(s, cat.id)
    cases.append({"id": "referenced_by_transaction", "expected": {"ok": ok, "reason": reason_category(msg)}})
    # referenced by user rule
    s = fresh_session()
    cat = leaf(s, "餐饮", "三餐")
    s.add(UserRule(merchant_token="某商户", category_id=cat.id))
    s.commit()
    ok, msg = delete_category(s, cat.id)
    cases.append({"id": "referenced_by_user_rule", "expected": {"ok": ok, "reason": reason_category(msg)}})
    # referenced by builtin rule
    s = fresh_session()
    ok, msg = delete_category(s, leaf(s, "餐饮", "外卖").id)
    cases.append({"id": "referenced_by_builtin_rule", "expected": {"ok": ok, "reason": reason_category(msg)}})
    # unreferenced leaf allowed
    s = fresh_session()
    top = leaf(s, "餐饮", "三餐").parent_id
    temp = Category(name="临时子类", parent_id=top, sort_order=99, kind="expense", is_system=False)
    s.add(temp)
    s.commit()
    ok, msg = delete_category(s, temp.id)
    cases.append({"id": "unreferenced_leaf", "expected": {"ok": ok, "reason": reason_category(msg)}})
    # not found
    s = fresh_session()
    ok, msg = delete_category(s, "不存在")
    cases.append({"id": "not_found", "expected": {"ok": ok, "reason": reason_category(msg)}})
    return cases


def main():
    session = fresh_session()
    today = date(2026, 9, 7)

    normalize_cases = [
        {"input": "  ＭＥＩＴＵＡＮ 美团 ", "expected": classify_svc.normalize("  ＭＥＩＴＵＡＮ 美团 ")},
        {"input": "美团，外卖；", "expected": classify_svc.normalize("美团，外卖；")},
        {"input": "ＡＢＣ－１２３", "expected": classify_svc.normalize("ＡＢＣ－１２３")},
        {"input": "  多个   空格  ", "expected": classify_svc.normalize("  多个   空格  ")},
        {"input": "", "expected": classify_svc.normalize("")},
    ]

    amount_form = []
    for value_type, value in amount_form_cases():
        try:
            cents = parse_amount_to_cents(value)
            amount_form.append({"value_type": value_type, "value": value, "cents": cents, "error": False})
        except ValueError:
            amount_form.append({"value_type": value_type, "value": value, "cents": None, "error": True})

    amount_nl = []
    for text in amount_nl_cases():
        amount_nl.append({"input": text, "cents": llm_svc.parse_amount_from_text(text)})

    dates = []
    for text in date_cases():
        parsed, ambiguous = llm_svc.parse_date_from_text(text, today)
        dates.append({
            "input": text,
            "date": parsed.isoformat() if parsed else None,
            "ambiguous": ambiguous,
        })

    dedupe = []
    for case in dedupe_cases():
        s = fresh_session()
        flags = run_dedupe(s, case)
        dedupe.append({"id": case["id"], "existing": case["existing"],
                       "records": case["records"], "flags": flags})
        s.close()

    golden = {
        "_meta": {
            "generated_by": "tests/self/stage6_crossend_export.py",
            "today": today.isoformat(),
            "web_source_sha256": {path: _sha256(PROJECT_ROOT / path) for path in WEB_SOURCES},
            "builtin_rules_count": len(classify_svc.BUILTIN_RULES),
        },
        "normalize": normalize_cases,
        "amount_form": amount_form,
        "amount_nl": amount_nl,
        "date": dates,
        "category_tree": build_category_tree(session),
        "classify": classify_cases(session),
        "classify_keywords": keyword_cases(session),
        "classify_user_rules": user_rule_cases(session),
        "detect_merchant": [
            {"remark": remark, "expected": classify_svc.detect_merchant(remark)}
            for remark in detect_merchant_cases()
        ],
        "dedupe": dedupe,
        "model_semantics": model_semantics_cases(session),
        "delete_protection": delete_protection_cases(),
    }

    ASSETS_OUT.parent.mkdir(parents=True, exist_ok=True)
    GOLDEN_OUT.parent.mkdir(parents=True, exist_ok=True)
    ASSETS_OUT.write_text(
        json.dumps(build_rules_asset(), ensure_ascii=False, indent=2) + "\n",
        encoding="utf-8",
    )
    GOLDEN_OUT.write_text(
        json.dumps(golden, ensure_ascii=False, indent=1) + "\n",
        encoding="utf-8",
    )

    print(f"rules asset : {ASSETS_OUT} ({len(classify_svc.BUILTIN_RULES)} rules)")
    print(f"golden      : {GOLDEN_OUT}")
    print(f"cases       : normalize={len(normalize_cases)} amount_form={len(amount_form)} "
          f"amount_nl={len(amount_nl)} date={len(dates)} classify={len(golden['classify'])} "
          f"keywords={len(golden['classify_keywords'])} user_rules={len(golden['classify_user_rules'])} "
          f"dedupe={len(dedupe)} model={len(golden['model_semantics'])} delete={len(golden['delete_protection'])}")


if __name__ == "__main__":
    main()

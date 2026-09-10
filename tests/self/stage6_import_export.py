"""Stage 6.3 跨端金标生成器（导入 + 手动记账口径）。

用途：用 **Web 冻结实现** 跑固定合成 fixture 与固定用例，生成
`android/app/src/test/resources/crossend/import/golden_import.json` 与
`.../import/golden_manual.json`，并生成合成 fixture（微信 xlsx / 支付宝 csv）。

隐私：fixture 与金标全部为**合成数据**，不含任何真实账单内容（真实账单仅本地、不入库/不入 git）。
纪律：只读调用 Web 实现（importing/transaction/classify），不修改任何冻结材料；
金标机器生成、可重跑（fixture 已存在则不重写，避免字节churn）。
"""

import datetime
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

from openpyxl import Workbook  # noqa: E402
from sqlalchemy import create_engine, event  # noqa: E402
from sqlalchemy.orm import sessionmaker  # noqa: E402
from sqlalchemy.pool import StaticPool  # noqa: E402

from app.models import Base, Category, Transaction, UserRule  # noqa: E402
from app.services import importing as importing_svc  # noqa: E402
from app.services.category import seed_categories  # noqa: E402
from app.services.classify import _classify  # noqa: E402
from app.services.transaction import create_transaction, list_transactions, update_transaction  # noqa: E402

FIXTURE_DIR = PROJECT_ROOT / "android" / "app" / "src" / "test" / "resources" / "crossend" / "import"
WEB_SOURCES = [
    "app/services/importing.py",
    "app/services/classify.py",
    "app/services/category.py",
    "app/services/transaction.py",
    "app/models.py",
]


def _sha256(path: Path) -> str:
    return hashlib.sha256(path.read_bytes()).hexdigest()


def fresh_session():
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


def leaf_id(session, top_name, leaf_name):
    top = session.query(Category).filter(
        Category.name == top_name, Category.parent_id.is_(None)
    ).first()
    leaf = session.query(Category).filter(
        Category.name == leaf_name, Category.parent_id == top.id
    ).first()
    return leaf.id if leaf else None


def path_of(session, category_id):
    if category_id is None:
        return None
    leaf = session.get(Category, category_id)
    if leaf is None:
        return None
    top = session.get(Category, leaf.parent_id)
    return f"{top.name}·{leaf.name}" if top else leaf.name


def record_json(rec):
    return {
        "tx_date": rec["tx_date"].isoformat(),
        "tx_type": rec["tx_type"],
        "amount_cents": rec["amount_cents"],
        "remark": rec["remark"],
        "source": rec.get("source"),
        "counterparty": rec.get("counterparty"),
        "item": rec.get("item"),
    }


def tx_json(session, tx):
    return {
        "tx_date": tx.tx_date.isoformat(),
        "tx_type": tx.tx_type,
        "amount_cents": tx.amount,
        "category_path": path_of(session, tx.category_id),
        "source": tx.classification_source,
        "remark": tx.remark,
    }


def sort_key(tx):
    return (tx["tx_date"], tx["amount_cents"], tx["tx_type"], tx["category_path"] or "", tx["source"], tx["remark"] or "")


# ---------------- 合成 fixture ----------------

WEIGHT_HEADER = ["交易时间", "交易类型", "交易对方", "商品", "收/支", "金额(元)", "支付方式", "当前状态", "交易单号", "商户单号", "备注"]


def wechat_rows():
    return [
        [datetime.datetime(2026, 2, 1, 12, 0, 0), "商户消费", "美团外卖", "午餐订单", "支出", 30.0, "零钱", "支付成功", "A1", "", ""],
        [datetime.datetime(2026, 2, 2, 13, 0, 0), "转账", "朋友", "转账", "支出", 100.0, "零钱", "对方已收钱", "A2", "", ""],
        [datetime.datetime(2026, 2, 3, 14, 0, 0), "收款", "同事", "转账", "收入", 50.0, "零钱", "已存入零钱", "A3", "", ""],
        [datetime.datetime(2026, 2, 4, 15, 0, 0), "退款", "商家", "退货", "支出", 20.0, "零钱", "已全额退款", "A4", "", ""],
        [datetime.datetime(2026, 2, 5, 16, 0, 0), "退款", "商家", "退货", "收入", 30.0, "零钱", "已全额退款", "A5", "", ""],
        ["/", "提现", "零钱提现", "提现", "/", 200.0, "银行卡", "提现已到账", "A6", "", ""],
        [datetime.datetime(2026, 2, 7, 18, 0, 0), "转账", "家人", "转账", "支出", 15.0, "零钱", "已转账", "A7", "", ""],
        [datetime.datetime(2026, 2, 8, 19, 0, 0), "转账", "某友", "转账", "支出", 10.0, "零钱", "对方已退还", "A8", "", ""],
        ["不是日期", "商户消费", "某店", "x", "支出", 5.0, "零钱", "支付成功", "A9", "", ""],
        [datetime.datetime(2026, 2, 9, 20, 0, 0), "商户消费", "某小店", "无规则商户", "支出", "19.9", "零钱", "支付成功", "A10", "", ""],
    ]


def write_wechat_fixture(path: Path, rows):
    path.parent.mkdir(parents=True, exist_ok=True)
    if path.exists():
        return
    workbook = Workbook()
    sheet = workbook.active
    sheet.append(["微信支付账单明细"])
    sheet.append(["微信昵称：[测试]"])
    sheet.append(["起始时间：[2026-02-01] 终止时间：[2026-02-28]"])
    sheet.append(WEIGHT_HEADER)
    for row in rows:
        sheet.append(row)
    workbook.properties.created = datetime.datetime(2026, 1, 1)
    workbook.properties.modified = datetime.datetime(2026, 1, 1)
    workbook.save(path)
    workbook.close()


ALI_HEADER = ["交易时间", "交易分类", "交易对方", "对方账号", "商品说明", "收/支", "金额", "收/付款方式", "交易状态", "交易订单号", "商家订单号", "备注", ""]


def alipay_text():
    lines = [
        "支付宝交易明细表",
        "导出信息：",
        "姓名：测试用户",
        "交易时间,交易分类,交易对方,对方账号,商品说明,收/支,金额,收/付款方式,交易状态,交易订单号,商家订单号,备注,",
        "2026-01-01 10:00:00,餐饮美食,美团外卖,mei@x.com,\"外卖,订单\",支出,30.00,余额,交易成功,ORD1,,,",
        "2026-01-02 11:00:00,餐饮美食,肯德基,ken@x.com,套餐,支出,-45.50,余额,交易成功,ORD2,,,",
        "2026-01-03 12:00:00,转账红包,同事,同事账户,红包收款,收入,200,余额,交易成功,ORD3,,,",
        "2026-01-04 13:00:00,投资理财,余额宝,bao@x.com,转入,不计收支,1000,余额,交易成功,ORD4,,,",
        "2026-01-05 14:00:00,购物,淘宝,tb@x.com,退货退款,支出,50,余额,退款成功,ORD5,,,",
        "2026-01-06 15:00:00,转账,某人,xxx,转出,支出,10,余额,交易关闭,ORD6,,,",
        "2026-01-07,超市,沃尔玛,wal@x.com,日用品,支出,88.88,余额,交易成功,ORD7,,,",
        "2026-01-08 16:00:00,账户存取,支付宝小荷包(买菜钱),bag@x.com,支付宝小荷包-转入,支出,300,余额,交易成功,ORD8,,,",
        "2026-01-09 17:00:00,购物,某小店,s@x.com,无规则商户,支出,19.9,余额,交易成功,ORD9,,,",
    ]
    return "\n".join(lines) + "\n"


def write_text_fixture(path: Path, text: str, encoding="utf-8"):
    path.parent.mkdir(parents=True, exist_ok=True)
    if path.exists():
        return
    path.write_bytes(text.encode(encoding))


def write_bad_wechat_amount(path: Path):
    if path.exists():
        return
    workbook = Workbook()
    sheet = workbook.active
    sheet.append(WEIGHT_HEADER)
    sheet.append([datetime.datetime(2026, 2, 1, 12, 0, 0), "商户消费", "某店", "x", "支出", 12.345, "零钱", "支付成功", "B1", "", ""])
    workbook.properties.created = datetime.datetime(2026, 1, 1)
    workbook.properties.modified = datetime.datetime(2026, 1, 1)
    workbook.save(path)
    workbook.close()


def write_corrupt(path: Path):
    path.parent.mkdir(parents=True, exist_ok=True)
    if not path.exists():
        path.write_bytes(b"this is not a real xlsx file content")


# ---------------- 金标 ----------------

def parse_golden(path_name, parser, file: Path):
    try:
        records = parser(str(file))
        return {"file": path_name, "records": [record_json(r) for r in records]}
    except ValueError as exc:
        return {"file": path_name, "error": str(exc).split("：")[0][:40]}


def build_parse_golden():
    wx = FIXTURE_DIR / "wx_synthetic.xlsx"
    ali = FIXTURE_DIR / "ali_synthetic.csv"
    ali_gbk = FIXTURE_DIR / "ali_synthetic_gbk.csv"
    wx_bad = FIXTURE_DIR / "wx_bad_amount.xlsx"
    ali_bad = FIXTURE_DIR / "ali_bad_amount.csv"
    wx_corrupt = FIXTURE_DIR / "wx_corrupt.xlsx"
    ali_no_header = FIXTURE_DIR / "ali_no_header.csv"
    return {
        "wechat": parse_golden("import/wx_synthetic.xlsx", importing_svc.parse_wechat_xlsx, wx),
        "alipay_utf8": parse_golden("import/ali_synthetic.csv", importing_svc.parse_alipay_csv, ali),
        "alipay_gbk": parse_golden("import/ali_synthetic_gbk.csv", importing_svc.parse_alipay_csv, ali_gbk),
        "wechat_bad_amount": parse_golden("import/wx_bad_amount.xlsx", importing_svc.parse_wechat_xlsx, wx_bad),
        "alipay_bad_amount": parse_golden("import/ali_bad_amount.csv", importing_svc.parse_alipay_csv, ali_bad),
        "wechat_corrupt": parse_golden("import/wx_corrupt.xlsx", importing_svc.parse_wechat_xlsx, wx_corrupt),
        "alipay_no_header": parse_golden("import/ali_no_header.csv", importing_svc.parse_alipay_csv, ali_no_header),
    }


def combined_records():
    return (
        importing_svc.parse_wechat_xlsx(str(FIXTURE_DIR / "wx_synthetic.xlsx"))
        + importing_svc.parse_alipay_csv(str(FIXTURE_DIR / "ali_synthetic.csv"))
        + importing_svc.parse_alipay_csv(str(FIXTURE_DIR / "ali_synthetic_gbk.csv"))
    )


def existing_json():
    return [{
        "tx_date": "2026-02-01",
        "amount_cents": 3000,
        "tx_type": "expense",
        "remark": "美团外卖 午餐订单",
    }]


def seed_existing(session):
    cat = leaf_id(session, "餐饮", "三餐")
    for item in existing_json():
        session.add(Transaction(
            amount=item["amount_cents"], tx_type=item["tx_type"], category_id=cat,
            tx_date=date.fromisoformat(item["tx_date"]), remark=item["remark"],
            pay_method="其他", classification_source="manual",
        ))
    session.commit()


def build_preview_golden(records):
    session = fresh_session()
    seed_existing(session)
    preview = importing_svc.build_preview(session, records)
    labels = {}
    for leaf in session.query(Category).filter(Category.parent_id.isnot(None)).all():
        labels[leaf.id] = path_of(session, leaf.id)
    rows = []
    for rec, prow in zip(records, preview["rows"]):
        if rec["tx_type"] == "income":
            status, pending = "income_default", False
        else:
            result = _classify(session, rec["remark"], rec["amount_cents"], "expense")
            if result.get("category_id") and result.get("is_unclassified") is False:
                status, pending = labels.get(result["category_id"], "unclassified"), False
            else:
                status, pending = "unclassified", True
        rows.append({"duplicate": prow["duplicate"], "status": status, "pending": pending})
    return {
        "existing": existing_json(),
        "records": [record_json(r) for r in records],
        "expected": {
            "total": preview["total"],
            "expense_n": preview["expense_n"],
            "income_n": preview["income_n"],
            "expense_sum_cents": preview["expense_sum_cents"],
            "income_sum_cents": preview["income_sum_cents"],
            "duplicate_n": preview["duplicate_n"],
            "duplicate_sum_cents": preview["duplicate_sum_cents"],
            "pending_n": sum(1 for r in rows if r["pending"]),
            "rows": rows,
        },
    }


def build_import_golden(records):
    session = fresh_session()
    seed_existing(session)
    result = importing_svc.import_records(session, records)
    transactions = sorted(
        [tx_json(session, tx) for tx in session.query(Transaction).all()],
        key=sort_key,
    )
    return {
        "existing": existing_json(),
        "records": [record_json(r) for r in records],
        "expected": {
            "imported": result["imported"],
            "skipped": result["skipped"],
            "transactions": transactions,
        },
    }


def build_manual_golden():
    def resolve(session, path):
        if path is None:
            return None
        if "·" not in path:
            top = session.query(Category).filter(
                Category.name == path, Category.parent_id.is_(None)
            ).first()
            return top.id if top else None
        top_name, leaf_name = path.split("·")
        return leaf_id(session, top_name, leaf_name)

    create_cases = []

    def run_create(case_id, category_path=None, fallback_path=None, source_override=None, **kwargs):
        session = fresh_session()
        try:
            create_transaction(
                session,
                category_id=resolve(session, category_path),
                fallback_category_id=resolve(session, fallback_path),
                source_override=source_override,
                **kwargs,
            )
            tx = session.query(Transaction).one()
            create_cases.append({
                "id": case_id,
                "expected": {"ok": True, "category_path": path_of(session, tx.category_id),
                             "source": tx.classification_source},
            })
        except ValueError as exc:
            create_cases.append({"id": case_id, "expected": {"ok": False, "error": str(exc)[:40]}})

    run_create("manual_leaf", category_path="餐饮·三餐", amount=1500, tx_type="expense",
               tx_date=date(2026, 3, 1), remark="午饭", pay_method="其他", classification_method="manual")
    run_create("auto_hit", amount=3000, tx_type="expense", tx_date=date(2026, 3, 1),
               remark="美团外卖", pay_method="其他", classification_method="auto")
    run_create("auto_miss_with_fallback", fallback_path="其他·其他", amount=1000, tx_type="expense",
               tx_date=date(2026, 3, 1), remark="某不知名小店 xyz", pay_method="其他",
               classification_method="auto")
    run_create("auto_miss_without_fallback", amount=1000, tx_type="expense", tx_date=date(2026, 3, 1),
               remark="某不知名小店 xyz", pay_method="其他", classification_method="auto")
    run_create("income_auto_with_fallback", fallback_path="其他收入·其他", amount=100000,
               tx_type="income", tx_date=date(2026, 3, 1), remark="收到工资", pay_method="其他",
               classification_method="auto")
    run_create("amount_zero", category_path="餐饮·三餐", amount=0, tx_type="expense",
               tx_date=date(2026, 3, 1), remark="x", pay_method="其他", classification_method="manual")
    run_create("category_non_leaf", category_path="餐饮", amount=100, tx_type="expense",
               tx_date=date(2026, 3, 1), remark="x", pay_method="其他", classification_method="manual")
    run_create("category_kind_mismatch", category_path="工资薪酬·工资", amount=100, tx_type="expense",
               tx_date=date(2026, 3, 1), remark="x", pay_method="其他", classification_method="manual")
    run_create("source_override", category_path="餐饮·三餐", amount=100, tx_type="expense",
               tx_date=date(2026, 3, 1), remark="x", pay_method="其他", classification_method="manual",
               source_override="builtin_rule")

    # 编辑口径
    update_cases = []

    def base_session():
        s = fresh_session()
        create_transaction(s, amount=3000, tx_type="expense", tx_date=date(2026, 3, 1),
                           remark="美团外卖", pay_method="其他", classification_method="auto", category_id=None)
        return s

    def run_update(case_id, target_path=None, **kwargs):
        s = base_session()
        tx = s.query(Transaction).one()
        try:
            update_transaction(s, tx_id=tx.id, category_id=resolve(s, target_path), **kwargs)
            updated = s.query(Transaction).one()
            update_cases.append({
                "id": case_id,
                "expected": {
                    "ok": True,
                    "category_path": path_of(s, updated.category_id),
                    "source": updated.classification_source,
                    "user_rule": [{"token": r.merchant_token, "category_path": path_of(s, r.category_id)}
                                  for r in s.query(UserRule).all()],
                },
            })
        except ValueError as exc:
            update_cases.append({"id": case_id, "expected": {"ok": False, "error": str(exc)[:40]}})

    run_update("edit_amount_only_keeps_source", amount=3500, tx_date=date(2026, 3, 2),
               remark="美团外卖", pay_method="其他", classification_method="manual")
    run_update("edit_auto_reclassifies", amount=3000, tx_date=date(2026, 3, 1),
               remark="美团外卖", pay_method="其他", classification_method="auto")
    run_update("edit_manual_change_learns", amount=3000, tx_date=date(2026, 3, 1),
               remark="美团外卖", pay_method="其他", classification_method="manual",
               target_path="餐饮·三餐")
    run_update("edit_auto_miss_keeps", amount=3000, tx_date=date(2026, 3, 1),
               remark="某不知名小店 xyz", pay_method="其他", classification_method="auto")

    # 列表/筛选口径
    s = fresh_session()
    meal = resolve(s, "餐饮·三餐")
    takeout = resolve(s, "餐饮·外卖")
    salary = resolve(s, "工资薪酬·工资")
    dataset = [
        (300, "expense", date(2026, 3, 1), meal, "manual", "三餐A"),
        (100, "expense", date(2026, 3, 2), takeout, "builtin_rule", "美团外卖"),
        (50000, "income", date(2026, 3, 3), salary, "manual", "工资"),
        (200, "expense", date(2026, 3, 4), meal, "manual", "三餐B"),
    ]
    for amount, tx_type, tx_date, category_id, source, remark in dataset:
        create_transaction(s, amount=amount, tx_type=tx_type, tx_date=tx_date, remark=remark,
                           pay_method="其他", classification_method="manual", category_id=category_id,
                           source_override=source)

    def list_case(case_id, **kwargs):
        items, total, page, pages = list_transactions(s, **kwargs)
        list_cases.append({
            "id": case_id,
            "expected": {
                "total": total, "page": page, "pages": pages,
                "rows": [tx_json(s, tx) for tx in items],
            },
        })

    list_cases = []
    list_case("all")
    list_case("date_closed", start=date(2026, 3, 2), end=date(2026, 3, 3))
    list_case("by_category", category_id=meal)
    list_case("by_type", tx_type="income")
    list_case("page_2", page=2, page_size=2)

    return {
        "meal_category_path": "餐饮·三餐",
        "create": create_cases,
        "update": update_cases,
        "list": list_cases,
    }


def main():
    write_wechat_fixture(FIXTURE_DIR / "wx_synthetic.xlsx", wechat_rows())
    write_text_fixture(FIXTURE_DIR / "ali_synthetic.csv", alipay_text(), "utf-8")
    write_text_fixture(FIXTURE_DIR / "ali_synthetic_gbk.csv", alipay_text(), "gbk")
    write_text_fixture(FIXTURE_DIR / "ali_bad_amount.csv", alipay_text().replace("30.00", "12.345"), "utf-8")
    write_text_fixture(FIXTURE_DIR / "ali_no_header.csv", "随便一行,没有表头\n", "utf-8")
    write_bad_wechat_amount(FIXTURE_DIR / "wx_bad_amount.xlsx")
    write_corrupt(FIXTURE_DIR / "wx_corrupt.xlsx")

    records = combined_records()
    parse_golden_data = build_parse_golden()
    preview_golden = build_preview_golden(records)
    import_golden = build_import_golden(records)

    meta = {
        "generated_by": "tests/self/stage6_import_export.py",
        "web_source_sha256": {path: _sha256(PROJECT_ROOT / path) for path in WEB_SOURCES},
    }
    import_doc = {"_meta": meta, "parse": parse_golden_data, "preview": preview_golden, "import": import_golden}
    (FIXTURE_DIR / "golden_import.json").write_text(
        json.dumps(import_doc, ensure_ascii=False, indent=1) + "\n", encoding="utf-8"
    )

    manual_doc = {"_meta": meta, "manual": build_manual_golden()}
    (FIXTURE_DIR / "golden_manual.json").write_text(
        json.dumps(manual_doc, ensure_ascii=False, indent=1) + "\n", encoding="utf-8"
    )
    print("fixtures+golden written to", FIXTURE_DIR)
    print("parse files:", list(parse_golden_data.keys()))


if __name__ == "__main__":
    main()

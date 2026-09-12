"""首页 V1 截图取证：向**模拟器**里的 App 私有 SQLite 注入"演示数据"。

用途与边界（如实说明）：
- 本脚本只用于把首页截图渲染成"有数据"的样子，**注入的是演示数据，不是真实用户数据**；
- 不改 App 代码、不改业务口径、不参与任何测试断言；
- 不进入仓库的冻结材料；运行时只操作雷电模拟器（app 私有目录 + /data/local/tmp）。

数据口径（与参考图对齐，均为整数分）：
  余额 842650（¥8,426.50）；本月总预算 300000（¥3,000）；
  本月支出合计 218400（¥2,184）→ 还能花 ¥816；最近 5 笔按 tx_date DESC 渲染。

实现说明：Android 9 起 SQLite 默认走"兼容 WAL"，主库文件往往只有几 KB、内容在 -wal 里；
因此脚本会把 db/db-wal/db-shm 一起取回，本地 checkpoint 成自包含库，再回推到设备并清掉旧 WAL。

用法：
  python seed-demo-data.py <adb.exe> <serial> <workdir> "<device-date YYYY-MM-DD>"
"""

import base64
import sqlite3
import subprocess
import sys
import uuid
from datetime import datetime, timezone
from pathlib import Path

PKG = "com.bookkeeper.app"
DB_REL = "databases/bookkeeper.db"


def adb(adb_path: str, serial: str, *args: str, binary: bool = False):
    result = subprocess.run(
        [adb_path, "-s", serial, *args],
        stdout=subprocess.PIPE,
        stderr=subprocess.PIPE,
    )
    if result.returncode != 0 and not binary:
        raise SystemExit(f"adb failed: {args}\n{result.stderr.decode(errors='replace')}")
    return result


def pull_file(adb_path: str, serial: str, remote: str, local: Path) -> bool:
    """用 base64 传输（LDPlayer 的 adb 直传二进制会被破坏）。"""
    result = adb(adb_path, serial, "shell", f"run-as {PKG} base64 {remote}")
    text = result.stdout.decode("ascii", errors="ignore")
    if not text.strip():
        return False
    local.write_bytes(base64.b64decode("".join(text.split()), validate=True))
    return True


def push_file(adb_path: str, serial: str, local: Path, staged_remote: str, final_remote: str) -> None:
    """base64 中转：/data/local/tmp 只有 shell 能写，落地到 app 私有目录由 run-as 完成。"""
    encoded = base64.b64encode(local.read_bytes()).decode("ascii")
    staged = local.with_suffix(local.suffix + ".b64")
    staged.write_text(encoded, encoding="ascii")
    adb(adb_path, serial, "push", str(staged), staged_remote)
    adb(
        adb_path, serial, "shell",
        f"run-as {PKG} sh -c 'base64 -d {staged_remote} > {final_remote}'",
    )
    adb(adb_path, serial, "shell", "rm", "-f", staged_remote)


def main() -> int:
    adb_path, serial, workdir, today = sys.argv[1:5]
    work = Path(workdir)
    work.mkdir(parents=True, exist_ok=True)
    base_db = work / "base.db"
    seeded_db = work / "seeded.db"
    remote_dir = "databases"

    adb(adb_path, serial, "shell", "am", "force-stop", PKG)
    if not pull_file(adb_path, serial, DB_REL, base_db):
        raise SystemExit("拉取数据库失败")
    # 兼容 WAL：-wal/-shm 一并取回，保证本地能重放出完整内容
    for suffix in ("-wal", "-shm"):
        pull_file(adb_path, serial, f"{DB_REL}{suffix}", work / f"base.db{suffix}")

    conn = sqlite3.connect(base_db)
    cur = conn.cursor()
    version = cur.execute("SELECT value FROM app_meta WHERE key='schema_version'").fetchone()
    if not version or version[0] != "4":
        raise SystemExit(f"预期 schema v4，实际 {version}")
    # 校验设备日期与截图口径一致（演示数据按自然月分布）
    device_date = adb(adb_path, serial, "shell", "date", "+%Y-%m-%d").stdout.decode().strip()
    if device_date != today:
        raise SystemExit(f"设备日期 {device_date} 与脚本参数 {today} 不一致")

    def leaf(top: str, name: str) -> str:
        row = cur.execute(
            "SELECT c.id FROM categories c JOIN categories p ON p.id = c.parent_id "
            "WHERE p.name=? AND c.name=?",
            (top, name),
        ).fetchone()
        if row is None:
            raise SystemExit(f"缺少类目 {top}·{name}")
        return row[0]

    now = datetime.now(timezone.utc).strftime("%Y-%m-%d %H:%M:%S")
    day = datetime.strptime(today, "%Y-%m-%d")

    def date_of(offset: int) -> str:
        return (day.fromordinal(day.toordinal() - offset)).strftime("%Y-%m-%d")

    # id 刻意排序，使同日的"午餐"排在"地铁"之前（ORDER BY tx_date DESC, id DESC）
    rows = [
        ("seed-tx-09", 3_200, "expense", leaf("餐饮", "三餐"), date_of(0), "午餐", "微信"),
        ("seed-tx-08", 600, "expense", leaf("交通出行", "公共交通"), date_of(0), "地铁", "支付宝"),
        ("seed-tx-07", 8_800, "expense", leaf("娱乐休闲", "游戏"), date_of(1), "Steam", "支付宝"),
        ("seed-tx-06", 15_800, "expense", leaf("交通出行", "打车"), date_of(5), "打车", "微信"),
        ("seed-tx-05", 20_000, "expense", leaf("娱乐休闲", "影视音乐"), date_of(7), "电影票", "微信"),
        ("seed-tx-04", 50_000, "expense", leaf("购物消费", "日用品"), date_of(9), "日用品", "支付宝"),
        ("seed-tx-03", 120_000, "expense", leaf("居住缴费", "房租房贷"), date_of(11), "房租", "银行卡"),
        ("seed-tx-02", 5_000_000, "income", leaf("工资薪酬", "工资"), date_of(11), "工资", "银行卡"),
    ]
    cur.executemany(
        "INSERT OR REPLACE INTO transactions "
        "(id, amount, tx_type, category_id, tx_date, remark, pay_method, classification_source,"
        " created_at, updated_at) VALUES (?,?,?,?,?,?,?,?,?,?)",
        [(i, a, t, c, d, r, p, "manual", now, now) for i, a, t, c, d, r, p in rows],
    )
    spent = sum(a for _, a, t, *_ in rows if t == "expense")
    assert spent == 218_400, spent

    cur.execute(
        "INSERT OR REPLACE INTO account_balance (id, amount_cents, updated_at) VALUES ('current', ?, ?)",
        (842_650, now),
    )
    cur.execute("DELETE FROM budgets")
    cur.execute(
        "INSERT INTO budgets (id, scope_type, category_id, amount_cents, created_at, updated_at)"
        " VALUES (?, 'total', NULL, ?, ?, ?)",
        (uuid.uuid4().hex, 300_000, now, now),
    )
    conn.commit()
    conn.close()

    # 折叠成自包含库（WAL 内容落进主文件），再回推
    if seeded_db.exists():
        seeded_db.unlink()
    with sqlite3.connect(base_db) as source:
        source.execute("PRAGMA wal_checkpoint(TRUNCATE)")
        source.execute("VACUUM INTO ?", (str(seeded_db),))

    push_file(adb_path, serial, seeded_db, "/data/local/tmp/bk_seeded.db.b64", DB_REL)
    adb(adb_path, serial, "shell", "run-as", PKG, "rm", "-f",
        f"{remote_dir}/bookkeeper.db-wal", f"{remote_dir}/bookkeeper.db-shm",
        f"{remote_dir}/bookkeeper.db-journal")
    print(f"seeded: rows={len(rows)} spent={spent} budget=300000 balance=842650 db={seeded_db}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

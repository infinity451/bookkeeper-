// 账本 SQLite 结构（schema v4）——**与 Android 逐表逐列对齐**，本文件只放"结构与迁移计划"，
// 不执行任何数据库操作（打开/迁移/seed 在 `LedgerStore`）。
//
// 口径来源（只读基准）：
//   android/app/src/main/java/com/bookkeeper/app/data/db/LedgerSchema.kt
//   android/app/src/main/java/com/bookkeeper/app/data/db/LedgerDatabaseHelper.kt
// 一致性由 `ios/tools/verify_schema_parity.py` 逐表/逐列/索引/约束比对（Windows 与 CI 都能跑）。
//
// 纪律（不得自行更改）：
// - 金额一律 INTEGER（分）；日期 TEXT（YYYY-MM-DD）；时间 TEXT（UTC naive）；枚举 TEXT；
// - 外键由连接级 `PRAGMA foreign_keys=ON` 保证（删除保护依赖它）；
// - 迁移必须**显式逐版本**（1→2→3→4），未实现的迁移一律抛错，**禁止静默重建**、**禁止降级**。
import Foundation

/// 一条显式迁移（版本区间 + 该步要建的表 + 是否重跑 seed）。
public struct LedgerMigrationStep: Sendable, Equatable {
    public let fromVersion: Int
    public let toVersion: Int
    public let createsTables: [String]
    public let seedsCategories: Bool

    public init(fromVersion: Int, toVersion: Int, createsTables: [String], seedsCategories: Bool) {
        self.fromVersion = fromVersion
        self.toVersion = toVersion
        self.createsTables = createsTables
        self.seedsCategories = seedsCategories
    }
}

public enum LedgerSchema {

    /// schema 版本（对齐 Android `LedgerSchema.VERSION`）。
    public static let version = 4

    /// 本地库文件名（对齐 Android `LedgerDatabaseHelper.DATABASE_NAME`）。
    public static let databaseName = "bookkeeper.db"

    // MARK: - DDL（与 Android 对齐；`verify_schema_parity.py` 会逐条比对）

    /// 元数据表（Android 在 `LedgerDatabaseHelper.onCreate` 中建立；此处保持同一写法，不加 IF NOT EXISTS）。
    public static let createAppMeta = """
    CREATE TABLE app_meta (
        key TEXT PRIMARY KEY NOT NULL,
        value TEXT NOT NULL,
        updated_at TEXT NOT NULL
    )
    """

    public static let createCategories = """
    CREATE TABLE IF NOT EXISTS categories (
        id TEXT PRIMARY KEY NOT NULL,
        name TEXT NOT NULL,
        parent_id TEXT REFERENCES categories(id),
        sort_order INTEGER NOT NULL,
        kind TEXT NOT NULL,
        is_system INTEGER NOT NULL
    )
    """

    public static let createTransactions = """
    CREATE TABLE IF NOT EXISTS transactions (
        id TEXT PRIMARY KEY NOT NULL,
        amount INTEGER NOT NULL,
        tx_type TEXT NOT NULL,
        category_id TEXT NOT NULL REFERENCES categories(id),
        tx_date TEXT NOT NULL,
        remark TEXT,
        pay_method TEXT NOT NULL,
        classification_source TEXT NOT NULL,
        created_at TEXT NOT NULL,
        updated_at TEXT NOT NULL
    )
    """

    public static let createIndexTransactionsTxDate =
        "CREATE INDEX IF NOT EXISTS ix_transactions_tx_date ON transactions(tx_date)"

    public static let createIndexTransactionsCategoryId =
        "CREATE INDEX IF NOT EXISTS ix_transactions_category_id ON transactions(category_id)"

    public static let createUserRules = """
    CREATE TABLE IF NOT EXISTS user_rules (
        id TEXT PRIMARY KEY NOT NULL,
        merchant_token TEXT NOT NULL UNIQUE,
        category_id TEXT NOT NULL REFERENCES categories(id),
        created_at TEXT NOT NULL,
        updated_at TEXT NOT NULL
    )
    """

    public static let createBudgets = """
    CREATE TABLE IF NOT EXISTS budgets (
        id TEXT PRIMARY KEY NOT NULL,
        scope_type TEXT NOT NULL,
        category_id TEXT REFERENCES categories(id) ON DELETE SET NULL,
        amount_cents INTEGER NOT NULL,
        created_at TEXT NOT NULL,
        updated_at TEXT NOT NULL,
        UNIQUE(scope_type, category_id)
    )
    """

    public static let createIndexBudgetsCategoryId =
        "CREATE INDEX IF NOT EXISTS ix_budgets_category_id ON budgets(category_id)"

    public static let createBalance = """
    CREATE TABLE IF NOT EXISTS account_balance (
        id TEXT PRIMARY KEY NOT NULL,
        amount_cents INTEGER NOT NULL,
        updated_at TEXT NOT NULL
    )
    """

    // MARK: - 建表分组（与 Android 的 createXxxTable() 一一对应）

    /// 对应 Android `LedgerSchema.createLedgerTables(db)`（v2 引入：三表 + 两个索引）。
    public static let ledgerTableStatements: [String] = [
        createCategories,
        createTransactions,
        createIndexTransactionsTxDate,
        createIndexTransactionsCategoryId,
        createUserRules,
    ]

    /// 对应 Android `LedgerSchema.createBudgetsTable(db)`（v3 引入）。
    public static let budgetsTableStatements: [String] = [
        createBudgets,
        createIndexBudgetsCategoryId,
    ]

    /// 对应 Android `LedgerSchema.createBalanceTable(db)`（v4 引入）。
    public static let balanceTableStatements: [String] = [
        createBalance,
    ]

    // MARK: - 显式迁移计划

    /// 与 Android `LedgerDatabaseHelper.onUpgrade` 的三段显式迁移一一对应；
    /// 未列入本表的版本跳变一律视为"未实现迁移"，必须抛错（调用方负责），不得静默重建。
    public static let migrationSteps: [LedgerMigrationStep] = [
        LedgerMigrationStep(fromVersion: 1, toVersion: 2, createsTables: ["categories", "transactions", "user_rules"], seedsCategories: true),
        LedgerMigrationStep(fromVersion: 2, toVersion: 3, createsTables: ["budgets"], seedsCategories: false),
        LedgerMigrationStep(fromVersion: 3, toVersion: 4, createsTables: ["account_balance"], seedsCategories: false),
    ]

    /// 是否支持从 `oldVersion` 迁到 `newVersion`（只支持本表列出的单步区间，且不支持降级）。
    public static func supportsMigration(from oldVersion: Int, to newVersion: Int) -> Bool {
        guard newVersion >= oldVersion, newVersion <= version else { return false }
        return migrationSteps.contains { $0.fromVersion == oldVersion && $0.toVersion == newVersion }
    }
}

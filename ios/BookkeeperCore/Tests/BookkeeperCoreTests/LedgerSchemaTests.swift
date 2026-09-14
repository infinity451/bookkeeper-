// iOS-1 / 1a：账本库结构、**真实迁移**、seed 幂等、外键约束与健康自检。
//
// 说明：
// - 本文件用系统 SQLite3 直接构造"历史版本库"（v1/v2/v3），再交由 `LedgerStore` 执行真实迁移；
// - 外键负例是**真实 SQLite 约束**（并附"未开启外键时同一插入会成功"的对照，证明约束来自 SQLite 而非本代码）；
// - 本机（Windows）无法运行这些用例；权威结果来自 Codemagic/macOS 的 `swift test`。
import SQLite3
import XCTest
@testable import BookkeeperCore

final class LedgerSchemaTests: XCTestCase {

    private var workDir: URL!

    override func setUpWithError() throws {
        workDir = FileManager.default.temporaryDirectory.appendingPathComponent("bk-ledger-\(UUID().uuidString)")
        try FileManager.default.createDirectory(at: workDir, withIntermediateDirectories: true)
    }

    override func tearDownWithError() throws {
        if let workDir { try? FileManager.default.removeItem(at: workDir) }
    }

    private func databasePath(_ name: String = "bookkeeper.db") -> String {
        workDir.appendingPathComponent(name).path
    }

    // MARK: - 用原生 SQLite3 构造历史版本库（模拟 Android 侧 v1/v2/v3 的既有库）

    private func makeLegacyDatabase(path: String,
                                    version: Int,
                                    withLedgerTables: Bool,
                                    withBudgets: Bool,
                                    withBalance: Bool) throws {
        var db: OpaquePointer?
        XCTAssertEqual(sqlite3_open(path, &db), SQLITE_OK)
        guard let db else { return XCTFail("无法创建历史版本库") }
        defer { sqlite3_close_v2(db) }

        try exec(db, LedgerSchema.createAppMeta)
        try exec(db, "INSERT INTO app_meta(key, value, updated_at) VALUES('schema_version', '\(version)', datetime('now'))")
        if withLedgerTables { for sql in LedgerSchema.ledgerTableStatements { try exec(db, sql) } }
        if withBudgets { for sql in LedgerSchema.budgetsTableStatements { try exec(db, sql) } }
        if withBalance { for sql in LedgerSchema.balanceTableStatements { try exec(db, sql) } }
    }

    private func exec(_ db: OpaquePointer, _ sql: String) throws {
        var message: UnsafeMutablePointer<CChar>?
        guard sqlite3_exec(db, sql, nil, nil, &message) == SQLITE_OK else {
            let text = message.map { String(cString: $0) } ?? "exec failed"
            sqlite3_free(message)
            throw NSError(domain: "LedgerSchemaTests", code: Int(sqlite3_errcode(db)),
                          userInfo: [NSLocalizedDescriptionKey: text])
        }
    }

    // MARK: - 正例

    func testFreshDatabaseCreatesV4SchemaAndSeeds91Categories() throws {
        let store = try LedgerStore(path: databasePath())
        defer { store.close() }

        let report = store.healthCheck()
        XCTAssertTrue(report.isHealthy, "新建库应健康：\(report.problems)")
        XCTAssertEqual(report.schemaVersion, 4)
        XCTAssertTrue(report.foreignKeysEnabled)
        XCTAssertEqual(report.categoryCount, CategorySeed.nodeCount)
        XCTAssertEqual(report.presentTables.sorted(), LedgerHealthReport.requiredTables.sorted())
    }

    func testSeedingIsIdempotentAcrossRepeatedCallsAndReopen() throws {
        let path = databasePath()
        let store = try LedgerStore(path: path)
        XCTAssertEqual(try store.categoryCount(), 91)
        XCTAssertEqual(try store.seedCategoriesIfNeeded(), 0, "第二次 seed 不应插入任何行")
        XCTAssertEqual(try store.seedCategoriesIfNeeded(), 0, "第三次 seed 同样不应插入")
        XCTAssertEqual(try store.categoryCount(), 91)
        store.close()

        let reopened = try LedgerStore(path: path)
        defer { reopened.close() }
        XCTAssertEqual(try reopened.seedCategoriesIfNeeded(), 0, "重开后再 seed 仍不应插入")
        XCTAssertEqual(try reopened.categoryCount(), 91)
        XCTAssertEqual(
            try reopened.scalarInt("SELECT COUNT(*) FROM (SELECT name, parent_id, kind FROM categories GROUP BY name, parent_id, kind)"),
            91,
            "按 (name, parent_id, kind) 分组后不应有重复"
        )
    }

    func testMigrationFromV1ToV4RunsRealSteps() throws {
        let path = databasePath()
        try makeLegacyDatabase(path: path, version: 1, withLedgerTables: false, withBudgets: false, withBalance: false)

        let store = try LedgerStore(path: path)
        defer { store.close() }
        XCTAssertEqual(try store.currentSchemaVersion(), 4)
        XCTAssertTrue(store.healthCheck().isHealthy, "\(store.healthCheck().problems)")
        XCTAssertEqual(try store.categoryCount(), 91)
    }

    func testMigrationFromV2ToV4RunsRealSteps() throws {
        let path = databasePath()
        try makeLegacyDatabase(path: path, version: 2, withLedgerTables: true, withBudgets: false, withBalance: false)

        let store = try LedgerStore(path: path)
        defer { store.close() }
        XCTAssertEqual(try store.currentSchemaVersion(), 4)
        XCTAssertTrue(try store.tableExists("budgets"), "2→3 应真实建出 budgets")
        XCTAssertTrue(try store.tableExists("account_balance"), "3→4 应真实建出 account_balance")
        XCTAssertTrue(store.healthCheck().isHealthy, "\(store.healthCheck().problems)")
    }

    func testMigrationFromV3ToV4RunsRealSteps() throws {
        let path = databasePath()
        try makeLegacyDatabase(path: path, version: 3, withLedgerTables: true, withBudgets: true, withBalance: false)

        let store = try LedgerStore(path: path)
        defer { store.close() }
        XCTAssertEqual(try store.currentSchemaVersion(), 4)
        XCTAssertTrue(try store.tableExists("account_balance"), "3→4 应建出 account_balance")
        XCTAssertTrue(store.healthCheck().isHealthy, "\(store.healthCheck().problems)")
    }

    // MARK: - 失败路径

    func testUnsupportedMigrationRangeFailsInsteadOfRebuilding() throws {
        let path = databasePath()
        try makeLegacyDatabase(path: path, version: 0, withLedgerTables: false, withBudgets: false, withBalance: false)

        XCTAssertThrowsError(try LedgerStore(path: path)) { error in
            guard case LedgerStoreError.unsupportedMigration(let from, let to) = error else {
                return XCTFail("期望 unsupportedMigration，实际 \(error)")
            }
            XCTAssertEqual(from, 0)
            XCTAssertEqual(to, LedgerSchema.version)
        }
        // 未迁移成功时，不得偷偷把库重建/改成 v4
        XCTAssertEqual(try readSchemaVersionDirect(path: path), 0)
    }

    func testDowngradeIsRefused() throws {
        let path = databasePath()
        try makeLegacyDatabase(path: path, version: 5, withLedgerTables: true, withBudgets: true, withBalance: true)

        XCTAssertThrowsError(try LedgerStore(path: path)) { error in
            guard case LedgerStoreError.downgradeRefused(let found, let supported) = error else {
                return XCTFail("期望 downgradeRefused，实际 \(error)")
            }
            XCTAssertEqual(found, 5)
            XCTAssertEqual(supported, 4)
        }
        XCTAssertEqual(try readSchemaVersionDirect(path: path), 5, "被拒后不得改动原库版本")
    }

    func testForeignKeysAreEnforcedBySQLiteNotByOurCode() throws {
        let path = databasePath()
        let store = try LedgerStore(path: path)
        defer { store.close() }

        let orphan = """
        INSERT INTO transactions(id, amount, tx_type, category_id, tx_date, remark, pay_method, classification_source, created_at, updated_at)
        VALUES('tx-orphan', 100, 'expense', 'no-such-category', '2026-09-14', NULL, '微信', 'manual', '2026-09-14 00:00:00', '2026-09-14 00:00:00')
        """
        XCTAssertThrowsError(try store.execute(orphan), "外键违规必须被 SQLite 拒绝") { error in
            guard case LedgerStoreError.statementFailed(_, let code) = error else {
                return XCTFail("期望 statementFailed，实际 \(error)")
            }
            XCTAssertEqual(code & 0xFF, SQLITE_CONSTRAINT, "应命中 SQLITE_CONSTRAINT（真实约束错误码）")
        }

        // 对照：同一个库、同一条 SQL，在**未开启外键**的连接上必须成功 —— 证明约束来自 PRAGMA + SQLite。
        var control: OpaquePointer?
        XCTAssertEqual(sqlite3_open(path, &control), SQLITE_OK)
        guard let control else { return XCTFail("无法打开对照连接") }
        defer { sqlite3_close_v2(control) }
        XCTAssertEqual(try controlScalar(control, "PRAGMA foreign_keys"), 0, "对照连接默认关闭外键")
        try exec(control, orphan)   // 不抛错即成功
        XCTAssertEqual(try controlScalar(control, "SELECT COUNT(*) FROM transactions"), 1)
    }

    func testHealthCheckReportsProblemsWhenCategoriesAreMissing() throws {
        let store = try LedgerStore(path: databasePath())
        defer { store.close() }
        XCTAssertTrue(store.healthCheck().isHealthy)

        try store.execute("DELETE FROM categories")
        let report = store.healthCheck()
        XCTAssertFalse(report.isHealthy)
        XCTAssertTrue(report.problems.contains { $0.contains("预置类目数不正确") }, "\(report.problems)")
    }

    // MARK: - 本地优先

    func testDatabaseFileIsExcludedFromSystemBackup() throws {
        let store = try LedgerStore(path: databasePath())
        defer { store.close() }
        XCTAssertGreaterThanOrEqual(store.markFilesExcludedFromSystemBackup(), 1, "库文件应被标记为不参与系统/iCloud 备份")
    }

    /// P2-1 接线证据：**只打开 store**（不手工调用保护 API），库文件就应已被排除系统/iCloud 备份。
    func testOpeningStoreWiresLocalFirstProtections() throws {
        let path = databasePath()
        let store = try LedgerStore(path: path)
        defer { store.close() }

        let url = URL(fileURLWithPath: path)
        let values = try url.resourceValues(forKeys: [.isExcludedFromBackupKey])
        XCTAssertEqual(values.isExcludedFromBackup, true, "打开库之后应已排除系统/iCloud 备份（生产路径接线）")
    }

    func testFileProtectionFlagFollowsPlatform() throws {
        let store = try LedgerStore(path: databasePath())
        defer { store.close() }
        #if os(macOS)
        XCTAssertFalse(store.applyFileProtectionIfSupported(), "macOS 无 Data Protection 属性（iOS 上才生效）")
        #else
        XCTAssertTrue(store.applyFileProtectionIfSupported())
        #endif
    }

    // MARK: - 辅助

    private func readSchemaVersionDirect(path: String) throws -> Int? {
        var db: OpaquePointer?
        XCTAssertEqual(sqlite3_open(path, &db), SQLITE_OK)
        guard let db else { return nil }
        defer { sqlite3_close_v2(db) }
        return try controlScalar(db, "SELECT value FROM app_meta WHERE key='schema_version'")
    }

    private func controlScalar(_ db: OpaquePointer, _ sql: String) throws -> Int? {
        var statement: OpaquePointer?
        guard sqlite3_prepare_v2(db, sql, -1, &statement, nil) == SQLITE_OK else {
            throw NSError(domain: "LedgerSchemaTests", code: Int(sqlite3_errcode(db)))
        }
        defer { sqlite3_finalize(statement) }
        switch sqlite3_step(statement) {
        case SQLITE_ROW: return Int(sqlite3_column_int64(statement, 0))
        case SQLITE_DONE: return nil
        default: throw NSError(domain: "LedgerSchemaTests", code: Int(sqlite3_errcode(db)))
        }
    }
}

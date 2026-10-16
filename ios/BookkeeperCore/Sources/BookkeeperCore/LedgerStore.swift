// 账本本地库的打开/迁移/seed/健康自检（系统 SQLite3，零第三方依赖）。
//
// 纪律（对齐 Android `LedgerDatabaseHelper` + `LedgerSchema`，与 `docs/taskbooks/IOS-TASKBOOK.md` §四 iOS-1）：
// - **每个连接** `PRAGMA foreign_keys=ON`（删除保护/级联依赖它）；
// - 迁移**逐版本显式执行**（1→2→3→4）：未实现的区间、版本回退一律**抛错**；
// - **不允许**通过删除/重建数据库、静默重建 schema 来"绕过"迁移；
// - 顺序固定：打开 → 外键 ON → 读版本 → 迁移 → seed（幂等）→ 健康自检；
// - 本地优先：库文件与 `-wal`/`-shm` 排除系统/iCloud 备份；iOS 上附加文件保护等级。
import Foundation
import SQLite3

private let ledgerSQLiteTransient = unsafeBitCast(-1, to: sqlite3_destructor_type.self)

public enum LedgerStoreError: Error, Equatable {
    case openFailed(message: String, code: Int32)
    case statementFailed(message: String, code: Int32)
    case schemaVersionMissing
    case unsupportedMigration(from: Int, to: Int)
    case downgradeRefused(found: Int, supported: Int)
    case unhealthy(problems: [String])
}

/// 健康自检结果（`problems` 非空即视为不健康）。
public struct LedgerHealthReport: Sendable, Equatable {
    public let schemaVersion: Int?
    public let foreignKeysEnabled: Bool
    public let presentTables: [String]
    public let categoryCount: Int
    public let problems: [String]

    public var isHealthy: Bool { problems.isEmpty }

    /// 健康自检必须覆盖的 6 张表（含 Android 侧用于记录版本的 `app_meta`）。
    public static let requiredTables = [
        "app_meta", "categories", "transactions", "user_rules", "budgets", "account_balance",
    ]
}

public final class LedgerStore {

    public let path: String
    private var handle: OpaquePointer?

    /// 打开（或新建）账本库，并完成：外键 ON → 迁移 → seed → 健康自检。
    /// 任一步失败都会抛错（不静默降级、不重建数据库）。
    public init(path: String) throws {
        self.path = path
        var db: OpaquePointer?
        let flags = SQLITE_OPEN_READWRITE | SQLITE_OPEN_CREATE | SQLITE_OPEN_FULLMUTEX
        guard sqlite3_open_v2(path, &db, flags, nil) == SQLITE_OK, let opened = db else {
            let message = db.map { String(cString: sqlite3_errmsg($0)) } ?? "sqlite3_open_v2 failed"
            if let db { sqlite3_close_v2(db) }
            throw LedgerStoreError.openFailed(message: message, code: db.map { sqlite3_errcode($0) } ?? -1)
        }
        self.handle = opened

        do {
            try enableForeignKeys()
            try prepareSchema()
            try seedCategoriesIfNeeded()
            let report = healthCheck()
            if !report.isHealthy { throw LedgerStoreError.unhealthy(problems: report.problems) }
            // P2-1 接线：打开成功（结构已就绪、seed 完成、健康自检通过）后，立即在**生产路径**执行本地优先保护，
            // 复用既有实现（不重复实现、不新增失败路径）：两个 API 的既有语义是"尽力执行并回报结果"，
            // 因此这里只调用、不吞错也不改语义。
            applyLocalFirstProtectionsOnOpen()
        } catch {
            sqlite3_close_v2(opened)
            self.handle = nil
            throw error
        }
    }

    deinit { close() }

    public func close() {
        if let handle {
            sqlite3_close_v2(handle)
            self.handle = nil
        }
    }

    // MARK: - 连接级设置

    /// 每个连接都必须启用外键（SQLite 默认关闭）。
    public func enableForeignKeys() throws {
        try execute("PRAGMA foreign_keys=ON")
    }

    /// 当前连接的外键开关状态（健康自检与测试用）。
    public func foreignKeysEnabled() throws -> Bool {
        (try scalarInt("PRAGMA foreign_keys")) == 1
    }

    // MARK: - 建表与迁移

    /// 全新库 → 直接建 v4 结构；已有库 → **按显式计划逐版本迁移**（不做 drop/recreate）。
    func prepareSchema() throws {
        if try !tableExists("app_meta") {
            // onCreate：全新数据库（不是"重建"已有库）。
            try execute(LedgerSchema.createAppMeta)
            try setSchemaVersion(LedgerSchema.version)
            for statement in LedgerSchema.ledgerTableStatements { try execute(statement) }
            for statement in LedgerSchema.budgetsTableStatements { try execute(statement) }
            for statement in LedgerSchema.balanceTableStatements { try execute(statement) }
            return
        }

        guard let storedVersion = try currentSchemaVersion() else {
            throw LedgerStoreError.schemaVersionMissing
        }
        if storedVersion > LedgerSchema.version {
            throw LedgerStoreError.downgradeRefused(found: storedVersion, supported: LedgerSchema.version)
        }
        var version = storedVersion
        while version < LedgerSchema.version {
            guard let step = LedgerSchema.migrationSteps.first(where: { $0.fromVersion == version }) else {
                throw LedgerStoreError.unsupportedMigration(from: version, to: LedgerSchema.version)
            }
            for statement in try statements(forMigration: step) { try execute(statement) }
            version = step.toVersion
            try setSchemaVersion(version)
        }
    }

    /// 迁移步骤 → 实际要执行的 DDL 分组（与 Android `onUpgrade` 的分支一一对应）。
    private func statements(forMigration step: LedgerMigrationStep) throws -> [String] {
        switch step.toVersion {
        case 2: return LedgerSchema.ledgerTableStatements
        case 3: return LedgerSchema.budgetsTableStatements
        case 4: return LedgerSchema.balanceTableStatements
        default: throw LedgerStoreError.unsupportedMigration(from: step.fromVersion, to: step.toVersion)
        }
    }

    public func currentSchemaVersion() throws -> Int? {
        try scalarInt("SELECT value FROM app_meta WHERE key='schema_version'")
    }

    private func setSchemaVersion(_ version: Int) throws {
        try execute("INSERT INTO app_meta(key, value, updated_at) VALUES('schema_version', '\(version)', datetime('now')) " +
                    "ON CONFLICT(key) DO UPDATE SET value=excluded.value, updated_at=excluded.updated_at")
    }

    // MARK: - 预置类目 seed（幂等）

    /// 幂等写入 91 个预置类目：按 (name, parent_id IS NULL, kind) / (name, parent_id, kind) 查重后才插入。
    /// 重复调用不会产生重复行（与 Android `LedgerSchema.seedCategories` 同语义）。
    @discardableResult
    public func seedCategoriesIfNeeded() throws -> Int {
        var inserted = 0
        for (topIndex, top) in CategorySeed.tops.enumerated() {
            let topId: String
            if let existing = try findCategoryId(name: top.name, parentId: nil, kind: top.kind.rawValue) {
                topId = existing
            } else {
                topId = Self.newID()
                try insertCategory(id: topId, name: top.name, parentId: nil, sortOrder: topIndex,
                                   kind: top.kind.rawValue, isSystem: top.isSystem)
                inserted += 1
            }
            for (leafIndex, leaf) in top.leaves.enumerated() {
                if try findCategoryId(name: leaf.name, parentId: topId, kind: top.kind.rawValue) == nil {
                    try insertCategory(id: Self.newID(), name: leaf.name, parentId: topId, sortOrder: leafIndex,
                                       kind: top.kind.rawValue, isSystem: leaf.isSystem)
                    inserted += 1
                }
            }
        }
        return inserted
    }

    public func categoryCount() throws -> Int {
        (try scalarInt("SELECT COUNT(*) FROM categories")) ?? 0
    }

    private func findCategoryId(name: String, parentId: String?, kind: String) throws -> String? {
        // 注意：两个分支的占位符顺序必须一致，绑定索引才能固定为 1=name / 2=kind / 3=parentId。
        // 首次失败根因：`parent_id IS NULL` 分支只有 2 个占位符，却把 kind 绑到索引 3 →
        // sqlite3_bind_text 返回 SQLITE_RANGE（当时未检查）→ kind 占位符保持 NULL → `kind=NULL` 永不成立 →
        // 每次 seed 都查不到已有一级类目，于是重复插入 91 条（91→182→273→364）。
        let sql = parentId == nil
            ? "SELECT id FROM categories WHERE name=? AND kind=? AND parent_id IS NULL"
            : "SELECT id FROM categories WHERE name=? AND kind=? AND parent_id=?"
        var statement: OpaquePointer?
        guard sqlite3_prepare_v2(db, sql, -1, &statement, nil) == SQLITE_OK else { throw lastError() }
        defer { sqlite3_finalize(statement) }
        try bindText(statement, 1, name)
        try bindText(statement, 2, kind)
        if let parentId {
            try bindText(statement, 3, parentId)
        }
        guard sqlite3_step(statement) == SQLITE_ROW else { return nil }
        guard let text = sqlite3_column_text(statement, 0) else { return nil }
        return String(cString: text)
    }

    /// 绑定文本参数；**绑定失败必须抛错**（索引越界等会返回 SQLITE_RANGE）。
    /// 为什么必须检查：SQLite 在越界时只是"忽略这次绑定"，若吞掉返回值，占位符会静默变 NULL，
    /// 查询条件失效却不报错（本轮 seed 非幂等就是这么发生的）。
    private func bindText(_ statement: OpaquePointer?, _ index: Int32, _ value: String) throws {
        guard sqlite3_bind_text(statement, index, value, -1, ledgerSQLiteTransient) == SQLITE_OK else {
            throw lastError()
        }
    }

    private func insertCategory(id: String, name: String, parentId: String?, sortOrder: Int,
                                kind: String, isSystem: Bool) throws {
        let sql = "INSERT INTO categories(id, name, parent_id, sort_order, kind, is_system) VALUES(?,?,?,?,?,?)"
        var statement: OpaquePointer?
        guard sqlite3_prepare_v2(db, sql, -1, &statement, nil) == SQLITE_OK else { throw lastError() }
        defer { sqlite3_finalize(statement) }
        try bindText(statement, 1, id)
        try bindText(statement, 2, name)
        if let parentId {
            try bindText(statement, 3, parentId)
        } else {
            sqlite3_bind_null(statement, 3)
        }
        sqlite3_bind_int64(statement, 4, Int64(sortOrder))
        sqlite3_bind_text(statement, 5, kind, -1, ledgerSQLiteTransient)
        sqlite3_bind_int(statement, 6, isSystem ? 1 : 0)
        guard sqlite3_step(statement) == SQLITE_DONE else { throw lastError() }
    }

    // MARK: - 健康自检

    /// 健康自检：表齐全 + 外键 ON + schema v4 + 类目数 = 91。返回报告（不抛错），调用方决定是否失败。
    public func healthCheck() -> LedgerHealthReport {
        var problems: [String] = []
        var present: [String] = []
        for table in LedgerHealthReport.requiredTables {
            let exists = (try? tableExists(table)) ?? false
            if exists { present.append(table) } else { problems.append("缺少表：\(table)") }
        }
        let foreignKeys = (try? foreignKeysEnabled()) ?? false
        if !foreignKeys { problems.append("外键未启用（PRAGMA foreign_keys 应为 1）") }
        // 注意：`currentSchemaVersion()` 本身返回 `Int?`，`try?` 会再包一层 → 这里显式展平，避免嵌套可选。
        let versionValue: Int? = (try? currentSchemaVersion()).flatMap { $0 }
        if versionValue != LedgerSchema.version {
            problems.append("schema 版本不正确：期望 \(LedgerSchema.version)，实际 \(String(describing: versionValue))")
        }
        let categories = (try? categoryCount()) ?? -1
        if categories != CategorySeed.nodeCount {
            problems.append("预置类目数不正确：期望 \(CategorySeed.nodeCount)，实际 \(categories)")
        }
        return LedgerHealthReport(
            schemaVersion: versionValue,
            foreignKeysEnabled: foreignKeys,
            presentTables: present,
            categoryCount: categories,
            problems: problems
        )
    }

    // MARK: - 本地优先（D4：账本默认始终留在设备）

    /// 打开成功后的本地优先保护（P2-1 接线点）：对库文件执行备份排除 + （iOS）文件保护等级。
    private func applyLocalFirstProtectionsOnOpen() {
        markFilesExcludedFromSystemBackup()
        applyFileProtectionIfSupported()
    }

    /// 把库文件与 `-wal`/`-shm` 标记为**不参与系统/iCloud 备份**（`isExcludedFromBackup`）。
    /// 返回实际被标记（读了回去确认为 true）的文件数。
    @discardableResult
    public func markFilesExcludedFromSystemBackup() -> Int {
        var marked = 0
        for candidate in [path, path + "-wal", path + "-shm"] where FileManager.default.fileExists(atPath: candidate) {
            var url = URL(fileURLWithPath: candidate)
            var values = URLResourceValues()
            // 注意 Foundation 有两套命名空间，不能混用：
            // - 「值」属性：`URLResourceValues.isExcludedFromBackup`
            // - 「键」常量：`URLResourceKey.isExcludedFromBackupKey`（带 Key 后缀）
            // 首次 macOS CI 编译失败即因把键写成了 `.isExcludedFromBackup`。
            values.isExcludedFromBackup = true
            guard (try? url.setResourceValues(values)) != nil else { continue }
            if let readBack = try? url.resourceValues(forKeys: [.isExcludedFromBackupKey]),
               readBack.isExcludedFromBackup == true {
                marked += 1
            }
        }
        return marked
    }

    /// iOS：设置文件保护等级（不低于"首次解锁后可访问"）。macOS 上无该属性，返回 false（调用方按平台处理）。
    @discardableResult
    public func applyFileProtectionIfSupported() -> Bool {
        #if os(iOS)
        let attributes: [FileAttributeKey: Any] = [.protectionKey: FileProtectionType.completeUntilFirstUserAuthentication]
        return (try? FileManager.default.setAttributes(attributes, ofItemAtPath: path)) != nil
        #else
        return false
        #endif
    }

    // MARK: - 测试/内部辅助

    func tableExists(_ table: String) throws -> Bool {
        let count = try scalarInt("SELECT COUNT(*) FROM sqlite_master WHERE type='table' AND name='\(table)'")
        return (count ?? 0) > 0
    }

    /// 供测试与后续服务层复用的"直接执行 SQL"（无参数）；失败抛 SQLite 错误。
    public func execute(_ sql: String) throws {
        var errorMessage: UnsafeMutablePointer<CChar>?
        guard sqlite3_exec(db, sql, nil, nil, &errorMessage) == SQLITE_OK else {
            let message = errorMessage.map { String(cString: $0) } ?? "sqlite3_exec failed"
            sqlite3_free(errorMessage)
            throw LedgerStoreError.statementFailed(message: message, code: sqlite3_errcode(db))
        }
    }

    func scalarInt(_ sql: String) throws -> Int? {
        var statement: OpaquePointer?
        guard sqlite3_prepare_v2(db, sql, -1, &statement, nil) == SQLITE_OK else { throw lastError() }
        defer { sqlite3_finalize(statement) }
        switch sqlite3_step(statement) {
        case SQLITE_ROW: return Int(sqlite3_column_int64(statement, 0))
        case SQLITE_DONE: return nil
        default: throw lastError()
        }
    }

    var db: OpaquePointer? { handle }

    private func lastError() -> LedgerStoreError {
        LedgerStoreError.statementFailed(message: String(cString: sqlite3_errmsg(db)), code: sqlite3_errcode(db))
    }

    static func newID() -> String {
        UUID().uuidString.replacingOccurrences(of: "-", with: "")
    }
}

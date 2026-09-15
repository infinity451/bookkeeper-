// App 运行环境：只做"打开账本库 + 装配 Core 能力"，不新增任何业务规则。
//
// 职责边界：
// - 账本库文件放在 Application Support（本地优先；库/wal/shm 的备份排除与文件保护由 LedgerStore 打开时执行）；
// - 分类目录与内置规则来自库与**包内冻结资产**（BuiltinRuleRepository），UI 不自己造数据；
// - 所有写操作一律走 TransactionService / BalanceService（Core），UI 不直接写 SQL。
import Foundation
import BookkeeperCore

/// 账本环境：库 + DAO + 目录 + 规则（UI 全部数据操作的入口）。
@MainActor
final class AppEnvironment: ObservableObject {

    let store: LedgerStore
    let dao: LedgerDao
    let rules: [BuiltinRule]

    /// 分类目录（随类目变化重建：新增/删除类目后调用 `reloadCatalog()`）。
    @Published private(set) var catalog: CategoryCatalog

    init(store: LedgerStore) throws {
        self.store = store
        self.dao = LedgerDao(store: store)
        self.rules = try BuiltinRuleRepository.load()
        self.catalog = try dao.catalog()
    }

    /// 生产入口：打开（或新建）Application Support 下的账本库。
    static func openDefault() throws -> AppEnvironment {
        try AppEnvironment(store: LedgerStore(path: try defaultDatabasePath()))
    }

    /// 测试入口：内存库（真实 schema/外键/seed，但不落磁盘）。
    static func inMemory() throws -> AppEnvironment {
        try AppEnvironment(store: LedgerStore(path: ":memory:"))
    }

    /// 重新读取类目目录（类目增删后调用）。
    func reloadCatalog() throws {
        catalog = try dao.catalog()
    }

    func close() {
        store.close()
    }

    /// `Application Support/Bookkeeper/bookkeeper.db`（目录不存在则创建）。
    private static func defaultDatabasePath() throws -> String {
        let base = try FileManager.default.url(
            for: .applicationSupportDirectory,
            in: .userDomainMask,
            appropriateFor: nil,
            create: true
        )
        let directory = base.appendingPathComponent("Bookkeeper", isDirectory: true)
        try FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)
        return directory.appendingPathComponent(LedgerSchema.databaseName).path
    }
}

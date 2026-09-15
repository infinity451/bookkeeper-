// 账本数据访问（薄 DAO，对齐 Android `data/db/LedgerDao.kt`）。
//
// 本批（iOS-1 / 1b）只落地跨端金标实际用到的操作：
// 类目（读取 / 新增 / 删除保护）、交易（新增 / 已有交易视图）、用户规则（upsert）。
// 完整 CRUD、编辑重分类、余额联动等属 iOS-2，不在本批实现。
//
// 纪律：所有 SQL 走参数绑定；绑定/执行失败一律抛错（**不静默吞错**，历史 seed 缺陷就是这么来的）；
// 枚举字段读到非法值也抛错（不猜默认值）。
import Foundation
import SQLite3

private let ledgerDaoTransient = unsafeBitCast(-1, to: sqlite3_destructor_type.self)

public enum LedgerDaoError: Error, Equatable {
    case statementFailed(message: String, code: Int32)
    case invalidRow(table: String)
}

public final class LedgerDao {

    private let store: LedgerStore

    public init(store: LedgerStore) {
        self.store = store
    }

    // MARK: - 类目

    /// 目录索引（由库内类目构建；与 Android `LedgerDao.catalog()` 同语义）。
    public func catalog() throws -> CategoryCatalog {
        CategoryCatalog(nodes: try categories())
    }

    /// 库内全部类目（含用户新增）；排序由 `CategoryCatalog` 负责。
    public func categories() throws -> [CategoryNode] {
        let statement = try prepare("SELECT id, name, parent_id, sort_order, kind, is_system FROM categories")
        defer { sqlite3_finalize(statement) }

        var nodes: [CategoryNode] = []
        while true {
            switch sqlite3_step(statement) {
            case SQLITE_ROW:
                guard let id = columnText(statement, 0),
                      let name = columnText(statement, 1),
                      let kindText = columnText(statement, 4),
                      let kind = CategoryKind(rawValue: kindText)
                else { throw LedgerDaoError.invalidRow(table: "categories") }
                nodes.append(
                    CategoryNode(
                        id: id,
                        name: name,
                        parentId: columnText(statement, 2),
                        sortOrder: Int(sqlite3_column_int64(statement, 3)),
                        kind: kind,
                        isSystem: sqlite3_column_int64(statement, 5) != 0
                    )
                )
            case SQLITE_DONE:
                return nodes
            default:
                throw currentError()
            }
        }
    }

    /// 新增类目（返回新 id）。一级类目 `parentId == nil`；二级继承一级 kind（由调用方传入，与基准一致）。
    @discardableResult
    public func insertCategory(
        name: String,
        parentId: String?,
        sortOrder: Int,
        kind: CategoryKind,
        isSystem: Bool
    ) throws -> String {
        let id = LedgerStore.newID()
        try execute("INSERT INTO categories(id, name, parent_id, sort_order, kind, is_system) VALUES(?,?,?,?,?,?)") { statement in
            try self.bindText(statement, 1, id)
            try self.bindText(statement, 2, name)
            try self.bindTextOrNull(statement, 3, parentId)
            sqlite3_bind_int64(statement, 4, Int64(sortOrder))
            try self.bindText(statement, 5, kind.rawValue)
            sqlite3_bind_int64(statement, 6, isSystem ? 1 : 0)
        }
        return id
    }

    /// 删除类目，带完整删除保护（对齐 Web `delete_category` / Android `deleteCategory`）。
    ///
    /// 阻止顺序**固定**（与基准一致）：不存在 → 系统预置 → 非叶子 → 交易引用 → 用户规则引用 → 内置规则引用；
    /// 全部通过才真正删除；跨端只比较 `reason`（`DeleteBlockReason` wire），不比较中文文案。
    public func deleteCategory(_ categoryId: String, rules: [BuiltinRule]) throws -> DeleteResult {
        guard let node = try categoryNode(categoryId) else {
            return DeleteResult(ok: false, reason: .notFound, message: "类目不存在")
        }
        if node.isSystem {
            return DeleteResult(ok: false, reason: .system, message: "系统预置类目不可删除")
        }
        if try count("categories", where: "parent_id = ?", value: categoryId) > 0 {
            return DeleteResult(ok: false, reason: .nonLeaf,
                                message: "该类目下仍有二级类目，请先删除或迁移其全部二级类目")
        }
        if try count("transactions", where: "category_id = ?", value: categoryId) > 0 {
            return DeleteResult(ok: false, reason: .transaction, message: "该类目已被交易引用，不可删除")
        }
        if try count("user_rules", where: "category_id = ?", value: categoryId) > 0 {
            return DeleteResult(ok: false, reason: .userRule, message: "该类目已被用户规则引用，不可删除")
        }

        let catalog = try catalog()
        var builtinReferenced = Set<String>()
        for rule in rules where rule.categoryPath.count == 2 {
            if let leaf = catalog.leafByName(top: rule.categoryPath[0], leaf: rule.categoryPath[1]) {
                builtinReferenced.insert(leaf.id)
            }
        }
        if builtinReferenced.contains(categoryId) {
            return DeleteResult(ok: false, reason: .builtinRule, message: "该类目被内置规则库引用，不可删除")
        }

        let deleted = try deleteCategoryRow(categoryId)
        return deleted > 0
            ? DeleteResult(ok: true, reason: .none, message: "删除成功")
            : DeleteResult(ok: false, reason: .notFound, message: "类目不存在")
    }

    // MARK: - 交易

    /// 新增一笔交易（返回新 id）。金额为整数分；`category_id` 受外键约束（必须指向已存在类目）。
    @discardableResult
    public func insertTransaction(
        txType: TxType,
        amountCents: Cents,
        categoryId: String,
        txDate: LocalDate,
        remark: String?,
        payMethod: PayMethod = .other,
        classificationSource: ClassificationSource = .manual
    ) throws -> String {
        let id = LedgerStore.newID()
        let now = Self.utcNow()
        try execute(
            "INSERT INTO transactions(id, amount, tx_type, category_id, tx_date, remark, pay_method, classification_source, created_at, updated_at) "
                + "VALUES(?,?,?,?,?,?,?,?,?,?)"
        ) { statement in
            try self.bindText(statement, 1, id)
            sqlite3_bind_int64(statement, 2, amountCents)
            try self.bindText(statement, 3, txType.rawValue)
            try self.bindText(statement, 4, categoryId)
            try self.bindText(statement, 5, txDate.description)
            try self.bindTextOrNull(statement, 6, remark)
            try self.bindText(statement, 7, payMethod.rawValue)
            try self.bindText(statement, 8, classificationSource.rawValue)
            try self.bindText(statement, 9, now)
            try self.bindText(statement, 10, now)
        }
        return id
    }

    /// 库内已有交易视图（供去重比较）。**不按收支方向过滤**（与 Web `mark_duplicates` 一致）。
    public func existingTransactions() throws -> [ExistingTransaction] {
        let statement = try prepare("SELECT tx_date, amount, tx_type, remark FROM transactions")
        defer { sqlite3_finalize(statement) }

        var rows: [ExistingTransaction] = []
        while true {
            switch sqlite3_step(statement) {
            case SQLITE_ROW:
                guard let dateText = columnText(statement, 0),
                      let txDate = LocalDate(iso: dateText),
                      let typeText = columnText(statement, 2),
                      let txType = TxType(rawValue: typeText)
                else { throw LedgerDaoError.invalidRow(table: "transactions") }
                rows.append(
                    ExistingTransaction(
                        txDate: txDate,
                        amountCents: sqlite3_column_int64(statement, 1),
                        txType: txType,
                        remark: columnText(statement, 3)
                    )
                )
            case SQLITE_DONE:
                return rows
            default:
                throw currentError()
            }
        }
    }

    /// 按 id 取单笔交易（含分类来源/支付方式）；不存在返回 nil。
    /// 记录字段读到非法枚举值即抛错（**不静默回落默认值**，避免脏数据被悄悄改写）。
    public func transaction(_ id: String) throws -> TransactionRecord? {
        let statement = try prepare(
            "SELECT id, amount, tx_type, category_id, tx_date, remark, pay_method, classification_source, created_at, updated_at "
                + "FROM transactions WHERE id = ?"
        )
        defer { sqlite3_finalize(statement) }
        try bindText(statement, 1, id)

        switch sqlite3_step(statement) {
        case SQLITE_ROW:
            guard let rowId = columnText(statement, 0),
                  let typeText = columnText(statement, 2),
                  let txType = TxType(rawValue: typeText),
                  let categoryId = columnText(statement, 3),
                  let dateText = columnText(statement, 4),
                  let txDate = LocalDate(iso: dateText),
                  let payMethodText = columnText(statement, 6),
                  let payMethod = PayMethod(rawValue: payMethodText),
                  let sourceText = columnText(statement, 7),
                  let source = ClassificationSource(rawValue: sourceText),
                  let createdAt = columnText(statement, 8),
                  let updatedAt = columnText(statement, 9)
            else { throw LedgerDaoError.invalidRow(table: "transactions") }
            return TransactionRecord(
                id: rowId,
                amountCents: sqlite3_column_int64(statement, 1),
                txType: txType,
                categoryId: categoryId,
                txDate: txDate,
                remark: columnText(statement, 5),
                payMethod: payMethod,
                classificationSource: source,
                createdAtUtc: createdAt,
                updatedAtUtc: updatedAt
            )
        case SQLITE_DONE:
            return nil
        default:
            throw currentError()
        }
    }

    // MARK: - 用户规则

    /// 用户纠错规则：同 `merchant_token` **覆盖更新**（保留一行，不新增），与 Web/Android 一致。
    public func upsertUserRule(merchantToken: String, categoryId: String) throws {
        let now = Self.utcNow()
        if let existingId = try userRuleId(merchantToken) {
            try execute("UPDATE user_rules SET category_id = ?, updated_at = ? WHERE id = ?") { statement in
                try self.bindText(statement, 1, categoryId)
                try self.bindText(statement, 2, now)
                try self.bindText(statement, 3, existingId)
            }
        } else {
            let id = LedgerStore.newID()
            try execute("INSERT INTO user_rules(id, merchant_token, category_id, created_at, updated_at) VALUES(?,?,?,?,?)") { statement in
                try self.bindText(statement, 1, id)
                try self.bindText(statement, 2, merchantToken)
                try self.bindText(statement, 3, categoryId)
                try self.bindText(statement, 4, now)
                try self.bindText(statement, 5, now)
            }
        }
    }

    // MARK: - SQLite 辅助

    private func prepare(_ sql: String) throws -> OpaquePointer? {
        var statement: OpaquePointer?
        guard sqlite3_prepare_v2(store.db, sql, -1, &statement, nil) == SQLITE_OK else {
            throw currentError()
        }
        return statement
    }

    /// 执行一条写语句（绑定回调内绑定参数）；未走到 DONE 一律抛错。
    private func execute(_ sql: String, _ bind: (OpaquePointer?) throws -> Void) throws {
        let statement = try prepare(sql)
        defer { sqlite3_finalize(statement) }
        try bind(statement)
        guard sqlite3_step(statement) == SQLITE_DONE else { throw currentError() }
    }

    /// 绑定文本（含 NULL 语义由调用方显式选择，避免"忘记绑定 → 静默 NULL"）。
    private func bindText(_ statement: OpaquePointer?, _ index: Int32, _ value: String) throws {
        guard sqlite3_bind_text(statement, index, value, -1, ledgerDaoTransient) == SQLITE_OK else {
            throw currentError()
        }
    }

    private func bindTextOrNull(_ statement: OpaquePointer?, _ index: Int32, _ value: String?) throws {
        if let value {
            try bindText(statement, index, value)
        } else {
            sqlite3_bind_null(statement, index)
        }
    }

    private func columnText(_ statement: OpaquePointer?, _ index: Int32) -> String? {
        guard sqlite3_column_type(statement, index) != SQLITE_NULL,
              let text = sqlite3_column_text(statement, index)
        else { return nil }
        return String(cString: text)
    }

    private func count(_ table: String, where clause: String, value: String) throws -> Int {
        let statement = try prepare("SELECT COUNT(*) FROM \(table) WHERE \(clause)")
        defer { sqlite3_finalize(statement) }
        try bindText(statement, 1, value)
        guard sqlite3_step(statement) == SQLITE_ROW else { throw currentError() }
        return Int(sqlite3_column_int64(statement, 0))
    }

    private func deleteCategoryRow(_ categoryId: String) throws -> Int {
        try execute("DELETE FROM categories WHERE id = ?") { statement in
            try self.bindText(statement, 1, categoryId)
        }
        return Int(sqlite3_changes(store.db))
    }

    private func categoryNode(_ categoryId: String) throws -> CategoryNode? {
        let statement = try prepare("SELECT id, name, parent_id, sort_order, kind, is_system FROM categories WHERE id = ?")
        defer { sqlite3_finalize(statement) }
        try bindText(statement, 1, categoryId)

        switch sqlite3_step(statement) {
        case SQLITE_ROW:
            guard let id = columnText(statement, 0),
                  let name = columnText(statement, 1),
                  let kindText = columnText(statement, 4),
                  let kind = CategoryKind(rawValue: kindText)
            else { throw LedgerDaoError.invalidRow(table: "categories") }
            return CategoryNode(
                id: id,
                name: name,
                parentId: columnText(statement, 2),
                sortOrder: Int(sqlite3_column_int64(statement, 3)),
                kind: kind,
                isSystem: sqlite3_column_int64(statement, 5) != 0
            )
        case SQLITE_DONE:
            return nil
        default:
            throw currentError()
        }
    }

    private func userRuleId(_ merchantToken: String) throws -> String? {
        let statement = try prepare("SELECT id FROM user_rules WHERE merchant_token = ?")
        defer { sqlite3_finalize(statement) }
        try bindText(statement, 1, merchantToken)

        switch sqlite3_step(statement) {
        case SQLITE_ROW:
            return columnText(statement, 0)
        case SQLITE_DONE:
            return nil
        default:
            throw currentError()
        }
    }

    private func currentError() -> LedgerDaoError {
        let code = sqlite3_errcode(store.db)
        let message = store.db.map { String(cString: sqlite3_errmsg($0)) } ?? "sqlite handle unavailable"
        return LedgerDaoError.statementFailed(message: message, code: code)
    }

    /// UTC 时间戳（与 Android `utcNow()` 同格式 `yyyy-MM-dd HH:mm:ss`），仅用于审计字段。
    private static func utcNow() -> String {
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.timeZone = TimeZone(secondsFromGMT: 0)
        formatter.dateFormat = "yyyy-MM-dd HH:mm:ss"
        return formatter.string(from: Date())
    }
}

// 基础导出 / 恢复（iOS-8；口径严格对齐 Android `core/backup/BackupService` 的 `bookkeeper-backup` v1）。
//
// 恢复口径（写死，避免猜）：
// - 先**整体校验**（格式/版本/字段类型/日期/金额/枚举），任一非法 → 抛错、**不写任何数据**；
// - 再在**单个事务**里应用：中途任何异常 → 整批回滚，原账本保持不变；
// - 交易去重沿用冻结口径（金额 + 日期一致且备注归一化相同/互为子串 → 跳过；空备注永不判重）；
// - 用户规则按 `merchant_token` 覆盖更新；预算按既有 `BudgetService.setBudget` 口径覆盖更新；
// - 类目路径在当前冻结树里找不到 → **跳过并计数**（不猜类目、不改原数据）；
// - 只做**合并**：不删除、不清空原账本；不做整库替换式恢复；
// - 全程**不触网**（导出/恢复只读写本地库与本地文件；网络出口清单见 iOS-8 审计用例）。
import Foundation

public enum BackupService {

    /// 备份格式标识与版本（与 Android 逐字一致）。
    public static let format = "bookkeeper-backup"
    public static let version = 1

    // MARK: - 导出（只读；不产生任何网络/文件副作用）

    /// 导出为 JSON 文本（确定性：条目按日期/金额/类目路径排序，键按字母序）。
    public static func exportJSON(dao: LedgerDao, catalog: CategoryCatalog, exportedAt: String) throws -> String {
        try export(dao: dao, catalog: catalog, exportedAt: exportedAt).json
    }

    /// 导出（JSON 文本 + 条目数）。
    public static func export(
        dao: LedgerDao,
        catalog: CategoryCatalog,
        exportedAt: String
    ) throws -> BackupExportResult {
        let transactions = try dao.transactions().sorted { lhs, rhs in
            if lhs.txDate != rhs.txDate { return lhs.txDate < rhs.txDate }
            if lhs.amountCents != rhs.amountCents { return lhs.amountCents < rhs.amountCents }
            return (catalog.pathOf(lhs.categoryId) ?? "") < (catalog.pathOf(rhs.categoryId) ?? "")
        }
        let transactionJSON: [[String: Any]] = transactions.map { transaction in
            [
                "tx_date": transaction.txDate.description,
                "tx_type": transaction.txType.rawValue,
                "amount_cents": transaction.amountCents,
                "category_path": catalog.pathOf(transaction.categoryId) ?? "",
                "remark": transaction.remark.map { $0 as Any } ?? NSNull(),
                "pay_method": transaction.payMethod.rawValue,
                "classification_source": transaction.classificationSource.rawValue,
            ]
        }

        let rules = try dao.userRules().sorted { $0.merchantToken < $1.merchantToken }
        let ruleJSON: [[String: Any]] = rules.map { rule in
            [
                "merchant_token": rule.merchantToken,
                "category_path": catalog.pathOf(rule.categoryId) ?? "",
            ]
        }

        let budgetRows = try dao.budgets()
        let budgetJSON: [[String: Any]] = budgetRows.map { row in
            let orphan = row.scopeType == .category && row.categoryId == nil
            return [
                "scope_type": row.scopeType.rawValue,
                "category_path": row.categoryId.flatMap { catalog.pathOf($0) }.map { $0 as Any } ?? NSNull(),
                "amount_cents": row.amountCents,
                "orphan": orphan,
            ]
        }

        var root: [String: Any] = [
            "format": format,
            "version": version,
            "exported_at": exportedAt,
            "transactions": transactionJSON,
            "user_rules": ruleJSON,
            "budgets": budgetJSON,
        ]
        // 个人余额属于用户自有数据，随导出携带；旧导出文件没有该字段也能正常恢复（见 parse）。
        if let balanceCents = try dao.balanceCents() {
            root["account_balance"] = ["amount_cents": balanceCents]
        }

        let data = try JSONSerialization.data(withJSONObject: root, options: [.prettyPrinted, .sortedKeys])
        let json = String(data: data, encoding: .utf8) ?? ""
        return BackupExportResult(
            json: json,
            transactions: transactionJSON.count,
            rules: ruleJSON.count,
            budgets: budgetJSON.count
        )
    }

    // MARK: - 解析与校验（不做任何写入）

    /// 解析并整体校验备份文件；任一非法 → 抛 `BackupServiceError`（调用方据此拒绝恢复且不写库）。
    public static func parse(_ text: String) throws -> BackupDocument {
        guard let data = text.data(using: .utf8),
              let root = (try? JSONSerialization.jsonObject(with: data)) as? [String: Any] else {
            throw BackupServiceError.notJSON
        }
        guard (root["format"] as? String) == format else { throw BackupServiceError.formatMismatch }
        // 版本必须是 JSON 数字（本端与 Android 导出均为数字；缺失 → 不支持）。
        guard let versionValue = root["version"] as? NSNumber, versionValue.intValue == version else {
            throw BackupServiceError.versionUnsupported
        }
        let exportedAt = (root["exported_at"] as? String) ?? ""

        let transactions: [BackupTransaction] = try parseArray(root["transactions"]) { item in
            let typeText = (item["tx_type"] as? String) ?? ""
            guard let txType = TxType(rawValue: typeText) else {
                throw BackupServiceError.invalidTransactionType(typeText)
            }
            guard let amount = (item["amount_cents"] as? NSNumber)?.int64Value, amount > 0 else {
                throw BackupServiceError.invalidTransactionAmount
            }
            let dateText = (item["tx_date"] as? String) ?? ""
            guard let txDate = strictDate(dateText) else {
                throw BackupServiceError.invalidTransactionDate(dateText)
            }
            guard let path = item["category_path"] as? String, !path.isEmpty else {
                throw BackupServiceError.missingCategoryPath
            }
            return BackupTransaction(
                txDate: txDate,
                txType: txType,
                amountCents: amount,
                categoryPath: path,
                remark: item["remark"] as? String,          // JSON null → nil（合法）
                payMethod: PayMethod(rawValue: (item["pay_method"] as? String) ?? "") ?? .other,
                classificationSource: ClassificationSource(rawValue: (item["classification_source"] as? String) ?? "")
                    ?? .manual
            )
        }

        let rules: [BackupRule] = try parseArray(root["user_rules"]) { item in
            let token = (item["merchant_token"] as? String) ?? ""
            let path = (item["category_path"] as? String) ?? ""
            guard !token.isEmpty, !path.isEmpty else { throw BackupServiceError.invalidRule }
            return BackupRule(merchantToken: token, categoryPath: path)
        }

        let budgets: [BackupBudget] = try parseArray(root["budgets"]) { item in
            let scopeText = (item["scope_type"] as? String) ?? ""
            guard let scope = BudgetScope.fromWire(scopeText) else {
                throw BackupServiceError.invalidBudgetScope(scopeText)
            }
            guard let amount = (item["amount_cents"] as? NSNumber)?.int64Value, amount > 0 else {
                throw BackupServiceError.invalidBudgetAmount
            }
            let path = item["category_path"] as? String
            let orphan = (item["orphan"] as? NSNumber)?.boolValue ?? false
            if scope == .total && path != nil { throw BackupServiceError.totalBudgetWithCategory }
            if scope == .category && (path?.isEmpty ?? true) && !orphan {
                throw BackupServiceError.categoryBudgetWithoutPath
            }
            return BackupBudget(scopeType: scope, categoryPath: path, amountCents: amount, orphan: orphan)
        }

        // 版本兼容：旧导出文件没有 account_balance → balanceCents = nil（不报错、恢复时不覆盖现有余额）。
        var balanceCents: Cents?
        if let balance = root["account_balance"] {
            guard let object = balance as? [String: Any],
                  let value = object["amount_cents"] as? NSNumber else {
                throw BackupServiceError.invalidBalance
            }
            balanceCents = value.int64Value
        }

        return BackupDocument(exportedAt: exportedAt, transactions: transactions, rules: rules,
                              budgets: budgets, balanceCents: balanceCents)
    }

    // MARK: - 预览（只读）

    /// 恢复前预览：条目数 + 预计跳过（重复 / 未知类目）。不写库，供用户确认。
    public static func preview(
        dao: LedgerDao,
        catalog: CategoryCatalog,
        document: BackupDocument
    ) throws -> RestorePreview {
        let unknownTransactions = document.transactions.filter { catalog.leafByPath($0.categoryPath) == nil }.count
        let known = document.transactions.filter { catalog.leafByPath($0.categoryPath) != nil }
        let duplicates = DuplicateDetector.markDuplicates(
            existing: try dao.existingTransactions(),
            records: known.map {
                ImportRecord(txDate: $0.txDate, amountCents: $0.amountCents, txType: $0.txType, remark: $0.remark)
            }
        ).filter { $0 }.count
        let unknownRules = document.rules.filter { catalog.leafByPath($0.categoryPath) == nil }.count
        let unknownBudgets = document.budgets.filter { budget in
            guard budget.scopeType == .category else { return false }
            if budget.orphan { return true }
            guard let top = catalog.topByName(budget.categoryPath ?? "") else { return true }
            return top.kind != .expense
        }.count

        return RestorePreview(
            transactions: document.transactions.count,
            duplicateTransactions: duplicates,
            unknownCategoryTransactions: unknownTransactions,
            rules: document.rules.count,
            unknownCategoryRules: unknownRules,
            budgets: document.budgets.count,
            unknownCategoryBudgets: unknownBudgets,
            exportedAt: document.exportedAt
        )
    }

    // MARK: - 恢复（单事务；失败整批回滚）

    /// 合并恢复（**不删除、不清空**原账本）。任一步抛错 → 整批回滚（含余额）。
    public static func restore(
        dao: LedgerDao,
        catalog: CategoryCatalog,
        document: BackupDocument,
        writer: BackupWriter? = nil
    ) throws -> RestoreResult {
        let effectiveWriter = writer ?? DefaultBackupWriter(dao: dao, catalog: catalog)
        return try dao.inTransaction {
            // 余额先恢复（若文件包含）：它是用户自有数据，失败同样随整批回滚。
            if let balanceCents = document.balanceCents {
                try dao.setBalanceCents(balanceCents)
            }

            var unknownTransactions = 0
            var prepared: [(transaction: BackupTransaction, categoryId: String)] = []
            var records: [ImportRecord] = []
            for transaction in document.transactions {
                guard let leaf = catalog.leafByPath(transaction.categoryPath) else {
                    unknownTransactions += 1
                    continue
                }
                prepared.append((transaction, leaf.id))
                records.append(ImportRecord(txDate: transaction.txDate, amountCents: transaction.amountCents,
                                            txType: transaction.txType, remark: transaction.remark))
            }

            let duplicates = DuplicateDetector.markDuplicates(
                existing: try dao.existingTransactions(), records: records
            )
            var added = 0
            var skippedDuplicates = 0
            for (index, entry) in prepared.enumerated() {
                if duplicates[index] {
                    skippedDuplicates += 1
                } else {
                    try effectiveWriter.insertTransaction(entry.transaction, categoryId: entry.categoryId)
                    added += 1
                }
            }

            var upsertedRules = 0
            var unknownRules = 0
            for rule in document.rules {
                guard let leaf = catalog.leafByPath(rule.categoryPath) else {
                    unknownRules += 1
                    continue
                }
                try effectiveWriter.upsertUserRule(merchantToken: rule.merchantToken, categoryId: leaf.id)
                upsertedRules += 1
            }

            var appliedBudgets = 0
            var unknownBudgets = 0
            for budget in document.budgets {
                if budget.scopeType == .category {
                    let top = budget.orphan ? nil : catalog.topByName(budget.categoryPath ?? "")
                    if top == nil || top?.kind != .expense {
                        unknownBudgets += 1
                        continue
                    }
                }
                try effectiveWriter.setBudget(scopeType: budget.scopeType,
                                              categoryPath: budget.categoryPath,
                                              amountCents: budget.amountCents)
                appliedBudgets += 1
            }

            return RestoreResult(
                addedTransactions: added,
                skippedDuplicateTransactions: skippedDuplicates,
                skippedUnknownCategoryTransactions: unknownTransactions,
                upsertedRules: upsertedRules,
                skippedUnknownCategoryRules: unknownRules,
                appliedBudgets: appliedBudgets,
                skippedUnknownCategoryBudgets: unknownBudgets
            )
        }
    }

    // MARK: - 内部工具

    private static func parseArray<T>(_ raw: Any?, _ map: ([String: Any]) throws -> T) throws -> [T] {
        guard let raw else { return [] }
        guard let items = raw as? [Any] else { throw BackupServiceError.elementNotObject }
        return try items.map { element in
            guard let item = element as? [String: Any] else { throw BackupServiceError.elementNotObject }
            return try map(item)
        }
    }

    /// 严格日期：`yyyy-MM-dd` 且必须落在该月实际天数内（非法组合 → nil，不静默纠正）。
    private static func strictDate(_ text: String) -> LocalDate? {
        guard let date = LocalDate(iso: text), date.day >= 1 else { return nil }
        let daysInMonth = LocalDate(year: date.year, month: date.month, day: 1).daysInMonth
        return date.day <= daysInMonth ? date : nil
    }
}

/// 默认恢复写入器：走 DAO 与既有 `BudgetService` 口径（与 Android `DefaultBackupWriter` 同语义）。
public struct DefaultBackupWriter: BackupWriter {

    private let dao: LedgerDao
    private let catalog: CategoryCatalog

    public init(dao: LedgerDao, catalog: CategoryCatalog) {
        self.dao = dao
        self.catalog = catalog
    }

    public func insertTransaction(_ transaction: BackupTransaction, categoryId: String) throws {
        try dao.insertTransaction(
            txType: transaction.txType,
            amountCents: transaction.amountCents,
            categoryId: categoryId,
            txDate: transaction.txDate,
            remark: transaction.remark,
            payMethod: transaction.payMethod,
            classificationSource: transaction.classificationSource
        )
    }

    public func upsertUserRule(merchantToken: String, categoryId: String) throws {
        try dao.upsertUserRule(merchantToken: merchantToken, categoryId: categoryId)
    }

    public func setBudget(scopeType: BudgetScope, categoryPath: String?, amountCents: Cents) throws {
        // 预算的 category_path 是**一级类目名**（导出时由 `pathOf` 对一级节点给出），不是叶子路径。
        let categoryId = scopeType == .total ? nil : catalog.topByName(categoryPath ?? "")?.id
        try BudgetService.setBudget(dao: dao, catalog: catalog, scopeType: scopeType,
                                    amountCents: amountCents, categoryId: categoryId)
    }
}

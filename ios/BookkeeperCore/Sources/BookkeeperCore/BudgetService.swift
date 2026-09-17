// 预算与建议（口径严格对齐 Web `app/services/budget.py` 与 Android `core/budget/BudgetService.kt`）。
//
// 关键口径（逐条读自基准实现，不得自行更改）：
// - 设置：scope ∈ {total, category}；金额为整数分且必须 > 0；total 恒 `category_id=NULL`
//   且**全局仅 1 条**（服务层 upsert）；category 必须引用**现有 expense 一级类目**；
//   同 scope 重复设置 = 覆盖更新（不新增行）；"未设置预算" ≠ "预算为 0"；
// - 读取：total / categories / orphans（类目被删后 `ON DELETE SET NULL` → 记录保留、只标记、不参与计算）；
// - 进度：窗口 = 当月 1 日..today；只统计支出；分类预算含其全部二级叶子；
//   剩余可负；使用率 = 已支出 ÷ 预算 × 100（round 1，预算 ≤0 → nil）；超支 = 已支出 **严格大于** 预算；
//   level（仅展示）：over 超支 ｜ near 使用率 ≥80 且未超支 ｜ normal 其余；
// - 建议：本地确定性构造**聚合摘要**（不含备注/商户/单笔明细/支付方式）→ LLM 只回文本、不写库；
//   未设置任何预算 → status=empty 且**不调用** LLM；LLM 不可用/返回异常 → status=error（不降级编建议）。
//
// 本服务是预算数字与建议摘要的**唯一事实来源**；UI 只做分→元文本与列表展示，不自行计算。
import Foundation

/// 预算设置/进度的输入错误（文案与 Web `ValueError` / Android `IllegalArgumentException` 一致）。
public enum BudgetServiceError: Error, Equatable, CustomStringConvertible {
    case invalidAmount
    case totalWithCategory
    case categoryRequired
    case categoryNotFound
    case categoryNotTop
    case categoryNotExpense

    public var description: String {
        switch self {
        case .invalidAmount: return "预算金额必须为大于 0 的整数（分）"
        case .totalWithCategory: return "总预算不允许指定类目"
        case .categoryRequired: return "分类预算必须指定一级类目"
        case .categoryNotFound: return "类目不存在"
        case .categoryNotTop: return "分类预算只能设置到一级类目"
        case .categoryNotExpense: return "分类预算只能设置到支出一级类目"
        }
    }
}

public enum BudgetService {

    /// 建议摘要默认分类条目上限（与 Web `build_advice_summary` / Android 默认一致）。
    public static let defaultAdviceTopN = 5

    // MARK: - 设置 / 读取

    /// 设置或覆盖一条预算（返回该预算的 id）。`total` 全局仅 1 条；分类预算覆盖同 scope 行。
    @discardableResult
    public static func setBudget(
        dao: LedgerDao,
        catalog: CategoryCatalog,
        scopeType: BudgetScope,
        amountCents: Cents,
        categoryId: String? = nil
    ) throws -> String {
        guard amountCents > 0 else { throw BudgetServiceError.invalidAmount }

        switch scopeType {
        case .total:
            guard categoryId == nil else { throw BudgetServiceError.totalWithCategory }
            if let existing = try dao.findBudget(.total, categoryId: nil) {
                try dao.updateBudgetAmount(id: existing.id, amountCents: amountCents)
                return existing.id
            }
            return try dao.insertBudget(scopeType: .total, categoryId: nil, amountCents: amountCents)

        case .category:
            guard let categoryId = categoryId, !categoryId.isEmpty else {
                throw BudgetServiceError.categoryRequired
            }
            guard let node = catalog.node(categoryId) else { throw BudgetServiceError.categoryNotFound }
            guard node.parentId == nil else { throw BudgetServiceError.categoryNotTop }
            guard node.kind == .expense else { throw BudgetServiceError.categoryNotExpense }
            if let existing = try dao.findBudget(.category, categoryId: categoryId) {
                try dao.updateBudgetAmount(id: existing.id, amountCents: amountCents)
                return existing.id
            }
            return try dao.insertBudget(scopeType: .category, categoryId: categoryId, amountCents: amountCents)
        }
    }

    /// 读取全部预算并分组：`total`（未设置 → nil）/ `categories`（正常）/ `orphans`（悬空，只标记）。
    public static func getBudgets(dao: LedgerDao, catalog: CategoryCatalog) throws -> Budgets {
        var total: BudgetItem?
        var categories: [BudgetItem] = []
        var orphans: [BudgetItem] = []
        for row in try dao.budgets() {
            let node = row.categoryId.flatMap { catalog.node($0) }
            let isTop = node.map { $0.parentId == nil } ?? false
            let deleted = row.scopeType == .category && !isTop
            let item = BudgetItem(
                id: row.id,
                scopeType: row.scopeType,
                categoryId: row.categoryId,
                categoryName: isTop ? node?.name : nil,
                amountCents: row.amountCents,
                categoryDeleted: deleted
            )
            if row.scopeType == .total {
                total = item
            } else if deleted {
                orphans.append(item)
            } else {
                categories.append(item)
            }
        }
        return Budgets(total: total, categories: categories, orphans: orphans)
    }

    // MARK: - 当月进度

    /// 当月预算进度（**不写库**；窗口 = 当月 1 日..today；只统计支出）。
    public static func budgetProgress(
        dao: LedgerDao,
        catalog: CategoryCatalog,
        today: LocalDate
    ) throws -> BudgetProgress {
        let start = LocalDate(year: today.year, month: today.month, day: 1)
        let budgets = try getBudgets(dao: dao, catalog: catalog)

        var spentTotal: Cents = 0
        var spentByTop: [String: Cents] = [:]
        for transaction in try dao.transactions() {
            guard transaction.txType == .expense else { continue }
            guard transaction.txDate >= start, transaction.txDate <= today else { continue }
            spentTotal += transaction.amountCents
            // 与 Android `BudgetService.budgetProgress` 一致：无法归属一级类目的记录不参与分类聚合
            // （入库校验 + 外键保证不会出现；此处不做静默猜测）。
            guard let top = catalog.topOf(transaction.categoryId) else { continue }
            spentByTop[top.id, default: 0] += transaction.amountCents
        }

        func progressItem(
            scopeType: BudgetScope,
            categoryId: String?,
            categoryName: String?,
            budgetCents: Cents,
            spentCents: Cents
        ) -> BudgetProgressItem {
            let remaining = budgetCents - spentCents
            let usage: Double? = budgetCents > 0
                ? ReportService.pythonRound(Double(spentCents) / Double(budgetCents) * 100, digits: 1)
                : nil
            let over = spentCents > budgetCents
            let level: String
            if over {
                level = "over"
            } else if let usage = usage, usage >= 80 {
                level = "near"
            } else {
                level = "normal"
            }
            return BudgetProgressItem(
                scopeType: scopeType,
                categoryId: categoryId,
                categoryName: categoryName,
                budgetCents: budgetCents,
                spentCents: spentCents,
                remainingCents: remaining,
                usagePct: usage,
                over: over,
                level: level
            )
        }

        let totalItem = budgets.total.map {
            progressItem(scopeType: .total, categoryId: nil, categoryName: nil,
                         budgetCents: $0.amountCents, spentCents: spentTotal)
        }
        let categories = budgets.categories.map {
            progressItem(scopeType: .category, categoryId: $0.categoryId, categoryName: $0.categoryName,
                         budgetCents: $0.amountCents, spentCents: spentByTop[$0.categoryId ?? ""] ?? 0)
        }
        let orphans = budgets.orphans.map {
            BudgetOrphan(scopeType: .category, categoryId: nil, categoryName: nil,
                         budgetCents: $0.amountCents, categoryDeleted: true)
        }

        return BudgetProgress(
            month: ReportService.monthKey(year: today.year, month: today.month),
            asOf: today.description,
            total: totalItem,
            categories: categories,
            orphans: orphans
        )
    }

    // MARK: - 建议摘要（聚合数字 → LLM 输入）

    /// 进度 → 聚合摘要（**只含聚合数字**：排序 = 先超支、再使用率降序、再类目名升序，取前 topN）。
    public static func buildAdviceSummary(_ progress: BudgetProgress, topN: Int = defaultAdviceTopN) -> AdviceSummary {
        let ordered = progress.categories
            .sorted { lhs, rhs in
                let lhsOverRank = lhs.over ? 0 : 1
                let rhsOverRank = rhs.over ? 0 : 1
                if lhsOverRank != rhsOverRank { return lhsOverRank < rhsOverRank }
                let lhsUsage = lhs.usagePct ?? -1.0
                let rhsUsage = rhs.usagePct ?? -1.0
                if lhsUsage != rhsUsage { return lhsUsage > rhsUsage }
                // Web 冻结口径未定义并列次序；与 Android 一致补"类目名升序"保证确定性。
                return (lhs.categoryName ?? "") < (rhs.categoryName ?? "")
            }
            .prefix(topN)

        return AdviceSummary(
            month: progress.month,
            asOf: progress.asOf,
            daysLeft: adviceDaysLeft(asOf: progress.asOf),
            total: progress.total.map {
                BudgetTotalSummary(budgetCents: $0.budgetCents, spentCents: $0.spentCents,
                                   remainingCents: $0.remainingCents, usagePct: $0.usagePct, over: $0.over)
            },
            topCategories: ordered.map {
                BudgetCategorySummary(categoryName: $0.categoryName, budgetCents: $0.budgetCents,
                                      spentCents: $0.spentCents, remainingCents: $0.remainingCents,
                                      usagePct: $0.usagePct, over: $0.over, level: $0.level)
            },
            topN: topN
        )
    }

    /// 摘要 → 发送给 LLM 的中文文本（确定性格式化；金额换算为元文本）。
    public static func formatAdviceSummaryText(_ summary: AdviceSummary) -> String {
        var lines: [String] = []
        lines.append("【当月预算摘要】\(summary.month)（数据截至 \(summary.asOf)，剩余 \(summary.daysLeft) 天）")

        if let total = summary.total {
            let usage = total.usagePct.map { "\(formatG($0))%" } ?? "不可计算"
            lines.append(
                "总预算：\(yuan(cents: total.budgetCents)) 元 ｜ 已支出：\(yuan(cents: total.spentCents)) 元 ｜ "
                    + "剩余：\(yuan(cents: total.remainingCents)) 元 ｜ 使用率：\(usage)"
                    + (total.over ? "（已超支）" : "")
            )
        } else {
            lines.append("总预算：未设置")
        }

        if !summary.topCategories.isEmpty {
            lines.append("分类预算（超支优先、使用率从高到低，最多 \(summary.topN) 项）：")
            for category in summary.topCategories {
                let usage = category.usagePct.map { "\(formatG($0))%" } ?? "不可计算"
                lines.append(
                    "- \(category.categoryName ?? "")：预算 \(yuan(cents: category.budgetCents)) 元，已支出 "
                        + "\(yuan(cents: category.spentCents)) 元，剩余 \(yuan(cents: category.remainingCents)) 元，"
                        + "使用率 \(usage)" + (category.over ? "（已超支）" : "")
                )
            }
        } else {
            lines.append("分类预算：未设置")
        }
        lines.append("（本摘要不含交易明细、备注、商户与支付方式。）")
        return lines.joined(separator: "\n")
    }

    /// 生成预算调整建议（**只读、不写库**；由调用方在用户显式操作时触发）。
    ///
    /// 未设置任何预算 → `status=empty` 且不调用通道；通道异常 → `status=error`（不降级编建议）。
    public static func budgetAdvice(
        dao: LedgerDao,
        catalog: CategoryCatalog,
        today: LocalDate,
        adviceClient: BudgetAdviceClient
    ) throws -> BudgetAdviceResult {
        let progress = try budgetProgress(dao: dao, catalog: catalog, today: today)
        let summary = buildAdviceSummary(progress)

        if progress.total == nil && progress.categories.isEmpty {
            return BudgetAdviceResult(
                status: "empty", advice: nil, summary: summary, summaryText: nil,
                errorCode: nil, error: "尚未设置预算，无法生成调整建议"
            )
        }

        let summaryText = formatAdviceSummaryText(summary)
        switch adviceClient.advise(summaryText: summaryText) {
        case .badResponse:
            return BudgetAdviceResult(
                status: "error", advice: nil, summary: summary, summaryText: summaryText,
                errorCode: "bad_response", error: "模型返回无法解析建议"
            )
        case .failure(let code, let message):
            return BudgetAdviceResult(
                status: "error", advice: nil, summary: summary, summaryText: summaryText,
                errorCode: code, error: message
            )
        case .ok(let advice):
            let trimmed = advice.trimmingCharacters(in: .whitespacesAndNewlines)
            guard !trimmed.isEmpty else {
                return BudgetAdviceResult(
                    status: "error", advice: nil, summary: summary, summaryText: summaryText,
                    errorCode: "bad_response", error: "模型返回无法解析建议"
                )
            }
            return BudgetAdviceResult(
                status: "ok", advice: trimmed, summary: summary, summaryText: summaryText,
                errorCode: nil, error: nil
            )
        }
    }

    // MARK: - 内部工具（展示文本，口径与基准一致）

    /// 当月剩余天数（不含今天）。
    static func daysLeft(today: LocalDate) -> Int {
        LocalDate(year: today.year, month: today.month, day: 1).daysInMonth - today.day
    }

    /// `as_of`（由本服务产出、恒为 `YYYY-MM-DD`）→ 当月剩余天数。
    private static func adviceDaysLeft(asOf: String) -> Int {
        guard let today = LocalDate(iso: asOf) else { return 0 }
        return daysLeft(today: today)
    }

    /// 分 → 元文本（**两位小数**，与 Web `_yuan_text` / Android `BudgetService.yuan` 一致；负值保留符号）。
    public static func yuan(cents: Cents) -> String {
        let negative = cents < 0
        let magnitude = negative ? -cents : cents
        let sign = negative ? "-" : ""
        return "\(sign)\(magnitude / 100).\(String(format: "%02d", Int(magnitude % 100)))"
    }

    /// 对齐 Python `f"{value:g}"`（用于使用率文本：去掉无意义尾零与小数点）。
    ///
    /// 输入来自 `ReportService.pythonRound(x, 1)`（≤6 位有效数字、量级很小），
    /// 因此"最短往返十进制表示 + 去尾零"与 Python `%g` / Android `BigDecimal.valueOf(...).stripTrailingZeros()` 等价。
    public static func formatG(_ value: Double) -> String {
        guard value.isFinite else { return "\(value)" }
        var text = "\(value)"
        guard text.contains(".") else { return text }
        while text.hasSuffix("0") { text.removeLast() }
        if text.hasSuffix(".") { text.removeLast() }
        return text
    }
}

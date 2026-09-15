// 首页：个人余额 + 本月收入/支出（只读聚合 + 调整余额入口；不新增业务规则）。
import Foundation
import BookkeeperCore

@MainActor
final class HomeViewModel: ObservableObject {

    @Published private(set) var state: ViewState = .idle
    @Published private(set) var balanceCents: Cents?      // nil = 未设置（不是 0）
    @Published private(set) var monthIncomeCents: Cents = 0
    @Published private(set) var monthExpenseCents: Cents = 0
    /// 最近流水（本月，最多 5 条，供首页展示；不额外查询）。
    @Published private(set) var recentItems: [TransactionRecord] = []

    private let environment: AppEnvironment

    init(environment: AppEnvironment) {
        self.environment = environment
    }

    var balanceDisplay: String {
        guard let balanceCents else { return "未设置" }
        return "¥" + AmountInputMapper.display(cents: balanceCents)
    }

    var isBalanceConfigured: Bool { balanceCents != nil }

    var monthIncomeDisplay: String { "¥" + AmountInputMapper.display(cents: monthIncomeCents) }
    var monthExpenseDisplay: String { "¥" + AmountInputMapper.display(cents: monthExpenseCents) }

    /// 本月区间（自然月，闭区间）。
    static func monthRange(for date: LocalDate) -> (start: LocalDate, end: LocalDate) {
        let start = LocalDate(year: date.year, month: date.month, day: 1)
        let nextMonthYear = date.month == 12 ? date.year + 1 : date.year
        let nextMonth = date.month == 12 ? 1 : date.month + 1
        let end = LocalDate(year: nextMonthYear, month: nextMonth, day: 1).adding(days: -1)
        return (start, end)
    }

    func load(today: LocalDate = DateMapper.today) {
        state = .loading
        do {
            balanceCents = try BalanceService.currentCents(dao: environment.dao)
            let range = Self.monthRange(for: today)
            // 本月聚合：按月闭区间取当页数据（首页展示用；分页上限足够覆盖单月流水）。
            let page = try TransactionService.listTransactions(
                dao: environment.dao,
                start: range.start,
                end: range.end,
                page: 1,
                pageSize: 1000
            )
            var income: Cents = 0
            var expense: Cents = 0
            for item in page.items {
                switch item.txType {
                case .income: income += item.amountCents
                case .expense: expense += item.amountCents
                }
            }
            monthIncomeCents = income
            monthExpenseCents = expense
            recentItems = Array(page.items.prefix(5))
            state = page.total == 0 ? .empty : .loaded
        } catch {
            state = .failure(ErrorPresenter.describe(error))
        }
    }

    /// 手动设置/调整余额（用户纠正现实资金与账本差异；允许 0 与负数）。
    func setBalance(text: String) -> Bool {
        guard let cents = BalanceService.parseInput(text) else {
            state = .failure("余额格式非法：最多两位小数，可为负数（例如 -12.34 或 0）")
            return false
        }
        do {
            try BalanceService.setManual(dao: environment.dao, amountCents: cents)
            balanceCents = cents
            state = .success("余额已更新")
            return true
        } catch {
            state = .failure(ErrorPresenter.describe(error))
            return false
        }
    }

    /// 清空余额 → 回到"未设置"（不是置 0）。
    func clearBalance() {
        do {
            _ = try environment.dao.clearBalance()
            balanceCents = nil
            state = .success("已清除余额设置")
        } catch {
            state = .failure(ErrorPresenter.describe(error))
        }
    }

    func path(of categoryId: String) -> String {
        environment.catalog.pathOf(categoryId) ?? categoryId
    }
}

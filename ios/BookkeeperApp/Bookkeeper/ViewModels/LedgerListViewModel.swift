// 「流水」：列表（闭区间日期 / 类型 / 类目筛选 + 分页）与删除；数据全部来自 Core。
import Foundation
import BookkeeperCore

@MainActor
final class LedgerListViewModel: ObservableObject {

    @Published private(set) var state: ViewState = .idle
    @Published private(set) var items: [TransactionRecord] = []
    @Published private(set) var page: Int = 1
    @Published private(set) var pages: Int = 1
    @Published private(set) var total: Int = 0

    /// 筛选条件（nil = 不筛选）。
    @Published var filterStart: Date?
    @Published var filterEnd: Date?
    @Published var filterTxType: TxType?
    @Published var filterCategoryId: String?

    private let environment: AppEnvironment
    private let pageSize: Int

    init(environment: AppEnvironment, pageSize: Int = 20) {
        self.environment = environment
        self.pageSize = pageSize
    }

    func path(of categoryId: String) -> String {
        environment.catalog.pathOf(categoryId) ?? categoryId
    }

    func hasPrevious() -> Bool { page > 1 }
    func hasNext() -> Bool { page < pages }

    func load(page requestedPage: Int? = nil, showLoading: Bool = true) {
        if showLoading { state = .loading }
        do {
            let result = try TransactionService.listTransactions(
                dao: environment.dao,
                start: filterStart.map(DateMapper.localDate(from:)),
                end: filterEnd.map(DateMapper.localDate(from:)),
                categoryId: filterCategoryId,
                txType: filterTxType,
                page: requestedPage ?? page,
                pageSize: pageSize
            )
            items = result.items
            page = result.page
            pages = result.pages
            total = result.total
            state = result.items.isEmpty ? .empty : .loaded
        } catch {
            state = .failure(ErrorPresenter.describe(error))
        }
    }

    func applyFilters() {
        load(page: 1)
    }

    func clearFilters() {
        filterStart = nil
        filterEnd = nil
        filterTxType = nil
        filterCategoryId = nil
        load(page: 1)
    }

    func goToNextPage() {
        guard hasNext() else { return }
        load(page: page + 1, showLoading: false)
    }

    func goToPreviousPage() {
        guard hasPrevious() else { return }
        load(page: page - 1, showLoading: false)
    }

    /// 删除一笔（Core 会同步撤销余额影响）；成功后刷新当前页。
    @discardableResult
    func delete(id: String) -> Bool {
        do {
            let deleted = try TransactionService.deleteTransaction(dao: environment.dao, id: id)
            load(showLoading: false)
            state = deleted ? .success("已删除") : .failure("交易不存在")
            return deleted
        } catch {
            state = .failure(ErrorPresenter.describe(error))
            return false
        }
    }
}

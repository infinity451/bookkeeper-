// 流水详情：读取 → 编辑（金额/日期/备注/支付方式/类目）→ 删除。
// 编辑语义完全由 Core 决定（默认不重分类；只有改选类目或选择自动分类才可能改变类目与来源）。
import Foundation
import BookkeeperCore

@MainActor
final class TransactionDetailViewModel: ObservableObject {

    @Published private(set) var state: ViewState = .idle
    @Published private(set) var transaction: TransactionRecord?
    @Published var amountText: String = ""
    @Published var txDate: Date = Date()
    @Published var remark: String = ""
    @Published var payMethod: PayMethod = .other
    @Published var selectedLeafId: String?
    @Published var classificationMethod: ClassificationMethod = .manual

    let id: String
    private let environment: AppEnvironment

    init(environment: AppEnvironment, id: String) {
        self.environment = environment
        self.id = id
    }

    var categoryPath: String? {
        guard let transaction else { return nil }
        return environment.catalog.pathOf(transaction.categoryId)
    }

    var sourceDisplay: String {
        transaction?.classificationSource.rawValue ?? "-"
    }

    var selectableLeaves: [CategoryNode] {
        guard let transaction else { return [] }
        return environment.catalog.allLeaves
            .filter { $0.kind == transaction.txType.categoryKind }
            .sorted { lhs, rhs in
                let lhsTop = environment.catalog.topOf(lhs.id)?.sortOrder ?? 0
                let rhsTop = environment.catalog.topOf(rhs.id)?.sortOrder ?? 0
                if lhsTop != rhsTop { return lhsTop < rhsTop }
                return lhs.sortOrder < rhs.sortOrder
            }
    }

    func path(of leafId: String) -> String {
        environment.catalog.pathOf(leafId) ?? leafId
    }

    func load() {
        state = .loading
        do {
            guard let record = try TransactionService.getTransaction(dao: environment.dao, id: id) else {
                transaction = nil
                state = .failure("交易不存在")
                return
            }
            transaction = record
            amountText = AmountInputMapper.display(cents: record.amountCents)
            txDate = DateMapper.date(from: record.txDate)
            remark = record.remark ?? ""
            payMethod = record.payMethod
            selectedLeafId = record.categoryId
            classificationMethod = .manual
            state = .loaded
        } catch {
            state = .failure(ErrorPresenter.describe(error))
        }
    }

    @discardableResult
    func save() -> Bool {
        guard let amountCents = AmountInputMapper.cents(from: amountText) else {
            state = .failure("金额格式非法：最多两位小数、必须大于 0（例如 12.34）")
            return false
        }
        do {
            let userRules = try environment.userRuleMatches()
            _ = try TransactionService.updateTransaction(
                dao: environment.dao,
                catalog: environment.catalog,
                rules: environment.rules,
                userRules: userRules,
                id: id,
                amountCents: amountCents,
                txDate: DateMapper.localDate(from: txDate),
                remark: remark.isEmpty ? nil : remark,
                payMethod: payMethod,
                classificationMethod: classificationMethod,
                categoryId: selectedLeafId
            )
            load()
            state = .success("已保存")
            return true
        } catch {
            state = .failure(ErrorPresenter.describe(error))
            return false
        }
    }

    @discardableResult
    func delete() -> Bool {
        do {
            let deleted = try TransactionService.deleteTransaction(dao: environment.dao, id: id)
            state = deleted ? .success("已删除") : .failure("交易不存在")
            return deleted
        } catch {
            state = .failure(ErrorPresenter.describe(error))
            return false
        }
    }
}

// 「记」：手动新增一笔（金额/收支/类目/日期/备注/支付方式 + 可选自动分类）。
// 只调用 `TransactionService.createTransaction`，不自行计算分类或金额。
import Foundation
import BookkeeperCore

@MainActor
final class EntryViewModel: ObservableObject {

    @Published var amountText: String = ""
    @Published var txType: TxType = .expense
    @Published var selectedLeafId: String?
    @Published var txDate: Date = Date()
    @Published var remark: String = ""
    @Published var payMethod: PayMethod = .other
    @Published var classificationMethod: ClassificationMethod = .manual
    @Published var useFallbackOnMiss: Bool = true
    @Published private(set) var state: ViewState = .idle

    private let environment: AppEnvironment

    init(environment: AppEnvironment) {
        self.environment = environment
    }

    /// 可选叶子（按收支方向过滤：只列 kind 匹配的二级类目，与"交易只挂叶子"契约一致）。
    var selectableLeaves: [CategoryNode] {
        environment.catalog.allLeaves
            .filter { $0.kind == txType.categoryKind }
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

    /// 切换收支方向时清掉不再合法的选择。
    func onTxTypeChanged() {
        if let selectedLeafId,
           let node = environment.catalog.node(selectedLeafId),
           node.kind != txType.categoryKind {
            self.selectedLeafId = nil
        }
    }

    @discardableResult
    func save() -> Bool {
        guard let amountCents = AmountInputMapper.cents(from: amountText) else {
            state = .failure("金额格式非法：最多两位小数、必须大于 0（例如 12.34）")
            return false
        }

        var fallbackId: String?
        if useFallbackOnMiss {
            fallbackId = (try? TransactionService.fallbackLeaf(
                catalog: environment.catalog,
                txType: txType
            ))?.id
        }

        do {
            let userRules = try environment.userRuleMatches()
            _ = try TransactionService.createTransaction(
                dao: environment.dao,
                catalog: environment.catalog,
                rules: environment.rules,
                userRules: userRules,
                amountCents: amountCents,
                txType: txType,
                txDate: DateMapper.localDate(from: txDate),
                remark: remark.isEmpty ? nil : remark,
                classificationMethod: classificationMethod,
                categoryId: classificationMethod == .manual ? selectedLeafId : nil,
                fallbackCategoryId: fallbackId,
                payMethod: payMethod
            )
            reset()
            state = .success("已记一笔")
            return true
        } catch {
            state = .failure(ErrorPresenter.describe(error))
            return false
        }
    }

    func reset() {
        amountText = ""
        remark = ""
        selectedLeafId = nil
        txDate = Date()
        txType = .expense
        payMethod = .other
        classificationMethod = .manual
        useFallbackOnMiss = true
    }
}

// 「流水」：列表 + 筛选 + 分页 → 详情（编辑/删除）。
import SwiftUI
import BookkeeperCore

struct LedgerListView: View {

    @ObservedObject var environment: AppEnvironment
    @StateObject private var model: LedgerListViewModel
    /// 日期区间筛选（关闭时不传日期条件，保持"无筛选"语义）。
    @State private var useDateRange = false
    @State private var startDate = DateMapper.date(
        from: LocalDate(year: DateMapper.today.year, month: DateMapper.today.month, day: 1)
    )
    @State private var endDate = Date()

    init(environment: AppEnvironment) {
        self.environment = environment
        _model = StateObject(wrappedValue: LedgerListViewModel(environment: environment))
    }

    var body: some View {
        NavigationStack {
            List {
                Section("筛选") {
                    Picker("收支", selection: $model.filterTxType) {
                        Text("全部").tag(TxType?.none)
                        Text("支出").tag(TxType?.some(.expense))
                        Text("收入").tag(TxType?.some(.income))
                    }
                    LeafCategoryPicker(
                        title: "类目",
                        leaves: filterLeaves,
                        pathOf: model.path(of:),
                        selection: $model.filterCategoryId,
                        noneLabel: "全部类目"
                    )
                    Toggle("按日期区间筛选", isOn: $useDateRange)
                    if useDateRange {
                        DatePicker("开始", selection: $startDate, displayedComponents: .date)
                        DatePicker("结束", selection: $endDate, displayedComponents: .date)
                    }
                    HStack {
                        Button("应用") { applyFilters() }
                        Spacer()
                        Button("清除") { clearFilters() }
                    }
                }

                Section("流水（共 \(model.total) 条）") {
                    if model.items.isEmpty {
                        EmptyStateView(text: "暂无流水")
                    }
                    ForEach(model.items, id: \.id) { item in
                        NavigationLink {
                            TransactionDetailView(environment: environment, id: item.id)
                        } label: {
                            row(item)
                        }
                    }
                    .onDelete { indexSet in
                        for index in indexSet where index < model.items.count {
                            model.delete(id: model.items[index].id)
                        }
                    }
                }

                Section {
                    HStack {
                        Button("上一页") { model.goToPreviousPage() }
                            .disabled(!model.hasPrevious())
                        Spacer()
                        Text("第 \(model.page) / \(model.pages) 页")
                            .font(.footnote)
                            .foregroundStyle(.secondary)
                        Spacer()
                        Button("下一页") { model.goToNextPage() }
                            .disabled(!model.hasNext())
                    }
                    StateBanner(state: model.state)
                }
            }
            .navigationTitle("流水")
            .onAppear { model.load() }
        }
    }

    /// 可筛选的叶子（按一级/二级排序，与其它页面口径一致）。
    private var filterLeaves: [CategoryNode] {
        environment.catalog.allLeaves.sorted { lhs, rhs in
            let lhsTop = environment.catalog.topOf(lhs.id)?.sortOrder ?? 0
            let rhsTop = environment.catalog.topOf(rhs.id)?.sortOrder ?? 0
            if lhsTop != rhsTop { return lhsTop < rhsTop }
            return lhs.sortOrder < rhs.sortOrder
        }
    }

    /// 把 UI 上的日期区间写回筛选条件后交给 Core（闭区间；不新增任何筛选规则）。
    private func applyFilters() {
        model.filterStart = useDateRange ? startDate : nil
        model.filterEnd = useDateRange ? endDate : nil
        model.applyFilters()
    }

    private func clearFilters() {
        useDateRange = false
        model.clearFilters()
    }

    private func row(_ item: TransactionRecord) -> some View {
        HStack {
            VStack(alignment: .leading, spacing: 2) {
                Text(model.path(of: item.categoryId))
                Text("\(item.txDate.description)　\(item.remark ?? "-")")
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
            Spacer()
            Text(signedDisplay(item))
                .monospacedDigit()
                .foregroundStyle(item.txType == .income ? .green : .primary)
        }
    }

    private func signedDisplay(_ item: TransactionRecord) -> String {
        let magnitude = AmountInputMapper.display(cents: item.amountCents)
        return item.txType == .income ? "+¥\(magnitude)" : "-¥\(magnitude)"
    }
}

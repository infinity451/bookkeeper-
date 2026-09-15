// 「流水」：列表 + 筛选 + 分页 → 详情（编辑/删除）。
import SwiftUI
import BookkeeperCore

struct LedgerListView: View {

    @ObservedObject var environment: AppEnvironment
    @StateObject private var model: LedgerListViewModel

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
                    HStack {
                        Button("应用") { model.applyFilters() }
                        Spacer()
                        Button("清除") { model.clearFilters() }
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

// 流水详情：展示来源与类目 → 编辑（金额/日期/备注/支付方式/类目/是否重跑自动分类）→ 删除。
import SwiftUI
import BookkeeperCore

struct TransactionDetailView: View {

    @ObservedObject var environment: AppEnvironment
    @StateObject private var model: TransactionDetailViewModel
    @Environment(\.dismiss) private var dismiss
    @State private var confirmDelete = false

    init(environment: AppEnvironment, id: String) {
        self.environment = environment
        _model = StateObject(wrappedValue: TransactionDetailViewModel(environment: environment, id: id))
    }

    var body: some View {
        Form {
            if let transaction = model.transaction {
                Section("当前记录") {
                    LabeledContent("类型", value: transaction.txType == .expense ? "支出" : "收入")
                    LabeledContent("类目", value: model.categoryPath ?? "-")
                    LabeledContent("来源", value: model.sourceDisplay)
                }

                Section("编辑") {
                    AmountField(title: "金额（元，最多两位小数）", text: $model.amountText)
                    DatePicker("日期", selection: $model.txDate, displayedComponents: .date)
                    TextField("备注", text: $model.remark)
                    Picker("支付方式", selection: $model.payMethod) {
                        ForEach(PayMethod.allCases, id: \.self) { method in
                            Text(method.rawValue).tag(method)
                        }
                    }
                    Picker("记账方式", selection: $model.classificationMethod) {
                        Text("保持原分类").tag(ClassificationMethod.manual)
                        Text("重新自动分类").tag(ClassificationMethod.auto)
                    }
                    .pickerStyle(.segmented)
                    LeafCategoryPicker(
                        title: "类目",
                        leaves: model.selectableLeaves,
                        pathOf: model.path(of:),
                        selection: $model.selectedLeafId,
                        allowsNone: false
                    )
                }

                Section {
                    Button("保存修改") { model.save() }
                        .buttonStyle(.borderedProminent)
                    Button("删除这笔", role: .destructive) { confirmDelete = true }
                    StateBanner(state: model.state)
                }
            } else {
                Section {
                    EmptyStateView(text: "交易不存在")
                    StateBanner(state: model.state)
                }
            }
        }
        .navigationTitle("流水详情")
        .onAppear { model.load() }
        .alert("确认删除这笔交易？", isPresented: $confirmDelete) {
            Button("删除", role: .destructive) {
                if model.delete() { dismiss() }
            }
            Button("取消", role: .cancel) { }
        }
    }
}

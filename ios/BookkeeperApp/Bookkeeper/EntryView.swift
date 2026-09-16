// 「记」：手动新增一笔。UI 只收集输入并调用 `TransactionService.createTransaction`。
import SwiftUI
import BookkeeperCore

struct EntryView: View {

    @ObservedObject var environment: AppEnvironment
    @StateObject private var model: EntryViewModel

    init(environment: AppEnvironment) {
        self.environment = environment
        _model = StateObject(wrappedValue: EntryViewModel(environment: environment))
    }

    var body: some View {
        NavigationStack {
            Form {
                Section("AI") {
                    NavigationLink("用一句话记账（AI 候选 → 确认后入账）") {
                        AiEntryView(environment: environment)
                    }
                }

                Section("金额与收支") {
                    AmountField(title: "金额（元，最多两位小数）", text: $model.amountText)
                    Picker("收支", selection: $model.txType) {
                        Text("支出").tag(TxType.expense)
                        Text("收入").tag(TxType.income)
                    }
                    .pickerStyle(.segmented)
                    .onChange(of: model.txType) { _ in
                        model.onTxTypeChanged()
                    }
                }

                Section("分类") {
                    Picker("记账方式", selection: $model.classificationMethod) {
                        Text("手动选择").tag(ClassificationMethod.manual)
                        Text("自动分类").tag(ClassificationMethod.auto)
                    }
                    .pickerStyle(.segmented)

                    if model.classificationMethod == .manual {
                        LeafCategoryPicker(
                            title: "类目",
                            leaves: model.selectableLeaves,
                            pathOf: model.path(of:),
                            selection: $model.selectedLeafId
                        )
                    } else {
                        Toggle("未命中时归「其他」", isOn: $model.useFallbackOnMiss)
                        Text("自动分类先按备注匹配内置规则；未命中时按兜底类目处理，绝不猜测分类。")
                            .font(.caption)
                            .foregroundStyle(.secondary)
                    }
                }

                Section("其他") {
                    DatePicker("日期", selection: $model.txDate, displayedComponents: .date)
                    TextField("备注", text: $model.remark)
                    Picker("支付方式", selection: $model.payMethod) {
                        ForEach(PayMethod.allCases, id: \.self) { method in
                            Text(method.rawValue).tag(method)
                        }
                    }
                }

                Section {
                    Button("保存") { model.save() }
                        .buttonStyle(.borderedProminent)
                    StateBanner(state: model.state)
                }
            }
            .navigationTitle("记一笔")
        }
    }
}

// 预算 + 建议页（SwiftUI）：所有数字来自 Core `BudgetService`（经 `BudgetViewModel` 发布）。
//
// 纪律：UI 零业务计算 —— 只做"输入金额 → 调 Service"、"取 Service 结果 → 文本映射"；
// 建议是辅助信息，仅在用户点击时请求，且不会改动任何预算/账务。
import SwiftUI
import BookkeeperCore

struct BudgetView: View {

    @ObservedObject var environment: AppEnvironment
    @StateObject private var model: BudgetViewModel

    init(environment: AppEnvironment) {
        self.environment = environment
        _model = StateObject(wrappedValue: BudgetViewModel(environment: environment))
    }

    var body: some View {
        NavigationStack {
            List {
                totalSection
                categorySection
                progressSection
                if !model.budgets.orphans.isEmpty {
                    orphanSection
                }
                adviceSection
                Section {
                    StateBanner(state: model.state)
                }
            }
            .navigationTitle("预算")
            .toolbar {
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button("刷新") { model.load() }
                }
            }
            .onAppear { model.load() }
        }
    }

    // MARK: - 总预算

    private var totalSection: some View {
        Section("总预算（元）") {
            AmountField(title: "例如 3000 或 1234.56", text: $model.totalAmountText)
            Button("保存总预算") { model.saveTotal() }
                .disabled(model.totalAmountText.isEmpty)
            if let total = model.progress?.total {
                LabeledContent("当月预算", value: BudgetViewModel.yuanText(total.budgetCents))
                LabeledContent("已支出", value: BudgetViewModel.yuanText(total.spentCents))
                LabeledContent("剩余", value: BudgetViewModel.yuanText(total.remainingCents))
                LabeledContent("使用率", value: model.usageText(total.usagePct))
                Text(model.levelText(total.level))
                    .font(.footnote)
                    .foregroundStyle(total.over ? .orange : .secondary)
            } else {
                Text("尚未设置总预算（未设置 ≠ 预算为 0）")
                    .font(.footnote)
                    .foregroundStyle(.secondary)
            }
        }
    }

    // MARK: - 分类预算

    private var categorySection: some View {
        Section("分类预算（一级支出类目，含其全部二级）") {
            Picker("一级类目", selection: $model.selectedTopId) {
                ForEach(model.expenseTops, id: \.id) { node in
                    Text(node.name).tag(Optional(node.id))
                }
            }
            AmountField(title: "例如 500", text: $model.categoryAmountText)
            Button("保存分类预算") { model.saveCategory() }
                .disabled(model.categoryAmountText.isEmpty || model.selectedTopId == nil)
        }
    }

    // MARK: - 当月进度（窗口 = 当月 1 日 .. 今天）

    private var progressSection: some View {
        Section("当月进度（\(model.progress?.month ?? "-")，数据截至 \(model.progress?.asOf ?? "-")）") {
            if let categories = model.progress?.categories, !categories.isEmpty {
                ForEach(categories, id: \.categoryId) { item in
                    VStack(alignment: .leading, spacing: 2) {
                        HStack {
                            Text(item.categoryName ?? "-")
                            Spacer()
                            Text(BudgetViewModel.yuanText(item.spentCents) + " / " + BudgetViewModel.yuanText(item.budgetCents))
                                .monospacedDigit()
                        }
                        Text("剩余 \(BudgetViewModel.yuanText(item.remainingCents)) ｜ 使用率 \(model.usageText(item.usagePct)) ｜ \(model.levelText(item.level))")
                            .font(.caption)
                            .foregroundStyle(item.over ? .orange : .secondary)
                    }
                }
            } else {
                Text("尚未设置分类预算").font(.footnote).foregroundStyle(.secondary)
            }
        }
    }

    // MARK: - 悬空预算（类目已删除）

    private var orphanSection: some View {
        Section("悬空预算（类目已删除）") {
            ForEach(model.budgets.orphans, id: \.id) { item in
                Text("原预算 \(BudgetViewModel.yuanText(item.amountCents))：记录保留，但不参与当月计算。")
                    .font(.footnote)
                    .foregroundStyle(.secondary)
            }
        }
    }

    // MARK: - 建议（显式点击触发；辅助信息）

    private var adviceSection: some View {
        Section("预算建议（仅供参考，不会自动改动预算）") {
            Button {
                model.requestAdvice()
            } label: {
                HStack {
                    Text("生成预算建议")
                    if model.isRequestingAdvice {
                        Spacer()
                        ProgressView()
                    }
                }
            }
            .disabled(model.isRequestingAdvice)

            if let advice = model.advice {
                if let text = advice.advice {
                    Text(text)
                } else if let reason = advice.error {
                    Text(reason).font(.footnote).foregroundStyle(.secondary)
                }
                if let sent = advice.summaryText {
                    DisclosureGroup("本次发给 AI 的摘要（只含聚合数字，不含备注/商户）") {
                        Text(sent).font(.caption).monospacedDigit()
                    }
                }
            } else {
                Text("未设置预算时不会调用 AI；建议仅基于聚合数字生成，由你自己决定是否调整预算。")
                    .font(.footnote)
                    .foregroundStyle(.secondary)
            }
        }
    }
}

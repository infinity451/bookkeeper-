// 首页（IA 中的「月报」）：个人余额 + 本月收入/支出 + 最近流水。
// 展示的数据全部来自 Core（`BalanceService` / `TransactionService.listTransactions`），UI 不自行计算口径。
import SwiftUI
import BookkeeperCore

struct MonthlyHomeView: View {

    @ObservedObject var environment: AppEnvironment
    @StateObject private var model: HomeViewModel
    @State private var isAdjustingBalance = false
    @State private var balanceInput = ""

    init(environment: AppEnvironment) {
        self.environment = environment
        _model = StateObject(wrappedValue: HomeViewModel(environment: environment))
    }

    var body: some View {
        NavigationStack {
            List {
                Section("个人余额") {
                    HStack {
                        Text(model.isBalanceConfigured ? "当前余额" : "余额未设置")
                        Spacer()
                        Text(model.balanceDisplay)
                            .font(.title3)
                            .monospacedDigit()
                    }
                    Button("调整余额") {
                        balanceInput = ""
                        isAdjustingBalance = true
                    }
                }

                Section("本月") {
                    LabeledContent("收入", value: model.monthIncomeDisplay)
                    LabeledContent("支出", value: model.monthExpenseDisplay)
                }

                // 月报（默认最近已完成月、部分月"截至今日"）+ 异常提醒：数字全部来自 Core `ReportService`。
                Section("月报") {
                    NavigationLink {
                        ReportView(environment: environment)
                    } label: {
                        Label("月报与异常提醒", systemImage: "chart.bar.xaxis")
                    }
                }

                // 查账（iOS-7）：一句话问账 → 四态结果；AI 只识别意图，数字全部由本地查询产出。
                Section("查账") {
                    NavigationLink {
                        AskView(environment: environment)
                    } label: {
                        Label("查账（自然语言）", systemImage: "text.magnifyingglass")
                    }
                }

                // 数据与安全（iOS-8）：本地文件导出/恢复（系统文件选择器；无分享/无云上传/无自动备份）。
                Section("数据与安全") {
                    NavigationLink {
                        DataSecurityView(environment: environment)
                    } label: {
                        Label("导出 / 恢复（本地文件）", systemImage: "lock.doc")
                    }
                }

                Section("最近流水") {
                    if model.recentItems.isEmpty {
                        EmptyStateView(text: "本月暂无流水")
                    } else {
                        ForEach(model.recentItems, id: \.id) { item in
                            HStack {
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(model.path(of: item.categoryId))
                                    Text(item.remark ?? "-")
                                        .font(.caption)
                                        .foregroundStyle(.secondary)
                                }
                                Spacer()
                                Text(signedDisplay(item))
                                    .monospacedDigit()
                                    .foregroundStyle(item.txType == .income ? .green : .primary)
                            }
                        }
                    }
                }

                Section {
                    StateBanner(state: model.state)
                }
            }
            .navigationTitle("月报")
            .toolbar {
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button("刷新") { model.load() }
                }
            }
            .onAppear { model.load() }
            .sheet(isPresented: $isAdjustingBalance) { balanceSheet }
        }
    }

    private var balanceSheet: some View {
        NavigationStack {
            Form {
                Section("余额（元）") {
                    AmountField(title: "例如 1234.56、0 或 -50", text: $balanceInput)
                    Text("用于纠正现实资金与账本计算的差异；未设置时记账不会自动联动。")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
                Section {
                    Button("保存") {
                        if model.setBalance(text: balanceInput) {
                            isAdjustingBalance = false
                        }
                    }
                    .disabled(balanceInput.isEmpty)

                    Button("清除余额设置（回到未设置）", role: .destructive) {
                        model.clearBalance()
                        isAdjustingBalance = false
                    }
                    StateBanner(state: model.state)
                }
            }
            .navigationTitle("调整余额")
            .toolbar {
                ToolbarItem(placement: .navigationBarLeading) {
                    Button("取消") { isAdjustingBalance = false }
                }
            }
        }
    }

    private func signedDisplay(_ item: TransactionRecord) -> String {
        let magnitude = AmountInputMapper.display(cents: item.amountCents)
        return item.txType == .income ? "+¥\(magnitude)" : "-¥\(magnitude)"
    }
}

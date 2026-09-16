// 月报 + 异常提醒页（SwiftUI）：所有数字来自 `ReportService`（经 `ReportViewModel` 发布）。
//
// 纪律：UI 零业务计算 —— 本文件只做"取 Service 结果 → 文本/图表映射"；
// 趋势图用系统 Swift Charts（iOS 16+），坐标值是 Service 给出的整数分换算成元的展示值。
import Charts
import SwiftUI
import BookkeeperCore

struct ReportView: View {

    @ObservedObject var environment: AppEnvironment
    @StateObject private var model: ReportViewModel

    init(environment: AppEnvironment) {
        self.environment = environment
        _model = StateObject(wrappedValue: ReportViewModel(environment: environment))
    }

    var body: some View {
        List {
            monthSection

            if let report = model.report {
                Section("收支分列") {
                    LabeledContent("支出", value: model.expenseTotalText)
                    LabeledContent("收入", value: model.incomeTotalText)
                }

                Section("环比") {
                    LabeledContent("支出", value: model.comparisonText(
                        applicable: report.comparison.applicable,
                        reason: report.comparison.reason,
                        side: report.comparison.expense
                    ))
                    LabeledContent("收入", value: model.comparisonText(
                        applicable: report.comparison.applicable,
                        reason: report.comparison.reason,
                        side: report.comparison.income
                    ))
                }

                Section("支出结构（一级类目，金额含其下二级明细）") {
                    categoryRows(report.expenseByCategory, emptyText: "本月无支出")
                }

                Section("收入结构（一级类目，金额含其下二级明细）") {
                    categoryRows(report.incomeByCategory, emptyText: "本月无收入")
                }

                Section("近 12 个月趋势（空月记 0）") {
                    trendChart(report.trend)
                        .frame(height: 200)
                    DisclosureGroup("按月明细") {
                        ForEach(report.trend, id: \.month) { point in
                            Text(model.trendLine(point))
                                .font(.footnote)
                                .monospacedDigit()
                        }
                    }
                }

                Section(header: Text(model.alertThresholdText)) {
                    alertsContent
                }
            }

            Section {
                StateBanner(state: model.state)
            }
        }
        .navigationTitle("月报")
        .toolbar {
            ToolbarItem(placement: .navigationBarTrailing) {
                Button("刷新") { model.load(month: model.requestedMonth) }
            }
        }
        .onAppear { model.loadIfNeeded() }
    }

    // MARK: - 月份选择

    private var monthSection: some View {
        Section("月份") {
            LabeledContent("当前月", value: model.monthTitle)
            if let note = model.partialNote {
                Text(note).font(.footnote).foregroundStyle(.orange)
            } else {
                Text("已完成自然月：环比与异常提醒按基准口径评估。")
                    .font(.footnote)
                    .foregroundStyle(.secondary)
            }
            HStack {
                Button("上月") { model.loadPreviousMonth() }
                Spacer()
                Button("最近已完成月") { model.loadDefaultMonth() }
                Spacer()
                Button("下月") { model.loadNextMonth() }
            }
            .buttonStyle(.bordered)
            .disabled(model.report == nil)
        }
    }

    // MARK: - 一级类目汇总

    @ViewBuilder
    private func categoryRows(_ items: [CategoryTotal], emptyText: String) -> some View {
        if items.isEmpty {
            Text(emptyText).font(.footnote).foregroundStyle(.secondary)
        } else {
            ForEach(items, id: \.id) { item in
                VStack(alignment: .leading, spacing: 4) {
                    HStack {
                        Text(item.name)
                        Spacer()
                        Text(ReportViewModel.yuanText(item.amountCents)).monospacedDigit()
                        Text(model.shareText(item.sharePct))
                            .font(.caption)
                            .foregroundStyle(.secondary)
                    }
                    ProgressView(value: item.sharePct, total: 100)
                }
            }
        }
    }

    // MARK: - 趋势（Swift Charts：只映射 Service 给的 12 个点）

    private func trendChart(_ trend: [TrendPoint]) -> some View {
        Chart {
            ForEach(trend, id: \.month) { point in
                BarMark(
                    x: .value("月份", point.month),
                    y: .value("金额", ReportViewModel.yuan(point.expenseCents))
                )
                .foregroundStyle(by: .value("类型", "支出"))

                BarMark(
                    x: .value("月份", point.month),
                    y: .value("金额", ReportViewModel.yuan(point.incomeCents))
                )
                .foregroundStyle(by: .value("类型", "收入"))
            }
        }
        .chartLegend(position: .bottom)
    }

    // MARK: - 异常提醒（判定与数字全部来自 Service）

    @ViewBuilder
    private var alertsContent: some View {
        if let alerts = model.alerts {
            if !alerts.evaluated {
                Text(alerts.reason ?? "本月不做异常提醒")
                    .font(.footnote)
                    .foregroundStyle(.secondary)
            } else if alerts.alerts.isEmpty {
                Text("本月无异常支出").font(.footnote).foregroundStyle(.secondary)
            } else {
                ForEach(alerts.alerts, id: \.categoryId) { item in
                    VStack(alignment: .leading, spacing: 2) {
                        HStack {
                            Text(item.categoryName)
                            Spacer()
                            Text(ReportViewModel.yuanText(item.monthTotalCents))
                                .monospacedDigit()
                                .foregroundStyle(.orange)
                        }
                        Text("前 3 个月月均 \(ReportViewModel.derivedCentsText(item.baselineAvg)) ｜ \(ReportViewModel.ratioText(item.ratio))×")
                            .font(.caption)
                            .foregroundStyle(.secondary)
                    }
                }
            }
            ForEach(alerts.notes, id: \.categoryId) { note in
                Text("\(note.categoryName)：\(note.reason)")
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
        } else {
            Text("暂无提醒结果").font(.footnote).foregroundStyle(.secondary)
        }
    }
}

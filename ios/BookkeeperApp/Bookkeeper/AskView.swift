// 查账页（SwiftUI）：一句话问账 → 四态展示（ok / 需要补充 / 暂不支持 / 错误）。
//
// 纪律：UI 零计算 —— 只把 Core `AskService` 的结果拼成文案；金额/笔数/时间段全部来自服务层。
import SwiftUI
import BookkeeperCore

struct AskView: View {

    @ObservedObject var environment: AppEnvironment
    @StateObject private var model: AskViewModel

    init(environment: AppEnvironment) {
        self.environment = environment
        _model = StateObject(wrappedValue: AskViewModel(environment: environment))
    }

    var body: some View {
        List {
            Section("问一句") {
                TextField("例如：本月支出了多少", text: $model.text, axis: .vertical)
                    .lineLimit(1...3)
                Button {
                    model.ask()
                } label: {
                    HStack {
                        Text("查询")
                        if model.isAsking {
                            Spacer()
                            ProgressView()
                        }
                    }
                }
                .disabled(!model.canAsk)
                Text("支持：本月/上月/今天/近 N 天/指定月份/起止日期 + 支出/收入/结余/笔数 + 类目（如「本月餐饮花了多少」）。")
                    .font(.footnote)
                    .foregroundStyle(.secondary)
            }

            if let result = model.result {
                Section("结果") {
                    if let answer = model.answerText {
                        Text(answer).font(.title3).monospacedDigit()
                    }
                    if let notice = model.noticeText {
                        Text(notice).font(.footnote).foregroundStyle(.orange)
                    }
                    if result.status == "ok" {
                        LabeledContent("意图", value: result.intent?.rawValue ?? "-")
                        LabeledContent("时间类型", value: result.timeType?.rawValue ?? "-")
                        LabeledContent("区间", value: "\(result.periodFrom ?? "-") ~ \(result.periodTo ?? "-")")
                        LabeledContent("类目", value: result.categoryName ?? "全部")
                    }
                }
            }

            Section {
                StateBanner(state: model.state)
            }

            Section("说明") {
                Text("查账只读本地账本：AI 只识别意图枚举，金额与笔数由本地确定性查询产出，不会改动任何记录。")
                    .font(.footnote)
                    .foregroundStyle(.secondary)
            }
        }
        .navigationTitle("查账")
    }
}

// AI 记账页：一句话输入 → 候选（含"需要补充"提示）→ 用户确认后才落账。
// 明确区分「AI 候选」与「已确认交易」；解析成功不等于入账。
import SwiftUI
import BookkeeperCore

struct AiEntryView: View {

    @ObservedObject var environment: AppEnvironment
    @StateObject private var model: AiEntryViewModel

    init(environment: AppEnvironment) {
        self.environment = environment
        _model = StateObject(wrappedValue: AiEntryViewModel(environment: environment))
    }

    var body: some View {
        Form {
            Section("一句话记账") {
                TextField("例如：今天美团外卖 30.5 元", text: $model.text, axis: .vertical)
                    .lineLimit(1...3)
                Picker("AI 模式", selection: $model.mode) {
                    Text("用户 Key").tag(AiMode.userKey)
                    Text("Gateway").tag(AiMode.gateway)
                }
                .pickerStyle(.segmented)
                Button("解析候选") { model.analyze() }
                    // 分析进行中禁用（远端调用在后台跑，避免重复提交）
                    .disabled(model.isAnalyzing
                              || model.text.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                StateBanner(state: model.state)
            }

            if model.mode == .userKey {
                Section("DeepSeek API Key") {
                    HStack {
                        Text("当前 Key")
                        Spacer()
                        Text(model.maskedKey).foregroundStyle(.secondary)
                    }
                    SecureField("粘贴 API Key（只存本机 Keychain）", text: $model.keyInput)
                    HStack {
                        Button("保存") { model.saveKey() }
                            .disabled(model.keyInput.isEmpty)
                        Spacer()
                        Button("删除", role: .destructive) { model.clearKey() }
                            .disabled(!model.hasKey)
                    }
                }
            } else {
                Section("Gateway") {
                    Text(model.gatewayConfigured
                         ? "Gateway 已配置（正式域名就绪后启用）"
                         : "Gateway 未配置：当前阶段请使用「用户 Key」模式。")
                        .font(.footnote)
                        .foregroundStyle(.secondary)
                }
            }

            if let parsed = model.parsed {
                Section("AI 候选（未入账）") {
                    LabeledContent("收支", value: parsed.txType == .expense ? "支出" : "收入")
                    LabeledContent("金额", value: parsed.amountCents.map { "¥" + AmountInputMapper.display(cents: $0) } ?? "需补充")
                    LabeledContent("日期", value: parsed.txDate?.description ?? "需补充")
                    if let merchant = parsed.merchant {
                        LabeledContent("商户", value: merchant)
                    }
                    if let note = parsed.dateNote {
                        Text(note).font(.footnote).foregroundStyle(.orange)
                    }
                    if let need = parsed.need {
                        Text("需要补充：\(need.rawValue)")
                            .font(.footnote)
                            .foregroundStyle(.orange)
                    }
                    if parsed.candidates.isEmpty {
                        EmptyStateView(text: "没有候选类目，请到「记」里手动选择")
                    } else {
                        Picker("类目候选", selection: $model.selectedCandidateIndex) {
                            ForEach(Array(parsed.candidates.enumerated()), id: \.offset) { index, candidate in
                                Text("\(candidate.categoryPath ?? "未分类")（\(candidate.source.rawValue)）")
                                    .tag(index)
                            }
                        }
                    }
                    Picker("支付方式", selection: $model.payMethod) {
                        ForEach(PayMethod.allCases, id: \.self) { method in
                            Text(method.rawValue).tag(method)
                        }
                    }
                }

                Section {
                    Button("确认记账") { model.confirm() }
                        .buttonStyle(.borderedProminent)
                        // 金额/类目未定、日期未确定（需澄清）、分析进行中 → 均不可确认（不落 1970 占位日期）
                        .disabled(parsed.amountCents == nil || parsed.candidates.isEmpty
                                  || parsed.txDate == nil || model.isAnalyzing)
                    Text("确认后才调用记账核心写入本地库；AI 不会自动入账。")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
            }
        }
        .navigationTitle("AI 记账")
    }
}

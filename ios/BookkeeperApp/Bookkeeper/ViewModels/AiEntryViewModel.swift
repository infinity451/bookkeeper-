// AI 记账入口 ViewModel：输入 → （本地解析优先）候选 → 用户确认 → 经确定性核心落账。
// AI 只产生候选；本类不做任何账务计算，也不在未确认时写库。
import Foundation
import BookkeeperCore

@MainActor
final class AiEntryViewModel: ObservableObject {

    @Published var text: String = ""
    @Published var mode: AiMode = AiMode.fromWire(UserDefaults.standard.string(forKey: "aiMode"))
    @Published var payMethod: PayMethod = .other
    @Published private(set) var parsed: AiParseState?
    @Published var selectedCandidateIndex: Int = 0
    @Published private(set) var state: ViewState = .idle
    @Published private(set) var lastConfirm: AiConfirmResult?
    @Published var keyInput: String = ""
    @Published private(set) var maskedKey: String = "未配置"

    private let environment: AppEnvironment
    private let keyStore: AiKeyStoring
    private let gatewayConfig: GatewayConfig?
    private let clientOverride: AiSuggestionClient?

    init(environment: AppEnvironment,
         keyStore: AiKeyStoring = KeychainAiKeyStore(),
         gatewayConfig: GatewayConfig? = nil,
         clientOverride: AiSuggestionClient? = nil) {
        self.environment = environment
        self.keyStore = keyStore
        self.gatewayConfig = gatewayConfig
        self.clientOverride = clientOverride
        refreshKeyDisplay()
    }

    var hasKey: Bool { (keyStore.load()?.isEmpty == false) }
    var gatewayConfigured: Bool { gatewayConfig?.isConfigured == true }

    var selectedCandidate: AiCandidate? {
        guard let candidates = parsed?.candidates, candidates.indices.contains(selectedCandidateIndex) else { return nil }
        return candidates[selectedCandidateIndex]
    }

    func refreshKeyDisplay() {
        maskedKey = AiKeyMask.mask(keyStore.load())
    }

    @discardableResult
    func saveKey() -> Bool {
        let trimmed = keyInput.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else {
            state = .failure("请填写 DeepSeek API Key")
            return false
        }
        guard keyStore.save(trimmed) else {
            state = .failure("Key 保存失败")
            return false
        }
        keyInput = ""
        refreshKeyDisplay()
        state = .success("Key 已保存（仅本机 Keychain）")
        return true
    }

    func clearKey() {
        _ = keyStore.clear()
        refreshKeyDisplay()
        state = .success("Key 已删除")
    }

    /// 解析输入（本地优先；必要时才触网）。不写库。
    func analyze(today: LocalDate = DateMapper.today) {
        state = .loading
        parsed = nil
        selectedCandidateIndex = 0
        lastConfirm = nil

        let client: AiSuggestionClient?
        if let clientOverride {
            client = clientOverride
        } else {
            switch mode {
            case .userKey:
                guard let key = keyStore.load(), !key.isEmpty else {
                    state = .failure("未配置 DeepSeek API Key：请先填写 Key，或切换到 Gateway 模式")
                    return
                }
                client = DeepSeekSuggestionClient(config: DeepSeekConfig(apiKey: key))
            case .gateway:
                guard let gatewayConfig, gatewayConfig.isConfigured else {
                    state = .failure("Gateway 未配置（正式域名/Token 尚未就绪）")
                    return
                }
                client = GatewaySuggestionClient(config: gatewayConfig)
            }
        }

        let result = AiEntryService.resolve(
            text: text,
            today: today,
            catalog: environment.catalog,
            rules: environment.rules,
            userRules: (try? environment.userRuleMatches()) ?? [],
            client: client
        )
        parsed = result
        switch result.status {
        case .error: state = .failure(result.error ?? "AI 调用失败")
        case .confirm: state = .failure(result.error ?? needText(result.need))
        case .success: state = .loaded
        }
    }

    /// 用户确认 → 落账（走 `TransactionService` 的全部确定性校验）。
    @discardableResult
    func confirm() -> Bool {
        guard let parsed, let candidate = selectedCandidate else {
            state = .failure("没有可确认的候选，请先解析")
            return false
        }
        let result = AiEntryService.confirm(
            state: parsed,
            selection: candidate,
            payMethod: payMethod,
            dao: environment.dao,
            catalog: environment.catalog,
            rules: environment.rules,
            userRules: (try? environment.userRuleMatches()) ?? []
        )
        lastConfirm = result
        if result.ok {
            state = .success("已按候选记账（可在流水中查看/修改）")
            return true
        }
        state = .failure(result.error ?? "记账失败")
        return false
    }

    private func needText(_ need: AiNeed?) -> String {
        switch need {
        case .amount: return "未能确定金额，请补充金额后重试（或在「记」里手动记账）"
        case .date: return "日期无法唯一确定，请补充日期"
        case .category: return "没有可用的类目候选，请手动选择类目"
        case nil: return "请补充信息后重试"
        }
    }
}

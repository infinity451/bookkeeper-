// AI 记账入口 ViewModel：输入 → （本地解析优先）候选 → 用户确认 → 经确定性核心落账。
// AI 只产生候选；本类不做任何账务计算，也不在未确认时写库。
// 线程纪律：远端调用是同步 HTTP（最坏等待到超时，默认约 35 秒）→ 只在后台任务里跑，
// 主 actor 只负责发布状态；分析期间禁止重复提交与确认（UI 同步禁用按钮）。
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
    /// 分析进行中（UI 据此禁用"解析候选"/"确认记账"；期间重复提交与确认一律被忽略）。
    @Published private(set) var isAnalyzing: Bool = false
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

    /// 解析输入（本地优先；必要时才触网）。不写库，也不阻塞调用方。
    ///
    /// 远端调用在**后台任务**（`Task.detached`）中执行，完成后回主 actor 发布状态；
    /// 返回的 `Task` 只是为了让调用方可等待（UI 直接忽略），不代表同步完成。
    /// 分析进行中重复调用**直接忽略**（返回 nil，不产生第二次请求）。
    @discardableResult
    func analyze(today: LocalDate = DateMapper.today) -> Task<Void, Never>? {
        guard !isAnalyzing else { return nil }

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
                    return nil
                }
                client = DeepSeekSuggestionClient(config: DeepSeekConfig(apiKey: key))
            case .gateway:
                guard let gatewayConfig, gatewayConfig.isConfigured else {
                    state = .failure("Gateway 未配置（正式域名/Token 尚未就绪）")
                    return nil
                }
                client = GatewaySuggestionClient(config: gatewayConfig)
            }
        }

        // 入参快照：只在主 actor 上取一次（`AppEnvironment` 是 @MainActor 隔离，不能从后台线程读）。
        let input = AnalyzeInput(
            text: text,
            today: today,
            catalog: environment.catalog,
            rules: environment.rules,
            userRules: (try? environment.userRuleMatches()) ?? [],
            client: client
        )
        isAnalyzing = true

        return Task.detached(priority: .userInitiated) { [weak self] in
            let result = AiEntryService.resolve(
                text: input.text,
                today: input.today,
                catalog: input.catalog,
                rules: input.rules,
                userRules: input.userRules,
                client: input.client
            )
            guard let self = self else { return }
            await self.apply(result)
        }
    }

    /// 后台解析结果 → 主 actor 状态（保持既有 success / need / failure 三态语义不变）。
    private func apply(_ result: AiParseState) {
        parsed = result
        switch result.status {
        case .error: state = .failure(result.error ?? "AI 调用失败")
        case .confirm: state = .failure(result.error ?? needText(result.need))
        case .success: state = .loaded
        }
        isAnalyzing = false
    }

    /// 用户确认 → 落账（走 `TransactionService` 的全部确定性校验）。
    @discardableResult
    func confirm() -> Bool {
        // 分析进行中不得确认（UI 亦禁用按钮）；此处只拒绝，不覆盖正在进行的 loading 状态。
        guard !isAnalyzing else { return false }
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

    /// 后台解析的入参快照（主 actor 上构造一次，之后只读）。
    /// `@unchecked Sendable`：这些对象在分析期间不再被写入（目录/规则是只读冻结数据，`client` 只做一次同步请求）。
    private struct AnalyzeInput: @unchecked Sendable {
        let text: String
        let today: LocalDate
        let catalog: CategoryCatalog
        let rules: [BuiltinRule]
        let userRules: [UserRuleMatch]
        let client: AiSuggestionClient?
    }
}

// 查账 ViewModel：只做"用户问句 → Core `AskService` → 四态展示"。
//
// 纪律（对齐 IOS-TASKBOOK §iOS-7）：
// - 意图识别/时间解析/类目解析/聚合全部在 Core；本类不解析任何日期、类目或数字；
// - AI 只是意图识别器（只给 {intent, time_type} 枚举），金额与笔数一律来自本地账本；
// - 意图通道是同步 HTTP（最坏等到超时）→ 在后台任务里执行，完成后回主 actor 发布状态，期间禁止重复提交；
// - 未配置 AI 通道时给出提示（沿用 iOS-4 / iOS-6 的同一处理方式）。
import Foundation
import BookkeeperCore

@MainActor
final class AskViewModel: ObservableObject {

    @Published var text: String = ""
    @Published private(set) var state: ViewState = .idle
    @Published private(set) var result: AskResult?
    @Published private(set) var isAsking = false

    private let environment: AppEnvironment
    private let keyStore: AiKeyStoring
    private let gatewayConfig: GatewayConfig?
    private let intentClientOverride: AskIntentClient?
    private let todayOverride: LocalDate?

    init(
        environment: AppEnvironment,
        keyStore: AiKeyStoring = KeychainAiKeyStore(),
        gatewayConfig: GatewayConfig? = nil,
        intentClientOverride: AskIntentClient? = nil,
        today: LocalDate? = nil
    ) {
        self.environment = environment
        self.keyStore = keyStore
        self.gatewayConfig = gatewayConfig
        self.intentClientOverride = intentClientOverride
        self.todayOverride = today
    }

    var today: LocalDate { todayOverride ?? DateMapper.today }

    var canAsk: Bool { !text.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty && !isAsking }

    // MARK: - 查询（用户显式触发；后台执行）

    /// 发起一次查账；返回的 `Task` 仅为便于调用方/测试等待（UI 直接忽略）。
    /// 正在查询时重复调用会被忽略（返回 nil，不产生第二次请求）。
    @discardableResult
    func ask() -> Task<Void, Never>? {
        guard !isAsking else { return nil }
        guard let client = resolveIntentClient() else {
            result = nil
            state = .failure("未配置 AI 通道：请在「AI 记账」页填写 DeepSeek API Key，或等待 Gateway 就绪")
            return nil
        }

        isAsking = true
        state = .loading
        result = nil
        let input = AskInput(
            dao: environment.dao,
            catalog: environment.catalog,
            text: text.trimmingCharacters(in: .whitespacesAndNewlines),
            today: today,
            client: client
        )

        return Task.detached(priority: .userInitiated) { [weak self] in
            let outcome: Result<AskResult, Error>
            do {
                // trace 仅用于诊断/评测，App 侧不请求（与 Android `AskActivity` 一致）。
                outcome = .success(try AskService.ask(
                    dao: input.dao, catalog: input.catalog, text: input.text,
                    today: input.today, intentClient: input.client, trace: false
                ))
            } catch {
                outcome = .failure(error)
            }
            guard let self = self else { return }
            await self.apply(outcome)
        }
    }

    private func apply(_ outcome: Result<AskResult, Error>) {
        isAsking = false
        switch outcome {
        case .success(let result):
            self.result = result
            switch result.status {
            case "ok":
                state = .loaded
            case "clarify":
                state = .failure(result.question ?? "需要补充信息后重试")
            case "unsupported":
                state = .failure(result.reason ?? "暂不支持该问题，仅支持查账事实")
            default:
                state = .failure(result.error ?? "查询失败")
            }
        case .failure(let error):
            result = nil
            state = .failure(ErrorPresenter.describe(error))
        }
    }

    /// 意图通道：测试注入 > 构建期 AI 模式（用户 Key / Gateway）。
    private func resolveIntentClient() -> AskIntentClient? {
        if let intentClientOverride = intentClientOverride { return intentClientOverride }
        switch AiMode.fromWire(UserDefaults.standard.string(forKey: "aiMode")) {
        case .userKey:
            guard let key = keyStore.load(), !key.isEmpty else { return nil }
            return DeepSeekAskIntentClient(config: DeepSeekConfig(apiKey: key))
        case .gateway:
            guard let gatewayConfig, gatewayConfig.isConfigured else { return nil }
            return GatewayAskIntentClient(config: gatewayConfig)
        }
    }

    /// 后台调用入参快照（主 actor 上构造一次；`LedgerDao`/目录只读使用）。
    private struct AskInput: @unchecked Sendable {
        let dao: LedgerDao
        let catalog: CategoryCatalog
        let text: String
        let today: LocalDate
        let client: AskIntentClient
    }

    // MARK: - 展示格式化（分→元文本与文案；不参与任何业务口径）

    static func moneyText(_ cents: Cents) -> String {
        cents < 0 ? "-¥" + BudgetService.yuan(cents: -cents) : "¥" + BudgetService.yuan(cents: cents)
    }

    /// ok 状态的答案文案（数字全部来自 Service；本方法只做拼接）。
    var answerText: String? {
        guard let result = result, result.status == "ok" else { return nil }
        let period = "\(result.periodFrom ?? "-") ~ \(result.periodTo ?? "-")"
        let category = result.categoryName.map { "\($0) " } ?? ""
        switch result.intent {
        case .count:
            return "\(category)\(result.count ?? 0) 笔（\(period)）"
        case .expenseTotal:
            return "\(category)支出合计 \(Self.moneyText(result.amountCents ?? 0))（\(period)）"
        case .incomeTotal:
            return "\(category)收入合计 \(Self.moneyText(result.amountCents ?? 0))（\(period)）"
        case .balance:
            return "\(category)结余 \(Self.moneyText(result.amountCents ?? 0))（\(period)）"
        default:
            return nil
        }
    }

    /// clarify / unsupported / error 的提示文案。
    var noticeText: String? {
        guard let result = result else { return state.message }
        switch result.status {
        case "ok": return nil
        case "clarify": return result.question
        case "unsupported": return result.reason
        default: return result.error
        }
    }
}

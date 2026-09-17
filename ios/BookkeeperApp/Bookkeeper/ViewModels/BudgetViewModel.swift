// 预算 + 建议 ViewModel：设置/读取/进度全部走 Core `BudgetService`；本类不自行计算任何预算数字。
//
// 纪律（对齐 IOS-TASKBOOK §iOS-6）：
// - UI 零业务计算：金额校验、覆盖更新、悬空标记、进度/超支/使用率、建议摘要与阈值判定都在 Core；
// - 建议只在用户**显式点击**时触发；建议只是辅助信息，不替用户决定记账/预算（不写库、不改预算）；
// - 建议通道是同步 HTTP（最坏等到超时）→ 在后台任务里执行，完成后回主 actor 发布状态，期间禁止重复提交；
// - 未配置 AI 通道时给出提示（与 iOS-4 的 `AiEntryViewModel` 同一处理方式），不静默失败。
import Foundation
import BookkeeperCore

@MainActor
final class BudgetViewModel: ObservableObject {

    @Published var totalAmountText: String = ""
    @Published var categoryAmountText: String = ""
    @Published var selectedTopId: String?
    @Published private(set) var state: ViewState = .idle
    @Published private(set) var budgets = Budgets(total: nil, categories: [], orphans: [])
    @Published private(set) var progress: BudgetProgress?
    @Published private(set) var advice: BudgetAdviceResult?
    @Published private(set) var isRequestingAdvice = false

    private let environment: AppEnvironment
    private let keyStore: AiKeyStoring
    private let gatewayConfig: GatewayConfig?
    private let adviceClientOverride: BudgetAdviceClient?
    private let todayOverride: LocalDate?

    init(
        environment: AppEnvironment,
        keyStore: AiKeyStoring = KeychainAiKeyStore(),
        gatewayConfig: GatewayConfig? = nil,
        adviceClientOverride: BudgetAdviceClient? = nil,
        today: LocalDate? = nil
    ) {
        self.environment = environment
        self.keyStore = keyStore
        self.gatewayConfig = gatewayConfig
        self.adviceClientOverride = adviceClientOverride
        self.todayOverride = today
        if let first = expenseTops.first { selectedTopId = first.id }
    }

    var today: LocalDate { todayOverride ?? DateMapper.today }

    /// 支出一级类目（预算只能设置在这些类目上；树序）。
    var expenseTops: [CategoryNode] {
        environment.catalog.tops.filter { $0.kind == .expense }
    }

    var hasAnyBudget: Bool {
        progress?.total != nil || (progress?.categories.isEmpty == false)
    }

    // MARK: - 装载

    /// 加载预算与当月进度（本地 SQLite，同步完成；数字全部来自 `BudgetService`）。
    func load() {
        state = .loading
        do {
            let progress = try BudgetService.budgetProgress(
                dao: environment.dao, catalog: environment.catalog, today: today
            )
            let budgets = try BudgetService.getBudgets(dao: environment.dao, catalog: environment.catalog)
            self.progress = progress
            self.budgets = budgets
            let isEmpty = progress.total == nil && progress.categories.isEmpty && progress.orphans.isEmpty
            state = isEmpty ? .empty : .loaded
        } catch {
            progress = nil
            budgets = Budgets(total: nil, categories: [], orphans: [])
            state = .failure(ErrorPresenter.describe(error))
        }
        advice = nil
    }

    // MARK: - 设置（校验与覆盖更新都在 Core）

    @discardableResult
    func saveTotal() -> Bool {
        guard let cents = AmountInputMapper.cents(from: totalAmountText) else {
            state = .failure("金额格式非法：最多两位小数、必须大于 0（例如 3000 或 1234.56）")
            return false
        }
        do {
            try BudgetService.setBudget(dao: environment.dao, catalog: environment.catalog,
                                        scopeType: .total, amountCents: cents)
            totalAmountText = ""
            load()
            state = .success("总预算已保存")
            return true
        } catch {
            state = .failure(ErrorPresenter.describe(error))
            return false
        }
    }

    @discardableResult
    func saveCategory() -> Bool {
        guard let selectedTopId else {
            state = .failure("请先选择一级类目")
            return false
        }
        guard let cents = AmountInputMapper.cents(from: categoryAmountText) else {
            state = .failure("金额格式非法：最多两位小数、必须大于 0（例如 500 或 123.45）")
            return false
        }
        do {
            try BudgetService.setBudget(dao: environment.dao, catalog: environment.catalog,
                                        scopeType: .category, amountCents: cents, categoryId: selectedTopId)
            categoryAmountText = ""
            load()
            state = .success("分类预算已保存")
            return true
        } catch {
            state = .failure(ErrorPresenter.describe(error))
            return false
        }
    }

    // MARK: - 建议（用户显式触发；后台执行，不阻塞 UI）

    /// 生成预算调整建议；返回的 `Task` 仅为便于调用方/测试等待（UI 直接忽略）。
    /// 正在生成时重复调用会被忽略（返回 nil，不产生第二次请求）。
    @discardableResult
    func requestAdvice() -> Task<Void, Never>? {
        guard !isRequestingAdvice else { return nil }
        guard let client = resolveAdviceClient() else {
            advice = nil
            state = .failure("未配置 AI 通道：请在「AI 记账」页填写 DeepSeek API Key，或等待 Gateway 就绪")
            return nil
        }

        isRequestingAdvice = true
        state = .loading
        advice = nil
        let input = AdviceInput(dao: environment.dao, catalog: environment.catalog,
                                today: today, client: client)

        return Task.detached(priority: .userInitiated) { [weak self] in
            let outcome: Result<BudgetAdviceResult, Error>
            do {
                outcome = .success(try BudgetService.budgetAdvice(
                    dao: input.dao, catalog: input.catalog, today: input.today, adviceClient: input.client
                ))
            } catch {
                outcome = .failure(error)
            }
            guard let self = self else { return }
            await self.applyAdvice(outcome)
        }
    }

    private func applyAdvice(_ outcome: Result<BudgetAdviceResult, Error>) {
        isRequestingAdvice = false
        switch outcome {
        case .success(let result):
            advice = result
            switch result.status {
            case "ok":
                state = .success("已生成建议（仅供参考，不会自动改动预算）")
            case "empty":
                state = .failure(result.error ?? "尚未设置预算，无法生成调整建议")
            default:
                state = .failure(result.error ?? "建议生成失败")
            }
        case .failure(let error):
            advice = nil
            state = .failure(ErrorPresenter.describe(error))
        }
    }

    /// 建议通道：测试注入 > 构建期 AI 模式（用户 Key / Gateway）。
    private func resolveAdviceClient() -> BudgetAdviceClient? {
        if let adviceClientOverride = adviceClientOverride { return adviceClientOverride }
        switch AiMode.fromWire(UserDefaults.standard.string(forKey: "aiMode")) {
        case .userKey:
            guard let key = keyStore.load(), !key.isEmpty else { return nil }
            return DeepSeekBudgetAdviceClient(config: DeepSeekConfig(apiKey: key))
        case .gateway:
            guard let gatewayConfig, gatewayConfig.isConfigured else { return nil }
            return GatewayBudgetAdviceClient(config: gatewayConfig)
        }
    }

    /// 后台调用入参快照（主 actor 上构造一次；`LedgerDao`/目录只读使用）。
    private struct AdviceInput: @unchecked Sendable {
        let dao: LedgerDao
        let catalog: CategoryCatalog
        let today: LocalDate
        let client: BudgetAdviceClient
    }

    // MARK: - 展示格式化（分→元文本；不参与任何业务口径）

    static func yuanText(_ cents: Cents) -> String {
        "¥" + BudgetService.yuan(cents: cents)
    }

    func usageText(_ pct: Double?) -> String {
        guard let pct else { return "不可计算" }
        return BudgetService.formatG(pct) + "%"
    }

    func levelText(_ level: String) -> String {
        switch level {
        case "over": return "已超支"
        case "near": return "接近预算"
        default: return "正常"
        }
    }
}

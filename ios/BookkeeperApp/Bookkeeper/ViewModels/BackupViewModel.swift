// 数据与安全 ViewModel：导出/恢复只调 Core `BackupService`（本类不做任何校验、合并或计数）。
//
// 流程（严格按 IOS-TASKBOOK §iOS-8）：
// 1) 导出：用户点击 → Core 生成 JSON → 由系统文件选择器写到用户选定的本地位置（无分享/无云上传）；
// 2) 恢复：选择本地文件 → **整体校验**（`parse`）→ 预览（只读）→ **用户确认** → 单事务合并（失败整批回滚）；
// 3) 不做整库替换：恢复是合并（不删除、不清空原账本）。
import Foundation
import BookkeeperCore

@MainActor
final class BackupViewModel: ObservableObject {

    @Published private(set) var state: ViewState = .idle
    @Published private(set) var lastExport: BackupExportResult?
    @Published private(set) var pendingPreview: RestorePreview?
    @Published private(set) var lastRestore: RestoreResult?

    private let environment: AppEnvironment
    private let nowProvider: () -> Date
    private var pendingDocument: BackupDocument?

    init(environment: AppEnvironment, now: @escaping () -> Date = Date.init) {
        self.environment = environment
        self.nowProvider = now
    }

    /// 是否已选好待确认的备份文件（UI 据此弹出确认框）。
    var hasPendingRestore: Bool { pendingDocument != nil }

    /// 导出文件名（含导出日期；仅文件名，位置由系统文件选择器决定）。
    var suggestedFileName: String {
        "bookkeeper-backup-\(Self.dayStamp(nowProvider())).json"
    }

    // MARK: - 导出

    /// 生成备份 JSON（**不写文件、不触网**；写文件由系统文件选择器完成）。
    func makeExportDocument() -> String? {
        state = .loading
        do {
            let result = try BackupService.export(
                dao: environment.dao, catalog: environment.catalog,
                exportedAt: Self.timestamp(nowProvider())
            )
            lastExport = result
            state = .success("已生成备份（\(result.transactions) 笔交易 / \(result.rules) 条规则 / \(result.budgets) 条预算）")
            return result.json
        } catch {
            lastExport = nil
            state = .failure(ErrorPresenter.describe(error))
            return nil
        }
    }

    /// 文件写入结果（用户在选择器里的操作）。
    func finishExport(_ result: Result<URL, Error>) {
        switch result {
        case .success:
            state = .success("备份文件已保存到所选位置（仅本机文件，未上传）")
        case .failure(let error):
            state = .failure("保存备份失败：\(error.localizedDescription)")
        }
    }

    /// 文件选择/读取失败（用户侧操作错误，与备份内容校验失败区分）。
    func finishImportFailure(_ error: Error) {
        state = .failure("读取备份文件失败：\(error.localizedDescription)")
    }

    // MARK: - 恢复：校验 → 预览 →（用户确认）→ 合并

    /// 选择文件后：整体校验 + 预览（**不写库**）。返回 false 表示文件非法（调用方不弹确认框）。
    @discardableResult
    func prepareRestore(from data: Data) -> Bool {
        state = .loading
        lastRestore = nil
        pendingPreview = nil
        pendingDocument = nil
        do {
            guard let text = String(data: data, encoding: .utf8) else {
                throw BackupServiceError.notJSON
            }
            let document = try BackupService.parse(text)
            let preview = try BackupService.preview(dao: environment.dao, catalog: environment.catalog,
                                                    document: document)
            pendingDocument = document
            pendingPreview = preview
            state = .loaded
            return true
        } catch {
            state = .failure("备份文件校验未通过：\(ErrorPresenter.describe(error))")
            return false
        }
    }

    /// 用户确认后：单事务合并（失败整批回滚）。未先完成校验/预览时拒绝执行。
    @discardableResult
    func confirmRestore() -> Bool {
        guard let document = pendingDocument else {
            state = .failure("请先选择并校验备份文件")
            return false
        }
        state = .loading
        do {
            let result = try BackupService.restore(dao: environment.dao, catalog: environment.catalog,
                                                   document: document)
            pendingDocument = nil
            pendingPreview = nil
            lastRestore = result
            state = .success(
                "已合并 \(result.addedTransactions) 笔（跳过重复 \(result.skippedDuplicateTransactions) 笔 / "
                    + "未知类目 \(result.skippedUnknownCategoryTransactions) 笔），"
                    + "规则 \(result.upsertedRules) 条，预算 \(result.appliedBudgets) 条"
            )
            return true
        } catch {
            lastRestore = nil
            state = .failure("恢复失败，已整批回滚（原账本未改变）：\(ErrorPresenter.describe(error))")
            return false
        }
    }

    /// 用户在确认框里取消。
    func cancelRestore() {
        pendingDocument = nil
        pendingPreview = nil
        state = .idle
    }

    // MARK: - 展示文本（只做拼接）

    var previewText: String? {
        guard let preview = pendingPreview else { return nil }
        return "导出时间：\(preview.exportedAt)\n"
            + "交易 \(preview.transactions) 笔（预计跳过重复 \(preview.duplicateTransactions) 笔、"
            + "未知类目 \(preview.unknownCategoryTransactions) 笔）\n"
            + "用户规则 \(preview.rules) 条（未知类目 \(preview.unknownCategoryRules) 条）\n"
            + "预算 \(preview.budgets) 条（无法恢复 \(preview.unknownCategoryBudgets) 条）"
    }

    var mergeNote: String {
        "恢复为合并口径：不删除、不清空现有账本；重复交易按去重口径跳过。"
    }

    // MARK: - 时间戳（展示/审计字段，非账务口径）

    static func timestamp(_ date: Date) -> String {
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.timeZone = TimeZone(secondsFromGMT: 0)
        formatter.dateFormat = "yyyy-MM-dd HH:mm:ss"
        return formatter.string(from: date)
    }

    static func dayStamp(_ date: Date) -> String {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = TimeZone(secondsFromGMT: 0) ?? .current
        let parts = calendar.dateComponents([.year, .month, .day], from: date)
        return String(format: "%04d-%02d-%02d", parts.year ?? 1970, parts.month ?? 1, parts.day ?? 1)
    }
}

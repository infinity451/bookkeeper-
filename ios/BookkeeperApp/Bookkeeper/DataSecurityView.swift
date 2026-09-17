// 数据与安全页（iOS-8）：本地文件导出 / 恢复 + 隐私边界说明。
//
// 纪律：文件读写只通过**系统文件选择器**（`.fileExporter` / `.fileImporter`）；
// 校验、预览、合并、计数全部由 Core `BackupService` 完成，UI 只展示；
// 不做系统分享、云上传、自动备份；恢复必须经用户确认，且为合并口径（不删除原账本）。
import SwiftUI
import UniformTypeIdentifiers
import BookkeeperCore

/// 导出用文档（仅承载 JSON 文本；写文件交给系统文件选择器）。
struct BackupFileDocument: FileDocument {

    static var readableContentTypes: [UTType] { [.json] }

    let text: String

    init(text: String) {
        self.text = text
    }

    init(configuration: ReadConfiguration) throws {
        guard let data = configuration.file.regularFileContents else {
            throw CocoaError(.fileReadCorruptFile)
        }
        text = String(data: data, encoding: .utf8) ?? ""
    }

    func fileWrapper(configuration: WriteConfiguration) throws -> FileWrapper {
        FileWrapper(regularFileWithContents: Data(text.utf8))
    }
}

struct DataSecurityView: View {

    @ObservedObject var environment: AppEnvironment
    @StateObject private var model: BackupViewModel

    @State private var isExporting = false
    @State private var isImporting = false
    @State private var exportDocument: BackupFileDocument?
    @State private var confirmRestore = false

    init(environment: AppEnvironment) {
        self.environment = environment
        _model = StateObject(wrappedValue: BackupViewModel(environment: environment))
    }

    var body: some View {
        List {
            Section("导出（本地文件）") {
                Button("导出备份文件") {
                    guard let json = model.makeExportDocument() else { return }
                    exportDocument = BackupFileDocument(text: json)
                    isExporting = true
                }
                if let exported = model.lastExport {
                    LabeledContent("交易", value: "\(exported.transactions) 笔")
                    LabeledContent("用户规则", value: "\(exported.rules) 条")
                    LabeledContent("预算", value: "\(exported.budgets) 条")
                }
                Text("备份文件由系统文件选择器写到**你选定的本地位置**（含个人余额；不含任何设备/账号/网络信息）。")
                    .font(.footnote)
                    .foregroundStyle(.secondary)
            }

            Section("恢复（合并，不删除原账本）") {
                Button("选择备份文件") { isImporting = true }
                if let preview = model.previewText {
                    Text(preview).font(.footnote).monospacedDigit()
                }
                if let restored = model.lastRestore {
                    LabeledContent("新增交易", value: "\(restored.addedTransactions) 笔")
                    LabeledContent("跳过重复", value: "\(restored.skippedDuplicateTransactions) 笔")
                    LabeledContent("未知类目", value: "\(restored.skippedUnknownCategoryTransactions) 笔")
                    LabeledContent("规则/预算", value: "\(restored.upsertedRules) 条 / \(restored.appliedBudgets) 条")
                }
                Text(model.mergeNote)
                    .font(.footnote)
                    .foregroundStyle(.secondary)
            }

            Section {
                StateBanner(state: model.state)
            }

            Section("隐私边界") {
                Text("账本只存在本机 SQLite；导出/恢复全程不联网。App 唯一的网络出口是 AI 功能"
                     + "（AI 记账、预算建议、查账），请求体只含你输入的那句话或本地聚合摘要，"
                     + "不含备注/商户/单笔明细。")
                    .font(.footnote)
                    .foregroundStyle(.secondary)
            }
        }
        .navigationTitle("数据与安全")
        .fileExporter(
            isPresented: $isExporting,
            document: exportDocument,
            contentType: .json,
            defaultFilename: model.suggestedFileName
        ) { result in
            model.finishExport(result)
        }
        .fileImporter(isPresented: $isImporting, allowedContentTypes: [.json]) { result in
            handleImport(result)
        }
        .alert("确认恢复？", isPresented: $confirmRestore) {
            Button("取消", role: .cancel) { model.cancelRestore() }
            Button("确认恢复") { model.confirmRestore() }
        } message: {
            Text(model.previewText ?? "")
        }
    }

    private func handleImport(_ result: Result<URL, Error>) {
        switch result {
        case .success(let url):
            let scoped = url.startAccessingSecurityScopedResource()
            defer { if scoped { url.stopAccessingSecurityScopedResource() } }
            do {
                let data = try Data(contentsOf: url)
                // 整体校验通过后才弹"确认恢复"（非法文件在此处就被拒，且不写库）。
                if model.prepareRestore(from: data) {
                    confirmRestore = true
                }
            } catch {
                model.finishImportFailure(error)
            }
        case .failure(let error):
            model.finishImportFailure(error)
        }
    }
}

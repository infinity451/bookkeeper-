// 通用小组件：状态提示、空状态、占位页、金额输入框（保持简洁稳定，不做视觉过度设计）。
import SwiftUI
import BookkeeperCore

/// 统一的 loading / 成功 / 失败提示条。
struct StateBanner: View {

    let state: ViewState

    var body: some View {
        switch state {
        case .loading:
            HStack(spacing: 8) {
                ProgressView()
                Text("处理中…").font(.footnote)
            }
        case .success(let message):
            Label(message, systemImage: "checkmark.circle")
                .font(.footnote)
                .foregroundStyle(.green)
        case .failure(let message):
            Label(message, systemImage: "exclamationmark.circle")
                .font(.footnote)
                .foregroundStyle(.red)
        case .idle, .loaded, .empty:
            EmptyView()
        }
    }
}

/// 空状态。
struct EmptyStateView: View {

    let text: String

    var body: some View {
        VStack(spacing: 8) {
            Image(systemName: "tray").font(.title2).foregroundStyle(.secondary)
            Text(text).font(.footnote).foregroundStyle(.secondary)
        }
        .frame(maxWidth: .infinity, alignment: .center)
        .padding(.vertical, 24)
    }
}

/// 后续阶段占位页（保留 IA，不造假数据）。
struct PlaceholderView: View {

    let title: String
    let note: String

    var body: some View {
        NavigationStack {
            VStack(spacing: 12) {
                Image(systemName: "hourglass").font(.largeTitle).foregroundStyle(.secondary)
                Text(note).font(.footnote).foregroundStyle(.secondary).multilineTextAlignment(.center)
            }
            .padding()
            .navigationTitle(title)
        }
    }
}

/// 金额输入框（元；解析与校验交给 Core 的 `AmountParser`）。
struct AmountField: View {

    let title: String
    @Binding var text: String

    var body: some View {
        TextField(title, text: $text)
            .keyboardType(.decimalPad)
            .textInputAutocapitalization(.never)
    }
}

/// 叶子类目选择（一级·二级路径展示；只列与收支方向匹配的叶子）。
struct LeafCategoryPicker: View {

    let title: String
    let leaves: [CategoryNode]
    let pathOf: (String) -> String
    @Binding var selection: String?
    var allowsNone: Bool = true
    var noneLabel: String = "未选择"

    var body: some View {
        Picker(title, selection: $selection) {
            if allowsNone {
                Text(noneLabel).tag(String?.none)
            }
            ForEach(leaves, id: \.id) { leaf in
                Text(pathOf(leaf.id)).tag(String?.some(leaf.id))
            }
        }
    }
}

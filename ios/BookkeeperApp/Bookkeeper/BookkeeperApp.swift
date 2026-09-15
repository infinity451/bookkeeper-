// Bookkeeper iOS App 入口（SwiftUI 生命周期）。
//
// 本轮只做"把 Core 能力接进 UI"：打开账本库 → 若失败给出可读错误并允许重试；
// 不在此处实现任何业务规则（分类/金额/余额口径全部在 BookkeeperCore）。
import SwiftUI

@main
struct BookkeeperApp: App {
    @StateObject private var model = AppModel()

    var body: some Scene {
        WindowGroup {
            switch model.state {
            case .loading:
                ProgressView("正在打开账本…").padding()
            case .ready(let environment):
                RootView(environment: environment)
            case .failed(let message):
                StartupFailureView(message: message) { model.open() }
            }
        }
    }
}

/// App 级状态：打开账本环境（成功/失败/重试）。
@MainActor
final class AppModel: ObservableObject {

    enum State {
        case loading
        case ready(AppEnvironment)
        case failed(String)
    }

    @Published private(set) var state: State = .loading

    init() {
        open()
    }

    func open() {
        state = .loading
        do {
            state = .ready(try AppEnvironment.openDefault())
        } catch {
            state = .failed(ErrorPresenter.describe(error))
        }
    }
}

/// 启动失败页（例如库被占用/损坏）：给出原因并提供重试。
struct StartupFailureView: View {

    let message: String
    let retry: () -> Void

    var body: some View {
        VStack(spacing: 16) {
            Image(systemName: "exclamationmark.triangle")
                .font(.largeTitle)
            Text("账本打开失败").font(.headline)
            Text(message).font(.subheadline).multilineTextAlignment(.center)
            Button("重试", action: retry).buttonStyle(.borderedProminent)
        }
        .padding()
    }
}

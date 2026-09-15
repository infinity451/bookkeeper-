// 底部导航：保持既有 IA —— 月报｜流水｜记｜预算｜导入账单。
//
// 本阶段只接通「月报（首页）」「流水」「记」；「预算」「导入账单」保留入口并明确标注后续阶段，
// 不做假数据、不提前实现业务逻辑。
import SwiftUI

struct RootView: View {

    enum Tab: Hashable {
        case monthly
        case ledger
        case entry
        case budget
        case importBills
    }

    @ObservedObject var environment: AppEnvironment
    @State private var selection: Tab = .monthly

    var body: some View {
        TabView(selection: $selection) {
            MonthlyHomeView(environment: environment)
                .tabItem { Label("月报", systemImage: "chart.pie") }
                .tag(Tab.monthly)

            LedgerListView(environment: environment)
                .tabItem { Label("流水", systemImage: "list.bullet.rectangle") }
                .tag(Tab.ledger)

            EntryView(environment: environment)
                .tabItem { Label("记", systemImage: "plus.circle.fill") }
                .tag(Tab.entry)

            PlaceholderView(title: "预算", note: "预算功能属后续阶段（iOS-5/6），本轮不做业务逻辑。")
                .tabItem { Label("预算", systemImage: "target") }
                .tag(Tab.budget)

            PlaceholderView(title: "导入账单", note: "账单导入属后续阶段（账单导入阶段），本轮不做。")
                .tabItem { Label("导入账单", systemImage: "square.and.arrow.down") }
                .tag(Tab.importBills)
        }
    }
}

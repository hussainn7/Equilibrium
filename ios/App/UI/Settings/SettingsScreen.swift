import SwiftUI

/// Every row says what is set, so most visits need no second tap.
struct SettingsScreen: View {
    var startsAtAssistant = false

    @Environment(AppModel.self) private var model
    @Environment(\.dismiss) private var dismiss
    @State private var path = NavigationPath()

    var body: some View {
        NavigationStack(path: $path) {
            SheetScreen(title: "Settings") {
                SourceSummary()
                AssistantSummary()
                AboutYou()
                Look()
                MorningSummary()
                YourData()
                About()
            }
            .navigationDestination(for: SettingsPage.self) { page in
                page.view.toolbar(.hidden, for: .navigationBar)
            }
            .assistantPages()
        }
        .environment(\.closeSheet, CloseSheet { dismiss() })
        .onAppear { if startsAtAssistant, path.isEmpty { path.append(AssistantPage.choices) } }
    }
}

enum SettingsPage: Hashable {
    case source, connect(DataSource), erase, privacy, scores, typeface

    @MainActor @ViewBuilder var view: some View {
        switch self {
        case .source: SourcePage()
        case .connect(let source): ConnectFromSettings(source: source)
        case .erase: ErasePage()
        case .privacy: PrivacyPage()
        case .scores: ScoresPage()
        case .typeface: TypefacePage()
        }
    }
}

private struct ConnectFromSettings: View {
    let source: DataSource
    @Environment(\.dismiss) private var dismiss
    var body: some View { ConnectScreen(source: source) { dismiss() } }
}

/// A row that opens another screen of this sheet.
struct PageLink<Page: Hashable>: View {
    let title: String
    var detail: String?
    let page: Page

    init(_ title: String, detail: String? = nil, page: Page) {
        self.title = title
        self.detail = detail
        self.page = page
    }

    var body: some View {
        NavigationLink(value: page) { LineLabel(title, detail: detail) }.buttonStyle(RowButtonStyle())
    }
}

import SwiftUI

/// Every row says what is set, so most visits need no second tap.
struct SettingsScreen: View {
    var startsAtAssistant = false

    @Environment(AppModel.self) private var model
    @Environment(\.dismiss) private var dismiss
    @Environment(\.scenePhase) private var phase
    @State private var path = NavigationPath()
    /// The phone's own look, known once someone goes back to "Like iPhone" in here.
    @State private var phoneScheme: ColorScheme?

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
                page.view.insideSheet()
            }
            .assistantPages()
        }
        .environment(\.closeSheet, CloseSheet { dismiss() })
        .preferredColorScheme(scheme)
        .onChange(of: model.settings.theme) { readPhoneScheme() }
        .onChange(of: phase) { if phoneScheme != nil { readPhoneScheme() } }
        .onAppear { if startsAtAssistant, path.isEmpty { path.append(AssistantPage.choices) } }
    }

    private var scheme: ColorScheme? {
        switch model.settings.theme {
        case .light: return .light
        case .dark: return .dark
        case .system: return phoneScheme
        }
    }

    /// An open sheet keeps its last look when the preference is taken away, so the way
    /// back to "Like iPhone" has to name the look the phone has.
    private func readPhoneScheme() {
        let scene = UIApplication.shared.connectedScenes.first { $0 is UIWindowScene } as? UIWindowScene
        // The scene still carries the look that was just given up; the screen never does.
        phoneScheme = scene?.screen.traitCollection.userInterfaceStyle == .dark ? .dark : .light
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

import SwiftUI

/// The first run: what the app does, where the data comes from, connecting, and what was
/// found. The demo is one tap away on every step until there is data.
struct WelcomeFlow: View {
    @Environment(AppModel.self) private var model
    @State private var path: [Step] = []

    enum Step: Hashable { case source, connect(DataSource) }

    var body: some View {
        NavigationStack(path: $path) {
            IntroScreen(next: next, finish: finish)
                .navigationDestination(for: Step.self) { step in
                    switch step {
                    case .source: SourceScreen(choose: { path.append(.connect($0)) }, finish: finish)
                    case .connect(let source):
                        ConnectScreen(
                            source: source, isFirstRun: true,
                            useGoogle: source == .appleHealth ? { path.append(.connect(.google)) } : nil,
                            finish: finish
                        )
                    }
                }
        }
    }

    /// With one way to connect there is nothing to pick.
    private func next() {
        let offered = DataSource.offered
        path.append(offered.count == 1 ? .connect(offered[0]) : .source)
    }

    private func finish() {
        model.selectedDay = model.today
        model.settings.onboarded = true
    }
}

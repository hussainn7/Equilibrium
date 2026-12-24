import SwiftUI

@main
struct EquilibriumApp: App {
    @State private var model = AppModel()
    @Environment(\.scenePhase) private var phase

    var body: some Scene {
        WindowGroup {
            RootView()
                .environment(model)
                .task {
                    #if DEBUG
                    await HealthSeeder.runIfAsked()
                    #endif
                    await model.load()
                    if model.settings.source == .appleHealth {
                        AppleHealthSource.observe { [model] in await BackgroundRefresh.run(model) }
                    }
                }
        }
        .onChange(of: phase) { _, phase in
            switch phase {
            case .active: Task { await model.becameActive() }
            case .background: BackgroundRefresh.schedule()
            default: break
            }
        }
        .backgroundTask(.appRefresh(BackgroundRefresh.taskID)) { [model] in
            await BackgroundRefresh.run(model)
        }
    }
}

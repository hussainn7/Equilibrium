import SwiftUI

@main
struct EquilibriumApp: App {
    @State private var model: AppModel
    @Environment(\.scenePhase) private var phase

    init() {
        let model = AppModel()
        _model = State(initialValue: model)
        BackgroundRefresh.followAppleHealth(model)
    }

    var body: some Scene {
        WindowGroup {
            RootView()
                .environment(model)
                .task {
                    #if DEBUG
                    await HealthSeeder.runIfAsked()
                    #endif
                    await model.becameActive()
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

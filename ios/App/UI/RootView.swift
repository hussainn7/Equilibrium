import SwiftUI

struct RootView: View {
    @Environment(AppModel.self) private var model

    var body: some View {
        VStack {
            Text(model.brief(for: model.today)?.headline ?? "–")
            Button("Demo") { Task { await model.startDemo() } }
            Button("Apple Health") { Task { await model.connectAppleHealth() } }
            Text(model.problem?.message ?? "")
        }
    }
}

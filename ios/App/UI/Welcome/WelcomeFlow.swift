import SwiftUI

struct WelcomeFlow: View {
    @Environment(AppModel.self) private var model

    var body: some View {
        Button("Look around with demo data") {
            Task {
                await model.startDemo()
                model.settings.onboarded = true
            }
        }
        .buttonStyle(PrimaryButtonStyle())
        .padding(margin)
    }
}

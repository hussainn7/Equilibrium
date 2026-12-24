import SwiftUI

struct RootView: View {
    @Environment(AppModel.self) private var model

    var body: some View {
        ZStack {
            EnamelBackground()
            if model.isLoading {
                // Reading the days takes a moment; an empty housing is calmer than a spinner.
                EmptyView()
            } else if model.settings.onboarded {
                MainView().transition(.opacity)
            } else {
                WelcomeFlow().transition(.opacity)
            }
        }
        .animation(.easeOut(duration: 0.25), value: model.settings.onboarded)
        .animation(.easeOut(duration: 0.2), value: model.isLoading)
        .tint(Palette.steel)
        .preferredColorScheme(scheme)
    }

    private var scheme: ColorScheme? {
        switch model.settings.theme {
        case .system: return nil
        case .light: return .light
        case .dark: return .dark
        }
    }
}

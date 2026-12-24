import SwiftUI

/// How Fitbit data gets into Apple Health.
struct HealthSteps: View {
    @Environment(\.openURL) private var openURL

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            StepMark(source: .appleHealth)
            Opening("Two quick steps", "Google Health hands your data to Apple Health. Equilibrium reads it there.")
            EngravedRule()
            Part("1. In Google Health") {
                VStack(alignment: .leading, spacing: 8) {
                    Directions("**Connections**, then **Apps and services**, then **Apple Health**. Turn everything on.")
                    Button("Open Google Health", action: openGoogleHealth).buttonStyle(QuietButtonStyle())
                }
            }
            Part("2. Here") {
                Directions("Press **Allow reading** below and turn everything on.")
            }
            FoldingRow("No Fitbit?") {
                Text("An Apple Watch works too, and so does any app that writes to Apple Health. Skip step 1.")
                    .type(.label).foregroundStyle(Palette.ink2)
            }
            FoldingRow("What’s missing this way") {
                Text("Heart rate variability and skin temperature. Google doesn’t pass them on to Apple Health. Recovery works without them, and you can connect Google later in Settings.")
                    .type(.label).foregroundStyle(Palette.ink2)
            }
            StaysHere()
        }
    }

    /// It kept the address of the Fitbit app it once was. Without the app, its store page opens.
    private func openGoogleHealth() {
        guard let app = URL(string: "fitbit://"), let store = URL(string: "https://apps.apple.com/app/id462638897") else { return }
        openURL(app) { isOpen in
            if !isOpen { openURL(store) }
        }
    }
}

/// Reading from Google: a plain sign-in, or a client ID of one's own.
struct GoogleSteps: View {
    @Binding var clientID: String
    let submit: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            StepMark(source: .google)
            if GoogleOAuthConfig.builtIn == nil {
                Opening("Connect Google", "This also brings heart rate variability and skin temperature. It needs a free client ID that you make on a computer, in about five minutes.")
                EngravedRule()
                Part("Your client ID") { OwnClientID(clientID: $clientID, submit: submit) }
                warning
            } else {
                Opening("Sign in with Google", "Use the account you have in Google Health. Equilibrium reads your sleep, heart and activity data to work out your recovery, sleep and load.")
                EngravedRule()
                warning
                FoldingRow("Use my own client ID") { OwnClientID(clientID: $clientID, submit: submit) }
            }
            StaysHere()
        }
    }

    private var warning: some View {
        Part("Google will show a warning") {
            Directions("It hasn’t reviewed this app yet. Choose **Advanced**, continue, and allow all four kinds of data.")
        }
    }
}

/// The logo above the title, the same as on the row that led here.
private struct StepMark: View {
    let source: DataSource

    var body: some View { SourceMark(source: source).padding(.horizontal, margin).padding(.top, 14) }
}

/// The field for a client ID, and the way to one.
private struct OwnClientID: View {
    @Binding var clientID: String
    let submit: () -> Void
    @Environment(\.dynamicTypeSize) private var textSize
    @Environment(\.openURL) private var openURL

    private static let guide = URL(string: "https://github.com/hussainn7/Equilibrium/blob/main/docs/FITBIT.md#your-own-client-id")

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            EntryField(
                label: "Client ID", example: textSize.isAccessibilitySize ? "123-abc.apps…" : "123-abc.apps.googleusercontent.com", text: $clientID,
                onPaste: {}, onSubmit: submit
            )
            .keyboardType(.URL)
            .textInputAutocapitalization(.never)
            .autocorrectionDisabled()
            if let url = Self.guide {
                Button("How to get one") { openURL(url) }.buttonStyle(QuietButtonStyle())
            }
        }
    }
}

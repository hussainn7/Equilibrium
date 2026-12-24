import SwiftUI

/// How Fitbit data gets into Apple Health, and what doesn't come along.
struct HealthSteps: View {
    var remark: String?
    @Environment(\.openURL) private var openURL

    /// The store page offers "Open" when the app is installed.
    static let googleHealth = URL(string: "https://apps.apple.com/app/id462638897")

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            Opening("Two short steps", "Your band already sends its data to the Google Health app. Apple Health passes it on to this one.")
            if let remark { Notice(text: remark).padding(.horizontal, margin).padding(.bottom, 26) }
            EngravedRule()
            Part("1. In Google Health") {
                VStack(alignment: .leading, spacing: 8) {
                    Text("Open **Connections**, then **Apps and services**, then **Apple Health**. Press **Get started** and turn on all categories.")
                        .type(.reason)
                    if let url = Self.googleHealth {
                        Button("Find Google Health in the App Store") { openURL(url) }.buttonStyle(QuietButtonStyle())
                    }
                }
            }
            Part("2. Here") {
                Text("Press **Allow reading** below and turn on all categories. Equilibrium only reads. It never writes to Apple Health.")
                    .type(.reason)
            }
            Part("What doesn’t come this way") {
                VStack(alignment: .leading, spacing: 12) {
                    Text("Heart rate variability and skin temperature. Google doesn’t pass them on to Apple Health.").type(.reason)
                    Text("Recovery works without them. It then rests on your resting heart rate, sleep and breathing. If you want both later, connect Google directly in Settings.")
                        .type(.label).foregroundStyle(Palette.ink2)
                }
            }
            Text("No Fitbit? An Apple Watch, or any app that writes to Apple Health, works too. Then you only need the second step.")
                .type(.label).foregroundStyle(Palette.ink2)
                .padding(.horizontal, margin)
                .padding(.vertical, 22)
        }
    }
}

/// Reading from Google with a client ID that belongs to the person.
struct GoogleSteps: View {
    @Binding var clientID: String
    var remark: String?
    let submit: () -> Void
    @Environment(\.openURL) private var openURL

    static let guide = URL(string: "https://github.com/hussainn7/Equilibrium/blob/main/docs/FITBIT.md#iphone-add-hrv-and-skin-temperature")

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            Opening("Straight from Google", "This brings everything your band measures, also heart rate variability and skin temperature. In return, it asks for five minutes of setup.")
            EngravedRule()
            Part("Your own client ID") {
                VStack(alignment: .leading, spacing: 14) {
                    Text("Google lets an app like this one read health data for only 100 people. So you make your own key to your own data. It’s free.")
                        .type(.reason)
                    if let url = Self.guide {
                        Button("Open the guide") { openURL(url) }.buttonStyle(QuietButtonStyle())
                    }
                    EntryField(
                        label: "Client ID", example: "123-abc.apps.googleusercontent.com", text: $clientID,
                        onPaste: {}, onSubmit: submit
                    )
                    .keyboardType(.URL)
                    .textInputAutocapitalization(.never)
                    .autocorrectionDisabled()
                    if let remark { Notice(text: remark) }
                    Text("A client ID isn’t a password and holds no secret.").type(.label).foregroundStyle(Palette.ink2)
                }
            }
            Part("What to expect") {
                Text("Google warns that the app isn’t verified. That is the project you just made yourself. Choose **Advanced**, then continue, and allow all four kinds of data.")
                    .type(.reason)
            }
            Text("Your data goes from Google to this iPhone and nowhere else. You can end the access at any time, here or in your Google account.")
                .type(.label).foregroundStyle(Palette.ink2)
                .padding(.horizontal, margin)
                .padding(.vertical, 22)
        }
    }
}

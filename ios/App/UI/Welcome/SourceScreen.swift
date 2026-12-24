import SwiftUI

/// Where the data comes from: one logo, one press.
struct SourceScreen: View {
    let choose: (DataSource) -> Void
    let finish: () -> Void

    var body: some View {
        StepScreen {
            VStack(alignment: .leading, spacing: 0) {
                Opening("Connect your data", "Pick one. You can change it later.")
                EngravedRule()
                ForEach(DataSource.offered, id: \.self) { source in
                    Button { choose(source) } label: { SourceRowLabel(source: source) }.buttonStyle(RowButtonStyle())
                    EngravedRule()
                }
                StaysHere()
            }
        } actions: {
            DemoButton(finish: finish)
        }
    }
}

extension DataSource {
    /// What the first run offers. Without a client ID in the build, Google asks for a setup
    /// on a computer, which only belongs in Settings.
    static var offered: [DataSource] {
        GoogleOAuthConfig.builtIn == nil ? [.appleHealth] : [.appleHealth, .google]
    }
}

extension GoogleOAuthConfig {
    /// The client ID this build was made with, see Config.xcconfig.
    static let builtIn: GoogleOAuthConfig? = {
        let id = Bundle.main.object(forInfoDictionaryKey: "EQGoogleClientID") as? String
        return id.map(GoogleOAuthConfig.init).flatMap { $0.isValid ? $0 : nil }
    }()
}

/// What happens to the data. The title says it, the rest is for those who want to know more.
struct StaysHere: View {
    var body: some View {
        FoldingRow("Your data stays on this iPhone") {
            Text("No account, no server, no ads, no tracking. If you connect an online AI yourself, the app asks first and shows you exactly what it sends.")
                .type(.label).foregroundStyle(Palette.ink2)
        }
    }
}

/// One way to real data: its logo, its name and what it brings.
struct SourceRowLabel: View {
    let source: DataSource
    /// What is connected now. Apple Health is only recommended as a first source.
    var current: DataSource?

    var body: some View {
        HStack(spacing: 16) {
            SourceMark(source: source)
            VStack(alignment: .leading, spacing: 4) {
                TaggedTitle(
                    title: source.name,
                    tag: source == current ? "Connected" : source == .appleHealth && current == nil ? "Easiest" : nil
                )
                Text(text).type(.label).foregroundStyle(Palette.ink2)
            }
            .multilineTextAlignment(.leading)
            .frame(maxWidth: .infinity, alignment: .leading)
            Icon(.right).foregroundStyle(Palette.tick)
        }
        .padding(.vertical, 18)
        .padding(.horizontal, margin)
    }

    private var text: String {
        guard source == .google else { return "Fitbit, Apple Watch and more" }
        return GoogleOAuthConfig.builtIn == nil ? "Fitbit, with your own client ID" : "Fitbit, with heart rate variability"
    }
}

/// The logo a source is known by.
struct SourceMark: View {
    let source: DataSource
    @ScaledMetric(relativeTo: .title3) private var scale = 1.0

    var body: some View {
        let size = 48 * min(scale, 1.5)
        Group {
            if let logo = UIImage(named: source == .google ? "Google" : "AppleHealth") {
                Image(uiImage: logo).resizable().scaledToFit()
            } else {
                // Apple's artwork can't be part of a public repository, see docs/BUILD.md.
                Icon(.heart, scale: size / 44)
                    .foregroundStyle(Palette.ink)
                    .frame(width: size, height: size)
                    .overlay { RoundedRectangle(cornerRadius: size * 0.22).strokeBorder(Palette.tick) }
            }
        }
        .frame(width: size, height: size)
        .accessibilityHidden(true)
    }
}

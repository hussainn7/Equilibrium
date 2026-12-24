import SwiftUI

enum Links {
    static let source = URL(string: "https://github.com/hussainn7/Equilibrium")
    static let issues = URL(string: "https://github.com/hussainn7/Equilibrium/issues")
    static let scores = URL(string: "https://github.com/hussainn7/Equilibrium/blob/main/docs/SCORES.md")
}

struct About: View {
    @Environment(\.openURL) private var openURL

    var body: some View {
        RowSection("About") {
            PageLink("How the scores work", page: SettingsPage.scores)
            Hairline()
            PageLink("Privacy", page: SettingsPage.privacy)
            Hairline()
            web("Source code", "free and open", Links.source)
            Hairline()
            web("Report a problem", nil, Links.issues)
            Hairline()
            PageLink("Typeface", detail: "National Park", page: SettingsPage.typeface)
        }
        VStack(alignment: .leading, spacing: 8) {
            Text("Equilibrium is not a medical device. Its scores are wellness estimates and can’t find or rule out an illness. If something worries you, talk to a doctor.")
            Text("Version \(version). Not made by or connected with Google, Fitbit or Apple.")
        }
        .type(.label)
        .foregroundStyle(Palette.ink2)
        .padding(.horizontal, margin)
        .padding(.top, 22)
        .padding(.bottom, 40)
    }

    private var version: String {
        Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "1.0"
    }

    private func web(_ title: String, _ detail: String?, _ url: URL?) -> some View {
        Button { if let url { openURL(url) } } label: {
            LineLabel(title: title, detail: detail, showsArrow: false) { OutwardMark() }
        }
        .buttonStyle(RowButtonStyle())
        .accessibilityHint("Opens the browser")
        .accessibilityAddTraits(.isLink)
    }
}

/// Leads out of the app.
struct OutwardMark: View {
    var body: some View {
        Path { p in
            p.addLines([CGPoint(x: 2, y: 12), CGPoint(x: 12, y: 2)])
            p.addLines([CGPoint(x: 4.5, y: 2), CGPoint(x: 12, y: 2), CGPoint(x: 12, y: 9.5)])
        }
        .stroke(Palette.tick, style: StrokeStyle(lineWidth: 1.8, lineCap: .round, lineJoin: .round))
        .frame(width: 14, height: 14)
        .accessibilityHidden(true)
    }
}

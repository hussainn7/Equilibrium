import SwiftUI

/// The promises of PRIVACY.md, short enough to be read.
struct PrivacyPage: View {
    @Environment(\.openURL) private var openURL

    var body: some View {
        DetailScreen(title: "Privacy") {
            Opening("It stays on your iPhone", "No account, no server, no ads, no tracking. The people who make this app never receive your data.")
            EngravedRule()
            Part("What is read") {
                Text("Sleep, heart, breathing, temperature, activity and workouts, from the source you chose and only after you allowed it. Nothing is ever written back.").type(.reason)
            }
            Part("Where it is kept") {
                Text("In the app’s own storage. Health data is left out of device backups, because it can be fetched again. Your notes are included, because they can’t. Sign-ins and AI keys are in the iOS Keychain.").type(.reason)
            }
            Part("When something leaves this iPhone") {
                Text("Only when you connect an AI outside this iPhone yourself, or open a question in another assistant. You can read the exact text first. AI on this iPhone sends nothing.").type(.reason)
            }
            Part("Getting rid of it") {
                VStack(alignment: .leading, spacing: 8) {
                    Text("“Erase everything” in Settings removes all data, keys and sign-ins. You can end Google’s access in your Google account as well.").type(.reason)
                    if let url = URL(string: "https://myaccount.google.com/connections") {
                        Button("Open your Google account") { openURL(url) }.buttonStyle(QuietButtonStyle())
                    }
                }
            }
        }
    }
}

/// docs/SCORES.md in plain words, with the way to the formulas.
struct ScoresPage: View {
    @Environment(\.openURL) private var openURL

    var body: some View {
        DetailScreen(title: "How the scores work") {
            Opening("You, compared with you", "Every score is a short formula. The app compares each night with your last 30, never with other people. No AI is involved.")
            EngravedRule()
            Part("Recovery, 1 to 99") {
                VStack(alignment: .leading, spacing: 12) {
                    Text("How last night compares with your usual. Four things count:").type(.reason)
                    Statements(items: [
                        "Heart rate variability, 40%", "Resting heart rate, 25%", "Sleep, 25%", "Breathing rate, 10%",
                    ])
                    Text("If one is missing, the others share its part. From 65 on it counts as high, below 45 as low.").type(.label).foregroundStyle(Palette.ink2)
                }
            }
            Part("Load, 0 to 100") {
                Text("How much work your heart did. Each minute counts more, the closer your heart gets to its maximum. Every further point is harder to earn, so 100 is out of reach.").type(.reason)
            }
            Part("Balance") {
                Text("Today’s range follows your average load of the last 28 days. After a good night it sits higher, after a poor one lower. It is about 18 points wide.").type(.reason)
            }
            Part("Sleep, 0 to 100") {
                Text("The time you slept, naps included, as a share of what you needed. Your need grows by up to an hour after short nights.").type(.reason)
            }
            Part("Vitals") {
                Text("Five values, each against your usual range. The app only speaks up when two are outside on the same day, or one is on two days in a row.").type(.reason)
            }
            if let url = Links.scores {
                Button("Read the exact formulas") { openURL(url) }
                    .buttonStyle(QuietButtonStyle())
                    .padding(.horizontal, margin)
                    .padding(.vertical, 14)
            }
        }
    }
}

struct TypefacePage: View {
    @State private var license = ""

    /// The file breaks its lines at 80 characters. Only its paragraphs are kept.
    static func flowing(_ text: String) -> String {
        text.replacingOccurrences(of: "\r\n", with: "\n")
            .components(separatedBy: "\n\n")
            .map { paragraph in
                paragraph.split(separator: "\n").filter { !$0.hasPrefix("---") }
                    // Headings are in capitals and keep a line of their own.
                    .reduce(into: "") { $0 += $1 + ($1 == $1.uppercased() ? "\n" : " ") }
                    .trimmingCharacters(in: .whitespacesAndNewlines)
            }
            .filter { !$0.isEmpty }
            .joined(separator: "\n\n")
    }

    var body: some View {
        DetailScreen(title: "Typeface") {
            Opening("National Park", "Drawn after the routed wooden signs in US national parks, by Andrea Herstowski and Ben Hoepner. Free under the SIL Open Font License.")
            EngravedRule()
            Text(license).type(.axis).foregroundStyle(Palette.ink2)
                .padding(.horizontal, margin)
                .padding(.vertical, 22)
        }
        .task {
            guard let url = Bundle.main.url(forResource: "OFL", withExtension: "txt") else { return }
            license = Self.flowing((try? String(contentsOf: url, encoding: .utf8)) ?? "")
        }
    }
}

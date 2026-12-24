import SwiftUI

/// What the first sync brought, and the one question the app has.
struct FoundScreen: View {
    let found: FoundData
    let source: DataSource
    let asksAge: Bool
    @Environment(AppModel.self) private var model

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            Opening(title, text)
            EngravedRule()
            if asksAge {
                RowSection("How old are you?", note: "Optional. The app estimates your maximum heart rate from it, and measures your load against that.") {
                    AgeDial().padding(.top, 14).padding(.bottom, 20)
                }
            }
            Part("What was found", trailing: "Last 90 days") {
                FoundList(found: found, source: source, today: model.today).padding(.vertical, -8)
            }
            Text(source == .appleHealth
                 ? "Something missing that should be there? In the Health app, press your picture, then Apps, then Equilibrium, and turn on all."
                 : "Something missing that should be there? Connect again and tick all four kinds of data on Google’s page.")
                .type(.label).foregroundStyle(Palette.ink2)
                .padding(.horizontal, margin)
                .padding(.vertical, 22)
        }
    }

    private var title: String {
        switch found.nights {
        case 0: return "No nights yet"
        case 1: return "One night found"
        default: return "\(found.nights) nights found"
        }
    }

    /// Follows `Stats.baseline`, which compares from three nights on, and `Baseline.reliableCount`.
    private var text: String {
        switch found.nights {
        case 0: return "The rest of your data is there. Recovery starts after the first night with your band on."
        case 1..<3: return "After three nights the app starts to compare, and after five it knows your usual."
        case 3..<Baseline.reliableCount: return "The app can already compare. After five nights it knows your usual."
        default: return "Enough to know your usual. From now on, every day is compared with that."
        }
    }
}

/// Apple Health answered with nothing. It never says why.
struct NothingFound: View {
    let source: DataSource
    /// Asks for the account again, for people who have several.
    let signIn: () -> Void
    /// Opens the app without data. Only during the first run.
    var finish: (() -> Void)?
    @Environment(\.openURL) private var openURL

    private static let health = URL(string: "x-apple-health://")

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            if source == .appleHealth {
                Opening("Nothing found yet", "iPhones don’t tell an app whether there is no data or whether it may not read it. So it’s one of these two.")
                EngravedRule()
                Part("Is the data there?") {
                    Directions("In Google Health, open **Connections**, then **Apps and services**. Apple Health should be on, with all categories. The first transfer can take a while.")
                }
                Part("May Equilibrium read it?") {
                    VStack(alignment: .leading, spacing: 8) {
                        Directions("In the Health app, press your picture, then **Apps**, then **Equilibrium**, and turn on all.")
                        if let url = Self.health {
                            Button("Open the Health app") { openURL(url) }.buttonStyle(QuietButtonStyle())
                        }
                    }
                }
            } else {
                Opening("Nothing found yet", "The sign-in worked, but this account has no data.")
                EngravedRule()
                Part("Is it the right account?") {
                    VStack(alignment: .leading, spacing: 8) {
                        Text("It has to be the one you use in the Google Health app.").type(.reason)
                        Button("Use another account", action: signIn).buttonStyle(QuietButtonStyle())
                    }
                }
            }
            if let finish {
                Part("New band?") {
                    VStack(alignment: .leading, spacing: 8) {
                        Text("Then there is nothing to do. The first night fills the app in.").type(.reason)
                        Button("Start without data", action: finish).buttonStyle(QuietButtonStyle())
                    }
                }
            }
        }
    }
}

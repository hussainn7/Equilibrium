import SwiftUI

enum Tab: String, CaseIterable, Identifiable {
    case today, trends, body

    var id: String { rawValue }

    var title: String {
        switch self {
        case .today: return "Today"
        case .trends: return "Trends"
        case .body: return "Body"
        }
    }

    var icon: IconShape.Kind {
        switch self {
        case .today: return .today
        case .trends: return .trends
        case .body: return .body
        }
    }
}

/// Screens that open on top of a tab. Each belongs to one day.
enum Route: Hashable {
    case sleep(String), recovery(String), balance(String), vitals(String)
    case vital(Vital, String)
}

enum Sheet: Identifiable, Hashable {
    case settings
    /// Straight to the choice of who writes the answers.
    case assistantSettings
    /// Questions about a day; `topic` picks the ones offered first.
    case ask(day: String, topic: Topic)
    case notes(day: String)

    enum Topic: Hashable { case today, sleep, recovery, load, trends }

    var id: Self { self }
}

/// Where the person is. Widgets and notifications lead here through `equilibrium://` links.
@MainActor
@Observable
final class Router {
    var tab = Tab.today
    var paths: [Tab: [Route]] = [:]
    var sheet: Sheet?
    /// Goes up when the tab that is already open is tapped again: scroll to the top.
    private(set) var reselected = 0

    func select(_ next: Tab) {
        if next != tab { tab = next; return }
        if paths[tab]?.isEmpty == false { paths[tab] = [] } else { reselected += 1 }
    }

    func open(_ route: Route) { paths[tab, default: []].append(route) }

    /// `equilibrium://today`, `sleep`, `recovery`, `balance`, `vitals`, `trends`, `body`, `notes`, `ask`, `settings`.
    func open(_ url: URL, today: String) {
        guard url.scheme == "equilibrium" else { return }
        sheet = nil
        func detail(_ route: Route) { tab = .today; paths[.today] = [route] }
        switch url.host() {
        case "sleep": detail(.sleep(today))
        case "recovery": detail(.recovery(today))
        case "balance": detail(.balance(today))
        case "vitals": detail(.vitals(today))
        case "trends": tab = .trends; paths[.trends] = []
        case "body": tab = .body; paths[.body] = []
        case "notes": sheet = .notes(day: today)
        case "ask": sheet = .ask(day: today, topic: .today)
        case "settings": sheet = .settings
        default: tab = .today; paths[.today] = []
        }
    }
}

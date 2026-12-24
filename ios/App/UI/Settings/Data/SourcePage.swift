import SwiftUI

extension DataSource {
    var name: String {
        switch self {
        case .none: return "Not connected"
        case .demo: return "Demo data"
        case .appleHealth: return "Apple Health"
        case .google: return "Google"
        }
    }
}

extension AppModel {
    /// "Synced at 07:10", or what is in the way.
    var syncWords: String? {
        if isDemo { return "a made-up person" }
        guard isConnected else { return nil }
        if isSyncing { return "syncing" }
        if problem != nil { return "needs a look" }
        guard let lastSync else { return "not synced yet" }
        let day = DayKey.string(from: lastSync)
        let time = DayLabel.time(lastSync)
        return day == DayKey.today() ? "synced at \(time)" : "synced \(DayLabel.short(day, today: DayKey.today()).lowercasedStart) at \(time)"
    }
}

extension String {
    /// "Yesterday" in the middle of a sentence. Weekdays and months keep their capital.
    var lowercasedStart: String { self == "Yesterday" || self == "Today" ? lowercased() : self }
}

/// The first section of Settings.
struct SourceSummary: View {
    @Environment(AppModel.self) private var model

    var body: some View {
        RowSection("Where your data comes from") {
            PageLink(model.settings.source.name, detail: model.syncWords, page: SettingsPage.source)
        }
    }
}

/// What is connected, whether it works, and every way to change that.
struct SourcePage: View {
    @Environment(AppModel.self) private var model
    @Environment(\.openURL) private var openURL
    @State private var found = FoundData()

    var body: some View {
        DetailScreen(title: "Your data") {
            Opening(title: model.settings.source.name, text: text) {
                VStack(alignment: .leading, spacing: 18) {
                    if model.isSyncing { SyncScale(progress: model.progress).padding(.top, 8) }
                    if let problem = model.problem, !model.isSyncing {
                        VStack(alignment: .leading, spacing: 4) {
                            Notice(text: problem.message)
                            fix(problem)
                        }
                    }
                    if model.isConnected, !model.isSyncing {
                        Button("Sync now") { Task { await model.sync() } }.buttonStyle(QuietButtonStyle())
                    }
                }
            }
            EngravedRule()
            if !found.present.isEmpty, model.settings.source != .none {
                Part("What is there", trailing: "Last 90 days") {
                    FoundList(found: found, source: model.settings.source, today: model.today).padding(.vertical, -8)
                }
            }
            change
            if model.isConnected {
                ConfirmButton(
                    title: "Disconnect", explanation: goodbye, confirm: "Disconnect", action: disconnect
                )
                .padding(.horizontal, margin)
                .padding(.vertical, 10)
            }
        }
        // Another source starts at the top, where its name is.
        .id(model.settings.source)
        .task(id: "\(model.settings.source) \(model.lastSync?.timeIntervalSince1970 ?? 0) \(model.days.count)") {
            found = await FoundData.count(model.days, log: model.syncLog, today: model.today)
        }
    }

    private var text: String {
        switch model.settings.source {
        case .none:
            return model.hasData
                ? "Nothing new comes in. The days already on this iPhone are still here."
                : "Connect a source, and the app fills in from there."
        case .demo:
            return "Four months of a made-up person. Nothing here is about you."
        case .appleHealth, .google:
            if model.isSyncing { return "Fetching what is new." }
            guard let lastSync = model.lastSync else { return "Not synced yet." }
            let day = DayLabel.short(DayKey.string(from: lastSync), today: DayKey.today())
            return "Last synced \(day.lowercasedStart) at \(DayLabel.time(lastSync)). iOS also lets the app sync now and then while it’s closed."
        }
    }

    private var goodbye: String {
        let google = model.settings.source == .google ? " Google is asked to forget the access." : ""
        return "Syncing stops.\(google) The days already on this iPhone stay until you erase them."
    }

    @ViewBuilder private var change: some View {
        RowSection(model.isConnected ? "Change the source" : "Connect", note: model.isConnected ? "The app reads one source at a time, so that your usual always means the same thing." : nil) {
            VStack(alignment: .leading, spacing: 0) {
                EngravedRule().padding(.top, 12)
                NavigationSourceRows(current: model.isConnected ? model.settings.source : nil)
                if !model.isDemo {
                    Button { Task { await model.startDemo() } } label: {
                        LineLabel("Demo data", detail: "to look around", showsArrow: false)
                    }
                    .buttonStyle(RowButtonStyle())
                }
            }
        }
    }

    @ViewBuilder private func fix(_ problem: AppProblem) -> some View {
        switch problem.fix {
        case .reconnectGoogle:
            Button("Connect again") { Task { await model.connectGoogle() } }.buttonStyle(QuietButtonStyle())
        case .openHealth:
            if let url = URL(string: "x-apple-health://") {
                Button("Open the Health app") { openURL(url) }.buttonStyle(QuietButtonStyle())
            }
        case nil: EmptyView()
        }
    }

    private func disconnect() {
        model.disconnect()
        model.problem = nil
    }
}

private struct NavigationSourceRows: View {
    let current: DataSource?

    var body: some View {
        ForEach([DataSource.appleHealth, .google], id: \.self) { source in
            NavigationLink(value: SettingsPage.connect(source)) { SourceRowLabel(source: source, isCurrent: source == current) }
                .buttonStyle(RowButtonStyle())
            EngravedRule()
        }
    }
}

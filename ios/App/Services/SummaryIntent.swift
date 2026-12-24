import AppIntents

/// "Hey Siri, how is my balance?" and a building block for Shortcuts, where people can
/// pass the text on to any model they like.
struct TodaySummaryIntent: AppIntent {
    static let title: LocalizedStringResource = "Get Today’s Balance"
    static let description = IntentDescription("Returns today’s recovery, sleep, load and range as text.")

    func perform() async throws -> some IntentResult & ReturnsValue<String> & ProvidesDialog {
        guard let s = Snapshot.read(from: AppGroup.directory) else {
            return .result(value: "", dialog: "There’s no data yet. Open Equilibrium first.")
        }
        var parts = [s.date == DayKey.today() ? "\(s.headline)." : "Last data from \(s.date)."]
        if let recovery = s.recovery { parts.append("Recovery is \(recovery) of 100.") }
        if let slept = s.sleptMinutes { parts.append("You slept \(BriefEngine.duration(slept)).") }
        if s.state != .unknown {
            parts.append("Load is \(Int(s.load.rounded())), and today’s range is \(Int(s.targetLow.rounded())) to \(Int(s.targetHigh.rounded())).")
        }
        let text = parts.joined(separator: " ")
        return .result(value: text, dialog: "\(text)")
    }
}

struct EquilibriumShortcuts: AppShortcutsProvider {
    static var appShortcuts: [AppShortcut] {
        AppShortcut(
            intent: TodaySummaryIntent(),
            phrases: ["How is my \(.applicationName)", "Get today’s \(.applicationName)"],
            shortTitle: "Today’s balance", systemImageName: "circle.bottomhalf.filled"
        )
    }
}

import SwiftUI
import WidgetKit

@main
struct EquilibriumWidgets: WidgetBundle {
    var body: some Widget {
        BalanceWidget()
    }
}

struct BalanceEntry: TimelineEntry {
    let date: Date
    let snapshot: Snapshot?
}

struct BalanceProvider: TimelineProvider {
    func placeholder(in context: Context) -> BalanceEntry { BalanceEntry(date: .now, snapshot: nil) }
    func getSnapshot(in context: Context, completion: @escaping (BalanceEntry) -> Void) {
        completion(BalanceEntry(date: .now, snapshot: .read(from: AppGroup.directory)))
    }
    func getTimeline(in context: Context, completion: @escaping (Timeline<BalanceEntry>) -> Void) {
        completion(Timeline(entries: [BalanceEntry(date: .now, snapshot: .read(from: AppGroup.directory))], policy: .after(.now.addingTimeInterval(1800))))
    }
}

struct BalanceWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "Balance", provider: BalanceProvider()) { entry in
            Text(entry.snapshot?.headline ?? "Open Equilibrium").containerBackground(.background, for: .widget)
        }
        .configurationDisplayName("Balance")
    }
}

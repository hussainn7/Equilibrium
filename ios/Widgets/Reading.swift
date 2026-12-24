import SwiftUI
import WidgetKit

/// What a widget can say at one moment. Works out what an older snapshot still tells.
struct Reading: TimelineEntry {
    let date: Date
    let snapshot: Snapshot?

    /// The snapshot is from an earlier day: its range and verdict no longer apply.
    var isFromEarlierDay: Bool { snapshot.map { $0.date != DayKey.string(from: date) } ?? false }
    var isStale: Bool { snapshot.map { !$0.isDemo && date.timeIntervalSince($0.updatedAt) > 6 * 3600 } ?? false }

    /// Today's snapshot, or nil when there is none or it is from another day.
    var today: Snapshot? { isFromEarlierDay ? nil : snapshot }

    var headline: String {
        guard let snapshot else { return "Open to connect" }
        return isFromEarlierDay ? "Waiting for last night" : snapshot.headline
    }

    /// When the data is from. Always printed, so nobody mistakes old for new.
    var time: String {
        guard let snapshot else { return "" }
        if snapshot.isDemo { return "Demo" }
        let time = snapshot.updatedAt.formatted(date: .omitted, time: .shortened)
        if isFromEarlierDay {
            return snapshot.updatedAt.formatted(.dateTime.weekday(.abbreviated).hour().minute())
        }
        return isStale ? "as of \(time)" : time
    }

    var vial: VialReading {
        guard let s = today else { return .empty }
        return VialReading(
            load: s.load.rounded(), low: s.targetLow.rounded(), high: s.targetHigh.rounded(), typical: s.typicalLoad,
            state: s.state == .unknown ? .unknown : (s.learningNight == nil ? .known : .learning)
        )
    }

    /// "40–58", "Night 3 of 5", or what is missing.
    var range: String {
        guard let s = today else { return "" }
        if let night = s.learningNight { return "Night \(night) of \(Baseline.reliableCount)" }
        return s.state == .unknown ? "No range" : "\(Int(s.targetLow.rounded()))–\(Int(s.targetHigh.rounded()))"
    }

    var recovery: String {
        guard let s = today, let recovery = s.recovery else { return "–" }
        return s.hidesScores ? Zone(score: Double(recovery)).word : "\(recovery)"
    }

    var load: String {
        guard let s = today else { return "–" }
        return s.hidesScores ? vial.loadWord : "\(Int(s.load.rounded()))"
    }

    var spoken: String { "\(headline). \(today == nil ? "" : vial.spoken()) \(time)" }

    static let sample = Reading(date: .now, snapshot: .sample)
}

extension Zone {
    var word: String {
        switch self {
        case .high: return "High"
        case .medium: return "Medium"
        case .low: return "Low"
        }
    }
}

extension Snapshot {
    /// For the widget gallery: the demo person on a good morning.
    static let sample: Snapshot? = {
        let morning = Calendar.current.date(bySettingHour: 12, minute: 10, second: 0, of: .now) ?? .now
        let demo = DemoData.generate(count: 45, now: morning)
        let days = Analyzer.run(demo.days), today = DayKey.string(from: morning)
        return days[today].flatMap {
            Snapshot(summaries: days, today: today, brief: BriefEngine.brief(for: $0, isToday: true, hour: 12), isDemo: false, now: morning)
        }
    }()
}

struct ReadingProvider: TimelineProvider {
    func placeholder(in context: Context) -> Reading { .sample }

    func getSnapshot(in context: Context, completion: @escaping (Reading) -> Void) {
        let snapshot = Snapshot.read(from: AppGroup.directory)
        completion(context.isPreview && snapshot == nil ? .sample : Reading(date: .now, snapshot: snapshot))
    }

    /// The app reloads widgets after every sync. The later entries only make sure that data
    /// gets older visibly, and that yesterday's verdict is gone after midnight.
    func getTimeline(in context: Context, completion: @escaping (Timeline<Reading>) -> Void) {
        let snapshot = Snapshot.read(from: AppGroup.directory), now = Date()
        var dates = [now]
        if let snapshot { dates.append(snapshot.updatedAt.addingTimeInterval(6 * 3600 + 60)) }
        if let midnight = Calendar.current.nextDate(after: now, matching: DateComponents(hour: 0, minute: 0), matchingPolicy: .nextTime) {
            dates.append(midnight)
        }
        let entries = dates.filter { $0 >= now }.sorted().map { Reading(date: $0, snapshot: snapshot) }
        completion(Timeline(entries: entries, policy: .after(now.addingTimeInterval(4 * 3600))))
    }
}

import SwiftUI

/// What the phone holds per kind of data, counted from the days themselves. The log of a
/// sync only covers the few days it fetched.
struct FoundData: Equatable, Sendable {
    struct Kind: Identifiable, Equatable, Sendable {
        let metric: SyncMetric
        let days: Int
        let latest: String?
        let outcome: SyncLogEntry.Outcome?
        var id: SyncMetric { metric }
    }

    var kinds: [Kind] = []

    var nights: Int { kinds.first { $0.metric == .sleep }?.days ?? 0 }
    var present: [Kind] { kinds.filter { $0.days > 0 } }
    var missing: [Kind] { kinds.filter { $0.days == 0 } }

    /// Kinds that matter for a score. Distance and calories would only make the list longer.
    private static let shown: [SyncMetric] = [
        .sleep, .hrv, .restingHR, .respiratoryRate, .spo2, .skinTemp, .heartRate, .workouts, .steps,
    ]

    static func count(_ days: [String: DayRecord], log: [SyncLogEntry], today: String) async -> FoundData {
        await Task.detached(priority: .userInitiated) {
            let from = DayKey.addDays(today, -(SyncWindow.historyDays - 1))
            let recent = days.values.filter { $0.date >= from }
            return FoundData(kinds: shown.map { metric in
                let with = recent.filter { has(metric, $0) }.map(\.date)
                return Kind(metric: metric, days: with.count, latest: with.max(), outcome: log.first { $0.metric == metric }?.outcome)
            })
        }.value
    }

    private static func has(_ metric: SyncMetric, _ day: DayRecord) -> Bool {
        switch metric {
        case .sleep: return !day.sleepSessions.isEmpty
        case .hrv: return day.hrv != nil
        case .restingHR: return day.restingHR != nil
        case .respiratoryRate: return day.respiratoryRate != nil
        case .spo2: return day.spo2 != nil
        case .skinTemp: return day.skinTemp != nil
        case .workouts: return !day.workouts.isEmpty
        case .steps: return day.steps != nil
        case .distance: return day.distanceMeters != nil
        case .calories: return day.activeCalories != nil
        case .vo2Max: return day.vo2Max != nil
        case .heartRate: return !day.hrSamples.isEmpty
        }
    }
}

/// One line per kind of data: what it is, and on how many days there is some.
struct FoundList: View {
    let found: FoundData
    let source: DataSource
    let today: String

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            ForEach(found.kinds) { kind in
                if kind.id != found.kinds.first?.id { Hairline().padding(.horizontal, -margin) }
                ViewThatFits(in: .horizontal) {
                    HStack(alignment: .firstTextBaseline, spacing: 12) {
                        name(kind)
                        Spacer(minLength: 8)
                        amount(kind)
                    }
                    VStack(alignment: .leading, spacing: 2) {
                        name(kind)
                        amount(kind)
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                }
                .padding(.vertical, 11)
                .accessibilityElement(children: .combine)
            }
        }
    }

    private func name(_ kind: FoundData.Kind) -> some View {
        Text(kind.metric == .hrv ? "Heart rate variability" : kind.metric.label)
            .type(.row).foregroundStyle(kind.days > 0 ? Palette.ink : Palette.ink2)
    }

    private func amount(_ kind: FoundData.Kind) -> some View {
        Text(words(kind)).type(.label, weight: kind.days > 0 ? 600 : 500).foregroundStyle(kind.days > 0 ? Palette.ink : Palette.ink2)
    }

    private func words(_ kind: FoundData.Kind) -> String {
        guard kind.days > 0 else {
            switch kind.outcome {
            case .notShared: return "not allowed at Google"
            case .failed: return "didn’t load"
            default: return source == .appleHealth ? "not in Apple Health" : "nothing yet"
            }
        }
        let unit = isOvernight(kind.metric) ? (kind.days == 1 ? "night" : "nights") : (kind.days == 1 ? "day" : "days")
        let count = "\(kind.days) \(unit)"
        // A kind that stopped arriving is worth knowing about.
        guard kind.metric != .workouts, let latest = kind.latest,
              let age = DayKey.distance(from: latest, to: today), age > 2 else { return count }
        return "\(count), last on \(DayLabel.dated(latest))"
    }

    private func isOvernight(_ metric: SyncMetric) -> Bool {
        [.sleep, .hrv, .restingHR, .respiratoryRate, .spo2, .skinTemp].contains(metric)
    }
}

/// How far a sync has come: one line per kind of data, longer once it is in.
struct SyncScale: View {
    let progress: SyncProgress?

    private var total: Int { max(progress?.total ?? 12, 1) }
    private var done: Int { progress?.done ?? 0 }

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack(alignment: .bottom, spacing: 0) {
                ForEach(0..<total, id: \.self) { i in
                    Rectangle()
                        .fill(i < done ? Palette.ink : Palette.tick)
                        .frame(width: i < done ? 2.4 : 1.2, height: i < done ? 26 : 11)
                    if i < total - 1 { Spacer(minLength: 0) }
                }
            }
            .frame(height: 26, alignment: .bottom)
            .animation(.easeOut(duration: 0.36), value: done)
            Text(words).type(.label).foregroundStyle(Palette.ink2)
        }
        .accessibilityElement()
        .accessibilityLabel(words)
        .accessibilityAddTraits(.updatesFrequently)
    }

    private var words: String {
        guard let progress, progress.done > 0 else { return "Starting" }
        let latest = progress.latest.map { ". Last in: \($0.midSentence)" } ?? ""
        return "\(progress.done) of \(progress.total) kinds of data read\(latest)"
    }
}

private extension SyncMetric {
    /// "resting heart rate", but "HRV" and "VO₂ max".
    var midSentence: String {
        switch self {
        case .hrv: return "HRV"
        case .vo2Max: return label
        default: return label.lowercased()
        }
    }
}

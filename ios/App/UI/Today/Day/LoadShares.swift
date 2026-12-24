import Foundation

/// Where a day's load came from. Points on the 0–100 scale do not add up, because each one
/// is harder to earn than the last, so the effort behind them is split instead.
struct LoadShare: Identifiable, Equatable {
    let id: String
    let name: String
    /// "18:02, 55 min"; nil for the rest of the day.
    let detail: String?
    let isWorkout: Bool
    /// Whole points; all shares together give the load on the screen.
    var points: Int

    static func all(_ day: DaySummary, tau: Double) -> [LoadShare] {
        let total = Int(day.load.score.rounded())
        guard total > 0, day.load.raw > 0 else { return [] }
        let workouts = day.record.workouts.sorted { $0.start < $1.start }
        let efforts = workouts.map { effort(ofScore: $0.load ?? 0, tau: tau) }
        // Two apps may have recorded the same run, so workouts never take more than the whole day.
        let whole = max(day.load.raw, efforts.reduce(0, +))
        let rest = max(0, whole - efforts.reduce(0, +))

        var shares = workouts.map {
            LoadShare(
                id: $0.id, name: $0.name, detail: "\(DayLabel.time($0.start)), \(BriefEngine.duration($0.durationMinutes))",
                isWorkout: true, points: 0
            )
        }
        shares.append(LoadShare(id: "rest", name: workouts.isEmpty ? "Your day" : "The rest of the day", detail: nil, isWorkout: false, points: 0))
        for (i, points) in split(total, by: efforts + [rest]).enumerated() { shares[i].points = points }
        return shares
    }

    /// The other way round from `LoadEngine.score(fromRaw:)`.
    private static func effort(ofScore score: Double, tau: Double) -> Double {
        -tau * log(1 - min(max(score, 0), 99.9) / 100)
    }

    /// Whole parts that add up to `total`: the largest remainders get what rounding left over.
    static func split(_ total: Int, by weights: [Double]) -> [Int] {
        let sum = weights.reduce(0, +)
        guard sum > 0 else { return weights.map { _ in 0 } }
        let exact = weights.map { $0 / sum * Double(total) }
        var parts = exact.map { Int($0) }
        let order = exact.indices.sorted { exact[$0] - Double(parts[$0]) > exact[$1] - Double(parts[$1]) }
        for i in order.prefix(total - parts.reduce(0, +)) { parts[i] += 1 }
        return parts
    }
}

/// Minutes in one heart-rate zone, against the days before.
struct ZoneTime: Identifiable, Equatable {
    /// 0 is the easiest.
    let id: Int
    let minutes: Double
    let usual: ClosedRange<Double>?

    var name: String { LoadEngine.zoneLabels[id] }

    static func all(_ day: DaySummary, history: [DaySummary]) -> [ZoneTime] {
        guard !day.load.isEstimate else { return [] }
        let earlier = history.filter { !$0.load.isEstimate }.suffix(30).map(\.load.zoneMinutes)
        return day.load.zoneMinutes.enumerated().compactMap { i, minutes in
            let usual = Stats.usualRange(earlier.map { $0[i] })
            // A zone you were not in and rarely are says nothing.
            guard minutes >= 0.5 || (usual?.upperBound ?? 0) >= 1 || i < 3 else { return nil }
            return ZoneTime(id: i, minutes: minutes, usual: usual)
        }
    }
}

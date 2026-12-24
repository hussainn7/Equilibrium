import Foundation

/// Everything the Recovery screen says and shows about one morning, worked out once.
struct RecoveryStory {
    /// One thing that moved the score.
    struct Mover: Identifiable {
        enum Kind: Hashable { case sleep, vital(Vital) }

        let kind: Kind
        let name: String
        let value: String
        let comparison: String
        /// 0…1 on the gauge. Right always lifts recovery.
        let place: CGFloat?
        /// Points gained or lost, for the order.
        let points: Double

        var id: Kind { kind }
    }

    let result: RecoveryResult?
    let verdict: String
    let reason: String
    let usual: Usual?
    let movers: [Mover]
    let points: [(day: String, value: Double?)]

    /// - Parameter history: the 30 days before, oldest first.
    init(key: String, day: DaySummary?, history: [DaySummary], isToday: Bool) {
        result = day?.recovery
        usual = Usual(history.compactMap(\.settledRecovery))
        verdict = Self.verdict(day?.recovery)
        reason = Self.reason(day, isToday: isToday)
        movers = day.map { Self.movers($0, history: history) } ?? []
        let byDay = Dictionary(uniqueKeysWithValues: (history + [day].compactMap { $0 }).map { ($0.date, $0) })
        points = DayKey.last(30, endingAt: key).map { ($0, byDay[$0]?.settledRecovery) }
    }

    static func verdict(_ recovery: RecoveryResult?) -> String {
        guard let recovery else { return "No recovery yet" }
        if recovery.isCalibrating { return "Learning your usual" }
        switch recovery.zone {
        case .high: return "Well recovered"
        case .medium: return "Mostly recovered"
        case .low: return "Still recovering"
        }
    }

    /// The one thing that counted most.
    static func reason(_ day: DaySummary?, isToday: Bool) -> String {
        guard let recovery = day?.recovery else {
            if day?.slept != nil { return "Your sleep is in, but no resting heart rate came with it." }
            return isToday ? "It shows up here once your band has sent last night." : "Your band didn’t record this night."
        }
        if recovery.isCalibrating {
            return "Night \(max(1, recovery.nightsOfData)) of \(Baseline.reliableCount). Recovery compares you with yourself, so it needs a few nights first."
        }
        let isGood = recovery.score >= 58
        let ranked = recovery.components.sorted { isGood ? $0.pull > $1.pull : $0.pull < $1.pull }
        guard let first = ranked.first, abs(first.pull) >= 0.02 else { return "Everything is close to your usual." }
        switch (first.factor, isGood) {
        case (.hrv, true): return "Your HRV did most of the work."
        case (.restingHR, true): return "A low resting heart rate did most of the work."
        case (.sleep, true): return "Your sleep did most of the work."
        case (.respiratoryRate, true): return "Everything is close to your usual."
        case (.hrv, false): return "A low HRV held it back most."
        case (.restingHR, false): return "A raised resting heart rate held it back most."
        case (.sleep, false): return "A short night held it back most."
        case (.respiratoryRate, false): return "Faster breathing than usual held it back most."
        }
    }

    static func movers(_ day: DaySummary, history: [DaySummary]) -> [Mover] {
        guard let recovery = day.recovery else { return [] }
        var movers = recovery.components.compactMap { component -> Mover? in
            let points = component.pull * 100
            switch component.factor {
            case .hrv: return mover(day.vital(.hrv), name: "HRV", points) { $0 }
            case .restingHR: return mover(day.vital(.restingHR), name: "Resting heart rate", points) { -$0 }
            // Slower breathing than usual is no news, only faster counts.
            case .respiratoryRate: return mover(day.vital(.respiratoryRate), name: "Breathing", points) { min(0, -$0) }
            case .sleep: return sleep(day, history: history, points: points)
            }
        }
        // These two only ever take something off, and only when they are far out.
        let loss = Double(RecoveryExplainer.extraLoss(recovery)), oxygen = day.record.spo2 ?? 100
        if oxygen < 92, let row = mover(day.vital(.spo2), name: "Blood oxygen", -7, direction: { min(0, $0) }) { movers.append(row) }
        let warm = oxygen < 92 ? loss - 7 : loss
        if let row = mover(day.vital(.skinTemp), name: "Skin temperature", warm >= 3 ? -5 : 0, direction: { min(0, -$0) }) { movers.append(row) }
        return movers.enumerated()
            .sorted { abs($0.element.points.rounded()) == abs($1.element.points.rounded()) ? $0.offset < $1.offset : abs($0.element.points) > abs($1.element.points) }
            .map(\.element)
    }

    private static func mover(_ reading: VitalReading?, name: String, _ points: Double, direction: (Double) -> Double) -> Mover? {
        guard let reading, let value = reading.valueText else { return nil }
        let usual = reading.normal.map { reading.vital.isRelative ? "from your usual" : "usual \(reading.vital.number($0))" }
        return Mover(
            kind: .vital(reading.vital), name: name, value: value, comparison: usual ?? "learning your usual",
            place: reading.deviation.map { 0.5 + CGFloat(direction($0)) * 0.22 }, points: points
        )
    }

    private static func sleep(_ day: DaySummary, history: [DaySummary], points: Double) -> Mover? {
        guard let sleep = day.sleep, sleep.hasData else { return nil }
        let scores = history.compactMap { $0.sleep.flatMap { $0.hasData ? $0.score : nil } }
        let range = Stats.usualRange(scores).map { SleepStory.atLeast(10, $0) }
        return Mover(
            kind: .sleep, name: "Sleep", value: sleep.sleptMinutes.shortDuration, comparison: "needed \(sleep.needMinutes.shortDuration)",
            place: range.map { SmallGauge.position(sleep.score, low: $0.lowerBound, high: $0.upperBound) }, points: points
        )
    }
}

import Foundation

/// The few words at the top of a day. Always available, with no model and no network.
public struct Brief: Codable, Hashable, Sendable {
    /// Two to four words.
    public var headline: String
    /// One or two sentences on why.
    public var detail: String
    /// What suits the rest of the day. Only for today.
    public var action: String?

    public init(headline: String, detail: String, action: String? = nil) {
        self.headline = headline
        self.detail = detail
        self.action = action
    }
}

/// Written for the bad days first: calm, specific, and never alarming.
public enum BriefEngine {
    static let eveningHour = 20

    /// - Parameter hidesScores: names the range in words, for people who switched numbers off.
    public static func brief(for day: DaySummary, isToday: Bool, hour: Int, hidesScores: Bool = false) -> Brief {
        guard let recovery = day.recovery else { return withoutRecovery(day, isToday: isToday) }
        let evening = isToday && hour >= eveningHour

        if recovery.isCalibrating {
            return Brief(
                headline: "Learning your usual",
                detail: "Night \(recovery.nightsOfData) of \(Baseline.reliableCount). Scores settle once there’s enough to compare with.",
                action: isToday ? range(day.balance, hidesScores: hidesScores) : nil
            )
        }

        if !day.flagged.isEmpty {
            let names = list(day.flagged.map { $0 == .hrv ? "HRV" : $0.label.lowercased() })
            return Brief(
                headline: "Not your usual night",
                detail: "\(names.prefix(1).uppercased() + names.dropFirst()) \(day.flagged.count == 1 ? "is" : "are") outside your usual range. A short night, alcohol, heat or feeling run-down can do that.",
                action: isToday ? (evening ? sleepGoal(day) : "Keep today light and see how tomorrow looks.") : nil
            )
        }

        return Brief(
            headline: headline(recovery.zone, day.balance, evening: evening, isToday: isToday),
            detail: reason(recovery, sleep: day.sleep),
            action: isToday ? action(day, evening: evening, hidesScores: hidesScores) : nil
        )
    }

    private static func headline(_ zone: Zone, _ balance: BalanceResult, evening: Bool, isToday: Bool) -> String {
        switch balance.state {
        case .over: return zone == .low ? "That was a lot" : "A big day"
        case .balanced: return "In balance"
        case .room, .unknown:
            // Past a typical day but short of the range is not easy.
            if evening || !isToday { return balance.isAboveTypical ? "Nearly in balance" : "An easy day" }
            switch zone {
            case .high: return "Room to push"
            case .medium: return "A steady day"
            case .low: return "Ease off today"
            }
        }
    }

    private static func withoutRecovery(_ day: DaySummary, isToday: Bool) -> Brief {
        if let sleep = day.sleep, sleep.hasData {
            return Brief(
                headline: "Sleep is in",
                detail: "You slept \(duration(sleep.sleptMinutes)). No resting heart rate came with it, so there’s no recovery yet."
            )
        }
        return isToday
            ? Brief(headline: "Waiting for last night", detail: "Your day starts here once your band has synced.")
            : Brief(headline: "No sleep recorded", detail: "Your band didn’t record this night.")
    }

    /// The one or two things that moved recovery most, in plain words.
    static func reason(_ recovery: RecoveryResult, sleep: SleepResult?) -> String {
        let isGood = recovery.score >= 58
        let ranked = recovery.components.sorted { isGood ? $0.pull > $1.pull : $0.pull < $1.pull }
        let sentences = ranked.compactMap { c -> String? in
            guard isGood ? c.pull > -0.01 : c.pull < 0.01 else { return nil }
            return sentence(c, sleep: sleep)
        }
        return sentences.isEmpty ? "Everything is close to your usual." : sentences.prefix(2).joined(separator: " ")
    }

    private static func sentence(_ c: RecoveryComponent, sleep: SleepResult?) -> String? {
        switch c.factor {
        case .hrv:
            guard let normal = c.normal, normal > 0 else { return nil }
            let percent = Int(((c.value / normal - 1) * 100).rounded())
            if abs(percent) < 4 { return "Your HRV is right where it usually is." }
            return "Your HRV is \(abs(percent))% \(percent > 0 ? "above" : "below") usual."
        case .restingHR:
            guard let normal = c.normal else { return nil }
            let delta = Int((c.value - normal).rounded())
            if delta == 0 { return "Resting heart rate is at your usual \(Int(normal.rounded()))." }
            return "Resting heart rate is \(abs(delta)) bpm \(delta > 0 ? "above" : "below") usual."
        case .sleep:
            guard let sleep, sleep.hasData else { return nil }
            let short = sleep.needMinutes - sleep.sleptMinutes
            return short < 20 ? "You got the sleep you needed." : "You slept \(duration(sleep.sleptMinutes)), \(duration(short)) short of your need."
        case .respiratoryRate:
            guard let normal = c.normal, c.value > normal + 0.5 else { return nil }
            return "You breathed a little faster than usual."
        }
    }

    private static func action(_ day: DaySummary, evening: Bool, hidesScores: Bool) -> String {
        if evening { return sleepGoal(day) }
        switch day.balance.state {
        case .over: return "You’re past today’s range. An early night will help most."
        case .balanced: return "You’re inside today’s range. You can stop here, or keep it easy."
        case .room, .unknown: return range(day.balance, hidesScores: hidesScores)
        }
    }

    private static func range(_ balance: BalanceResult, hidesScores: Bool) -> String {
        guard hidesScores else {
            return "A load of \(Int(balance.targetLow.rounded()))–\(Int(balance.targetHigh.rounded())) suits you today."
        }
        if balance.isRangeAboveTypical { return "More than a typical day suits you today." }
        return balance.isRangeBelowTypical ? "Less than a typical day suits you today." : "A typical day suits you today."
    }

    private static func sleepGoal(_ day: DaySummary) -> String {
        guard let need = day.sleep?.nextNeedMinutes else { return "Sleep is what counts now." }
        return "Sleep is what counts now. Aim for \(duration((need / 5).rounded() * 5))."
    }

    public static func duration(_ minutes: Double) -> String {
        let total = Int(minutes.rounded())
        if total < 60 { return "\(total) min" }
        return total % 60 == 0 ? "\(total / 60) h" : "\(total / 60) h \(total % 60) min"
    }

    static func list(_ items: [String]) -> String {
        guard items.count > 1 else { return items.first ?? "" }
        return items.dropLast().joined(separator: ", ") + " and " + items.last!
    }
}

import Foundation

/// Answers to the fixed questions, for phones without a model.
public enum RuleAnswers {
    public enum Question: String, CaseIterable, Sendable {
        case whyRecovery, today, sleep, week

        public var text: String {
            switch self {
            case .whyRecovery: return "Why is my recovery what it is?"
            case .today: return "How hard should I go today?"
            case .sleep: return "How is my sleep?"
            case .week: return "How was my week?"
            }
        }
    }

    /// - Parameters:
    ///   - history: earlier days, oldest first.
    ///   - hour: from the evening on, the night ahead matters more than the load.
    ///   - hidesScores: for people who chose words instead of scores.
    public static func answer(
        _ question: Question, day: DaySummary, history: [DaySummary], hour: Int = 12, hidesScores: Bool = false
    ) -> String {
        switch question {
        case .whyRecovery: return why(day, hidesScores: hidesScores)
        case .sleep: return sleep(day)
        case .today:
            let brief = BriefEngine.brief(for: day, isToday: true, hour: hour, hidesScores: hidesScores)
            return [brief.detail, brief.action].compactMap { $0 }.joined(separator: " ")
        case .week: return week(history + [day], hidesScores: hidesScores)
        }
    }

    static func why(_ day: DaySummary, hidesScores: Bool) -> String {
        guard let r = day.recovery else { return "There is no recovery score for this day." }
        guard !r.isCalibrating else {
            return "Your score gets personal after \(Baseline.reliableCount) nights. You have \(r.nightsOfData)."
        }
        let moved = RecoveryExplainer.points(r).filter { abs($0.points) >= 2 }
        let extra = RecoveryExplainer.extraLoss(r)
        let recovery = "Recovery is \(hidesScores ? r.zone.rawValue : "\(r.score)")."
        guard !moved.isEmpty || extra > 0 else { return "\(recovery) Everything is close to your usual." }
        if hidesScores {
            let lowered = moved.filter { $0.points < 0 }.map { name($0.component.factor) } + (extra > 0 ? ["blood oxygen or skin temperature"] : [])
            let raised = moved.filter { $0.points > 0 }.map { name($0.component.factor) }
            return [recovery, sentence(lowered, "lowered it"), sentence(raised, "raised it")].compactMap { $0 }.joined(separator: " ")
        }
        var parts = moved.map { item -> String in
            let p = Int(item.points.rounded())
            return "\(name(item.component.factor)) \(p < 0 ? "took \(-p) points off" : "added \(p) points")"
        }
        if extra > 0 { parts.append("blood oxygen or skin temperature took \(extra) points off") }
        return [recovery, sentence(parts)].compactMap { $0 }.joined(separator: " ")
    }

    private static func sentence(_ items: [String], _ verb: String = "") -> String? {
        guard !items.isEmpty else { return nil }
        let text = [BriefEngine.list(items), verb].filter { !$0.isEmpty }.joined(separator: " ")
        return "\(text.prefix(1).uppercased() + text.dropFirst())."
    }

    static func sleep(_ day: DaySummary) -> String {
        guard let s = day.sleep, s.hasData else { return "No sleep was recorded." }
        var text = "You slept \(BriefEngine.duration(s.sleptMinutes)) of the \(BriefEngine.duration(s.needMinutes)) you needed."
        if s.debtMinutes >= 60 { text += " You are \(BriefEngine.duration(s.debtMinutes)) behind over the last days." }
        return text
    }

    /// Seven days against the four weeks before.
    static func week(_ days: [DaySummary], hidesScores: Bool) -> String {
        let last = days.suffix(7), before = days.dropLast(7).suffix(28)
        let now = last.compactMap { $0.recovery.map { Double($0.score) } }
        guard now.count >= 4 else { return "There are not enough nights this week for a review." }
        let average = Stats.mean(now)
        var parts = ["Your average recovery was \(hidesScores ? Zone(score: average).rawValue : "\(Int(average.rounded()))")."]
        let then = before.compactMap { $0.recovery.map { Double($0.score) } }
        if then.count >= 14 {
            let delta = Int((average - Stats.mean(then)).rounded())
            parts.append(abs(delta) < 3 ? "That is in line with the four weeks before."
                         : "That is \(hidesScores ? "" : "\(abs(delta)) points ")\(delta > 0 ? "above" : "below") the four weeks before.")
        }
        let slept = last.compactMap { $0.sleep.flatMap { $0.hasData ? $0.sleptMinutes : nil } }
        if slept.count >= 4 { parts.append("You slept \(BriefEngine.duration(Stats.mean(slept))) a night.") }
        return parts.joined(separator: " ")
    }

    static func name(_ factor: RecoveryFactor) -> String {
        switch factor {
        case .hrv: return "heart rate variability"
        case .restingHR: return "resting heart rate"
        case .sleep: return "sleep"
        case .respiratoryRate: return "breathing rate"
        }
    }
}

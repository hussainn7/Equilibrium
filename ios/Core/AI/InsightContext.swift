import Foundation

/// One computed statement. The app owns every number; a model only picks and phrases.
public struct Fact: Codable, Hashable, Sendable, Identifiable {
    public let id: String
    public let text: String

    public init(_ id: String, _ text: String) {
        self.id = id
        self.text = text
    }
}

public struct DailyContext: Sendable {
    public let date: String
    public let facts: [Fact]
    /// One short row per day, oldest first.
    public let days: [String]

    /// Plain lines, because the keys and quotes of JSON cost tokens.
    public func rendered(includeDays: Bool = false) -> String {
        var lines = ["DATE \(date)", "FACTS"] + facts.map { "\($0.id): \($0.text)" }
        if includeDays, !days.isEmpty {
            lines.append("DAYS (date recovery hrv_ms resting_hr slept load)")
            lines += days
        }
        return lines.joined(separator: "\n")
    }
}

/// How much each factor moved the score, in points. This answers "why is my
/// recovery low" exactly and without any model.
public enum RecoveryExplainer {
    /// Largest loss first.
    public static func points(_ result: RecoveryResult) -> [(component: RecoveryComponent, points: Double)] {
        result.components.map { ($0, $0.pull * 100) }.sorted { $0.1 < $1.1 }
    }

    /// Points the engine takes off outside the weighted sum, for low blood oxygen
    /// or high skin temperature. Zero on most nights.
    public static func extraLoss(_ result: RecoveryResult) -> Int {
        let sum = result.components.reduce(0) { $0 + $1.score * $1.weight } * 100
        let loss = Int((sum - Double(result.score)).rounded())
        return loss >= 2 ? loss : 0
    }
}

public enum DailyContextBuilder {
    /// - Parameter history: earlier days, oldest first; the last seven become rows.
    public static func build(
        _ day: DaySummary, history: [DaySummary] = [],
        journal: Set<JournalFactor> = [], effects: [FactorEffect] = []
    ) -> DailyContext {
        var facts: [Fact] = []
        func add(_ id: String, _ text: String) { facts.append(Fact(id, text)) }

        if let r = day.recovery {
            var text = "\(r.score) of 100, \(r.zone.rawValue)"
            if let y = history.last?.recovery?.score { text += ", yesterday \(y)" }
            if r.isCalibrating { text += ", still learning what is normal, \(r.nightsOfData) nights so far" }
            add("recovery", text)

            for (c, points) in RecoveryExplainer.points(r) where !r.isCalibrating {
                guard let normal = c.normal, let vital = vital(for: c.factor) else { continue }
                let digits = vital.fractionDigits
                var line = "\(number(c.value, digits)) \(vital.unit), normal \(number(normal, digits)) \(vital.unit)"
                let p = Int(points.rounded())
                if p <= -2 { line += ", lowers recovery by \(-p) points" }
                if p >= 2 { line += ", raises recovery by \(p) points" }
                add(vital.rawValue, line)
            }
            let extra = RecoveryExplainer.extraLoss(r)
            if extra > 0 { add("otherVitals", "blood oxygen or skin temperature lowers recovery by \(extra) points") }
        }
        if let s = day.sleep, s.hasData {
            add("sleep", "\(BriefEngine.duration(s.sleptMinutes)) of \(BriefEngine.duration(s.needMinutes)) needed, \(number(s.score, 0)) %")
            if s.debtMinutes >= 60 { add("sleepDebt", BriefEngine.duration(s.debtMinutes)) }
            if let c = s.consistency, c < 60 { add("bedtime", "less regular than usual, \(number(c, 0)) of 100") }
        }
        if day.balance.state != .unknown {
            let b = day.balance
            add("load", "\(number(b.load, 0)) so far, range for today \(number(b.targetLow, 0)) to \(number(b.targetHigh, 0)), state \(b.state.rawValue)")
            if let ratio = b.weekRatio, ratio > 1.15 {
                add("loadTrend", "last 7 days \(Int(((ratio - 1) * 100).rounded())) % above the last 28 days")
            }
        }
        for vital in day.flagged where vital != .hrv && vital != .restingHR {
            guard let v = day.vital(vital), let value = v.value, let low = v.low, let high = v.high else { continue }
            let d = vital.fractionDigits
            // Replaces the plain line, but keeps what it did to the score.
            let old = facts.first { $0.id == vital.rawValue }?.text ?? ""
            let effect = old.range(of: ", lowers recovery").map { String(old[$0.lowerBound...]) } ?? ""
            facts.removeAll { $0.id == vital.rawValue }
            add(vital.rawValue, "\(number(value, d)) \(vital.unit), outside the usual \(number(low, d)) to \(number(high, d))\(effect)")
        }
        if !journal.isEmpty {
            add("journal", journal.map(\.words).sorted().joined(separator: ", "))
            if let e = effects.first(where: { journal.contains($0.factor) && abs($0.delta) >= 3 }) {
                let p = Int(e.delta.rounded())
                add("journalEffect", "after \(e.factor.words) recovery was \(abs(p)) points \(p < 0 ? "lower" : "higher") on average, \(e.daysWith) days logged")
            }
        }
        return DailyContext(date: day.date, facts: facts, days: (history.suffix(6) + [day]).map(row))
    }

    static func row(_ day: DaySummary) -> String {
        func text(_ value: Double?) -> String { value.map { number($0, 0) } ?? "-" }
        let slept = day.sleep.flatMap { $0.hasData ? BriefEngine.duration($0.sleptMinutes).replacingOccurrences(of: " ", with: "") : nil }
        return [
            String(day.date.suffix(5)), day.recovery.map { String($0.score) } ?? "-",
            text(day.record.hrv), text(day.record.restingHR), slept ?? "-", number(day.load.score, 0),
        ].joined(separator: " ")
    }

    static func vital(for factor: RecoveryFactor) -> Vital? {
        switch factor {
        case .hrv: return .hrv
        case .restingHR: return .restingHR
        case .respiratoryRate: return .respiratoryRate
        case .sleep: return nil // Covered by the sleep fact.
        }
    }

    static func number(_ value: Double, _ digits: Int) -> String {
        String(format: "%.\(digits)f", locale: Locale(identifier: "en_US_POSIX"), value)
    }
}

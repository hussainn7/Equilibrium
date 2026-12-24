import Foundation

/// Three broad states shared by all scores.
public enum Zone: String, Codable, Sendable, CaseIterable {
    case low, medium, high

    public init(score: Double) {
        self = score >= 65 ? .high : (score >= 45 ? .medium : .low)
    }
}

public enum RecoveryFactor: String, Codable, CaseIterable, Sendable {
    case hrv, restingHR, sleep, respiratoryRate

    public var weight: Double {
        switch self {
        case .hrv: return 0.40
        case .restingHR: return 0.25
        case .sleep: return 0.25
        case .respiratoryRate: return 0.10
        }
    }
}

public struct RecoveryComponent: Sendable, Hashable, Identifiable {
    public let factor: RecoveryFactor
    /// 0–1, where 0.5 is a normal day for you.
    public let score: Double
    /// Share of the final score after missing metrics are left out.
    public let weight: Double
    public let value: Double
    /// Your normal, in the same unit as `value`.
    public let normal: Double?

    public var id: RecoveryFactor { factor }

    /// How far this factor moves the score away from an ordinary day, up or down.
    public var pull: Double {
        let ordinary = factor == .sleep || factor == .respiratoryRate ? 0.85 : 0.5
        return (score - ordinary) * weight
    }
}

public struct RecoveryResult: Sendable, Hashable {
    public let date: String
    /// 1–99.
    public let score: Int
    public let components: [RecoveryComponent]
    /// True until there are enough nights to know what is normal for you.
    public let isCalibrating: Bool
    /// Nights measured so far, this one included.
    public let nightsOfData: Int

    public var zone: Zone { Zone(score: Double(score)) }
    /// Without HRV the score leans on resting heart rate and sleep, and says so.
    public var usesHRV: Bool { components.contains { $0.factor == .hrv } }
}

/// Recovery compares last night with your own last 30 nights. HRV is compared on a
/// log scale because its distribution is skewed.
public enum RecoveryEngine {
    public static let historyLength = 30

    public static func compute(
        today: DayRecord,
        history: [DayRecord],
        sleepScore: Double?
    ) -> RecoveryResult? {
        guard today.hrv != nil || today.restingHR != nil else { return nil }

        func earlier(_ value: (DayRecord) -> Double?) -> [Double] {
            Array(history.compactMap(value).suffix(historyLength))
        }
        let earlierHRV = earlier { record in
            guard record.hrvKind == today.hrvKind, let hrv = record.hrv, hrv > 0 else { return nil }
            return log(hrv)
        }
        let earlierRHR = earlier(\.restingHR)
        let hrvBaseline = Stats.baseline(earlierHRV)
        let rhrBaseline = Stats.baseline(earlierRHR)
        let respBaseline = Stats.baseline(earlier(\.respiratoryRate))
        let tempBaseline = Stats.baseline(earlier(\.skinTemp))

        var raw: [(factor: RecoveryFactor, score: Double, value: Double, normal: Double?)] = []

        if let hrv = today.hrv, hrv > 0 {
            let score = hrvBaseline.map { Stats.logistic($0.z(log(hrv), minSD: 0.05) * 1.1) } ?? 0.5
            raw.append((.hrv, score, hrv, hrvBaseline.map { exp($0.mean) }))
        }
        if let rhr = today.restingHR {
            let score = rhrBaseline.map { Stats.logistic(-$0.z(rhr, minSD: 1) * 1.1) } ?? 0.5
            raw.append((.restingHR, score, rhr, rhrBaseline?.mean))
        }
        if let sleepScore {
            raw.append((.sleep, Stats.clamp(sleepScore / 100, 0.1, 1), sleepScore, nil))
        }
        if let resp = today.respiratoryRate {
            // Only faster breathing than usual is a warning sign.
            let score = respBaseline.map {
                Stats.clamp(0.85 - max(0, $0.z(resp, minSD: 0.25) - 0.3) * 0.2, 0.2, 0.85)
            } ?? 0.65
            raw.append((.respiratoryRate, score, resp, respBaseline?.mean))
        }

        let totalWeight = raw.reduce(0) { $0 + $1.factor.weight }
        guard totalWeight > 0 else { return nil }

        let components = raw.map {
            RecoveryComponent(
                factor: $0.factor, score: $0.score, weight: $0.factor.weight / totalWeight,
                value: $0.value, normal: $0.normal
            )
        }
        var score = components.reduce(0) { $0 + $1.score * $1.weight } * 100

        if let spo2 = today.spo2, spo2 < 92 { score -= 7 }
        if let temp = today.skinTemp, let tempBaseline, tempBaseline.isReliable,
           tempBaseline.z(temp, minSD: 0.2) > 2 {
            score -= 5
        }

        let earlierNights = max(earlierHRV.count, earlierRHR.count)
        return RecoveryResult(
            date: today.date,
            score: Int(Stats.clamp(score, 1, 99).rounded()),
            components: components,
            isCalibrating: earlierNights < Baseline.reliableCount,
            nightsOfData: earlierNights + 1
        )
    }
}

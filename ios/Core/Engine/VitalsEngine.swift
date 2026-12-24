import Foundation

public enum Vital: String, Codable, CaseIterable, Sendable, Identifiable {
    case hrv, restingHR, respiratoryRate, spo2, skinTemp

    public var id: String { rawValue }

    public var label: String {
        switch self {
        case .hrv: return "Heart rate variability"
        case .restingHR: return "Resting heart rate"
        case .respiratoryRate: return "Breathing rate"
        case .spo2: return "Blood oxygen"
        case .skinTemp: return "Skin temperature"
        }
    }

    public var shortLabel: String {
        switch self {
        case .hrv: return "HRV"
        case .restingHR: return "Resting HR"
        case .respiratoryRate: return "Breathing"
        case .spo2: return "Blood oxygen"
        case .skinTemp: return "Skin temp"
        }
    }

    public var unit: String {
        switch self {
        case .hrv: return "ms"
        case .restingHR: return "bpm"
        case .respiratoryRate: return "rpm"
        case .spo2: return "%"
        case .skinTemp: return "°C"
        }
    }

    public func value(in record: DayRecord) -> Double? {
        switch self {
        case .hrv: return record.hrv
        case .restingHR: return record.restingHR
        case .respiratoryRate: return record.respiratoryRate
        case .spo2: return record.spo2
        case .skinTemp: return record.skinTemp
        }
    }

    /// Shown as a difference from normal, because the plain number means nothing to people.
    public var isRelative: Bool { self == .skinTemp }

    public var fractionDigits: Int {
        switch self {
        case .hrv, .restingHR, .spo2: return 0
        case .respiratoryRate, .skinTemp: return 1
        }
    }

    /// Smallest half range, so a very steady history does not turn noise into alarms.
    var minimumHalfRange: Double {
        switch self {
        case .hrv: return 8
        case .restingHR: return 3
        case .respiratoryRate: return 0.8
        case .spo2: return 1.5
        case .skinTemp: return 0.5
        }
    }
}

public enum VitalState: String, Codable, Sendable {
    case normal, high, low, calibrating, missing

    public var isOutOfRange: Bool { self == .high || self == .low }
}

public struct VitalReading: Sendable, Hashable, Identifiable {
    public let vital: Vital
    public let value: Double?
    public let state: VitalState
    /// Your usual range; nil while calibrating.
    public let low: Double?
    public let high: Double?
    public let normal: Double?

    public var id: Vital { vital }
}

/// Checks each overnight vital against your usual range (mean ± 1.65 SD over 30 nights).
public enum VitalsEngine {
    public static func evaluate(today: DayRecord, history: [DayRecord]) -> [VitalReading] {
        Vital.allCases.map { vital in
            let comparable = vital == .hrv ? history.filter { $0.hrvKind == today.hrvKind } : history
            let baseline = Stats.baseline(Array(comparable.compactMap(vital.value).suffix(30)))
            let value = vital.value(in: today)
            guard let baseline, baseline.isReliable else {
                return VitalReading(
                    vital: vital, value: value, state: value == nil ? .missing : .calibrating,
                    low: nil, high: nil, normal: baseline?.mean
                )
            }
            let half = max(1.65 * baseline.sd, vital.minimumHalfRange)
            var low = baseline.mean - half
            var high = baseline.mean + half
            if vital == .spo2 {
                low = max(90, low)
                high = 100
            }
            // Compared as they are shown: 15.2 is inside a range of 13.6–15.2.
            func shown(_ value: Double) -> Double {
                (vital.isRelative ? value - baseline.mean : value).rounded(toPlaces: vital.fractionDigits)
            }
            let state: VitalState
            if let value = value.map(shown) {
                state = value < shown(low) ? .low : (value > shown(high) ? .high : .normal)
            } else {
                state = .missing
            }
            return VitalReading(vital: vital, value: value, state: state, low: low, high: high, normal: baseline.mean)
        }
    }

    /// Vitals worth a heads-up: two or more out of range today, or the same one
    /// two days in a row. A high HRV is good news and never counts.
    public static func flagged(today: [VitalReading], yesterday: [VitalReading]) -> [Vital] {
        func outOfRange(_ readings: [VitalReading]) -> [Vital] {
            readings.filter { $0.state.isOutOfRange && !($0.vital == .hrv && $0.state == .high) }.map(\.vital)
        }
        let now = outOfRange(today)
        if now.count >= 2 { return now }
        let before = Set(outOfRange(yesterday))
        return now.filter(before.contains)
    }
}

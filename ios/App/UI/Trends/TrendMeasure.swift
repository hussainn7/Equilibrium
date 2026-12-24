import Foundation

enum TrendPeriod: String, CaseIterable, Identifiable {
    case week, month, year

    var id: String { rawValue }

    var label: String {
        switch self {
        case .week: return "Week"
        case .month: return "Month"
        case .year: return "Year"
        }
    }

    /// Days the sentences look at.
    var length: Int {
        switch self {
        case .week: return 7
        case .month: return 30
        case .year: return 364
        }
    }
}

/// One value that can be drawn over time.
enum TrendMeasure: String, CaseIterable, Identifiable {
    case recovery, load, sleep, restingHR, hrv

    var id: String { rawValue }

    var name: String {
        switch self {
        case .recovery: return "Recovery"
        case .load: return "Load"
        case .sleep: return "Sleep"
        case .restingHR: return "Resting heart rate"
        case .hrv: return "HRV"
        }
    }

    /// For the middle of a sentence.
    var word: String { self == .hrv ? name : name.lowercased() }

    var isScore: Bool { self == .recovery || self == .load }

    func value(_ day: TrendDay) -> Double? {
        switch self {
        case .recovery: return day.recovery
        case .load: return day.load
        case .sleep: return day.slept
        case .restingHR: return day.restingHR
        case .hrv: return day.hrv
        }
    }

    /// With its unit: "64", "7 h 12", "53 bpm".
    func text(_ value: Double) -> String {
        switch self {
        case .recovery, .load: return Say.whole(value)
        case .sleep: return value.shortDuration
        case .restingHR: return "\(Say.whole(value)) bpm"
        case .hrv: return "\(Say.whole(value)) ms"
        }
    }
}

enum TrendMetric: String, CaseIterable, Identifiable {
    case balance, recovery, load, sleep, heartRate

    var id: String { rawValue }

    var label: String {
        switch self {
        case .balance: return "Balance"
        case .recovery: return "Recovery"
        case .load: return "Load"
        case .sleep: return "Sleep"
        case .heartRate: return "Heart rate"
        }
    }

    /// The value a comparison looks at.
    var measure: TrendMeasure {
        switch self {
        case .balance, .load: return .load
        case .recovery: return .recovery
        case .sleep: return .sleep
        case .heartRate: return .restingHR
        }
    }

    /// What "Compare with" offers: nothing already on the page, and neither HRV nor resting
    /// heart rate next to recovery, because recovery is mostly made of them.
    var comparisons: [TrendMeasure] {
        switch self {
        case .balance: return [.sleep, .restingHR, .hrv]
        case .recovery: return [.sleep, .load]
        case .load: return [.recovery, .sleep, .restingHR, .hrv]
        case .sleep: return [.recovery, .load, .restingHR, .hrv]
        case .heartRate: return [.load, .sleep]
        }
    }
}

import Foundation

/// One day, or the average of one week, reduced to what trends are made of.
struct TrendDay: Hashable {
    /// For a week, its first day.
    let day: String
    var recovery: Double?
    var load: Double?
    /// The range of load that suited the day.
    var range: ClosedRange<Double>?
    var slept: Double?
    var need: Double?
    var hours: ClockHours?
    var hrv: Double?
    var restingHR: Double?
    var steps: Double?
    var meters: Double?
    var vo2Max: Double?

    init(day: String) { self.day = day }

    init(_ summary: DaySummary, hrvKind: HRVKind?) {
        day = summary.date
        recovery = summary.settledRecovery
        load = summary.measuredLoad
        range = summary.range
        slept = summary.slept
        need = slept == nil ? nil : summary.sleep?.needMinutes
        hours = summary.clockHours
        // Two ways of measuring HRV give different numbers, so only the current one counts.
        hrv = summary.record.hrvKind == hrvKind ? summary.record.hrv : nil
        restingHR = summary.record.restingHR
        steps = summary.record.steps.map(Double.init)
        meters = summary.record.distanceMeters
        vo2Max = summary.record.vo2Max
    }

    var isEmpty: Bool { recovery == nil && load == nil && slept == nil && hrv == nil && restingHR == nil }
    var isOver: Bool { load.flatMap { load in range.map { load > $0.upperBound } } ?? false }
}

/// Up to a year of days without holes in the calendar, oldest first and ending today.
struct TrendHistory: Hashable {
    let today: String
    let days: [TrendDay]
    /// The load of an ordinary day.
    let typicalLoad: Double?

    init(summaries: [String: DaySummary], today: String) {
        self.today = today
        typicalLoad = summaries[today]?.balance.typicalLoad
        let kind = summaries.values.filter { $0.record.hrv != nil }.max { $0.date < $1.date }?.record.hrvKind
        let known = summaries.keys.filter { $0 <= today }.min() ?? today
        days = DayKey.keys(from: max(known, DayKey.addDays(today, -363)), to: today).map { key in
            summaries[key].map { TrendDay($0, hrvKind: kind) } ?? TrendDay(day: key)
        }
    }

    /// Exactly `count` days ending today. Days before the first one are empty.
    func last(_ count: Int) -> [TrendDay] {
        guard days.count < count else { return Array(days.suffix(count)) }
        let missing = DayKey.last(count, endingAt: today).prefix(count - days.count)
        return missing.map { TrendDay(day: $0) } + days
    }

    /// The `count` days before the last `skipped`.
    func before(_ skipped: Int, _ count: Int) -> [TrendDay] { Array(days.dropLast(skipped).suffix(count)) }

    /// True until there is one day with anything to draw.
    var isEmpty: Bool { days.allSatisfy(\.isEmpty) }

    /// Your usual for a value: the 30 days before today.
    func usual(_ value: (TrendDay) -> Double?) -> Usual? { Usual(before(1, 30).compactMap(value)) }

    /// Averages of seven days each, the last one ending today. At least a quarter of a year,
    /// at most all of it, and no empty stretch before the first data beyond that.
    var weeks: [TrendDay] {
        let count = min(52, max(13, (days.count + 6) / 7))
        var all = last(count * 7)
        // Today isn't finished, so it would pull this week down.
        if let end = all.indices.last {
            if !all[end].isOver { all[end].load = nil }
            all[end].steps = nil
            all[end].meters = nil
        }
        return (0..<count).map { Self.average(Array(all[$0 * 7..<$0 * 7 + 7])) }
    }

    /// A week needs three values to stand for itself.
    static func average(_ week: [TrendDay]) -> TrendDay {
        var result = TrendDay(day: week.first?.day ?? "")
        func mean(_ value: (TrendDay) -> Double?) -> Double? {
            let values = week.compactMap(value)
            return values.count >= 3 ? Stats.mean(values) : nil
        }
        result.recovery = mean(\.recovery)
        result.load = mean(\.load)
        if let low = mean({ $0.range?.lowerBound }), let high = mean({ $0.range?.upperBound }) { result.range = low...high }
        result.slept = mean(\.slept)
        result.need = mean(\.need)
        if let bed = mean({ $0.hours?.bed }), let wake = mean({ $0.hours?.wake }) { result.hours = ClockHours(bed: bed, wake: wake) }
        result.hrv = mean(\.hrv)
        result.restingHR = mean(\.restingHR)
        result.steps = mean(\.steps)
        result.meters = mean(\.meters)
        // Fitness only gets a new value now and then.
        let fitness = week.compactMap(\.vo2Max)
        if !fitness.isEmpty { result.vo2Max = Stats.mean(fitness) }
        return result
    }
}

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

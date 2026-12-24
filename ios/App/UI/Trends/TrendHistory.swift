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

    /// The load against its range, compared as both are shown. Nil when either is missing.
    var state: BalanceState? {
        guard let load = load?.rounded(), let range else { return nil }
        return load > range.upperBound.rounded() ? .over : (load < range.lowerBound.rounded() ? .room : .balanced)
    }

    var isOver: Bool { state == .over }
}

/// Up to a year of days without holes in the calendar, oldest first and ending today.
struct TrendHistory: Hashable {
    let today: String
    let days: [TrendDay]
    /// The load of an ordinary day.
    let typicalLoad: Double?
    private let usualVitals: [TrendMeasure: Usual]

    init(summaries: [String: DaySummary], today: String) {
        self.today = today
        typicalLoad = summaries[today]?.balance.typicalLoad
        let kind = summaries.values.filter { $0.record.hrv != nil }.max { $0.date < $1.date }?.record.hrvKind
        let known = summaries.keys.filter { $0 <= today }.min() ?? today
        days = DayKey.keys(from: max(known, DayKey.addDays(today, -363)), to: today).map { key in
            summaries[key].map { TrendDay($0, hrvKind: kind) } ?? TrendDay(day: key)
        }
        // From the last night that has one, because today may not be measured yet.
        let week = DayKey.last(7, endingAt: today).reversed().compactMap { summaries[$0] }
        func usual(_ vital: Vital) -> Usual? { week.lazy.compactMap { $0.vital(vital).flatMap(Usual.init) }.first }
        usualVitals = [.hrv: usual(.hrv), .restingHR: usual(.restingHR)].compactMapValues { $0 }
    }

    /// Exactly `count` days ending today. Days before the first one are empty.
    func last(_ count: Int) -> [TrendDay] {
        guard days.count < count else { return Array(days.suffix(count)) }
        let missing = DayKey.last(count, endingAt: today).prefix(count - days.count)
        return missing.map { TrendDay(day: $0) } + days
    }

    /// The `count` days before the last `skipped`.
    func before(_ skipped: Int, _ count: Int) -> [TrendDay] { Array(days.dropLast(skipped).suffix(count)) }

    /// Your usual for a value: the 30 days before today.
    func usual(_ measure: TrendMeasure) -> Usual? {
        measure == .hrv || measure == .restingHR ? usualVitals[measure] : Usual(before(1, 30).compactMap(measure.value))
    }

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

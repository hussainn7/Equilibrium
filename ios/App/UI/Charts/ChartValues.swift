import Foundation

/// The values charts and sentences are made of. nil means "not known", never zero.
extension DaySummary {
    /// Recovery once there is enough to compare with. First estimates stay out of charts.
    var settledRecovery: Double? {
        recovery.flatMap { $0.isCalibrating ? nil : Double($0.score) }
    }

    /// A day without any activity data has no load, which is not the same as a rest day.
    var measuredLoad: Double? {
        let measured = !record.hrSamples.isEmpty || record.steps != nil || !record.workouts.isEmpty
        return measured || load.score > 0 ? load.score : nil
    }

    /// The range of load that suited this day, once the app knows what is usual.
    var range: ClosedRange<Double>? {
        guard balance.state != .unknown, recovery?.isCalibrating == false else { return nil }
        return balance.target
    }

    /// Minutes asleep, naps included.
    var slept: Double? { sleep.flatMap { $0.hasData ? $0.sleptMinutes : nil } }

    var clockHours: ClockHours? {
        guard let sleep, sleep.hasData, let bed = sleep.bedTime, let wake = sleep.wakeTime else { return nil }
        return ClockHours(day: date, bed: bed, wake: wake)
    }
}

/// Your usual for one value: the average, and where most days fell.
struct Usual: Hashable {
    let average: Double
    /// nil until there is a week of values.
    let range: ClosedRange<Double>?

    init?(_ values: [Double]) {
        guard values.count >= Baseline.reliableCount else { return nil }
        average = Stats.mean(values)
        range = Stats.usualRange(values)
    }

    /// The range a vital is checked against, so it means the same on every screen.
    init?(_ reading: VitalReading) {
        guard let normal = reading.normal, let low = reading.low, let high = reading.high else { return nil }
        average = normal
        range = low...high
    }
}

/// Numbers and names the way the app writes them.
enum Say {
    static func whole(_ value: Double) -> String { "\(Int(value.rounded()))" }

    /// For the axis of a sleep chart: "0", "4 h", "8 h".
    static func hourLabel(_ minutes: Double) -> String { minutes == 0 ? "0" : "\(Int((minutes / 60).rounded())) h" }

    /// To the nearest five minutes, for differences that aren't exact anyway.
    static func about(_ minutes: Double) -> String { duration(max(5, (minutes / 5).rounded() * 5)) }

    /// "1 h 25 min", kept on one line inside a sentence.
    static func duration(_ minutes: Double) -> String {
        BriefEngine.duration(minutes).replacingOccurrences(of: " ", with: "\u{A0}")
    }

    static func number(_ value: Double, digits: Int) -> String {
        // Avoids "-0.0".
        let clean = abs(value) < pow(10, -Double(digits)) / 2 ? 0 : value
        return clean.formatted(.number.precision(.fractionLength(digits)))
    }

    static func signed(_ value: Double, digits: Int) -> String {
        let isZero = abs(value) < pow(10, -Double(digits)) / 2
        return isZero ? number(0, digits: digits) : (value > 0 ? "+" : "−") + number(abs(value), digits: digits)
    }

    static func source(_ source: DataSource) -> String {
        switch source {
        case .google: return "Measured by your Fitbit band."
        case .appleHealth: return "Read from Apple Health."
        case .demo: return "This is example data, not yours."
        case .none: return "Saved on this phone."
        }
    }
}

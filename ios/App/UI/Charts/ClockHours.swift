import Foundation

/// When a night began and ended, in minutes on the clock from the midnight before waking
/// up: 23:12 is −48 and 07:04 is 424. Read off the wall clock, so nights stay in line
/// across midnight and when the clocks change.
struct ClockHours: Hashable {
    var bed: Double
    var wake: Double

    init(bed: Double, wake: Double) {
        self.bed = bed
        self.wake = wake
    }

    init(day: String, bed: Date, wake: Date, calendar: Calendar = .current) {
        self.bed = Self.minutes(bed, from: day, calendar)
        self.wake = Self.minutes(wake, from: day, calendar)
    }

    private static func minutes(_ date: Date, from day: String, _ calendar: Calendar) -> Double {
        let clock = calendar.dateComponents([.hour, .minute], from: date)
        let days = DayKey.distance(from: day, to: DayKey.string(from: date)) ?? 0
        return Double(days * 1440 + (clock.hour ?? 0) * 60 + (clock.minute ?? 0))
    }

    /// "23:12" or "11:12 PM", as the phone shows times.
    static func time(_ minutes: Double) -> String {
        date(minutes).map { $0.formatted(date: .omitted, time: .shortened) } ?? ""
    }

    /// Shorter, for an axis: "23:00" or "11 PM".
    static func axis(_ minutes: Double) -> String {
        guard let date = date(minutes) else { return "" }
        return usesTwelveHours ? date.formatted(.dateTime.hour()) : date.formatted(date: .omitted, time: .shortened)
    }

    static var usesTwelveHours: Bool {
        DateFormatter.dateFormat(fromTemplate: "j", options: 0, locale: .current)?.contains("a") ?? false
    }

    /// Any day without a time change will do, only the clock is shown.
    private static func date(_ minutes: Double) -> Date? {
        let clock = Int(minutes.rounded()) % 1440, positive = (clock + 1440) % 1440
        return Calendar.current.date(from: DateComponents(year: 2001, month: 1, day: 15, hour: positive / 60, minute: positive % 60))
    }
}

/// The hours someone usually goes to bed and gets up.
struct UsualHours: Hashable {
    let bed: ClosedRange<Double>
    let wake: ClosedRange<Double>
    let averageBed: Double
    let averageWake: Double

    /// Needs a week of nights.
    init?(_ nights: [ClockHours]) {
        guard let bed = Stats.usualRange(nights.map(\.bed)), let wake = Stats.usualRange(nights.map(\.wake)) else { return nil }
        self.bed = bed
        self.wake = wake
        averageBed = Stats.mean(nights.map(\.bed))
        averageWake = Stats.mean(nights.map(\.wake))
    }
}

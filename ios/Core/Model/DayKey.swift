import Foundation

/// Calendar days are identified by a "yyyy-MM-dd" string everywhere in the app.
/// Strings sort chronologically, survive JSON, and never drift with time zones.
public enum DayKey {
    /// Days are counted in UTC, where each has 24 hours. In Chile or Egypt, a clock change
    /// skips midnight, and counting from one midnight to the next would lose a day.
    private static let utc: DateFormatter = {
        let f = DateFormatter()
        f.locale = Locale(identifier: "en_US_POSIX")
        f.calendar = Calendar(identifier: .gregorian)
        f.dateFormat = "yyyy-MM-dd"
        f.timeZone = .gmt
        return f
    }()

    /// Days since 1970.
    private static func number(_ key: String) -> Int? {
        utc.date(from: key).map { Int($0.timeIntervalSince1970 / 86_400) }
    }

    private static func key(_ number: Int) -> String {
        utc.string(from: Date(timeIntervalSince1970: Double(number) * 86_400))
    }

    /// The day it is there at that moment. The zone is looked up each time, because the
    /// app may stay open during a flight.
    public static func string(from date: Date, in zone: TimeZone) -> String {
        utc.string(from: date.addingTimeInterval(TimeInterval(zone.secondsFromGMT(for: date))))
    }

    public static func string(from date: Date) -> String {
        string(from: date, in: .current)
    }

    /// The first moment of the day here, which is midnight almost everywhere.
    public static func date(from key: String) -> Date? {
        guard let start = utc.date(from: key) else { return nil }
        let zone = TimeZone.current
        let noon = start.addingTimeInterval(43_200)
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = zone
        return calendar.startOfDay(for: noon.addingTimeInterval(-TimeInterval(zone.secondsFromGMT(for: noon))))
    }

    public static func today() -> String {
        string(from: Date())
    }

    public static func addDays(_ key: String, _ n: Int) -> String {
        number(key).map { self.key($0 + n) } ?? key
    }

    /// Every day from `from` to `to`, both included, oldest first.
    public static func keys(from: String, to: String) -> [String] {
        guard let first = number(from), let last = number(to), first <= last else { return [] }
        return (first...last).map(key)
    }

    /// The last `count` days ending at `key`, oldest first.
    public static func last(_ count: Int, endingAt key: String) -> [String] {
        keys(from: addDays(key, -(count - 1)), to: key)
    }

    /// Whole days from `a` to `b`.
    public static func distance(from a: String, to b: String) -> Int? {
        guard let start = number(a), let end = number(b) else { return nil }
        return end - start
    }
}

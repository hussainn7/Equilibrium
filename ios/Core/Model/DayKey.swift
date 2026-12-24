import Foundation

/// Calendar days are identified by a "yyyy-MM-dd" string everywhere in the app.
/// Strings sort chronologically, survive JSON, and never drift with time zones.
public enum DayKey {
    private static let formatter: DateFormatter = {
        let f = DateFormatter()
        f.locale = Locale(identifier: "en_US_POSIX")
        f.calendar = Calendar(identifier: .gregorian)
        f.dateFormat = "yyyy-MM-dd"
        f.timeZone = .autoupdatingCurrent
        return f
    }()

    public static func string(from date: Date) -> String {
        formatter.string(from: date)
    }

    /// Local midnight at the start of the day.
    public static func date(from key: String) -> Date? {
        formatter.date(from: key)
    }

    public static func today() -> String {
        string(from: Date())
    }

    public static func addDays(_ key: String, _ n: Int) -> String {
        guard let date = date(from: key),
              let shifted = Calendar.current.date(byAdding: .day, value: n, to: date) else {
            return key
        }
        return string(from: shifted)
    }

    /// Every day from `from` to `to`, both included, oldest first.
    public static func keys(from: String, to: String) -> [String] {
        guard var current = date(from: from), let end = date(from: to), current <= end else { return [] }
        var result: [String] = []
        while current <= end {
            result.append(string(from: current))
            guard let next = Calendar.current.date(byAdding: .day, value: 1, to: current) else { break }
            current = next
        }
        return result
    }

    /// The last `count` days ending at `key`, oldest first.
    public static func last(_ count: Int, endingAt key: String) -> [String] {
        keys(from: addDays(key, -(count - 1)), to: key)
    }

    /// Whole days from `a` to `b`.
    public static func distance(from a: String, to b: String) -> Int? {
        guard let start = date(from: a), let end = date(from: b) else { return nil }
        return Calendar.current.dateComponents([.day], from: start, to: end).day
    }
}

import Foundation

/// The small file widgets read. The app writes it after every change; widgets never
/// touch the full history.
public struct Snapshot: Codable, Hashable, Sendable {
    public struct Point: Codable, Hashable, Sendable {
        public var date: String
        public var recovery: Int?
        public var load: Double?
        public var sleep: Double?

        public init(date: String, recovery: Int?, load: Double?, sleep: Double?) {
            self.date = date
            self.recovery = recovery
            self.load = load
            self.sleep = sleep
        }
    }

    public var date: String
    public var updatedAt: Date
    public var recovery: Int?
    public var load: Double
    public var targetLow: Double
    public var targetHigh: Double
    public var state: BalanceState
    public var sleepScore: Double?
    public var sleptMinutes: Double?
    public var needMinutes: Double?
    public var hrv: Double?
    public var restingHR: Double?
    public var steps: Int?
    public var headline: String
    /// The last seven days, oldest first.
    public var week: [Point]
    public var isDemo: Bool

    public static let fileName = "snapshot.json"

    public init?(summaries: [String: DaySummary], today: String, brief: Brief, isDemo: Bool, now: Date) {
        guard let day = summaries[today] else { return nil }
        date = today
        updatedAt = now
        recovery = day.recovery?.score
        load = day.load.score
        targetLow = day.balance.targetLow
        targetHigh = day.balance.targetHigh
        state = day.balance.state
        let night = day.sleep.flatMap { $0.hasData ? $0 : nil }
        sleepScore = night?.score
        sleptMinutes = night?.sleptMinutes
        needMinutes = night?.needMinutes
        hrv = day.record.hrv
        restingHR = day.record.restingHR
        steps = day.record.steps
        headline = brief.headline
        week = DayKey.last(7, endingAt: today).map { key in
            let d = summaries[key]
            return Point(
                date: key, recovery: d?.recovery?.score, load: d?.load.score,
                sleep: d?.sleep.flatMap { $0.hasData ? $0.score : nil }
            )
        }
        self.isDemo = isDemo
    }

    public static func read(from directory: URL) -> Snapshot? {
        (try? Data(contentsOf: directory.appendingPathComponent(fileName)))
            .flatMap { try? DayStore.decoder.decode(Snapshot.self, from: $0) }
    }

    public func write(to directory: URL) throws {
        var url = directory.appendingPathComponent(Self.fileName)
        try DayStore.encoder.encode(self).write(to: url, options: .atomic)
        var values = URLResourceValues()
        values.isExcludedFromBackup = true
        try? url.setResourceValues(values)
    }
}

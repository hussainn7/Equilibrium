import Foundation

/// The small file widgets read. The app writes it after every change; widgets never
/// touch the full history.
public struct Snapshot: Codable, Hashable, Sendable {
    public struct Point: Codable, Hashable, Sendable {
        public var date: String
        public var recovery: Int?
        public var load: Double?
        public var sleep: Double?
        /// That day's range; nil without a night.
        public var low: Double?
        public var high: Double?
        public var state: BalanceState

        init(date: String, day: DaySummary?) {
            self.date = date
            recovery = day?.recovery?.score
            load = day?.load.score
            sleep = day?.sleep.flatMap { $0.hasData ? $0.score : nil }
            state = day?.balance.state ?? .unknown
            low = state == .unknown ? nil : day?.balance.targetLow
            high = state == .unknown ? nil : day?.balance.targetHigh
        }
    }

    public var date: String
    public var updatedAt: Date
    public var recovery: Int?
    public var load: Double
    public var targetLow: Double
    public var targetHigh: Double
    public var typicalLoad: Double
    public var state: BalanceState
    public var sleepScore: Double?
    public var sleptMinutes: Double?
    public var needMinutes: Double?
    public var hrv: Double?
    public var restingHR: Double?
    public var steps: Int?
    public var headline: String
    /// Still learning: how many nights so far, out of `Baseline.reliableCount`.
    public var learningNight: Int?
    /// The main sleep, with its stages.
    public var night: Night?
    /// How much sleep to aim for tonight.
    public var nextNeedMinutes: Double?
    /// The last seven days, oldest first.
    public var week: [Point]
    public var isDemo: Bool
    /// The person prefers words to scores.
    public var hidesScores: Bool

    public static let fileName = "snapshot.json"

    public init?(summaries: [String: DaySummary], today: String, brief: Brief, isDemo: Bool, hidesScores: Bool = false, now: Date) {
        guard let day = summaries[today] else { return nil }
        date = today
        updatedAt = now
        recovery = day.recovery?.score
        load = day.load.score
        targetLow = day.balance.targetLow
        targetHigh = day.balance.targetHigh
        typicalLoad = day.balance.typicalLoad ?? BalanceEngine.defaultTypicalLoad
        state = day.balance.state
        let night = day.sleep.flatMap { $0.hasData ? $0 : nil }
        sleepScore = night?.score
        sleptMinutes = night?.sleptMinutes
        needMinutes = night?.needMinutes
        hrv = day.record.hrv
        restingHR = day.record.restingHR
        steps = day.record.steps
        headline = brief.headline
        learningNight = day.recovery.flatMap { $0.isCalibrating ? max(1, $0.nightsOfData) : nil }
        self.night = night == nil ? nil : day.record.mainSleep.map { Night($0) }
        nextNeedMinutes = day.sleep?.nextNeedMinutes
        week = DayKey.last(7, endingAt: today).map { Point(date: $0, day: summaries[$0]) }
        self.isDemo = isDemo
        self.hidesScores = hidesScores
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

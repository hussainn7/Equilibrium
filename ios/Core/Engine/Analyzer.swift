import Foundation

public struct AnalysisConfig: Sendable, Hashable {
    public var load: LoadConfig
    public var sleep: SleepConfig

    public init(load: LoadConfig = LoadConfig(), sleep: SleepConfig = SleepConfig()) {
        self.load = load
        self.sleep = sleep
    }
}

/// Everything the app shows about one day.
public struct DaySummary: Sendable, Hashable, Identifiable {
    public let date: String
    public let record: DayRecord
    public let recovery: RecoveryResult?
    public let sleep: SleepResult?
    public let load: LoadResult
    public let balance: BalanceResult
    public let vitals: [VitalReading]
    /// Vitals worth a heads-up.
    public let flagged: [Vital]

    public var id: String { date }

    /// True once last night has arrived.
    public var hasNight: Bool { recovery != nil || (sleep?.hasData ?? false) }

    public func vital(_ vital: Vital) -> VitalReading? { vitals.first { $0.vital == vital } }
}

/// Turns raw days into scores. Pure: the same input always gives the same output,
/// on iOS and on Android.
public enum Analyzer {
    static let historyDays = 60

    public static func run(
        _ days: [String: DayRecord],
        config: AnalysisConfig = AnalysisConfig(),
        calendar: Calendar = .current
    ) -> [String: DaySummary] {
        let loads = days.mapValues { LoadEngine.day($0, config: config.load) }
        let scores = loads.mapValues(\.score)
        let sleep = SleepEngine.analyze(days: days, config: config.sleep, calendar: calendar)

        let keys = days.keys.sorted()
        let records = keys.map { days[$0]! }
        var result: [String: DaySummary] = [:]
        var yesterday: [VitalReading] = []

        for (index, key) in keys.enumerated() {
            var record = records[index]
            for i in record.workouts.indices {
                record.workouts[i].load = LoadEngine.workout(record.workouts[i], in: record, config: config.load)
            }
            let history = Array(records[max(0, index - historyDays)..<index])
            let night = sleep[key]
            let recovery = RecoveryEngine.compute(
                today: record, history: history,
                sleepScore: night.flatMap { $0.hasData ? $0.score : nil }
            )
            let load = loads[key] ?? .zero
            let vitals = VitalsEngine.evaluate(today: record, history: history)
            let previousIsYesterday = index > 0 && keys[index - 1] == DayKey.addDays(key, -1)

            result[key] = DaySummary(
                date: key, record: record, recovery: recovery, sleep: night, load: load,
                balance: BalanceEngine.compute(
                    recovery: recovery?.score, load: load.score,
                    previousLoads: keys[max(0, index - 28)..<index].compactMap { scores[$0] }
                ),
                vitals: vitals,
                flagged: VitalsEngine.flagged(today: vitals, yesterday: previousIsYesterday ? yesterday : [])
            )
            yesterday = vitals
        }
        return result
    }
}

import Foundation

public struct SleepConfig: Sendable, Hashable {
    /// Sleep need on an ordinary night, in minutes.
    public var baseNeedMinutes: Double
    /// How much of yesterday's debt is still felt today.
    public var debtDecay: Double
    /// Share of the debt added to tonight's need.
    public var debtRepayShare: Double
    public var maxDebtRepayMinutes: Double
    public var maxDebtMinutes: Double

    public init(
        baseNeedMinutes: Double = 456,
        debtDecay: Double = 0.85,
        debtRepayShare: Double = 0.2,
        maxDebtRepayMinutes: Double = 60,
        maxDebtMinutes: Double = 480
    ) {
        self.baseNeedMinutes = baseNeedMinutes
        self.debtDecay = debtDecay
        self.debtRepayShare = debtRepayShare
        self.maxDebtRepayMinutes = maxDebtRepayMinutes
        self.maxDebtMinutes = maxDebtMinutes
    }
}

public struct SleepResult: Sendable, Hashable {
    public let date: String
    public let sleptMinutes: Double
    public let napMinutes: Double
    public let needMinutes: Double
    /// Slept ÷ need, 0–100.
    public let score: Double
    /// Debt left after this night.
    public let debtMinutes: Double
    /// Need for the night that follows this day.
    public let nextNeedMinutes: Double
    /// How regular bed and wake times are compared with the four nights before, 0–100.
    public let consistency: Double?
    public let efficiency: Double?
    public let stageMinutes: [SleepStage: Double]
    public let bedTime: Date?
    public let wakeTime: Date?
    public let hasData: Bool

    /// Deep plus REM.
    public var restorativeMinutes: Double {
        (stageMinutes[.deep] ?? 0) + (stageMinutes[.rem] ?? 0)
    }
}

public enum SleepEngine {
    /// Walks through all days in order, because debt and regularity carry over.
    public static func analyze(
        days: [String: DayRecord],
        config: SleepConfig = SleepConfig(),
        calendar: Calendar = .current
    ) -> [String: SleepResult] {
        guard let first = days.keys.min(), let last = days.keys.max() else { return [:] }

        var result: [String: SleepResult] = [:]
        var debt = 0.0
        var recent: [(bed: Double, wake: Double)] = []

        for key in DayKey.keys(from: first, to: last) {
            let record = days[key]
            let main = record?.mainSleep
            let slept = record?.sleepSessions.reduce(0) { $0 + $1.minutesAsleep } ?? 0
            let hasData = main != nil && slept > 0

            let need = config.baseNeedMinutes + repayment(of: debt, config)

            // Debt counts against the usual need, not against the repayment on top.
            // Otherwise everyone drifts to the maximum, however well they sleep.
            if hasData {
                debt = Stats.clamp(debt * config.debtDecay + config.baseNeedMinutes - slept, 0, config.maxDebtMinutes)
            }

            var consistency: Double?
            if let main {
                let bed = minutesSinceNoon(main.start, calendar)
                let wake = minutesSinceNoon(main.end, calendar)
                if !recent.isEmpty {
                    let drift = Stats.mean(recent.map {
                        (circularDistance($0.bed, bed) + circularDistance($0.wake, wake)) / 2
                    })
                    consistency = Stats.clamp(100 - drift / 90 * 50, 0, 100)
                }
                recent.append((bed, wake))
                if recent.count > 4 { recent.removeFirst() }
            }

            result[key] = SleepResult(
                date: key,
                sleptMinutes: slept,
                napMinutes: max(0, slept - (main?.minutesAsleep ?? 0)),
                needMinutes: need,
                score: hasData ? min(100, slept / need * 100) : 0,
                debtMinutes: debt,
                nextNeedMinutes: config.baseNeedMinutes + repayment(of: debt, config),
                consistency: consistency,
                efficiency: main?.efficiency,
                stageMinutes: main?.stageMinutes ?? [:],
                bedTime: main?.start,
                wakeTime: main?.end,
                hasData: hasData
            )
        }
        return result
    }

    private static func repayment(of debt: Double, _ config: SleepConfig) -> Double {
        min(debt * config.debtRepayShare, config.maxDebtRepayMinutes)
    }

    /// Counting from noon keeps times around midnight next to each other.
    private static func minutesSinceNoon(_ date: Date, _ calendar: Calendar) -> Double {
        let parts = calendar.dateComponents([.hour, .minute], from: date)
        let minutes = Double((parts.hour ?? 0) * 60 + (parts.minute ?? 0))
        return (minutes + 720).truncatingRemainder(dividingBy: 1440)
    }

    private static func circularDistance(_ a: Double, _ b: Double) -> Double {
        let d = abs(a - b)
        return min(d, 1440 - d)
    }
}

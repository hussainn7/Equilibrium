import Foundation

/// Everything the Sleep screen says and shows about one night, worked out once.
struct SleepStory {
    struct Stage: Identifiable {
        let stage: SleepStage
        let minutes: Double
        let usual: Usual?

        var id: SleepStage { stage }
        var range: ClosedRange<Double>? { usual?.range.map { SleepStory.atLeast(10, $0) } }
    }

    let verdict: String
    let reason: String
    let slept: Double?
    let need: Double?
    let usualSleep: Usual?
    let session: SleepSession?
    /// Deepest first. Empty when the band only knew "asleep".
    let stages: [Stage]
    let naps: [SleepSession]
    let hours: ClockHours?
    let usualHours: UsualHours?
    let hoursNote: String?
    let days: [String]
    let nights: [ClockHours?]
    let owed: Double
    let nextNeed: Double?

    /// - Parameters:
    ///   - history: the 30 days before, oldest first.
    ///   - isToday: false when looking back.
    init(key: String, day: DaySummary?, history: [DaySummary], isToday: Bool) {
        let sleep = day?.sleep.flatMap { $0.hasData ? $0 : nil }
        let past = history.filter { $0.slept != nil }
        slept = sleep?.sleptMinutes
        need = sleep?.needMinutes
        usualSleep = Usual(past.compactMap(\.slept))
        session = sleep == nil ? nil : day?.record.mainSleep
        naps = sleep == nil ? [] : (day?.record.naps ?? []).sorted { $0.start < $1.start }
        hours = day?.clockHours
        let usualHours = UsualHours(past.compactMap(\.clockHours))
        self.usualHours = usualHours
        hoursNote = hours.flatMap { now in usualHours.map { Self.compare(now, $0) } }
        owed = day?.sleep?.debtMinutes ?? 0
        nextNeed = day?.sleep?.nextNeedMinutes

        let staged = past.compactMap(\.sleep?.stageMinutes).filter(Self.isStaged)
        let minutes = sleep?.stageMinutes ?? [:]
        stages = !Self.isStaged(minutes) ? [] : SleepStage.shown.reversed().map { stage in
            Stage(stage: stage, minutes: minutes[stage] ?? 0, usual: Usual(staged.map { $0[stage] ?? 0 }))
        }

        let byDay = Dictionary(uniqueKeysWithValues: (history + [day].compactMap { $0 }).map { ($0.date, $0) })
        days = DayKey.last(14, endingAt: key)
        nights = days.map { byDay[$0]?.clockHours }

        verdict = Self.verdict(slept: slept, need: need)
        reason = Self.reason(slept: slept, need: need, hours: hours, usual: usualHours, usualSleep: usualSleep, isToday: isToday)
    }

    private static func isStaged(_ minutes: [SleepStage: Double]) -> Bool { (minutes[.deep] ?? 0) + (minutes[.rem] ?? 0) > 0 }

    /// Same limits as `Words.sleep`, so Today and this screen never disagree.
    static func verdict(slept: Double?, need: Double?) -> String {
        guard let slept, let need else { return "No sleep recorded" }
        let short = need - slept
        return short < 20 ? "You slept enough" : (short < 60 ? "A little short" : "A short night")
    }

    static func reason(
        slept: Double?, need: Double?, hours: ClockHours?, usual: UsualHours?, usualSleep: Usual?, isToday: Bool
    ) -> String {
        guard let slept, let need else {
            return isToday ? "Last night shows up here once your band has synced." : "Your band didn’t record this night."
        }
        guard need - slept >= 20 else {
            guard let range = usualSleep?.range else { return "All the sleep you needed." }
            if slept > range.upperBound { return "Longer than most of your nights." }
            return slept < range.lowerBound ? "Shorter than most of your nights, and still enough." : "About as long as most of your nights."
        }
        let short = "\(BriefEngine.duration(need - slept)) less than you needed."
        guard let hours, let usual else { return short }
        if hours.bed > usual.bed.upperBound, hours.bed - usual.averageBed >= 20 {
            return short + " You went to bed \(Say.about(hours.bed - usual.averageBed)) later than usual."
        }
        if hours.wake < usual.wake.lowerBound, usual.averageWake - hours.wake >= 20 {
            return short + " You got up \(Say.about(usual.averageWake - hours.wake)) earlier than usual."
        }
        return short
    }

    /// Bed and wake time against your usual hours, in one sentence.
    static func compare(_ now: ClockHours, _ usual: UsualHours) -> String {
        /// nil inside the usual range, otherwise minutes later (or earlier, below zero).
        func shift(_ value: Double, _ range: ClosedRange<Double>, _ average: Double) -> Double? {
            // A few minutes past the edge are not worth a sentence.
            range.lowerBound - 10...range.upperBound + 10 ~= value ? nil : value - average
        }
        func words(_ shift: Double) -> String { "\(Say.about(abs(shift))) \(shift > 0 ? "later" : "earlier") than usual" }
        let bed = shift(now.bed, usual.bed, usual.averageBed), wake = shift(now.wake, usual.wake, usual.averageWake)
        switch (bed, wake) {
        case (nil, nil): return "Both inside your usual hours."
        case (let bed?, nil): return "You went to bed \(words(bed)) and got up at your usual time."
        case (nil, let wake?): return "You went to bed at your usual time and got up \(words(wake))."
        case (let bed?, let wake?):
            return (bed > 0) == (wake > 0)
                ? "You went to bed \(Say.about(abs(bed))) and got up \(words(wake))."
                : "You went to bed \(words(bed)) and got up \(words(wake))."
        }
    }

    /// Keeps a very steady history from turning into a range nobody can hit.
    static func atLeast(_ width: Double, _ range: ClosedRange<Double>) -> ClosedRange<Double> {
        let missing = width - (range.upperBound - range.lowerBound)
        return missing <= 0 ? range : range.lowerBound - missing / 2...range.upperBound + missing / 2
    }
}

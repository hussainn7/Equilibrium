import Foundation

/// xorshift64, so the demo looks the same on every run and on every platform.
public struct SeededRNG: RandomNumberGenerator, Sendable {
    private var state: UInt64

    public init(seed: UInt64) {
        state = seed == 0 ? 0x9E37_79B9_7F4A_7C15 : seed
    }

    public mutating func next() -> UInt64 {
        state ^= state << 13
        state ^= state >> 7
        state ^= state << 17
        return state
    }

    /// Uniform in [low, high). Written out so Kotlin can match it bit for bit.
    public mutating func double(_ low: Double, _ high: Double) -> Double {
        low + Double(next() >> 11) / Double(1 << 53) * (high - low)
    }

    public mutating func chance(_ p: Double) -> Bool { double(0, 1) < p }
}

/// Four months of a believable person: hard and easy days, late weekends, the odd
/// drink, and recovery that reacts to all of it. Nothing is generated past `now`.
public struct DemoData: Sendable {
    public var days: [String: DayRecord] = [:]
    public var journal: [String: JournalEntry] = [:]

    public static func generate(count: Int = 120, seed: UInt64 = 42, now: Date = Date(), calendar: Calendar = .current) -> DemoData {
        var rng = SeededRNG(seed: seed)
        var demo = DemoData()
        let today = DayKey.string(from: now)
        var yesterday = Day(intensity: 0.3, drank: false, stressed: false)

        for offset in stride(from: count - 1, through: 0, by: -1) {
            let key = DayKey.addDays(today, -offset)
            guard let midnight = DayKey.date(from: key) else { continue }
            let weekday = calendar.component(.weekday, from: midnight)
            let weekend = weekday == 1 || weekday == 7
            let day = Day(
                intensity: intensity(weekday, &rng),
                drank: rng.chance(weekday == 6 || weekday == 7 ? 0.45 : 0.05),
                stressed: rng.chance(weekend ? 0.05 : 0.18)
            )
            var record = DayRecord(date: key)
            let wave = sin(Double(count - offset) / 15 * .pi) * 4
            let fitness = Double(count - offset) / Double(count)

            // Night: a reaction to the day before.
            let toll = yesterday.intensity * 9 + (yesterday.drank ? 15 : 0) + (yesterday.stressed ? 8 : 0)
            let hrv = Stats.clamp(66 + fitness * 5 + wave + rng.double(-6, 6) - toll, 22, 110)
            let rhr = Stats.clamp(
                55 - fitness * 2 - wave * 0.4 + rng.double(-1.6, 1.6) + yesterday.intensity * 3
                    + (yesterday.drank ? 6 : 0) + (yesterday.stressed ? 2 : 0), 42, 80
            )
            record.hrv = hrv.rounded(toPlaces: 1)
            record.hrvKind = .rmssd
            record.restingHR = rhr.rounded()
            record.respiratoryRate = (14.3 + rng.double(-0.35, 0.35) + (yesterday.drank ? 0.8 : 0)).rounded(toPlaces: 1)
            record.spo2 = (96.6 + rng.double(-0.8, 0.8)).rounded(toPlaces: 1)
            record.skinTemp = (33.8 + rng.double(-0.25, 0.25) + (yesterday.drank ? 0.4 : 0)).rounded(toPlaces: 2)

            var wake = midnight.addingTimeInterval((6.7 + (weekend ? 1.2 : 0) + rng.double(-0.35, 0.45)) * 3600)
            // The demo always has last night, even when opened at 3 a.m.
            if offset == 0, wake > now { wake = now.addingTimeInterval(-15 * 60) }
            let inBed = Stats.clamp(478 + rng.double(-50, 45) - (yesterday.drank ? 40 : 0) - (yesterday.stressed ? 25 : 0), 300, 580)
            let night = sleep(id: "demo-\(key)", bed: wake.addingTimeInterval(-inBed * 60), wake: wake, &rng)
            record.sleepSessions = [night]

            // Day.
            let names = ["Run", "Strength", "Ride", "Intervals", "Swim"]
            let name = weekday == 7 ? "Long run" : names[Int(rng.next() % UInt64(names.count))]
            let length = (32 + day.intensity * 45 + rng.double(0, 12)).rounded()
            let startHour = weekend ? 10 + rng.double(-0.5, 1) : 17.6 + rng.double(-0.8, 1.2)
            let start = midnight.addingTimeInterval((startHour * 60).rounded() * 60)
            let end = start.addingTimeInterval(length * 60)
            let averageHR = (rhr + (187 - rhr) * (0.46 + day.intensity * 0.26)).rounded()
            var workout: Workout?
            if day.intensity > 0.2, end <= now {
                let isDistance = name.lowercased().contains("run") || name == "Ride"
                workout = Workout(
                    id: "demo-workout-\(key)", name: name, start: start, end: end, averageHR: averageHR,
                    calories: (length * (6 + day.intensity * 6)).rounded(),
                    distanceMeters: isDistance ? (length * (name == "Ride" ? 430 : 175)).rounded() : nil
                )
                record.workouts = [workout!]
            }

            let elapsed = offset == 0 ? Stats.clamp((now.timeIntervalSince(midnight) / 3600 - 7) / 15, 0, 1) : 1
            let steps = (5200 + day.intensity * 5200 + rng.double(0, 2600)) * elapsed
            record.steps = Int(steps)
            record.distanceMeters = (steps * 0.74).rounded()
            record.activeCalories = (steps * 0.035 + (workout?.calories ?? 0)).rounded()
            record.vo2Max = (45 + fitness * 1.8).rounded(toPlaces: 1)

            if offset < 28 {
                record.hrSamples = heartRate(midnight: midnight, night: night, workout: workout, rhr: rhr, until: now, &rng)
                record.hrSyncedAt = now
            }
            record.syncedAt = now
            demo.days[key] = record

            var factors: Set<JournalFactor> = []
            if yesterday.drank { factors.insert(.alcohol) }
            if yesterday.stressed { factors.insert(.stress) }
            if rng.chance(0.18) { factors.insert(.lateCaffeine) }
            if rng.chance(0.3) { factors.insert(.screens) }
            if rng.chance(0.15) { factors.insert(.meditation) }
            if offset > 0, offset < 60, rng.chance(0.85) { demo.journal[key] = JournalEntry(date: key, factors: factors) }

            yesterday = day
        }
        return demo
    }

    private struct Day {
        var intensity: Double
        var drank: Bool
        var stressed: Bool
    }

    private static func intensity(_ weekday: Int, _ rng: inout SeededRNG) -> Double {
        // Sunday first: rest, hard, easy, medium, hard, rest, long.
        let plan = [0.0, 0.75, 0.3, 0.5, 0.8, 0.1, 0.7]
        let base = plan[weekday - 1]
        let wobble = rng.double(-0.15, 0.15)
        return base == 0 ? 0 : Stats.clamp(base + wobble, 0, 1)
    }

    /// Ninety-minute cycles: deep sleep early, REM late, a few short wake-ups.
    private static func sleep(id: String, bed: Date, wake: Date, _ rng: inout SeededRNG) -> SleepSession {
        var spans: [StageSpan] = []
        var cursor = bed
        func minutesLeft() -> Double { wake.timeIntervalSince(cursor) / 60 }
        func add(_ stage: SleepStage, _ minutes: Double) {
            guard minutesLeft() > 0.5 else { return }
            let end = min(cursor.addingTimeInterval((minutes * 2).rounded() * 30), wake)
            guard end > cursor else { return }
            if let last = spans.last, last.stage == stage {
                spans[spans.count - 1].end = end
            } else {
                spans.append(StageSpan(stage: stage, start: cursor, end: end))
            }
            cursor = end
        }
        add(.awake, rng.double(4, 14))
        var cycle = 0
        while minutesLeft() > 1 {
            add(.light, rng.double(16, 30))
            add(.deep, max(0, rng.double(26, 40) - Double(cycle) * 11))
            add(.light, rng.double(10, 22))
            if rng.chance(0.35) { add(.awake, rng.double(1.5, 6)) }
            add(.rem, 8 + Double(cycle) * 8 + rng.double(0, 8))
            cycle += 1
        }
        let awake = spans.filter { $0.stage == .awake }.reduce(0) { $0 + $1.minutes }
        return SleepSession(
            id: id, start: bed, end: wake,
            minutesAsleep: (wake.timeIntervalSince(bed) / 60 - awake).rounded(), minutesAwake: awake.rounded(),
            stages: spans, isMainSleep: true
        )
    }

    private static func heartRate(
        midnight: Date, night: SleepSession, workout: Workout?, rhr: Double, until now: Date, _ rng: inout SeededRNG
    ) -> [HRSample] {
        var samples: [HRSample] = []
        var drift = 0.0
        for minute in stride(from: 0, to: 1440, by: 2) {
            let t = midnight.addingTimeInterval(Double(minute) * 60)
            let noise = rng.double(-1, 1)
            let bump = rng.double(0, 1)
            if t > now { break }
            // A slow random walk looks like a day; plain noise looks like static.
            drift = drift * 0.93 + noise * 3.2
            let bpm: Double
            if t >= night.start, t < night.end {
                let progress = t.timeIntervalSince(night.start) / night.end.timeIntervalSince(night.start)
                bpm = rhr + 7 - sin(progress * .pi) * 7 + drift * 0.3
            } else if let workout, t >= workout.start, t < workout.end, let average = workout.averageHR {
                let progress = t.timeIntervalSince(workout.start) / workout.end.timeIntervalSince(workout.start)
                let shape = min(1, progress * 6) * (0.94 + 0.12 * progress)
                bpm = rhr + 20 + (average - rhr - 14) * shape + drift * 1.2
            } else {
                bpm = rhr + 19 + drift * 1.9 + (bump < 0.06 ? 14 : 0)
            }
            samples.append(HRSample(t: t, bpm: Stats.clamp(bpm, 38, 196).rounded()))
        }
        return samples
    }
}

private extension Double {
    func rounded(toPlaces places: Int) -> Double {
        let scale = pow(10, Double(places))
        return (self * scale).rounded() / scale
    }
}

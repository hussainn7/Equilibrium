import XCTest
@testable import EquilibriumCore

/// The same days must give the same scores on iOS and Android. Both test suites read
/// `shared/fixtures`. After changing a formula on purpose, regenerate with
/// `UPDATE_FIXTURES=1 swift test --filter FixtureTests` and update the Kotlin side.
final class FixtureTests: XCTestCase {
    struct Expected: Codable, Equatable {
        var load: Double
        var loadIsEstimate: Bool
        var zoneMinutes: [Double]
        var sleepScore: Double
        var needMinutes: Double
        var debtMinutes: Double
        var nextNeedMinutes: Double
        var consistency: Double?
        var recovery: Int?
        var pulls: [String: Double]
        var targetLow: Double
        var targetHigh: Double
        var state: String
        var weekRatio: Double?
        var trend: String?
        var vitals: [String: String]
        var flagged: [String]
        var workoutLoads: [Double?]
        var brief: Brief
        var eveningBrief: Brief
        var pastBrief: Brief
        var words: [String: String]
        var usualRecovery: [Double]?
    }

    private var directory: URL {
        URL(fileURLWithPath: #filePath).deletingLastPathComponent()
            .appendingPathComponent("../../../shared/fixtures").standardized
    }

    private func round4(_ v: Double) -> Double { (v * 10_000).rounded() / 10_000 }

    private func expected(_ days: [String: DayRecord]) -> [String: Expected] {
        var utc = Calendar(identifier: .gregorian)
        utc.timeZone = TimeZone(identifier: "UTC")!
        let all = Analyzer.run(days, calendar: utc)
        return all.mapValues { d in
            let usual = Stats.usualRange(DayKey.last(30, endingAt: DayKey.addDays(d.date, -1)).compactMap { all[$0]?.recovery.map { Double($0.score) } })
            let night = d.sleep.flatMap { $0.hasData ? $0 : nil }
            return Expected(
                load: round4(d.load.score), loadIsEstimate: d.load.isEstimate, zoneMinutes: d.load.zoneMinutes.map(round4),
                sleepScore: round4(d.sleep!.score), needMinutes: round4(d.sleep!.needMinutes),
                debtMinutes: round4(d.sleep!.debtMinutes), nextNeedMinutes: round4(d.sleep!.nextNeedMinutes),
                consistency: d.sleep!.consistency.map(round4), recovery: d.recovery?.score,
                pulls: Dictionary(uniqueKeysWithValues: (d.recovery?.components ?? []).map { ($0.factor.rawValue, round4($0.pull)) }),
                targetLow: round4(d.balance.targetLow), targetHigh: round4(d.balance.targetHigh),
                state: d.balance.state.rawValue, weekRatio: d.balance.weekRatio.map(round4), trend: d.balance.trend?.rawValue,
                vitals: Dictionary(uniqueKeysWithValues: d.vitals.map { ($0.vital.rawValue, $0.state.rawValue) }),
                flagged: d.flagged.map(\.rawValue), workoutLoads: d.record.workouts.map { $0.load.map(round4) },
                brief: BriefEngine.brief(for: d, isToday: true, hour: 9),
                eveningBrief: BriefEngine.brief(for: d, isToday: true, hour: 21),
                pastBrief: BriefEngine.brief(for: d, isToday: false, hour: 9),
                words: [
                    "recovery": Words.recovery(d, usual: usual),
                    "sleep": Words.sleep(slept: night?.sleptMinutes, need: night?.needMinutes),
                    "load": Words.load(d.balance, isToday: true), "pastLoad": Words.load(d.balance, isToday: false),
                    "day": Words.day(d.balance.state, isToday: true), "pastDay": Words.day(d.balance.state, isToday: false),
                    "vitals": Words.vitals(d.vitals),
                    "week": Words.week(DayKey.last(7, endingAt: d.date).compactMap { all[$0] }, today: d.date),
                ],
                usualRecovery: usual.map { [round4($0.lowerBound), round4($0.upperBound)] }
            )
        }
    }

    func testScoresMatchTheSharedFixtures() throws {
        let input = directory.appendingPathComponent("days.json"), output = directory.appendingPathComponent("expected.json")
        if ProcessInfo.processInfo.environment["UPDATE_FIXTURES"] != nil {
            try DayStore.encoder.encode(makeDays()).write(to: input)
            let encoder = JSONEncoder()
            encoder.outputFormatting = [.sortedKeys, .prettyPrinted, .withoutEscapingSlashes]
            let days = try DayStore.decoder.decode([String: DayRecord].self, from: Data(contentsOf: input))
            try encoder.encode(expected(days)).write(to: output)
        }
        let days = try DayStore.decoder.decode([String: DayRecord].self, from: Data(contentsOf: input))
        let want = try JSONDecoder().decode([String: Expected].self, from: Data(contentsOf: output))
        let got = expected(days)
        XCTAssertEqual(got.count, want.count)
        for (key, value) in want.sorted(by: { $0.key < $1.key }) { XCTAssertEqual(got[key], value, key) }
        XCTAssertEqual(Set(want.values.map(\.state)), ["room", "balanced", "over", "unknown"], "fixtures should cover every state")
        XCTAssertTrue(want.values.contains { !$0.flagged.isEmpty })
    }

    /// Demo days, bent to cover the awkward cases.
    private func makeDays() -> [String: DayRecord] {
        var days = DemoData.generate(count: 60, seed: 7, now: DayKey.date(from: "2026-06-17")!.addingTimeInterval(22 * 3600)).days
        for key in days.keys where key < "2026-06-13" { days[key]!.hrSamples = [] }
        days["2026-05-20"] = nil                                  // a missing day
        days["2026-05-24"]!.sleepSessions = []                    // band off at night
        days["2026-05-24"]!.hrv = nil
        days["2026-05-24"]!.restingHR = nil
        days["2026-05-28"]!.hrv = nil                             // no HRV
        for key in ["2026-06-02", "2026-06-03"] {                 // coming down with something
            days[key]!.hrv = 28
            days[key]!.restingHR = 68
            days[key]!.respiratoryRate = 17.2
            days[key]!.skinTemp = 35.1
        }
        days["2026-06-05"]!.spo2 = 90
        days["2026-06-08"]!.hrvKind = .sdnn                       // another device for a night
        let nap = DayKey.date(from: "2026-06-10")!.addingTimeInterval(14 * 3600)
        days["2026-06-10"]!.sleepSessions.append(
            SleepSession(id: "nap", start: nap, end: nap.addingTimeInterval(1800), minutesAsleep: 26, minutesAwake: 4, isMainSleep: false)
        )
        return days
    }
}

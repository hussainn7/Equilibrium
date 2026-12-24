import XCTest
@testable import EquilibriumCore

final class EngineTests: XCTestCase {
    private func day(_ key: String, hrv: Double? = nil, rhr: Double? = nil, slept: Double? = nil) -> DayRecord {
        var r = DayRecord(date: key)
        r.hrv = hrv
        r.restingHR = rhr
        if let slept, let midnight = DayKey.date(from: key) {
            let wake = midnight.addingTimeInterval(7 * 3600)
            r.sleepSessions = [SleepSession(id: key, start: wake.addingTimeInterval(-(slept + 20) * 60), end: wake, minutesAsleep: slept, minutesAwake: 20)]
        }
        return r
    }

    private func history(_ n: Int, until key: String, _ make: (String, Int) -> DayRecord) -> [String: DayRecord] {
        Dictionary(uniqueKeysWithValues: DayKey.last(n, endingAt: key).enumerated().map { ($1, make($1, $0)) })
    }

    // MARK: Load

    func testLoadRisesWithIntensityAndStaysOnScale() {
        let start = Date(timeIntervalSince1970: 1_780_000_000)
        func record(bpm: Double, minutes: Int) -> DayRecord {
            var r = DayRecord(date: "2026-06-01")
            r.restingHR = 55
            r.hrSamples = (0..<minutes).map { HRSample(t: start.addingTimeInterval(Double($0) * 60), bpm: bpm) }
            return r
        }
        let easy = LoadEngine.day(record(bpm: 110, minutes: 60)).score
        let hard = LoadEngine.day(record(bpm: 165, minutes: 60)).score
        XCTAssertGreaterThan(hard, easy)
        XCTAssertEqual(LoadEngine.day(record(bpm: 60, minutes: 600)).score, 0)
        XCTAssertLessThanOrEqual(LoadEngine.day(record(bpm: 190, minutes: 1400)).score, 100)
        XCTAssertEqual(LoadEngine.score(fromRaw: 450), 63.2, accuracy: 0.1)
    }

    func testLoadGapsDoNotInflate() {
        let start = Date(timeIntervalSince1970: 1_780_000_000)
        var r = DayRecord(date: "2026-06-01")
        r.restingHR = 55
        r.hrSamples = [HRSample(t: start, bpm: 150), HRSample(t: start.addingTimeInterval(6 * 3600), bpm: 150)]
        XCTAssertEqual(LoadEngine.day(r).zoneMinutes.reduce(0, +), 6)
    }

    func testDaysWithoutHeartRateAreNotEasier() throws {
        let demo = DemoData.generate(now: DayKey.date(from: "2026-06-17")!.addingTimeInterval(22 * 3600))
        let days = demo.days.values.sorted { $0.date < $1.date }
        let measured = LoadEngine.days(days).suffix(27)
        // The same days again, with heart rate for the last week only.
        let bare = days.suffix(27).enumerated().map { index, day in
            var copy = day
            if index < 20 { copy.hrSamples = [] }
            return copy
        }
        let estimated = LoadEngine.days(Array(bare))
        XCTAssertEqual(estimated.filter(\.isEstimate).count, 20)
        XCTAssertEqual(Stats.mean(estimated.map(\.score)), Stats.mean(measured.map(\.score)), accuracy: 6)

        // In the morning there is nothing to top up yet.
        var morning = DayRecord(date: "2026-06-18")
        morning.steps = 0
        XCTAssertEqual(try XCTUnwrap(LoadEngine.days(Array(bare) + [morning]).last).score, 0)
    }

    // MARK: Sleep

    func testDebtSettlesInsteadOfClimbingToTheCap() {
        let days = history(90, until: "2026-06-30") { key, _ in day(key, slept: 435) }
        let last = SleepEngine.analyze(days: days)["2026-06-30"]!
        XCTAssertEqual(last.debtMinutes, 140, accuracy: 5)
        XCTAssertLessThan(last.needMinutes, 500)
    }

    func testSleepingEnoughClearsDebt() {
        var days = history(20, until: "2026-06-20") { key, i in day(key, slept: i < 5 ? 300 : 500) }
        XCTAssertEqual(SleepEngine.analyze(days: days)["2026-06-20"]!.debtMinutes, 0)
        days["2026-06-20"] = DayRecord(date: "2026-06-20")
        XCTAssertFalse(SleepEngine.analyze(days: days)["2026-06-20"]!.hasData)
    }

    func testRegularSleeperIsConsistent() {
        let days = history(10, until: "2026-06-20") { key, _ in day(key, slept: 450) }
        XCTAssertEqual(SleepEngine.analyze(days: days)["2026-06-20"]!.consistency!, 100, accuracy: 0.01)
    }

    // MARK: Recovery

    func testRecoveryFollowsHRVAndRestingHR() {
        let past = (0..<30).map { day("d\($0)", hrv: 60 + Double($0 % 5), rhr: 55 + Double($0 % 3)) }
        func score(_ hrv: Double, _ rhr: Double) -> Int {
            RecoveryEngine.compute(today: day("t", hrv: hrv, rhr: rhr), history: past, sleepScore: 90)!.score
        }
        XCTAssertGreaterThan(score(75, 51), 75)
        XCTAssertLessThan(score(42, 64), 35)
        XCTAssertTrue((50...70).contains(score(62, 56)))
    }

    func testRecoveryNeedsAHeartMetricAndReportsCalibration() {
        XCTAssertNil(RecoveryEngine.compute(today: day("t"), history: [], sleepScore: 90))
        let r = RecoveryEngine.compute(today: day("t", hrv: 60), history: [day("a", hrv: 58)], sleepScore: nil)!
        XCTAssertTrue(r.isCalibrating)
        XCTAssertEqual(r.components.map(\.weight).reduce(0, +), 1, accuracy: 1e-9)
    }

    func testHRVKindsNeverShareABaseline() {
        let past = (0..<30).map { i -> DayRecord in
            var r = day("d\(i)", hrv: 120, rhr: 55)
            r.hrvKind = .sdnn
            return r
        }
        var today = day("t", hrv: 60, rhr: 55)
        today.hrvKind = .rmssd
        let hrv = RecoveryEngine.compute(today: today, history: past, sleepScore: 90)!.components.first { $0.factor == .hrv }!
        XCTAssertNil(hrv.normal)
        XCTAssertEqual(hrv.score, 0.5)
    }

    // MARK: Balance

    func testTargetFollowsRecovery() {
        let usual = Array(repeating: 40.0, count: 28)
        let low = BalanceEngine.compute(recovery: 20, load: 40, previousLoads: usual)
        let high = BalanceEngine.compute(recovery: 90, load: 40, previousLoads: usual)
        XCTAssertLessThan(low.targetHigh, high.targetLow)
        XCTAssertEqual(low.state, .over)
        XCTAssertEqual(high.state, .room)
        XCTAssertEqual(BalanceEngine.compute(recovery: 60, load: 40, previousLoads: usual).state, .balanced)
        XCTAssertEqual(BalanceEngine.compute(recovery: nil, load: 40, previousLoads: usual).state, .unknown)
        XCTAssertEqual(low.trend, .steady)
    }

    // MARK: Vitals and journal

    func testVitalsFlagOnlyWhatMatters() {
        let past = (0..<20).map { i -> DayRecord in
            var r = day("d\(i)", hrv: 60 + Double(i % 4), rhr: 55)
            r.respiratoryRate = 14
            return r
        }
        var bad = day("t", hrv: 30, rhr: 66)
        bad.respiratoryRate = 14
        let readings = VitalsEngine.evaluate(today: bad, history: past)
        XCTAssertEqual(Set(VitalsEngine.flagged(today: readings, yesterday: [])), [.hrv, .restingHR])
        let great = VitalsEngine.evaluate(today: day("t", hrv: 95, rhr: 55), history: past)
        XCTAssertEqual(VitalsEngine.flagged(today: great, yesterday: great), [])
    }

    func testJournalUsesLoggedDaysOnly() {
        var entries: [String: JournalEntry] = [:], recovery: [String: Int] = [:]
        for i in 0..<10 {
            entries["d\(i)"] = JournalEntry(date: "d\(i)", factors: i < 4 ? [.alcohol] : [])
            recovery["d\(i)"] = i < 4 ? 40 : 70
        }
        recovery["unlogged"] = 1
        let effects = JournalEngine.effects(entries: entries, recoveryByDay: recovery)
        XCTAssertEqual(effects.map(\.factor), [.alcohol])
        XCTAssertEqual(effects[0].delta, -30)
    }

    // MARK: Demo and brief

    func testDemoIsPlausibleAndNeverInTheFuture() {
        for hour in [0.7, 3, 9, 15, 23.5] {
            let now = DayKey.date(from: "2026-06-17")!.addingTimeInterval(hour * 3600)
            let demo = DemoData.generate(now: now)
            XCTAssertEqual(demo.days.count, 120)
            for r in demo.days.values {
                XCTAssertTrue(r.sleepSessions.allSatisfy { $0.end <= now })
                XCTAssertTrue(r.workouts.allSatisfy { $0.end <= now })
                XCTAssertTrue(r.hrSamples.allSatisfy { $0.t <= now })
            }
            let all = Analyzer.run(demo.days)
            let scores = all.values.compactMap { $0.recovery?.score }
            XCTAssertLessThan(scores.min()!, 40)
            XCTAssertGreaterThan(scores.max()!, 75)
            XCTAssertTrue((50...68).contains(Stats.mean(scores.map(Double.init))))
            let recent = DayKey.last(28, endingAt: "2026-06-16").compactMap { all[$0]?.load.score }
            XCTAssertTrue((25...60).contains(Stats.mean(recent)), "\(Stats.mean(recent))")
            XCTAssertGreaterThan(recent.max()!, 60)
            let today = all["2026-06-17"]!
            XCTAssertNotNil(today.recovery)
            let brief = BriefEngine.brief(for: today, isToday: true, hour: Int(hour))
            XCTAssertFalse(brief.headline.isEmpty)
        }
    }

    func testBriefWithoutDataAsksToWait() {
        let all = Analyzer.run(["2026-06-17": DayRecord(date: "2026-06-17")])
        XCTAssertEqual(BriefEngine.brief(for: all["2026-06-17"]!, isToday: true, hour: 8).headline, "Waiting for last night")
    }

    func testAnalyzerIsFastEnoughForAYear() {
        let demo = DemoData.generate(count: 365)
        measure { _ = Analyzer.run(demo.days) }
    }

    func testNightIsStoredInTwoMinuteSteps() {
        let start = Date(timeIntervalSince1970: 1_781_000_000)
        func span(_ stage: SleepStage, _ from: Double, _ to: Double) -> StageSpan {
            StageSpan(stage: stage, start: start.addingTimeInterval(from * 60), end: start.addingTimeInterval(to * 60))
        }
        let night = Night(SleepSession(
            id: "n", start: start, end: start.addingTimeInterval(20 * 60), minutesAsleep: 14, minutesAwake: 2,
            stages: [span(.light, 2, 8), span(.awake, 0, 2), span(.deep, 8, 14), span(.rem, 16, 20)]
        ))
        XCTAssertEqual(night.track, "allldddurr")
        XCTAssertEqual(night.parts(5), [.light, .light, .deep, .unknown, .rem])
        XCTAssertTrue(night.hasStages)
    }
}

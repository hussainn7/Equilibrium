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

    /// What a model gets to see, and what the rules say without one.
    struct ExpectedWords: Codable, Equatable {
        /// Input, not output: what was tapped in Notes on each day.
        var journal: [String: [JournalFactor]]
        var prompts: [String: String]
        var contexts: [String: String]
        var answers: [String: [String: String]]
        /// The same for people who chose words instead of scores.
        var contextsInWords: [String: String]
        var answersInWords: [String: [String: String]]
    }

    struct AnswerCheck: Decodable {
        var text: String
        var sources: [String]
        var result: String
        var found: [String]?
    }

    override func setUpWithError() throws {
        guard ProcessInfo.processInfo.environment["UPDATE_FIXTURES"] != nil else { return }
        try DayStore.encoder.encode(makeDays()).write(to: url("days.json"))
        let encoder = JSONEncoder()
        encoder.outputFormatting = [.sortedKeys, .prettyPrinted, .withoutEscapingSlashes]
        try encoder.encode(expected(readDays())).write(to: url("expected.json"))
        try encoder.encode(expectedWords(readDays(), journal: makeJournal())).write(to: url("assistant.json"))
    }

    private func url(_ name: String) -> URL { directory.appendingPathComponent(name) }

    private func readDays() throws -> [String: DayRecord] {
        try DayStore.decoder.decode([String: DayRecord].self, from: Data(contentsOf: url("days.json")))
    }

    private func expectedWords(_ days: [String: DayRecord], journal factors: [String: [JournalFactor]]) -> ExpectedWords {
        let journal = Dictionary(uniqueKeysWithValues: factors.map { ($0, JournalEntry(date: $0, factors: Set($1))) })
        var utc = Calendar(identifier: .gregorian)
        utc.timeZone = TimeZone(identifier: "UTC")!
        let all = Analyzer.run(days, calendar: utc)
        let effects = JournalEngine.effects(entries: journal, recoveryByDay: all.compactMapValues { $0.recovery?.score })
        func history(_ day: DaySummary) -> [DaySummary] {
            DayKey.last(35, endingAt: DayKey.addDays(day.date, -1)).compactMap { all[$0] }
        }
        func context(_ day: DaySummary, hidesScores: Bool = false) -> DailyContext {
            DailyContextBuilder.build(
                day, history: history(day), journal: journal[day.date]?.factors ?? [], effects: effects, hidesScores: hidesScores
            )
        }
        func answers(_ day: DaySummary, hidesScores: Bool = false) -> [String: String] {
            Dictionary(uniqueKeysWithValues: RuleAnswers.Question.allCases.map {
                ($0.text, RuleAnswers.answer($0, day: day, history: history(day), hidesScores: hidesScores))
            })
        }
        let last = context(all[all.keys.max()!]!)
        return ExpectedWords(
            journal: factors,
            prompts: [
                "system": Prompts.system, "brief": Prompts.brief(last),
                "question": Prompts.question("Is 50 % enough? " + String(repeating: "Tell me more. ", count: 40), context: last),
                "correctNumbers": Prompts.correction(.unknownNumbers(["12", "4.5"])),
                "correctWords": Prompts.correction(.medicalWording(["disease"])),
                "handoff": Prompts.handoff(last, question: "What stands out?"),
            ],
            contexts: all.mapValues { context($0).rendered(includeDays: true) },
            answers: all.mapValues { answers($0) },
            contextsInWords: all.mapValues { context($0, hidesScores: true).rendered(includeDays: true) },
            answersInWords: all.mapValues { answers($0, hidesScores: true) }
        )
    }

    func testWordsMatchTheSharedFixtures() throws {
        let want = try JSONDecoder().decode(ExpectedWords.self, from: Data(contentsOf: url("assistant.json")))
        let got = try expectedWords(readDays(), journal: want.journal)
        XCTAssertEqual(got.prompts, want.prompts)
        XCTAssertEqual(got.contexts.count, want.contexts.count)
        for (key, value) in want.contexts { XCTAssertEqual(got.contexts[key], value) }
        for (key, value) in want.answers { XCTAssertEqual(got.answers[key], value) }
        for (key, value) in want.contextsInWords { XCTAssertEqual(got.contextsInWords[key], value) }
        for (key, value) in want.answersInWords { XCTAssertEqual(got.answersInWords[key], value) }
        let everything = want.contexts.values.joined()
        for part in ["raises", "lowers", "otherVitals", "sleepDebt", "bedtime", "loadTrend", "outside the usual", "journalEffect", "still learning"] {
            XCTAssertTrue(everything.contains(part), "fixtures should cover \(part)")
        }
    }

    func testAnswerChecksMatchTheSharedCases() throws {
        for item in try JSONDecoder().decode([AnswerCheck].self, from: Data(contentsOf: url("answer-checks.json"))) {
            let want: OutputCheck
            switch item.result {
            case "ok": want = .ok
            case "empty": want = .empty
            case "unknownNumbers": want = .unknownNumbers(item.found ?? [])
            default: want = .medicalWording(item.found ?? [])
            }
            XCTAssertEqual(OutputValidator.check(item.text, sources: item.sources), want, item.text)
        }
    }

    func testScoresMatchTheSharedFixtures() throws {
        let want = try JSONDecoder().decode([String: Expected].self, from: Data(contentsOf: url("expected.json")))
        let got = try expected(readDays())
        XCTAssertEqual(got.count, want.count)
        for (key, value) in want.sorted(by: { $0.key < $1.key }) { XCTAssertEqual(got[key], value, key) }
        XCTAssertEqual(Set(want.values.map(\.state)), ["room", "balanced", "over", "unknown"], "fixtures should cover every state")
        XCTAssertTrue(want.values.contains { !$0.flagged.isEmpty })
        XCTAssertTrue(Set(want.values.compactMap(\.trend)).isSuperset(of: ["easing", "steady", "building"]))
    }

    /// Demo days, bent to cover the awkward cases.
    private func makeDays() -> [String: DayRecord] {
        var days = DemoData.generate(count: 60, seed: 7, now: DayKey.date(from: "2026-06-17")!.addingTimeInterval(22 * 3600)).days
        for key in days.keys where key < "2026-06-13" { days[key]!.hrSamples = [] }
        for key in days.keys where ("2026-05-08"..."2026-05-14").contains(key) {
            days[key]!.workouts = []                              // a week off, then back to normal
            days[key]!.steps = 3000
        }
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

    /// The demo's notes, plus days that use every other factor.
    private func makeJournal() -> [String: [JournalFactor]] {
        var journal = DemoData.generate(count: 60, seed: 7, now: DayKey.date(from: "2026-06-17")!.addingTimeInterval(22 * 3600)).journal
        for (i, factor) in JournalFactor.allCases.enumerated() {
            for day in [DayKey.addDays("2026-05-26", i), DayKey.addDays("2026-06-06", i)] {
                journal[day, default: JournalEntry(date: day)].factors.insert(factor)
            }
        }
        return journal.mapValues { $0.factors.sorted { $0.rawValue < $1.rawValue } }
    }
}

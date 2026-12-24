import XCTest
@testable import EquilibriumCore

final class SyncTests: XCTestCase {
    private struct Source: HealthSource {
        let list: [SyncStep]
        func steps(for window: SyncWindow) -> [SyncStep] { list }
    }

    private let window = SyncWindow(from: "2026-06-01", to: "2026-06-03")

    /// Days with every kind of data, synced on this phone.
    private func synced(_ keys: [String]) -> [String: DayRecord] {
        let demo = DemoData.generate(now: DayKey.date(from: "2026-06-30")!.addingTimeInterval(15 * 3600)).days
        return demo.filter { keys.contains($0.key) }
    }

    func testOneBrokenMetricDoesNotStopTheRest() async throws {
        let source = Source(list: [
            SyncStep(.hrv, window, fetch: { _, _ in ["2026-06-02": 61.0, "2020-01-01": 5.0] }) { $0.hrv = $1 },
            SyncStep(.steps, window, fetch: { _, _ in throw HealthAPIError.http(400, "Bad") }) { (r: inout DayRecord, v: Double) in r.steps = Int(v) },
            SyncStep(.spo2, window, fetch: { _, _ in throw HealthAPIError.notShared }) { (r: inout DayRecord, v: Double) in r.spo2 = v },
        ])
        var old = DayRecord(date: "2026-06-02")
        old.steps = 900
        let outcome = try await SyncEngine.run(source, existing: ["2026-06-02": old], window: window)
        XCTAssertEqual(outcome.days["2026-06-02"]?.hrv, 61)
        XCTAssertEqual(outcome.days["2026-06-02"]?.steps, 900, "old values survive a failed fetch")
        XCTAssertNil(outcome.days["2020-01-01"])
        XCTAssertEqual(outcome.log.map(\.outcome), [.loaded, .notShared, .failed])
    }

    func testHalfReadDayBeforeTheWindowIsIgnored() async throws {
        let window = SyncWindow(from: "2026-06-02", to: "2026-06-03")
        let source = Source(list: [
            SyncStep(.steps, window, fetch: { _, _ in ["2026-06-01": 40.0, "2026-06-02": 8000.0] }) { $0.steps = Int($1) },
        ])
        var old = DayRecord(date: "2026-06-01")
        old.steps = 9000
        let outcome = try await SyncEngine.run(source, existing: ["2026-06-01": old], window: window)
        XCTAssertEqual(outcome.days["2026-06-01"]?.steps, 9000)
        XCTAssertEqual(outcome.days["2026-06-02"]?.steps, 8000)
    }

    func testADeletedWorkoutGoesAwayAndAnEmptyFirstReplyDeletesNothing() async throws {
        func run(_ days: [String: DayRecord]) async throws -> [String: DayRecord] {
            let window = SyncWindow.next(after: days, today: "2026-06-30")
            let source = Source(list: [SyncStep(.workouts, window, into: \.workouts) { _, _ in [:] }])
            return try await SyncEngine.run(source, existing: days, window: window).days
        }
        let start = DayKey.date(from: "2026-06-29")!.addingTimeInterval(18 * 3600)
        var day = DayRecord(date: "2026-06-29")
        day.steps = 4000
        day.workouts = [Workout(id: "a", name: "Run", start: start, end: start.addingTimeInterval(1800))]
        day.syncedAt = start
        let after = try await run(["2026-06-29": day])
        XCTAssertEqual(after["2026-06-29"]?.workouts, [])
        XCTAssertEqual(after["2026-06-29"]?.steps, 4000)
        XCTAssertEqual(after.count, 1, "no empty days are made up")

        // From an imported file, or from the source used before.
        day.syncedAt = nil
        let kept = try await run(["2026-06-29": day])
        XCTAssertEqual(kept["2026-06-29"]?.workouts.count, 1)
    }

    func testExpiredSignInIsReported() async throws {
        let source = Source(list: [SyncStep(.hrv, window, fetch: { _, _ in throw AuthError.expired }) { (r: inout DayRecord, v: Double) in r.hrv = v }])
        let outcome = try await SyncEngine.run(source, existing: [:], window: window)
        XCTAssertEqual(outcome.authError, .expired)
    }

    func testBeingOfflineIsNotALostSignIn() async throws {
        let source = Source(list: [
            SyncStep(.hrv, window, fetch: { _, _ in throw AuthError.network("offline") }) { (r: inout DayRecord, v: Double) in r.hrv = v },
        ])
        let outcome = try await SyncEngine.run(source, existing: [:], window: window)
        XCTAssertNil(outcome.authError)
        XCTAssertEqual(outcome.failures.count, 1)
    }

    func testWindowShrinksAfterTheFirstSync() {
        let first = SyncWindow.next(after: [:], today: "2026-06-30")
        XCTAssertEqual(first.from(.sleep), "2026-04-02")
        XCTAssertEqual(first.from(.heartRate), "2026-06-03")
        XCTAssertTrue(first.isNew(.sleep))

        let next = SyncWindow.next(after: synced(DayKey.last(60, endingAt: "2026-06-29")), today: "2026-06-30")
        XCTAssertEqual(next.from(.sleep), "2026-06-25")
        XCTAssertEqual(next.from(.heartRate), "2026-06-25", "an evening may arrive days later")
        XCTAssertFalse(next.isNew(.sleep))
    }

    func testEveryMetricCatchesUpOnItsOwn() {
        // The band was in a drawer for ten days while the phone counted steps.
        var days = synced(DayKey.last(60, endingAt: "2026-06-30"))
        for key in DayKey.last(10, endingAt: "2026-06-30") {
            let steps = days[key]?.steps
            days[key] = DayRecord(date: key)
            days[key]?.steps = steps
            days[key]?.syncedAt = Date()
        }
        // And blood oxygen failed on the very first sync.
        for key in days.keys { days[key]?.spo2 = nil }
        let next = SyncWindow.next(after: days, today: "2026-06-30")
        XCTAssertEqual(next.from(.steps), "2026-06-26")
        XCTAssertEqual(next.from(.sleep), "2026-06-16")
        XCTAssertEqual(next.from(.heartRate), "2026-06-16")
        XCTAssertEqual(next.from(.spo2), "2026-04-02")

        // The clock was ahead for a while.
        let ahead = SyncWindow.next(after: synced(["2026-06-30"]), today: "2026-06-20")
        XCTAssertEqual(ahead.from(.sleep), "2026-06-16")
    }

    func testStoreRoundTrip() async throws {
        let dir = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
        defer { try? FileManager.default.removeItem(at: dir) }
        let demo = DemoData.generate(now: DayKey.date(from: "2026-06-17")!.addingTimeInterval(15 * 3600))
        let store = DayStore(directory: dir)
        try await store.save(days: demo.days, today: "2026-06-17")
        try await store.save(journal: demo.journal)
        let days = try await DayStore(directory: dir).loadDays()
        let journal = try await DayStore(directory: dir).loadJournal()
        XCTAssertEqual(days.count, 120)
        XCTAssertEqual(days["2026-06-16"]?.hrSamples, demo.days["2026-06-16"]?.hrSamples)
        XCTAssertEqual(days["2026-06-16"]?.sleepSessions.first?.stages.count, demo.days["2026-06-16"]?.sleepSessions.first?.stages.count)
        XCTAssertEqual(journal, demo.journal)

        // Old samples go, the load they gave stays.
        try await store.save(days: demo.days, today: "2026-12-24")
        let later = try await DayStore(directory: dir).loadDays()
        XCTAssertEqual(later["2026-06-16"]?.hrSamples, [])
        XCTAssertEqual(LoadEngine.day(later["2026-06-16"]!).score, LoadEngine.day(demo.days["2026-06-16"]!).score, accuracy: 0.001)
        XCTAssertFalse(LoadEngine.day(later["2026-06-16"]!).isEstimate)

        let all = Analyzer.run(days)
        let brief = BriefEngine.brief(for: all["2026-06-17"]!, isToday: true, hour: 15)
        let snapshot = try XCTUnwrap(Snapshot(summaries: all, today: "2026-06-17", brief: brief, isDemo: true, now: Date(timeIntervalSince1970: 1_781_000_000)))
        try snapshot.write(to: dir)
        XCTAssertEqual(Snapshot.read(from: dir), snapshot)
        XCTAssertEqual(snapshot.week.count, 7)
    }

    func testADamagedFileLosesAsLittleAsPossible() async throws {
        let dir = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
        defer { try? FileManager.default.removeItem(at: dir) }
        let store = DayStore(directory: dir), file = dir.appendingPathComponent("journal.json")
        let none = try await store.loadJournal()
        XCTAssertEqual(none, [:])

        // From a newer version, which knows more factors.
        let newer = #"{"2026-06-01":{"date":"2026-06-01","factors":["sauna","moonlight"],"note":"late"},"2026-06-02":{"day":"?"}}"#
        try Data(newer.utf8).write(to: file)
        let journal = try await store.loadJournal()
        XCTAssertEqual(journal, ["2026-06-01": JournalEntry(date: "2026-06-01", factors: [.sauna], note: "late")])
        let copy = dir.appendingPathComponent("journal.damaged.json")
        XCTAssertEqual(try Data(contentsOf: copy), Data(newer.utf8))

        try Data("{\"2026".utf8).write(to: file)
        let cut = try await store.loadJournal()
        XCTAssertEqual(cut, [:])
        await store.wipe()
        XCTAssertEqual(try FileManager.default.contentsOfDirectory(atPath: dir.path), [])

        // There, but closed: that is not an empty journal.
        try FileManager.default.createDirectory(at: file, withIntermediateDirectories: false)
        do {
            _ = try await store.loadJournal()
            XCTFail("expected an error")
        } catch {}
    }

    /// In these places a clock change skips midnight.
    func testDaysAreCountedWhereMidnightIsSkipped() {
        for (zone, day) in [
            ("America/Santiago", "2026-09-06"), ("Africa/Cairo", "2026-04-24"), ("Asia/Beirut", "2026-03-29"),
            ("America/Havana", "2026-03-08"), ("Atlantic/Azores", "2026-03-29"),
        ] {
            setenv("TZ", zone, 1)
            NSTimeZone.resetSystemTimeZone()
            defer {
                unsetenv("TZ")
                NSTimeZone.resetSystemTimeZone()
            }
            let end = DayKey.addDays(day, 3)
            XCTAssertEqual(DayKey.keys(from: day, to: end).count, 4, zone)
            XCTAssertEqual(DayKey.last(10, endingAt: end).last, end, zone)
            XCTAssertEqual(DayKey.distance(from: DayKey.addDays(day, -1), to: DayKey.addDays(day, 1)), 2, zone)
            XCTAssertEqual(DayKey.date(from: day).map(DayKey.string(from:)), day, zone)
            var calendar = Calendar(identifier: .gregorian)
            calendar.timeZone = TimeZone(identifier: zone)!
            XCTAssertEqual(DayKey.date(from: day).map { calendar.component(.hour, from: $0) }, 1, "\(zone) starts this day at 1")
        }
    }

    func testImportKeepsTheDaySyncedLast() throws {
        func day(_ key: String, _ steps: Int, _ synced: String?) -> DayRecord {
            var record = DayRecord(date: key)
            record.steps = steps
            record.syncedAt = synced.flatMap { ISO8601DateFormatter().date(from: $0) }
            return record
        }
        func table(_ days: DayRecord...) -> [String: DayRecord] { Dictionary(uniqueKeysWithValues: days.map { ($0.date, $0) }) }
        let url = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
        defer { try? FileManager.default.removeItem(at: url) }

        var file = Export(
            days: table(day("2026-06-01", 1, "2026-06-02T08:00:00Z"), day("2026-06-02", 2, "2026-06-02T08:00:00Z"), day("2026-06-03", 3, "2026-06-03T08:00:00Z")),
            journal: ["2026-06-02": JournalEntry(date: "2026-06-02", factors: [.sauna])]
        )
        // Anything can be in a file.
        for odd in ["", "soon", "2026-02-30", "2026-6-1", "9999-01-01"] {
            file.days[odd] = DayRecord(date: odd)
            file.journal[odd] = JournalEntry(date: odd)
        }
        file.days["2026-06-04"] = DayRecord(date: "2026-06-05")
        try DayStore.encoder.encode(file).write(to: url)

        let phone = table(day("2026-06-02", 20, "2026-06-03T08:00:00Z"), day("2026-06-03", 30, nil))
        let journal = ["2026-06-01": JournalEntry(date: "2026-06-01"), "2026-06-02": JournalEntry(date: "2026-06-02")]
        let merged = try Export(contentsOf: url).merged(into: phone, journal)
        XCTAssertEqual(merged.days.sorted { $0.key < $1.key }.map(\.value.steps), [1, 20, 3])
        XCTAssertEqual(merged.journal.count, 2)
        XCTAssertEqual(merged.journal["2026-06-02"]?.factors, [.sauna])

        try Data("{}".utf8).write(to: url)
        XCTAssertThrowsError(try Export(contentsOf: url)) { XCTAssertEqual($0 as? ExportError, .notAnExport) }
    }

    /// Runs against tools/mock-google-health when MOCK_GOOGLE_HEALTH is set.
    func testFullSyncAgainstTheMockServer() async throws {
        guard let address = ProcessInfo.processInfo.environment["MOCK_GOOGLE_HEALTH"], let base = URL(string: address) else {
            throw XCTSkip("mock server not running")
        }
        let endpoints = GoogleEndpoints.mock(base)
        let config = GoogleOAuthConfig(clientID: "1-test.apps.googleusercontent.com")
        let auth = GoogleAuth(endpoints: endpoints, secrets: MemorySecretStore())
        let pkce = PKCE()
        let (html, _) = try await URLSession.shared.data(from: auth.authorizationURL(config: config, pkce: pkce, state: "s")!)
        let page = String(decoding: html, as: UTF8.self).replacingOccurrences(of: "&amp;", with: "&")
        let link = try XCTUnwrap(page.firstMatch(of: #/class="go" href="([^"]+)"/#)?.1)
        try await auth.exchange(code: GoogleAuth.code(from: URL(string: String(link))!, state: "s"), pkce: pkce, config: config)

        let client = GoogleHealthClient(base: endpoints.health) { try await auth.accessToken(config: config, forceRefresh: $0) }
        let outcome = try await SyncEngine.run(GoogleHealthSource(client: client), existing: [:], window: .next(after: [:]))
        XCTAssertNil(outcome.authError)
        XCTAssertEqual(outcome.failures, [])
        XCTAssertEqual(outcome.log.filter { $0.outcome == .loaded }.count, SyncMetric.allCases.count, "\(outcome.log)")
        XCTAssertGreaterThanOrEqual(outcome.days.count, 90)

        let summaries = Analyzer.run(outcome.days)
        let yesterday = try XCTUnwrap(summaries[DayKey.addDays(DayKey.today(), -1)])
        XCTAssertNotNil(yesterday.recovery)
        XCTAssertFalse(yesterday.recovery!.isCalibrating)
        XCTAssertTrue(yesterday.sleep!.hasData)
        XCTAssertGreaterThan(yesterday.record.hrSamples.count, 1300)
        let age = try await client.age()
        XCTAssertEqual(age, 31)
    }
}

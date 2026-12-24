import Foundation
import Observation
import UIKit
import WidgetKit

/// What went wrong, in words for the person using the app.
struct AppProblem: Identifiable, Equatable {
    enum Fix: Equatable { case reconnectGoogle, openHealth }

    let id = UUID()
    let message: String
    var fix: Fix?

    static func == (a: AppProblem, b: AppProblem) -> Bool { a.message == b.message && a.fix == b.fix }
}

/// The single source of truth for the UI. Holds the days, the scores made from them and
/// the state of syncing. Heavy work happens off the main thread.
@MainActor
@Observable
final class AppModel {
    var settings: Settings {
        didSet {
            guard settings != oldValue else { return }
            settings.save()
            if settings.analysis != oldValue.analysis {
                Task { await analyze() }
            } else if settings.hideScores != oldValue.hideScores {
                publishSnapshot()
            }
        }
    }

    private(set) var isLoading = true
    @ObservationIgnored private var loading: Task<Void, Never>?
    private(set) var days: [String: DayRecord] = [:]
    private(set) var summaries: [String: DaySummary] = [:]
    private(set) var journal: [String: JournalEntry] = [:]

    /// The sync that counts. An older one may still be running out after a switch, and is ignored.
    private var running: (number: Int, source: DataSource)?
    @ObservationIgnored private var syncs = 0
    var isSyncing: Bool { running?.source == settings.source }
    private(set) var progress: SyncProgress?
    private(set) var lastSync: Date?
    private(set) var syncLog: [SyncLogEntry] = []
    var problem: AppProblem?

    /// Changes at midnight and when the app comes back to the front.
    private(set) var today = DayKey.string(from: AppModel.now)
    /// The day Today shows.
    var selectedDay = DayKey.string(from: AppModel.now)

    /// `-demoTime 2026-12-24T21:40` fixes the clock of a debug build in demo mode, for
    /// screenshots and for looking at an evening in the morning.
    static var now: Date {
        #if DEBUG
        if let text = UserDefaults.standard.string(forKey: "demoTime") {
            let format = DateFormatter()
            format.locale = Locale(identifier: "en_US_POSIX")
            format.dateFormat = "yyyy-MM-dd'T'HH:mm"
            if let date = format.date(from: text) { return date }
        }
        #endif
        return Date()
    }

    static var hour: Int { Calendar.current.component(.hour, from: now) }

    let assistant = Assistant()

    private let store: DayStore
    private let auth: GoogleAuth
    private let endpoints: GoogleEndpoints
    private let webSignIn = WebSignIn()
    private let defaults = UserDefaults.standard
    private static let lastSyncKey = "lastSync"
    /// Counts imported files, so that a sync begun before can't overwrite one.
    private var imports = 0
    /// Counts calculations, so that a slow old one can't replace a newer one.
    private var analyses = 0

    init() {
        endpoints = Self.googleEndpoints
        store = DayStore(directory: AppGroup.directory)
        auth = GoogleAuth(endpoints: endpoints)
        settings = Settings.load()
        lastSync = defaults.object(forKey: Self.lastSyncKey) as? Date
    }

    /// `-mockGoogle http://127.0.0.1:8787` points a debug build at tools/mock-google-health.
    private static var googleEndpoints: GoogleEndpoints {
        #if DEBUG
        if let mock = UserDefaults.standard.string(forKey: "mockGoogle"), let url = URL(string: mock) { return .mock(url) }
        #endif
        return .production
    }

    // MARK: Reading

    func summary(_ key: String) -> DaySummary? { summaries[key] }
    var selected: DaySummary? { summaries[selectedDay] }
    var isDemo: Bool { settings.source == .demo }
    var isConnected: Bool { settings.source == .appleHealth || settings.source == .google }
    var hasData: Bool { !summaries.isEmpty }

    func brief(for key: String) -> Brief? {
        summaries[key].map {
            BriefEngine.brief(for: $0, isToday: key == today, hour: Self.hour, hidesScores: settings.hideScores)
        }
    }

    /// "Data from 07:10".
    var dataTime: Date { isDemo ? Self.now : lastSync ?? Self.now }
    /// Old enough that Today says so.
    var isStale: Bool { !isDemo && hasData && Date().timeIntervalSince(lastSync ?? .distantPast) > 6 * 3600 }

    /// Where this value fell on most of the 30 days before `key`.
    func usual(before key: String, _ value: (DaySummary) -> Double?) -> ClosedRange<Double>? {
        Stats.usualRange(history(before: key, 30).compactMap(value))
    }

    /// One value per day, oldest first; days without a value are skipped.
    func series(_ count: Int, endingAt key: String? = nil, _ value: (DaySummary) -> Double?) -> [(day: String, value: Double)] {
        DayKey.last(count, endingAt: key ?? today).compactMap { day in
            summaries[day].flatMap(value).map { (day, $0) }
        }
    }

    /// Days before `key`, oldest first.
    func history(before key: String, _ count: Int = 35) -> [DaySummary] {
        DayKey.last(count, endingAt: DayKey.addDays(key, -1)).compactMap { summaries[$0] }
    }

    /// What a model gets to see about a day: finished statements, never raw samples.
    func context(for key: String) -> DailyContext? {
        summaries[key].map {
            DailyContextBuilder.build(
                $0, history: history(before: key), journal: journal[key]?.factors ?? [], effects: factorEffects,
                hidesScores: settings.hideScores
            )
        }
    }

    var factorEffects: [FactorEffect] {
        JournalEngine.effects(entries: journal, recoveryByDay: summaries.compactMapValues { $0.recovery?.score })
    }

    // MARK: Lifecycle

    /// Reads what is stored on this phone. Several callers at launch share one reading.
    func load() async {
        guard isLoading else { return }
        let task = loading ?? Task { await readEverything() }
        loading = task
        await task.value
        loading = nil
    }

    private func readEverything() async {
        do {
            if !isDemo {
                days = try await store.loadDays()
                journal = try await store.loadJournal()
            }
        } catch {
            // The phone was restarted and not unlocked yet. Tried again when the app comes to the front.
            return
        }
        // They were as unreadable as the files if the app was started before the first unlock.
        let stored = Settings.load()
        if settings != stored { settings = stored }
        lastSync = defaults.object(forKey: Self.lastSyncKey) as? Date
        if isDemo { await startDemo() } else { await analyze() }
        isLoading = false
    }

    func becameActive() async {
        if UIApplication.shared.isProtectedDataAvailable, !Settings.wereSaved() {
            // A new install. iOS keeps the sign-ins and keys of an app that was deleted.
            auth.disconnect()
            assistant.eraseEverything()
        }
        await load()
        await followTheDate()
        guard !isLoading, isConnected else { return }
        if settings.source == .appleHealth {
            // A phone set up from a backup has the settings, but was never asked.
            try? await AppleHealthSource.requestAccess()
            BackgroundRefresh.followAppleHealth(self)
        }
        // A last sync in the future means that the clock was changed.
        if let lastSync, (0..<15 * 60).contains(Date().timeIntervalSince(lastSync)) { return }
        await sync()
    }

    private func followTheDate() async {
        let now = DayKey.string(from: Self.now)
        guard now != today, !isLoading else { return }
        if selectedDay == today { selectedDay = now }
        today = now
        if isDemo { await startDemo() } else { await analyze() }
    }

    private func analyze() async {
        let days = days, config = settings.analysis
        analyses += 1
        let number = analyses
        let result = await Task.detached(priority: .userInitiated) { Analyzer.run(days, config: config) }.value
        // Only the newest one counts: days or settings have changed since the others began.
        guard number == analyses else { return }
        summaries = result
        publishSnapshot()
    }

    private func publishSnapshot() {
        // Keep showing the last good day until today has something to show.
        let key = summaries[today] != nil ? today : summaries.keys.max()
        guard let key, let brief = brief(for: key),
              let snapshot = Snapshot(
                summaries: summaries, today: key, brief: brief, isDemo: isDemo, hidesScores: settings.hideScores, now: dataTime
              ) else {
            try? FileManager.default.removeItem(at: AppGroup.directory.appending(path: Snapshot.fileName))
            WidgetCenter.shared.reloadAllTimelines()
            return
        }
        try? snapshot.write(to: AppGroup.directory)
        WidgetCenter.shared.reloadAllTimelines()
    }

    // MARK: Connecting

    func startDemo() async {
        let demo = await Task.detached { [now = Self.now] in DemoData.generate(now: now) }.value
        days = demo.days
        journal = demo.journal
        settings.source = .demo
        await analyze()
    }

    func connectAppleHealth() async {
        guard AppleHealthSource.isAvailable else {
            problem = AppProblem(message: "Apple Health isn’t available on this device.")
            return
        }
        do {
            try await AppleHealthSource.requestAccess()
        } catch {
            // Signing tools such as AltStore leave out the permission for Apple Health.
            let isUnsigned = error.localizedDescription.contains("entitlement")
            problem = AppProblem(message: isUnsigned
                ? "This copy of the app was signed without Apple Health. Connect Google directly, or install the app with Xcode."
                : "Apple Health didn’t open: \(error.localizedDescription)")
            return
        }
        await use(.appleHealth)
        BackgroundRefresh.followAppleHealth(self)
        if problem == nil, !hasData {
            // HealthKit never says whether reading was refused; it just returns nothing.
            problem = AppProblem(
                message: "Nothing found in Apple Health yet. In the Google Health app, turn on Apple Health under Connections, and check that Equilibrium may read your data.",
                fix: .openHealth
            )
        }
    }

    /// A client ID of one's own goes before the one in the build.
    private var googleConfig: GoogleOAuthConfig {
        let own = GoogleOAuthConfig(clientID: settings.googleClientID)
        return own.isValid ? own : GoogleOAuthConfig.builtIn ?? own
    }

    func connectGoogle() async {
        let config = googleConfig
        guard let scheme = config.callbackScheme else {
            problem = AppProblem(message: AuthError.invalidClientID.localizedDescription)
            return
        }
        let pkce = PKCE(), state = UUID().uuidString
        guard let url = auth.authorizationURL(config: config, pkce: pkce, state: state) else { return }
        do {
            let callback = try await webSignIn.open(url, callbackScheme: scheme)
            try await auth.exchange(code: GoogleAuth.code(from: callback, state: state), pkce: pkce, config: config)
        } catch AuthError.declined {
            return
        } catch {
            problem = AppProblem(message: error.localizedDescription)
            return
        }
        await use(.google)
    }

    private func use(_ source: DataSource) async {
        problem = nil
        await leaveDemo()
        if settings.source != source {
            // A different source fills in different things, so look at the whole history again.
            for key in days.keys { days[key]?.syncedAt = nil }
            if settings.source == .appleHealth { AppleHealthSource.stopObserving() }
        }
        settings.source = source
        selectedDay = today
        await sync()
    }

    /// The demo was only ever in memory. Brings back what is really on this phone.
    private func leaveDemo() async {
        guard isDemo else { return }
        days = (try? await store.loadDays()) ?? [:]
        journal = (try? await store.loadJournal()) ?? [:]
        summaries = [:]
        settings.source = .none
    }

    // MARK: Syncing

    func sync() async {
        // Also in the background, where a new day may have begun since anyone looked.
        await followTheDate()
        guard !isLoading, !isSyncing, isConnected else { return }
        let source: HealthSource
        let startedWith = settings.source, importsBefore = imports
        syncs += 1
        let number = syncs
        running = (number, startedWith)
        progress = nil
        defer {
            if running?.number == number {
                running = nil
                progress = nil
            }
        }
        let config = googleConfig
        let client = GoogleHealthClient(base: endpoints.health) { [auth] in
            try await auth.accessToken(config: config, forceRefresh: $0)
        }
        if settings.source == .google {
            source = GoogleHealthSource(client: client)
            if !settings.ageIsManual, let age = try? await client.age() { settings.age = age }
        } else {
            source = AppleHealthSource(known: days)
        }

        do {
            let outcome = try await SyncEngine.run(source, existing: days, window: .next(after: days)) { progress in
                Task { @MainActor [weak self] in
                    if let self, running?.number == number { self.progress = progress }
                }
            }
            // Disconnected, erased, switched to the demo or added a file in the meantime.
            guard running?.number == number, settings.source == startedWith, imports == importsBefore else { return }
            if let error = outcome.authError {
                problem = AppProblem(message: error.localizedDescription, fix: .reconnectGoogle)
                return
            }
            days = outcome.days
            syncLog = outcome.log
            if outcome.loadedAnything || outcome.failures.isEmpty {
                lastSync = Date()
                defaults.set(lastSync, forKey: Self.lastSyncKey)
                problem = nil
            } else {
                problem = AppProblem(message: outcome.failures.first?.message ?? "Couldn’t sync right now.")
            }
            // Begun before anything else gets a turn, so that the demo or an erased phone can't end up in the file.
            let saving = save(outcome.days)
            await analyze()
            try await saving.value
        } catch is CancellationError {
            return
        } catch {
            problem = AppProblem(message: "Couldn’t save your data: \(error.localizedDescription)")
        }
    }

    private func save(_ days: [String: DayRecord]) -> Task<Void, Error> {
        Task { [store, config = settings.analysis.load] in try await store.save(days: days, config: config) }
    }

    // MARK: Journal

    func setJournal(_ entry: JournalEntry) {
        journal[entry.date] = entry.isNothing ? JournalEntry(date: entry.date) : entry
        saveJournal()
    }

    /// Back to "not answered". A day marked "nothing" counts in comparisons, this one doesn't.
    func clearJournal(on date: String) {
        journal[date] = nil
        saveJournal()
    }

    /// One tap on a chip. Taking the last one back leaves the day unanswered.
    func toggle(_ factor: JournalFactor, on date: String) {
        var entry = journal[date] ?? JournalEntry(date: date)
        let wasOn = entry.factors.remove(factor) != nil
        if !wasOn { entry.factors.insert(factor) }
        if wasOn, entry.isNothing { clearJournal(on: date) } else { setJournal(entry) }
    }

    /// A tap on "Nothing": none of the factors applied. A second tap takes the answer back.
    func toggleNothing(on date: String) {
        let entry = journal[date]
        if entry?.isNothing == true { clearJournal(on: date) } else { setJournal(JournalEntry(date: date, note: entry?.note)) }
    }

    private func saveJournal() {
        guard !isDemo else { return }
        Task {
            guard !isDemo else { return }
            do {
                // What it is by then: taps can come faster than files are written.
                try await store.save(journal: journal)
            } catch {
                problem = AppProblem(message: "Couldn’t save your note: \(error.localizedDescription)")
            }
        }
    }

    // MARK: Data ownership

    func exportFile() throws -> URL {
        let url = URL.temporaryDirectory.appending(path: "Equilibrium \(today).json")
        try DayStore.encoder.encode(Export(days: days, journal: journal)).write(to: url, options: .atomic)
        return url
    }

    /// Adds an exported file to what is on this phone. Files from the Android app work too.
    /// - Returns: what was in the file.
    func importFile(_ url: URL) async throws -> Export {
        let isScoped = url.startAccessingSecurityScopedResource()
        defer { if isScoped { url.stopAccessingSecurityScopedResource() } }
        let file = try await Task.detached { try Export(contentsOf: url) }.value
        await leaveDemo()
        let merged = file.merged(into: days, journal)
        imports += 1
        days = merged.days
        journal = merged.journal
        let saving = save(merged.days)
        saveJournal()
        await analyze()
        try await saving.value
        return file
    }

    func disconnect() {
        if settings.source == .google { auth.disconnect() }
        if settings.source == .appleHealth { AppleHealthSource.stopObserving() }
        settings.source = .none
    }

    /// Removes everything the app has stored on this phone.
    func eraseEverything() async {
        disconnect()
        auth.disconnect()
        assistant.eraseEverything()
        running = nil
        analyses += 1
        days = [:]
        journal = [:]
        summaries = [:]
        syncLog = []
        lastSync = nil
        defaults.removeObject(forKey: Self.lastSyncKey)
        settings = Settings()
        publishSnapshot()
        await store.wipe()
    }
}

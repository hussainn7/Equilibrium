import Foundation

// MARK: - Window

/// Which days to fetch, up to today. Each kind of data has its own first day.
public struct SyncWindow: Sendable, Hashable {
    public let to: String
    private let starts: [SyncMetric: String]
    /// Kinds without any synced data so far.
    private let new: Set<SyncMetric>

    /// The same days for everything, all of them new.
    public init(from: String, to: String) {
        self.init(to: to, starts: Dictionary(uniqueKeysWithValues: SyncMetric.allCases.map { ($0, from) }), new: Set(SyncMetric.allCases))
    }

    private init(to: String, starts: [SyncMetric: String], new: Set<SyncMetric>) {
        self.to = to
        self.starts = starts
        self.new = new
    }

    public static let historyDays = 90
    public static let heartRateDays = 28
    /// Bands upload late and sleep gets re-scored, so recent days are always fetched again.
    static let overlapDays = 4

    public func from(_ metric: SyncMetric) -> String { starts[metric] ?? to }

    /// Nothing of this kind has been synced yet, so an empty reply says nothing about what is stored.
    public func isNew(_ metric: SyncMetric) -> Bool { new.contains(metric) }

    /// The first sync looks back 90 days. Later ones begin a few days before the last value
    /// that arrived, for each kind on its own. So a request that failed, or a band that was
    /// away for a week, gets everything it missed.
    public static func next(after days: [String: DayRecord], today: String = DayKey.today()) -> SyncWindow {
        let synced = days.values.filter { $0.syncedAt != nil }
        let recent = DayKey.addDays(today, -overlapDays)
        var starts: [SyncMetric: String] = [:], new: Set<SyncMetric> = []
        for metric in SyncMetric.allCases {
            // Heart rate is heavy, and only the last four weeks count for the load.
            let oldest = DayKey.addDays(today, 1 - (metric == .heartRate ? heartRateDays : historyDays))
            if let last = synced.filter(metric.isPresent(in:)).map(\.date).max() {
                starts[metric] = min(max(oldest, DayKey.addDays(last, -overlapDays)), recent)
            } else {
                starts[metric] = oldest
                new.insert(metric)
            }
        }
        return SyncWindow(to: today, starts: starts, new: new)
    }
}

// MARK: - Sources

public enum SyncMetric: String, Codable, Sendable, CaseIterable {
    case sleep, hrv, restingHR, respiratoryRate, spo2, skinTemp, workouts, steps, distance, calories, vo2Max, heartRate

    public var label: String {
        switch self {
        case .sleep: return "Sleep"
        case .hrv: return "HRV"
        case .restingHR: return "Resting heart rate"
        case .respiratoryRate: return "Breathing rate"
        case .spo2: return "Blood oxygen"
        case .skinTemp: return "Skin temperature"
        case .workouts: return "Workouts"
        case .steps: return "Steps"
        case .distance: return "Distance"
        case .calories: return "Active calories"
        case .vo2Max: return "VO₂ max"
        case .heartRate: return "Heart rate"
        }
    }

    func isPresent(in day: DayRecord) -> Bool {
        switch self {
        case .sleep: return !day.sleepSessions.isEmpty
        case .hrv: return day.hrv != nil
        case .restingHR: return day.restingHR != nil
        case .respiratoryRate: return day.respiratoryRate != nil
        case .spo2: return day.spo2 != nil
        case .skinTemp: return day.skinTemp != nil
        case .workouts: return !day.workouts.isEmpty
        case .steps: return day.steps != nil
        case .distance: return day.distanceMeters != nil
        case .calories: return day.activeCalories != nil
        case .vo2Max: return day.vo2Max != nil
        case .heartRate: return !day.hrSamples.isEmpty
        }
    }
}

/// The days being synced.
public struct DayTable: Sendable {
    public private(set) var days: [String: DayRecord]
    private let stamp: Date

    init(days: [String: DayRecord], stamp: Date) {
        self.days = days
        self.stamp = stamp
    }

    mutating func update(_ key: String, _ change: (inout DayRecord) -> Void) {
        var record = days[key] ?? DayRecord(date: key)
        change(&record)
        record.syncedAt = stamp
        days[key] = record
    }
}

/// One fetch, plus how its result lands in the table.
public struct SyncStep: Sendable {
    public struct Patch: Sendable {
        let days: Int
        let apply: @Sendable (inout DayTable) -> Void

        public init(days: Int, apply: @escaping @Sendable (inout DayTable) -> Void) {
            self.days = days
            self.apply = apply
        }
    }

    public let metric: SyncMetric
    public let run: @Sendable () async throws -> Patch

    public init(_ metric: SyncMetric, run: @escaping @Sendable () async throws -> Patch) {
        self.metric = metric
        self.run = run
    }

    /// The common case: one value per day. `fetch` gets the first and the last day.
    public init<T: Sendable>(
        _ metric: SyncMetric, _ window: SyncWindow,
        fetch: @escaping @Sendable (String, String) async throws -> [String: T],
        apply: @escaping @Sendable (inout DayRecord, T) -> Void
    ) {
        self.init(metric) {
            let values = try await Self.complete(metric, window, fetch)
            return Patch(days: values.count) { table in
                for (key, value) in values { table.update(key) { apply(&$0, value) } }
            }
        }
    }

    /// For what people can delete: a day whose last workout is gone gets an empty list.
    public init<T: Sendable>(
        _ metric: SyncMetric, _ window: SyncWindow, into list: WritableKeyPath<DayRecord, [T]>,
        fetch: @escaping @Sendable (String, String) async throws -> [String: [T]]
    ) {
        self.init(metric) {
            let values = try await Self.complete(metric, window, fetch)
            return Patch(days: values.count) { table in
                for (key, value) in values { table.update(key) { $0[keyPath: list] = value } }
                guard !window.isNew(metric) else { return }
                for key in DayKey.keys(from: window.from(metric), to: window.to)
                where values[key] == nil && table.days[key]?[keyPath: list].isEmpty == false {
                    table.update(key) { $0[keyPath: list] = [] }
                }
            }
        }
    }

    /// To catch the first night, sources start reading the evening before. What they see of
    /// that earlier day is incomplete and must not replace what is stored.
    private static func complete<T>(
        _ metric: SyncMetric, _ window: SyncWindow, _ fetch: (String, String) async throws -> [String: T]
    ) async throws -> [String: T] {
        let from = window.from(metric), to = window.to
        return try await fetch(from, to).filter { $0.key >= from && $0.key <= to }
    }
}

public protocol HealthSource: Sendable {
    func steps(for window: SyncWindow) -> [SyncStep]
}

// MARK: - Engine

public struct SyncProgress: Sendable, Hashable {
    public let done: Int
    public let total: Int
    public let latest: SyncMetric?

    public var fraction: Double { total == 0 ? 0 : Double(done) / Double(total) }
}

public struct SyncLogEntry: Codable, Sendable, Hashable, Identifiable {
    public enum Outcome: String, Codable, Sendable { case loaded, empty, notShared, failed }

    public let metric: SyncMetric
    public let outcome: Outcome
    public let days: Int
    public let message: String?

    public var id: SyncMetric { metric }
}

public struct SyncOutcome: Sendable {
    public let days: [String: DayRecord]
    public let log: [SyncLogEntry]
    /// Set when the sign-in no longer works; nothing else could be fetched then.
    public let authError: AuthError?

    public var failures: [SyncLogEntry] { log.filter { $0.outcome == .failed } }
    public var loadedAnything: Bool { log.contains { $0.outcome == .loaded } }
}

/// Runs the steps of a source side by side. One failing metric never blocks the others.
public enum SyncEngine {
    static let parallelSteps = 3

    public static func run(
        _ source: HealthSource,
        existing: [String: DayRecord],
        window: SyncWindow,
        now: Date = Date(),
        progress: (@Sendable (SyncProgress) -> Void)? = nil
    ) async throws -> SyncOutcome {
        let steps = source.steps(for: window)
        var table = DayTable(days: existing, stamp: now)
        var log: [SyncLogEntry] = []
        var authError: AuthError?
        progress?(SyncProgress(done: 0, total: steps.count, latest: nil))

        await withTaskGroup(of: (SyncMetric, Result<SyncStep.Patch, Error>).self) { group in
            var waiting = steps.makeIterator()
            func startNext() {
                guard let step = waiting.next() else { return }
                group.addTask {
                    do { return (step.metric, .success(try await step.run())) } catch { return (step.metric, .failure(error)) }
                }
            }
            for _ in 0..<parallelSteps { startNext() }

            for await (metric, result) in group {
                switch result {
                case .success(let patch):
                    patch.apply(&table)
                    log.append(.init(metric: metric, outcome: patch.days > 0 ? .loaded : .empty, days: patch.days, message: nil))
                case .failure(HealthAPIError.notShared):
                    log.append(.init(metric: metric, outcome: .notShared, days: 0, message: nil))
                case .failure(let error as AuthError) where error.needsSignIn:
                    authError = error
                    group.cancelAll()
                case .failure(let error):
                    log.append(.init(metric: metric, outcome: .failed, days: 0, message: error.localizedDescription))
                }
                progress?(SyncProgress(done: log.count, total: steps.count, latest: metric))
                if authError == nil, !Task.isCancelled { startNext() }
            }
        }
        try Task.checkCancellation()

        let order = SyncMetric.allCases
        log.sort { order.firstIndex(of: $0.metric)! < order.firstIndex(of: $1.metric)! }
        return SyncOutcome(days: table.days, log: log, authError: authError)
    }
}

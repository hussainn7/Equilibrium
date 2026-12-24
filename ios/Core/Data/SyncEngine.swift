import Foundation

// MARK: - Window

/// Which days to fetch. Heart rate is heavy, so it usually covers fewer days.
public struct SyncWindow: Sendable, Hashable {
    public let from: String
    public let to: String
    public let heartRateFrom: String

    public init(from: String, to: String, heartRateFrom: String) {
        self.from = from
        self.to = to
        self.heartRateFrom = heartRateFrom
    }

    public static let historyDays = 90
    public static let heartRateDays = 28
    /// Bands upload late and sleep gets re-scored, so recent days are always fetched again.
    static let overlapDays = 4

    /// The first sync looks back 90 days. Later ones only fetch what can have changed.
    public static func next(after days: [String: DayRecord], today: String = DayKey.today()) -> SyncWindow {
        let oldest = DayKey.addDays(today, -(historyDays - 1))
        let from = days.values.filter { $0.syncedAt != nil }.map(\.date).max()
            .map { max(oldest, DayKey.addDays($0, -overlapDays)) } ?? oldest
        let heartRate = DayKey.last(heartRateDays, endingAt: today)
            .first { !(days[$0]?.isHeartRateFinal ?? false) } ?? today
        return SyncWindow(from: min(from, today), to: today, heartRateFrom: heartRate)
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
}

/// The days being synced. Updates outside the window are dropped.
public struct DayTable: Sendable {
    public private(set) var days: [String: DayRecord]
    private let window: SyncWindow
    private let stamp: Date

    init(days: [String: DayRecord], window: SyncWindow, stamp: Date) {
        self.days = days
        self.window = window
        self.stamp = stamp
    }

    public mutating func update(_ key: String, _ change: (inout DayRecord) -> Void) {
        guard key >= window.from || key >= window.heartRateFrom, key <= window.to else { return }
        var record = days[key] ?? DayRecord(date: key)
        change(&record)
        record.syncedAt = stamp
        days[key] = record
    }

    public mutating func merge<T>(_ values: [String: T], _ change: (inout DayRecord, T) -> Void) {
        for (key, value) in values { update(key) { change(&$0, value) } }
    }

    /// To catch the first night, sources start reading the evening before. What they see of
    /// that earlier day is incomplete and must not replace what is stored.
    mutating func mergeComplete<T>(_ values: [String: T], _ change: (inout DayRecord, T) -> Void) {
        merge(values.filter { $0.key >= window.from }, change)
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

    /// The common case: one value per day.
    public init<T: Sendable>(
        _ metric: SyncMetric,
        fetch: @escaping @Sendable () async throws -> [String: T],
        apply: @escaping @Sendable (inout DayRecord, T) -> Void
    ) {
        self.init(metric) {
            let values = try await fetch()
            return Patch(days: values.count) { $0.mergeComplete(values, apply) }
        }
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
        var table = DayTable(days: existing, window: window, stamp: now)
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
                case .failure(let error as AuthError):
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

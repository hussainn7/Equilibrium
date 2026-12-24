import Foundation

/// A bit of sleep as health stores hand it out: one stage, or just "in bed".
public struct SleepPiece: Sendable, Hashable {
    public enum Kind: Sendable, Hashable {
        case inBed
        /// `.unknown` means asleep without a stage.
        case stage(SleepStage)
    }

    public let kind: Kind
    public let start: Date
    public let end: Date
    public let source: String
    /// Where the person was, if the band wrote it down.
    public let zone: TimeZone?

    public init(kind: Kind, start: Date, end: Date, source: String, zone: TimeZone? = nil) {
        self.kind = kind
        self.start = start
        self.end = end
        self.source = source
        self.zone = zone
    }
}

/// Puts loose pieces back together into nights.
public enum SleepAssembler {
    /// Pieces further apart than this belong to different sleeps.
    static let maxGap: TimeInterval = 90 * 60

    /// - Parameter known: days that are stored already. A night stays on the day it was first
    ///   filed under. After a flight west it would otherwise move back by one, on top of another.
    public static func nights(from pieces: [SleepPiece], known: [String: DayRecord] = [:]) -> [String: [SleepSession]] {
        var sessions: [SleepSession] = []
        for (source, own) in Dictionary(grouping: pieces, by: \.source) {
            var run: [SleepPiece] = []
            var runEnd = Date.distantPast
            for piece in own.sorted(by: { $0.start < $1.start }) where piece.end > piece.start {
                if !run.isEmpty, piece.start.timeIntervalSince(runEnd) > maxGap {
                    session(run, source).map { sessions.append($0) }
                    run = []
                    runEnd = .distantPast
                }
                run.append(piece)
                runEnd = max(runEnd, piece.end)
            }
            session(run, source).map { sessions.append($0) }
        }

        // Two devices may have recorded the same night. Keep the more detailed one.
        var kept: [SleepSession] = []
        for candidate in sessions.sorted(by: { ($0.stages.count, $0.minutesAsleep) > ($1.stages.count, $1.minutesAsleep) })
        where !kept.contains(where: { $0.start < candidate.end && candidate.start < $0.end }) {
            kept.append(candidate)
        }

        let filed = known.flatMap { day, record in record.sleepSessions.map { (day: day, session: $0) } }
        let zones = Dictionary(pieces.compactMap { piece in piece.zone.map { (piece.end, $0) } }) { first, _ in first }
        func day(_ night: SleepSession) -> String {
            filed.first { $0.session.start < night.end && night.start < $0.session.end }?.day
                ?? zones[night.end].map { DayKey.string(from: night.end, in: $0) }
                ?? DayKey.string(from: night.end)
        }

        return Dictionary(grouping: kept, by: day).mapValues { list in
            var sorted = list.sorted { $0.start < $1.start }
            if let longest = sorted.indices.max(by: { sorted[$0].minutesAsleep < sorted[$1].minutesAsleep }) {
                sorted[longest].isMainSleep = true
            }
            return sorted
        }
    }

    private static func session(_ run: [SleepPiece], _ source: String) -> SleepSession? {
        let staged = withoutOverlaps(run.compactMap { piece in
            guard case .stage(let stage) = piece.kind else { return nil }
            return StageSpan(stage: stage, start: piece.start, end: piece.end)
        })
        let asleep = staged.filter { $0.stage != .awake }.reduce(0) { $0 + $1.minutes }
        guard asleep > 0, let start = staged.map(\.start).min(), let end = staged.map(\.end).max() else { return nil }
        let hasStages = staged.contains { $0.stage == .deep || $0.stage == .rem }
        return SleepSession(
            id: "\(source)-\(Int(start.timeIntervalSince1970))", start: start, end: end,
            minutesAsleep: min(asleep, end.timeIntervalSince(start) / 60),
            minutesAwake: staged.filter { $0.stage == .awake }.reduce(0) { $0 + $1.minutes },
            stages: hasStages ? staged : [], isMainSleep: false
        )
    }

    /// A night can be in the store twice, with slightly different stages, or once in stages and
    /// once as a whole. Every minute counts once, and a stage says more than just "asleep".
    private static func withoutOverlaps(_ spans: [StageSpan]) -> [StageSpan] {
        var result: [StageSpan] = []
        for span in spans.filter({ $0.stage != .unknown }) + spans.filter({ $0.stage == .unknown }) {
            var start = span.start
            var parts: [StageSpan] = []
            for taken in result where taken.end > start && taken.start < span.end {
                if taken.start > start { parts.append(StageSpan(stage: span.stage, start: start, end: taken.start)) }
                start = max(start, taken.end)
            }
            if start < span.end { parts.append(StageSpan(stage: span.stage, start: start, end: span.end)) }
            guard !parts.isEmpty else { continue }
            result = (result + parts).sorted { $0.start < $1.start }
        }
        return result
    }
}

/// One measured value.
public struct NightReading: Sendable, Hashable {
    public let start: Date
    public let end: Date
    public let value: Double

    public init(start: Date, end: Date, value: Double) {
        self.start = start
        self.end = end
        self.value = value
    }
}

public enum Overnight {
    /// One value per night, dated by the morning. Some apps write a reading every few minutes,
    /// others one summary stamped with any time of day. So this takes the average while asleep,
    /// and otherwise the only value of the day.
    public static func values(_ readings: [NightReading], nights: [String: [SleepSession]]) -> [String: Double] {
        let byDay = Dictionary(grouping: readings) { DayKey.string(from: $0.end) }
        var result: [String: Double] = [:]
        for (day, sessions) in nights {
            guard let night = sessions.first(where: \.isMainSleep) else { continue }
            let asleep = readings.filter { $0.end >= night.start && $0.start <= night.end }.map(\.value)
            if !asleep.isEmpty {
                result[day] = Stats.mean(asleep)
            } else if let only = byDay[day], only.count == 1 {
                result[day] = only[0].value
            }
        }
        return result
    }
}

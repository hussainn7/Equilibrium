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

    public init(kind: Kind, start: Date, end: Date, source: String) {
        self.kind = kind
        self.start = start
        self.end = end
        self.source = source
    }
}

/// Puts loose pieces back together into nights.
public enum SleepAssembler {
    /// Pieces further apart than this belong to different sleeps.
    static let maxGap: TimeInterval = 90 * 60

    public static func nights(from pieces: [SleepPiece]) -> [String: [SleepSession]] {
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

        return Dictionary(grouping: kept) { DayKey.string(from: $0.end) }.mapValues { list in
            var sorted = list.sorted { $0.start < $1.start }
            if let longest = sorted.indices.max(by: { sorted[$0].minutesAsleep < sorted[$1].minutesAsleep }) {
                sorted[longest].isMainSleep = true
            }
            return sorted
        }
    }

    private static func session(_ run: [SleepPiece], _ source: String) -> SleepSession? {
        let staged = run.compactMap { piece -> StageSpan? in
            guard case .stage(let stage) = piece.kind else { return nil }
            return StageSpan(stage: stage, start: piece.start, end: piece.end)
        }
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
}

import Foundation

/// A night in equal steps, small enough for a widget.
public struct Night: Codable, Hashable, Sendable {
    public var start: Date
    public var end: Date
    /// One letter per two minutes: a, l, d, r, u.
    public var track: String

    public static let step = 2.0

    public init(start: Date, end: Date, track: String) {
        self.start = start
        self.end = end
        self.track = track
    }

    public init(_ session: SleepSession) {
        start = session.start
        end = session.end
        let count = max(1, Int(session.minutesInBed / Self.step))
        var index = 0
        let spans = session.stages.sorted { $0.start < $1.start }
        track = String((0..<count).map { i -> Character in
            let t = session.start.addingTimeInterval((Double(i) + 0.5) * Self.step * 60)
            while index < spans.count, spans[index].end <= t { index += 1 }
            guard index < spans.count, spans[index].start <= t else { return "u" }
            return Self.letters[spans[index].stage] ?? "u"
        })
    }

    private static let letters: [SleepStage: Character] = [.awake: "a", .light: "l", .deep: "d", .rem: "r", .unknown: "u"]
    private static let stages: [Character: SleepStage] = ["a": .awake, "l": .light, "d": .deep, "r": .rem, "u": .unknown]

    public var minutes: Double { Double(track.count) * Self.step }

    /// Older bands and some apps only say "asleep".
    public var hasStages: Bool { track.contains { $0 == "d" || $0 == "r" } }

    /// The most common stage in each of `count` equal parts.
    public func parts(_ count: Int) -> [SleepStage] {
        let all = Array(track)
        guard count > 0, !all.isEmpty else { return [] }
        return (0..<count).map { i in
            let from = i * all.count / count, to = max(from + 1, (i + 1) * all.count / count)
            var tally: [Character: Int] = [:]
            for c in all[from..<min(to, all.count)] { tally[c, default: 0] += 1 }
            let top = tally.max { ($0.value, $0.key) < ($1.value, $1.key) }?.key ?? "u"
            return Self.stages[top] ?? .unknown
        }
    }
}

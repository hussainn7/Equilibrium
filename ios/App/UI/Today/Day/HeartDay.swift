import Foundation

/// A day of heart rate, small enough to draw: the lowest and highest value of every ten minutes.
struct HeartDay: Sendable, Equatable {
    struct Line: Sendable, Equatable {
        var low: Double
        var high: Double
    }

    static let step = 10
    /// One entry per ten minutes from midnight, nil without data.
    let lines: [Line?]
    /// When the last value came in, in minutes from midnight.
    let lastMinute: Double?
    /// nil until there is a week to compare with.
    var usual: HeartBand?

    var peak: Double? { lines.compactMap { $0?.high }.max() }
    var lowest: Double? { lines.compactMap { $0?.low }.min() }

    init(_ record: DayRecord) {
        lines = Self.extremes(record, step: Self.step)
        let midnight = DayKey.date(from: record.date)
        lastMinute = midnight.flatMap { start in record.hrSamples.map { $0.t.timeIntervalSince(start) / 60 }.max() }
    }

    static func extremes(_ record: DayRecord, step: Int) -> [Line?] {
        var lines = [Line?](repeating: nil, count: 1440 / step)
        guard let midnight = DayKey.date(from: record.date) else { return lines }
        for sample in record.hrSamples {
            let i = Int(sample.t.timeIntervalSince(midnight) / 60) / step
            guard lines.indices.contains(i) else { continue }
            let old = lines[i] ?? Line(low: sample.bpm, high: sample.bpm)
            lines[i] = Line(low: min(old.low, sample.bpm), high: max(old.high, sample.bpm))
        }
        return lines
    }
}

/// Where your heart rate usually is at each time of day, from the days before.
struct HeartBand: Sendable, Equatable {
    static let step = 30
    /// One entry per half hour; nil where most days have no data.
    let parts: [HeartDay.Line?]

    /// The middle of your last weeks: the 20th percentile of the lows to the 80th of the highs.
    init?(_ history: [DayRecord]) {
        let days = history.filter { !$0.hrSamples.isEmpty }.map { HeartDay.extremes($0, step: Self.step) }
        guard days.count >= 7 else { return nil }
        let raw = (0..<(1440 / Self.step)).map { i -> HeartDay.Line? in
            let known = days.compactMap { $0[i] }
            guard let lows = Stats.usualRange(known.map(\.low)), let highs = Stats.usualRange(known.map(\.high)) else { return nil }
            return HeartDay.Line(low: lows.lowerBound, high: highs.upperBound)
        }
        parts = Self.smooth(Self.smooth(raw))
    }

    /// A habit has soft edges, half hours do not.
    private static func smooth(_ parts: [HeartDay.Line?]) -> [HeartDay.Line?] {
        parts.indices.map { i in
            guard let here = parts[i] else { return nil }
            let before = (i > 0 ? parts[i - 1] : nil) ?? here, after = (i + 1 < parts.count ? parts[i + 1] : nil) ?? here
            return HeartDay.Line(low: (before.low + 2 * here.low + after.low) / 4, high: (before.high + 2 * here.high + after.high) / 4)
        }
    }
}

/// Works out heart-rate days off the main thread and keeps the usual bands, which need a
/// month of samples each.
actor HeartDays {
    static let shared = HeartDays()

    private struct Key: Hashable {
        let day: String
        let samples: Int
    }

    private var bands: [Key: HeartBand?] = [:]

    /// - Parameter history: the days before, oldest first.
    func day(_ record: DayRecord, history: [DayRecord]) -> HeartDay {
        var result = HeartDay(record)
        let key = Key(day: record.date, samples: history.reduce(0) { $0 + $1.hrSamples.count })
        if let band = bands[key] {
            result.usual = band
        } else {
            let band = HeartBand(history)
            if bands.count > 40 { bands = [:] }
            bands[key] = .some(band)
            result.usual = band
        }
        return result
    }
}

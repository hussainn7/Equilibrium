import Foundation

public struct LoadConfig: Sendable, Hashable {
    public var age: Int
    public var maxHROverride: Double?
    /// Time constant of the 0–100 curve. Larger values make high loads harder to reach.
    public var tau: Double

    public init(age: Int = 30, maxHROverride: Double? = nil, tau: Double = 450) {
        self.age = age
        self.maxHROverride = maxHROverride
        self.tau = tau
    }

    /// Manual value, otherwise the Tanaka estimate (208 − 0.7 × age).
    public var maxHR: Double {
        maxHROverride ?? (208 - 0.7 * Double(age))
    }
}

public struct LoadResult: Sendable, Hashable {
    /// 0–100.
    public let score: Double
    public let raw: Double
    /// Minutes per intensity zone, easiest first.
    public let zoneMinutes: [Double]
    public let averageHR: Double?
    public let peakHR: Double?
    /// True when there was no minute-by-minute heart rate and load is estimated
    /// from workouts and steps.
    public let isEstimate: Bool

    public static let zero = LoadResult(
        score: 0, raw: 0, zoneMinutes: Array(repeating: 0, count: 6),
        averageHR: nil, peakHR: nil, isEstimate: true
    )

    /// Minutes at moderate effort or above.
    public var activeMinutes: Double {
        zoneMinutes.dropFirst(2).reduce(0, +)
    }
}

/// Cardiovascular load. Every minute is weighted by how deep it sits in the
/// heart-rate reserve (a TRIMP variant), summed, and bent onto 0–100 so that each
/// extra point costs more than the last.
public enum LoadEngine {
    /// Lower zone bounds as a share of heart-rate reserve (Karvonen).
    public static let zoneLowerBounds: [Double] = [0.20, 0.30, 0.45, 0.60, 0.72, 0.85]
    public static let zoneWeights: [Double] = [0.5, 1.0, 2.5, 5.0, 8.0, 11.0]
    public static let zoneLabels = ["Very light", "Light", "Moderate", "Hard", "Very hard", "Max"]

    /// Used when no resting heart rate is known yet.
    public static let defaultRestingHR = 62.0
    /// A gap in the data never counts for more than this many minutes.
    static let maxGapMinutes = 5.0

    public static func score(fromRaw raw: Double, tau: Double = 450) -> Double {
        raw > 0 ? 100 * (1 - exp(-raw / tau)) : 0
    }

    public static func zoneIndex(forReserve fraction: Double) -> Int? {
        zoneLowerBounds.lastIndex { fraction >= $0 }
    }

    struct Accumulated {
        var raw = 0.0
        var zones = Array(repeating: 0.0, count: LoadEngine.zoneWeights.count)
        var average: Double?
        var peak: Double?
    }

    static func accumulate(_ samples: [HRSample], restingHR: Double, maxHR: Double) -> Accumulated {
        var result = Accumulated()
        guard !samples.isEmpty, maxHR > restingHR + 20 else { return result }
        let sorted = samples.sorted { $0.t < $1.t }
        var previous: Date?
        for sample in sorted {
            let minutes = previous.map {
                Stats.clamp(sample.t.timeIntervalSince($0) / 60, 0, maxGapMinutes)
            } ?? 1
            previous = sample.t
            let fraction = (sample.bpm - restingHR) / (maxHR - restingHR)
            guard let zone = zoneIndex(forReserve: fraction) else { continue }
            result.raw += zoneWeights[zone] * minutes
            result.zones[zone] += minutes
        }
        result.average = Stats.mean(sorted.map(\.bpm))
        result.peak = sorted.map(\.bpm).max()
        return result
    }

    public static func day(_ record: DayRecord, config: LoadConfig = LoadConfig()) -> LoadResult {
        let resting = record.restingHR ?? defaultRestingHR
        let maxHR = config.maxHR

        if !record.hrSamples.isEmpty {
            let a = accumulate(record.hrSamples, restingHR: resting, maxHR: maxHR)
            return LoadResult(
                score: score(fromRaw: a.raw, tau: config.tau), raw: a.raw, zoneMinutes: a.zones,
                averageHR: a.average, peakHR: a.peak, isEstimate: false
            )
        }

        var raw = 0.0
        var zones = Array(repeating: 0.0, count: zoneWeights.count)
        for workout in record.workouts {
            guard let averageHR = workout.averageHR, maxHR > resting + 20,
                  let zone = zoneIndex(forReserve: (averageHR - resting) / (maxHR - resting)) else { continue }
            raw += zoneWeights[zone] * workout.durationMinutes
            zones[zone] += workout.durationMinutes
        }
        raw += Double(max(0, record.steps ?? 0)) / 1000 * 2
        return LoadResult(
            score: score(fromRaw: raw, tau: config.tau), raw: raw, zoneMinutes: zones,
            averageHR: nil, peakHR: nil, isEstimate: true
        )
    }

    /// Load of a single workout on the same 0–100 scale.
    public static func workout(
        _ workout: Workout, in record: DayRecord, config: LoadConfig = LoadConfig()
    ) -> Double? {
        let resting = record.restingHR ?? defaultRestingHR
        let samples = record.hrSamples.filter { $0.t >= workout.start && $0.t <= workout.end }
        if samples.count >= 3 {
            return score(fromRaw: accumulate(samples, restingHR: resting, maxHR: config.maxHR).raw, tau: config.tau)
        }
        guard let averageHR = workout.averageHR, config.maxHR > resting + 20 else { return nil }
        guard let zone = zoneIndex(forReserve: (averageHR - resting) / (config.maxHR - resting)) else { return 0 }
        return score(fromRaw: zoneWeights[zone] * workout.durationMinutes, tau: config.tau)
    }
}

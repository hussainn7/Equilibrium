import Foundation

/// Personal normal for one metric: mean ± standard deviation of recent days.
public struct Baseline: Codable, Hashable, Sendable {
    public let mean: Double
    public let sd: Double
    public let count: Int

    public init(mean: Double, sd: Double, count: Int) {
        self.mean = mean
        self.sd = sd
        self.count = count
    }

    /// Nights needed before a baseline is trusted.
    public static let reliableCount = 5

    public var isReliable: Bool { count >= Self.reliableCount }

    public func z(_ value: Double, minSD: Double = 0.0001) -> Double {
        (value - mean) / max(sd, minSD)
    }
}

public enum Stats {
    public static func mean(_ values: [Double]) -> Double {
        values.isEmpty ? 0 : values.reduce(0, +) / Double(values.count)
    }

    /// Sample standard deviation (n − 1).
    public static func standardDeviation(_ values: [Double]) -> Double {
        guard values.count > 1 else { return 0 }
        let m = mean(values)
        return sqrt(values.reduce(0) { $0 + ($1 - m) * ($1 - m) } / Double(values.count - 1))
    }

    /// Needs at least three values.
    public static func baseline(_ values: [Double]) -> Baseline? {
        guard values.count >= 3 else { return nil }
        return Baseline(mean: mean(values), sd: standardDeviation(values), count: values.count)
    }

    public static func median(_ values: [Double]) -> Double {
        guard !values.isEmpty else { return 0 }
        let sorted = values.sorted(), middle = sorted.count / 2
        return sorted.count % 2 == 1 ? sorted[middle] : (sorted[middle - 1] + sorted[middle]) / 2
    }

    /// Where most days fall: from the 20th to the 80th percentile. Needs a week of values.
    public static func usualRange(_ values: [Double]) -> ClosedRange<Double>? {
        guard values.count >= 7 else { return nil }
        let sorted = values.sorted()
        func percentile(_ p: Double) -> Double {
            let position = p * Double(sorted.count - 1), i = Int(position)
            guard i + 1 < sorted.count else { return sorted[i] }
            return sorted[i] + (sorted[i + 1] - sorted[i]) * (position - Double(i))
        }
        return percentile(0.2)...percentile(0.8)
    }

    public static func logistic(_ x: Double) -> Double {
        1 / (1 + exp(-x))
    }

    public static func clamp(_ value: Double, _ lower: Double, _ upper: Double) -> Double {
        min(max(value, lower), upper)
    }
}

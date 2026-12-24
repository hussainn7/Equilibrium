import Foundation

public struct FactorEffect: Sendable, Hashable, Identifiable {
    public let factor: JournalFactor
    public let averageWith: Double
    public let averageWithout: Double
    public let daysWith: Int
    public let daysWithout: Int

    public var id: JournalFactor { factor }
    /// Recovery points gained or lost on days with this factor.
    public var delta: Double { averageWith - averageWithout }
}

/// Compares recovery on days with a factor and days without it. Only days you
/// logged are used, since an empty day says nothing about what you did.
public enum JournalEngine {
    public static let minimumDays = 3

    public static func effects(entries: [String: JournalEntry], recoveryByDay: [String: Int]) -> [FactorEffect] {
        let logged = entries.values.compactMap { entry in
            recoveryByDay[entry.date].map { (entry.factors, Double($0)) }
        }
        return JournalFactor.allCases.compactMap { factor in
            let with = logged.filter { $0.0.contains(factor) }.map(\.1)
            let without = logged.filter { !$0.0.contains(factor) }.map(\.1)
            guard with.count >= minimumDays, without.count >= minimumDays else { return nil }
            return FactorEffect(
                factor: factor, averageWith: Stats.mean(with), averageWithout: Stats.mean(without),
                daysWith: with.count, daysWithout: without.count
            )
        }
        .sorted { $0.delta < $1.delta }
    }
}

import Foundation

public enum BalanceState: String, Codable, Sendable, CaseIterable {
    /// Load is below today's range: there is room to do more.
    case room
    /// Load sits inside today's range.
    case balanced
    /// Load is above today's range.
    case over
    /// Not enough data to give a range.
    case unknown
}

public enum LoadTrend: String, Codable, Sendable {
    case easing, steady, building, spiking
}

public struct BalanceResult: Sendable, Hashable {
    public let state: BalanceState
    public let load: Double
    /// The range of load to aim for today, on the 0–100 scale.
    public let targetLow: Double
    public let targetHigh: Double
    /// Average daily load over the last 28 days.
    public let typicalLoad: Double?
    /// Last 7 days ÷ last 28 days.
    public let weekRatio: Double?
    public let trend: LoadTrend?

    public var target: ClosedRange<Double> { targetLow...targetHigh }
    public var isAboveTypical: Bool { load >= typical }
    public var isRangeAboveTypical: Bool { targetLow > typical }
    public var isRangeBelowTypical: Bool { targetHigh < typical }

    private var typical: Double { typicalLoad ?? BalanceEngine.defaultTypicalLoad }
}

/// The idea the app is named after: how much you put on your body should follow how
/// well it has recovered. Recovery sets a range for today's load, scaled to what is
/// usual for you.
public enum BalanceEngine {
    static let defaultTypicalLoad = 40.0
    static let halfWidth = 9.0

    /// - Parameters:
    ///   - recovery: today's recovery, 1–99.
    ///   - load: today's load so far.
    ///   - previousLoads: loads of the days before today, oldest first; up to 28 are used.
    public static func compute(recovery: Int?, load: Double, previousLoads: [Double]) -> BalanceResult {
        let month = Array(previousLoads.suffix(28))
        let typical = month.count >= 5 ? Stats.mean(month) : nil

        // The average includes rest days, so a well-recovered day has to allow clearly more
        // than average, and a poor one clearly less.
        let factor = recovery.map { 0.3 + 1.5 * Double($0) / 100 } ?? 1
        let center = Stats.clamp((typical ?? defaultTypicalLoad) * factor, 15, 85)
        let low = max(5, center - halfWidth)
        let high = min(95, center + halfWidth)

        // Compared as they are shown: a load of 66 is inside a range of 66–84.
        let state: BalanceState
        if recovery == nil {
            state = .unknown
        } else if load.rounded() < low.rounded() {
            state = .room
        } else if load.rounded() > high.rounded() {
            state = .over
        } else {
            state = .balanced
        }

        var ratio: Double?
        var trend: LoadTrend?
        if month.count >= 14, let typical, typical > 1 {
            let r = Stats.mean(Array(month.suffix(7))) / typical
            ratio = r
            trend = r > 1.5 ? .spiking : (r > 1.15 ? .building : (r < 0.8 ? .easing : .steady))
        }

        return BalanceResult(
            state: state, load: load, targetLow: low, targetHigh: high,
            typicalLoad: typical, weekRatio: ratio, trend: trend
        )
    }
}

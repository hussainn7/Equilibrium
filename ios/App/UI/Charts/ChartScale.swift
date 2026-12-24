import Foundation

/// The values a chart covers from bottom to top, and the ones that get a label.
struct ChartScale: Equatable {
    let low: Double
    let high: Double
    let ticks: [Double]

    /// 0 at the bottom, 1 at the top. Values off the scale rest on its edge.
    func position(_ value: Double) -> Double {
        guard high > low else { return 0.5 }
        return Stats.clamp((value - low) / (high - low), 0, 1)
    }

    /// A scale that starts and ends on a labelled value and has two or three steps.
    /// `finest` is the smallest step whose labels still differ once rounded.
    static func fitting(_ values: [Double], band: ClosedRange<Double>? = nil, finest: Double = 1) -> ChartScale {
        let all = values + (band.map { [$0.lowerBound, $0.upperBound] } ?? [])
        guard var low = all.min(), var high = all.max() else { return covering(0...100) }
        // A steady week should look steady, so the scale never zooms in on tiny changes.
        let least = max(finest * 2, abs(low + high) / 2 * 0.08)
        if high - low < least {
            let middle = (low + high) / 2
            low = middle - least / 2
            high = middle + least / 2
        }
        let step = steps.first { step in
            step >= finest && (high / step).rounded(.up) - (low / step).rounded(.down) <= 3
        } ?? high - low
        let first = (low / step).rounded(.down), last = (high / step).rounded(.up)
        return ChartScale(
            low: first * step, high: last * step, ticks: stride(from: first, through: last, by: 1).map { $0 * step }
        )
    }

    /// A fixed scale with labels at round values.
    static func covering(_ domain: ClosedRange<Double>, step: Double? = nil) -> ChartScale {
        let span = domain.upperBound - domain.lowerBound
        let step = step ?? steps.first { span / $0 <= 3 } ?? span
        guard step > 0 else { return ChartScale(low: domain.lowerBound, high: domain.upperBound, ticks: [domain.lowerBound]) }
        let first = (domain.lowerBound / step).rounded(.up), last = (domain.upperBound / step).rounded(.down)
        return ChartScale(
            low: domain.lowerBound, high: domain.upperBound,
            ticks: first <= last ? stride(from: first, through: last, by: 1).map { $0 * step } : []
        )
    }

    /// Sleep, in minutes: from nothing up to the first even hour above the longest night.
    static func hours(_ minutes: [Double]) -> ChartScale {
        let top = max(480, minutes.max() ?? 0)
        let step: Double = top > 960 ? 480 : 240
        return covering(0...(top / 120).rounded(.up) * 120, step: step)
    }

    /// Something counted from zero, such as steps.
    static func fromZero(_ values: [Double]) -> ChartScale {
        let fitted = fitting([0] + values)
        return ChartScale(low: 0, high: fitted.high, ticks: fitted.ticks.filter { $0 >= 0 })
    }

    private static let steps: [Double] = [
        0.1, 0.2, 0.5, 1, 2, 5, 10, 20, 25, 50, 100, 200, 500, 1000, 2000, 2500, 5000, 10000, 20000, 50000,
    ]
}

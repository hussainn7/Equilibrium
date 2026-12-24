import SwiftUI

/// Usual bed and wake times on weekdays and at weekends, on one ruler of the night.
struct WeekHoursChart: View {
    let week: WeekHours

    @ScaledMetric(relativeTo: .footnote) private var textSize = 13.0
    private var text: CGFloat { min(textSize, ChartFrame.largestText) }

    /// From the earliest bedtime to the latest wake time, with a little air.
    private var scale: ChartScale {
        let parts = [week.weekdays, week.weekends]
        let low = parts.map { min($0.hours.bed, $0.usual?.bed.lowerBound ?? $0.hours.bed) }.min() ?? -60
        let high = parts.map { max($0.hours.wake, $0.usual?.wake.upperBound ?? $0.hours.wake) }.max() ?? 420
        return .covering(low - 25...max(high, low + 60) + 25, step: 120)
    }

    var body: some View {
        let scale = scale
        VStack(alignment: .leading, spacing: 16) {
            row("Weekdays", week.weekdays, scale)
            row("Weekends", week.weekends, scale)
            axis(scale)
        }
        .accessibilityElement(children: .combine)
    }

    private func row(_ name: String, _ part: WeekHours.Part, _ scale: ChartScale) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            ViewThatFits(in: .horizontal) {
                HStack(alignment: .firstTextBaseline, spacing: 12) {
                    Text(name).type(.row).fixedSize()
                    Spacer(minLength: 0)
                    times(part).fixedSize()
                }
                VStack(alignment: .leading, spacing: 2) {
                    Text(name).type(.row)
                    times(part)
                }
            }
            GrowsIn { growth in
                Canvas { ctx, size in
                    func x(_ minutes: Double) -> CGFloat { size.width * scale.position(minutes) }
                    let middle = size.height / 2
                    if let usual = part.usual {
                        for range in [usual.bed, usual.wake] {
                            let left = x(range.lowerBound), right = x(range.upperBound)
                            ctx.bar(left, 1, right - left, size.height - 2, Palette.band)
                            for edge in [left, right] { ctx.bar(edge - 0.5, 1, 1, size.height - 2, Palette.spiritEdge) }
                        }
                    }
                    let bed = x(part.hours.bed), wake = bed + (x(part.hours.wake) - bed) * growth
                    ctx.bar(bed, middle - 2.5, wake - bed, 5, Palette.steel)
                    for end in [bed, wake] { ctx.bar(end - 0.8, middle - 8, 1.6, 16, Palette.ink) }
                }
            }
            .frame(height: 22)
            .accessibilityHidden(true)
        }
    }

    private func times(_ part: WeekHours.Part) -> some View {
        Text("\(ClockHours.time(part.hours.bed)) – \(ClockHours.time(part.hours.wake))").type(.row, weight: 600)
    }

    private func axis(_ scale: ChartScale) -> some View {
        Canvas { ctx, size in
            ctx.bar(0, 0, size.width, 1, Palette.ink)
            var taken: CGFloat = -.infinity
            for tick in scale.ticks {
                let x = size.width * scale.position(tick), label = ClockHours.axis(tick)
                ctx.bar(x - 0.5, 0, 1, 7, Palette.tick)
                let width = ChartFrame.width(of: label, text), left = min(max(x - width / 2, 0), size.width - width)
                guard left > taken + 8 else { continue }
                taken = left + width
                ctx.text(label, text, at: CGPoint(x: left, y: 11), anchor: .topLeading)
            }
        }
        .frame(height: 14 + text)
        .accessibilityHidden(true)
    }
}

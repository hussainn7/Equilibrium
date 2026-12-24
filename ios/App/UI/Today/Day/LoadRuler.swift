import SwiftUI

/// The load as a ruler: one line per point, long ones for workouts and short ones for the
/// rest of the day.
struct LoadRuler: View {
    let shares: [LoadShare]
    let typical: Double?
    var growth: CGFloat = 1

    @Environment(\.displayScale) private var displayScale
    @ScaledMetric(relativeTo: .footnote) private var textSize = 13.0

    private var axis: CGFloat { min(textSize, 19) }
    private var top: CGFloat { shares.contains(where: \.isWorkout) ? axis + 14 : 4 }
    private let long: CGFloat = 46
    private let short: CGFloat = 20

    var body: some View {
        Canvas { ctx, size in
            let baseline = top + long, unit = size.width / 100
            func fill(_ x: CGFloat, _ y: CGFloat, _ width: CGFloat, _ height: CGFloat, _ color: Color) {
                ctx.fill(Path(CGRect(x: x, y: y, width: width, height: height)), with: .color(color))
            }
            func label(_ text: String, _ color: Color = Palette.ink2, _ weight: CGFloat = 500) -> GraphicsContext.ResolvedText {
                ctx.resolve(Text(text).font(Typeface.fixed(axis, weight: weight)).foregroundColor(color))
            }

            var point = 0, free: CGFloat = 0
            for share in ordered where share.points > 0 {
                let from = CGFloat(point) * unit, to = CGFloat(point + share.points) * unit
                let length = (share.isWorkout ? long : short) * growth
                for i in point..<(point + share.points) {
                    let x = ((CGFloat(i) + 0.5) * unit * displayScale).rounded() / displayScale
                    fill(x - 0.85, baseline - length, 1.7, length, share.isWorkout ? Palette.steel : Palette.steel2)
                }
                point += share.points
                guard share.isWorkout else { continue }

                var bracket = Path()
                let y = top - 7, left = from + 0.6, right = max(to - 0.6, from + 6)
                bracket.addLines([CGPoint(x: left, y: y + 5), CGPoint(x: left, y: y), CGPoint(x: right, y: y), CGPoint(x: right, y: y + 5)])
                ctx.stroke(bracket, with: .color(Palette.ink), lineWidth: 1.4)
                let name = label(share.name, Palette.ink, 600), half = name.measure(in: size).width / 2
                let middle = min(max((left + right) / 2, half), size.width - half)
                if middle - half >= free {
                    ctx.draw(name, at: CGPoint(x: middle, y: y - 3), anchor: .bottom)
                    free = middle + half + 8
                }
            }

            fill(0, baseline - 0.6, size.width, 1.2, Palette.ink)
            for mark in stride(from: 0, through: 100, by: 5) {
                let isMajor = mark % 10 == 0
                fill(min(CGFloat(mark) * unit, size.width - 1) - 0.4, baseline, isMajor ? 1.25 : 0.9, isMajor ? 8 : 4, Palette.tick)
            }
            let under = baseline + 15, low = label("0"), high = label("100")
            ctx.draw(low, at: CGPoint(x: 0, y: under), anchor: .topLeading)
            ctx.draw(high, at: CGPoint(x: size.width, y: under), anchor: .topTrailing)
            // The long mark says what it is, like the one under the vial.
            let place = CGFloat(typical ?? 50) * unit, words = label(typical == nil ? "50" : "Typical day")
            if typical != nil { fill(place - 1.2, baseline, 2.4, 13, Palette.ink) }
            let half = words.measure(in: size).width / 2
            let left = low.measure(in: size).width + 8 + half, right = size.width - high.measure(in: size).width - 8 - half
            ctx.draw(words, at: CGPoint(x: min(max(place, left), right), y: under), anchor: .top)
        }
        .frame(height: top + long + axis + 20)
        .accessibilityHidden(true)
    }

    /// The day itself comes first, workouts stand on top of it.
    private var ordered: [LoadShare] { shares.filter { !$0.isWorkout } + shares.filter(\.isWorkout) }
}

/// Minutes as lines: one line stands for the same time in every row, and harder work gets
/// longer lines.
struct ZoneLines: View {
    let zone: ZoneTime
    /// Minutes per line.
    let step: Double
    /// Minutes across the whole width.
    let span: Double
    var growth: CGFloat = 1

    @Environment(\.displayScale) private var displayScale

    static let height: CGFloat = 26

    var body: some View {
        Canvas { ctx, size in
            func x(_ minutes: Double) -> CGFloat { min(minutes / span, 1) * size.width }
            let baseline = size.height - 1
            if let usual = zone.usual, usual.upperBound >= 1 {
                let left = x(usual.lowerBound), right = max(x(usual.upperBound), left + 2)
                ctx.fill(Path(CGRect(x: left, y: 0, width: right - left, height: baseline)), with: .color(Palette.band))
                for edge in [left, right] {
                    ctx.fill(Path(CGRect(x: edge - 0.5, y: 0, width: 1, height: baseline)), with: .color(Palette.spiritEdge.opacity(0.75)))
                }
            }
            let count = zone.minutes > 0 ? max(1, Int((zone.minutes / step).rounded())) : 0
            let length = (7 + CGFloat(zone.id) * 3.2) * growth
            for i in 0..<count {
                let place = ((x((Double(i) + 0.5) * step)) * displayScale).rounded() / displayScale
                ctx.fill(Path(CGRect(x: place - 0.85, y: baseline - length, width: 1.7, height: length)), with: .color(Palette.steel))
            }
            ctx.fill(Path(CGRect(x: 0, y: baseline - 0.4, width: size.width, height: 1)), with: .color(Palette.ink))
        }
        .frame(height: Self.height)
        .accessibilityHidden(true)
    }
}

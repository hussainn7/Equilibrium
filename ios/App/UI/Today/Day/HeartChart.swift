import SwiftUI

/// Heart rate from midnight to midnight: one line per ten minutes from the lowest to the
/// highest value, over the band where it usually is at that time.
struct HeartChart: View {
    let heart: HeartDay
    let workouts: [Workout]
    let midnight: Date
    /// Minutes since midnight, only for today.
    var now: Double?
    var growth: CGFloat = 1
    /// 0…1 along the day while a finger reads the chart.
    var cursor: CGFloat?

    @Environment(\.displayScale) private var displayScale
    @ScaledMetric(relativeTo: .footnote) private var textSize = 13.0

    /// Room for the values on the right.
    static let scaleWidth: CGFloat = 36

    private var axis: CGFloat { min(textSize, 19) }
    private var top: CGFloat { workouts.isEmpty ? 8 : axis + 9 }
    private let plot: CGFloat = 118
    private var height: CGFloat { top + plot + axis + 15 }

    var body: some View {
        Canvas { ctx, size in
            let width = size.width - Self.scaleWidth, bottom = top + plot
            let low = min(40, (heart.lowest ?? 40) - 4), high = max(170, (heart.peak ?? 170) + 6)
            func y(_ bpm: Double) -> CGFloat { bottom - (bpm - low) / (high - low) * plot }
            func x(_ minute: Double) -> CGFloat { minute / 1440 * width }

            if let usual = heart.usual { draw(usual, ctx, x, y) }
            for bpm in stride(from: 50.0, through: high, by: 50) {
                fill(ctx, 0, y(bpm) - 0.4, width, 0.8, Palette.line)
                ctx.draw(label("\(Int(bpm))"), at: CGPoint(x: size.width, y: y(bpm)), anchor: .trailing)
            }
            for (i, line) in heart.lines.enumerated() {
                guard let line else { continue }
                let middle = snap(x((Double(i) + 0.5) * Double(HeartDay.step)))
                let length = max(2.5, y(line.low) - y(line.high)) * growth
                fill(ctx, middle - 0.75, y(line.low) - length, 1.5, length, Palette.steel)
            }
            drawWorkouts(ctx, x, y, width: width, high: high)
            if let now, now < 1435, cursor == nil { drawNow(ctx, x(now), bottom, width) }
            drawHours(ctx, width, bottom)
            if let cursor { fill(ctx, snap(cursor * width) - 0.5, top - 4, 1, plot + 4, Palette.steel) }
        }
        .frame(height: height)
        .accessibilityHidden(true)
    }

    private func draw(_ band: HeartBand, _ ctx: GraphicsContext, _ x: (Double) -> CGFloat, _ y: (Double) -> CGFloat) {
        var run: [(x: CGFloat, low: CGFloat, high: CGFloat)] = []
        func close() {
            defer { run = [] }
            guard run.count > 1 else { return }
            var top = Path(), bottom = Path(), area = Path()
            top.addLines(run.map { CGPoint(x: $0.x, y: $0.high) })
            bottom.addLines(run.map { CGPoint(x: $0.x, y: $0.low) })
            area.addLines(run.map { CGPoint(x: $0.x, y: $0.high) } + run.reversed().map { CGPoint(x: $0.x, y: $0.low) })
            ctx.fill(area, with: .color(Palette.band))
            for edge in [top, bottom] { ctx.stroke(edge, with: .color(Palette.spiritEdge.opacity(0.75)), lineWidth: 1) }
        }
        for (i, part) in band.parts.enumerated() {
            guard let part else { close(); continue }
            let start = Double(i * HeartBand.step), middle = start + Double(HeartBand.step) / 2
            // The band reaches from edge to edge, not from the middle of the first half hour.
            let place = i == 0 ? 0 : (i == band.parts.count - 1 ? 1440 : middle)
            run.append((x(place), y(part.low), y(part.high)))
        }
        close()
    }

    private func drawWorkouts(_ ctx: GraphicsContext, _ x: (Double) -> CGFloat, _ y: (Double) -> CGFloat, width: CGFloat, high: Double) {
        var free: CGFloat = 0
        for workout in workouts.sorted(by: { $0.start < $1.start }) {
            let start = workout.start.timeIntervalSince(midnight) / 60, end = workout.end.timeIntervalSince(midnight) / 60
            let covered = heart.lines.enumerated().compactMap { i, line -> Double? in
                let minute = Double(i * HeartDay.step)
                return minute + Double(HeartDay.step) > start && minute < end ? line?.high : nil
            }
            let left = max(0, x(start) - 1.5), right = min(width, max(x(end) + 1.5, left + 7))
            let ceiling = max(top, y(covered.max() ?? workout.averageHR ?? 120) - 13)
            var bracket = Path()
            bracket.addLines([
                CGPoint(x: left, y: ceiling + 6), CGPoint(x: left, y: ceiling), CGPoint(x: right, y: ceiling), CGPoint(x: right, y: ceiling + 6),
            ])
            ctx.stroke(bracket, with: .color(Palette.ink), lineWidth: 1.4)

            let name = label(workout.name, color: Palette.ink, weight: 600), half = ctx.resolve(name).measure(in: CGSize(width: width, height: 60)).width / 2
            let middle = min(max((left + right) / 2, half), width - half)
            // Two workouts close together: the second keeps its bracket and leaves its name to the list.
            guard middle - half >= free else { continue }
            ctx.draw(name, at: CGPoint(x: middle, y: ceiling - 4), anchor: .bottom)
            free = middle + half + 8
        }
    }

    private func drawNow(_ ctx: GraphicsContext, _ x: CGFloat, _ bottom: CGFloat, _ width: CGFloat) {
        var line = Path()
        line.move(to: CGPoint(x: x, y: top))
        line.addLine(to: CGPoint(x: x, y: bottom))
        ctx.stroke(line, with: .color(Palette.steel), style: StrokeStyle(lineWidth: 1, dash: [2, 3]))
        guard x + 50 < width, workouts.isEmpty else { return }
        ctx.draw(label("Now", color: Palette.steel, weight: 650), at: CGPoint(x: x + 7, y: top + axis * 0.75), anchor: .leading)
    }

    private func drawHours(_ ctx: GraphicsContext, _ width: CGFloat, _ bottom: CGFloat) {
        fill(ctx, 0, bottom - 0.6, width, 1.2, Palette.ink)
        for hour in 0...24 {
            let isMajor = hour % 6 == 0, x = CGFloat(hour) / 24 * width
            fill(ctx, x - (isMajor ? 0.6 : 0.45), bottom, isMajor ? 1.25 : 0.9, isMajor ? 8 : 4, Palette.tick)
            // Large text keeps the first, the middle and the last hour.
            guard isMajor, axis < 17 || hour % 12 == 0 else { continue }
            let anchor: UnitPoint = hour == 0 ? .topLeading : (hour == 24 ? .topTrailing : .top)
            ctx.draw(label(Clock.hour(hour)), at: CGPoint(x: x, y: bottom + 10), anchor: anchor)
        }
    }

    // MARK: Helpers

    private func label(_ text: String, color: Color = Palette.ink2, weight: CGFloat = 500) -> Text {
        Text(text).font(Typeface.fixed(axis, weight: weight)).foregroundColor(color)
    }

    private func fill(_ ctx: GraphicsContext, _ x: CGFloat, _ y: CGFloat, _ width: CGFloat, _ height: CGFloat, _ color: Color) {
        ctx.fill(Path(CGRect(x: x, y: y, width: width, height: height)), with: .color(color))
    }

    private func snap(_ x: CGFloat) -> CGFloat { (x * displayScale).rounded() / displayScale }
}

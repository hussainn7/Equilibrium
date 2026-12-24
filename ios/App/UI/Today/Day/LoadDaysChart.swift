import SwiftUI

/// Load against the range of each day. The bubble is the load; the lit block between two
/// marks is what suited that day.
struct LoadDaysChart: View {
    /// Oldest first; nil for a day without data.
    let days: [(key: String, day: DaySummary?)]
    let typical: Double?
    let today: String
    var showsNumbers = true
    var growth: CGFloat = 1
    /// The day under the finger.
    var selected: String?

    @ScaledMetric(relativeTo: .footnote) private var textSize = 13.0

    static let scaleWidth: CGFloat = 36
    private let plot: CGFloat = 160
    private var axis: CGFloat { min(textSize, 17) }

    var body: some View {
        Canvas { ctx, size in
            let width = size.width - Self.scaleWidth, cell = width / CGFloat(max(days.count, 1)), top: CGFloat = 8, bottom = top + plot
            func y(_ load: Double) -> CGFloat { bottom - min(max(load, 0), 100) / 100 * plot }
            func fill(_ x: CGFloat, _ y: CGFloat, _ width: CGFloat, _ height: CGFloat, _ color: Color) {
                ctx.fill(Path(CGRect(x: x, y: y, width: width, height: height)), with: .color(color))
            }
            func label(_ text: String, _ color: Color = Palette.ink2, _ weight: CGFloat = 500) -> Text {
                Text(text).font(Typeface.fixed(axis, weight: weight)).foregroundColor(color)
            }

            for load in [0.0, 50, 100] {
                fill(0, y(load) - (load == 0 ? 0.6 : 0.4), width, load == 0 ? 1.2 : 0.8, load == 0 ? Palette.ink : Palette.line)
                if showsNumbers { ctx.draw(label("\(Int(load))"), at: CGPoint(x: size.width, y: y(load)), anchor: .trailing) }
            }
            if let typical {
                var line = Path()
                line.move(to: CGPoint(x: 0, y: y(typical)))
                line.addLine(to: CGPoint(x: width, y: y(typical)))
                ctx.stroke(line, with: .color(Palette.ink), style: StrokeStyle(lineWidth: 1, dash: [1.5, 3.5]))
            }
            for (i, item) in days.enumerated() {
                let x = (CGFloat(i) + 0.5) * cell, half = min(cell * 0.32, 13), isLast = i == days.count - 1
                if let day = item.day {
                    if day.balance.state != .unknown {
                        let middle = (y(day.balance.targetHigh) + y(day.balance.targetLow)) / 2
                        let reach = (y(day.balance.targetLow) - y(day.balance.targetHigh)) / 2 * growth
                        fill(x - half, middle - reach, 2 * half, 2 * reach, Palette.spirit)
                        for mark in [middle - reach, middle + reach] { fill(x - half - 2, mark - 0.75, 2 * half + 4, 1.5, Palette.ink) }
                    }
                    if VialReading(day).load != nil {
                        let load = bottom - (bottom - y(day.load.score)) * growth
                        let bubble = BubbleShape().path(in: CGRect(x: x - 6.5, y: load - 4.75, width: 13, height: 9.5))
                        ctx.fill(bubble, with: .color(Palette.air))
                        ctx.stroke(bubble, with: .color(Palette.rim), lineWidth: 1.4)
                    }
                }
                let isOn = selected.map { $0 == item.key } ?? isLast
                if isLast || days.count <= 7 || axis <= 14 || i % 2 == (days.count - 1) % 2 {
                    ctx.draw(
                        label(Self.initial(item.key, wide: days.count <= 7), isOn ? Palette.ink : Palette.ink2, isOn ? 650 : 500),
                        at: CGPoint(x: x, y: bottom + 12), anchor: .top
                    )
                }
                if item.key == selected { fill(x - 0.5, top - 4, 1, plot + 4, Palette.steel) }
            }
            if let last = days.last, last.key == today, selected == nil {
                let x = (CGFloat(days.count) - 0.5) * cell
                var pointer = Path()
                pointer.addLines([CGPoint(x: x, y: bottom + 2), CGPoint(x: x + 4.5, y: bottom + 9), CGPoint(x: x - 4.5, y: bottom + 9)])
                ctx.fill(pointer, with: .color(Palette.steel))
            }
        }
        .frame(height: plot + axis + 24)
        .accessibilityHidden(true)
    }

    private static func initial(_ key: String, wide: Bool) -> String {
        DayKey.date(from: key)?.formatted(.dateTime.weekday(wide ? .abbreviated : .narrow)) ?? ""
    }
}

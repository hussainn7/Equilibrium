import SwiftUI

/// The load of each day against the range that suited that day.
struct LoadRangeChart: View {
    struct Day: Hashable {
        let day: String
        let load: Double?
        /// nil without a night.
        let range: ClosedRange<Double>?
    }

    /// Oldest first, one entry per day.
    let days: [Day]
    var typical: Double?
    var span = 1
    /// Off when scores are hidden.
    var showsNumbers = true
    @Binding var selection: String?

    @Environment(AppModel.self) private var model
    @ScaledMetric(relativeTo: .footnote) private var textSize = 13.0

    private var text: CGFloat { min(textSize, ChartFrame.largestText) }
    private var valueSize: CGFloat { text + 2 }
    private let scale = ChartScale.covering(0...100, step: 50)

    private func label(_ value: Double) -> String {
        if showsNumbers { return "\(Int(value.rounded()))" }
        return value == 0 ? "Easy" : (value == 100 ? "Hard" : "")
    }

    var body: some View {
        let labels = scale.ticks.map(label), axis = ChartDays(days.map(\.day), span: span, today: model.today)
        let footer = ChartDays.height(text: text) + (showsNumbers && days.count <= 8 ? valueSize + 6 : 0)

        GrowsIn { growth in
            Canvas { ctx, canvas in
                let frame = ChartFrame(size: canvas, count: days.count, text: text, labels: labels, footer: footer)
                func y(_ value: Double) -> CGFloat { frame.y(scale.position(value)) }
                ctx.graduate(frame, scale, label: label)
                axis.draw(ctx, frame)

                for (i, day) in days.enumerated() {
                    guard let range = day.range else { continue }
                    drawRange(ctx, frame, x: frame.x(i), from: y(range.lowerBound), to: y(range.upperBound), growth)
                }
                if let typical {
                    var line = Path()
                    line.move(to: CGPoint(x: 0, y: y(typical)))
                    line.addLine(to: CGPoint(x: frame.width, y: y(typical)))
                    ctx.stroke(line, with: .color(Palette.ink), style: StrokeStyle(lineWidth: 1, dash: [1.5, 3.5]))
                }
                if let selection, let i = days.firstIndex(where: { $0.day == selection }) { ctx.hairline(at: frame.x(i), frame) }

                let width = min(18, max(5.5, frame.column * 0.8))
                for (i, day) in days.enumerated() {
                    guard let load = day.load else { continue }
                    let place = CGPoint(x: frame.x(i), y: frame.y(scale.position(load) * growth))
                    ctx.bubble(at: place, width: width, height: width * 0.72, rim: width < 10 ? 1.1 : 1.5)
                    if frame.isWeek, showsNumbers {
                        let below = CGPoint(x: place.x, y: frame.bottom + ChartDays.height(text: text) + 1)
                        ctx.text(label(load), valueSize, weight: 600, color: Palette.ink, at: below, anchor: .top)
                    }
                }
            }
        }
        .frame(height: max(8, text * 0.65) + 176 + footer)
        .overlay {
            GeometryReader { proxy in
                let frame = ChartFrame(size: proxy.size, count: days.count, text: text, labels: labels, footer: footer)
                Scrubber(target: frame.index) { x in
                    let day = x.flatMap { days.isEmpty ? nil : days[frame.index(at: $0)].day }
                    if day != selection { selection = day }
                }
            }
        }
        .accessibilityElement()
        .accessibilityLabel("Load against each day’s range")
        .accessibilityValue(spoken)
    }

    /// A lit block closed by two marks, opening from its middle.
    private func drawRange(_ ctx: GraphicsContext, _ frame: ChartFrame, x: CGFloat, from low: CGFloat, to high: CGFloat, _ growth: CGFloat) {
        let middle = (low + high) / 2, half = (low - high) / 2 * growth
        let block = min(26, frame.column * (frame.isWeek ? 0.6 : 0.78)), mark = min(32, frame.column * (frame.isWeek ? 0.73 : 0.94))
        ctx.bar(x - block / 2, middle - half, block, half * 2, Palette.spirit)
        let thickness: CGFloat = frame.isWeek ? 1.6 : 1.2
        for y in [middle - half, middle + half] { ctx.bar(x - mark / 2, y - thickness / 2, mark, thickness, Palette.ink) }
    }

    private var spoken: String {
        let axis = ChartDays(days.map(\.day), span: span, today: model.today)
        let known = days.filter { $0.load != nil && $0.range != nil }
        guard !known.isEmpty else { return "No ranges yet." }
        guard days.count <= 8, showsNumbers else {
            let over = known.filter { ($0.load ?? 0).rounded() > ($0.range?.upperBound ?? 100).rounded() }.count
            return "Above the range \(over) times out of \(known.count)."
        }
        return known.map { day in
            let range = day.range.map { "range \(label($0.lowerBound)) to \(label($0.upperBound))" } ?? ""
            return "\(axis.name(day.day)): \(day.load.map(label) ?? ""), \(range)."
        }.joined(separator: " ")
    }
}

import SwiftUI

/// One value per day over your usual band. A bubble marks the last day, and a finger on the
/// chart reads off any other.
struct TrendChart: View {
    enum Style {
        /// Something measured, such as resting heart rate.
        case line
        /// Something that adds up over a day, such as sleep: a line from zero for each day.
        case amounts
    }

    /// Oldest first, one entry per day. nil leaves a gap; nothing is drawn across it.
    let points: [(day: String, value: Double?)]
    /// Your usual range.
    var usual: ClosedRange<Double>?
    /// nil fits the scale to the values.
    var domain: ClosedRange<Double>?
    var format: (Double) -> String = { "\(Int($0.rounded()))" }
    /// For VoiceOver, where the axis rounds too much.
    var exact: ((Double) -> String)?
    /// The day under the finger, so the title above can show its value.
    @Binding var selection: String?

    /// What VoiceOver calls the values.
    var name = "Trend"
    var style = Style.line
    /// 7 when each point stands for a week.
    var span = 1
    /// Smallest step between two labels, for values with decimals.
    var finest = 1.0
    /// Takes the place of `domain` when the labels need to sit on certain values.
    var scale: ChartScale?
    /// Writes each value under its day. Only for a week, and only when all of them fit.
    var showsValues = false
    var height: CGFloat = 128

    @Environment(AppModel.self) private var model
    @ScaledMetric(relativeTo: .footnote) private var textSize = 13.0

    private var text: CGFloat { min(textSize, ChartFrame.largestText) }
    private var valueSize: CGFloat { text + 2 }
    private var days: ChartDays { ChartDays(points.map(\.day), span: span, today: model.today) }

    var body: some View {
        let values = points.compactMap(\.value)
        let scale = scale ?? domain.map { .covering($0) }
            ?? (style == .amounts ? .fromZero(values + [usual?.upperBound].compactMap { $0 }) : .fitting(values, band: usual, finest: finest))
        let labels = scale.ticks.map(format), days = days
        let footer = ChartDays.height(text: text) + (showsValues && points.count <= 8 ? valueSize + 6 : 0)
        let size = ChartFrame(size: .zero, count: points.count, text: text, labels: labels, footer: footer)

        GrowsIn { growth in
            Canvas { ctx, canvas in
                let frame = ChartFrame(size: canvas, count: points.count, text: text, labels: labels, footer: footer)
                if let usual {
                    ctx.band(from: frame.y(scale.position(usual.lowerBound)), to: frame.y(scale.position(usual.upperBound)), width: frame.width)
                }
                ctx.graduate(frame, scale, label: format)
                days.draw(ctx, frame)
                drawValues(ctx, frame)
                let places = points.indices.map { i in
                    points[i].value.map { CGPoint(x: frame.x(i), y: frame.y(scale.position($0) * growth)) }
                }
                if style == .line { drawLine(ctx, frame, places) } else { drawAmounts(ctx, frame, places) }
                if let selection, let i = points.firstIndex(where: { $0.day == selection }) {
                    ctx.hairline(at: frame.x(i), frame)
                    if let place = places[i], i != points.count - 1 { dot(ctx, at: place, ringed: true) }
                }
                if let last = places.last, let place = last { ctx.bubble(at: place) }
            }
        }
        .frame(height: size.top + height + footer)
        .overlay {
            GeometryReader { proxy in
                let frame = ChartFrame(size: proxy.size, count: points.count, text: text, labels: labels, footer: footer)
                Scrubber(target: frame.index) { x in
                    let day = x.flatMap { points.isEmpty ? nil : points[frame.index(at: $0)].day }
                    if day != selection { selection = day }
                }
            }
        }
        .accessibilityElement()
        .accessibilityLabel(name)
        .accessibilityValue(spoken)
    }

    // MARK: Drawing

    private func drawLine(_ ctx: GraphicsContext, _ frame: ChartFrame, _ places: [CGPoint?]) {
        var line = Path(), isOpen = false
        for place in places {
            guard let place else { isOpen = false; continue }
            if isOpen { line.addLine(to: place) } else { line.move(to: place) }
            isOpen = true
        }
        ctx.stroke(line, with: .color(Palette.steel), style: StrokeStyle(lineWidth: 2, lineCap: .round, lineJoin: .round))
        for (i, place) in places.enumerated() {
            guard let place else { continue }
            let isAlone = (i == 0 || places[i - 1] == nil) && (i == places.count - 1 || places[i + 1] == nil)
            if frame.isWeek { dot(ctx, at: place, ringed: true) } else if isAlone { dot(ctx, at: place, ringed: false) }
        }
    }

    private func drawAmounts(_ ctx: GraphicsContext, _ frame: ChartFrame, _ places: [CGPoint?]) {
        let width = min(5, max(2, frame.column * 0.36)), cap = min(12, frame.column * 0.72)
        for (i, place) in places.enumerated() {
            guard let place else { continue }
            let isLast = i == places.count - 1
            ctx.bar(place.x - width / 2, place.y, width, max(0, frame.bottom - place.y), isLast ? Palette.steel : Palette.steel2)
            ctx.bar(place.x - cap / 2, place.y - 0.75, cap, 1.5, Palette.ink)
        }
    }

    private func dot(_ ctx: GraphicsContext, at place: CGPoint, ringed: Bool) {
        let radius: CGFloat = ringed ? 4 : 2.5
        let circle = Path(ellipseIn: CGRect(x: place.x - radius, y: place.y - radius, width: radius * 2, height: radius * 2))
        if ringed { ctx.stroke(circle, with: .color(Palette.enamel), lineWidth: 4) }
        ctx.fill(circle, with: .color(Palette.steel))
    }

    private func drawValues(_ ctx: GraphicsContext, _ frame: ChartFrame) {
        guard showsValues, frame.isWeek else { return }
        let words = points.map { $0.value.map(format) ?? "" }
        guard words.allSatisfy({ ChartFrame.width(of: $0, valueSize, weight: 600) < frame.column - 4 }) else { return }
        for (i, word) in words.enumerated() {
            let place = CGPoint(x: frame.x(i), y: frame.bottom + ChartDays.height(text: text) + 1)
            ctx.text(word, valueSize, weight: 600, color: Palette.ink, at: place, anchor: .top)
        }
    }

    // MARK: Speech

    private var spoken: String {
        let format = exact ?? format
        let measured = points.compactMap { point in point.value.map { (day: point.day, value: $0) } }
        guard let first = points.first, let last = measured.last,
              let low = measured.min(by: { $0.value < $1.value }), let high = measured.max(by: { $0.value < $1.value }) else { return "No values yet." }
        var parts = ["Since \(days.name(first.day)).", "\(days.name(last.day)): \(format(last.value))."]
        if measured.count > 1 {
            parts.append("Lowest \(format(low.value)), \(days.name(low.day)). Highest \(format(high.value)), \(days.name(high.day)).")
        }
        if let usual { parts.append("Your usual is \(format(usual.lowerBound)) to \(format(usual.upperBound)).") }
        return parts.joined(separator: " ")
    }
}

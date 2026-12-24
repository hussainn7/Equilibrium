import SwiftUI

/// Bed to wake for each night, over the hours you usually go to bed and get up.
struct BedWakeChart: View {
    private let days: [String]
    private let hours: [ClockHours?]
    private let span: Int
    private let usual: UsualHours?
    @Binding private var selection: String?

    @Environment(AppModel.self) private var model
    @ScaledMetric(relativeTo: .footnote) private var textSize = 13.0

    /// Oldest first, one entry per day; nil leaves a gap. Your usual hours come from the
    /// nights before the last one.
    init(nights: [(day: String, bed: Date, wake: Date)?], selection: Binding<String?> = .constant(nil)) {
        let known = nights.firstIndex { $0 != nil }, day = known.flatMap { nights[$0]?.day }
        let hours = nights.map { night in night.map { ClockHours(day: $0.day, bed: $0.bed, wake: $0.wake) } }
        self.init(
            days: nights.indices.map { DayKey.addDays(day ?? "", $0 - (known ?? 0)) }, hours: hours,
            usual: UsualHours(hours.dropLast().compactMap { $0 }), selection: selection
        )
    }

    /// `span` is 7 when each line is the average of a week.
    init(days: [String], hours: [ClockHours?], usual: UsualHours?, span: Int = 1, selection: Binding<String?> = .constant(nil)) {
        self.days = days
        self.hours = hours
        self.usual = usual
        self.span = span
        _selection = selection
    }

    private var text: CGFloat { min(textSize, ChartFrame.largestText) }

    var body: some View {
        let scale = Self.scale(hours.compactMap { $0 }, usual), labels = scale.ticks.map(ClockHours.axis)
        let footer = ChartDays.height(text: text), axis = ChartDays(days, span: span, today: model.today, todayWord: "Last night")

        GrowsIn { growth in
            Canvas { ctx, canvas in
                let frame = ChartFrame(size: canvas, count: days.count, text: text, labels: labels, footer: footer)
                // Evening at the top, morning at the bottom.
                func y(_ minutes: Double) -> CGFloat { frame.y(1 - scale.position(minutes)) }
                if let usual {
                    for range in [usual.bed, usual.wake] {
                        ctx.band(from: y(range.upperBound), to: y(range.lowerBound), width: frame.width)
                    }
                }
                for (tick, label) in zip(scale.ticks, labels) {
                    ctx.text(label, text, at: CGPoint(x: canvas.width, y: y(tick)), anchor: .trailing)
                }
                axis.draw(ctx, frame)

                let width = min(5, max(2, frame.column * 0.24)), cap = min(12, frame.column * 0.66)
                for (i, night) in hours.enumerated() {
                    guard let night else { continue }
                    let x = frame.x(i), isLast = i == hours.count - 1
                    let line = isLast ? min(7, width * 1.7) : width
                    let bed = y(night.bed), wake = bed + (y(night.wake) - bed) * growth
                    ctx.bar(x - line / 2, bed, line, wake - bed, isLast ? Palette.steel : Palette.steel2)
                    for end in [bed, wake] { ctx.bar(x - cap / 2, end - 0.75, cap, 1.5, Palette.ink) }
                }
                if let selection, let i = days.firstIndex(of: selection) { ctx.hairline(at: frame.x(i), frame) }
            }
        }
        .frame(height: 176 + footer)
        .overlay {
            GeometryReader { proxy in
                let frame = ChartFrame(size: proxy.size, count: days.count, text: text, labels: labels, footer: footer)
                Scrubber(target: frame.index) { x in
                    let day = x.flatMap { days.isEmpty ? nil : days[frame.index(at: $0)] }
                    if day != selection { selection = day }
                }
            }
        }
        .accessibilityElement()
        .accessibilityLabel("Bed and wake times")
        .accessibilityValue(spoken)
    }

    /// Half an hour of air around the earliest bed and the latest wake time.
    private static func scale(_ hours: [ClockHours], _ usual: UsualHours?) -> ChartScale {
        let bed = (hours.map(\.bed) + [usual?.bed.lowerBound].compactMap { $0 }).min() ?? -60
        let wake = (hours.map(\.wake) + [usual?.wake.upperBound].compactMap { $0 }).max() ?? 420
        let span = max(wake - bed, 60)
        return .covering(bed - 20...bed + span + 20, step: span > 960 ? 240 : 120)
    }

    private var spoken: String {
        guard span == 1 else {
            let known = UsualHours(hours.compactMap { $0 })
            return known.map { "On average to bed at \(ClockHours.time($0.averageBed)) and up at \(ClockHours.time($0.averageWake))." } ?? "Not enough weeks yet."
        }
        guard let last = hours.last, let last else { return "No sleep recorded last night." }
        var parts = ["Last night \(ClockHours.time(last.bed)) to \(ClockHours.time(last.wake))."]
        if let usual {
            parts.append("Usually to bed around \(ClockHours.time(usual.averageBed)) and up around \(ClockHours.time(usual.averageWake)).")
        }
        return parts.joined(separator: " ")
    }
}

import SwiftUI

/// The night as a ruler, large: how deep on the left, the time below, and a hairline that
/// tells the stage under the finger.
struct NightChart: View {
    let session: SleepSession
    /// Time and stage under the finger.
    @Binding var reading: ChartReading?

    @ScaledMetric(relativeTo: .footnote) private var textSize = 13.0
    @State private var cursor: CGFloat?

    private let scale: CGFloat = 1.85
    private var text: CGFloat { min(textSize, ChartFrame.largestText) }
    private var night: Night { Night(session) }
    private var isStaged: Bool { session.stages.contains { $0.stage == .deep || $0.stage == .rem } }
    private var names: [SleepStage] { isStaged ? SleepStage.shown : [.light] }

    private func name(_ stage: SleepStage) -> String { isStaged ? stage.label : "Asleep" }

    var body: some View {
        let gutter = (names.map { ChartFrame.width(of: name($0), text) }.max() ?? 0) + 10
        let ruler = NightRuler(night: night, scale: scale)
        let baseline = 12 * scale, bottom = isStaged ? ruler.height - 2 * scale + 1 : baseline + SleepStage.light.lineLength * scale + 1

        VStack(spacing: 0) {
            ZStack(alignment: .topLeading) {
                Canvas { ctx, size in
                    for stage in names {
                        let y = stage == .awake ? 0 : baseline + stage.lineLength * scale
                        if stage != .awake { ctx.bar(gutter, y - 0.375, size.width - gutter, 0.75, Palette.line) }
                        // "Awake" hangs from the top, the others sit on their line.
                        ctx.text(name(stage), text, at: CGPoint(x: 0, y: stage == .awake ? text * 0.6 : min(y, bottom - text * 0.65)), anchor: .leading)
                    }
                }
                GrowsIn { NightRuler(night: night, scale: scale, growth: $0, cursor: cursor) }
                    .padding(.leading, gutter)
                    .overlay { if isStaged { scrubber.padding(.leading, gutter) } }
            }
            .frame(height: bottom, alignment: .top)
            .clipped()
            NightHours(start: session.start, end: session.end).padding(.leading, gutter)
        }
        .accessibilityElement()
        .accessibilityLabel("The night")
        .accessibilityValue(spoken)
    }

    private var scrubber: some View {
        GeometryReader { proxy in
            Scrubber(target: { x in span(at: x / proxy.size.width) ?? -1 }) { x in
                cursor = x.map { min(max($0 / proxy.size.width, 0), 1) }
                reading = cursor.flatMap(read)
            }
        }
    }

    private func moment(_ part: CGFloat) -> Date {
        session.start.addingTimeInterval(session.end.timeIntervalSince(session.start) * min(max(part, 0), 1))
    }

    private func span(at part: CGFloat) -> Int? {
        let time = moment(part)
        return session.stages.firstIndex { $0.start <= time && $0.end > time }
    }

    private func read(_ part: CGFloat) -> ChartReading {
        let time = DayLabel.time(moment(part))
        return ChartReading(day: time, value: span(at: part).map { session.stages[$0].stage.label } ?? "Asleep")
    }

    private var spoken: String {
        let hours = "From \(DayLabel.time(session.start)) to \(DayLabel.time(session.end))."
        guard isStaged else { return hours + " Your band recorded that you were asleep, not how deeply." }
        let minutes = session.stageMinutes
        let stages = SleepStage.shown.reversed().map { "\($0.label) \(BriefEngine.duration(minutes[$0] ?? 0))" }
        return hours + " " + stages.joined(separator: ", ") + "."
    }
}

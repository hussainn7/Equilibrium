import SwiftUI
import WidgetKit

struct WeekWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "Week", provider: ReadingProvider()) { WeekView(reading: $0) }
            .configurationDisplayName("Week")
            .description("Today, and how the last seven days went.")
            .supportedFamilies([.systemLarge])
            .contentMarginsDisabled()
    }
}

private struct WeekView: View {
    let reading: Reading
    @Environment(\.widgetRenderingMode) private var mode

    private static let nameWidth: CGFloat = 38, wordWidth: CGFloat = 62

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            HStack(alignment: .firstTextBaseline) {
                Text(reading.headline).widget(21, 600)
                Spacer(minLength: 10)
                Text(reading.time).widget(14, 500, Palette.ink2)
            }
            .padding(.horizontal, 16)
            .padding(.top, 15)
            .padding(.bottom, 9)
            WidgetVial(reading: reading, size: .medium)
            if let snapshot = reading.snapshot {
                VStack(spacing: 0) {
                    ForEach(snapshot.week, id: \.date) { row($0, snapshot) }
                }
                .background { typicalLine }
                .padding(.horizontal, 16)
                .padding(.top, 4)
                Text(footer(snapshot)).widget(14, 500, Palette.ink2)
                    .padding(.horizontal, 16)
                    .padding(.top, 6)
                    .padding(.bottom, 14)
            } else {
                Spacer()
            }
        }
        .accessibilityElement(children: .combine)
        .widgetURL(URL(string: "equilibrium://today"))
        .housing()
    }

    private func row(_ point: Snapshot.Point, _ snapshot: Snapshot) -> some View {
        let isToday = point.date == DayKey.string(from: reading.date), weight: CGFloat = isToday ? 650 : 500
        let vial = VialReading(
            load: point.load?.rounded(), low: point.low?.rounded() ?? 0, high: point.high?.rounded() ?? 0, typical: snapshot.typicalLoad,
            state: point.low == nil ? .unknown : .known
        )
        return HStack(spacing: 0) {
            Text(DayKey.date(from: point.date)?.formatted(.dateTime.weekday(.abbreviated)) ?? "")
                .widget(14, weight).frame(width: Self.nameWidth, alignment: .leading)
            Group {
                if mode == .fullColor { StaticVial(reading: vial, size: .row) } else { LineVial(reading: vial).frame(height: 18) }
            }
            Text(point.load == nil ? "–" : Words.day(point.state, isToday: isToday))
                .widget(14, weight, isToday ? Palette.ink : Palette.ink2).frame(width: Self.wordWidth, alignment: .trailing)
        }
        .frame(maxHeight: .infinity)
    }

    /// A typical day sits in the middle of every row.
    private var typicalLine: some View {
        HStack(spacing: 0) {
            Color.clear.frame(width: Self.nameWidth)
            Line().stroke(Palette.ink, style: StrokeStyle(lineWidth: 1.2, dash: [1.5, 3])).frame(maxWidth: .infinity)
            Color.clear.frame(width: Self.wordWidth)
        }
    }

    private func footer(_ snapshot: Snapshot) -> String {
        if let need = snapshot.nextNeedMinutes, reading.today != nil {
            return "Aim for \(BriefEngine.duration((need / 5).rounded() * 5)) of sleep tonight"
        }
        return "Dotted line: a typical day"
    }
}

private struct Line: Shape {
    func path(in r: CGRect) -> Path {
        Path { $0.move(to: CGPoint(x: r.midX, y: r.minY)); $0.addLine(to: CGPoint(x: r.midX, y: r.maxY)) }
    }
}

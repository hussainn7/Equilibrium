import SwiftUI
import WidgetKit

struct BalanceWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "Balance", provider: ReadingProvider()) { BalanceView(reading: $0) }
            .configurationDisplayName("Balance")
            .description("How much your body can take today, and how much you have done.")
            .supportedFamilies([.systemSmall, .systemMedium, .accessoryRectangular, .accessoryInline])
            .contentMarginsDisabled()
    }
}

private struct BalanceView: View {
    let reading: Reading
    @Environment(\.widgetFamily) private var family

    var body: some View {
        switch family {
        case .accessoryInline: Text(inline)
        case .accessoryRectangular: BalanceLock(reading: reading)
        case .systemMedium: BalanceMedium(reading: reading)
        default: BalanceSmall(reading: reading)
        }
    }

    private var inline: String {
        guard let s = reading.today, s.state != .unknown, !s.hidesScores else { return reading.headline }
        return "\(reading.headline), \(reading.load) of \(reading.range)"
    }
}

private struct BalanceSmall: View {
    let reading: Reading

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            Text(reading.headline)
                .font(Typeface.fixed(19, weight: 600))
                .foregroundStyle(Palette.ink)
                .lineLimit(2)
                .minimumScaleFactor(0.8)
                .frame(maxHeight: .infinity, alignment: .center)
                .padding(.horizontal, 16)
                .padding(.top, 4)
            WidgetVial(reading: reading, size: .small)
            HStack(alignment: .firstTextBaseline) {
                Text(reading.range).widget(15, 600)
                Spacer(minLength: 6)
                Text(reading.time).widget(13, 500, Palette.ink2)
            }
            .padding(.horizontal, 16)
            .padding(.top, 8)
            .padding(.bottom, 15)
        }
        .accessibilityElement()
        .accessibilityLabel(reading.spoken)
        .widgetURL(URL(string: "equilibrium://today"))
        .housing()
    }
}

private struct BalanceMedium: View {
    let reading: Reading

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            HStack(alignment: .firstTextBaseline) {
                Text(reading.headline).widget(21, 600)
                Spacer(minLength: 10)
                Text(reading.time).widget(14, 500, Palette.ink2)
            }
            .padding(.horizontal, 16)
            .frame(maxHeight: .infinity)
            .padding(.top, 3)
            WidgetVial(reading: reading, size: .medium)
                .accessibilityElement()
                .accessibilityLabel(reading.vial.spoken())
            HStack(alignment: .firstTextBaseline, spacing: 8) {
                value("Recovery", Text(reading.recovery).font(Typeface.fixed(17, weight: 600)), "recovery")
                Spacer(minLength: 0)
                value("Sleep", sleep, "sleep")
                Spacer(minLength: 0)
                value("Load", Text(reading.load).font(Typeface.fixed(17, weight: 600)), "balance")
            }
            .padding(.horizontal, 16)
            .frame(maxHeight: .infinity)
            .padding(.bottom, 3)
        }
        .widgetURL(URL(string: "equilibrium://today"))
        .housing()
    }

    private var sleep: Text {
        reading.today?.sleptMinutes.map { durationText($0, size: 17, weight: 600) } ?? Text("–").font(Typeface.fixed(17, weight: 600))
    }

    @ViewBuilder private func value(_ name: String, _ text: Text, _ link: String) -> some View {
        let label = HStack(alignment: .firstTextBaseline, spacing: 6) {
            Text(name).widget(14, 500, Palette.ink2)
            text.foregroundStyle(Palette.ink).lineLimit(1)
        }
        if let url = URL(string: "equilibrium://\(link)") { Link(destination: url) { label } } else { label }
    }
}

private struct BalanceLock: View {
    let reading: Reading

    var body: some View {
        VStack(alignment: .leading, spacing: 3) {
            Text(reading.headline)
                .font(Typeface.fixed(16, weight: 650)).lineLimit(1).minimumScaleFactor(0.75)
                .widgetAccentable()
            LineVial(reading: reading.vial).frame(height: 23)
            Text([reading.range, reading.time].filter { !$0.isEmpty }.joined(separator: "  "))
                .font(Typeface.fixed(13, weight: 600)).lineLimit(1).minimumScaleFactor(0.75)
                .foregroundStyle(.secondary)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .accessibilityElement()
        .accessibilityLabel(reading.spoken)
        .widgetURL(URL(string: "equilibrium://today"))
        .containerBackground(.clear, for: .widget)
    }
}

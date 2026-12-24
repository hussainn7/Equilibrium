import SwiftUI
import WidgetKit

struct SleepWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "Sleep", provider: ReadingProvider()) { SleepView(reading: $0) }
            .configurationDisplayName("Sleep")
            .description("Last night, and whether it was enough.")
            .supportedFamilies([.systemSmall, .accessoryCircular])
            .contentMarginsDisabled()
    }
}

private struct SleepView: View {
    let reading: Reading
    @Environment(\.widgetFamily) private var family

    private var slept: Double? { reading.today?.sleptMinutes }

    private var verdict: String {
        guard reading.snapshot != nil else { return "Open to connect" }
        guard let s = reading.today, let slept else {
            return reading.isFromEarlierDay ? "Waiting for last night" : "No sleep recorded"
        }
        let words = Words.sleep(slept: slept, need: s.needMinutes)
        return words.prefix(1).uppercased() + words.dropFirst()
    }

    var body: some View {
        Group {
            if family == .accessoryCircular { circle } else { small }
        }
        .accessibilityElement()
        .accessibilityLabel("Sleep. \(slept.map { BriefEngine.duration($0) } ?? "") \(verdict).")
        .widgetURL(URL(string: "equilibrium://sleep"))
    }

    private var small: some View {
        VStack(alignment: .leading, spacing: 0) {
            if let slept {
                durationText(slept, size: 27, weight: 550).foregroundStyle(Palette.ink)
                Text(verdict).widget(14, 500, Palette.ink2)
            } else {
                Text(verdict).font(Typeface.fixed(19, weight: 600)).foregroundStyle(Palette.ink).lineLimit(3)
            }
            Spacer(minLength: 6)
            if let night = reading.today?.night {
                NightRuler(night: night, scale: 0.68, pitch: 3.2)
                HStack {
                    Text(night.start, style: .time).widget(13, 500, Palette.ink2)
                    Spacer(minLength: 4)
                    Text(night.end, style: .time).widget(13, 500, Palette.ink2)
                }
                .padding(.top, 5)
            } else {
                Text(reading.time).widget(13, 500, Palette.ink2)
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
        .padding(.horizontal, 16)
        .padding(.top, 13)
        .padding(.bottom, 14)
        .housing()
    }

    private var circle: some View {
        LockValue(value: slept.map { durationText($0, size: 18, weight: 600) } ?? Text("–"), name: "Sleep")
    }
}

/// One value for the round place on the Lock Screen. No ring: a ring would ask to be closed.
struct LockValue: View {
    let value: Text
    let name: String

    var body: some View {
        ZStack {
            AccessoryWidgetBackground()
            // Fixed places, so that two of these side by side share their lines, and the
            // name stays high enough for the circle to be wide around it.
            value.font(Typeface.fixed(24, weight: 600)).lineLimit(1).minimumScaleFactor(0.6).widgetAccentable()
                .padding(.horizontal, 5)
                .offset(y: -6)
            Text(name).font(Typeface.fixed(10, weight: 650)).lineLimit(1).minimumScaleFactor(0.7).foregroundStyle(.secondary)
                .padding(.horizontal, 7)
                .offset(y: 11)
        }
        .containerBackground(.clear, for: .widget)
    }
}

struct RecoveryWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "Recovery", provider: ReadingProvider()) { reading in
            LockValue(value: Text(reading.recovery), name: "Recovery")
                .accessibilityElement()
                .accessibilityLabel("Recovery \(reading.recovery)")
                .widgetURL(URL(string: "equilibrium://recovery"))
        }
        .configurationDisplayName("Recovery")
        .description("How last night compares with your usual.")
        .supportedFamilies([.accessoryCircular])
    }
}

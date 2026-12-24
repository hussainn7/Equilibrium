import SwiftUI

/// "This week": seven days under each other on the same scale. Tapping one goes to it.
struct WeekPart: View {
    let page: DayPage
    let onSelect: (String) -> Void

    @Environment(\.dynamicTypeSize) private var textSize
    @ScaledMetric(relativeTo: .subheadline) private var nameWidth = 44.0
    @ScaledMetric(relativeTo: .subheadline) private var wordWidth = 66.0

    private var days: [DaySummary] { page.week.compactMap(\.day) }

    var body: some View {
        Part(page.isToday ? "This week" : "That week", trailing: Words.week(days, today: page.isToday ? page.key : "")) {
            VStack(alignment: .leading, spacing: 14) {
                VStack(spacing: 0) {
                    ForEach(page.week) { row($0) }
                }
                ChartKey(items: [(.bubble, "Load"), (.range, "Range that day"), (.typical, "Typical day")])
            }
        }
    }

    @ViewBuilder private func row(_ item: DayPage.WeekDay) -> some View {
        let isShown = item.id == page.key
        Button { onSelect(item.id) } label: {
            Group {
                if textSize.isAccessibilitySize {
                    VStack(spacing: 4) {
                        HStack { name(item, isShown); Spacer(minLength: 8); word(item, isShown) }
                        vial(item)
                    }
                    .padding(.vertical, 8)
                } else {
                    HStack(spacing: 0) {
                        name(item, isShown).frame(width: nameWidth, alignment: .leading)
                        vial(item).frame(maxHeight: .infinity).background { TypicalLine() }
                        word(item, isShown).frame(width: wordWidth, alignment: .trailing)
                    }
                    .frame(height: 40)
                }
            }
            .contentShape(.rect)
        }
        .buttonStyle(WeekRowStyle())
        .disabled(item.day == nil || isShown)
        .accessibilityElement()
        .accessibilityAddTraits(isShown ? .isSelected : .isButton)
        .accessibilityLabel(DayLabel.spoken(item.id, today: page.isToday ? page.key : ""))
        .accessibilityValue(spoken(item))
    }

    private func name(_ item: DayPage.WeekDay, _ isShown: Bool) -> some View {
        Text(DayLabel.weekday(item.id)).type(.label, weight: isShown ? 650 : 500).foregroundStyle(Palette.ink).lineLimit(1)
    }

    private func word(_ item: DayPage.WeekDay, _ isShown: Bool) -> some View {
        Text(item.day.map { Words.day($0.balance.state, isToday: page.isToday && isShown) } ?? "No data")
            .type(.label, weight: isShown ? 650 : 500).foregroundStyle(Palette.ink2).lineLimit(1)
    }

    @ViewBuilder private func vial(_ item: DayPage.WeekDay) -> some View {
        StaticVial(reading: item.day.map(VialReading.init) ?? .empty, size: .row)
    }

    private func spoken(_ item: DayPage.WeekDay) -> String {
        guard let day = item.day else { return "No data" }
        let word = Words.day(day.balance.state, isToday: page.isToday && item.id == page.key)
        guard day.balance.state != .unknown else { return "\(word), load \(Int(day.load.score.rounded()))" }
        return "\(word), load \(Int(day.load.score.rounded())), range \(Int(day.balance.targetLow.rounded())) to \(Int(day.balance.targetHigh.rounded()))"
    }
}

/// A piece of the dotted line for a typical day. The pieces of all rows join into one.
private struct TypicalLine: View {
    var body: some View {
        Canvas { ctx, size in
            var line = Path()
            line.move(to: CGPoint(x: size.width / 2, y: 0))
            line.addLine(to: CGPoint(x: size.width / 2, y: size.height))
            // Ten dashes to a row of 40 points, so the rhythm goes on across rows.
            ctx.stroke(line, with: .color(Palette.ink), style: StrokeStyle(lineWidth: 1.2, dash: [1.5, 2.5]))
        }
        .accessibilityHidden(true)
    }
}

private struct WeekRowStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label.background { if configuration.isPressed { Palette.recess.opacity(0.5).padding(.horizontal, -8) } }
    }
}

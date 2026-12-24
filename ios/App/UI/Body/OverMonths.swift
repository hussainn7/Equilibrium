import SwiftUI

/// The slow values: now against a few months ago. The chosen one is drawn above the table.
struct OverMonths: View {
    let story: BodyStory

    @State private var chosen: BodyValue?
    @State private var selection: String?
    /// Values drawn before; their lines have grown in already.
    @State private var seen: Set<BodyValue> = []
    @Environment(AppModel.self) private var model
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.dynamicTypeSize) private var typeSize
    @ScaledMetric(relativeTo: .body) private var column = 92.0
    @Namespace private var space

    private var value: BodyValue? {
        story.rows.contains { $0.value == chosen } ? chosen : story.leading ?? story.rows.first?.value
    }
    private var isStacked: Bool { typeSize >= .xxxLarge }

    var body: some View {
        if let value {
            Part {
                chart(value)
                table(value)
            }
        }
    }

    // MARK: Chart

    private func chart(_ value: BodyValue) -> some View {
        let points = story.points.map { (day: $0.day, value: value.value($0)) }
        return VStack(alignment: .leading, spacing: 18) {
            ChartTitle(
                title: value.name, idle: story.span > 1 ? "Weekly averages" : "Last 30 days",
                reading: selection.flatMap { day in
                    points.first { $0.day == day }.map {
                        ChartReading(day: ChartDays.name(day, span: story.span, today: model.today), value: $0.value.map(value.text) ?? "No data")
                    }
                },
                widest: "12,345"
            )
            TrendChart(
                points: points, format: value.axis, exact: value.text, selection: $selection, name: value.name,
                style: value.isAmount ? .amounts : .line, span: story.span, finest: value == .vo2Max ? 0.5 : 1
            )
            .id(value)
            .environment(\.hasGrown, seen.contains(value))
            // All of them take their room, so the table stays put when another one is chosen.
            ZStack(alignment: .topLeading) {
                ForEach(story.rows) { row in
                    Prose(row.value.meaning).opacity(row.value == value ? 1 : 0).accessibilityHidden(row.value != value)
                }
            }
        }
    }

    // MARK: Table

    private func table(_ value: BodyValue) -> some View {
        VStack(alignment: .leading, spacing: 0) {
            if !isStacked {
                HStack(spacing: 8) {
                    Text("Averages of 30 days").frame(maxWidth: .infinity, alignment: .leading)
                    if let then = story.thenName { Text(then).frame(width: column, alignment: .trailing) }
                    Text("Now").frame(width: column, alignment: .trailing)
                }
                .type(.axis)
                .foregroundStyle(Palette.ink2)
                .padding(.bottom, 8)
                .accessibilityHidden(true)
            }
            ForEach(story.rows) { row in
                Palette.line.frame(height: 1)
                Button {
                    if row.value != value { seen.insert(value) }
                    withAnimation(reduceMotion ? nil : .easeOut(duration: 0.26)) { chosen = row.value }
                } label: {
                    label(row, isOn: row.value == value)
                }
                .buttonStyle(RowButtonStyle())
                .accessibilityLabel(spoken(row))
                .accessibilityHint("Shows it over the months")
                .accessibilityAddTraits(row.value == value ? .isSelected : [])
            }
        }
        .sensoryFeedback(.selection, trigger: chosen)
    }

    private func label(_ row: BodyStory.Row, isOn: Bool) -> some View {
        Group {
            if isStacked {
                VStack(alignment: .leading, spacing: 2) {
                    Text(row.value.name).type(.row, weight: isOn ? 650 : 500)
                    Text(row.value.text(row.now)).type(.row, weight: 600)
                    if let then = row.then, let name = story.thenName {
                        Text("\(row.value.text(then)) in \(name)").type(.label).foregroundStyle(Palette.ink2)
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            } else {
                HStack(alignment: .firstTextBaseline, spacing: 8) {
                    Text(row.value.name).type(.row, weight: isOn ? 650 : 500).frame(maxWidth: .infinity, alignment: .leading)
                    if story.thenName != nil {
                        Text(row.then.map(row.value.text) ?? "–").type(.row).foregroundStyle(Palette.ink2)
                            .frame(width: column, alignment: .trailing)
                    }
                    Text(row.value.text(row.now)).type(.row, weight: 600).frame(width: column, alignment: .trailing)
                }
                .lineLimit(1)
                .minimumScaleFactor(0.8)
            }
        }
        .multilineTextAlignment(.leading)
        .padding(.vertical, 12)
        .frame(minHeight: 48)
        .overlay(alignment: .leading) {
            if isOn {
                Palette.ink.frame(width: 9, height: 2.4).offset(x: -margin).matchedGeometryEffect(id: "tick", in: space)
            }
        }
    }

    private func spoken(_ row: BodyStory.Row) -> String {
        let then = row.then.flatMap { value in story.thenName.map { ", \(row.value.text(value)) in \($0)" } } ?? ""
        return "\(row.value.name), \(row.value.text(row.now)) now\(then)"
    }
}

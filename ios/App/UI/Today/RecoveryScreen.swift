import SwiftUI

struct RecoveryScreen: View {
    let day: String

    @Environment(AppModel.self) private var model
    @Environment(Router.self) private var router
    @Environment(\.dynamicTypeSize) private var typeSize
    @State private var story: RecoveryStory?
    @State private var selection: String?

    private var isToday: Bool { day == model.today }
    private var hidesScores: Bool { model.settings.hideScores }

    var body: some View {
        DetailScreen(title: "Recovery", day: day) {
            if let story {
                head(story)
                if !story.movers.isEmpty { movers(story) }
                if story.points.filter({ $0.value != nil }).count > 1 { month(story) }
                method(story)
                Button { router.sheet = .ask(day: day, topic: .recovery) } label: { LineLabel("Ask about your recovery") }
                    .buttonStyle(RowButtonStyle())
            }
        }
        .onChange(of: model.summaries, initial: true) {
            story = RecoveryStory(key: day, day: model.summary(day), history: model.history(before: day, 30), isToday: isToday)
        }
    }

    // MARK: Parts

    @ViewBuilder private func head(_ story: RecoveryStory) -> some View {
        // Before the third night there is nothing to compare with, so any number would be made up.
        if let result = story.result, result.nightsOfData >= 3, !hidesScores {
            DetailHead(verdict: story.verdict, reason: story.reason) {
                Text("\(result.score)").type(.display)
            } usual: {
                if result.isCalibrating {
                    Text("first estimate")
                } else if let usual = story.usual {
                    Compared("usual", Say.whole(usual.average))
                }
                Text("out of 100")
            }
        } else {
            DetailHead(verdict: story.verdict, reason: story.reason)
        }
    }

    private func movers(_ story: RecoveryStory) -> some View {
        Part("What moved it") {
            VStack(alignment: .leading, spacing: 0) {
                HStack(alignment: .firstTextBaseline) {
                    Text("Biggest effect first")
                    Spacer(minLength: 12)
                    if !typeSize.isAccessibilitySize {
                        HStack {
                            Text("Lowers")
                            Spacer(minLength: 4)
                            Text("Lifts")
                        }
                        .frame(width: 124)
                        .accessibilityHidden(true)
                    }
                }
                .type(.label)
                .foregroundStyle(Palette.ink2)
                .padding(.bottom, 8)
                ForEach(story.movers) { mover in
                    Palette.line.frame(height: 1).accessibilityHidden(true)
                    Button { open(mover.kind) } label: { MoverRow(mover: mover) }.buttonStyle(RowButtonStyle())
                }
            }
            if story.result?.usesHRV == false {
                Prose(MissingWords.recoveryWithoutHRV(source: model.settings.source))
            }
        }
    }

    private func open(_ kind: RecoveryStory.Mover.Kind) {
        switch kind {
        case .sleep: router.open(.sleep(day))
        case .vital(let vital): router.open(.vital(vital, day))
        }
    }

    private func month(_ story: RecoveryStory) -> some View {
        let usual = story.usual?.range
        return Part {
            ChartTitle(
                title: "Last 30 days",
                idle: usual.map { hidesScores ? "" : "Usual \(Say.whole($0.lowerBound))–\(Say.whole($0.upperBound))" } ?? "",
                reading: reading(story)
            )
            TrendChart(
                points: story.points, usual: usual, format: format, selection: $selection, name: "Recovery",
                // Words only make sense against the whole scale.
                scale: hidesScores ? .covering(0...100, step: 50) : nil
            )
            Flow(spacing: 20, lineSpacing: 8) {
                KeyItem("Recovery", KeyMark.line)
                if story.points.last?.value != nil { KeyItem(isToday ? "Today" : "This day", KeyMark.bubble) }
                if usual != nil { KeyItem("Your usual", KeyMark.band) }
            }
        }
    }

    private func format(_ value: Double) -> String {
        hidesScores ? Zone(score: value).word : Say.whole(value)
    }

    private func reading(_ story: RecoveryStory) -> ChartReading? {
        guard let selection else { return nil }
        let value = story.points.first { $0.day == selection }?.value
        return ChartReading(day: DayLabel.short(selection, today: model.today), value: value.map(format) ?? "No night")
    }

    private func method(_ story: RecoveryStory) -> some View {
        Part("How this is worked out") {
            Prose("Each value is compared with your own last 30 nights. HRV counts most, then resting heart rate and sleep, then breathing. If one is missing, the others count for more.")
            Prose("Very low blood oxygen or a skin temperature far above your usual takes a few points off.")
            Prose(Say.source(model.settings.source))
        }
    }
}

extension Zone {
    /// For people who chose words instead of scores.
    var word: String {
        switch self {
        case .low: return "Low"
        case .medium: return "Medium"
        case .high: return "High"
        }
    }
}

private struct MoverRow: View {
    let mover: RecoveryStory.Mover
    @Environment(\.dynamicTypeSize) private var typeSize

    var body: some View {
        HStack(spacing: 12) {
            VStack(alignment: .leading, spacing: 1) {
                Text(mover.name).type(.row)
                ViewThatFits(in: .horizontal) {
                    HStack(alignment: .firstTextBaseline, spacing: 5) {
                        value
                        Text("·").type(.label).foregroundStyle(Palette.ink2)
                        comparison
                    }
                    VStack(alignment: .leading, spacing: 0) {
                        value
                        comparison
                    }
                }
            }
            Spacer(minLength: 0)
            if !typeSize.isAccessibilitySize {
                SmallGauge(value: mover.place, isOpen: mover.place == nil).frame(width: 124)
            }
        }
        .multilineTextAlignment(.leading)
        .padding(.vertical, 8)
        .frame(minHeight: 60)
        .accessibilityElement(children: .combine)
        .accessibilityHint(effect)
    }

    private var value: some View { Text(mover.value).type(.label, weight: 600).foregroundStyle(Palette.ink) }
    private var comparison: some View { Text(mover.comparison).type(.label).foregroundStyle(Palette.ink2) }

    private var effect: String {
        let points = Int(mover.points.rounded())
        return points == 0 ? "Hardly moved recovery" : (points > 0 ? "Lifted recovery" : "Lowered recovery")
    }
}

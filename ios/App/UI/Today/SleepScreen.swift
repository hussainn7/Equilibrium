import SwiftUI

struct SleepScreen: View {
    let day: String

    @Environment(AppModel.self) private var model
    @Environment(Router.self) private var router
    @State private var story: SleepStory?
    @State private var moment: ChartReading?
    @State private var night: String?

    private var isToday: Bool { day == model.today }

    var body: some View {
        DetailScreen(title: "Sleep", day: day) {
            if let story {
                head(story)
                if let session = story.session { theNight(session, story) }
                if !story.naps.isEmpty { naps(story.naps) }
                if story.nights.contains(where: { $0 != nil }) { hours(story) }
                if story.slept != nil { owed(story) }
                need(story)
                Button { router.sheet = .ask(day: day, topic: .sleep) } label: {
                    LineLabel(isToday ? "Ask about last night" : "Ask about this night")
                }
                .buttonStyle(RowButtonStyle())
            }
        }
        .onChange(of: model.summaries, initial: true) {
            story = SleepStory(key: day, day: model.summary(day), history: model.history(before: day, 30), isToday: isToday)
        }
    }

    // MARK: Parts

    @ViewBuilder private func head(_ story: SleepStory) -> some View {
        if let slept = story.slept {
            DetailHead(verdict: story.verdict, reason: story.reason) {
                DurationText(slept, role: .display)
            } usual: {
                if let need = story.need { Compared("needed", need.shortDuration) }
                if let usual = story.usualSleep { Compared("usual", usual.average.shortDuration) }
            }
        } else {
            DetailHead(verdict: story.verdict, reason: story.reason)
        }
    }

    private func theNight(_ session: SleepSession, _ story: SleepStory) -> some View {
        Part {
            ChartTitle(
                title: "Through the night", idle: "\(session.minutesInBed.shortDuration) in bed", reading: moment, widest: "Awake"
            )
            NightChart(session: session, reading: $moment)
            if story.stages.isEmpty {
                Prose("Your band only recorded that you were asleep, not how deeply.")
            } else {
                StageTable(stages: story.stages)
            }
        }
    }

    private func naps(_ naps: [SleepSession]) -> some View {
        Part(naps.count == 1 ? "A nap" : "\(Words.number(naps.count).capitalized) naps") {
            ForEach(naps) { nap in
                ViewThatFits(in: .horizontal) {
                    HStack(alignment: .firstTextBaseline) { napWords(nap) }
                    VStack(alignment: .leading, spacing: 2) { napWords(nap) }
                }
                .accessibilityElement(children: .combine)
            }
            Prose("Naps count towards the sleep you needed.")
        }
    }

    @ViewBuilder private func napWords(_ nap: SleepSession) -> some View {
        Text("\(DayLabel.time(nap.start)) to \(DayLabel.time(nap.end))").type(.row).foregroundStyle(Palette.ink2)
        Spacer(minLength: 8)
        DurationText(nap.minutesAsleep, role: .row, weight: 600)
    }

    private func hours(_ story: SleepStory) -> some View {
        Part {
            VStack(alignment: .leading, spacing: 6) {
                Text(story.hours.map { "Bed at \(ClockHours.time($0.bed)), up at \(ClockHours.time($0.wake))" } ?? "Bed and wake times")
                    .type(.section).accessibilityAddTraits(.isHeader)
                ZStack(alignment: .topLeading) {
                    Prose(story.hoursNote ?? (story.usualHours == nil ? "Your usual hours show up after a week of nights." : "The 14 nights up to this one.")).opacity(night == nil ? 1 : 0)
                    if let night { reading(night, story) }
                }
            }
            BedWakeChart(days: story.days, hours: story.nights, usual: story.usualHours, selection: $night)
            Flow(spacing: 20, lineSpacing: 8) {
                KeyItem("Bed to wake", ChartMark.bedToWake)
                if story.usualHours != nil { KeyItem("Your usual hours", KeyMark.band) }
            }
        }
    }

    private func reading(_ key: String, _ story: SleepStory) -> some View {
        let hours = story.days.firstIndex(of: key).flatMap { story.nights[$0] }
        return HStack(alignment: .firstTextBaseline, spacing: 8) {
            Text(DayLabel.short(key, today: model.today)).type(.row, weight: 400).foregroundStyle(Palette.ink2)
            Text(hours.map { "\(ClockHours.time($0.bed)) to \(ClockHours.time($0.wake))" } ?? "Not recorded").type(.row, weight: 600)
        }
        .lineLimit(1)
        .minimumScaleFactor(0.7)
    }

    private func owed(_ story: SleepStory) -> some View {
        let isEven = story.owed < 20
        return Part("Sleep you still owe", trailing: isEven ? "None" : Say.about(story.owed)) {
            Prose(isEven
                ? "Your last nights gave you what you needed."
                : "Left over from short nights. It fades by itself, so there’s no need to catch up in one go.")
            if isToday, let next = story.nextNeed {
                Text("Aim for \(Say.about(next)) tonight.").type(.row, weight: 600)
            }
        }
    }

    private func need(_ story: SleepStory) -> some View {
        let base = model.settings.sleepNeedMinutes, added = max(0, (story.need ?? base) - base)
        return Part("How your need is worked out") {
            if let need = story.need {
                VStack(spacing: 0) {
                    sum("Your base", Say.duration(base))
                    sum("A part of the sleep you owed", added < 1 ? "nothing" : "+ \(Say.duration(added))")
                    Palette.line.frame(height: 1).padding(.vertical, 6)
                    sum(isToday ? "Needed last night" : "Needed that night", Say.duration(need), weight: 600)
                }
            }
            Prose("Your base is the sleep you need on an ordinary night. You can change it in Settings. A fifth of any sleep you owe is added, at most one hour.")
            Prose(Say.source(model.settings.source))
        }
    }

    private func sum(_ name: String, _ value: String, weight: CGFloat = 500) -> some View {
        HStack(alignment: .firstTextBaseline, spacing: 12) {
            Text(name).type(.row, weight: weight).foregroundStyle(weight == 600 ? Palette.ink : Palette.ink2)
            Spacer(minLength: 0)
            Text(value).type(.row, weight: 600).multilineTextAlignment(.trailing)
        }
        .padding(.vertical, 5)
        .accessibilityElement(children: .combine)
    }
}

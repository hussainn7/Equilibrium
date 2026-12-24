import SwiftUI

/// What changes over weeks rather than days: a page to look things up on.
struct BodyScreen: View {
    @Environment(AppModel.self) private var model
    @Environment(Router.self) private var router
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var story: BodyStory?

    private struct Source: Equatable {
        let summaries: [String: DaySummary]
        let journal: [String: JournalEntry]
        let today: String
    }

    var body: some View {
        ScrollViewReader { screen in
            ScrollView {
                VStack(alignment: .leading, spacing: 0) {
                    if let story { content(story) }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .id("top")
            }
            .onChange(of: router.reselected) {
                guard router.tab == .body else { return }
                withAnimation(reduceMotion ? nil : .easeOut(duration: 0.3)) { screen.scrollTo("top", anchor: .top) }
            }
        }
        .foregroundStyle(Palette.ink)
        .safeAreaInset(edge: .top, spacing: 0) { header }
        .background { EnamelBackground() }
        .environment(\.isOpenTab, router.tab == .body)
        .task(id: Source(summaries: model.summaries, journal: model.journal, today: model.today)) { await read() }
    }

    private var header: some View {
        Text("Body").type(.row, weight: 600).accessibilityAddTraits(.isHeader)
            .dynamicTypeSize(...DynamicTypeSize.accessibility1)
            .frame(maxWidth: .infinity, minHeight: 48, alignment: .leading)
            .padding(.horizontal, margin)
            .background { HeaderBackground() }
    }

    private func read() async {
        let summaries = model.summaries, journal = model.journal, today = model.today
        let result = await Task.detached(priority: .userInitiated) {
            BodyStory(history: TrendHistory(summaries: summaries, today: today), summaries: summaries, journal: journal)
        }.value
        if !Task.isCancelled { story = result }
    }

    // MARK: Parts

    @ViewBuilder private func content(_ story: BodyStory) -> some View {
        DetailHead(verdict: story.headline, reason: story.detail)
        OverMonths(story: story)
        if let vitals = model.summary(model.today)?.vitals, vitals.contains(where: { $0.value != nil }) { vitalsRow(vitals) }
        if let hours = story.hours { yourHours(hours) }
        if !story.sessions.isEmpty { WorkoutList(sessions: story.sessions, summary: story.recentSessions) }
        if !story.notes.isEmpty { NotesHistory(notes: story.notes) }
        Text(Say.source(model.settings.source)).type(.label).foregroundStyle(Palette.ink2)
            .padding(.horizontal, margin)
            .padding(.vertical, 24)
    }

    private func vitalsRow(_ vitals: [VitalReading]) -> some View {
        Button { router.open(.vitals(model.today)) } label: {
            LineLabel(title: "Vitals last night", detail: Words.vitals(vitals)) {
                if vitals.contains(where: { $0.deviation != nil }) { VitalsGlyph(positions: vitals.filter { $0.value != nil }.map(\.deviation)) }
            }
        }
        .buttonStyle(RowButtonStyle())
        .overlay(alignment: .bottom) { EngravedRule() }
        .accessibilityLabel("Vitals last night")
        .accessibilityValue(Words.vitals(vitals))
    }

    private func yourHours(_ hours: WeekHours) -> some View {
        Part("Your hours", trailing: "Last 60 days") {
            Text(hours.sentence).type(.reason).lineSpacing(4).fixedSize(horizontal: false, vertical: true)
            WeekHoursChart(week: hours)
            Flow(spacing: 20, lineSpacing: 8) {
                KeyItem("Average night", ChartMark.bedToWake)
                KeyItem("Where most nights fall", KeyMark.band)
            }
        }
    }
}

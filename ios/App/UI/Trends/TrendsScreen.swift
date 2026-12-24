import SwiftUI

struct TrendsScreen: View {
    @Environment(AppModel.self) private var model
    @Environment(Router.self) private var router
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    @State private var metric = TrendMetric.balance
    @State private var period = TrendPeriod.week
    @State private var comparison: TrendMeasure?
    @State private var history: TrendHistory?
    @State private var effects: [FactorEffect] = []
    @State private var page: TrendPage?
    /// Values looked at before; their charts have grown in already.
    @State private var seen: Set<TrendMetric> = []

    private struct Input: Equatable {
        let metric: TrendMetric
        let period: TrendPeriod
        let comparison: TrendMeasure?
        let history: TrendHistory?
        let hidesScores: Bool
    }

    private struct Source: Equatable {
        let summaries: [String: DaySummary]
        let journal: [String: JournalEntry]
        let today: String
    }

    var body: some View {
        ScrollViewReader { screen in
            ScrollView {
                VStack(alignment: .leading, spacing: 0) {
                    if let page { content(page) }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .id("top")
            }
            .onChange(of: router.reselected) {
                guard router.tab == .trends else { return }
                withAnimation(reduceMotion ? nil : .easeOut(duration: 0.3)) { screen.scrollTo("top", anchor: .top) }
            }
            .onChange(of: metric) { last, _ in
                seen.insert(last)
                comparison = nil
                // Another value is another page, so it starts with its sentence.
                screen.scrollTo("top", anchor: .top)
            }
        }
        .foregroundStyle(Palette.ink)
        .safeAreaInset(edge: .top, spacing: 0) { MetricStrip(selection: $metric) }
        .background { EnamelBackground() }
        .environment(\.isOpenTab, router.tab == .trends)
        .task(id: Source(summaries: model.summaries, journal: model.journal, today: model.today)) { await read() }
        .onChange(of: Input(
            metric: metric, period: period, comparison: comparison, history: history, hidesScores: model.settings.hideScores
        ), initial: true) { _, input in
            page = input.history.map {
                TrendPage(input.metric, input.period, comparison: input.comparison, history: $0, showsScores: !input.hidesScores)
            }
        }
    }

    /// A year of days is reduced to a few numbers each, away from the main thread.
    private func read() async {
        let summaries = model.summaries, today = model.today
        let reduced = await Task.detached(priority: .userInitiated) { TrendHistory(summaries: summaries, today: today) }.value
        guard !Task.isCancelled else { return }
        effects = model.factorEffects.sorted { abs($0.delta) > abs($1.delta) }
        history = reduced
    }

    // MARK: Parts

    @ViewBuilder private func content(_ page: TrendPage) -> some View {
        VStack(alignment: .leading, spacing: 0) {
            Segments(options: TrendPeriod.allCases.map { ($0, $0.label) }, selection: $period)
            VStack(alignment: .leading, spacing: 10) {
                Text(page.story.headline).type(.value).accessibilityAddTraits(.isHeader)
                if let detail = page.story.detail { Text(detail).type(.reason).lineSpacing(4) }
            }
            .fixedSize(horizontal: false, vertical: true)
            .padding(.top, 24)
            if page.hasChart {
                TrendCharts(page: page).id(page.metric).environment(\.hasGrown, seen.contains(page.metric)).padding(.top, 32)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.horizontal, margin)
        .padding(.top, 20)
        .padding(.bottom, 26)
        .overlay(alignment: .bottom) { EngravedRule() }

        if page.hasChart, !page.comparisons.isEmpty { compare(page) }
        if metric == .balance || metric == .recovery { notes }
        Button { router.sheet = .ask(day: model.today, topic: .trends) } label: { LineLabel("Ask about your trends") }
            .buttonStyle(RowButtonStyle())
    }

    private func compare(_ page: TrendPage) -> some View {
        Menu {
            Picker("Compare with", selection: $comparison) {
                ForEach(page.comparisons) { Text($0.name).tag(Optional($0)) }
                Text("Nothing").tag(TrendMeasure?.none)
            }
        } label: {
            LineLabel(title: page.comparison.map { "Compared with \($0.word)" } ?? "Compare with …", showsArrow: false) {
                Icon(.down).foregroundStyle(Palette.tick)
            }
        }
        .buttonStyle(RowButtonStyle())
        .overlay(alignment: .bottom) { EngravedRule() }
    }

    @ViewBuilder private var notes: some View {
        FromYourNotes(effects: Array(effects.prefix(4)), showsScores: !model.settings.hideScores)
        Button { router.sheet = .notes(day: model.today) } label: {
            LineLabel(effects.isEmpty ? "Add a note" : "All your notes")
        }
        .buttonStyle(RowButtonStyle())
        .overlay(alignment: .bottom) { EngravedRule() }
    }
}

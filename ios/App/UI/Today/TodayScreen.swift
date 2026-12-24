import SwiftUI

/// The day in one look: the verdict, the vial and three values, then the parts people chose.
struct TodayScreen: View {
    @Environment(AppModel.self) private var model
    @Environment(Router.self) private var router
    @Environment(\.scenePhase) private var phase
    @AppStorage("todayLayout") private var layout = TodayLayout()

    @State private var page: DayPage?
    @State private var isPicking = false
    @State private var isEditing = false
    @State private var isScrolled = false

    var body: some View {
        ScrollViewReader { scroll in
            ScrollView {
                VStack(alignment: .leading, spacing: 0) {
                    Color.clear.frame(height: 0).id(Self.top)
                    if let page { content(page) { go(to: $0, scroll) } }
                }
                .background { ScrollMark(isScrolled: $isScrolled) }
            }
            .coordinateSpace(.named(ScrollMark.space))
            // On its own, because SwiftUI cancels this task once the syncing screen redraws.
            .refreshable { await Task { await model.sync() }.value }
            .onChange(of: router.reselected) {
                // The open tab was tapped again: up first, then back to today.
                if isScrolled { withAnimation { scroll.scrollTo(Self.top, anchor: .top) } } else { model.selectedDay = model.today }
            }
        }
        .foregroundStyle(Palette.ink)
        .background { EnamelBackground() }
        .safeAreaInset(edge: .top, spacing: 0) {
            DayHeader(day: model.selectedDay, isScrolled: isScrolled) { isPicking = true }
                .accessibilityHidden(router.tab != .today)
        }
        // `phase` is read so that an evening starts as an evening when the app comes back.
        .onChange(of: PageTrigger(source: DayPage.source(model), isActive: phase == .active), initial: true) { page = DayPage(model) }
        .sensoryFeedback(.selection, trigger: model.selectedDay)
        .sheet(isPresented: $isPicking) {
            DayPicker(selected: model.selectedDay) { model.selectedDay = $0 }
        }
        .sheet(isPresented: $isEditing) { EditToday(layout: $layout) }
    }

    private static let top = "top"

    private struct PageTrigger: Equatable {
        let source: DayPage.Source
        let isActive: Bool
    }

    private func go(to day: String, _ scroll: ScrollViewProxy) {
        withAnimation(.easeOut(duration: 0.3)) { scroll.scrollTo(Self.top, anchor: .top) }
        model.selectedDay = day
    }

    @ViewBuilder private func content(_ page: DayPage, onSelect: @escaping (String) -> Void) -> some View {
        if let problem = model.problem {
            ProblemNotice(problem: problem).transition(.opacity)
        }
        DayTop(page: page)
        if model.hasData {
            ThreeValues(page: page)
            EngravedRule()
            if let action = page.action { ActionPart(text: action.keepingUnits) }
            if model.isDemo { DemoNotice() }
            ForEach(layout.shown) { part($0, page, onSelect) }
            Button("Edit Today") { isEditing = true }
                .buttonStyle(QuietButtonStyle())
                .frame(maxWidth: .infinity)
                .padding(.vertical, 14)
        } else {
            FirstSteps()
        }
    }

    @ViewBuilder private func part(_ part: TodayPart, _ page: DayPage, _ onSelect: @escaping (String) -> Void) -> some View {
        switch part {
        case .vitals: VitalsRow(page: page)
        case .heart: if page.day != nil { HeartPart(page: page) }
        case .night: NightPart(page: page)
        case .week: WeekPart(page: page, onSelect: onSelect)
        case .question: if page.isEvening { QuestionPart(today: page.key) }
        case .ask: AskRow(page: page)
        }
    }
}

/// Tells the header when something has passed under it.
private struct ScrollMark: View {
    static let space = "today"
    @Binding var isScrolled: Bool

    var body: some View {
        GeometryReader { box in
            let hasMoved = box.frame(in: .named(Self.space)).minY < -4
            Color.clear.onChange(of: hasMoved, initial: true) { _, moved in isScrolled = moved }
        }
    }
}

private struct VitalsRow: View {
    let page: DayPage
    @Environment(Router.self) private var router

    private var measured: [VitalReading] { page.day?.vitals.filter { $0.value != nil } ?? [] }

    var body: some View {
        Button { router.open(.vitals(page.key)) } label: {
            LineLabel(title: "Vitals", detail: words) {
                if measured.contains(where: { $0.deviation != nil }) { VitalsGlyph(positions: measured.map(\.deviation)) }
            }
        }
        .buttonStyle(RowButtonStyle())
        .disabled(page.day == nil)
        .overlay(alignment: .bottom) { EngravedRule() }
        .accessibilityLabel("Vitals")
        .accessibilityValue(words)
    }

    private var words: String {
        guard let day = page.day, !measured.isEmpty else { return page.isWaiting ? "Not in yet" : (page.isToday ? "None last night" : "None that night") }
        return Words.vitals(day.vitals)
    }
}

private struct AskRow: View {
    let page: DayPage
    @Environment(Router.self) private var router

    var body: some View {
        Button { router.sheet = .ask(day: page.key, topic: .today) } label: {
            LineLabel(title: page.isToday ? "Ask about today" : "Ask about this day") { Icon(.ask).foregroundStyle(Palette.ink2) }
        }
        .buttonStyle(RowButtonStyle())
        .disabled(page.day == nil)
        .overlay(alignment: .bottom) { EngravedRule() }
    }
}

/// Before the first day has arrived.
private struct FirstSteps: View {
    @Environment(AppModel.self) private var model
    @Environment(Router.self) private var router

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            if !model.isSyncing {
                if model.isConnected { Button("Look again") { Task { await model.sync() } } }
                Button("Connections") { router.sheet = .settings }
            }
        }
        .buttonStyle(QuietButtonStyle())
        .padding(.horizontal, margin)
        .padding(.top, 18)
    }
}

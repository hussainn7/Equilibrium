import SwiftUI

/// The three tabs, what opens on top of them, and the sheets.
struct MainView: View {
    @Environment(AppModel.self) private var model
    @State private var router = Router()

    var body: some View {
        // Below the tabs, not as a safe area inset: screens on a stack don't scroll clear of that.
        VStack(spacing: 0) {
            ZStack {
                // Tabs stay alive, so each keeps its place.
                ForEach(Tab.allCases) { tab in
                    NavigationStack(path: Binding(get: { router.paths[tab] ?? [] }, set: { router.paths[tab] = $0 })) {
                        // Hidden in here: a stack does not pass this on to its screens.
                        root(tab)
                            .accessibilityHidden(router.tab != tab)
                            .toolbar(.hidden, for: .navigationBar)
                            .navigationDestination(for: Route.self) {
                                screen($0).accessibilityHidden(router.tab != tab).toolbar(.hidden, for: .navigationBar)
                            }
                    }
                    .opacity(router.tab == tab ? 1 : 0)
                    .allowsHitTesting(router.tab == tab)
                }
            }
            TabBar()
        }
        .ignoresSafeArea(.keyboard)
        .background { EnamelBackground() }
        .sheet(item: $router.sheet) { sheet in
            Group {
                switch sheet {
                case .settings: SettingsScreen()
                case .assistantSettings: SettingsScreen(startsAtAssistant: true)
                case .ask(let day, let topic): AskScreen(day: day, topic: topic)
                case .notes(let day): NotesScreen(day: day)
                }
            }
            .environment(router)
            .environment(model)
        }
        .environment(router)
        .onOpenURL { router.open($0, today: model.today) }
    }

    @ViewBuilder private func root(_ tab: Tab) -> some View {
        switch tab {
        case .today: TodayScreen()
        case .trends: TrendsScreen()
        case .body: BodyScreen()
        }
    }

    @ViewBuilder private func screen(_ route: Route) -> some View {
        switch route {
        case .sleep(let day): SleepScreen(day: day)
        case .recovery(let day): RecoveryScreen(day: day)
        case .balance(let day): BalanceScreen(day: day)
        case .vitals(let day): VitalsScreen(day: day)
        case .vital(let vital, let day): VitalScreen(vital: vital, day: day)
        }
    }
}

/// Engraved like the rest: a rule, three signs, and a tick that slides to the open tab.
private struct TabBar: View {
    @Environment(Router.self) private var router
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Namespace private var space

    var body: some View {
        HStack(spacing: 0) {
            ForEach(Tab.allCases) { tab in
                let isOn = router.tab == tab
                Button {
                    withAnimation(reduceMotion ? nil : .easeOut(duration: 0.26)) { router.select(tab) }
                } label: {
                    VStack(spacing: 3) {
                        Icon(tab.icon)
                        Text(tab.title).type(.axis, weight: isOn ? 650 : 500).dynamicTypeSize(...DynamicTypeSize.xxxLarge)
                    }
                    .foregroundStyle(isOn ? Palette.ink : Palette.ink2)
                    .frame(maxWidth: .infinity)
                    .padding(.top, 11)
                    .padding(.bottom, 4)
                    .overlay(alignment: .top) {
                        if isOn { Palette.ink.frame(width: 2.4, height: 9).matchedGeometryEffect(id: "tick", in: space) }
                    }
                    .contentShape(.rect)
                }
                .buttonStyle(.plain)
                .accessibilityAddTraits(isOn ? .isSelected : [])
            }
        }
        .background(alignment: .top) { EngravedRule() }
        .background { Palette.enamel.ignoresSafeArea() }
        .accessibilityElement(children: .contain)
    }
}

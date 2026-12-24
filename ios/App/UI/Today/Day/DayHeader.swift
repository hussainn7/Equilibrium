import SwiftUI

/// The day, how old the data is, and the way to the settings. Stays in place while scrolling.
struct DayHeader: View {
    let day: String
    let isScrolled: Bool
    let onPick: () -> Void

    @Environment(AppModel.self) private var model
    @Environment(Router.self) private var router

    private var isToday: Bool { day == model.today }

    var body: some View {
        HStack(spacing: 0) {
            Button(action: onPick) {
                HStack(spacing: 7) {
                    Text(DayLabel.dated(day)).type(.row, weight: 600).lineLimit(1)
                    Icon(.down)
                }
                .frame(minHeight: 44)
                .contentShape(.rect)
            }
            .buttonStyle(.plain)
            .accessibilityLabel(DayLabel.spoken(day, today: model.today))
            .accessibilityHint("Pick another day")
            Spacer(minLength: 10)
            if isToday {
                status.type(.label).lineLimit(1)
            } else {
                Button("Back to today") { model.selectedDay = model.today }.buttonStyle(QuietButtonStyle())
            }
            Button { router.sheet = .settings } label: {
                Icon(.settings).foregroundStyle(Palette.ink2).frame(width: 44, height: 44, alignment: .trailing).contentShape(.rect)
            }
            .buttonStyle(.plain)
            .accessibilityLabel("Settings")
        }
        .dynamicTypeSize(...DynamicTypeSize.xxxLarge)
        .foregroundStyle(Palette.ink)
        .padding(.horizontal, margin)
        .frame(minHeight: 48)
        .background { background }
        .overlay(alignment: .bottom) { if isScrolled { EngravedRule() } }
        .overlay(alignment: .bottom) { progress }
        .animation(.easeOut(duration: 0.2), value: isScrolled)
    }

    @ViewBuilder private var status: some View {
        if model.isSyncing {
            Text("Updating").foregroundStyle(Palette.ink2)
        } else if model.isDemo {
            Text("Demo data").foregroundStyle(Palette.ink2)
        } else if model.lastSync != nil {
            let time = Clock.moment(model.dataTime, today: model.today)
            ViewThatFits(in: .horizontal) {
                Text("Data from \(time)")
                Text(time.prefix(1).uppercased() + time.dropFirst())
            }
            .foregroundStyle(model.isStale ? Palette.ink : Palette.ink2)
        }
    }

    /// A steel line along the lower edge instead of a spinner.
    @ViewBuilder private var progress: some View {
        if model.isSyncing {
            GeometryReader { box in
                Palette.steel.frame(width: max(24, box.size.width * (model.progress?.fraction ?? 0)))
            }
            .frame(height: 2)
            .animation(.easeOut(duration: 0.3), value: model.progress)
            .transition(.opacity)
            .accessibilityElement()
            .accessibilityLabel("Updating")
            .accessibilityValue("\(Int((model.progress?.fraction ?? 0) * 100)) percent")
        }
    }

    /// The same light as the page behind it, so the header has no edge until something passes under it.
    private var background: some View {
        Color.clear
            .overlay(alignment: .top) { EnamelBackground.light }
            .clipped()
            .ignoresSafeArea(edges: .top)
    }
}

extension EnamelBackground {
    /// The lit top of the screen on its own.
    static var light: some View {
        LinearGradient(colors: [Palette.lit, Palette.enamel], startPoint: .top, endPoint: .bottom).frame(height: 360)
    }
}

extension DayLabel {
    /// "Today, Thursday 24 December", for VoiceOver.
    static func spoken(_ key: String, today: String) -> String {
        let full = DayKey.date(from: key)?.formatted(.dateTime.weekday(.wide).day().month(.wide)) ?? key
        return key == today ? "Today, \(full)" : full
    }
}

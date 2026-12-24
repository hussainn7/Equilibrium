import SwiftUI

/// The frame of every screen that opens on top of a tab: back, a title, and the day.
struct DetailScreen<Content: View>: View {
    let title: String
    var day: String?
    @ViewBuilder var content: Content

    @Environment(\.dismiss) private var dismiss
    @Environment(AppModel.self) private var model

    var body: some View {
        // Above the content and not laid over it, so VoiceOver reads the header first.
        VStack(spacing: 0) {
            header
            ScrollView {
                VStack(alignment: .leading, spacing: 0) { content }
                    .frame(maxWidth: .infinity, alignment: .leading)
            }
        }
        .foregroundStyle(Palette.ink)
        .background { EnamelBackground() }
    }

    private var header: some View {
        ZStack {
            Text(title).type(.row, weight: 600).accessibilityAddTraits(.isHeader)
            HStack {
                Button { dismiss() } label: {
                    Icon(.back).frame(width: 44, height: 44, alignment: .leading).contentShape(.rect)
                }
                .buttonStyle(.plain)
                .accessibilityLabel("Back")
                Spacer()
                if let day { Text(DayLabel.short(day, today: model.today)).type(.label).foregroundStyle(Palette.ink2) }
            }
        }
        .dynamicTypeSize(...DynamicTypeSize.accessibility1)
        .foregroundStyle(Palette.ink)
        .padding(.horizontal, margin)
        .frame(minHeight: 48)
        .background { HeaderBackground() }
    }
}

enum DayLabel {
    /// "Today", "Yesterday" or "Thu 24 Dec".
    static func short(_ key: String, today: String) -> String {
        if key == today { return "Today" }
        if key == DayKey.addDays(today, -1) { return "Yesterday" }
        return dated(key)
    }

    static func dated(_ key: String) -> String {
        DayKey.date(from: key)?.formatted(.dateTime.weekday(.abbreviated).day().month(.abbreviated)) ?? key
    }

    static func weekday(_ key: String) -> String {
        DayKey.date(from: key)?.formatted(.dateTime.weekday(.abbreviated)) ?? ""
    }

    static func time(_ date: Date) -> String { date.formatted(date: .omitted, time: .shortened) }
}

/// Hiding the system bar also turns off swiping back from the edge. This turns it on again.
extension UINavigationController: @retroactive UIGestureRecognizerDelegate {
    override open func viewDidLoad() {
        super.viewDidLoad()
        interactivePopGestureRecognizer?.delegate = self
    }

    public func gestureRecognizerShouldBegin(_ gesture: UIGestureRecognizer) -> Bool { viewControllers.count > 1 }
}

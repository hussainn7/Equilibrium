import SwiftUI

/// Recovery, sleep and load, each with its comparison and a way to its own screen.
struct ThreeValues: View {
    let page: DayPage

    @Environment(AppModel.self) private var model
    @Environment(Router.self) private var router
    @Environment(\.dynamicTypeSize) private var textSize

    var body: some View {
        if textSize.isAccessibilitySize {
            rows
        } else {
            ViewThatFits(in: .horizontal) {
                columns
                rows
            }
        }
    }

    private var columns: some View {
        ValueColumns(weights: [1, 1.18, 1]) {
            ForEach(items) { item in
                Button { router.open(item.route) } label: {
                    VStack(alignment: .leading, spacing: 0) {
                        Text(item.title).type(.label).foregroundStyle(Palette.ink2)
                        value(item)
                        Text(item.comparison).type(.label).foregroundStyle(Palette.ink2)
                    }
                    .fixedSize()
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(.vertical, 8)
                }
                .modifier(OpensDetail(item: item, isEnabled: page.day != nil))
            }
        }
        .padding(.leading, margin)
        .padding(.trailing, margin - 8)
        .padding(.top, 22)
        .padding(.bottom, 14)
    }

    private var rows: some View {
        VStack(spacing: 0) {
            ForEach(items) { item in
                Button { router.open(item.route) } label: {
                    HStack(spacing: 14) {
                        VStack(alignment: .leading, spacing: 2) {
                            HStack(alignment: .firstTextBaseline, spacing: 14) {
                                Text(item.title).type(.row, weight: 600).lineLimit(1)
                                Spacer(minLength: 0)
                                value(item).layoutPriority(1)
                            }
                            Text(item.comparison).type(.label).foregroundStyle(Palette.ink2)
                        }
                        Icon(.right).foregroundStyle(Palette.tick)
                    }
                    .padding(.vertical, 12)
                    .padding(.horizontal, margin)
                    .frame(maxWidth: .infinity, minHeight: 60)
                }
                .modifier(OpensDetail(item: item, isEnabled: page.day != nil))
            }
        }
        .padding(.top, 14)
        .padding(.bottom, 10)
    }

    @ViewBuilder private func value(_ item: Item) -> some View {
        switch item.value {
        case .none: MissingValue()
        case .text(let text): Text(text).type(.value).lineLimit(1).foregroundStyle(Palette.ink)
        case .minutes(let minutes): DurationText(minutes).lineLimit(1).foregroundStyle(Palette.ink)
        }
    }

    // MARK: Words and numbers

    struct Item: Identifiable {
        enum Value { case none, text(String), minutes(Double) }

        let title: String
        let value: Value
        let comparison: String
        let route: Route
        var id: String { title }

        var spoken: String {
            switch value {
            case .none: return comparison
            case .text(let text): return "\(text), \(comparison)"
            case .minutes(let minutes): return "\(BriefEngine.duration(minutes)), \(comparison)"
            }
        }
    }

    private var items: [Item] { [recovery, sleep, load] }

    private var recovery: Item {
        var value = Item.Value.none
        var words = page.isToday ? "not in yet" : "not recorded"
        if let day = page.day, let recovery = day.recovery {
            // Without three nights to compare with, a score would be made up.
            let isKnown = recovery.components.contains { $0.normal != nil }
            words = isKnown ? Words.recovery(day, usual: page.usualRecovery) : "learning"
            if isKnown { value = .text(model.settings.hideScores ? word(recovery.zone) : "\(recovery.score)") }
        }
        return Item(title: "Recovery", value: value, comparison: words, route: .recovery(page.key))
    }

    /// For people who switched scores off.
    private func word(_ zone: Zone) -> String {
        switch zone {
        case .high: return "High"
        case .medium: return "Medium"
        case .low: return "Low"
        }
    }

    private var sleep: Item {
        guard let sleep = page.day?.sleep, sleep.hasData else {
            return Item(title: "Sleep", value: .none, comparison: page.isToday ? "not in yet" : "not recorded", route: .sleep(page.key))
        }
        return Item(
            title: "Sleep", value: .minutes(sleep.sleptMinutes),
            comparison: Words.sleep(slept: sleep.sleptMinutes, need: sleep.needMinutes), route: .sleep(page.key)
        )
    }

    private var load: Item {
        guard let day = page.day, let load = page.reading.load else {
            return Item(title: "Load", value: .none, comparison: page.isToday ? "nothing yet" : "not recorded", route: .balance(page.key))
        }
        return Item(
            title: "Load", value: .text(model.settings.hideScores ? page.reading.loadWord : "\(Int(load.rounded()))"),
            comparison: Words.load(day.balance, isToday: page.isToday), route: .balance(page.key)
        )
    }
}

private struct OpensDetail: ViewModifier {
    let item: ThreeValues.Item
    let isEnabled: Bool

    func body(content: Content) -> some View {
        content
            .buttonStyle(RowButtonStyle())
            .disabled(!isEnabled)
            .accessibilityLabel(item.title)
            .accessibilityValue(item.spoken)
    }
}

/// Columns that start at the same places on every day. The middle one is wider: a night's
/// length needs the room.
private struct ValueColumns: Layout {
    let weights: [CGFloat]

    private func share(_ i: Int) -> CGFloat { weights[i] / weights.reduce(0, +) }

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let sizes = subviews.map { $0.sizeThatFits(.unspecified) }
        let needed = sizes.indices.map { (sizes[$0].width + 6) / share($0) }.max() ?? 0
        return CGSize(width: max(needed, proposal.width ?? 0), height: sizes.map(\.height).max() ?? 0)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        var x = bounds.minX
        for (i, view) in subviews.enumerated() {
            let width = bounds.width * share(i)
            view.place(at: CGPoint(x: x, y: bounds.minY), proposal: ProposedViewSize(width: width, height: bounds.height))
            x += width
        }
    }
}

/// An empty place on the instrument. The words under it say why.
struct MissingValue: View {
    var body: some View {
        Text("0").type(.value).hidden()
            .overlay(alignment: .leading) { Palette.tick.frame(width: 22, height: 2.4) }
            .accessibilityHidden(true)
    }
}

extension VialReading {
    /// The words under the vial, for people who switched scores off.
    var loadWord: String {
        let position = BalanceScale(typical: typical).position(load ?? 0)
        return position < 0.35 ? "Light" : (position < 0.65 ? "Typical" : "Hard")
    }
}

import SwiftUI

/// Side margin of every screen.
let margin: CGFloat = 24

/// A stretch of a screen: a title, one thing on the right, the content, and an engraved
/// rule below. There are no cards.
struct Part<Trailing: View, Content: View>: View {
    var title: String?
    @ViewBuilder var trailing: Trailing
    @ViewBuilder var content: Content

    var body: some View {
        VStack(alignment: .leading, spacing: 18) {
            if let title {
                ViewThatFits(in: .horizontal) {
                    HStack(alignment: .firstTextBaseline) {
                        heading(title)
                        Spacer(minLength: 12)
                        trailing.type(.label).foregroundStyle(Palette.ink2)
                    }
                    VStack(alignment: .leading, spacing: 4) {
                        heading(title)
                        trailing.type(.label).foregroundStyle(Palette.ink2)
                    }
                }
            }
            content
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.horizontal, margin)
        .padding(.top, 22)
        .padding(.bottom, 24)
        .overlay(alignment: .bottom) { EngravedRule() }
    }

    private func heading(_ title: String) -> some View {
        Text(title).type(.section).foregroundStyle(Palette.ink).accessibilityAddTraits(.isHeader)
    }
}

extension Part where Trailing == Text? {
    init(_ title: String? = nil, trailing: String = "", @ViewBuilder content: () -> Content) {
        // An empty text would still take a line below a wide title.
        self.init(title: title, trailing: { trailing.isEmpty ? nil : Text(trailing) }, content: content)
    }
}

/// A row that leads somewhere, 60 points high. Use it as the label of a link or button.
struct LineLabel<Accessory: View>: View {
    let title: String
    var detail: String?
    var showsArrow = true
    @ViewBuilder var accessory: Accessory

    var body: some View {
        HStack(spacing: 10) {
            ViewThatFits(in: .horizontal) {
                HStack(alignment: .firstTextBaseline, spacing: 10) { words }
                VStack(alignment: .leading, spacing: 2) { words }
            }
            Spacer(minLength: 8)
            accessory
            if showsArrow { Icon(.right).foregroundStyle(Palette.tick) }
        }
        .padding(.vertical, 12)
        .frame(minHeight: 60)
        .padding(.horizontal, margin)
        .contentShape(.rect)
    }

    @ViewBuilder private var words: some View {
        Text(title).type(.row, weight: 600).foregroundStyle(Palette.ink)
        if let detail { Text(detail).type(.row).foregroundStyle(Palette.ink2) }
    }
}

extension LineLabel where Accessory == EmptyView {
    init(_ title: String, detail: String? = nil, showsArrow: Bool = true) {
        self.init(title: title, detail: detail, showsArrow: showsArrow) { EmptyView() }
    }
}

/// The key under a chart. Wraps when the text is large.
struct ChartKey: View {
    let items: [(mark: KeyMark, label: String)]

    var body: some View {
        Flow(spacing: 20, lineSpacing: 8) {
            ForEach(items, id: \.label) { item in
                HStack(spacing: 8) {
                    item.mark
                    Text(item.label).type(.axis).foregroundStyle(Palette.ink2)
                }
            }
        }
        .accessibilityHidden(true)
    }
}

/// Places views next to each other and starts a new line when there is no room.
struct Flow: Layout {
    var spacing: CGFloat = 8
    var lineSpacing: CGFloat = 8

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let rows = arrange(subviews, width: proposal.width ?? .infinity)
        return CGSize(width: proposal.width ?? rows.width, height: rows.height)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        for (subview, place) in zip(subviews, arrange(subviews, width: bounds.width).places) {
            subview.place(
                at: CGPoint(x: bounds.minX + place.minX, y: bounds.minY + place.minY),
                proposal: ProposedViewSize(width: place.width, height: place.height)
            )
        }
    }

    private func arrange(_ subviews: Subviews, width: CGFloat) -> (places: [CGRect], width: CGFloat, height: CGFloat) {
        var places: [CGRect] = [], x: CGFloat = 0, y: CGFloat = 0, line: CGFloat = 0, widest: CGFloat = 0
        for subview in subviews {
            let size = subview.sizeThatFits(ProposedViewSize(width: width, height: nil))
            if x > 0, x + size.width > width + 0.5 {
                x = 0
                y += line + lineSpacing
                line = 0
            }
            places.append(CGRect(origin: CGPoint(x: x, y: y), size: size))
            x += size.width + spacing
            line = max(line, size.height)
            widest = max(widest, x - spacing)
        }
        return (places, widest, y + line)
    }
}

// MARK: - Controls

/// One per screen, for the step that leads on.
struct PrimaryButtonStyle: ButtonStyle {
    @Environment(\.isEnabled) private var isEnabled

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .type(.row, weight: 600)
            .multilineTextAlignment(.center)
            .foregroundStyle(Palette.enamel)
            .padding(.horizontal, 20)
            .padding(.vertical, 14)
            .frame(maxWidth: .infinity, minHeight: 54)
            .background(Palette.ink.opacity(isEnabled ? 1 : 0.4), in: .rect(cornerRadius: 9))
            .opacity(configuration.isPressed ? 0.8 : 1)
    }
}

/// Everything else: blue words without a box, 44 points high.
struct QuietButtonStyle: ButtonStyle {
    var color = Palette.steel

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .type(.row, weight: 600)
            .foregroundStyle(color)
            .frame(minHeight: 44)
            .contentShape(.rect)
            .opacity(configuration.isPressed ? 0.55 : 1)
    }
}

/// For rows and values that open something. Shows the press without a box.
struct RowButtonStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .contentShape(.rect)
            .background(configuration.isPressed ? Palette.recess.opacity(0.5) : .clear)
    }
}

/// An answer to pick, such as a note about yesterday.
struct ChipStyle: ButtonStyle {
    var isOn = false

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .type(.label, weight: 600)
            .foregroundStyle(isOn ? Palette.enamel : Palette.ink)
            .padding(.horizontal, 14)
            .padding(.vertical, 10)
            .frame(minHeight: 44)
            .background(isOn ? Palette.ink : Palette.lit, in: .rect(cornerRadius: 8))
            .overlay { if !isOn { RoundedRectangle(cornerRadius: 8).strokeBorder(Palette.line) } }
            .opacity(configuration.isPressed ? 0.7 : 1)
    }
}

/// Week, Month, Year.
struct Segments<Value: Hashable>: View {
    let options: [(value: Value, label: String)]
    @Binding var selection: Value
    @Namespace private var space

    var body: some View {
        HStack(spacing: 2) {
            ForEach(options, id: \.value) { option in
                let isOn = option.value == selection
                Button {
                    withAnimation(.easeOut(duration: 0.2)) { selection = option.value }
                } label: {
                    Text(option.label)
                        .type(.label, weight: 600)
                        .lineLimit(1)
                        .minimumScaleFactor(0.7)
                        .foregroundStyle(isOn ? Palette.ink : Palette.ink2)
                        .frame(maxWidth: .infinity, minHeight: 44)
                        .background {
                            if isOn {
                                RoundedRectangle(cornerRadius: 7).fill(Palette.lit)
                                    .matchedGeometryEffect(id: "on", in: space)
                                    .padding(.vertical, 3)
                            }
                        }
                        .contentShape(.rect)
                }
                .buttonStyle(.plain)
                .accessibilityAddTraits(isOn ? .isSelected : [])
            }
        }
        .padding(.horizontal, 3)
        .background(Palette.recess2, in: .rect(cornerRadius: 9))
        .sensoryFeedback(.selection, trigger: selection)
    }
}

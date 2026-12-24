import SwiftUI

/// Divides rows inside a section. Sections themselves end with an `EngravedRule`.
struct Hairline: View {
    var body: some View {
        Palette.line.frame(height: 1).padding(.horizontal, margin).accessibilityHidden(true)
    }
}

/// Rows under one title. Unlike `Part`, the rows run from edge to edge, so a press can
/// show across the full width.
struct RowSection<Content: View>: View {
    var title: String?
    var note: String?
    @ViewBuilder var content: Content

    init(_ title: String? = nil, note: String? = nil, @ViewBuilder content: () -> Content) {
        self.title = title
        self.note = note
        self.content = content()
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            if title != nil || note != nil {
                VStack(alignment: .leading, spacing: 4) {
                    if let title {
                        Text(title).type(.section).foregroundStyle(Palette.ink).accessibilityAddTraits(.isHeader)
                    }
                    if let note { Text(note).type(.label).foregroundStyle(Palette.ink2) }
                }
                .padding(.horizontal, margin)
                .padding(.top, 22)
                .padding(.bottom, 6)
            }
            content
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .overlay(alignment: .bottom) { EngravedRule() }
    }
}

/// A row that opens in place, for what only some people want to read.
struct FoldingRow<Content: View>: View {
    let title: String
    @ViewBuilder var content: Content
    @State private var isOpen = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    init(_ title: String, @ViewBuilder content: () -> Content) {
        self.title = title
        self.content = content()
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            Button {
                withAnimation(reduceMotion ? nil : .easeOut(duration: 0.25)) { isOpen.toggle() }
            } label: {
                LineLabel(title: title, showsArrow: false) {
                    Icon(.down).foregroundStyle(Palette.tick).rotationEffect(.degrees(isOpen ? 180 : 0))
                }
            }
            .buttonStyle(RowButtonStyle())
            .accessibilityValue(isOpen ? "Open" : "Closed")
            if isOpen {
                VStack(alignment: .leading, spacing: 14) { content }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(.horizontal, margin)
                    .padding(.top, 2)
                    .padding(.bottom, 24)
                    .transition(.opacity)
            }
        }
        .overlay(alignment: .bottom) { EngravedRule() }
    }
}

/// The start of a screen: what is the case, then why.
struct Opening<Extra: View>: View {
    let title: String
    let text: String
    @ViewBuilder var extra: Extra

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text(title).type(.title).foregroundStyle(Palette.ink).accessibilityAddTraits(.isHeader)
            Text(text).type(.reason).foregroundStyle(Palette.ink)
            extra
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.horizontal, margin)
        .padding(.top, 18)
        .padding(.bottom, 26)
    }
}

extension Opening where Extra == EmptyView {
    init(_ title: String, _ text: String) { self.init(title: title, text: text) { EmptyView() } }
}

/// Something to do in another app. The words between ** are the ones to look for on its
/// screen. They are set in bold by hand, because Markdown can't move a variable font.
struct Directions: View {
    let text: String
    var role = TextRole.reason
    @ScaledMetric private var scale = 1.0

    init(_ text: String, role: TextRole = .reason) {
        self.text = text
        self.role = role
        _scale = ScaledMetric(wrappedValue: 1, relativeTo: role.scalesWith)
    }

    var body: some View {
        let bold = Typeface.fixed(role.size * scale, weight: 650)
        text.components(separatedBy: "**").enumerated()
            .reduce(Text(verbatim: "")) { whole, part in
                whole + (part.offset % 2 == 1 ? Text(part.element).font(bold) : Text(part.element))
            }
            .type(role)
    }
}

/// Short statements side by side with a mark, such as what is sent and what never is.
struct Statements: View {
    let items: [String]
    @ScaledMetric(relativeTo: .body) private var scale = 1.0

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            ForEach(items, id: \.self) { text in
                HStack(alignment: .firstTextBaseline, spacing: 12) {
                    Palette.ink.frame(width: 9 * scale, height: 1.8 * scale)
                        .alignmentGuide(.firstTextBaseline) { [scale] in $0[.bottom] + 4.5 * scale }
                        .accessibilityHidden(true)
                    Text(text).type(.row).foregroundStyle(Palette.ink)
                }
            }
        }
    }
}

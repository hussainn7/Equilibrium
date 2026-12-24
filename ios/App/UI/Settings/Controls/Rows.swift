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

/// Numbered steps, for things to do in another app.
struct Steps: View {
    let items: [String]

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            ForEach(Array(items.enumerated()), id: \.offset) { number, text in
                HStack(alignment: .firstTextBaseline, spacing: 14) {
                    Text("\(number + 1)").type(.row, weight: 650).foregroundStyle(Palette.ink)
                    // Bold parts are the words to look for on the other app's screen.
                    Text(LocalizedStringKey(text)).type(.reason).foregroundStyle(Palette.ink)
                }
                .accessibilityElement(children: .combine)
            }
        }
    }
}

/// Short statements side by side with a mark, such as what is sent and what never is.
struct Statements: View {
    let items: [String]

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            ForEach(items, id: \.self) { text in
                HStack(alignment: .firstTextBaseline, spacing: 12) {
                    Palette.ink.frame(width: 9, height: 1.8).alignmentGuide(.firstTextBaseline) { $0[.bottom] + 4.5 }
                        .accessibilityHidden(true)
                    Text(text).type(.row).foregroundStyle(Palette.ink)
                }
            }
        }
    }
}

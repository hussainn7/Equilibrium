import SwiftUI

/// The frame of a sheet's first screen: a title, something on the left, and a way out.
/// Screens that open on top of it use `DetailScreen`.
struct SheetScreen<Content: View>: View {
    let title: String
    var leading = ""
    @ViewBuilder var content: Content

    @Environment(\.closeSheet) private var close

    var body: some View {
        // Above the content and not laid over it, so VoiceOver reads the header first.
        VStack(spacing: 0) {
            header
            ScrollView {
                VStack(alignment: .leading, spacing: 0) { content }
                    .frame(maxWidth: .infinity, alignment: .leading)
            }
            .roomAboveKeyboard()
        }
        .foregroundStyle(Palette.ink)
        .background { EnamelBackground() }
        .toolbar(.hidden, for: .navigationBar)
    }

    private var header: some View {
        ZStack {
            Text(title).type(.row, weight: 600).accessibilityAddTraits(.isHeader)
            HStack {
                Text(leading).type(.label).foregroundStyle(Palette.ink2)
                Spacer()
                Button(action: close.callAsFunction) {
                    Icon(.close).frame(width: 44, height: 44, alignment: .trailing).contentShape(.rect)
                }
                .buttonStyle(.plain)
                .accessibilityLabel("Close")
            }
        }
        .dynamicTypeSize(...DynamicTypeSize.accessibility1)
        .foregroundStyle(Palette.ink)
        .padding(.horizontal, margin)
        .padding(.top, 8)
        .frame(minHeight: 56)
        .background { HeaderBackground() }
    }
}

extension View {
    /// For screens that open on top of a sheet's first one: the same height of header, so
    /// the title doesn't jump and the arrow keeps clear of the round corner.
    func insideSheet() -> some View {
        safeAreaPadding(.top, 8).roomAboveKeyboard().toolbar(.hidden, for: .navigationBar)
    }

    /// iOS scrolls a focused field just far enough for its text. This shows its frame too,
    /// and lets a finger pull the keyboard down to reach what is below it.
    func roomAboveKeyboard() -> some View { safeAreaPadding(.bottom, 26).scrollDismissesKeyboard(.interactively) }
}

/// Closes the whole sheet, however deep inside it someone is. `dismiss` would only go
/// one screen back.
struct CloseSheet {
    var action: () -> Void = {}
    func callAsFunction() { action() }
}

private struct CloseSheetKey: EnvironmentKey {
    static let defaultValue = CloseSheet()
}

extension EnvironmentValues {
    var closeSheet: CloseSheet {
        get { self[CloseSheetKey.self] }
        set { self[CloseSheetKey.self] = newValue }
    }
}

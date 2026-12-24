import SwiftUI

/// The frame of a step: what it is about, and at the bottom what to do next, always in
/// reach of the thumb.
struct StepScreen<Content: View, Actions: View>: View {
    var title = ""
    var showsBack = true
    /// Changes when a step shows something else, which then starts at its top.
    var page = 0
    @ViewBuilder var content: Content
    @ViewBuilder var actions: Actions

    @Environment(\.dismiss) private var dismiss
    @Environment(\.dynamicTypeSize) private var textSize

    var body: some View {
        // Above the content and not laid over it, so VoiceOver reads the header first.
        VStack(spacing: 0) {
            header
            ScrollView {
                VStack(alignment: .leading, spacing: 0) {
                    content
                    // Very large buttons would leave no room for the text above them.
                    if textSize.isAccessibilitySize { buttons }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            }
            .id(page)
            .onChange(of: page) { AccessibilityNotification.ScreenChanged().post() }
            .scrollBounceBehavior(.basedOnSize)
            .scrollDismissesKeyboard(.interactively)
            .roomAboveKeyboard()
        }
        .foregroundStyle(Palette.ink)
        .background { EnamelBackground() }
        .safeAreaInset(edge: .bottom, spacing: 0) {
            if !textSize.isAccessibilitySize {
                buttons
                    .background(alignment: .top) { EngravedRule() }
                    .background { Palette.enamel.ignoresSafeArea() }
            }
        }
        .toolbar(.hidden, for: .navigationBar)
    }

    private var buttons: some View {
        VStack(spacing: 4) { actions }
            .multilineTextAlignment(.center)
            .frame(maxWidth: .infinity)
            .padding(.horizontal, margin)
            .padding(.top, 16)
            .padding(.bottom, 6)
    }

    private var header: some View {
        ZStack {
            Text(title).type(.row, weight: 600).accessibilityAddTraits(.isHeader)
            HStack {
                if showsBack {
                    Button { dismiss() } label: {
                        Icon(.back).frame(width: 44, height: 44, alignment: .leading).contentShape(.rect)
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel("Back")
                }
                Spacer()
            }
        }
        .dynamicTypeSize(...DynamicTypeSize.accessibility1)
        .foregroundStyle(Palette.ink)
        .padding(.horizontal, margin)
        .frame(minHeight: 48)
        .background { HeaderBackground() }
    }
}

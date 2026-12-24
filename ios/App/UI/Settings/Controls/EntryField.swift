import SwiftUI

/// One line to fill in, sunk into the surface like the segmented control.
struct EntryField: View {
    let label: String
    let example: String
    @Binding var text: String
    /// Shows dots instead of the text.
    var isSecret = false
    /// Grows with the text, for whole sentences.
    var isLong = false
    /// Offers the clipboard and hands over what was in it.
    var onPaste: (() -> Void)?
    var onSubmit: () -> Void = {}

    @FocusState private var isFocused: Bool
    /// A new field after each return, because the old one keeps the height of the line break.
    @State private var edition = 0
    @Environment(\.dynamicTypeSize) private var textSize

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(label).type(.label).foregroundStyle(Palette.ink2).accessibilityHidden(true)
            layout {
                field
                    .type(.row)
                    .foregroundStyle(Palette.ink)
                    .tint(Palette.ink)
                    .focused($isFocused)
                    .submitLabel(.done)
                    .onSubmit(onSubmit)
                    .accessibilityLabel(label)
                    .frame(minHeight: 52)
                if onPaste != nil, text.isEmpty {
                    Button("Paste", action: paste).buttonStyle(QuietButtonStyle())
                } else if !text.isEmpty {
                    Button { text = "" } label: {
                        Icon(.close, scale: 0.75).foregroundStyle(Palette.ink2).frame(width: 44, height: 44, alignment: .trailing).contentShape(.rect)
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel("Clear")
                }
            }
            .padding(.horizontal, 14)
            .background(Palette.recess2, in: .rect(cornerRadius: 9))
            .overlay {
                RoundedRectangle(cornerRadius: 9).strokeBorder(isFocused ? Palette.ink : Palette.line, lineWidth: isFocused ? 1.6 : 1)
            }
            .contentShape(.rect)
            .onTapGesture { isFocused = true }
        }
    }

    /// Very large letters need the whole width, so the button goes below them.
    private var layout: AnyLayout {
        onPaste != nil && text.isEmpty && textSize.isAccessibilitySize
            ? AnyLayout(VStackLayout(alignment: .leading, spacing: 0))
            : AnyLayout(HStackLayout(spacing: 4))
    }

    @ViewBuilder private var field: some View {
        let prompt = Text(example).foregroundStyle(Palette.ink2)
        if isSecret {
            SecureField(label, text: $text, prompt: prompt)
        } else if isLong {
            TextField(label, text: $text, prompt: prompt, axis: .vertical)
                .lineLimit(1...6)
                .padding(.vertical, 13)
                .onChange(of: text) { old, new in
                    // Return ends the entry here too, instead of starting a new line.
                    guard new.contains("\n") else { return }
                    text = new.replacingOccurrences(of: "\n", with: " ").trimmingCharacters(in: .whitespaces)
                    guard new.count == old.count + 1 else { return } // Pasted, not pressed.
                    isFocused = false
                    edition += 1
                    onSubmit()
                }
                .id(edition)
        } else {
            TextField(label, text: $text, prompt: prompt)
        }
    }

    private func paste() {
        guard let pasted = UIPasteboard.general.string?.trimmingCharacters(in: .whitespacesAndNewlines), !pasted.isEmpty else { return }
        text = pasted
        onPaste?()
    }
}

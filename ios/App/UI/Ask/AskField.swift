import SwiftUI

/// The line for a free question. Only there when a model can answer.
struct AskField: View {
    @Binding var text: String
    let isWriting: Bool
    let send: () -> Void
    let stop: () -> Void

    @FocusState private var isFocused: Bool
    @Environment(\.dynamicTypeSize) private var textSize
    /// `Prompts.question` cuts off after this.
    private static let longest = 400

    var body: some View {
        HStack(alignment: .bottom, spacing: 10) {
            TextField("Your question", text: $text, prompt: Text(textSize.isAccessibilitySize ? "Your question" : "Ask about your numbers").foregroundStyle(Palette.ink2), axis: .vertical)
                .type(.row)
                .foregroundStyle(Palette.ink)
                .tint(Palette.ink)
                .lineLimit(1...4)
                .focused($isFocused)
                .submitLabel(.send)
                .padding(.horizontal, 14)
                .padding(.vertical, 13)
                .frame(minHeight: 48)
                .background(Palette.recess2, in: .rect(cornerRadius: 9))
                .overlay {
                    RoundedRectangle(cornerRadius: 9).strokeBorder(isFocused ? Palette.ink : Palette.line, lineWidth: isFocused ? 1.6 : 1)
                }
                .onChange(of: text) { _, new in
                    // A field with several lines puts in a line break where a short one sends.
                    if new.contains("\n") {
                        text = new.replacingOccurrences(of: "\n", with: " ")
                        submit()
                    } else if new.count > Self.longest {
                        text = String(new.prefix(Self.longest))
                    }
                }
            button
        }
        .dynamicTypeSize(...DynamicTypeSize.accessibility2)
        .padding(.horizontal, margin)
        .padding(.vertical, 12)
        .background(alignment: .top) { EngravedRule() }
        .background { Palette.enamel.ignoresSafeArea() }
    }

    private var isEmpty: Bool { text.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty }

    @ViewBuilder private var button: some View {
        if isWriting {
            Button(action: stop) {
                key { RoundedRectangle(cornerRadius: 2).frame(width: 14, height: 14) }
            }
            .buttonStyle(.plain)
            .accessibilityLabel("Stop")
        } else {
            Button(action: submit) {
                key { UpArrow().stroke(style: StrokeStyle(lineWidth: 2.2, lineCap: .round, lineJoin: .round)).frame(width: 16, height: 18) }
                    .opacity(isEmpty ? 0.4 : 1)
            }
            .buttonStyle(.plain)
            .disabled(isEmpty)
            .accessibilityLabel("Send")
        }
    }

    private func key(@ViewBuilder _ sign: () -> some View) -> some View {
        sign()
            .foregroundStyle(Palette.enamel)
            .frame(width: 48, height: 48)
            .background(Palette.ink, in: .rect(cornerRadius: 9))
            .contentShape(.rect)
    }

    private func submit() {
        guard !isEmpty else { return }
        isFocused = false
        send()
    }
}

private struct UpArrow: Shape {
    func path(in r: CGRect) -> Path {
        Path { p in
            p.addLines([CGPoint(x: r.midX, y: r.maxY - 1), CGPoint(x: r.midX, y: r.minY + 1)])
            p.addLines([CGPoint(x: r.minX + 1, y: r.midY - 1), CGPoint(x: r.midX, y: r.minY + 1), CGPoint(x: r.maxX - 1, y: r.midY - 1)])
        }
    }
}

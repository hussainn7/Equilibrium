import SwiftUI

/// One question and its answer, set like a paragraph with a heading. No bubbles.
struct ExchangeView: View {
    let exchange: Exchange
    let retry: () -> Void

    @State private var wasCopied = false
    @Environment(\.dynamicTypeSize) private var textSize

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text(exchange.question).type(.section).foregroundStyle(Palette.ink).accessibilityAddTraits(.isHeader)
            if !exchange.answer.isEmpty {
                Text(exchange.answer)
                    .type(.reason)
                    .foregroundStyle(Palette.ink)
                    .textSelection(.enabled)
                    .contentTransition(.opacity)
            }
            footer
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.horizontal, margin)
        .padding(.top, 22)
        .padding(.bottom, 12)
        .animation(.easeOut(duration: 0.25), value: exchange.answer)
        .overlay(alignment: .bottom) { EngravedRule() }
        .onChange(of: exchange.state) { _, state in
            guard state == .done, exchange.source != nil else { return }
            AccessibilityNotification.Announcement(exchange.answer).post()
        }
    }

    @ViewBuilder private var footer: some View {
        switch exchange.state {
        case .writing:
            HStack(spacing: 10) {
                WorkingMark()
                Text(exchange.answer.isEmpty ? "\(writer?.writer ?? "The model") is reading your numbers" : "Writing")
                    .type(.label).foregroundStyle(Palette.ink2)
                    .transaction { $0.animation = nil }
            }
            .frame(minHeight: 44)
            .accessibilityElement(children: .combine)
        case .done:
            line(source) {
                Button(wasCopied ? "Copied" : "Copy", action: copy)
                    .buttonStyle(QuietButtonStyle())
                    .task(id: wasCopied) {
                        try? await Task.sleep(for: .seconds(2))
                        if !Task.isCancelled { wasCopied = false }
                    }
            }
        case .failed(let message):
            VStack(alignment: .leading, spacing: 2) {
                if message == "Stopped." {
                    Text("You stopped this answer.").type(.label).foregroundStyle(Palette.ink2)
                } else {
                    Notice(text: message)
                }
                Flow(spacing: 28, lineSpacing: 0) {
                    Button("Try again", action: retry).buttonStyle(QuietButtonStyle())
                    if message != "Stopped.", let writer {
                        NavigationLink("Model settings", value: AssistantPage.choice(writer)).buttonStyle(QuietButtonStyle())
                    }
                }
            }
        }
    }

    /// Who was asked. Nil when the rules answered.
    private var writer: AIChoice? { AIChoice.allCases.first { $0.name == exchange.source } }

    private var source: String {
        guard let writer else { return "By simple rules" }
        let who = writer == .onDevice ? writer.name : writer.writer
        return "\(who), checked against your numbers"
    }

    private func line(_ text: String, @ViewBuilder action: () -> some View) -> some View {
        let layout = textSize.isAccessibilitySize
            ? AnyLayout(VStackLayout(alignment: .leading, spacing: 0)) : AnyLayout(HStackLayout(spacing: 12))
        return layout {
            Text(text).type(.label).foregroundStyle(Palette.ink2).frame(maxWidth: .infinity, alignment: .leading)
            action()
        }
    }

    private func copy() {
        UIPasteboard.general.string = exchange.answer
        wasCopied = true
    }
}

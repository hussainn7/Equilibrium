import SwiftUI

/// Takes a question and the numbers to an assistant someone already uses. The link carries
/// health data, so the whole text is on screen before anything opens.
struct HandoffPage: View {
    let day: String
    @State var question: String

    @Environment(AppModel.self) private var model
    @Environment(\.openURL) private var openURL
    @State private var app = Handoff.chatGPT
    @State private var wasCopied = false

    private static let fallback = "What stands out in my numbers?"
    private static let field = "question"

    var body: some View {
        ScrollViewReader { reader in
            page
                .scrollDismissesKeyboard(.interactively)
                .onChange(of: question) {
                    wasCopied = false
                    // Keeps the last line above the keyboard while the field grows.
                    Task { reader.scrollTo(Self.field) }
                }
        }
    }

    private var page: some View {
        DetailScreen(title: "Ask in another app") {
            Opening("Use the assistant you have", "Any plan works, also a free one. " + (canFillIn ? "\(name) opens with your question and your numbers filled in." : "You copy your question and your numbers here and paste them into \(name)."))
            EngravedRule()
            VStack(alignment: .leading, spacing: 18) {
                Choices(options: Handoff.allCases.map { ($0, name($0)) }, selection: $app)
                EntryField(label: "Your question", example: Self.fallback, text: $question, isLong: true).id(Self.field)
            }
            .padding(.horizontal, margin)
            .padding(.vertical, 22)
            EngravedRule()
            if let prompt {
                RowSection("What \(name) gets", note: note) { Exact(text: prompt).padding(.top, 12) }
                VStack(spacing: 4) {
                    Button(canFillIn ? "Open \(name)" : "Copy and open \(name)") { open(prompt) }.buttonStyle(PrimaryButtonStyle())
                    Button(wasCopied ? "Copied" : "Only copy the text") {
                        UIPasteboard.general.string = prompt
                        wasCopied = true
                    }
                    .buttonStyle(QuietButtonStyle())
                }
                .padding(.horizontal, margin)
                .padding(.vertical, 20)
            }
        }
    }

    private var prompt: String? {
        let words = question.trimmingCharacters(in: .whitespacesAndNewlines)
        return model.context(for: day).map { Prompts.handoff($0, question: words.isEmpty ? Self.fallback : words) }
    }

    private var canFillIn: Bool { prompt.flatMap { app.url(prompt: $0) } != nil }

    private var note: String {
        let company: String
        switch app {
        case .chatGPT: company = "OpenAI"
        case .claude: company = "Anthropic"
        case .gemini: company = "Google"
        }
        let how = canFillIn ? "It may be sent as soon as \(name) opens, so read it first." : "\(name) can’t be filled in from outside. The text is copied, and you paste it there."
        return "\(how) From then on, \(company)’s terms apply."
    }

    private var name: String { name(app) }

    private func name(_ app: Handoff) -> String {
        switch app {
        case .chatGPT: return "ChatGPT"
        case .claude: return "Claude"
        case .gemini: return "Gemini"
        }
    }

    private func open(_ prompt: String) {
        if let url = app.url(prompt: prompt) {
            openURL(url)
        } else {
            UIPasteboard.general.string = prompt
            openURL(app.home)
        }
    }
}

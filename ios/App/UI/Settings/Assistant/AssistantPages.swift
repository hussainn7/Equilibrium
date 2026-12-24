import SwiftUI

/// Screens about who writes the words. Settings and Ask both lead here.
enum AssistantPage: Hashable { case choices, choice(AIChoice), models, sent }

extension View {
    func assistantPages() -> some View {
        navigationDestination(for: AssistantPage.self) { page in
            Group {
                switch page {
                case .choices: ChoicesPage()
                case .choice(let choice): ChoicePage(choice: choice)
                case .models: ModelsPage()
                case .sent: SentPage()
                }
            }
            .insideSheet()
        }
    }
}

extension Assistant {
    /// Who writes right now. The rules step in for a model that isn't ready.
    var writer: AIChoice { isReady ? settings.choice : .off }

    /// Where "My computer" is, when its address can lie outside the home network.
    var hostOutsideHome: String? {
        guard let provider = Provider.local(settings.localAddress), provider.mayLeaveHome else { return nil }
        return provider.baseURL.host()
    }
}

struct AssistantSummary: View {
    @Environment(AppModel.self) private var model

    var body: some View {
        RowSection("Who writes the words", note: "Scores never depend on this.") {
            PageLink(model.assistant.writer.writer, detail: detail, page: AssistantPage.choices)
        }
        .onAppear { model.assistant.refreshStatus() }
    }

    private var detail: String {
        switch model.assistant.writer {
        case .off: return "no AI"
        case .onDevice: return "free and private"
        case .local: return model.assistant.hostOutsideHome.map { "at \($0)" } ?? "in your own network"
        default: return "on your own account"
        }
    }
}

/// Every way to get words, from free to paid.
struct ChoicesPage: View {
    @Environment(AppModel.self) private var model
    @Environment(\.dynamicTypeSize) private var textSize

    private var assistant: Assistant { model.assistant }

    var body: some View {
        @Bindable var assistant = model.assistant
        DetailScreen(title: "Who writes the words") {
            Opening(
                assistant.writer == .off ? "Simple rules do the writing" : "\(assistant.writer.writer) does the writing",
                "Scores, ranges and advice always come from plain code. A language model can only do two things: word the explanation on Today, and answer questions of your own."
            )
            EngravedRule()
            RowSection("Free and private") { row(.onDevice) }
            RowSection("With an account you have", note: "Your numbers go to that company. The app asks you first.") {
                row(.chatGPT)
                ForEach([AIChoice.openRouter, .anthropic, .openAI, .gemini]) { choice in
                    Hairline()
                    row(choice)
                }
            }
            RowSection("Without an account") {
                row(.local)
                Hairline()
                row(.off)
            }
            if assistant.isReady {
                RowSection {
                    SwitchRow(
                        title: "Word the explanation on Today", detail: "Off means only your own questions go to the model.",
                        isOn: $assistant.settings.writesBrief
                    )
                }
            }
            Text("Every answer is checked before you see it. If it holds a number that isn’t in your data, or names an illness, it is thrown away. Answers are still made by AI, can be wrong, and are not medical advice.")
                .type(.label).foregroundStyle(Palette.ink2)
                .padding(.horizontal, margin)
                .padding(.vertical, 22)
        }
        .onAppear { assistant.refreshStatus() }
    }

    private func row(_ choice: AIChoice) -> some View {
        let isWriting = assistant.writer == choice
        return NavigationLink(value: AssistantPage.choice(choice)) {
            LineLabel(title: choice.name, detail: detail(choice)) {
                if choice == .chatGPT, !textSize.isAccessibilitySize { Tag(text: "Preview") }
                if isWriting { Icon(.check, scale: 0.85).foregroundStyle(Palette.ink).padding(.trailing, 2) }
            }
        }
        .buttonStyle(RowButtonStyle())
        .accessibilityAddTraits(isWriting ? .isSelected : [])
    }

    private func detail(_ choice: AIChoice) -> String {
        switch choice {
        case .onDevice: return assistant.onDevice.short
        case .off: return "simple rules"
        case .local:
            guard assistant.connected.contains(.local) else { return "Ollama, LM Studio" }
            return assistant.needsConsent(.local) ? "not allowed yet" : "connected"
        case .chatGPT:
            // The tag has no room next to very large words.
            return (assistant.isReady(choice) ? "connected" : "no extra cost") + (textSize.isAccessibilitySize ? ", preview" : "")
        case .openRouter: return assistant.isReady(choice) ? "connected" : "your credit"
        default: return assistant.isReady(choice) ? "connected" : "your own key"
        }
    }
}

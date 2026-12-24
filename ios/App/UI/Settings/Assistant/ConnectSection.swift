import SwiftUI

/// Sign-in, key or address, whichever this choice needs. Checked at once, so a mistake
/// shows here and not later as a missing answer.
struct ConnectSection: View {
    let choice: AIChoice

    @Environment(AppModel.self) private var model
    @Environment(\.openURL) private var openURL
    @State private var entry = ""
    @State private var problem: String?

    private var assistant: Assistant { model.assistant }

    var body: some View {
        Opening(title: title, text: choice.pitch) {
            if let caution = choice.caution { Text(caution).type(.label).foregroundStyle(Palette.ink2).padding(.top, 2) }
        }
        EngravedRule()
        switch choice {
        case .chatGPT, .openRouter: signIn
        case .local: address
        default: key
        }
        if choice.sendsDataToCompany {
            PageLink("Show what is sent", page: AssistantPage.sent)
            EngravedRule()
        }
    }

    private var title: String {
        switch choice {
        case .chatGPT: return "The ChatGPT plan you have"
        case .openRouter: return "One sign-in, many models"
        case .local: return "A model of your own"
        default: return "Your own \(choice.name) key"
        }
    }

    // MARK: Ways in

    private var signIn: some View {
        VStack(alignment: .leading, spacing: 18) {
            if let problem { Notice(text: problem) }
            Button {
                connect { choice == .chatGPT ? try await assistant.connectChatGPT() : try await assistant.connectOpenRouter() }
            } label: {
                label(choice == .chatGPT ? "Continue with ChatGPT" : "Sign in with OpenRouter", busy: "Waiting for \(choice.firstCompany)")
            }
            .buttonStyle(PrimaryButtonStyle())
            .disabled(assistant.isConnecting)
        }
        .padding(.horizontal, margin)
        .padding(.vertical, 24)
        .overlay(alignment: .bottom) { EngravedRule() }
    }

    private var key: some View {
        Part {
            VStack(alignment: .leading, spacing: 16) {
                if let page = choice.keyPage {
                    Text("Make a key on \(choice.company)’s page, copy it, and paste it here.").type(.reason)
                    Button("Open \(page.host() ?? "the page")") { openURL(page) }.buttonStyle(QuietButtonStyle())
                }
                EntryField(label: "API key", example: "Paste your key", text: $entry, isSecret: true, onPaste: submit, onSubmit: submit)
                    .textInputAutocapitalization(.never)
                    .autocorrectionDisabled()
                if let problem { Notice(text: problem) }
                Button(action: submit) { label("Connect", busy: "Checking the key") }
                    .buttonStyle(PrimaryButtonStyle())
                    .disabled(entry.isEmpty || assistant.isConnecting)
                Text("The key is kept in this iPhone’s Keychain and only ever sent to \(choice.company).").type(.label).foregroundStyle(Palette.ink2)
            }
        }
    }

    private var address: some View {
        Part {
            VStack(alignment: .leading, spacing: 16) {
                Directions("Both programs only listen to their own computer at first. In LM Studio, turn on **Serve on Local Network**. Start Ollama with **OLLAMA_HOST=0.0.0.0**.")
                EntryField(label: "Address of the computer", example: "192.168.1.20:11434", text: $entry, onPaste: {}, onSubmit: submit)
                    .keyboardType(.URL)
                    .textInputAutocapitalization(.never)
                    .autocorrectionDisabled()
                if let problem { Notice(text: problem) }
                Button(action: submit) { label("Connect", busy: "Looking for the computer") }
                    .buttonStyle(PrimaryButtonStyle())
                    .disabled(entry.isEmpty || assistant.isConnecting)
                Text("iOS asks once whether Equilibrium may find devices in your network. An address at home works while you are there. One from outside has to start with https. Small models that answer without thinking first do best.")
                    .type(.label).foregroundStyle(Palette.ink2)
            }
        }
    }

    @ViewBuilder private func label(_ text: String, busy: String) -> some View {
        if assistant.isConnecting {
            HStack(spacing: 12) {
                WorkingMark(color: Palette.enamel)
                Text(busy)
            }
        } else {
            Text(text)
        }
    }

    // MARK: Work

    private func submit() {
        guard !entry.isEmpty, !assistant.isConnecting else { return }
        connect {
            guard choice == .local else { return try await assistant.connect(choice, key: entry) }
            try await assistant.connectLocal(entry)
        }
    }

    private func connect(_ work: @escaping () async throws -> Void) {
        problem = nil
        Task {
            do { try await work() } catch {
                withAnimation(.easeOut(duration: 0.2)) { problem = ConnectProblem.words(for: error, choice) }
                if let problem { AccessibilityNotification.Announcement(problem).post() }
            }
        }
    }
}

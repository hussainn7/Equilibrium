import SwiftUI

/// One way to get words, step by step: what it is, permission to send numbers, connecting,
/// and once connected, using or leaving it.
struct ChoicePage: View {
    let choice: AIChoice

    @Environment(AppModel.self) private var model

    private var assistant: Assistant { model.assistant }
    private var isConnected: Bool { assistant.connected.contains(choice) }

    var body: some View {
        DetailScreen(title: choice.name) {
            VStack(alignment: .leading, spacing: 0) {
                switch choice {
                case .onDevice: OnDeviceSection()
                case .off:
                    Opening("Simple rules", choice.pitch)
                    EngravedRule()
                    UseSection(choice: .off)
                default:
                    if assistant.needsConsent(choice) {
                        ConsentSection(choice: choice)
                    } else if isConnected {
                        ConnectedSection(choice: choice)
                    } else {
                        ConnectSection(choice: choice)
                    }
                }
            }
        }
        // A new step starts at its top, not where the last one was scrolled to.
        .id(stage)
        .transition(.opacity)
        .animation(.easeOut(duration: 0.25), value: stage)
    }

    private var stage: Int { (assistant.needsConsent(choice) ? 0 : 1) + (isConnected ? 2 : 0) }
}

/// Apple's model: ready, or an honest reason why not.
private struct OnDeviceSection: View {
    @Environment(AppModel.self) private var model
    @Environment(\.scenePhase) private var phase

    var body: some View {
        let status = model.assistant.onDevice
        Opening(status.title, status.advice)
        EngravedRule()
        Part("What it is") { Text(AIChoice.onDevice.pitch).type(.reason) }
        if status == .ready {
            UseSection(choice: .onDevice)
        } else {
            VStack(alignment: .leading, spacing: 0) {
                if status != .notSupported {
                    Button("Look again") { model.assistant.refreshStatus() }.buttonStyle(QuietButtonStyle())
                }
                if model.assistant.settings.choice != .onDevice {
                    Text("You can choose it once it’s ready.").type(.label).foregroundStyle(Palette.ink2).padding(.vertical, 8)
                } else {
                    Text("As soon as it’s ready, it takes over by itself.").type(.label).foregroundStyle(Palette.ink2).padding(.vertical, 8)
                }
            }
            .padding(.horizontal, margin)
            .padding(.vertical, 12)
            .onChange(of: phase) { model.assistant.refreshStatus() }
        }
    }
}

/// Makes this one the writer, or says that it is.
private struct UseSection: View {
    let choice: AIChoice
    @Environment(AppModel.self) private var model

    var body: some View {
        Group {
            if model.assistant.settings.choice == choice {
                HStack(spacing: 10) {
                    Icon(.check)
                    Text(choice == .off ? "In use. No AI anywhere in the app." : "In use").type(.row, weight: 600)
                }
                .frame(minHeight: 54)
                .accessibilityElement(children: .combine)
            } else {
                Button("Use \(choice == .off ? "simple rules" : choice == .onDevice ? "this" : choice.writer.lowercasedYour)") {
                    model.assistant.settings.choice = choice
                }
                .buttonStyle(PrimaryButtonStyle())
            }
        }
        .padding(.horizontal, margin)
        .padding(.vertical, 20)
        .sensoryFeedback(.selection, trigger: model.assistant.settings.choice)
    }
}

private extension String {
    var lowercasedYour: String { hasPrefix("Your") ? prefix(1).lowercased() + dropFirst() : self }
}

/// Asked once per company, before anything can be sent.
private struct ConsentSection: View {
    let choice: AIChoice
    @Environment(AppModel.self) private var model
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        Opening("Send your numbers to \(recipient)?", choice.whyItAsks)
        EngravedRule()
        Part("What is sent") {
            VStack(alignment: .leading, spacing: 14) {
                Statements(items: [
                    "Recovery, sleep, load, heart rate variability and resting heart rate of seven days, one line each",
                    "What stands out on the day you look at",
                    "What you tapped in Notes, such as “late meal”",
                    "Your question and the answer before it",
                ])
                NavigationLink("Show what is sent", value: AssistantPage.sent).buttonStyle(QuietButtonStyle())
            }
        }
        Part("What is never sent") {
            Statements(items: [
                "Your name, age or location", "Heart rate by the minute", "The line you write yourself in Notes",
            ])
        }
        Part("When, and to whom") {
            VStack(alignment: .leading, spacing: 12) {
                Text(choice.whatHappensThere).type(.reason)
                Text("It is sent when you ask a question, and when there is something new to explain on Today. You can turn the second one off, and disconnect at any time.")
                    .type(.label).foregroundStyle(Palette.ink2)
            }
        }
        VStack(spacing: 4) {
            Button("Allow sending to \(choice == .local ? "it" : choice.firstCompany)") { model.assistant.allow(choice) }.buttonStyle(PrimaryButtonStyle())
            Button("Not now") { dismiss() }.buttonStyle(QuietButtonStyle())
        }
        .padding(.horizontal, margin)
        .padding(.top, 20)
        .padding(.bottom, 24)
        // An address is connected before the question comes up, so there is a way to drop it.
        if model.assistant.connected.contains(choice) {
            EngravedRule()
            DisconnectRow(choice: choice)
        }
    }

    private var recipient: String {
        choice == .local ? model.assistant.hostOutsideHome ?? "this address" : choice.firstCompany
    }
}

/// Connected and allowed: use it, pick a model, see what is sent, leave.
private struct ConnectedSection: View {
    let choice: AIChoice
    @Environment(AppModel.self) private var model

    private var assistant: Assistant { model.assistant }
    private var isChosen: Bool { assistant.settings.choice == choice }

    var body: some View {
        Opening("\(choice.owned) is connected", isChosen ? assistant.settings.duties : choice.pitch)
        EngravedRule()
        UseSection(choice: choice)
        EngravedRule()
        if isChosen {
            PageLink("Model", detail: modelName, page: AssistantPage.models)
            EngravedRule()
        }
        PageLink("Show what is sent", page: AssistantPage.sent)
        EngravedRule()
        DisconnectRow(choice: choice)
            .task(id: isChosen) { if isChosen, assistant.models.isEmpty { await assistant.loadModels() } }
    }

    private var modelName: String {
        if let id = assistant.settings.models[choice.rawValue] {
            return assistant.models.first { $0.id == id }?.name ?? id
        }
        return choice.standard(in: assistant.models)?.name ?? "chosen for you"
    }
}

private struct DisconnectRow: View {
    let choice: AIChoice
    @Environment(AppModel.self) private var model

    var body: some View {
        ConfirmButton(title: "Disconnect", explanation: goodbye) { model.assistant.disconnect(choice) }
            .padding(.horizontal, margin)
            .padding(.vertical, 10)
    }

    private var goodbye: String {
        switch choice {
        case .local: return "The app forgets the address."
        case .chatGPT: return "The app forgets the sign-in. Nothing more is sent to OpenAI."
        case .openRouter: return "The app forgets the sign-in. To delete the key itself, go to openrouter.ai."
        default: return "The key is deleted from this iPhone. It stays valid at \(choice.company) until you delete it there."
        }
    }
}

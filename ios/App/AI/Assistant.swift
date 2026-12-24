import Foundation
import Observation

/// Who writes the words. The scores never depend on this.
enum AIChoice: String, Codable, CaseIterable, Identifiable, Sendable {
    case onDevice, chatGPT, openRouter, anthropic, openAI, gemini, local, off

    var id: String { rawValue }

    var name: String {
        switch self {
        case .onDevice: return "On this iPhone"
        case .chatGPT: return "ChatGPT plan"
        case .openRouter: return "OpenRouter"
        case .anthropic: return "Claude"
        case .openAI: return "OpenAI"
        case .gemini: return "Gemini"
        case .local: return "My computer"
        case .off: return "No AI"
        }
    }

    /// How it is paid for, in a few words.
    var detail: String {
        switch self {
        case .onDevice: return "Free and private"
        case .chatGPT: return "Uses the plan you already pay for"
        case .openRouter: return "Sign in, no key to paste"
        case .anthropic, .openAI, .gemini: return "Your own API key"
        case .local: return "Ollama, LM Studio and others"
        case .off: return "Written by simple rules"
        }
    }

    /// Everything except the phone itself, a computer at home and the rules.
    var sendsDataToCompany: Bool {
        switch self {
        case .onDevice, .local, .off: return false
        default: return true
        }
    }

    var takesKey: Bool { self == .anthropic || self == .openAI || self == .gemini }

    /// Where to make a key.
    var keyPage: URL? {
        switch self {
        case .anthropic: return URL(string: "https://platform.claude.com/settings/keys")
        case .openAI: return URL(string: "https://platform.openai.com/api-keys")
        case .gemini: return URL(string: "https://aistudio.google.com/apikey")
        default: return nil
        }
    }

    /// The company named when asking for permission.
    var company: String {
        switch self {
        case .chatGPT, .openAI: return "OpenAI"
        case .anthropic: return "Anthropic"
        case .gemini: return "Google"
        case .openRouter: return "OpenRouter and the model you pick"
        default: return name
        }
    }
}

struct AISettings: Codable, Equatable, Sendable {
    var choice = AIChoice.onDevice
    /// The model picked per provider; missing means our default.
    var models: [String: String] = [:]
    var localAddress = ""
    /// Providers the person agreed to send their numbers to.
    var consented: Set<String> = []
    /// Let the model word the explanation on Today.
    var writesBrief = true
}

struct Exchange: Identifiable, Equatable {
    enum State: Equatable { case writing, done, failed(String) }

    let id = UUID()
    /// The day the question is about.
    let day: String
    let question: String
    var answer = ""
    var state = State.writing
    /// "On this iPhone", "Claude", or nil when the rules answered.
    var source: String?
}

enum AssistantError: LocalizedError {
    case notConnected, needsConsent, unreliable, badAddress, notPrivate

    var errorDescription: String? {
        switch self {
        case .notConnected: return "No model is connected yet."
        case .needsConsent: return "Allow sending your numbers first."
        case .unreliable: return "The answer didn’t match your data, so it isn’t shown. Try asking differently."
        case .badAddress: return "Enter an address like 192.168.1.20:11434."
        case .notPrivate: return "Use an https address. Plain http only works with addresses in your own network, like 192.168.1.20."
        }
    }
}

/// Puts words to the numbers. A model may only phrase what the app computed: every answer
/// is checked before it is shown, and the rules step in when there is no model.
@MainActor
@Observable
final class Assistant {
    var settings: AISettings {
        didSet {
            guard settings != oldValue else { return }
            defaults.set(try? JSONEncoder().encode(settings), forKey: Self.settingsKey)
            // Another provider has other models.
            if settings.choice != oldValue.choice { models = [] }
        }
    }

    private(set) var onDevice = OnDeviceStatus.current
    private(set) var connected: Set<AIChoice> = []
    /// Models of the chosen provider, for the picker in Settings.
    private(set) var models: [RemoteClient.Model] = []
    private(set) var isConnecting = false
    private(set) var exchanges: [Exchange] = []
    /// Wording for Today, by day and state.
    private var written: [String: String] = [:]

    private let secrets: SecretStore
    private let login = LoginFlow()
    private let defaults = UserDefaults.standard
    private let mock: URL?
    private var refreshTask: Task<ChatGPTSession, Error>?
    private var answerTask: Task<Void, Never>?
    /// Counts up when everything is erased, so that work begun before can't bring anything back.
    private var erasures = 0

    private static let settingsKey = "assistant"
    private static let writtenKey = "assistantBriefs"
    private static let hostKey = "assistantHostID"
    private static let chatGPTClientKey = "assistantChatGPTClient"

    init(secrets: SecretStore = Keychain(service: "\(AppGroup.appID).ai")) {
        self.secrets = secrets
        mock = Self.mockURL
        settings = defaults.data(forKey: Self.settingsKey).flatMap { try? JSONDecoder().decode(AISettings.self, from: $0) } ?? AISettings()
        written = defaults.dictionary(forKey: Self.writtenKey) as? [String: String] ?? [:]
        connected = Set(AIChoice.allCases.filter { secrets.read($0.rawValue) != nil })
        if !settings.localAddress.isEmpty { connected.insert(.local) }
    }

    /// `-mockAI http://127.0.0.1:8788` points a debug build at tools/mock-ai.
    private static var mockURL: URL? {
        #if DEBUG
        return UserDefaults.standard.string(forKey: "mockAI").flatMap(URL.init)
        #else
        return nil
        #endif
    }

    // MARK: State

    /// True when free questions can be asked and briefs written.
    var isReady: Bool { isReady(settings.choice) }

    func isReady(_ choice: AIChoice) -> Bool {
        switch choice {
        case .off: return false
        case .onDevice: return onDevice == .ready
        default: return connected.contains(choice) && !needsConsent(choice)
        }
    }

    func needsConsent(_ choice: AIChoice) -> Bool {
        let leaves = choice == .local ? Provider.local(settings.localAddress)?.mayLeaveHome == true : choice.sendsDataToCompany
        return leaves && !settings.consented.contains(choice.rawValue)
    }

    func allow(_ choice: AIChoice) { settings.consented.insert(choice.rawValue) }

    func refreshStatus() { onDevice = .current }

    // MARK: Connecting

    func connectOpenRouter() async throws {
        try await connecting {
            var provider = OpenRouterLogin()
            if let mock { provider.page = mock.appending(path: "openrouter/auth"); provider.api = mock.appending(path: "openrouter/api/v1") }
            let pkce = PKCE(), state = UUID().uuidString, page = provider
            let (_, callback) = try await login.run { page.authorizeURL(redirect: $0, pkce: pkce, state: state) }
            save(try await provider.key(from: callback, state: state, pkce: pkce), for: .openRouter)
        }
    }

    func connectChatGPT() async throws {
        try await connecting {
            let provider = chatGPTLogin, pkce = PKCE(), state = UUID().uuidString, nonce = UUID().uuidString
            let host = defaults.string(forKey: Self.hostKey) ?? "urn:uuid:\(UUID().uuidString.lowercased())"
            defaults.set(host, forKey: Self.hostKey)
            let known = defaults.string(forKey: Self.chatGPTClientKey)
            let (redirect, callback) = try await login.run {
                provider.authorizeURL(redirect: $0, pkce: pkce, state: state, nonce: nonce, hostID: host, clientID: known)
            }
            let session = try await provider.exchange(
                callback, state: state, nonce: nonce, redirect: redirect, pkce: pkce, clientID: known
            )
            defaults.set(session.clientID, forKey: Self.chatGPTClientKey)
            save(session)
        }
    }

    /// Asks the provider for its models first, so a wrong key is noticed right away.
    func connect(_ choice: AIChoice, key: String) async throws {
        try await connecting {
            let key = key.trimmingCharacters(in: .whitespacesAndNewlines)
            _ = try await client(choice, credential: key).models()
            save(key, for: choice)
        }
    }

    func connectLocal(_ address: String) async throws {
        try await connecting {
            let client = try localClient(address)
            let found: [RemoteClient.Model]
            do {
                found = try await client.models()
            } catch is URLError {
                // The first request fails while iOS asks for local network access.
                try await Task.sleep(for: .seconds(2))
                found = try await client.models()
            }
            settings.localAddress = address
            // Permission was for the address before.
            settings.consented.remove(AIChoice.local.rawValue)
            connected.insert(.local)
            settings.choice = .local
            models = found
        }
    }

    private func localClient(_ address: String) throws -> RemoteClient {
        guard let provider = Provider.local(address) else { throw AssistantError.badAddress }
        guard provider.isPrivateEnough else { throw AssistantError.notPrivate }
        return RemoteClient(provider: provider, credential: nil)
    }

    func disconnect(_ choice: AIChoice) {
        secrets.delete(choice.rawValue)
        connected.remove(choice)
        settings.consented.remove(choice.rawValue)
        if choice == .local { settings.localAddress = "" }
        if settings.choice == choice { settings.choice = .onDevice }
    }

    func eraseEverything() {
        erasures += 1
        answerTask?.cancel()
        AIChoice.allCases.forEach { secrets.delete($0.rawValue) }
        [Self.settingsKey, Self.writtenKey, Self.hostKey, Self.chatGPTClientKey].forEach(defaults.removeObject)
        connected = []
        exchanges = []
        written = [:]
        settings = AISettings()
    }

    private func connecting(_ work: () async throws -> Void) async throws {
        isConnecting = true
        defer { isConnecting = false }
        let before = erasures
        try await work()
        // Erased meanwhile, so what has just arrived goes too.
        if erasures != before { eraseEverything() }
    }

    private func save(_ key: String, for choice: AIChoice) {
        secrets.write(choice.rawValue, Data(key.utf8))
        connected.insert(choice)
        settings.choice = choice
        models = []
    }

    private func save(_ session: ChatGPTSession) {
        secrets.write(AIChoice.chatGPT.rawValue, (try? JSONEncoder().encode(session)) ?? Data())
        connected.insert(.chatGPT)
        settings.choice = .chatGPT
        models = []
    }

    // MARK: Models

    func loadModels() async {
        let choice = settings.choice
        guard connected.contains(choice), let client = try? await client(),
              let found = try? await client.models(), choice == settings.choice else { return }
        models = found
    }

    private func model(_ client: RemoteClient) async throws -> String {
        if let picked = settings.models[settings.choice.rawValue] { return picked }
        if models.isEmpty { models = try await client.models() }
        guard let id = client.defaultModel(from: models) else { throw RemoteError.modelNotFound }
        return id
    }

    // MARK: Words for Today

    /// Better wording for the explanation on Today, or nil to keep the rules' text.
    /// Written once per day and state, so opening the app again costs nothing.
    func explanation(for day: DaySummary, context: DailyContext) async -> String? {
        guard settings.writesBrief, isReady, let recovery = day.recovery, !recovery.isCalibrating else { return nil }
        let key = [
            day.date, "\(recovery.score)", day.balance.state.rawValue, settings.choice.rawValue,
            settings.models[settings.choice.rawValue] ?? "", context.hidesScores ? "words" : "scores",
        ].joined(separator: "|")
        if let text = written[key] { return text.isEmpty ? nil : text }
        let before = erasures
        var text = ""
        do {
            text = try await generate([ChatMessage(.user, Prompts.brief(context))], sources: [context.rendered()], onText: { _ in })
        } catch AssistantError.unreliable {
            // Remembered as empty, so that nobody pays for the same failure again.
        } catch {
            return nil
        }
        if text.count >= 320 { text = "" }
        guard erasures == before else { return nil }
        written = written.filter { $0.key > DayKey.addDays(day.date, -3) }
        written[key] = text
        defaults.set(written, forKey: Self.writtenKey)
        return text.isEmpty ? nil : text
    }

    // MARK: Questions

    /// The fixed questions. Answered by rules, so they work on every phone.
    func ask(_ question: RuleAnswers.Question, day: DaySummary, history: [DaySummary], hour: Int, hidesScores: Bool) {
        let answer = RuleAnswers.answer(question, day: day, history: history, hour: hour, hidesScores: hidesScores)
        exchanges.append(Exchange(day: day.date, question: question.text, answer: answer, state: .done))
    }

    func ask(_ question: String, context: DailyContext) {
        let question = question.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !question.isEmpty else { return }
        answerTask?.cancel()
        let last = exchanges.last { $0.state == .done && $0.day == context.date }
        var exchange = Exchange(day: context.date, question: question)
        exchange.source = settings.choice.name
        exchanges.append(exchange)

        var messages: [ChatMessage] = []
        if let last { messages = [ChatMessage(.user, last.question), ChatMessage(.assistant, last.answer)] }
        messages.append(ChatMessage(.user, Prompts.question(question, context: context)))

        answerTask = Task {
            do {
                let sources = [context.rendered(includeDays: true), question, last?.answer ?? ""]
                let text = try await generate(messages, sources: sources) { ready in
                    self.update(exchange.id) { $0.answer = ready }
                }
                update(exchange.id) { $0.answer = text; $0.state = .done }
            } catch is CancellationError {
                update(exchange.id) { $0.state = .failed("Stopped.") }
            } catch {
                update(exchange.id) { $0.answer = ""; $0.state = .failed(error.localizedDescription) }
            }
        }
    }

    func stop() { answerTask?.cancel() }
    func clear() { stop(); exchanges = [] }

    private func update(_ id: UUID, _ change: (inout Exchange) -> Void) {
        guard let i = exchanges.firstIndex(where: { $0.id == id }) else { return }
        change(&exchanges[i])
    }

    // MARK: Generating

    /// Streams checked sentences to `onText` and returns the whole answer. An answer that
    /// fails the check gets one more try.
    private func generate(_ messages: [ChatMessage], sources: [String], onText: (String) -> Void) async throws -> String {
        var messages = messages
        for _ in 0..<2 {
            var gate = AnswerGate(sources: sources)
            var text = ""
            for try await soFar in try await stream(messages) {
                text = soFar
                if let ready = gate.feed(text) { onText(ready) }
            }
            try Task.checkCancellation()
            text = text.trimmingCharacters(in: .whitespacesAndNewlines)
            let check = gate.finish(text)
            if check == .ok { return text }
            messages += [ChatMessage(.assistant, text.isEmpty ? "-" : text), ChatMessage(.user, Prompts.correction(check))]
        }
        throw AssistantError.unreliable
    }

    /// The whole text so far, whichever model writes it.
    private func stream(_ messages: [ChatMessage]) async throws -> AsyncThrowingStream<String, Error> {
        guard isReady else { throw needsConsent(settings.choice) ? AssistantError.needsConsent : AssistantError.notConnected }
        if settings.choice == .onDevice {
            return OnDeviceModel.stream(messages.map(\.text).joined(separator: "\n\n"))
        }
        let client = try await client()
        let deltas = client.stream(model: try await model(client), system: Prompts.system, messages: messages)
        return AsyncThrowingStream { continuation in
            let task = Task {
                do {
                    var text = ""
                    for try await delta in deltas {
                        text += delta
                        continuation.yield(text)
                    }
                    continuation.finish()
                } catch {
                    continuation.finish(throwing: error)
                }
            }
            continuation.onTermination = { _ in task.cancel() }
        }
    }

    // MARK: Credentials

    private func client() async throws -> RemoteClient {
        switch settings.choice {
        case .chatGPT:
            return client(.chatGPT, credential: try await chatGPTToken())
        case .local:
            return try localClient(settings.localAddress)
        default:
            guard let data = secrets.read(settings.choice.rawValue) else { throw AssistantError.notConnected }
            return client(settings.choice, credential: String(decoding: data, as: UTF8.self))
        }
    }

    private func client(_ choice: AIChoice, credential: String) -> RemoteClient {
        var provider: Provider
        switch choice {
        case .chatGPT: provider = .chatGPT
        case .openAI: provider = .openAI
        case .anthropic: provider = .anthropic
        case .gemini: provider = .gemini
        default: provider = .openRouter
        }
        if let mock { provider.baseURL = mock.appending(path: "\(provider.id)/api/v1") }
        return RemoteClient(provider: provider, credential: credential)
    }

    private var chatGPTLogin: ChatGPTLogin {
        var login = ChatGPTLogin()
        if let mock { login.page = mock.appending(path: "chatgpt/authorize"); login.tokenURL = mock.appending(path: "chatgpt/token") }
        return login
    }

    private func chatGPTToken() async throws -> String {
        guard let data = secrets.read(AIChoice.chatGPT.rawValue),
              let session = try? JSONDecoder().decode(ChatGPTSession.self, from: data) else { throw AssistantError.notConnected }
        guard session.expiresSoon else { return session.accessToken }
        let task = refreshTask ?? Task {
            defer { refreshTask = nil }
            let fresh = try await chatGPTLogin.refresh(session)
            // Disconnected or signed in again meanwhile: this session is over.
            guard secrets.read(AIChoice.chatGPT.rawValue) == data else { throw AssistantError.notConnected }
            secrets.write(AIChoice.chatGPT.rawValue, try JSONEncoder().encode(fresh))
            return fresh
        }
        refreshTask = task
        return try await task.value.accessToken
    }
}

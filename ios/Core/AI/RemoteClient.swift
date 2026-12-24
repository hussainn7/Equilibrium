import Foundation

/// Three wire formats cover every provider we support.
public enum WireFormat: String, Codable, Sendable {
    case chatCompletions // OpenRouter, Gemini, Ollama, LM Studio, llama.cpp, vLLM
    case responses       // OpenAI key and ChatGPT plan
    case anthropic
}

public struct Provider: Codable, Hashable, Sendable, Identifiable {
    public var id: String
    public var name: String
    public var format: WireFormat
    public var baseURL: URL
    /// Tried in order against the live model list.
    public var preferredModels: [String]

    public static let openRouter = Provider(
        id: "openrouter", name: "OpenRouter", format: .chatCompletions,
        baseURL: URL(string: "https://openrouter.ai/api/v1")!,
        preferredModels: ["~openai/gpt-luna-latest", "~anthropic/claude-haiku-latest"]
    )
    public static let openAI = Provider(
        id: "openai", name: "OpenAI", format: .responses,
        baseURL: URL(string: "https://api.openai.com/v1")!, preferredModels: ["gpt-6-luna"]
    )
    /// Same endpoint, but the token comes from "Continue with ChatGPT".
    public static let chatGPT = Provider(
        id: "chatgpt", name: "ChatGPT plan", format: .responses,
        baseURL: URL(string: "https://api.openai.com/v1")!, preferredModels: ["gpt-6-luna", "gpt-6.2-sol"]
    )
    public static let anthropic = Provider(
        id: "anthropic", name: "Claude", format: .anthropic,
        baseURL: URL(string: "https://api.anthropic.com/v1")!,
        preferredModels: ["claude-opus-5-5", "claude-sonnet-5-5", "claude-haiku-5-5"]
    )
    public static let gemini = Provider(
        id: "gemini", name: "Gemini", format: .chatCompletions,
        baseURL: URL(string: "https://generativelanguage.googleapis.com/v1beta/openai")!,
        preferredModels: ["gemini-3.5-flash-lite", "gemini-helium"]
    )
    /// A model on the person's own computer. Accepts "mac.local:1234", "192.168.1.20:11434"
    /// and full addresses; nil for anything else.
    public static func local(_ address: String) -> Provider? {
        var text = address.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !text.isEmpty else { return nil }
        if !text.contains("://") { text = "http://" + text }
        while text.hasSuffix("/") { text.removeLast() }
        if !text.hasSuffix("/v1") { text += "/v1" }
        guard let url = URL(string: text), url.host?.isEmpty == false,
              ["http", "https"].contains(url.scheme?.lowercased()) else { return nil }
        return Provider(id: "local", name: "My computer", format: .chatCompletions, baseURL: url, preferredModels: [])
    }

    /// Plain http can be read on the way, so it only goes to addresses that exist at home.
    public var isPrivateEnough: Bool {
        baseURL.scheme?.lowercased() == "https" || HomeNetwork.contains(baseURL.host ?? "")
    }

    /// An https address may lie anywhere, so the person is asked before numbers go there.
    public var mayLeaveHome: Bool { id != "local" || baseURL.scheme?.lowercased() == "https" }
}

/// The addresses that are never reached through the internet.
enum HomeNetwork {
    static func contains(_ host: String) -> Bool {
        let host = host.lowercased().trimmingCharacters(in: ["[", "]", "."])
        if host.contains(":") {
            // Loopback, link-local fe80::/10 and unique local fc00::/7.
            let start = UInt16(host.prefix { $0 != ":" }, radix: 16) ?? 0
            return host == "::1" || (0xfe80...0xfebf).contains(start) || (0xfc00...0xfdff).contains(start)
        }
        let parts = host.split(separator: ".", omittingEmptySubsequences: false).map { UInt8($0) }
        if parts.count == 4, let a = parts[0], let b = parts[1], parts[2] != nil, parts[3] != nil {
            switch (a, b) {
            case (127, _), (10, _), (192, 168), (169, 254), (172, 16...31): return true
            default: return false
            }
        }
        // A name like "mac" or "mac.local". A bare number would be an address in disguise.
        return host.first?.isLetter == true && (!host.contains(".") || host.hasSuffix(".local"))
    }
}

public struct ChatMessage: Codable, Hashable, Sendable {
    public enum Role: String, Codable, Sendable { case user, assistant }
    public var role: Role
    public var text: String
    public init(_ role: Role, _ text: String) { self.role = role; self.text = text }
}

public enum RemoteError: Error, Equatable, Sendable, LocalizedError {
    case badKey, noCredit, planLimit, rateLimited(retryAfter: Int?), modelNotFound, refused, cutOff
    case server(status: Int, message: String)
    case incomplete

    public var errorDescription: String? {
        switch self {
        case .badKey: return "The key or sign-in was not accepted. Connect again."
        case .noCredit: return "There is no credit left on this account."
        case .planLimit: return "Your ChatGPT plan has reached its limit for now."
        case .rateLimited: return "Too many requests. Try again in a minute."
        case .modelNotFound: return "This model is no longer available. Pick another one in Settings."
        case .refused: return "The model declined to answer this."
        case .cutOff, .incomplete: return "The answer broke off. Try again."
        case .server(let status, let message): return message.isEmpty ? "The provider had a problem (\(status))." : message
        }
    }
}

public struct RemoteClient: Sendable {
    public let provider: Provider
    /// Nil for a local server without a key.
    public let credential: String?
    public var session: URLSession = .traceless

    public init(provider: Provider, credential: String?, session: URLSession = .traceless) {
        self.provider = provider
        self.credential = credential
        self.session = session
    }

    // MARK: Requests

    private func request(_ path: String) -> URLRequest {
        var r = URLRequest(url: URL(string: provider.baseURL.absoluteString + "/" + path)!)
        r.timeoutInterval = 60
        if let credential {
            if provider.format == .anthropic {
                r.setValue(credential, forHTTPHeaderField: "x-api-key")
            } else {
                r.setValue("Bearer \(credential)", forHTTPHeaderField: "Authorization")
            }
        }
        if provider.format == .anthropic {
            r.setValue("2026-10-21", forHTTPHeaderField: "anthropic-version")
        }
        return r
    }

    /// No temperature anywhere: Anthropic and the ChatGPT plan reject it.
    func chatRequest(model: String, system: String, messages: [ChatMessage]) throws -> URLRequest {
        let turns: [[String: Any]] = messages.map { ["role": $0.role.rawValue, "content": $0.text] }
        var body: [String: Any] = ["model": model, "stream": true]
        let path: String
        switch provider.format {
        case .chatCompletions:
            path = "chat/completions"
            body["messages"] = [["role": "system", "content": system]] + turns
            if provider.id == Provider.openRouter.id {
                // Only endpoints that neither train on nor store the text.
                body["provider"] = ["data_collection": "deny", "zdr": true]
            }
            if provider.id == "local" {
                // Small thinking models otherwise spend the whole window on thoughts.
                body["reasoning_effort"] = "none"
            }
        case .responses:
            path = "responses"
            body["instructions"] = system
            body["input"] = turns
            body["store"] = false
            body["reasoning"] = ["effort": "low"]
        case .anthropic:
            path = "messages"
            body["system"] = system
            body["messages"] = turns
            body["max_tokens"] = 16_000 // Includes thinking.
            body["output_config"] = ["effort": "low"]
            // When a safety filter declines by mistake, another Claude model answers instead.
            if Self.supportsFallbacks(model) { body["fallbacks"] = "default" }
        }
        var r = request(path)
        r.httpMethod = "POST"
        r.setValue("application/json", forHTTPHeaderField: "Content-Type")
        r.setValue("text/event-stream", forHTTPHeaderField: "Accept")
        if body["fallbacks"] != nil {
            r.setValue("server-side-fallback-2026-07-01", forHTTPHeaderField: "anthropic-beta")
        }
        r.httpBody = try JSONSerialization.data(withJSONObject: body)
        return r
    }

    static func supportsFallbacks(_ model: String) -> Bool {
        ["claude-opus-5", "claude-sonnet-5-5", "claude-fable-5"].contains { model.hasPrefix($0) }
    }

    // MARK: Streaming

    /// Yields text deltas.
    public func stream(model: String, system: String, messages: [ChatMessage]) -> AsyncThrowingStream<String, Error> {
        AsyncThrowingStream { continuation in
            let task = Task {
                do {
                    let (bytes, response) = try await session.bytes(for: chatRequest(model: model, system: system, messages: messages))
                    let http = response as? HTTPURLResponse
                    guard http?.statusCode == 200 else {
                        var data = Data()
                        for try await byte in bytes.prefix(20_000) { data.append(byte) }
                        throw Self.error(status: http?.statusCode ?? 0, body: data, retryAfter: http?.value(forHTTPHeaderField: "Retry-After"))
                    }
                    var parser = StreamParser(format: provider.format)
                    for try await line in bytes.lines {
                        if let text = try parser.text(from: line) { continuation.yield(text) }
                        if parser.isDone { break }
                    }
                    guard parser.isDone else { throw RemoteError.incomplete }
                    continuation.finish()
                } catch {
                    continuation.finish(throwing: error)
                }
            }
            continuation.onTermination = { _ in task.cancel() }
        }
    }

    // MARK: Models

    public struct Model: Hashable, Sendable, Identifiable {
        public let id: String
        public let name: String
    }

    /// The live list, so ids in the app cannot go stale.
    public func models() async throws -> [Model] {
        let (data, response) = try await session.data(for: request(provider.format == .anthropic ? "models?limit=1000" : "models"))
        let status = (response as? HTTPURLResponse)?.statusCode ?? 0
        guard status == 200 else { throw Self.error(status: status, body: data, retryAfter: nil) }
        return Self.models(from: data)
    }

    static func models(from data: Data) -> [Model] {
        guard let root = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else { return [] }
        // The ChatGPT plan lists "models" with slugs, everyone else "data" with ids.
        // llama.cpp sends both, and its "models" have neither.
        let lists = ["models", "data"].map { key in (root[key] as? [[String: Any]] ?? []).compactMap(model) }
        return lists.first { !$0.isEmpty } ?? []
    }

    private static func model(from item: [String: Any]) -> Model? {
        if let visibility = item["visibility"] as? String, visibility != "list" { return nil }
        // Every request to Claude sets an effort, which its oldest models reject.
        let effort = (item["capabilities"] as? [String: Any])?["effort"] as? [String: Any]
        if effort?["supported"] as? Bool == false { return nil }
        guard var id = item["slug"] as? String ?? item["id"] as? String else { return nil }
        if id.hasPrefix("models/") { id.removeFirst("models/".count) } // Gemini
        return Model(id: id, name: item["display_name"] as? String ?? item["name"] as? String ?? id)
    }

    public func defaultModel(from available: [Model]) -> String? {
        provider.preferredModels.first { id in available.contains { $0.id == id } } ?? available.first?.id
    }

    // MARK: Errors

    static func error(status: Int, body: Data, retryAfter: String?) -> RemoteError {
        let root = (try? JSONSerialization.jsonObject(with: body)) as? [String: Any]
            ?? ((try? JSONSerialization.jsonObject(with: body)) as? [[String: Any]])?.first // Gemini wraps errors in a list
        let inner = root?["error"] as? [String: Any]
        let code = (inner?["code"] as? String) ?? ((root?["detail"] as? [String: Any])?["code"] as? String) ?? ""
        let message = inner?["message"] as? String ?? root?["detail"] as? String ?? root?["error"] as? String ?? ""
        switch (status, code) {
        case (_, "subscription_sharing_usage_limit_exceeded"), (_, "subscription_sharing_usage_unavailable"): return .planLimit
        case (_, "insufficient_quota"), (402, _): return .noCredit
        case (401, _): return .badKey
        case (400, _) where message.localizedCaseInsensitiveContains("api key"): return .badKey // Gemini
        case (404, _): return .modelNotFound
        case (429, _), (529, _): return .rateLimited(retryAfter: retryAfter.flatMap(Int.init))
        default: return .server(status: status, message: String(message.prefix(300)))
        }
    }
}

/// Reads one line of a server-sent event stream. All three formats put one JSON
/// object on one "data:" line, so event names can be ignored.
struct StreamParser {
    let format: WireFormat
    private(set) var isDone = false

    init(format: WireFormat) { self.format = format }

    mutating func text(from line: String) throws -> String? {
        // Skips blanks, "event:" lines and comments such as ": OPENROUTER PROCESSING".
        guard line.hasPrefix("data:") else { return nil }
        let payload = line.dropFirst(5).trimmingCharacters(in: .whitespaces)
        if payload == "[DONE]" { isDone = true; return nil }
        guard let event = try? JSONSerialization.jsonObject(with: Data(payload.utf8)) as? [String: Any] else { return nil }

        if format == .chatCompletions {
            // Some servers send "error": null with every piece.
            if let error = event["error"], !(error is NSNull) { throw RemoteClient.error(status: 200, body: Data(payload.utf8), retryAfter: nil) }
            let choice = (event["choices"] as? [[String: Any]])?.first
            if choice?["finish_reason"] as? String == "length" { throw RemoteError.cutOff }
            if choice?["finish_reason"] as? String == "content_filter" { throw RemoteError.refused }
            return ((choice?["delta"] as? [String: Any])?["content"] as? String).flatMap { $0.isEmpty ? nil : $0 }
        }

        switch event["type"] as? String {
        case "response.output_text.delta":
            return event["delta"] as? String
        case "content_block_delta":
            let delta = event["delta"] as? [String: Any]
            return delta?["type"] as? String == "text_delta" ? delta?["text"] as? String : nil
        case "message_delta":
            switch (event["delta"] as? [String: Any])?["stop_reason"] as? String {
            case "refusal": throw RemoteError.refused
            case "max_tokens": throw RemoteError.cutOff
            default: return nil
            }
        case "response.completed", "message_stop":
            isDone = true
            return nil
        case "response.incomplete":
            throw RemoteError.cutOff
        case "response.failed":
            let inner = try JSONSerialization.data(withJSONObject: event["response"] as? [String: Any] ?? [:])
            throw RemoteClient.error(status: 200, body: inner, retryAfter: nil)
        case "error":
            throw RemoteClient.error(status: 200, body: Data(payload.utf8), retryAfter: nil)
        default:
            return nil
        }
    }
}

import Foundation
import CryptoKit

// MARK: - Configuration

/// An iOS OAuth client. These have no secret; PKCE protects the code exchange.
public struct GoogleOAuthConfig: Sendable, Hashable {
    public var clientID: String

    public init(clientID: String) {
        self.clientID = clientID.trimmingCharacters(in: .whitespacesAndNewlines)
    }

    /// Google hands the result back on the reversed client id:
    /// "123-abc.apps.googleusercontent.com" → "com.googleusercontent.apps.123-abc".
    public var callbackScheme: String? {
        let suffix = ".apps.googleusercontent.com"
        guard clientID.hasSuffix(suffix) else { return nil }
        let id = clientID.dropLast(suffix.count)
        guard !id.isEmpty, id.allSatisfy({ $0.isASCII && ($0.isLetter || $0.isNumber || $0 == "-") }) else { return nil }
        return "com.googleusercontent.apps." + id
    }

    public var redirectURI: String? { callbackScheme.map { $0 + ":/oauth2redirect" } }
    public var isValid: Bool { callbackScheme != nil }
}

/// Read-only access to the four groups of data the app uses.
public enum HealthScope: String, CaseIterable, Sendable {
    case activity = "googlehealth.activity_and_fitness.readonly"
    case metrics = "googlehealth.health_metrics_and_measurements.readonly"
    case sleep = "googlehealth.sleep.readonly"
    case profile = "googlehealth.profile.readonly"

    public var url: String { "https://www.googleapis.com/auth/" + rawValue }
    public static var joined: String { allCases.map(\.url).joined(separator: " ") }
}

/// Where Google's services live. Replaced by the local mock server in development.
public struct GoogleEndpoints: Sendable, Hashable {
    public var authorize: URL
    public var token: URL
    public var revoke: URL
    public var health: URL

    public static let production = GoogleEndpoints(
        authorize: URL(string: "https://accounts.google.com/o/oauth2/v2/auth")!,
        token: URL(string: "https://oauth2.googleapis.com/token")!,
        revoke: URL(string: "https://oauth2.googleapis.com/revoke")!,
        health: URL(string: "https://health.googleapis.com/v4")!
    )

    public static func mock(_ base: URL) -> GoogleEndpoints {
        GoogleEndpoints(
            authorize: base.appendingPathComponent("o/oauth2/v2/auth"),
            token: base.appendingPathComponent("token"),
            revoke: base.appendingPathComponent("revoke"),
            health: base.appendingPathComponent("v4")
        )
    }
}

// MARK: - PKCE

public struct PKCE: Sendable {
    public let verifier: String
    public let challenge: String

    public init() {
        var generator = SystemRandomNumberGenerator()
        let bytes = (0..<32).map { _ in UInt8.random(in: .min ... .max, using: &generator) }
        self.init(verifier: Data(bytes).base64URLEncoded)
    }

    public init(verifier: String) {
        self.verifier = verifier
        self.challenge = Data(SHA256.hash(data: Data(verifier.utf8))).base64URLEncoded
    }
}

extension Data {
    var base64URLEncoded: String {
        base64EncodedString()
            .replacingOccurrences(of: "+", with: "-")
            .replacingOccurrences(of: "/", with: "_")
            .replacingOccurrences(of: "=", with: "")
    }
}

// MARK: - Tokens

public struct TokenSet: Codable, Sendable, Hashable {
    public var accessToken: String
    public var refreshToken: String?
    public var expiry: Date
    /// Scopes the person really granted; Google lets them untick some.
    public var scope: String?

    public var expiresSoon: Bool { expiry.timeIntervalSinceNow < 120 }
}

public enum AuthError: Error, LocalizedError, Sendable, Equatable {
    case notConnected
    case invalidClientID
    case declined
    case expired
    case rejected(String)
    case network(String)

    /// Signing in again would help. Without a connection it wouldn't.
    public var needsSignIn: Bool {
        if case .network = self { return false }
        return true
    }

    public var errorDescription: String? {
        switch self {
        case .notConnected: return "Google Health isn’t connected yet."
        case .invalidClientID: return "That doesn’t look like a client ID. It ends in .apps.googleusercontent.com."
        case .declined: return "Google sign-in was cancelled."
        case .expired: return "Your Google sign-in has expired. Connect again to keep syncing."
        case .rejected(let message): return "Google rejected the sign-in: \(message)"
        case .network(let message): return "Couldn’t reach Google: \(message)"
        }
    }
}

// MARK: - Auth

/// Holds the Google tokens, keeps them in the keychain and refreshes them on demand.
public final class GoogleAuth: @unchecked Sendable {
    private static let account = "google"

    private let endpoints: GoogleEndpoints
    private let transport: HTTPTransport
    private let secrets: SecretStore
    private let lock = NSLock()
    private var current: TokenSet?
    private var refreshTask: Task<TokenSet, Error>?

    public init(
        endpoints: GoogleEndpoints = .production,
        transport: HTTPTransport = URLSession.traceless,
        secrets: SecretStore = Keychain(service: "com.hussainn7.equilibrium.oauth")
    ) {
        self.endpoints = endpoints
        self.transport = transport
        self.secrets = secrets
    }

    /// Read when needed: right after a restart, the keychain stays closed until the phone is unlocked.
    public var tokens: TokenSet? {
        lock.withLock {
            if current == nil {
                current = secrets.read(Self.account).flatMap { try? JSONDecoder().decode(TokenSet.self, from: $0) }
            }
            return current
        }
    }
    public var isConnected: Bool { tokens != nil }

    public func authorizationURL(config: GoogleOAuthConfig, pkce: PKCE, state: String) -> URL? {
        guard let redirect = config.redirectURI,
              var parts = URLComponents(url: endpoints.authorize, resolvingAgainstBaseURL: false) else { return nil }
        parts.queryItems = [
            .init(name: "client_id", value: config.clientID),
            .init(name: "redirect_uri", value: redirect),
            .init(name: "response_type", value: "code"),
            .init(name: "scope", value: HealthScope.joined),
            .init(name: "code_challenge", value: pkce.challenge),
            .init(name: "code_challenge_method", value: "S256"),
            .init(name: "state", value: state),
            // Many people have more than one account, and only one of them has the band.
            .init(name: "prompt", value: "select_account"),
        ]
        return parts.url
    }

    /// Reads the code out of the callback, checking that it answers our own request.
    public static func code(from callback: URL, state: String) throws -> String {
        let items = URLComponents(url: callback, resolvingAgainstBaseURL: false)?.queryItems ?? []
        func value(_ name: String) -> String? { items.first { $0.name == name }?.value }
        if let error = value("error") {
            throw error == "access_denied" ? AuthError.declined : AuthError.rejected(error)
        }
        guard value("state") == state, let code = value("code"), !code.isEmpty else {
            throw AuthError.rejected("the reply didn’t match the request")
        }
        return code
    }

    public func exchange(code: String, pkce: PKCE, config: GoogleOAuthConfig) async throws {
        guard let redirect = config.redirectURI else { throw AuthError.invalidClientID }
        let reply = try await requestToken([
            "client_id": config.clientID,
            "code": code,
            "code_verifier": pkce.verifier,
            "grant_type": "authorization_code",
            "redirect_uri": redirect,
        ])
        let new = TokenSet(
            accessToken: reply.access_token,
            refreshToken: reply.refresh_token,
            expiry: Date().addingTimeInterval(reply.expires_in ?? 3600),
            scope: reply.scope
        )
        lock.withLock { store(new) }
    }

    /// A usable access token. `forceRefresh` is for tokens the API has just turned down.
    public func accessToken(config: GoogleOAuthConfig, forceRefresh: Bool = false) async throws -> String {
        guard let tokens else { throw AuthError.notConnected }
        if !forceRefresh && !tokens.expiresSoon { return tokens.accessToken }
        return try await refresh(config: config).accessToken
    }

    /// Parallel requests share one refresh.
    private func refresh(config: GoogleOAuthConfig) async throws -> TokenSet {
        let task: Task<TokenSet, Error> = lock.withLock {
            if let refreshTask { return refreshTask }
            let task = Task { [self] in
                defer { lock.withLock { refreshTask = nil } }
                guard let old = tokens else { throw AuthError.notConnected }
                guard let refreshToken = old.refreshToken else { throw AuthError.expired }
                let reply = try await requestToken([
                    "client_id": config.clientID,
                    "refresh_token": refreshToken,
                    "grant_type": "refresh_token",
                ])
                let new = TokenSet(
                    accessToken: reply.access_token,
                    refreshToken: reply.refresh_token ?? refreshToken,
                    expiry: Date().addingTimeInterval(reply.expires_in ?? 3600),
                    scope: reply.scope ?? old.scope
                )
                // Disconnected or signed in again meanwhile: these tokens are over.
                return try lock.withLock {
                    guard current == old else { throw AuthError.notConnected }
                    store(new)
                    return new
                }
            }
            refreshTask = task
            return task
        }
        return try await task.value
    }

    /// Forgets the tokens here and asks Google to forget them too.
    public func disconnect() {
        let old = tokens
        lock.withLock {
            refreshTask?.cancel()
            refreshTask = nil
            current = nil
            secrets.delete(Self.account)
        }
        guard let token = old?.refreshToken ?? old?.accessToken else { return }
        let request = Self.formRequest(endpoints.revoke, ["token": token])
        Task { [transport] in _ = try? await transport.send(request) }
    }

    // MARK: Internals

    /// Only while holding the lock, so that the keychain and memory never disagree.
    private func store(_ tokens: TokenSet) {
        current = tokens
        if let data = try? JSONEncoder().encode(tokens) { secrets.write(Self.account, data) }
    }

    private struct TokenReply: Decodable {
        let access_token: String
        let refresh_token: String?
        let expires_in: Double?
        let scope: String?
    }

    private struct TokenFailure: Decodable {
        let error: String?
        let error_description: String?
    }

    private func requestToken(_ form: [String: String]) async throws -> TokenReply {
        let data: Data, response: HTTPURLResponse
        do {
            (data, response) = try await transport.send(Self.formRequest(endpoints.token, form))
        } catch {
            throw AuthError.network(error.localizedDescription)
        }
        guard (200..<300).contains(response.statusCode) else {
            if response.statusCode == 429 || response.statusCode >= 500 {
                throw AuthError.network("it answered with error \(response.statusCode). Try again in a minute.")
            }
            let failure = try? JSONDecoder().decode(TokenFailure.self, from: data)
            if failure?.error == "invalid_grant" { throw AuthError.expired }
            throw AuthError.rejected(failure?.error_description ?? failure?.error ?? "HTTP \(response.statusCode)")
        }
        do {
            return try JSONDecoder().decode(TokenReply.self, from: data)
        } catch {
            throw AuthError.rejected("unreadable reply")
        }
    }

    static func formRequest(_ url: URL, _ form: [String: String]) -> URLRequest {
        var request = URLRequest(url: url)
        request.httpMethod = "POST"
        request.setValue("application/x-www-form-urlencoded", forHTTPHeaderField: "Content-Type")
        request.httpBody = Data(formEncode(form).utf8)
        return request
    }

    static func formEncode(_ form: [String: String]) -> String {
        let allowed = CharacterSet(charactersIn: "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~")
        return form.sorted { $0.key < $1.key }
            .map { "\($0.key)=\($0.value.addingPercentEncoding(withAllowedCharacters: allowed) ?? $0.value)" }
            .joined(separator: "&")
    }
}

import Foundation

public enum LoginError: Error, Equatable, LocalizedError {
    case cancelled, badReply, wrongState, noPlanAccess

    public var errorDescription: String? {
        switch self {
        case .cancelled: return "Sign-in was cancelled."
        case .badReply, .wrongState: return "The sign-in didn’t finish. Try again."
        case .noPlanAccess: return "ChatGPT didn’t allow this app to use your plan."
        }
    }
}

// MARK: - OpenRouter

/// OpenRouter's browser login. It ends with an ordinary API key that belongs to the person.
public struct OpenRouterLogin: Sendable {
    public var page = URL(string: "https://openrouter.ai/auth")!
    public var api = URL(string: "https://openrouter.ai/api/v1")!
    public var session: URLSession = .traceless

    public init() {}

    public func authorizeURL(redirect: String, pkce: PKCE, state: String) -> URL {
        page.adding([
            ("callback_url", redirect), ("code_challenge", pkce.challenge), ("code_challenge_method", "S256"),
            ("key_label", "Equilibrium"),
            ("limit", "5"), // Suggested spending cap in dollars.
            ("state", state),
        ])
    }

    public func key(from callback: URLComponents, state: String, pkce: PKCE) async throws -> String {
        guard callback.value("state") == state else { throw LoginError.wrongState }
        guard let code = callback.value("code") else { throw LoginError.cancelled }
        var r = URLRequest(url: api.appendingPathComponent("auth/keys"))
        r.httpMethod = "POST"
        r.setValue("application/json", forHTTPHeaderField: "Content-Type")
        r.httpBody = try JSONEncoder().encode([
            "code": code, "code_verifier": pkce.verifier, "code_challenge_method": "S256",
        ])
        let (data, response) = try await session.data(for: r)
        struct Reply: Decodable { let key: String }
        guard (response as? HTTPURLResponse)?.statusCode == 200,
              let reply = try? JSONDecoder().decode(Reply.self, from: data) else { throw LoginError.badReply }
        return reply.key
    }
}

// MARK: - ChatGPT

public struct ChatGPTSession: Codable, Sendable, Equatable {
    public var clientID: String
    public var accessToken: String
    public var refreshToken: String
    public var expiresAt: Date

    public var expiresSoon: Bool { expiresAt.timeIntervalSinceNow < 120 }
}

/// OpenAI's sign-in for open-source apps: the person's ChatGPT plan pays for the requests.
/// https://developers.openai.com/siwc/token-sharing-open-source
public struct ChatGPTLogin: Sendable {
    static let resource = "https://api.openai.com/v1"
    static let planScope = "chatgpt.tokens.use.direct"

    public var page = URL(string: "https://auth.openai.com/api/accounts/authorize")!
    public var tokenURL = URL(string: "https://auth.openai.com/api/accounts/oauth/token")!
    public var session: URLSession = .traceless

    public init() {}

    /// - Parameters:
    ///   - hostID: "urn:uuid:…", created once per installation and kept.
    ///   - clientID: the id OpenAI issued at the first sign-in, if there was one.
    public func authorizeURL(
        redirect: String, pkce: PKCE, state: String, nonce: String, hostID: String, clientID: String?
    ) -> URL {
        var items = [
            ("client_id", clientID ?? "dynamic_agent_client"), ("ext_agent_host_id", hostID),
            ("response_type", "code"), ("redirect_uri", redirect),
            ("scope", "openid profile email offline_access resource.invoke \(Self.planScope)"),
            ("resource", Self.resource), ("state", state), ("nonce", nonce),
            ("code_challenge_method", "S256"), ("code_challenge", pkce.challenge),
        ]
        if clientID == nil { items.append(("agent_name_hint", "Equilibrium")) }
        return page.adding(items)
    }

    public func exchange(
        _ callback: URLComponents, state: String, nonce: String, redirect: String, pkce: PKCE, clientID saved: String?
    ) async throws -> ChatGPTSession {
        guard callback.value("state") == state else { throw LoginError.wrongState }
        guard let code = callback.value("code") else { throw LoginError.cancelled }
        // A new registration returns its own client id. A saved one must not change.
        let returned = callback.value("client_id")
        guard let clientID = saved ?? returned, returned == nil || returned == clientID else { throw LoginError.badReply }
        let reply = try await token([
            "grant_type": "authorization_code", "client_id": clientID, "code": code,
            "code_verifier": pkce.verifier, "redirect_uri": redirect, "resource": Self.resource,
        ])
        guard reply.scope?.split(separator: " ").contains(Substring(Self.planScope)) == true else { throw LoginError.noPlanAccess }
        guard let refresh = reply.refresh_token,
              Self.isValid(idToken: reply.id_token, clientID: clientID, nonce: nonce) else { throw LoginError.badReply }
        return ChatGPTSession(
            clientID: clientID, accessToken: reply.access_token, refreshToken: refresh,
            expiresAt: Date().addingTimeInterval(reply.expires_in)
        )
    }

    /// Refresh tokens rotate, so never run two refreshes at the same time.
    public func refresh(_ old: ChatGPTSession) async throws -> ChatGPTSession {
        let reply = try await token([
            "grant_type": "refresh_token", "client_id": old.clientID,
            "refresh_token": old.refreshToken, "resource": Self.resource,
        ])
        return ChatGPTSession(
            clientID: old.clientID, accessToken: reply.access_token, refreshToken: reply.refresh_token ?? old.refreshToken,
            expiresAt: Date().addingTimeInterval(reply.expires_in)
        )
    }

    private struct Reply: Decodable {
        let access_token: String
        let refresh_token: String?
        let id_token: String?
        let expires_in: Double
        let scope: String?
    }

    private func token(_ form: [String: String]) async throws -> Reply {
        var r = URLRequest(url: tokenURL)
        r.httpMethod = "POST"
        r.setValue("application/x-www-form-urlencoded", forHTTPHeaderField: "Content-Type")
        r.httpBody = Data(form.map { "\($0.key.formEncoded)=\($0.value.formEncoded)" }.sorted().joined(separator: "&").utf8)
        let (data, response) = try await session.data(for: r)
        switch (response as? HTTPURLResponse)?.statusCode {
        case 200: break
        case 400, 401: throw RemoteError.badKey
        case let status: throw RemoteError.server(status: status ?? 0, message: "")
        }
        guard let reply = try? JSONDecoder().decode(Reply.self, from: data) else { throw LoginError.badReply }
        return reply
    }

    /// Checks who the token is for and that it answers this very sign-in. The token comes
    /// straight from OpenAI over TLS and is not used to identify anyone, so its signature is
    /// not checked again (OpenID Connect Core, 3.1.3.7).
    static func isValid(idToken: String?, clientID: String, nonce: String, now: Date = Date()) -> Bool {
        guard let parts = idToken?.split(separator: "."), parts.count == 3 else { return false }
        var body = parts[1].replacingOccurrences(of: "-", with: "+").replacingOccurrences(of: "_", with: "/")
        body += String(repeating: "=", count: (4 - body.count % 4) % 4)
        guard let data = Data(base64Encoded: body),
              let claims = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
              let issuer = (claims["iss"] as? String).flatMap(URL.init)?.host,
              issuer == "openai.com" || issuer.hasSuffix(".openai.com"),
              let expiry = claims["exp"] as? Double, expiry > now.timeIntervalSince1970 - 60 else { return false }
        let audience = (claims["aud"] as? [String]) ?? [claims["aud"] as? String].compactMap { $0 }
        return audience.contains(clientID) && claims["nonce"] as? String == nonce
    }
}

// MARK: - Helpers

public extension URLComponents {
    func value(_ name: String) -> String? { queryItems?.first { $0.name == name }?.value }
}

extension URL {
    func adding(_ items: [(String, String)]) -> URL {
        var c = URLComponents(url: self, resolvingAgainstBaseURL: false)!
        c.percentEncodedQuery = items.map { "\($0.0.formEncoded)=\($0.1.formEncoded)" }.joined(separator: "&")
        return c.url!
    }
}

extension String {
    var formEncoded: String {
        addingPercentEncoding(withAllowedCharacters: CharacterSet(charactersIn:
            "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~"))!
    }
}

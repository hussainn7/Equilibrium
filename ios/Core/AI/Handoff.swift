import Foundation

/// Opens the person's own assistant app with a prepared question. Show the text
/// first and ask: the link carries health data.
public enum Handoff: String, CaseIterable, Sendable {
    case chatGPT, claude, gemini

    /// Longer prompts go through the share sheet or the clipboard.
    static let maxPromptLength = 4000

    /// Nil means: copy the prompt, then open `home`.
    public func url(prompt: String) -> URL? {
        guard prompt.count <= Self.maxPromptLength else { return nil }
        switch self {
        case .chatGPT: return Self.link("https://chatgpt.com/", prompt)
        case .claude: return Self.link("https://claude.ai/new", prompt)
        case .gemini: return nil // No link with a prepared prompt exists.
        }
    }

    public var home: URL {
        switch self {
        case .chatGPT: return URL(string: "https://chatgpt.com/")!
        case .claude: return URL(string: "https://claude.ai/new")!
        case .gemini: return URL(string: "https://gemini.google.com/app")!
        }
    }

    private static func link(_ base: String, _ prompt: String) -> URL? {
        guard var c = URLComponents(string: base) else { return nil }
        c.queryItems = [URLQueryItem(name: "q", value: prompt)]
        // URLComponents leaves "+" alone, which web servers read as a space.
        let query = c.percentEncodedQuery?.replacingOccurrences(of: "+", with: "%2B")
        c.percentEncodedQuery = query
        return c.url
    }
}

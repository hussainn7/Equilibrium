import Foundation

public enum OutputCheck: Equatable, Sendable {
    case ok, empty
    case unknownNumbers([String])
    case medicalWording([String])
}

/// Last gate before model text reaches the screen. Fails closed: the caller shows
/// the rule-based text instead.
public enum OutputValidator {
    /// Word beginnings that turn an observation into a diagnosis or a treatment.
    static let blocked = [
        "diagnos", "disease", "disorder", "syndrome", "apnea", "apnoea", "arrhythmi", "fibrillation", "afib",
        "infection", "covid", "influenza", "anemi", "hypertension", "depress", "burnout", "medication", "dosage",
        "prescri", "supplement", "you are sick", "you are ill", "you have a cold", "you have a fever",
        "you have a virus", "you have the flu", "heart attack", "stroke",
    ]

    /// Numbers every answer may use: seven day rows, thirty nights of history, scores out of 100.
    static let alwaysKnown: Set<String> = ["7", "30", "100"]

    public static func check(_ text: String, sources: [String]) -> OutputCheck {
        let text = text.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !text.isEmpty else { return .empty }

        let words = blocked.filter {
            text.range(of: "\\b" + NSRegularExpression.escapedPattern(for: $0),
                       options: [.regularExpression, .caseInsensitive]) != nil
        }
        guard words.isEmpty else { return .medicalWording(words) }

        let known = sources.reduce(into: alwaysKnown) { $0.formUnion(numbers(in: $1)) }
        let unknown = numbers(in: text).subtracting(known)
        return unknown.isEmpty ? .ok : .unknownNumbers(unknown.sorted())
    }

    /// "58", "58.0" and "58,0" count as the same number. Compares digits instead of values,
    /// so nothing a model writes is too long to check or silently left out.
    static func numbers(in text: String) -> Set<String> {
        let regex = try! NSRegularExpression(pattern: "(\\p{Nd}+)(?:[.,](\\p{Nd}+))?")
        return Set(regex.matches(in: text, range: NSRange(text.startIndex..., in: text)).map { match in
            // Digits of every script become 0 to 9.
            func digits(_ group: Int) -> String {
                guard let range = Range(match.range(at: group), in: text) else { return "" }
                return text[range].unicodeScalars.compactMap { $0.properties.numericValue }.map { String(Int($0)) }.joined()
            }
            let whole = digits(1).drop { $0 == "0" }
            var fraction = digits(2)
            while fraction.last == "0" { fraction.removeLast() }
            return (whole.isEmpty ? "0" : whole) + (fraction.isEmpty ? "" : "." + fraction)
        })
    }
}

/// Lets a streamed answer onto the screen one checked sentence at a time.
public struct AnswerGate: Sendable {
    private let sources: [String]
    public private(set) var shown = ""

    public init(sources: [String]) { self.sources = sources }

    /// - Parameter text: everything received so far.
    /// - Returns: the finished sentences, or nil when nothing new can be shown.
    public mutating func feed(_ text: String) -> String? {
        guard let end = Self.lastSentenceEnd(in: text) else { return nil }
        let ready = String(text[..<end]).trimmingCharacters(in: .whitespacesAndNewlines)
        guard ready != shown, OutputValidator.check(ready, sources: sources) == .ok else { return nil }
        shown = ready
        return ready
    }

    public func finish(_ text: String) -> OutputCheck { OutputValidator.check(text, sources: sources) }

    static func lastSentenceEnd(in text: String) -> String.Index? {
        var result: String.Index?
        var i = text.startIndex
        while i < text.endIndex {
            let next = text.index(after: i)
            if text[i].isNewline { result = next }
            // A full stop inside a number has a digit after it, not a space.
            if ".!?".contains(text[i]), next < text.endIndex, text[next].isWhitespace { result = next }
            i = next
        }
        return result
    }
}

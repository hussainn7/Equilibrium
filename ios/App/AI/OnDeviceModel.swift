import Foundation
#if canImport(FoundationModels)
import FoundationModels
#endif

/// Why the model on this iPhone can or can't be used right now.
enum OnDeviceStatus: Equatable, Sendable {
    case ready, needsNewerSystem, notSupported, turnedOff, downloading, languageNotSupported

    var message: String {
        switch self {
        case .ready: return "Runs on this iPhone. Nothing leaves it."
        case .needsNewerSystem: return "Needs iOS 26 or later."
        case .notSupported: return "Needs an iPhone with Apple Intelligence."
        case .turnedOff: return "Turn on Apple Intelligence in the Settings app."
        case .downloading: return "The model is still downloading. Try again later."
        case .languageNotSupported: return "The model doesn’t speak your language yet."
        }
    }

    static var current: OnDeviceStatus {
        #if canImport(FoundationModels)
        guard #available(iOS 26.0, *) else { return .needsNewerSystem }
        let model = SystemLanguageModel.default
        switch model.availability {
        case .available: return model.supportsLocale(.current) ? .ready : .languageNotSupported
        case .unavailable(.appleIntelligenceNotEnabled): return .turnedOff
        case .unavailable(.modelNotReady): return .downloading
        case .unavailable: return .notSupported
        }
        #else
        return .needsNewerSystem
        #endif
    }
}

enum OnDeviceModel {
    /// Yields the whole text so far. Each call is its own short session, which keeps it
    /// inside the model's 4,096 tokens however long a conversation gets.
    static func stream(_ prompt: String) -> AsyncThrowingStream<String, Error> {
        AsyncThrowingStream { continuation in
            #if canImport(FoundationModels)
            guard #available(iOS 26.0, *) else { return continuation.finish(throwing: RemoteError.modelNotFound) }
            let task = Task {
                do {
                    let session = LanguageModelSession {
                        Prompts.system
                        languageInstruction(.current)
                    }
                    let options = GenerationOptions(sampling: .greedy, maximumResponseTokens: 400)
                    for try await snapshot in session.streamResponse(to: prompt, options: options) {
                        continuation.yield(snapshot.content)
                    }
                    continuation.finish()
                } catch {
                    continuation.finish(throwing: map(error))
                }
            }
            continuation.onTermination = { _ in task.cancel() }
            #else
            continuation.finish(throwing: RemoteError.modelNotFound)
            #endif
        }
    }

    #if canImport(FoundationModels)
    /// Apple trained the model on exactly this sentence.
    private static func languageInstruction(_ locale: Locale) -> String {
        guard !Locale.Language(identifier: "en_US").isEquivalent(to: locale.language) else { return "" }
        let name = Locale(identifier: "en_US").localizedString(forIdentifier: locale.identifier) ?? locale.identifier
        return "The person's locale is \(locale.identifier). You MUST respond in \(name)."
    }

    @available(iOS 26.0, *)
    private static func map(_ error: Error) -> Error {
        guard let e = error as? LanguageModelSession.GenerationError else { return error }
        switch e {
        case .guardrailViolation, .refusal: return RemoteError.refused
        case .rateLimited, .concurrentRequests: return RemoteError.rateLimited(retryAfter: nil)
        case .exceededContextWindowSize: return RemoteError.cutOff
        case .assetsUnavailable, .unsupportedLanguageOrLocale: return RemoteError.modelNotFound
        default: return RemoteError.incomplete
        }
    }
    #endif
}

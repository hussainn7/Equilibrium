import Foundation
import UIKit

extension AIChoice {
    /// "Claude writes the words."
    var writer: String {
        switch self {
        case .onDevice: return "This iPhone"
        case .chatGPT: return "ChatGPT"
        case .local: return "Your computer"
        case .off: return "Simple rules"
        default: return name
        }
    }

    /// "Your computer is connected."
    var owned: String {
        switch self {
        case .chatGPT: return "Your ChatGPT plan"
        case .local: return "Your computer"
        default: return name
        }
    }

    /// The one company the numbers go to first.
    var firstCompany: String { self == .openRouter ? "OpenRouter" : company }

    /// What choosing this means and what it costs.
    var pitch: String {
        switch self {
        case .onDevice:
            return "Apple’s own model, built into newer iPhones. It costs nothing, needs no account and works without internet. Nothing leaves this iPhone."
        case .chatGPT:
            return "Sign in with ChatGPT, and questions count towards the plan you already have. No key, nothing extra to pay."
        case .openRouter:
            return "One sign-in for models from many companies. You pay OpenRouter from your credit, usually cents per month."
        case .anthropic, .openAI, .gemini:
            return "You pay \(company) for what you use, on your own account. An API key is separate from a subscription."
        case .local:
            return "You run it with Ollama, LM Studio or something similar. The app talks only to the address you enter. If that one is at home, your numbers never leave your own network."
        case .off:
            return "Every score, every comparison and the fixed questions keep working. They are worked out by plain code and never by AI. Only questions of your own need a model."
        }
    }

    /// What to know before connecting. Honest about what doesn’t work.
    var caution: String? {
        switch self {
        case .chatGPT:
            return "This is a preview. OpenAI opened it for free, open-source apps like this one and may change it."
        case .openRouter:
            return "Only hosts that promise not to store your text and not to train on it are used. A few models have none and won’t answer."
        case .anthropic:
            return "A Claude subscription doesn’t work here. Anthropic doesn’t allow it in other apps. If you have one, use “Ask in another app” under your questions instead."
        case .gemini:
            return "Use a key from a project with billing turned on. Google asks people not to send personal data through its free keys. A Gemini subscription doesn’t work here."
        case .openAI:
            return "Do you have a ChatGPT plan? Then “ChatGPT plan” is the simpler way, without a key."
        default: return nil
        }
    }

    /// Who keeps what, said before anyone agrees.
    var whatHappensThere: String {
        switch self {
        case .openRouter:
            return "OpenRouter passes the text to the model you pick. The app only allows hosts that promise not to store it or train on it."
        case .local:
            return "It goes straight from this iPhone to that address and nowhere else. What happens with it there is up to whoever runs it."
        default:
            return "It goes straight from this iPhone to \(company), under your own account and \(company)’s privacy terms."
        }
    }

    /// Why the app asks before it sends anything.
    var whyItAsks: String {
        switch self {
        case .openRouter:
            return "The models behind OpenRouter run on other companies’ computers, not on this iPhone. To answer, it has to see a short summary of your days."
        case .local:
            return "This address can lie outside your home network. To answer, the model there has to see a short summary of your days."
        case .openAI:
            return "OpenAI’s models run on its own computers, not on this iPhone. To answer, they have to see a short summary of your days."
        default:
            return "\(writer) runs on \(company)’s computers, not on this iPhone. To answer, it has to see a short summary of your days."
        }
    }

    var provider: Provider? {
        switch self {
        case .chatGPT: return .chatGPT
        case .openRouter: return .openRouter
        case .anthropic: return .anthropic
        case .openAI: return .openAI
        case .gemini: return .gemini
        case .onDevice, .local, .off: return nil
        }
    }

    /// The model used when none was picked.
    func standard(in models: [RemoteClient.Model]) -> RemoteClient.Model? {
        let preferred = provider?.preferredModels ?? []
        return preferred.lazy.compactMap { id in models.first { $0.id == id } }.first ?? models.first
    }
}

extension OnDeviceStatus {
    var title: String {
        switch self {
        case .ready: return "Ready on this iPhone"
        case .needsNewerSystem: return "Needs a newer iOS"
        case .notSupported: return "Not on this iPhone"
        case .turnedOff: return "Apple Intelligence is off"
        case .downloading: return "Still downloading"
        case .languageNotSupported: return "Not in your language yet"
        }
    }

    /// Why, and what to do about it. Nothing where nothing can be done.
    @MainActor var advice: String {
        switch self {
        case .ready:
            return "It words the explanation on Today and answers your own questions."
        case .needsNewerSystem:
            return "It needs iOS 26 or later. This iPhone has iOS \(UIDevice.current.systemVersion). You can look for an update in the Settings app under General, Software Update."
        case .notSupported:
            return "It needs an iPhone with Apple Intelligence, which is iPhone 15 Pro or newer. Nothing is missing without it: simple rules do the writing. For questions of your own, choose another model."
        case .turnedOff:
            return "Turn it on in the Settings app under Apple Intelligence & Siri, then come back here."
        case .downloading:
            return "iOS is still fetching the model. That goes faster on Wi-Fi with the iPhone charging. Until then, simple rules do the writing."
        case .languageNotSupported:
            return "Apple’s model doesn’t speak the language your iPhone is set to. Until it does, simple rules do the writing."
        }
    }

    /// Inside a sentence elsewhere, where the title alone would say too little.
    var whyNot: String {
        switch self {
        case .ready: return ""
        case .needsNewerSystem: return "The free one built into iPhones needs iOS 26."
        case .notSupported: return "The free one built into newer iPhones doesn’t run on this one."
        case .turnedOff: return "The free one on this iPhone is there, but Apple Intelligence is turned off."
        case .downloading: return "The free one on this iPhone is still downloading."
        case .languageNotSupported: return "The free one on this iPhone doesn’t speak your language yet."
        }
    }

    /// For the row in the list.
    var short: String {
        switch self {
        case .ready: return "free and private"
        case .needsNewerSystem: return "needs iOS 26"
        case .notSupported: return "not on this model"
        case .turnedOff: return "turned off"
        case .downloading: return "still downloading"
        case .languageNotSupported: return "not in your language"
        }
    }
}

enum ConnectProblem {
    /// Says what to do next. Nil when the person closed the sign-in themselves.
    static func words(for error: Error, _ choice: AIChoice) -> String? {
        switch error {
        case LoginError.cancelled: return nil
        case RemoteError.badKey:
            return choice.takesKey
                ? "\(choice.company) didn’t accept this key. Copy it once more, from the first to the last character."
                : "\(choice.firstCompany) didn’t accept the sign-in. Try again."
        case RemoteError.noCredit: return "The key works, but there is no credit left on this account."
        case let error as URLError: return unreachable(error, choice)
        default: return error.localizedDescription
        }
    }

    private static func unreachable(_ error: URLError, _ choice: AIChoice) -> String {
        if choice == .local {
            return "No answer at this address. Is the computer on, and does the program accept other devices? At home, it has to be in the same Wi-Fi, and iOS must allow it in the Settings app under Privacy & Security, Local Network."
        }
        switch error.code {
        case .notConnectedToInternet, .dataNotAllowed: return "This iPhone is offline. Try again once you have a connection."
        default: return "\(choice.firstCompany) didn’t answer. Check your connection and try again in a moment."
        }
    }
}

extension AISettings {
    /// What the model in use does.
    var duties: String {
        writesBrief
            ? "It words the explanation on Today and answers your own questions."
            : "It answers your own questions. The explanation on Today comes from simple rules."
    }
}

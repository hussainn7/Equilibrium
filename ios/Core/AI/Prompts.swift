import Foundation

public enum Prompts {
    /// Starts with the role on purpose: Apple recommends it to avoid needless blocking.
    public static let system = """
    You are an assistant in a fitness app who explains a person's sleep, recovery and training numbers in plain words.

    Rules:
    - Use only the FACTS and DAYS you are given. Copy numbers exactly. Never calculate, estimate or add a number.
    - If the answer is not in the data, say that the app does not have it.
    - Say what stands out and one small thing to do. Two or three short sentences, no lists, no headings.
    - Speak to the person as "you". Be calm and kind. No praise, no alarm, no exclamation marks, no emoji.
    - Say "may" and "often" for causes. The data shows what changed, not why.
    - You are not a doctor. DO NOT name illnesses, medicines or supplements, and DO NOT say a value is dangerous or healthy. \
    If the person feels unwell or asks about symptoms, tell them to talk to a doctor.
    """

    /// The app writes the headline and the action itself, so both always match the scores.
    public static func brief(_ context: DailyContext) -> String {
        "Write two short sentences about what stands out this day. Do not say what to do.\n\n" + context.rendered()
    }

    public static func question(_ text: String, context: DailyContext) -> String {
        context.rendered(includeDays: true) + "\n\nQUESTION\n" + String(text.prefix(400))
    }

    /// Sent once when an answer fails the check.
    public static func correction(_ check: OutputCheck) -> String {
        switch check {
        case .unknownNumbers(let numbers):
            return "These numbers are not in the data: \(numbers.joined(separator: ", ")). Answer again without them."
        default:
            return "Answer again without naming any illness, medicine or supplement."
        }
    }

    /// Longer version for people who ask in ChatGPT, Claude or Gemini themselves.
    public static func handoff(_ context: DailyContext, question: String) -> String {
        """
        \(question)

        These are my own numbers from a fitness tracker. Scores run from 0 to 100 and compare me with my last 30 nights. \
        Please use only these numbers, do not diagnose, and keep it short.

        \(context.rendered(includeDays: true))
        """
    }
}

import SwiftUI

/// Questions about one day. The fixed ones are answered by plain rules and always work;
/// free ones need a model.
struct AskScreen: View {
    let day: String
    let topic: Sheet.Topic

    @Environment(AppModel.self) private var model
    @Environment(\.dismiss) private var dismiss
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var path = NavigationPath()
    @State private var draft = ""

    private var assistant: Assistant { model.assistant }

    /// This day's answers. A failed try goes once the same question was asked again.
    private var exchanges: [Exchange] {
        let all = assistant.exchanges.filter { $0.day == day }
        return all.enumerated().filter { i, exchange in
            guard case .failed = exchange.state else { return true }
            return !all.dropFirst(i + 1).contains { $0.question == exchange.question }
        }
        .map(\.element)
    }

    var body: some View {
        NavigationStack(path: $path) {
            ScrollViewReader { scroll in
                SheetScreen(title: "Ask", leading: DayLabel.short(day, today: model.today)) {
                    if let summary = model.summary(day) {
                        content(summary)
                    } else {
                        Opening("Nothing to ask yet", "There is no data for this day. Once a night has arrived, you can ask about it here.")
                    }
                }
                .scrollDismissesKeyboard(.interactively)
                .onChange(of: exchanges.last?.id) { _, id in
                    guard let id else { return }
                    withAnimation(reduceMotion ? nil : .easeOut(duration: 0.3)) { scroll.scrollTo(id, anchor: .top) }
                }
            }
            .safeAreaInset(edge: .bottom, spacing: 0) {
                if assistant.isReady, model.summary(day) != nil {
                    AskField(text: $draft, isWriting: isWriting, send: send, stop: assistant.stop)
                }
            }
            .navigationDestination(for: Handover.self) { HandoffPage(day: day, question: $0.question).insideSheet() }
            .assistantPages()
        }
        .environment(\.closeSheet, CloseSheet { dismiss() })
        .onAppear { assistant.refreshStatus() }
    }

    private var isWriting: Bool { exchanges.last?.state == .writing }

    @ViewBuilder private func content(_ summary: DaySummary) -> some View {
        if exchanges.isEmpty { Opening(opening.title, opening.text) }
        ForEach(exchanges) { exchange in
            ExchangeView(exchange: exchange, retry: { ask(exchange.question) }).id(exchange.id)
        }
        let questions = open
        if !questions.isEmpty {
            RowSection(exchanges.isEmpty ? nil : "Also answered by rules") {
                if exchanges.isEmpty { EngravedRule() }
                ForEach(questions, id: \.self) { question in
                    if question != questions.first { Hairline() }
                    Button {
                        assistant.ask(
                            question, day: summary, history: model.history(before: day),
                            hour: AppModel.hour, hidesScores: model.settings.hideScores
                        )
                    } label: {
                        LineLabel(question.text, showsArrow: false)
                    }
                    .buttonStyle(RowButtonStyle())
                }
            }
        }
        RowSection("Your own question", note: ownQuestion) {
            if !assistant.isReady {
                PageLink("Choose who answers", page: AssistantPage.choices)
                Hairline()
            }
            PageLink("Ask in another app", detail: "ChatGPT, Claude or Gemini", page: Handover(question: exchanges.last?.question ?? ""))
        }
        Text(assistant.isReady
             ? "An answer can still be wrong, and none is medical advice. If something worries you, talk to a doctor."
             : "Not medical advice. If something worries you, talk to a doctor.")
            .type(.label).foregroundStyle(Palette.ink2)
            .padding(.horizontal, margin)
            .padding(.top, 22)
            .padding(.bottom, 32)
    }

    // MARK: Words

    private var opening: (title: String, text: String) {
        let isToday = day == model.today
        let title: String
        switch topic {
        case .today: title = isToday ? "What would you like to know?" : "What about this day?"
        case .sleep: title = "About your sleep"
        case .recovery: title = "About your recovery"
        case .load: title = "About your load"
        case .trends: title = "About your last weeks"
        }
        return (title, "These answers come straight from your numbers, by plain rules and without AI.")
    }

    private var ownQuestion: String {
        if assistant.isReady {
            return "Write it below. \(assistant.settings.choice.writer) answers from your numbers, and each sentence is checked against them before you see it."
        }
        switch assistant.settings.choice {
        case .onDevice: return "This needs a language model. \(assistant.onDevice.whyNot) There are other ways, also free ones."
        case .off: return "This needs a language model, and you chose to use none."
        case .local where assistant.connected.contains(.local):
            return "This needs a language model. Yours is connected, but you haven’t allowed sending your numbers to it."
        default: return "This needs a language model. None is connected yet."
        }
    }

    // MARK: Questions

    /// The fixed questions that haven't been asked, the ones about `topic` first.
    private var open: [RuleAnswers.Question] {
        let order: [RuleAnswers.Question]
        switch topic {
        case .today: order = [.today, .whyRecovery, .sleep, .week]
        case .sleep: order = [.sleep, .whyRecovery, .week, .today]
        case .recovery: order = [.whyRecovery, .sleep, .today, .week]
        case .load: order = [.today, .week, .whyRecovery, .sleep]
        case .trends: order = [.week, .whyRecovery, .sleep, .today]
        }
        let asked = Set(exchanges.map(\.question))
        return order.filter { question in
            // How hard to go is only worth asking while the day lasts.
            !asked.contains(question.text) && (question != .today || day == model.today)
        }
    }

    private func send() {
        ask(draft)
        draft = ""
    }

    private func ask(_ question: String) {
        guard let context = model.context(for: day) else { return }
        assistant.ask(question, context: context)
    }
}

/// A question to take along to another app.
struct Handover: Hashable { let question: String }

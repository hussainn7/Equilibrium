import SwiftUI

/// The exact text, letter by letter. Not a description of it.
struct SentPage: View {
    @Environment(AppModel.self) private var model
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var showsInstructions = false

    var body: some View {
        DetailScreen(title: "What is sent") {
            if let text {
                Opening("This is all of it", "The text for \(dayName), exactly as a model gets it. If you ask something, your question follows at the end, together with the last question and answer.")
                Exact(text: text)
            } else {
                Opening("Nothing yet", "There is no day to summarise, so there is nothing that could be sent. Come back once your data is in.")
            }
            EngravedRule()
            Button { withAnimation(reduceMotion ? nil : .easeOut(duration: 0.25)) { showsInstructions.toggle() } } label: {
                LineLabel(title: "The instructions before it", detail: "the same for everyone", showsArrow: false) {
                    Icon(.down).foregroundStyle(Palette.tick).rotationEffect(.degrees(showsInstructions ? 180 : 0))
                }
            }
            .buttonStyle(RowButtonStyle())
            if showsInstructions { Exact(text: Prompts.system).padding(.top, 4) }
            EngravedRule()
        }
    }

    private var day: String { model.selected?.date ?? model.summaries.keys.max() ?? model.today }
    /// Questions send the seven day rows too, so this is the longer of the two texts.
    private var text: String? { model.context(for: day)?.rendered(includeDays: true) }

    private var dayName: String {
        let name = DayLabel.short(day, today: model.today)
        return name == "Today" || name == "Yesterday" ? name.lowercased() : name
    }
}

/// Text as it is, sunk into the surface like something to read off.
struct Exact: View {
    let text: String

    var body: some View {
        Text(text)
            .type(.label)
            .foregroundStyle(Palette.ink)
            .textSelection(.enabled)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(16)
            .background(Palette.recess2, in: .rect(cornerRadius: 9))
            .padding(.horizontal, margin)
            .padding(.bottom, 24)
    }
}

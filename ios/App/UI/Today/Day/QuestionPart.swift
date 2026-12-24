import SwiftUI

/// One question in the evening. Recovery is measured tomorrow morning, so the answer is
/// kept with tomorrow.
struct QuestionPart: View {
    let today: String

    @Environment(AppModel.self) private var model
    @Environment(Router.self) private var router

    private var morning: String { DayKey.addDays(today, 1) }
    private var entry: JournalEntry? { model.journal[morning] }

    /// The usual suspects, and whatever else was picked in Notes.
    private var factors: [JournalFactor] {
        let common: [JournalFactor] = [.lateMeal, .alcohol, .stress, .sick]
        return common + JournalFactor.allCases.filter { !common.contains($0) && entry?.factors.contains($0) == true }
    }

    var body: some View {
        Part("Anything different today?") {
            VStack(alignment: .leading, spacing: 16) {
                Text(entry == nil ? "Your answer is compared with tomorrow’s recovery." : "Saved. Tomorrow’s recovery is compared with it.")
                    .type(.label)
                    .foregroundStyle(Palette.ink2)
                    .padding(.top, -14)
                Flow(spacing: 10, lineSpacing: 10) {
                    ForEach(factors) { factor in
                        chip(factor.label, isOn: entry?.factors.contains(factor) == true) { toggle(factor) }
                    }
                    chip("Nothing", isOn: entry.map { $0.factors.isEmpty && ($0.note ?? "").isEmpty } ?? false) {
                        model.setJournal(JournalEntry(date: morning, note: entry?.note))
                    }
                    Button("More") { router.sheet = .notes(day: morning) }
                        .buttonStyle(QuietButtonStyle())
                        .padding(.horizontal, 8)
                        .accessibilityHint("Opens Notes")
                }
            }
        }
        .sensoryFeedback(.selection, trigger: entry)
    }

    private func chip(_ label: String, isOn: Bool, action: @escaping () -> Void) -> some View {
        Button(label, action: action)
            .buttonStyle(ChipStyle(isOn: isOn))
            .accessibilityAddTraits(isOn ? .isSelected : [])
    }

    private func toggle(_ factor: JournalFactor) {
        var next = entry ?? JournalEntry(date: morning)
        if next.factors.remove(factor) == nil { next.factors.insert(factor) }
        model.setJournal(next)
    }
}

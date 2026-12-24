import SwiftUI

/// What was different the day before a night, and what that has meant for recovery so far.
///
/// An entry is stored under the morning after, because that is the recovery it belongs to.
/// On screen it is named after the day it is about.
struct NotesScreen: View {
    @Environment(AppModel.self) private var model
    @Environment(\.dismiss) private var dismiss
    @State private var day: String

    init(day: String) { _day = State(initialValue: day) }

    var body: some View {
        SheetScreen(title: "Notes") {
            DayStepper(day: $day, first: first, last: last)
            EngravedRule()
            DayNotes(day: day).id(day).transition(.opacity)
            NotesOverview()
        }
        .scrollDismissesKeyboard(.interactively)
        .animation(.easeOut(duration: 0.2), value: day)
        .environment(\.closeSheet, CloseSheet { dismiss() })
        .onAppear { day = min(max(day, first), last) }
    }

    /// Today is already the day before a night.
    private var last: String { DayKey.addDays(model.today, 1) }
    private var first: String { model.days.keys.min() ?? DayKey.addDays(model.today, -30) }
}

/// Which day the notes are about, with a step to either side.
private struct DayStepper: View {
    @Binding var day: String
    let first: String
    let last: String
    @Environment(AppModel.self) private var model

    var body: some View {
        HStack(spacing: 0) {
            step(-1, "Day before", isOn: day > first)
            Text(DayLabel.short(DayKey.addDays(day, -1), today: model.today))
                .type(.section)
                .foregroundStyle(Palette.ink)
                .multilineTextAlignment(.center)
                .frame(maxWidth: .infinity)
                .contentTransition(.opacity)
            step(1, "Day after", isOn: day < last)
        }
        .padding(.horizontal, margin - 14)
        .padding(.vertical, 8)
        .sensoryFeedback(.selection, trigger: day)
        .accessibilityElement(children: .contain)
    }

    private func step(_ days: Int, _ label: String, isOn: Bool) -> some View {
        Button { day = DayKey.addDays(day, days) } label: {
            Icon(.right)
                .rotationEffect(.degrees(days < 0 ? 180 : 0))
                .foregroundStyle(Palette.ink)
                .opacity(isOn ? 1 : 0.25)
                .frame(width: 44, height: 52)
                .contentShape(.rect)
        }
        .buttonStyle(.plain)
        .disabled(!isOn)
        .accessibilityLabel(label)
    }
}

/// The chips and the free line of one day. Every tap is saved.
private struct DayNotes: View {
    let day: String
    @Environment(AppModel.self) private var model
    @State private var line = ""

    private var entry: JournalEntry? { model.journal[day] }

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            Opening(question, comparison)
            Flow(spacing: 8, lineSpacing: 8) {
                ForEach(JournalFactor.allCases) { factor in
                    let isOn = entry?.factors.contains(factor) ?? false
                    Button(factor.label) { toggle(factor) }
                        .buttonStyle(ChipStyle(isOn: isOn))
                        .accessibilityAddTraits(isOn ? .isSelected : [])
                }
                // A day without any of them is what the others are compared with.
                let isNone = entry?.factors.isEmpty ?? false
                Button("None of these") { save(factors: []) }
                    .buttonStyle(ChipStyle(isOn: isNone))
                    .accessibilityAddTraits(isNone ? .isSelected : [])
            }
            .padding(.horizontal, margin)
            .sensoryFeedback(.selection, trigger: entry?.factors)
            VStack(alignment: .leading, spacing: 10) {
                EntryField(label: "Anything else", example: "New mattress, late flight, a wedding", text: $line)
                Text("This line is only for you. It is never sent to an AI.").type(.label).foregroundStyle(Palette.ink2)
            }
            .padding(.horizontal, margin)
            .padding(.top, 26)
            .padding(.bottom, 26)
        }
        .overlay(alignment: .bottom) { EngravedRule() }
        .onAppear { line = entry?.note ?? "" }
        .task(id: line) {
            // While typing, wait for a pause.
            try? await Task.sleep(for: .milliseconds(600))
            if !Task.isCancelled { saveLine() }
        }
        .onDisappear(perform: saveLine)
    }

    private var question: String {
        let name = DayLabel.short(DayKey.addDays(day, -1), today: model.today)
        switch name {
        case "Today", "Yesterday": return "Anything different \(name.lowercased())?"
        default: return "Anything different on \(name)?"
        }
    }

    private var comparison: String {
        if day > model.today { return "Your answer is compared with tomorrow’s recovery." }
        let morning = day == model.today ? "this morning" : "the next morning"
        guard let summary = model.summary(day), let recovery = summary.recovery else {
            return "There is no recovery for \(morning) to compare it with."
        }
        let words = Words.recovery(summary, usual: model.usual(before: day) { $0.recovery.map { Double($0.score) } })
        guard !model.settings.hideScores else { return "Your recovery \(morning) was \(words == "out of 100" ? "recorded" : words)." }
        return words == "out of 100" ? "Your recovery \(morning) was \(recovery.score)." : "Your recovery \(morning) was \(recovery.score), \(words)."
    }

    private func toggle(_ factor: JournalFactor) {
        var factors = entry?.factors ?? []
        if factors.remove(factor) == nil { factors.insert(factor) }
        save(factors: factors)
    }

    private func save(factors: Set<JournalFactor>) {
        model.setJournal(JournalEntry(date: day, factors: factors, note: entry?.note))
    }

    private func saveLine() {
        let text = String(line.trimmingCharacters(in: .whitespacesAndNewlines).prefix(200))
        guard text != entry?.note ?? "" else { return }
        model.setJournal(JournalEntry(date: day, factors: entry?.factors ?? [], note: text.isEmpty ? nil : text))
    }
}

import SwiftUI

/// The latest notes. A row opens the notes of that day.
struct NotesHistory: View {
    let notes: [JournalEntry]

    @Environment(AppModel.self) private var model
    @Environment(Router.self) private var router

    var body: some View {
        Part("Your notes", trailing: notes.count == 1 ? "1 day" : "\(notes.count) days") {
            VStack(alignment: .leading, spacing: 0) {
                ForEach(notes.prefix(5), id: \.date) { entry in
                    Palette.line.frame(height: 1)
                    Button { router.sheet = .notes(day: entry.date) } label: { row(entry) }
                        .buttonStyle(RowButtonStyle())
                        .accessibilityHint("Opens the notes of that day")
                }
            }
        }
        Button { router.sheet = .notes(day: model.today) } label: { LineLabel("All your notes") }
            .buttonStyle(RowButtonStyle())
            .overlay(alignment: .bottom) { EngravedRule() }
    }

    private func row(_ entry: JournalEntry) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(words(entry)).type(.row, weight: 600).foregroundStyle(Palette.ink)
            // An entry is kept under the morning after the day it is about.
            Text(DayLabel.short(DayKey.addDays(entry.date, -1), today: model.today)).type(.label).foregroundStyle(Palette.ink2)
        }
        .multilineTextAlignment(.leading)
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.vertical, 11)
        .accessibilityElement(children: .combine)
    }

    private func words(_ entry: JournalEntry) -> String {
        let factors = JournalFactor.allCases.filter(entry.factors.contains).map(\.words)
        let list = (factors + [entry.note].compactMap { $0 }.filter { !$0.isEmpty }).joined(separator: ", ")
        return list.prefix(1).uppercased() + list.dropFirst()
    }
}

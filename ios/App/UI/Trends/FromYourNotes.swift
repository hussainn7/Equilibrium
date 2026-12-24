import SwiftUI

/// How recovery differed after days with a note. Counts are always shown and nothing here
/// claims a cause.
struct FromYourNotes: View {
    /// Clearest first.
    let effects: [FactorEffect]
    let showsScores: Bool

    var body: some View {
        Part("From your notes") {
            if effects.isEmpty {
                Prose("Note what a day was like, such as a late meal or alcohol. After three nights with it and three without, the difference in your recovery shows here.")
            } else {
                VStack(alignment: .leading, spacing: 0) {
                    Text("Recovery the morning after").type(.label).foregroundStyle(Palette.ink2).padding(.bottom, 8)
                    ForEach(effects) { effect in
                        Palette.line.frame(height: 1)
                        row(effect)
                    }
                }
                Prose("Counted over all your noted nights. It shows a pattern, not a cause.")
            }
        }
    }

    private func row(_ effect: FactorEffect) -> some View {
        ViewThatFits(in: .horizontal) {
            HStack(alignment: .firstTextBaseline, spacing: 12) {
                Text(effect.factor.label).type(.row, weight: 600).fixedSize()
                Spacer(minLength: 0)
                Text(Self.words(effect, showsScores: showsScores)).type(.label).foregroundStyle(Palette.ink2).fixedSize()
            }
            VStack(alignment: .leading, spacing: 2) {
                Text(effect.factor.label).type(.row, weight: 600)
                Text(Self.words(effect, showsScores: showsScores)).type(.label).foregroundStyle(Palette.ink2)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .padding(.vertical, 11)
        .accessibilityElement(children: .combine)
    }

    /// "12 lower, 8 nights". Differences below three points are noise.
    static func words(_ effect: FactorEffect, showsScores: Bool) -> String {
        let points = Int(effect.delta.rounded()), nights = "\(effect.daysWith) nights"
        if abs(points) < 3 { return "no clear difference, \(nights)" }
        let direction = points < 0 ? "lower" : "higher"
        return showsScores ? "\(abs(points)) \(direction), \(nights)" : "\(direction), \(nights)"
    }
}

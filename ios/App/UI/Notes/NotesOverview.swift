import SwiftUI

/// What the notes say about recovery, with honest counts.
struct NotesOverview: View {
    @Environment(AppModel.self) private var model
    @Environment(\.dynamicTypeSize) private var textSize
    @State private var findings = Findings()

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            Part("What your notes say", trailing: findings.nights == 0 ? "" : "\(findings.nights) \(findings.nights == 1 ? "night" : "nights") noted") {
                VStack(alignment: .leading, spacing: 0) {
                    if findings.effects.isEmpty {
                        Text(findings.waiting.isEmpty
                             ? "Nothing to compare yet. After three nights with something and three without it, the difference in your recovery shows here."
                             : "Not enough to compare yet. It takes three nights with something and three without it.")
                            .type(.reason)
                    } else {
                        columns
                        ForEach(findings.effects) { effect in
                            Palette.line.frame(height: 1).accessibilityHidden(true)
                            row(effect)
                        }
                        if showsGauge {
                            Text("The bubble is your recovery after it, the line below it your recovery on other nights. Yellow is your usual range.")
                                .type(.axis).foregroundStyle(Palette.ink2)
                                .padding(.top, 12)
                                .accessibilityHidden(true)
                        }
                    }
                }
            }
            if !findings.waiting.isEmpty {
                Part("Still counting") {
                    VStack(alignment: .leading, spacing: 12) {
                        ForEach(findings.waiting) { item in
                            VStack(alignment: .leading, spacing: 2) {
                                Text(item.factor.label).type(.row).foregroundStyle(Palette.ink)
                                Text(item.words).type(.label).foregroundStyle(Palette.ink2)
                            }
                            .accessibilityElement(children: .combine)
                        }
                    }
                }
            }
            Text("This is a pattern in your notes, not proof of a cause. Only days you answered count.")
                .type(.label).foregroundStyle(Palette.ink2)
                .padding(.horizontal, margin)
                .padding(.top, 22)
                .padding(.bottom, 40)
        }
        .task(id: Input(journal: model.journal, sync: model.lastSync, days: model.summaries.count)) {
            findings = Findings(
                effects: model.factorEffects, journal: model.journal,
                recovery: model.summaries.compactMapValues { $0.recovery?.score },
                usual: model.usual(before: DayKey.addDays(model.today, 1)) { $0.recovery.map { Double($0.score) } }
            )
        }
    }

    private struct Input: Equatable {
        let journal: [String: JournalEntry]
        let sync: Date?
        let days: Int
    }

    private var showsGauge: Bool { !textSize.isAccessibilitySize && findings.usual != nil }

    private var columns: some View {
        HStack {
            Text("Recovery after it").type(.axis)
            Spacer()
            if showsGauge {
                HStack {
                    Text("Lower")
                    Spacer()
                    Text("Higher")
                }
                .type(.axis)
                .frame(width: 118)
            }
        }
        .foregroundStyle(Palette.ink2)
        .padding(.bottom, 8)
        .accessibilityHidden(true)
    }

    private func row(_ effect: FactorEffect) -> some View {
        HStack(spacing: 14) {
            VStack(alignment: .leading, spacing: 3) {
                Text(effect.factor.label).type(.row).foregroundStyle(Palette.ink)
                Text(words(effect)).type(.label).foregroundStyle(Palette.ink2)
            }
            Spacer(minLength: 0)
            if showsGauge, let usual = findings.usual {
                SmallGauge(
                    value: SmallGauge.position(effect.averageWith, low: usual.lowerBound, high: usual.upperBound),
                    usual: SmallGauge.position(effect.averageWithout, low: usual.lowerBound, high: usual.upperBound)
                )
                .frame(width: 118)
            }
        }
        .padding(.vertical, 11)
        .accessibilityElement(children: .combine)
    }

    private func words(_ effect: FactorEffect) -> String {
        let points = Int(effect.delta.rounded()), nights = "\(effect.daysWith) nights"
        if abs(points) < 3 { return "no clear difference, \(nights)" }
        let direction = points < 0 ? "lower" : "higher"
        return model.settings.hideScores ? "\(direction), \(nights)" : "\(abs(points)) points \(direction), \(nights)"
    }
}

/// Counted once per change, not while drawing.
struct Findings: Equatable {
    struct Waiting: Identifiable, Equatable {
        let factor: JournalFactor
        let with: Int
        let without: Int
        var id: JournalFactor { factor }

        var words: String {
            let missingWith = max(0, JournalEngine.minimumDays - with), missingWithout = max(0, JournalEngine.minimumDays - without)
            func more(_ n: Int) -> String { "\(Words.number(n)) more \(n == 1 ? "night" : "nights")" }
            let need = missingWith > 0 && missingWithout > 0
                ? "\(more(missingWith)) with it and \(Words.number(missingWithout)) without it"
                : (missingWith > 0 ? more(missingWith) : "\(more(missingWithout)) without it")
            return need.prefix(1).uppercased() + need.dropFirst() + " until this can be compared"
        }
    }

    var effects: [FactorEffect] = []
    var waiting: [Waiting] = []
    var nights = 0
    var usual: ClosedRange<Double>?

    init() {}

    /// - Parameter effects: from `JournalEngine`; the rest is counted by the same rule.
    init(effects: [FactorEffect], journal: [String: JournalEntry], recovery: [String: Int], usual: ClosedRange<Double>?) {
        // The clearest difference first, whichever way it points.
        self.effects = effects.sorted { abs($0.delta) > abs($1.delta) }
        self.usual = usual
        let counted = journal.values.filter { recovery[$0.date] != nil }
        nights = counted.count
        let done = Set(effects.map(\.factor))
        waiting = JournalFactor.allCases.compactMap { factor in
            let with = counted.filter { $0.factors.contains(factor) }.count
            guard with > 0, !done.contains(factor) else { return nil }
            return Waiting(factor: factor, with: with, without: counted.count - with)
        }
    }
}

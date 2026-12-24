import SwiftUI

struct VitalsScreen: View {
    let day: String

    @Environment(AppModel.self) private var model
    @Environment(Router.self) private var router

    var body: some View {
        let summary = model.summary(day), vitals = summary?.vitals ?? []
        DetailScreen(title: "Vitals", day: day) {
            DetailHead(verdict: verdict(vitals), reason: reason(summary))
            ForEach(vitals) { reading in
                Button { router.open(.vital(reading.vital, day)) } label: {
                    VitalRow(reading: reading, missing: MissingWords.vital(reading.vital, source: model.settings.source))
                }
                .buttonStyle(RowButtonStyle())
                .overlay(alignment: .bottom) { EngravedRule() }
            }
            Part("How this is worked out") {
                Prose("Your usual is where nearly all of your last 30 nights were. One value outside it is common. You only get a heads-up when two are out on the same night, or the same one two nights in a row.")
                Prose(Say.source(model.settings.source))
            }
            MedicalNote()
        }
    }

    private func verdict(_ vitals: [VitalReading]) -> String {
        vitals.contains { $0.value != nil } ? Words.vitals(vitals) : "No vitals for this night"
    }

    private func reason(_ day: DaySummary?) -> String {
        let measured = (day?.vitals ?? []).filter { $0.value != nil }
        guard let day, !measured.isEmpty else {
            return "They are measured while you sleep and show up once your band has synced."
        }
        let known = measured.filter { $0.state != .calibrating }
        if known.isEmpty {
            return "Your usual takes \(Baseline.reliableCount) nights. Until then you see what was measured."
        }
        if !day.flagged.isEmpty { return "A short night, alcohol, heat or feeling run-down can do that. Take it easy and see how the next night looks." }
        let out = known.filter(\.state.isOutOfRange)
        if out.isEmpty { return "Measured while you slept, against your own last 30 nights." }
        return out.allSatisfy(\.isGoodNews) ? "That is often a sign of a rested body." : "One value on one night happens often. It means little on its own."
    }
}

/// One vital: its name and value, the gauge, and what it is in a sentence.
private struct VitalRow: View {
    let reading: VitalReading
    let missing: String
    @Environment(\.dynamicTypeSize) private var typeSize

    var body: some View {
        HStack(spacing: 14) {
            VStack(alignment: .leading, spacing: 8) {
                ViewThatFits(in: .horizontal) {
                    HStack(spacing: 12) {
                        words
                        Spacer(minLength: 0)
                        if reading.value != nil { gauge }
                    }
                    words
                }
                Text(reading.value == nil ? missing : reading.vital.meaning).type(.label).foregroundStyle(Palette.ink2)
                    .fixedSize(horizontal: false, vertical: true)
            }
            Icon(.right).foregroundStyle(Palette.tick)
        }
        .multilineTextAlignment(.leading)
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.horizontal, margin)
        .padding(.vertical, 16)
        .contentShape(.rect)
        .accessibilityElement(children: .combine)
        .accessibilityValue(reading.verdict)
    }

    private var gauge: some View {
        SmallGauge(value: reading.place, isOpen: reading.place == nil).frame(width: 118)
    }

    private var words: some View {
        VStack(alignment: .leading, spacing: 1) {
            Text(reading.vital == .hrv ? "HRV" : reading.vital.label).type(.row, weight: 600)
            HStack(alignment: .firstTextBaseline, spacing: 5) {
                if let value = reading.valueText {
                    Text(value).type(.label, weight: 600)
                    if let low = reading.low, let high = reading.high {
                        Text("· usual \(reading.vital.rangeText(low: low, high: high))").type(.label).foregroundStyle(Palette.ink2)
                    } else {
                        Text("· learning").type(.label).foregroundStyle(Palette.ink2)
                    }
                } else {
                    Text(reading.value == nil ? "Not measured" : "Learning your usual").type(.label).foregroundStyle(Palette.ink2)
                }
            }
        }
    }
}

/// Said once, where it belongs, without alarm.
struct MedicalNote: View {
    var body: some View {
        Text("These are wellness estimates, not medical advice. If you feel unwell, talk to a doctor, whatever the numbers say.")
            .type(.label).foregroundStyle(Palette.ink2)
            .fixedSize(horizontal: false, vertical: true)
            .padding(.horizontal, margin)
            .padding(.vertical, 22)
    }
}

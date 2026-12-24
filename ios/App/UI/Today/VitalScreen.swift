import SwiftUI

struct VitalScreen: View {
    let vital: Vital
    let day: String

    @Environment(AppModel.self) private var model
    @State private var points: [(day: String, value: Double?)] = []
    @State private var selection: String?

    private var reading: VitalReading? { model.summary(day)?.vital(vital) }
    private var isToday: Bool { day == model.today }
    /// Skin temperature is drawn as the difference from this night's usual.
    private var zero: Double { vital.isRelative ? reading?.normal ?? 0 : 0 }

    var body: some View {
        DetailScreen(title: vital == .hrv ? "HRV" : vital.label, day: day) {
            head
            if points.filter({ $0.value != nil }).count > 1 { chart }
            Part("What it is") {
                Prose(vital == .hrv ? "HRV is short for heart rate variability. " + vital.meaning : vital.meaning)
                Prose(vital.whatMovesIt)
            }
            Part("How this is worked out") {
                Prose("Your usual is your average of the last 30 nights, wide enough to hold nearly all of them. It needs \(Words.number(Baseline.reliableCount)) nights to start with.")
                Prose(Say.source(model.settings.source))
            }
            MedicalNote()
        }
        .onChange(of: model.summaries, initial: true) { points = values() }
    }

    private func values() -> [(day: String, value: Double?)] {
        // Two ways of measuring HRV give different numbers, so only one kind shares a line.
        let kind = model.summary(day)?.record.hrvKind
        return DayKey.last(30, endingAt: day).map { key in
            guard let record = model.summary(key)?.record, let value = vital.value(in: record),
                  vital != .hrv || kind == nil || record.hrvKind == kind,
                  !vital.isRelative || reading?.normal != nil else { return (key, nil) }
            return (key, value - zero)
        }
    }

    // MARK: Parts

    @ViewBuilder private var head: some View {
        if let reading, let value = reading.value, !vital.isRelative || reading.normal != nil {
            DetailHead(verdict: reading.verdict, reason: reason(reading)) {
                HStack(alignment: .firstTextBaseline, spacing: 8) {
                    Text(vital.isRelative ? Say.signed(value - zero, digits: vital.fractionDigits) : vital.number(value)).type(.display)
                    Text(vital.unitWord).type(.section, weight: 500)
                }
                .accessibilityElement(children: .combine)
            } usual: {
                if let low = reading.low, let high = reading.high {
                    if vital.isRelative {
                        Text("from your usual")
                        Text("mostly \(vital.rangeText(low: low, high: high))")
                    } else {
                        if let normal = reading.normal { Compared("usual", vital.number(normal)) }
                        Compared("mostly", vital.rangeText(low: low, high: high))
                    }
                } else {
                    Text("learning your usual")
                }
            }
        } else {
            DetailHead(
                verdict: reading?.value == nil ? "Not measured" : "Learning your usual",
                reason: reading?.value == nil
                    ? MissingWords.vital(vital, source: model.settings.source)
                    : "Skin temperature only means something next to your usual, which takes a few nights."
            )
        }
    }

    private func reason(_ reading: VitalReading) -> String {
        switch reading.state {
        case .normal: return "Inside the range where nearly all of your nights are."
        case .high, .low:
            return reading.isGoodNews
                ? "That is often a sign of a rested body."
                : "One night means little. Several in a row are worth noticing."
        case .calibrating: return "Your usual takes \(Words.number(Baseline.reliableCount)) nights. Until then this is just what was measured."
        case .missing: return ""
        }
    }

    private var chart: some View {
        let usual = reading.flatMap { r in r.low.flatMap { low in r.high.map { low - zero...$0 - zero } } }
        return Part {
            ChartTitle(
                title: "Last 30 days", idle: usual == nil ? "" : (vital.isRelative ? "Against your usual" : vital.unitWord),
                reading: chartReading, widest: "+0.0 \(vital.unitWord)"
            )
            TrendChart(
                points: points, usual: usual, format: label, selection: $selection, name: vital.label,
                finest: vital.fractionDigits > 0 ? 0.5 : 1, scale: vital == .spo2 ? oxygenScale(usual) : nil
            )
            Flow(spacing: 20, lineSpacing: 8) {
                KeyItem(vital == .hrv ? "HRV" : vital.label, KeyMark.line)
                if points.last?.value != nil { KeyItem(isToday ? "Last night" : "This night", KeyMark.bubble) }
                if usual != nil { KeyItem("Your usual", KeyMark.band) }
            }
        }
    }

    private func label(_ value: Double) -> String {
        vital.isRelative ? Say.signed(value, digits: 1) : vital.number(value)
    }

    /// Blood oxygen ends at 100 %, so its scale does too.
    private func oxygenScale(_ usual: ClosedRange<Double>?) -> ChartScale {
        let lowest = min(points.compactMap(\.value).min() ?? 95, usual?.lowerBound ?? 95, 95)
        return .covering((lowest / 5).rounded(.down) * 5...100, step: 5)
    }

    private var chartReading: ChartReading? {
        guard let selection else { return nil }
        let value = points.first { $0.day == selection }?.value
        return ChartReading(
            day: DayLabel.short(selection, today: model.today), value: value.map { "\(label($0)) \(vital.unitWord)" } ?? "Not measured"
        )
    }
}

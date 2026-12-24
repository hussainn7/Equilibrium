import SwiftUI

/// "Today so far": the heart through the day.
struct HeartPart: View {
    let page: DayPage

    @Environment(AppModel.self) private var model
    @State private var loaded: (day: String, heart: HeartDay)?
    @State private var cursor: CGFloat?

    private var heart: HeartDay? { loaded?.day == page.key ? loaded?.heart : nil }
    private var workouts: [Workout] { page.day?.record.workouts ?? [] }
    private var hasSamples: Bool { page.day?.record.hrSamples.isEmpty == false }

    var body: some View {
        Part(title: page.isToday ? "Today so far" : "That day", trailing: { Text(trailing) }) {
            if hasSamples {
                chart
            } else {
                VStack(alignment: .leading, spacing: 10) {
                    Text(page.isToday ? "No heart rate yet today." : "No heart rate was kept for this day.")
                        .type(.row).foregroundStyle(Palette.ink2)
                    ForEach(workouts) { Text($0.line).type(.row).foregroundStyle(Palette.ink) }
                }
            }
        }
        .task(id: Content(day: page.key, samples: page.day?.record.hrSamples.count ?? 0)) { await load() }
    }

    private struct Content: Equatable {
        let day: String
        let samples: Int
    }

    private var chart: some View {
        VStack(alignment: .leading, spacing: 14) {
            Group {
                if let heart {
                    GrowsIn { drawing(heart, growth: $0) }
                } else {
                    // The scale is there from the start, so nothing moves when the lines arrive.
                    drawing(HeartDay(DayRecord(date: page.key)), growth: 1)
                }
            }
            .overlay {
                GeometryReader { box in
                    // One tick when the reading starts; one for every ten minutes would only buzz.
                    Scrubber(target: { _ in 0 }) { x in
                        cursor = x.map { min(max($0 / max(box.size.width - HeartChart.scaleWidth, 1), 0), 1) }
                    }
                }
            }
            .accessibilityElement()
            .accessibilityLabel("Heart rate through the day")
            .accessibilityValue(spoken)
            ChartKey(items: key)
            if let note = gap ?? learning {
                Text(note).type(.axis).foregroundStyle(Palette.ink2)
            }
        }
    }

    private func drawing(_ heart: HeartDay, growth: CGFloat) -> some View {
        HeartChart(
            heart: heart, workouts: workouts, midnight: DayKey.date(from: page.key) ?? AppModel.now,
            now: page.isToday ? minuteNow : nil, growth: growth, cursor: cursor
        )
    }

    private var key: [(mark: KeyMark, label: String)] {
        var items: [(mark: KeyMark, label: String)] = [(.lines, "Heart rate, bpm")]
        if heart?.usual != nil { items.append((.band, "Your usual")) }
        if !workouts.isEmpty { items.append((.bracket, "Workout")) }
        return items
    }

    private var trailing: String {
        if let cursor, let heart { return heart.reading(at: cursor, day: page.key) }
        switch workouts.count {
        case 0: return page.isToday && !page.isEvening ? "No workouts yet" : "No workouts"
        case 1: return "One workout"
        default: return "\(Words.number(workouts.count).capitalized) workouts"
        }
    }

    private var minuteNow: Double? {
        DayKey.date(from: page.key).map { AppModel.now.timeIntervalSince($0) / 60 }
    }

    /// Says so when the band has been quiet for hours.
    private var gap: String? {
        guard page.isToday, let last = heart?.lastMinute, let now = minuteNow, now - last > 180,
              let midnight = DayKey.date(from: page.key) else { return nil }
        return "No heart rate since \(DayLabel.time(midnight.addingTimeInterval(last * 60)))."
    }

    private var learning: String? {
        guard let heart, heart.usual == nil else { return nil }
        return "Learning your usual. It joins the chart after a few more days."
    }

    private var spoken: String {
        guard let heart, let low = heart.lowest, let high = heart.peak else { return "" }
        let names = workouts.map(\.line)
        return (["From \(Int(low)) to \(Int(high)) beats per minute."] + (names.isEmpty ? ["No workouts."] : names)).joined(separator: " ")
    }

    private func load() async {
        guard let record = page.day?.record, !record.hrSamples.isEmpty else { return }
        let key = page.key, history = model.history(before: key, 28).map(\.record)
        let heart = await HeartDays.shared.day(record, history: history)
        if !Task.isCancelled { loaded = (key, heart) }
    }
}

private extension HeartDay {
    /// "17:40, 142–158 bpm"
    func reading(at position: CGFloat, day: String) -> String {
        let i = min(Int(position * CGFloat(lines.count)), lines.count - 1)
        let time = DayKey.date(from: day).map { DayLabel.time($0.addingTimeInterval(Double(i * Self.step) * 60)) } ?? ""
        guard let line = lines[i] else { return "\(time), no data" }
        let low = Int(line.low.rounded()), high = Int(line.high.rounded())
        return "\(time), \(low == high ? "\(low)" : "\(low)–\(high)") bpm"
    }
}

extension Workout {
    /// "Run at 18:02, 55 min."
    var line: String { "\(name) at \(DayLabel.time(start)), \(BriefEngine.duration(durationMinutes))." }
}

import Foundation

extension VialReading {
    /// Whole numbers, as they are written and as the state compares them. So a bubble never
    /// contradicts its word.
    init(_ day: DaySummary) {
        let measured = !day.record.hrSamples.isEmpty || day.record.steps != nil || !day.record.workouts.isEmpty
        self.init(
            load: measured || day.load.score > 0 ? day.load.score.rounded() : nil,
            low: day.balance.targetLow.rounded(), high: day.balance.targetHigh.rounded(),
            typical: day.balance.typicalLoad ?? 40,
            state: day.recovery.map { $0.isCalibrating ? .learning : .known } ?? .unknown
        )
    }

    /// "Balance. Load 12 so far. Today's range 40 to 58. A typical day is 36."
    func spoken(isToday: Bool = true, showsNumbers: Bool = true) -> String {
        guard showsNumbers else {
            guard state != .unknown else { return "No range\(isToday ? " today" : "")." }
            guard let load else { return "No load yet." }
            let place = load < low ? "below" : (load > high ? "above" : "inside")
            return "Load is \(place) \(isToday ? "today’s range" : "that day’s range")."
        }
        var parts: [String] = []
        if let load { parts.append("Load \(Int(load.rounded()))\(isToday ? " so far" : "").") }
        switch state {
        case .unknown: parts.append("No range\(isToday ? " today" : "").")
        case .learning: parts.append("First estimate of your range, \(Int(low.rounded())) to \(Int(high.rounded())).")
        case .known: parts.append("\(isToday ? "Today’s range" : "Range") \(Int(low.rounded())) to \(Int(high.rounded())).")
        }
        parts.append("A typical day is \(Int(typical.rounded())).")
        return parts.joined(separator: " ")
    }
}

extension VitalReading {
    /// −1…1 inside the usual range, beyond that outside it.
    var deviation: Double? {
        guard let value, let low, let high, high > low else { return nil }
        return (value - (low + high) / 2) / ((high - low) / 2)
    }
}

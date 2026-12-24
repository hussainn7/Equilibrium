import Foundation

/// The sentences on the Balance screen.
struct BalanceWords {
    let day: DaySummary
    let isToday: Bool
    let isEvening: Bool
    let showsNumbers: Bool

    private var balance: BalanceResult { day.balance }
    private var range: String { isToday ? "today’s range" : "that day’s range" }

    var verdict: String {
        guard let recovery = day.recovery else { return isToday ? (isEvening ? "No range today" : "No range yet today") : "No range that day" }
        if recovery.isCalibrating { return "Learning your usual" }
        switch balance.state {
        case .over: return "Past \(range)"
        case .balanced: return "Inside \(range)"
        case .room, .unknown:
            if isToday, !isEvening { return "Room for more today" }
            // On the first mark, as far as the numbers on the screen can tell.
            if let load = VialReading(day).load, load.rounded() >= balance.targetLow.rounded() { return "At the edge of \(range)" }
            return balance.isAboveTypical ? "Just short of \(range)" : "An easy day"
        }
    }

    /// Why the range sits where it does.
    var reason: String {
        guard let recovery = day.recovery else {
            return "The range comes from your recovery, and that needs a night with your band on."
        }
        if recovery.isCalibrating { return "The range is a first estimate. It gets personal after a few more nights." }
        guard let typical = balance.typicalLoad else {
            return "\(recovered(recovery.zone)). There are too few days yet to know a typical one for you."
        }
        let place = typical < balance.targetLow ? "above" : (typical > balance.targetHigh ? "below" : "around")
        return "\(recovered(recovery.zone)), so \(range) \(isToday ? "sits" : "sat") \(place) a typical day."
    }

    private func recovered(_ zone: Zone) -> String {
        switch zone {
        case .high: return "You recovered well"
        case .medium: return "You recovered fairly well"
        case .low: return "Your recovery was low"
        }
    }

    // MARK: Week against month

    struct Trend {
        let title: String
        let sentence: String
        let ratio: Double
    }

    var trend: Trend? {
        guard let trend = balance.trend, let ratio = balance.weekRatio, let month = balance.typicalLoad else { return nil }
        let averages = showsNumbers
            ? " Your load averaged \(Int((ratio * month).rounded())) over the 7 days before \(isToday ? "today" : "this one"), and \(Int(month.rounded())) over 28 days."
            : ""
        switch trend {
        case .easing: return Trend(title: "A lighter week than usual", sentence: "You have done less than in your last four weeks." + averages, ratio: ratio)
        case .steady: return Trend(title: "A steady week", sentence: "It is much like your last four weeks." + averages, ratio: ratio)
        case .building: return Trend(title: "A harder week than usual", sentence: "You are adding load, step by step." + averages, ratio: ratio)
        case .spiking: return Trend(title: "Much more than usual", sentence: "Your body is used to less. A few easier days let it catch up." + averages, ratio: ratio)
        }
    }

    // MARK: How this is worked out

    var method: [String] {
        var parts = [
            "Load adds up every minute your heart worked. A minute counts more the closer your heart rate comes to its maximum, and every further point is harder to earn than the last.",
            "The range starts from your average load over the last 28 days, rest days included. Good recovery moves it up, low recovery moves it down." + (showsNumbers ? " It reaches 9 points to either side." : ""),
        ]
        if let recovery = day.recovery, showsNumbers {
            let middle = Int(((balance.targetLow + balance.targetHigh) / 2).rounded())
            let start = balance.typicalLoad.map { "an average load of \(Int($0.rounded()))" } ?? "a starting value of 40, until there are five earlier days,"
            parts.append("\(isToday ? "Today" : "That day"): \(start) and a recovery of \(recovery.score) put the middle at \(middle).")
        }
        if day.load.isEstimate {
            parts.append("There was no minute-by-minute heart rate, so this load is estimated from workouts and steps.")
        }
        return parts
    }
}

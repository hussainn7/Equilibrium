import Foundation

/// How each vital is written and what it means, without medical claims.
extension Vital {
    /// Fits next to a number: "14.2 a min".
    var unitWord: String { self == .respiratoryRate ? "a min" : unit }

    /// "64 ms", or "+0.1 °C" for skin temperature, which only means something as a
    /// difference from your usual. nil while that usual is unknown.
    func text(_ value: Double, usual: Double?) -> String? {
        guard isRelative else { return "\(number(value)) \(unitWord)" }
        return usual.map { "\(Say.signed(value - $0, digits: fractionDigits)) \(unitWord)" }
    }

    func number(_ value: Double) -> String { Say.number(value, digits: fractionDigits) }

    /// "49–66", or "within 0.5 °C" for a difference.
    func rangeText(low: Double, high: Double) -> String {
        isRelative ? "within \(number((high - low) / 2)) \(unitWord)" : "\(number(low))–\(number(high))"
    }

    var meaning: String {
        switch self {
        case .hrv: return "The tiny differences in time between heartbeats. More than usual often means a rested body."
        case .restingHR: return "Heartbeats a minute when you are fully at rest. Lower than usual often means a rested body."
        case .respiratoryRate: return "Breaths a minute while you sleep. It hardly changes from night to night."
        case .spo2: return "How much oxygen your blood carried while you slept. It hardly changes for most people."
        case .skinTemp: return "How much warmer or cooler your skin was than on your usual night."
        }
    }

    var whatMovesIt: String {
        switch self {
        case .hrv: return "Good sleep and easy days can raise it. A short night, alcohol, stress or a very hard day can lower it."
        case .restingHR: return "A short night, alcohol, a late meal, stress, heat or a very hard day can raise it for a night or two."
        case .respiratoryRate: return "Alcohol, a cold, heat or sleeping at altitude can raise it."
        case .spo2: return "Sleeping at altitude, a blocked nose or a loosely worn band can lower the reading."
        case .skinTemp: return "A warm room, a thick blanket, alcohol or feeling run-down can raise it."
        }
    }
}

extension VitalReading {
    var valueText: String? { value.flatMap { vital.text($0, usual: normal) } }

    /// Where the bubble sits on a gauge whose marks are the usual range.
    var place: CGFloat? { deviation.map { 0.5 + CGFloat($0) * 0.22 } }

    /// "As usual", "Above your usual".
    var verdict: String {
        switch state {
        case .normal: return "As usual"
        case .high: return vital == .skinTemp ? "Warmer than usual" : "Above your usual"
        case .low: return vital == .skinTemp ? "Cooler than usual" : "Below your usual"
        case .calibrating: return "Learning your usual"
        case .missing: return "Not measured"
        }
    }

    /// Outside the range, but in the direction of a rested body.
    var isGoodNews: Bool { (vital == .hrv && state == .high) || (vital == .restingHR && state == .low) }
}

/// Why a value isn't there, with what would help.
enum MissingWords {
    static func vital(_ vital: Vital, source: DataSource) -> String {
        source == .appleHealth && (vital == .hrv || vital == .skinTemp)
            ? "Fitbit doesn’t pass this on to Apple Health. A direct connection to Google brings it in."
            : "Your band didn’t send this for the night. It needs a few hours of sleep with the band on."
    }

    /// Where the chart of HRV would be on Trends.
    static func trendWithoutHRV(source: DataSource) -> String {
        source == .appleHealth
            ? "There’s no HRV here, because Fitbit doesn’t pass it on to Apple Health. A direct connection to Google brings it in."
            : "There’s no HRV for these days. It’s measured while you sleep with the band on."
    }

    /// Under "What moved it" on Recovery.
    static func recoveryWithoutHRV(source: DataSource) -> String {
        source == .appleHealth
            ? "HRV is missing, because Fitbit doesn’t pass it on to Apple Health. Resting heart rate, sleep and breathing count for more instead. A direct connection to Google brings HRV in."
            : "HRV is missing for this night. Resting heart rate, sleep and breathing count for more instead."
    }
}

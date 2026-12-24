import Foundation

/// The short words next to a number. Kept here so that screens, widgets and both
/// platforms say the same thing.
public enum Words {
    /// "within usual", under Recovery on Today. The usual is a range, not one number.
    public static func recovery(_ day: DaySummary, usual: ClosedRange<Double>?) -> String {
        guard let recovery = day.recovery else { return "no night yet" }
        if recovery.isCalibrating { return "first estimate" }
        guard let usual else { return "out of 100" }
        let score = Double(recovery.score)
        return score > usual.upperBound ? "above usual" : (score < usual.lowerBound ? "below usual" : "within usual")
    }

    /// "all you needed", under Sleep.
    public static func sleep(slept: Double?, need: Double?) -> String {
        guard let slept, let need else { return "not recorded" }
        let short = need - slept
        return short < 20 ? "all you needed" : (short < 60 ? "a little short" : "less than needed")
    }

    /// "past your range", under Load.
    public static func load(_ balance: BalanceResult, isToday: Bool) -> String {
        switch balance.state {
        case .over: return "past your range"
        case .balanced: return "in your range"
        case .room, .unknown: return isToday ? "so far" : (balance.isAboveTypical ? "above usual" : "below usual")
        }
    }

    /// One word per day in a week.
    public static func day(_ state: BalanceState, isToday: Bool) -> String {
        switch state {
        case .over: return "Over"
        case .balanced: return "In range"
        case .room: return isToday ? "So far" : "Under"
        case .unknown: return isToday ? "So far" : "No night"
        }
    }

    /// "All five usual", next to Vitals.
    public static func vitals(_ vitals: [VitalReading]) -> String {
        let measured = vitals.filter { $0.value != nil }
        guard !measured.isEmpty else { return "None last night" }
        let known = measured.filter { $0.state != .calibrating }
        guard !known.isEmpty else { return "Learning your usual" }
        let out = known.filter(\.state.isOutOfRange)
        switch out.count {
        case 0: return known.count == 1 ? "\(known[0].vital.shortLabel) as usual" : "All \(number(known.count)) usual"
        case 1: return "\(out[0].vital.shortLabel) \(out[0].state == .high ? "above" : "below") usual"
        default: return "\(number(out.count).capitalized) outside usual"
        }
    }

    /// "Over on 3 of 6 days". Today only counts once it is over.
    public static func week(_ days: [DaySummary], today: String) -> String {
        let counted = days.filter { $0.balance.state != .unknown && ($0.date != today || $0.balance.state == .over) }
        guard !counted.isEmpty else { return "" }
        let over = counted.filter { $0.balance.state == .over }.count
        return over == 0 ? "Never over your range" : "Over on \(over) of \(counted.count) day\(counted.count == 1 ? "" : "s")"
    }

    public static func number(_ n: Int) -> String {
        let words = ["no", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine"]
        return words.indices.contains(n) ? words[n] : "\(n)"
    }
}

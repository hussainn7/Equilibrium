import Foundation

/// The first nights give a range that is only an estimate, so no day is judged by it.
extension DaySummary {
    var isLearning: Bool { recovery?.isCalibrating == true }

    /// "In range", "Over", or "Learning" while there is little to compare with.
    func rangeWord(isToday: Bool) -> String {
        guard isLearning else { return Words.day(balance.state, isToday: isToday) }
        return isToday ? "So far" : "Learning"
    }

    /// The words under Load.
    func loadWord(isToday: Bool) -> String {
        guard isLearning else { return Words.load(balance, isToday: isToday) }
        return isToday ? "so far" : "learning"
    }
}

extension [DaySummary] {
    /// "Over on 3 of 6 days", from the days whose range has settled.
    func rangeSummary(today: String) -> String {
        let settled = filter { !$0.isLearning }
        return settled.isEmpty && !isEmpty ? "Learning your usual" : Words.week(settled, today: today)
    }
}

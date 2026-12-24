import Foundation

/// The first nights give a range that is only an estimate, so no day is judged by it.
extension DaySummary {
    var isLearning: Bool { recovery?.isCalibrating == true }

    /// "In range", "Over", or "Learning" while there is little to compare with.
    func rangeWord(isToday: Bool) -> String {
        guard isLearning else { return Words.day(balance.state, isToday: isToday) }
        return isToday ? "So far" : "Learning"
    }

    /// The words under Load. Beside "Typical" there is only its range to compare with.
    func loadWord(isToday: Bool, hidesScores: Bool) -> String {
        if isLearning { return isToday ? "so far" : "learning" }
        if hidesScores, !isToday, balance.state == .room { return "under range" }
        if hidesScores, !isToday, balance.state == .unknown { return "no range" }
        return Words.load(balance, isToday: isToday)
    }
}

extension [DaySummary] {
    /// "Over on 3 of 6 days", from the days whose range has settled.
    func rangeSummary(today: String) -> String {
        let settled = filter { !$0.isLearning }
        return settled.isEmpty && !isEmpty ? "Learning your usual" : Words.week(settled, today: today)
    }
}

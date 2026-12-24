import Foundation

/// When someone usually sleeps on weekdays and at weekends. A night belongs to the day it
/// ends on, so the night to Saturday is the first of the weekend.
struct WeekHours: Hashable {
    struct Part: Hashable {
        let hours: ClockHours
        /// nil below a week of nights.
        let usual: UsualHours?

        init?(_ nights: [ClockHours], least: Int) {
            guard nights.count >= least else { return nil }
            hours = ClockHours(bed: Stats.mean(nights.map(\.bed)), wake: Stats.mean(nights.map(\.wake)))
            usual = UsualHours(nights)
        }
    }

    let weekdays: Part
    let weekends: Part

    init?(_ days: [TrendDay], calendar: Calendar = .current) {
        var ordinary: [ClockHours] = [], weekend: [ClockHours] = []
        for day in days {
            guard let hours = day.hours, let date = DayKey.date(from: day.day) else { continue }
            if calendar.isDateInWeekend(date) { weekend.append(hours) } else { ordinary.append(hours) }
        }
        guard let weekdays = Part(ordinary, least: 5), let weekends = Part(weekend, least: 3) else { return nil }
        self.weekdays = weekdays
        self.weekends = weekends
    }

    var sentence: String {
        let bed = weekends.hours.bed - weekdays.hours.bed, wake = weekends.hours.wake - weekdays.hours.wake
        func move(_ minutes: Double) -> String { "\(Say.about(abs(minutes))) \(minutes > 0 ? "later" : "earlier")" }
        switch (abs(bed) >= 20, abs(wake) >= 20) {
        case (false, false): return "You keep much the same hours all week."
        case (true, false): return "At weekends you go to bed \(move(bed)) and get up at the same time."
        case (false, true): return "At weekends you get up \(move(wake))."
        case (true, true): return "At weekends you go to bed \(move(bed)) and get up \(move(wake))."
        }
    }
}

import Foundation

/// Times on Today, the way the phone shows them.
enum Clock {
    /// "06" or "6 AM", for the hours 0 to 24 under a whole day.
    static func hour(_ hour: Int) -> String {
        ClockHours.usesTwelveHours ? ClockHours.axis(Double(hour * 60)) : String(format: "%02d", hour)
    }

    /// "01:00" or "1 AM".
    static func fullHour(_ date: Date) -> String {
        ClockHours.usesTwelveHours ? date.formatted(.dateTime.hour()) : DayLabel.time(date)
    }

    /// "07:10", or with the day in front when it was not today.
    static func moment(_ date: Date, today: String) -> String {
        let key = DayKey.string(from: date), time = DayLabel.time(date)
        if key == today { return time }
        return key == DayKey.addDays(today, -1) ? "yesterday \(time)" : "\(DayLabel.weekday(key)) \(time)"
    }
}

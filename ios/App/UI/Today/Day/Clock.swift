import Foundation

/// Hours on an axis, the way the phone shows them.
enum Clock {
    private static var is24Hours: Bool {
        DateFormatter.dateFormat(fromTemplate: "j", options: 0, locale: .current)?.contains("a") == false
    }

    /// "06" or "6 AM", for a whole day from 0 to 24.
    static func hour(_ hour: Int) -> String {
        is24Hours ? String(format: "%02d", hour) : "\((hour + 11) % 12 + 1) \(hour % 24 < 12 ? "AM" : "PM")"
    }

    /// "01:00" or "1 AM".
    static func fullHour(_ date: Date) -> String {
        is24Hours ? DayLabel.time(date) : hour(Calendar.current.component(.hour, from: date))
    }

    /// "07:10", or with the day in front when it was not today.
    static func moment(_ date: Date, today: String) -> String {
        let key = DayKey.string(from: date), time = DayLabel.time(date)
        if key == today { return time }
        return key == DayKey.addDays(today, -1) ? "yesterday \(time)" : "\(DayLabel.weekday(key)) \(time)"
    }
}

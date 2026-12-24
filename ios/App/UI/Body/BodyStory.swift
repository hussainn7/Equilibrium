import Foundation

/// Everything on Body, worked out once per change and away from the main thread.
struct BodyStory {
    struct Row: Hashable, Identifiable {
        let value: BodyValue
        /// The last 30 days.
        let now: Double
        /// 30 days a few months back.
        let then: Double?

        var id: BodyValue { value }
    }

    struct Session: Hashable, Identifiable {
        let day: String
        let workout: Workout

        var id: String { workout.id }
    }

    let headline: String
    let detail: String
    /// What the headline is about, so it can be the first thing drawn.
    let leading: BodyValue?
    let rows: [Row]
    /// "September", once there is something to look back on.
    let thenName: String?
    /// Averages of a week each, or single days while there are only a few weeks.
    let points: [TrendDay]
    let span: Int
    let hours: WeekHours?
    /// The last 90 days, newest first.
    let sessions: [Session]
    let recentSessions: String
    /// Days with something noted, newest first.
    let notes: [JournalEntry]

    init(history: TrendHistory, summaries: [String: DaySummary], journal: [String: JournalEntry]) {
        // Today isn't finished, so its steps would pull the average down.
        let finished = history.days.dropLast(), recent = Array(finished.suffix(30))
        let past = Self.past(Array(finished))
        rows = BodyValue.allCases.compactMap { value in
            guard let now = Self.average(value, recent, least: 3) else { return nil }
            return Row(value: value, now: now, then: past.flatMap { Self.average(value, $0, least: 10) })
        }
        let name = past.flatMap { DayKey.date(from: $0[$0.count / 2].day)?.formatted(.dateTime.month(.wide)) }
        thenName = rows.contains { $0.then != nil } ? name : nil
        (headline, detail, leading) = Self.lead(rows, since: thenName)

        let isEarly = history.days.count < 35
        points = isEarly ? history.last(30) : history.weeks
        span = isEarly ? 1 : 7
        hours = WeekHours(Array(history.days.suffix(60)))

        let first = DayKey.addDays(history.today, -89)
        sessions = summaries.values.filter { $0.date >= first && $0.date <= history.today }
            .flatMap { day in day.record.workouts.map { Session(day: day.date, workout: $0) } }
            .sorted { $0.workout.start > $1.workout.start }
        recentSessions = Self.summary(sessions, since: DayKey.addDays(history.today, -29))
        notes = journal.values.filter { !$0.factors.isEmpty || $0.note?.isEmpty == false }.sorted { $0.date > $1.date }
    }

    /// The 30 days that began four months ago, or the first ones if there are fewer. nil
    /// while they would come too close to the last 30.
    static func past(_ days: [TrendDay]) -> [TrendDay]? {
        guard days.count >= 70 else { return nil }
        return Array(days.suffix(120).prefix(30))
    }

    static func average(_ value: BodyValue, _ days: [TrendDay], least: Int) -> Double? {
        let values = days.compactMap(value.value)
        // Fitness only gets a new value now and then.
        return values.count >= (value == .vo2Max ? 1 : least) ? Stats.mean(values) : nil
    }

    // MARK: Sentences

    /// The biggest change first, the next one behind it.
    static func lead(_ rows: [Row], since month: String?) -> (headline: String, detail: String, value: BodyValue?) {
        guard !rows.isEmpty else {
            return ("Nothing here yet", "This page shows what changes slowly: your heart at rest, fitness, and the hours you keep.", nil)
        }
        guard let month else {
            return ("Your first weeks", "After about ten weeks, this page compares you with how you started.", nil)
        }
        let changes = rows.compactMap { row in weight(row).map { (row: row, weight: $0) } }
            .filter { $0.weight >= 1 }.sorted { $0.weight > $1.weight }.map(\.row)
        guard let first = changes.first else {
            return ("Much the same as in \(month)", "Nothing on this page has moved far since then.", nil)
        }
        // Distance follows steps, so it isn't news of its own.
        let next = changes.dropFirst().first { !(first.value.isAmount && $0.value.isAmount) }
        return (
            "\(clause(first)) than in \(month)",
            sentence(first) + (next.map { " \(clause($0)), \(numbers($0))." } ?? ""),
            first.value
        )
    }

    /// How large a change is, where 1 is the smallest worth a sentence.
    static func weight(_ row: Row) -> Double? {
        guard let then = row.then, then > 0 else { return nil }
        let change = abs(row.now - then)
        switch row.value {
        case .restingHR: return change / 2
        case .hrv: return change / then / 0.08
        case .vo2Max: return change
        case .steps, .distance: return change / then / 0.15
        }
    }

    private static func clause(_ row: Row) -> String {
        let isUp = row.now > (row.then ?? row.now), direction = isUp ? "higher" : "lower"
        switch row.value {
        case .restingHR: return "Your resting heart rate is \(direction)"
        case .hrv: return "Your HRV is \(direction)"
        case .vo2Max: return "Your VO₂ max is \(direction)"
        case .steps, .distance: return isUp ? "You walk more" : "You walk less"
        }
    }

    private static func numbers(_ row: Row) -> String {
        "\(row.then.map(row.value.text) ?? "") then and \(row.value.text(row.now)) now"
    }

    private static func sentence(_ row: Row) -> String {
        let numbers = numbers(row)
        return row.value.isAmount ? "On average \(numbers)." : "\(numbers.prefix(1).uppercased() + numbers.dropFirst())."
    }

    /// "11 in the last 30 days, about 50 min each."
    static func summary(_ sessions: [Session], since day: String) -> String {
        let recent = sessions.filter { $0.day >= day }
        guard !recent.isEmpty else { return "None in the last 30 days." }
        let length = Say.about(Stats.mean(recent.map(\.workout.durationMinutes)))
        return recent.count == 1 ? "One in the last 30 days, about \(length)." : "\(recent.count) in the last 30 days, about \(length) each."
    }
}

import Foundation

/// The sentence a trend leads with, and what backs it up.
struct TrendStory: Hashable {
    let headline: String
    var detail: String?
}

/// Two groups of days next to each other.
struct GroupPair {
    let first: [Double]
    let second: [Double]

    /// nil unless both groups have enough days to say anything.
    init?(_ first: [Double], _ second: [Double], least: Int) {
        guard first.count >= least, second.count >= least else { return nil }
        self.first = first
        self.second = second
    }

    var averages: (first: Double, second: Double) { (Stats.mean(first), Stats.mean(second)) }
    var difference: Double { averages.first - averages.second }

    /// True when the gap is clearly larger than what the usual ups and downs would leave
    /// between two groups of this size.
    var isClear: Bool {
        let spread = { (values: [Double]) in
            let sd = Stats.standardDeviation(values)
            return sd * sd / Double(values.count)
        }
        let noise = (spread(first) + spread(second)).squareRoot()
        return noise > 0 ? abs(difference) / noise >= 2 : abs(difference) > 0
    }
}

/// Every sentence on Trends. Pure, so each can be checked with a handful of numbers.
enum TrendStories {
    static func story(_ metric: TrendMetric, _ period: TrendPeriod, _ history: TrendHistory, showsScores: Bool) -> TrendStory {
        switch metric {
        case .balance: return balance(period, history, showsScores: showsScores)
        case .recovery: return recovery(period, history, showsScores: showsScores)
        case .load: return load(period, history, showsScores: showsScores)
        case .sleep: return sleep(period, history)
        case .heartRate: return heartRate(period, history)
        }
    }

    // MARK: Balance

    static func balance(_ period: TrendPeriod, _ history: TrendHistory, showsScores: Bool) -> TrendStory {
        // Today only counts once it is over the range; until then it isn't finished.
        let counted = history.last(period.length).filter {
            $0.range != nil && $0.load != nil && ($0.day != history.today || $0.isOver)
        }
        guard !counted.isEmpty else {
            return TrendStory(headline: "No ranges yet", detail: "A day gets its range once the app knows what is usual for you.")
        }
        let over = counted.filter(\.isOver).count
        let inside = counted.filter { day in day.load.map { day.range?.contains($0) ?? false } ?? false }.count
        let below = counted.count - over - inside
        let headline: String, rest: String?
        if over > 0 {
            headline = "Over range on \(over) of \(days(counted.count))"
            let others = [inside > 0 ? "inside it on \(inside)" : nil, below > 0 ? "below it on \(below)" : nil].compactMap { $0 }
            rest = others.isEmpty ? nil : sentence(others.joined(separator: ", "))
        } else if inside * 2 >= counted.count {
            headline = "In range on \(inside) of \(days(counted.count))"
            rest = below > 0 ? "Below it on the other\(below == 1 ? "" : " \(below)")." : nil
        } else {
            headline = "Never over your range"
            rest = inside > 0 ? "Below it on \(days(below)), inside it on \(inside)." : "Below it on \(counted.count == 1 ? "the one day" : "all \(counted.count) days") so far."
        }
        return TrendStory(headline: headline, detail: afterOver(period, history, showsScores: showsScores) ?? rest)
    }

    private static func sentence(_ text: String) -> String { text.prefix(1).uppercased() + text.dropFirst() + "." }

    /// Recovery on the mornings after days over the range, against all other mornings.
    private static func afterOver(_ period: TrendPeriod, _ history: TrendHistory, showsScores: Bool) -> String? {
        func groups(_ length: Int) -> GroupPair? {
            let window = history.last(length)
            var over: [Double] = [], others: [Double] = []
            for (day, next) in zip(window, window.dropFirst()) where day.load != nil && day.range != nil {
                guard let recovery = next.recovery else { continue }
                if day.isOver { over.append(recovery) } else { others.append(recovery) }
            }
            return GroupPair(over, others, least: 3)
        }
        if let pair = groups(period.length) {
            let (after, other) = pair.averages
            guard abs(after - other) >= 3 else {
                return showsScores
                    ? "The mornings after made no difference: recovery averaged \(Say.whole(Stats.mean(pair.first + pair.second)))."
                    : "The mornings after made no difference to your recovery."
            }
            return showsScores
                ? "After those days your recovery averaged \(Say.whole(after)). After the others it averaged \(Say.whole(other))."
                : "After those days your recovery was \(after < other ? "lower" : "higher") than after the others."
        }
        // One week rarely has enough of both, so look further back and say so.
        guard period == .week, let pair = groups(60), abs(pair.difference) >= 3 else { return nil }
        let (after, other) = pair.averages, since = history.days.count >= 60 ? "Over the last two months" : "So far"
        return showsScores
            ? "\(since), recovery averaged \(Say.whole(after)) after days over your range and \(Say.whole(other)) after the others."
            : "\(since), your recovery was \(after < other ? "lower" : "higher") after days over your range."
    }

    // MARK: Recovery

    static func recovery(_ period: TrendPeriod, _ history: TrendHistory, showsScores: Bool) -> TrendStory {
        guard let change = Change(period, history, \.recovery) else {
            if history.days.allSatisfy({ $0.recovery == nil }), history.days.contains(where: { $0.slept != nil }) {
                return TrendStory(headline: "Learning your usual", detail: "Recovery needs a few more nights to compare with.")
            }
            return tooEarly(history.last(period.length).compactMap(\.recovery), "Recovery", showsValue: showsScores) { Say.whole($0) }
        }
        let headline = direction("Recovery", change.difference, least: 4, period)
        guard showsScores else { return TrendStory(headline: headline, detail: "Compared with \(change.beforeWords).") }
        let now = Say.whole(change.now), before = Say.whole(change.before)
        var detail = now == before ? "It averaged \(now), as in \(change.beforeWords)." : "It averaged \(now). In \(change.beforeWords), it was \(before)."
        if period == .year, let low = lowestWeekday(history.days, \.recovery) {
            detail += " \(low.name)s are lowest, \(Say.whole(low.average)) on average."
        }
        return TrendStory(headline: headline, detail: detail)
    }

    // MARK: Load

    static func load(_ period: TrendPeriod, _ history: TrendHistory, showsScores: Bool) -> TrendStory {
        // Today isn't finished, so it would pull every average down.
        let finished = history.last(period.length).filter { $0.day != history.today }
        let loads = finished.compactMap(\.load)
        guard loads.count >= 4 else {
            return tooEarly(loads, "Load", showsValue: showsScores) { "\(Say.whole($0)) a day" }
        }
        let now = Stats.mean(loads), hardest = finished.max { ($0.load ?? 0) < ($1.load ?? 0) }
        let peak = hardest.flatMap { day in day.load.map { (on(day.day, period), $0) } }
        if period == .year {
            let easy = Double(loads.filter { $0 < now / 2 }.count) / Double(loads.count) * 100
            let share = easy >= 1 ? "\(Say.whole(easy))\u{A0}% of your days were easy, with less than half of that." : nil
            let hardest = showsScores ? peak.map { "The hardest was \($0.0), at \(Say.whole($0.1))." } : nil
            return TrendStory(
                headline: showsScores ? "Load averages \(Say.whole(now)) a day" : "Your load over the year",
                detail: [share, hardest].compactMap { $0 }.joined(separator: " ")
            )
        }
        let past = history.before(period.length, period == .week ? 28 : 30).compactMap(\.load)
        guard past.count >= 14 else {
            return tooEarly(loads, "Load", showsValue: showsScores) { "\(Say.whole($0)) a day" }
        }
        let before = Stats.mean(past), ratio = before > 1 ? now / before : 1
        let stretch = period == .week ? "week" : "month"
        let headline = ratio >= 1.15 ? "A harder \(stretch) than usual" : (ratio <= 0.85 ? "An easier \(stretch) than usual" : "A usual \(stretch)")
        guard showsScores else { return TrendStory(headline: headline, detail: "Compared with the four weeks before.") }
        let first = "Load averaged \(Say.whole(now)) a day, after \(Say.whole(before)) in the \(period == .week ? "four weeks" : "30 days") before."
        return TrendStory(headline: headline, detail: first + (peak.map { " The hardest day was \($0.0), at \(Say.whole($0.1))." } ?? ""))
    }

    // MARK: Sleep

    static func sleep(_ period: TrendPeriod, _ history: TrendHistory) -> TrendStory {
        let nights = history.last(period.length).compactMap { day in day.slept.flatMap { slept in day.need.map { (slept: slept, need: $0) } } }
        guard !nights.isEmpty else { return TrendStory(headline: "No nights yet", detail: "Your sleep shows up here after the first night with your band.") }
        if nights.count == 1, let night = nights.first {
            return TrendStory(
                headline: "One night so far", detail: "You slept \(Say.duration(night.slept)) and needed \(Say.duration(night.need))."
            )
        }
        // Same limit as "all you needed" on Today.
        let enough = nights.filter { $0.need - $0.slept < 20 }.count
        let average = Stats.mean(nights.map(\.slept)), short = Stats.mean(nights.map { $0.need - $0.slept })
        var detail = "\(Say.duration(average)) on average"
        detail += short >= 5 ? ", \(Say.about(short)) short of what you needed." : ", which is what you needed."
        return TrendStory(headline: "Enough sleep on \(enough) of \(nights.count) nights", detail: detail)
    }

    /// How much bedtime moves around, for the chart of bed and wake times.
    static func regularity(_ hours: [ClockHours]) -> String? {
        guard hours.count >= 5 else { return nil }
        let spread = Stats.standardDeviation(hours.map(\.bed))
        if spread < 25 { return "You went to bed at much the same time." }
        return "Your bedtime moved by about \(Say.about(spread)) either way."
    }

    // MARK: Heart rate

    static func heartRate(_ period: TrendPeriod, _ history: TrendHistory) -> TrendStory {
        let resting = Change(period, history, \.restingHR), hrv = Change(period, history, \.hrv)
        guard let resting else {
            return tooEarly(history.last(period.length).compactMap(\.restingHR), "Resting heart rate", showsValue: true) { "\(Say.whole($0)) bpm" }
        }
        let now = Say.whole(resting.now), before = Say.whole(resting.before)
        var detail = "\(now) bpm on average, " + (now == before ? "the same as in \(resting.beforeWords)." : "after \(before) in \(resting.beforeWords).")
        if let hrv {
            let now = Say.whole(hrv.now), before = Say.whole(hrv.before)
            detail += now == before ? " HRV stayed at \(now) ms." : " HRV went from \(before) to \(now) ms."
        }
        return TrendStory(headline: direction("Resting heart rate", resting.difference, least: 1.5, period), detail: detail)
    }

    // MARK: Two values together

    /// Whether days with more of one value came with a different other value. The days
    /// are split into the highest third and the rest, which anyone can picture.
    static func link(_ a: TrendMeasure, _ b: TrendMeasure, _ period: TrendPeriod, _ history: TrendHistory, showsScores: Bool) -> String {
        // The one that comes first in time leads: a day's load, then the night, then the morning.
        let order: [TrendMeasure] = [.load, .sleep, .recovery, .hrv, .restingHR]
        let (lead, follow) = (order.firstIndex(of: a) ?? 0) <= (order.firstIndex(of: b) ?? 0) ? (a, b) : (b, a)
        let window = history.last(max(period.length, 30)), lag = lead == .load ? 1 : 0
        let pairs = zip(window, window.dropFirst(lag)).compactMap { first, second in
            lead.value(first).flatMap { x in follow.value(second).map { (x: x, y: $0) } }
        }
        .sorted { $0.x > $1.x }
        let top = pairs.count / 3
        let stretch = period == .year ? "the last year" : "the last 30 days"
        guard let split = GroupPair(pairs.prefix(top).map(\.y), pairs.dropFirst(top).map(\.y), least: 5) else {
            return "A few more days are needed to compare \(lead.word) with \(follow.word)."
        }
        // With equal values there is no highest third.
        guard split.isClear, pairs[top - 1].x > pairs[pairs.count - 1].x else {
            return "No clear link between \(lead.word) and \(follow.word) in \(stretch)."
        }
        let group = lead == .load ? "after your \(top) hardest days" : "after your \(top) longest nights"
        let (first, others) = split.averages
        if follow.isScore, !showsScores {
            return "In \(stretch), \(follow.word) was \(first < others ? "lower" : "higher") \(group) than after the others."
        }
        return follow == .sleep
            ? "In \(stretch), you slept \(Say.duration(first)) \(group) and \(Say.duration(others)) after the others."
            : "In \(stretch), \(follow.word) averaged \(follow.text(first)) \(group) and \(follow.text(others)) after the others."
    }

    // MARK: Pieces

    /// The average of a stretch next to the one before it.
    struct Change {
        let now: Double
        let before: Double
        let beforeWords: String

        var difference: Double { now - before }

        init?(_ period: TrendPeriod, _ history: TrendHistory, _ value: (TrendDay) -> Double?) {
            let recent: Int, earlier: Int, least: (Int, Int)
            switch period {
            case .week: (recent, earlier, least, beforeWords) = (7, 7, (4, 4), "the week before")
            case .month: (recent, earlier, least, beforeWords) = (30, 30, (14, 14), "the 30 days before")
            case .year: (recent, earlier, least, beforeWords) = (30, 334, (14, 30), "the months before")
            }
            let new = history.last(recent).compactMap(value), old = history.before(recent, earlier).compactMap(value)
            guard new.count >= least.0, old.count >= least.1 else { return nil }
            now = Stats.mean(new)
            before = Stats.mean(old)
        }
    }

    private static func direction(_ name: String, _ difference: Double, least: Double, _ period: TrendPeriod) -> String {
        let when = period == .week ? "this week" : (period == .month ? "this month" : "lately")
        if abs(difference) < least { return "\(name) is steady" }
        return "\(name) is \(difference > 0 ? "up" : "down") \(when)"
    }

    private static func tooEarly(_ values: [Double], _ name: String, showsValue: Bool, _ text: (Double) -> String) -> TrendStory {
        guard !values.isEmpty else {
            return TrendStory(headline: "Nothing to show yet", detail: "\(name) shows up here after the first days with your band.")
        }
        return TrendStory(
            headline: showsValue ? "\(name) averages \(text(Stats.mean(values)))" : name,
            detail: "There’s nothing to compare it with yet."
        )
    }

    /// The weekday with the lowest average, if it stands out over at least eight weeks.
    static func lowestWeekday(_ days: [TrendDay], _ value: (TrendDay) -> Double?) -> (name: String, average: Double)? {
        var groups: [Int: [Double]] = [:]
        for day in days {
            guard let value = value(day), let date = DayKey.date(from: day.day) else { continue }
            groups[Calendar.current.component(.weekday, from: date), default: []].append(value)
        }
        guard groups.count == 7, let low = groups.min(by: { Stats.mean($0.value) < Stats.mean($1.value) }) else { return nil }
        let others = groups.filter { $0.key != low.key }.flatMap(\.value)
        guard let pair = GroupPair(low.value, others, least: 8), pair.isClear, pair.difference <= -6 else { return nil }
        return (Calendar.current.standaloneWeekdaySymbols[low.key - 1], pair.averages.first)
    }

    /// "Saturday" within a week, "19 Dec" further back.
    private static func on(_ day: String, _ period: TrendPeriod) -> String {
        guard let date = DayKey.date(from: day) else { return day }
        return date.formatted(period == .week ? .dateTime.weekday(.wide) : .dateTime.day().month(.abbreviated))
            .replacingOccurrences(of: " ", with: "\u{A0}")
    }

    private static func days(_ count: Int) -> String { "\(count) day\(count == 1 ? "" : "s")" }
}

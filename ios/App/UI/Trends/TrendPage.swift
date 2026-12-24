import Foundation

/// One view of Trends, worked out when something changes and not while drawing.
struct TrendPage {
    let metric: TrendMetric
    let period: TrendPeriod
    let story: TrendStory
    /// One per point: a day, or the average of a week when looking at a year.
    let points: [TrendDay]
    let usual: [TrendMeasure: Usual]
    let usualHours: UsualHours?
    let typicalLoad: Double?
    let regularity: String?
    /// What can be put next to this, as far as there is data for it.
    let comparisons: [TrendMeasure]
    let comparison: TrendMeasure?
    /// What the comparison shows, in words.
    let link: String?
    let today: String
    let showsScores: Bool

    init(_ metric: TrendMetric, _ period: TrendPeriod, comparison: TrendMeasure?, history: TrendHistory, showsScores: Bool) {
        self.metric = metric
        self.period = period
        self.showsScores = showsScores
        today = history.today
        story = TrendStories.story(metric, period, history, showsScores: showsScores)
        points = period == .year ? history.weeks : history.last(period.length)
        typicalLoad = history.typicalLoad

        // "Usual" is about the last month, so it says nothing about a year of averages.
        var usual: [TrendMeasure: Usual] = [:]
        if period != .year { for measure in TrendMeasure.allCases { usual[measure] = history.usual(measure.value) } }
        self.usual = usual
        usualHours = period == .year ? nil : UsualHours(history.before(1, 30).compactMap(\.hours))
        regularity = metric == .sleep ? TrendStories.regularity(history.last(period.length).compactMap(\.hours)) : nil

        let points = points
        // Fewer than three points say nothing next to each other.
        let known = metric.comparisons.filter { measure in points.filter { measure.value($0) != nil }.count >= 3 }
        let chosen = comparison.flatMap { known.contains($0) ? $0 : nil }
        comparisons = known
        self.comparison = chosen
        link = chosen.map { TrendStories.link(metric.measure, $0, period, history, showsScores: showsScores) }
    }

    var span: Int { period == .year ? 7 : 1 }

    func has(_ measure: TrendMeasure) -> Bool { points.contains { measure.value($0) != nil } }

    /// Without a single value there are words but no empty axes.
    var hasChart: Bool { has(metric.measure) || (metric == .heartRate && has(.hrv)) }

    /// What stands on the right of a title while no finger is on the chart.
    func idle(_ measure: TrendMeasure) -> String {
        if period == .year { return "Weekly averages" }
        guard let usual = usual[measure], showsScores || !measure.isScore else { return "" }
        return "Usual \(measure.text(usual.average))"
    }

    func reading(_ day: String?, _ value: (TrendDay) -> String?) -> ChartReading? {
        guard let day, let point = points.first(where: { $0.day == day }) else { return nil }
        return ChartReading(day: ChartDays.name(day, span: span, today: today), value: value(point) ?? "No data")
    }

    /// A value under the finger. Scores become words for people who hide them.
    func text(_ measure: TrendMeasure, _ day: TrendDay) -> String? {
        guard let value = measure.value(day) else { return nil }
        guard measure.isScore, !showsScores else { return measure.text(value) }
        if measure == .recovery { return Zone(score: value).word }
        guard let range = day.range else { return "No range" }
        return value > range.upperBound ? "Over" : (value < range.lowerBound ? "Under" : "In range")
    }

    /// A value on the axis.
    func axis(_ measure: TrendMeasure, _ value: Double) -> String {
        switch measure {
        case .sleep: return Say.hourLabel(value)
        case .recovery where !showsScores: return Zone(score: value).word
        case .load where !showsScores: return value == 0 ? "Easy" : (value == 100 ? "Hard" : "")
        default: return Say.whole(value)
        }
    }
}

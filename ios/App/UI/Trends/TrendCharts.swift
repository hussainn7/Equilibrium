import SwiftUI

/// The charts of one view of Trends. They share the day under the finger.
struct TrendCharts: View {
    let page: TrendPage
    @Environment(AppModel.self) private var model
    @State private var selection: String?

    var body: some View {
        VStack(alignment: .leading, spacing: 34) {
            switch page.metric {
            case .balance:
                ranges
                if page.has(.recovery) { MeasureChart(measure: .recovery, page: page, selection: $selection) }
            case .recovery, .load:
                MeasureChart(measure: page.metric.measure, page: page, isMain: true, selection: $selection)
            case .sleep:
                MeasureChart(measure: .sleep, page: page, isMain: true, selection: $selection)
                if page.points.contains(where: { $0.hours != nil }) { hours }
            case .heartRate:
                MeasureChart(measure: .restingHR, page: page, isMain: true, selection: $selection)
                if page.has(.hrv) {
                    MeasureChart(measure: .hrv, page: page, selection: $selection)
                } else {
                    Prose(MissingWords.trendWithoutHRV(source: model.settings.source))
                }
            }
            if let comparison = page.comparison {
                VStack(alignment: .leading, spacing: 14) {
                    MeasureChart(measure: comparison, page: page, selection: $selection)
                    if let link = page.link { Text(link).type(.reason).lineSpacing(4).fixedSize(horizontal: false, vertical: true) }
                }
            }
        }
    }

    private var ranges: some View {
        VStack(alignment: .leading, spacing: 14) {
            ChartTitle(
                title: page.period == .year ? "Load against your range" : "Load against that day’s range",
                idle: page.period == .year ? "Weekly averages" : "",
                reading: page.reading(selection) { page.text(.load, $0) }, role: .row
            )
            LoadRangeChart(
                days: page.points.map { .init(day: $0.day, load: $0.load, range: $0.range) },
                typical: page.typicalLoad, span: page.span, showsNumbers: page.showsScores, selection: $selection
            )
            Flow(spacing: 20, lineSpacing: 8) {
                KeyItem("Load", KeyMark.bubble)
                if page.points.contains(where: { $0.range != nil }) { KeyItem("Range", KeyMark.range) }
                if let typical = page.typicalLoad {
                    KeyItem(page.showsScores ? "Typical day, \(Say.whole(typical))" : "Typical day", ChartMark.typicalLine)
                }
            }
        }
    }

    private var hours: some View {
        VStack(alignment: .leading, spacing: 14) {
            ChartTitle(
                title: "Bed and wake", idle: page.period == .year ? "Weekly averages" : "",
                reading: page.reading(selection) { $0.hours.map { "\(ClockHours.time($0.bed)) – \(ClockHours.time($0.wake))" } },
                widest: "\(ClockHours.time(-60)) – \(ClockHours.time(620))", role: .row
            )
            BedWakeChart(
                days: page.points.map(\.day), hours: page.points.map(\.hours), usual: page.usualHours, span: page.span,
                selection: $selection
            )
            if page.usualHours != nil { KeyItem("Your usual hours", KeyMark.band) }
            if let regularity = page.regularity { Prose(regularity) }
        }
    }
}

/// One value over time, under its name.
private struct MeasureChart: View {
    let measure: TrendMeasure
    let page: TrendPage
    /// The first chart explains its signs.
    var isMain = false
    @Binding var selection: String?

    private var isAmount: Bool { measure == .sleep || measure == .load }
    private var title: String {
        switch measure {
        case .recovery: return "Recovery each morning"
        case .load: return "Load each day"
        case .sleep: return "Time asleep"
        case .restingHR, .hrv: return measure.name
        }
    }

    var body: some View {
        let usual = page.usual[measure]?.range
        VStack(alignment: .leading, spacing: 14) {
            ChartTitle(
                title: title, idle: page.idle(measure), reading: page.reading(selection) { page.text(measure, $0) },
                widest: measure == .sleep ? "10 h 00" : (measure.isScore ? "100" : "100 bpm"), role: .row
            )
            TrendChart(
                points: page.points.map { ($0.day, measure.value($0)) }, usual: usual, format: { page.axis(measure, $0) },
                exact: measure == .sleep ? measure.text : nil, selection: $selection, name: title,
                style: isAmount ? .amounts : .line, span: page.span, scale: scale,
                showsValues: isMain && measure != .sleep && (page.showsScores || !measure.isScore), height: isMain ? 152 : 112
            )
            if isMain || usual != nil {
                Flow(spacing: 20, lineSpacing: 8) {
                    if isMain {
                        if isAmount { KeyItem(measure.name, ChartMark.amount) } else { KeyItem(measure.name, KeyMark.line) }
                        if page.points.last.flatMap(measure.value) != nil { KeyItem(lastWord, KeyMark.bubble) }
                    }
                    if usual != nil { KeyItem("Your usual", KeyMark.band) }
                }
            }
        }
    }

    private var lastWord: String {
        if page.span > 1 { return "This week" }
        return measure == .sleep ? "Last night" : "Today"
    }

    private var scale: ChartScale? {
        if measure == .sleep { return .hours(page.points.compactMap(\.slept)) }
        // Words only make sense against the whole scale.
        return measure.isScore && !page.showsScores ? .covering(0...100, step: 50) : nil
    }
}

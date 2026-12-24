import SwiftUI

/// Load against the range that suits the day: where it stands, where it came from, and how
/// it fits the last weeks.
struct BalanceScreen: View {
    let day: String

    @Environment(AppModel.self) private var model
    @Environment(Router.self) private var router
    @State private var content: BalanceContent?

    private var showsNumbers: Bool { !model.settings.hideScores }

    var body: some View {
        DetailScreen(title: "Balance", day: day) {
            if let content {
                BalanceTop(content: content, showsNumbers: showsNumbers)
                if !content.shares.isEmpty { SourcesPart(content: content, showsNumbers: showsNumbers) }
                if !content.zones.isEmpty { ZonesPart(zones: content.zones, isToday: content.isToday) }
                DaysPart(content: content, today: model.today, showsNumbers: showsNumbers)
                if let trend = content.words.trend { TrendPart(trend: trend) }
                MethodPart(paragraphs: content.words.method)
                Button { router.sheet = .ask(day: day, topic: .load) } label: {
                    LineLabel(title: "Ask about your load") { Icon(.ask).foregroundStyle(Palette.ink2) }
                }
                .buttonStyle(RowButtonStyle())
            } else {
                Text("No data for this day").type(.title).padding(.horizontal, margin).padding(.top, 20)
            }
        }
        .onChange(of: source, initial: true) { content = BalanceContent(day, model) }
    }

    private struct Source: Equatable {
        let day: String
        let today: String
        let showsNumbers: Bool
        let summaries: [String: DaySummary]
    }

    private var source: Source {
        Source(day: day, today: model.today, showsNumbers: showsNumbers, summaries: model.summaries)
    }
}

/// Worked out once per day and result.
struct BalanceContent {
    let day: DaySummary
    let isToday: Bool
    let isStale: Bool
    let reading: VialReading
    let words: BalanceWords
    let shares: [LoadShare]
    let zones: [ZoneTime]
    let days: [(key: String, day: DaySummary?)]

    @MainActor init?(_ key: String, _ model: AppModel) {
        guard let day = model.summary(key) else { return nil }
        self.day = day
        isToday = key == model.today
        isStale = isToday && model.isStale
        reading = VialReading(day)
        words = BalanceWords(
            day: day, isToday: isToday,
            isEvening: Calendar.current.component(.hour, from: AppModel.now) >= BriefEngine.eveningHour,
            showsNumbers: !model.settings.hideScores
        )
        shares = LoadShare.all(day, tau: model.settings.analysis.load.tau)
        zones = ZoneTime.all(day, history: model.history(before: key, 35))
        days = DayKey.last(14, endingAt: key).map { ($0, model.summary($0)) }
    }
}

// MARK: - Parts

private struct BalanceTop: View {
    let content: BalanceContent
    let showsNumbers: Bool

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            VStack(alignment: .leading, spacing: 8) {
                Text(content.words.verdict).type(.title).accessibilityAddTraits(.isHeader)
                Text(content.words.reason).type(.reason)
            }
            .fixedSize(horizontal: false, vertical: true)
            .padding(.horizontal, margin)
            .padding(.top, 18)
            HeroVial(
                reading: content.reading, day: content.day.date, isToday: content.isToday, isStale: content.isStale,
                showsNumbers: showsNumbers
            )
            .padding(.top, 32)
            value.padding(.horizontal, margin).padding(.top, 16).padding(.bottom, 22)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .overlay(alignment: .bottom) { EngravedRule() }
    }

    @ViewBuilder private var value: some View {
        if let load = content.reading.load {
            ViewThatFits(in: .horizontal) {
                HStack(alignment: .lastTextBaseline, spacing: 18) { number(load); comparison }
                VStack(alignment: .leading, spacing: 4) { number(load); comparison }
            }
            .accessibilityElement(children: .combine)
        } else {
            Text(content.isToday ? "No load yet. It starts with the first heart rate of the day." : "No load was recorded.")
                .type(.row).foregroundStyle(Palette.ink2)
        }
    }

    private func number(_ load: Double) -> some View {
        Text(showsNumbers ? "\(Int(load.rounded()))" : content.reading.loadWord)
            .type(showsNumbers ? .display : .title)
            .lineLimit(1)
            .accessibilityLabel(showsNumbers ? "Load \(Int(load.rounded()))" : "Load: \(content.reading.loadWord)")
    }

    private var comparison: some View {
        VStack(alignment: .leading, spacing: 1) {
            Text(content.isToday ? "load so far" : "load that day").foregroundStyle(Palette.ink2)
            if let typical = content.day.balance.typicalLoad, showsNumbers {
                Text("usual ").foregroundStyle(Palette.ink2) + Text("\(Int(typical.rounded()))").foregroundStyle(Palette.ink)
            } else if showsNumbers {
                Text("out of 100").foregroundStyle(Palette.ink2)
            }
        }
        .type(.label)
        .fixedSize()
    }
}

private struct SourcesPart: View {
    let content: BalanceContent
    let showsNumbers: Bool

    var body: some View {
        Part("Where it came from", trailing: content.day.load.isEstimate ? "Estimated" : "") {
            VStack(alignment: .leading, spacing: 8) {
                if showsNumbers {
                    GrowIn { LoadRuler(shares: content.shares, typical: content.day.balance.typicalLoad, growth: $0) }
                    Text("One line is one point of load.").type(.axis).foregroundStyle(Palette.ink2).padding(.bottom, 4)
                }
                VStack(spacing: 0) {
                    ForEach(content.shares) { share in
                        if share.id != content.shares.first?.id { Palette.line.frame(height: 1) }
                        row(share)
                    }
                }
            }
        }
    }

    private func row(_ share: LoadShare) -> some View {
        HStack(alignment: .firstTextBaseline, spacing: 12) {
            VStack(alignment: .leading, spacing: 1) {
                Text(share.name).type(.row)
                if let detail = share.detail { Text(detail).type(.label).foregroundStyle(Palette.ink2) }
            }
            Spacer(minLength: 0)
            Text(showsNumbers ? "\(share.points)" : portion(share)).type(.row, weight: 600)
        }
        .padding(.vertical, 11)
        .accessibilityElement(children: .combine)
    }

    private func portion(_ share: LoadShare) -> String {
        let part = Double(share.points) / Double(max(content.shares.reduce(0) { $0 + $1.points }, 1))
        return part > 0.6 ? "Most of it" : (part > 0.35 ? "About half" : (part > 0.1 ? "Some" : "A little"))
    }
}

private struct ZonesPart: View {
    let zones: [ZoneTime]
    let isToday: Bool

    @Environment(\.dynamicTypeSize) private var textSize
    @ScaledMetric(relativeTo: .body) private var nameWidth = 84.0
    @ScaledMetric(relativeTo: .body) private var valueWidth = 70.0

    private var longest: Double { zones.map { max($0.minutes, $0.usual?.upperBound ?? 0) }.max() ?? 0 }
    /// Lines need room: five minutes each on most days, more when the day was long.
    private var step: Double { [1, 2, 5, 10, 15].first { longest / $0 <= 56 } ?? 20 }
    private var hasUsual: Bool { zones.contains { $0.usual != nil } }

    var body: some View {
        Part("How hard your heart worked") {
            VStack(alignment: .leading, spacing: 14) {
                GrowIn { growth in
                    VStack(spacing: 10) { ForEach(zones) { row($0, growth) } }
                }
                ChartKey(items: [(.lines, step == 1 ? "One line is a minute" : "One line is \(Int(step)) minutes")] + (hasUsual ? [(.band, "Your usual")] : []))
            }
        }
    }

    @ViewBuilder private func row(_ zone: ZoneTime, _ growth: CGFloat) -> some View {
        let lines = ZoneLines(zone: zone, step: step, span: max(longest, step * 10), growth: growth)
        Group {
            if textSize.isAccessibilitySize {
                VStack(spacing: 4) {
                    HStack { name(zone); Spacer(minLength: 8); value(zone) }
                    lines
                }
            } else {
                HStack(alignment: .bottom, spacing: 0) {
                    name(zone).frame(width: nameWidth, alignment: .leading)
                    lines
                    value(zone).frame(width: valueWidth, alignment: .trailing)
                }
            }
        }
        .accessibilityElement()
        .accessibilityLabel(zone.name)
        .accessibilityValue(spoken(zone))
    }

    private func name(_ zone: ZoneTime) -> some View { Text(zone.name).type(.label).foregroundStyle(Palette.ink).lineLimit(1) }

    private func value(_ zone: ZoneTime) -> some View {
        Text(zone.minutes < 0.5 ? "none" : zone.minutes.shortDuration)
            .type(.label, weight: zone.minutes < 0.5 ? 500 : 600)
            .foregroundStyle(zone.minutes < 0.5 ? Palette.ink2 : Palette.ink)
            .lineLimit(1)
    }

    private func spoken(_ zone: ZoneTime) -> String {
        let time = zone.minutes < 0.5 ? "none" : BriefEngine.duration(zone.minutes)
        guard let usual = zone.usual else { return time }
        return "\(time), usually \(BriefEngine.duration(usual.lowerBound)) to \(BriefEngine.duration(usual.upperBound))"
    }
}

private struct DaysPart: View {
    let content: BalanceContent
    let today: String
    let showsNumbers: Bool

    @State private var cursor: CGFloat?

    private var picked: (key: String, day: DaySummary?)? {
        cursor.map { content.days[min(Int($0 * CGFloat(content.days.count)), content.days.count - 1)] }
    }

    private var summary: String { Words.week(content.days.compactMap(\.day), today: today) }

    var body: some View {
        Part(title: "Two weeks", trailing: { Text(picked.map(reading) ?? summary) }) {
            VStack(alignment: .leading, spacing: 14) {
                GrowIn { growth in
                    LoadDaysChart(
                        days: content.days, typical: content.day.balance.typicalLoad, today: today, showsNumbers: showsNumbers,
                        growth: growth, selected: picked?.key
                    )
                }
                .scrubbing(width: LoadDaysChart.scaleWidth, $cursor)
                .accessibilityElement()
                .accessibilityLabel("Load against the range of each day, over two weeks")
                .accessibilityValue(summary)
                ChartKey(items: [(.bubble, "Load"), (.range, "Range that day"), (.typical, "Typical day")])
            }
        }
        .sensoryFeedback(.selection, trigger: picked?.key) { _, new in new != nil }
    }

    private func reading(_ item: (key: String, day: DaySummary?)) -> String {
        let name = DayLabel.short(item.key, today: today)
        guard let day = item.day else { return "\(name), no data" }
        let word = Words.day(day.balance.state, isToday: item.key == today).lowercased()
        guard showsNumbers else { return "\(name), \(word)" }
        let load = Int(day.load.score.rounded())
        guard day.balance.state != .unknown else { return "\(name), \(load), no range" }
        return "\(name), \(load) of \(Int(day.balance.targetLow.rounded()))–\(Int(day.balance.targetHigh.rounded()))"
    }
}

private struct TrendPart: View {
    let trend: BalanceWords.Trend

    var body: some View {
        Part(trend.title) {
            VStack(alignment: .leading, spacing: 14) {
                Text(trend.sentence).type(.label).foregroundStyle(Palette.ink2).padding(.top, -14)
                VStack(spacing: 4) {
                    SmallGauge(value: SmallGauge.position(trend.ratio, low: 0.8, high: 1.15), usual: SmallGauge.position(1, low: 0.8, high: 1.15))
                    HStack {
                        Text("Lighter")
                        Spacer(minLength: 8)
                        Text("Harder")
                    }
                    .type(.axis)
                    .foregroundStyle(Palette.ink2)
                }
                .accessibilityHidden(true)
            }
        }
    }
}

private struct MethodPart: View {
    let paragraphs: [String]

    var body: some View {
        Part("How this is worked out") {
            VStack(alignment: .leading, spacing: 10) {
                ForEach(paragraphs, id: \.self) { Text($0) }
            }
            .type(.label)
            .foregroundStyle(Palette.ink2)
            .fixedSize(horizontal: false, vertical: true)
        }
    }
}

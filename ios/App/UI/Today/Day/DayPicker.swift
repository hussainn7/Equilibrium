import SwiftUI

/// Every day with data, a month at a time. A bubble above, inside or below the band tells
/// how the day went.
struct DayPicker: View {
    let selected: String
    let onSelect: (String) -> Void

    @Environment(AppModel.self) private var model
    @Environment(\.dismiss) private var dismiss
    @State private var months: [PickerMonth] = []

    var body: some View {
        VStack(spacing: 0) {
            SheetHeader(title: "Pick a day", onClose: { dismiss() })
            WeekdayNames().padding(.horizontal, margin - 6).padding(.bottom, 8)
            EngravedRule()
            ScrollViewReader { scroll in
                ScrollView {
                    LazyVStack(alignment: .leading, spacing: 0) {
                        ForEach(months) { month in
                            PickerMonthView(month: month, selected: selected, today: model.today) { day in
                                onSelect(day)
                                dismiss()
                            }
                            .id(month.id)
                        }
                    }
                    .padding(.bottom, 12)
                }
                .onChange(of: months.count) { scroll.scrollTo(String(selected.prefix(7)), anchor: .bottom) }
            }
            key
        }
        .foregroundStyle(Palette.ink)
        .onAppear { months = PickerMonth.all(model.summaries, today: model.today) }
        .presentationBackground { EnamelBackground() }
        .presentationDetents([.fraction(0.72), .large])
        .presentationDragIndicator(.visible)
    }

    private var key: some View {
        VStack(spacing: 0) {
            EngravedRule()
            Flow(spacing: 20, lineSpacing: 6) {
                item(1.7, "Over")
                item(0, "In range")
                item(-1.7, "Under")
            }
            .padding(.horizontal, margin)
            .padding(.vertical, 12)
        }
        .accessibilityHidden(true)
    }

    private func item(_ level: Double, _ label: String) -> some View {
        HStack(spacing: 8) {
            Staff(levels: [level]).frame(width: 26)
            Text(label).type(.axis).foregroundStyle(Palette.ink2)
        }
    }
}

struct PickerMonth: Identifiable {
    struct Day: Identifiable {
        let id: String
        let number: Int
        let isAvailable: Bool
        /// −1…1 inside that day's range, further out beyond it, nil without a settled range.
        let level: Double?
        let word: String
    }

    /// "2026-12"
    let id: String
    let title: String
    let summary: String
    /// Seven places each; nil before the first and after the last day of the month.
    let weeks: [[Day?]]

    static func all(_ summaries: [String: DaySummary], today: String) -> [PickerMonth] {
        guard let first = summaries.keys.min() else { return [] }
        let start = String(first.prefix(7)) + "-01"
        let end = DayKey.date(from: today).flatMap { Calendar.current.dateInterval(of: .month, for: $0)?.end }
            .map { DayKey.addDays(DayKey.string(from: $0), -1) } ?? today
        let grouped = Dictionary(grouping: DayKey.keys(from: start, to: end)) { String($0.prefix(7)) }
        return grouped.keys.sorted().map { month(id: $0, keys: grouped[$0] ?? [], summaries, today: today) }
    }

    /// Where the load is in the range: -1 and 1 are its ends.
    private static func level(_ day: DaySummary) -> Double? {
        let reading = VialReading(day), half = (reading.high - reading.low) / 2
        guard day.balance.state != .unknown, !day.isLearning, half > 0, let load = reading.load else { return nil }
        return (load - reading.low - half) / half
    }

    private static func month(id: String, keys: [String], _ summaries: [String: DaySummary], today: String) -> PickerMonth {
        let calendar = Calendar.current
        let days = keys.enumerated().map { i, key -> Day in
            let day = summaries[key]
            return Day(
                id: key, number: i + 1, isAvailable: day != nil || key == today, level: day.flatMap(level),
                word: day?.rangeWord(isToday: key == today) ?? "No data"
            )
        }
        let firstDate = keys.first.flatMap(DayKey.date) ?? .now
        let lead = (calendar.component(.weekday, from: firstDate) - calendar.firstWeekday + 7) % 7
        var places = [Day?](repeating: nil, count: lead) + days
        places += [Day?](repeating: nil, count: (7 - places.count % 7) % 7)
        let isThisYear = id.prefix(4) == today.prefix(4)
        return PickerMonth(
            id: id,
            title: firstDate.formatted(isThisYear ? .dateTime.month(.wide) : .dateTime.month(.wide).year()),
            summary: keys.compactMap { summaries[$0] }.rangeSummary(today: today),
            weeks: stride(from: 0, to: places.count, by: 7).map { Array(places[$0..<$0 + 7]) }
        )
    }
}

private struct WeekdayNames: View {
    var body: some View {
        let calendar = Calendar.current, names = calendar.shortStandaloneWeekdaySymbols
        HStack(spacing: 0) {
            ForEach(0..<7, id: \.self) { i in
                Text(names[(i + calendar.firstWeekday - 1) % 7])
                    .type(.axis).foregroundStyle(Palette.ink2).lineLimit(1).minimumScaleFactor(0.6)
                    .frame(maxWidth: .infinity)
            }
        }
        .dynamicTypeSize(...DynamicTypeSize.xxxLarge)
        .accessibilityHidden(true)
    }
}

private struct PickerMonthView: View {
    let month: PickerMonth
    let selected: String
    let today: String
    let onSelect: (String) -> Void

    @Environment(\.dynamicTypeSize) private var textSize

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            ViewThatFits(in: .horizontal) {
                HStack(alignment: .firstTextBaseline) { title; Spacer(minLength: 12); summary }
                VStack(alignment: .leading, spacing: 2) { title; summary }
            }
            .padding(.horizontal, 6)
            .padding(.top, 20)
            ForEach(month.weeks.indices, id: \.self) { week(month.weeks[$0]) }
        }
        .padding(.horizontal, margin - 6)
    }

    private var title: some View { Text(month.title).type(.section).accessibilityAddTraits(.isHeader) }
    private var summary: some View { Text(month.summary).type(.label).foregroundStyle(Palette.ink2) }

    private func week(_ days: [PickerMonth.Day?]) -> some View {
        HStack(spacing: 0) {
            ForEach(days.indices, id: \.self) { i in
                if let day = days[i] { number(day) } else { Color.clear.frame(maxWidth: .infinity) }
            }
        }
        .frame(height: textSize.isAccessibilitySize ? 80 : 69)
        .background(alignment: .bottom) {
            Staff(levels: days.map { $0?.level }, places: days.map { $0 != nil }).padding(.bottom, 4)
        }
        .dynamicTypeSize(...DynamicTypeSize.accessibility1)
    }

    private func number(_ day: PickerMonth.Day) -> some View {
        let isOn = day.id == selected, isToday = day.id == today
        return Button { onSelect(day.id) } label: {
            Text("\(day.number)")
                .type(.label, weight: isOn || isToday ? 650 : 500)
                .foregroundStyle(isOn ? Palette.enamel : (isToday ? Palette.steel : (day.isAvailable ? Palette.ink : Palette.ink2)))
                .opacity(day.isAvailable ? 1 : 0.45)
                .padding(.horizontal, 4)
                .frame(minWidth: 28, minHeight: 24)
                .background { if isOn { RoundedRectangle(cornerRadius: 7).fill(Palette.ink) } }
                .padding(.top, 3)
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
                .contentShape(.rect)
        }
        .buttonStyle(.plain)
        .disabled(!day.isAvailable)
        .accessibilityLabel(DayLabel.spoken(day.id, today: today))
        .accessibilityValue(day.word)
        .accessibilityAddTraits(isOn ? .isSelected : [])
    }
}

/// Days as bubbles on a band, like notes on a staff: above is over that day's range,
/// below is under it.
private struct Staff: View {
    let levels: [Double?]
    /// Places that belong to the month; the band covers only those.
    var places: [Bool]?

    var body: some View {
        Canvas { ctx, size in
            let cell = size.width / CGFloat(max(levels.count, 1)), middle = size.height / 2, half: CGFloat = 5.5
            let first = places?.firstIndex(of: true) ?? 0, last = places?.lastIndex(of: true) ?? levels.count - 1
            let inset: CGFloat = levels.count > 1 ? 6 : 0
            let band = CGRect(
                x: CGFloat(first) * cell + inset, y: middle - half, width: CGFloat(last - first + 1) * cell - 2 * inset, height: 2 * half
            )
            ctx.fill(Path(band), with: .color(Palette.band))
            for y in [band.minY, band.maxY] {
                ctx.fill(Path(CGRect(x: band.minX, y: y - 0.5, width: band.width, height: 1)), with: .color(Palette.ink))
            }
            for (i, level) in levels.enumerated() {
                guard let level else { continue }
                // Inside the band a bubble stays clear of the lines, outside it clearly crosses them.
                let beyond = min(abs(level) - 1, 2.5)
                let offset = abs(level) <= 1 ? level * 1.5 : (level > 0 ? 1 : -1) * (half + 4 + beyond * 1.6)
                let bubble = BubbleShape().path(in: CGRect(x: (CGFloat(i) + 0.5) * cell - 5.5, y: middle - offset - 4, width: 11, height: 8))
                ctx.fill(bubble, with: .color(Palette.air))
                ctx.stroke(bubble, with: .color(Palette.rim), lineWidth: 1.3)
            }
        }
        .frame(height: 38)
        .accessibilityHidden(true)
    }
}

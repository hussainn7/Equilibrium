import SwiftUI

/// The days along the bottom of a chart.
struct ChartDays: Equatable {
    let days: [String]
    /// 7 when each point is a week.
    let span: Int
    let today: String
    /// What the last label says when it is today.
    let todayWord: String

    init(_ days: [String], span: Int = 1, today: String, todayWord: String = "Today") {
        self.days = days
        self.span = span
        self.today = today
        self.todayWord = todayWord
    }

    private var isWeek: Bool { days.count <= 8 && span == 1 }
    private var last: String? { days.last.map { DayKey.addDays($0, span - 1) } }

    /// "Tue 15 Dec", or "3–9 Nov" for a week.
    static func name(_ day: String, span: Int = 1, today: String) -> String {
        guard span > 1 else { return DayLabel.short(day, today: today) }
        guard let start = DayKey.date(from: day), let end = DayKey.date(from: DayKey.addDays(day, span - 1)) else { return day }
        return (start..<end).formatted(.interval.day().month(.abbreviated))
    }

    func name(_ day: String) -> String { Self.name(day, span: span, today: today) }

    static func height(text: CGFloat) -> CGFloat { 11 + text * 1.25 }

    func draw(_ ctx: GraphicsContext, _ frame: ChartFrame) {
        guard !days.isEmpty else { return }
        if isWeek { drawWeek(ctx, frame) } else { drawLong(ctx, frame) }
    }

    private func drawWeek(_ ctx: GraphicsContext, _ frame: ChartFrame) {
        let names = days.map(DayLabel.weekday)
        let fits = names.allSatisfy { ChartFrame.width(of: $0, frame.text, weight: 650) < frame.column - 3 }
        for (i, day) in days.enumerated() {
            let isToday = day == today, x = frame.x(i)
            if isToday {
                var pointer = Path()
                pointer.addLines([
                    CGPoint(x: x, y: frame.bottom + 2), CGPoint(x: x + 4.5, y: frame.bottom + 9), CGPoint(x: x - 4.5, y: frame.bottom + 9),
                ])
                ctx.fill(pointer, with: .color(Palette.steel))
            }
            ctx.text(
                fits ? names[i] : String(names[i].prefix(1)), frame.text, weight: isToday ? 650 : 500,
                color: isToday ? Palette.ink : Palette.ink2, at: CGPoint(x: x, y: frame.bottom + 11), anchor: .top
            )
        }
    }

    private func drawLong(_ ctx: GraphicsContext, _ frame: ChartFrame) {
        let labels = span > 1 ? months : dates
        let strong = Set(span > 1 ? labels.map(\.index) : days.indices.filter { (days.count - 1 - $0) % 7 == 0 })
        for i in days.indices {
            ctx.bar(frame.x(i) - 0.5, frame.bottom, 1, strong.contains(i) ? 8 : 4, Palette.tick)
        }
        // First and last matter most, so those in between give way.
        var taken: [ClosedRange<CGFloat>] = []
        for label in labels.sorted(by: { $0.rank < $1.rank }) {
            let width = ChartFrame.width(of: label.text, frame.text)
            var left = frame.x(label.index) - (span > 1 ? 1 : width / 2)
            left = min(max(left, 0), frame.width - width)
            let space = left - 6...left + width + 6
            guard !taken.contains(where: { $0.overlaps(space) }) else { continue }
            taken.append(space)
            ctx.text(label.text, frame.text, at: CGPoint(x: left, y: frame.bottom + 11), anchor: .topLeading)
        }
    }

    private struct Label {
        let index: Int
        let text: String
        let rank: Int
    }

    private var dates: [Label] {
        func date(_ i: Int) -> String {
            days[i] == today ? todayWord : DayKey.date(from: days[i])?.formatted(.dateTime.day().month(.abbreviated)) ?? ""
        }
        let end = days.count - 1
        return [Label(index: end, text: date(end), rank: 0), Label(index: 0, text: date(0), rank: 1), Label(index: end / 2, text: date(end / 2), rank: 2)]
    }

    /// One label where each month begins, newest first so that the latest always has room.
    private var months: [Label] {
        var labels: [Label] = []
        for (i, day) in days.enumerated().dropFirst() where day.prefix(7) != days[i - 1].prefix(7) {
            labels.append(Label(index: i, text: DayKey.date(from: day)?.formatted(.dateTime.month(.abbreviated)) ?? "", rank: days.count - i))
        }
        return labels
    }
}

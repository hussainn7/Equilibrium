import SwiftUI

/// What the finger is on: a day and its value.
struct ChartReading: Equatable {
    let day: String
    let value: String
}

/// The title of a chart. While a finger is on the chart, the day and value under it take
/// the place of the words on the right.
struct ChartTitle: View {
    let title: String
    var idle = ""
    var reading: ChartReading?
    /// The longest value to expect, so that nothing moves while a finger does.
    var widest = "100"
    var role = TextRole.section

    var body: some View {
        ViewThatFits(in: .horizontal) {
            HStack(alignment: .firstTextBaseline, spacing: 12) {
                heading.fixedSize()
                Spacer(minLength: 0)
                side(.trailing)
            }
            // Without words on the right, the reading borrows the line of the title.
            if idle.isEmpty {
                ZStack(alignment: .leading) {
                    heading.opacity(reading == nil ? 1 : 0)
                    if let reading { line(reading).type(.label).lineLimit(1).minimumScaleFactor(0.5) }
                }
            } else {
                VStack(alignment: .leading, spacing: 4) {
                    heading
                    side(.leading)
                }
            }
        }
    }

    private var heading: some View {
        Text(title).type(role, weight: 600).foregroundStyle(Palette.ink).accessibilityAddTraits(.isHeader)
    }

    private func side(_ edge: Alignment) -> some View {
        ZStack(alignment: edge) {
            line(ChartReading(day: "Wed 28 Sep", value: widest)).hidden()
            if let reading { line(reading) } else { Text(idle).foregroundStyle(Palette.ink2) }
        }
        .type(.label)
        .lineLimit(1)
    }

    private func line(_ reading: ChartReading) -> some View {
        HStack(alignment: .firstTextBaseline, spacing: 8) {
            Text(reading.day).foregroundStyle(Palette.ink2)
            Text(reading.value).type(.label, weight: 600).foregroundStyle(Palette.ink)
        }
    }
}

/// One sign and its name under a chart.
struct KeyItem<Mark: View>: View {
    let label: String
    let mark: Mark

    init(_ label: String, _ mark: Mark) {
        self.label = label
        self.mark = mark
    }

    var body: some View {
        HStack(spacing: 8) {
            mark
            Text(label).type(.axis).foregroundStyle(Palette.ink2)
        }
        .accessibilityHidden(true)
    }
}

/// Signs the shared key doesn't have.
enum ChartMark: View {
    case typicalLine, bedToWake, amount

    var body: some View {
        Canvas { ctx, size in
            let middle = CGPoint(x: size.width / 2, y: size.height / 2)
            switch self {
            case .typicalLine:
                var line = Path()
                line.move(to: CGPoint(x: 0, y: middle.y))
                line.addLine(to: CGPoint(x: size.width, y: middle.y))
                ctx.stroke(line, with: .color(Palette.ink), style: StrokeStyle(lineWidth: 1.3, dash: [1.5, 3]))
            case .bedToWake:
                ctx.bar(middle.x - 2, 1, 4, size.height - 2, Palette.steel)
                for y in [1, size.height - 1] { ctx.bar(middle.x - 4, y - 0.75, 8, 1.5, Palette.ink) }
            case .amount:
                ctx.bar(middle.x - 2, 2, 4, size.height - 2, Palette.steel)
                ctx.bar(middle.x - 4, 1.25, 8, 1.5, Palette.ink)
            }
        }
        .frame(width: self == .typicalLine ? 18 : 10, height: 16)
        .accessibilityHidden(true)
    }
}

/// Running text under a title.
struct Prose: View {
    let text: String

    init(_ text: String) { self.text = text }

    var body: some View {
        Text(text).type(.row, weight: 400).lineSpacing(5).foregroundStyle(Palette.ink2)
            .fixedSize(horizontal: false, vertical: true)
    }
}

/// The top of a detail screen: the verdict, one value with its usual, and why.
struct DetailHead<Value: View, Usual: View>: View {
    let verdict: String
    var reason: String?
    @ViewBuilder var value: Value
    @ViewBuilder var usual: Usual

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            Text(verdict).type(.title).accessibilityAddTraits(.isHeader)
            if Value.self != EmptyView.self {
                ViewThatFits(in: .horizontal) {
                    HStack(alignment: .lastTextBaseline, spacing: 18) {
                        value.fixedSize()
                        comparison
                    }
                    VStack(alignment: .leading, spacing: 6) {
                        value
                        comparison
                    }
                }
            }
            if let reason { Text(reason).type(.reason).fixedSize(horizontal: false, vertical: true) }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.horizontal, margin)
        .padding(.top, 16)
        .padding(.bottom, 26)
        .overlay(alignment: .bottom) { EngravedRule() }
    }

    private var comparison: some View {
        VStack(alignment: .leading, spacing: 1) { usual }.type(.label).foregroundStyle(Palette.ink2)
    }
}

extension DetailHead where Value == EmptyView, Usual == EmptyView {
    init(verdict: String, reason: String?) {
        self.init(verdict: verdict, reason: reason) {} usual: {}
    }
}

/// "usual 61", with the number in ink.
struct Compared: View {
    let word: String
    let value: String
    @ScaledMetric(relativeTo: .subheadline) private var gap = 5.0

    init(_ word: String, _ value: String) {
        self.word = word
        self.value = value
    }

    var body: some View {
        HStack(alignment: .firstTextBaseline, spacing: gap) {
            Text(word)
            Text(value).type(.label, weight: 600).foregroundStyle(Palette.ink)
        }
        .accessibilityElement(children: .combine)
    }
}

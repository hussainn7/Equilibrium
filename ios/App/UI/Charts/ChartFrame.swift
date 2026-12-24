import SwiftUI

/// Where things sit in a chart: the drawing on the left, values on the right, days below.
/// Shared by all charts, so that two of them on top of each other line up.
struct ChartFrame {
    /// Text in a drawing stops growing here; the words around it never do.
    static let largestText: CGFloat = 20

    let size: CGSize
    let count: Int
    let text: CGFloat
    let gutter: CGFloat
    let footer: CGFloat

    init(size: CGSize, count: Int, text: CGFloat, labels: [String], footer: CGFloat) {
        self.size = size
        self.count = count
        self.text = text
        gutter = Self.gutter(for: labels, text: text)
        self.footer = footer
    }

    static func gutter(for labels: [String], text: CGFloat) -> CGFloat {
        max(36 * text / 13, 12 + (labels.map { width(of: $0, text) }.max() ?? 0))
    }

    static func width(of string: String, _ size: CGFloat, weight: CGFloat = 500) -> CGFloat {
        (string as NSString).size(withAttributes: [.font: Typeface.uiFont(size, weight: weight)]).width
    }

    /// Room for half a label and half a bubble above the highest value.
    var top: CGFloat { max(8, text * 0.65) }
    var bottom: CGFloat { size.height - footer }
    var width: CGFloat { max(1, size.width - gutter) }

    /// A week has a column per day. Longer stretches run from edge to edge, with room for
    /// the first and the last block.
    var isWeek: Bool { count <= 8 }
    var column: CGFloat { isWeek ? width / CGFloat(max(count, 1)) : (width - lead - max(7, lead)) / CGFloat(max(count - 1, 1)) }
    private var lead: CGFloat { max(3, width / CGFloat(max(count, 1)) / 2) }

    func x(_ index: Int) -> CGFloat {
        isWeek ? (CGFloat(index) + 0.5) * column : lead + CGFloat(index) * column
    }

    func y(_ position: Double) -> CGFloat { bottom - CGFloat(position) * (bottom - top) }

    func index(at x: CGFloat) -> Int {
        let raw = isWeek ? (x / column).rounded(.down) : ((x - lead) / column).rounded()
        return min(max(Int(raw), 0), max(count - 1, 0))
    }
}

extension GraphicsContext {
    func bar(_ x: CGFloat, _ y: CGFloat, _ width: CGFloat, _ height: CGFloat, _ color: Color) {
        fill(Path(CGRect(x: x, y: y, width: width, height: height)), with: .color(color))
    }

    func text(
        _ string: String, _ size: CGFloat, weight: CGFloat = 500, color: Color = Palette.ink2, at point: CGPoint, anchor: UnitPoint
    ) {
        draw(Text(string).font(Typeface.fixed(size, weight: weight)).foregroundColor(color), at: point, anchor: anchor)
    }

    func bubble(at center: CGPoint, width: CGFloat = 16, height: CGFloat = 12, rim: CGFloat = 1.5) {
        let path = BubbleShape().path(in: CGRect(x: center.x - width / 2, y: center.y - height / 2, width: width, height: height))
        fill(path, with: .color(Palette.air))
        stroke(path, with: .color(Palette.rim), lineWidth: rim)
    }

    /// Your usual range across the whole width.
    func band(from low: CGFloat, to high: CGFloat, width: CGFloat) {
        bar(0, high, width, low - high, Palette.band)
        for y in [low, high] { bar(0, y - 0.5, width, 1, Palette.spiritEdge.opacity(0.75)) }
    }

    /// Labelled lines, the lowest one in ink.
    func graduate(_ frame: ChartFrame, _ scale: ChartScale, label: (Double) -> String) {
        for tick in scale.ticks {
            let y = frame.y(scale.position(tick)), isBase = tick == scale.low
            bar(0, y - (isBase ? 0.6 : 0.375), frame.width, isBase ? 1.2 : 0.75, isBase ? Palette.ink : Palette.line)
            text(label(tick), frame.text, at: CGPoint(x: frame.size.width, y: y), anchor: .trailing)
        }
        if scale.ticks.first != scale.low { bar(0, frame.bottom - 0.6, frame.width, 1.2, Palette.ink) }
    }

    /// The hairline that follows the finger.
    func hairline(at x: CGFloat, _ frame: ChartFrame) {
        bar(x - 0.5, 0, 1, frame.bottom, Palette.steel)
    }
}

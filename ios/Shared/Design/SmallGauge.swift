import SwiftUI

/// Any value against your usual range. The marks are the range, the tick is your usual,
/// the bubble is now.
struct SmallGauge: View {
    /// All 0…1 along the gauge.
    var value: CGFloat?
    var low: CGFloat = 0.28
    var high: CGFloat = 0.72
    var usual: CGFloat? = 0.5
    /// Still learning, so no range yet.
    var isOpen = false

    var body: some View {
        Canvas { ctx, size in
            let h: CGFloat = 14, y: CGFloat = 3
            func x(_ t: CGFloat) -> CGFloat { 8 + min(max(t, 0), 1) * (size.width - 16) }
            let spec = VialSpec(
                rect: CGRect(x: 0.5, y: y, width: size.width - 1, height: h), bow: 1, corner: 5,
                bubble: CGSize(width: 13, height: 9), wall: 0, mark: 1.5, isFlat: true
            )
            if isOpen {
                ctx.stroke(spec.glass(), with: .color(Palette.tick), lineWidth: 1)
            } else {
                ctx.fill(spec.glass(), with: .color(Palette.off))
                ctx.fill(Path(CGRect(x: x(low), y: y + 0.5, width: x(high) - x(low), height: h - 1)), with: .color(Palette.spirit))
                for mark in [low, high] {
                    ctx.fill(Path(CGRect(x: x(mark) - 0.75, y: y - 2.5, width: 1.5, height: h + 5)), with: .color(Palette.ink))
                }
            }
            if let usual {
                ctx.fill(Path(CGRect(x: x(usual) - 0.9, y: y + h + 2.5, width: 1.8, height: 6)), with: .color(Palette.ink))
            }
            if let value {
                let bubble = BubbleShape().path(in: CGRect(x: x(value) - 6.5, y: y + h / 2 - 4.5, width: 13, height: 9))
                ctx.fill(bubble, with: .color(Palette.air))
                ctx.stroke(bubble, with: .color(Palette.rim), lineWidth: 1.4)
            }
        }
        .frame(height: 26)
        .accessibilityHidden(true)
    }

    /// Puts a value on the gauge so that the usual range always fills the middle.
    static func position(_ value: Double, low: Double, high: Double) -> CGFloat {
        guard high > low else { return 0.5 }
        return 0.28 + CGFloat((value - low) / (high - low)) * 0.44
    }
}

/// Bubbles between two lines, one per vital. A bubble outside the band is worth a look.
struct VitalsGlyph: View {
    /// −1…1 is the usual range from bottom to top; nil when there is no value.
    let positions: [Double?]

    var body: some View {
        Canvas { ctx, size in
            let band = CGRect(x: 0, y: 6, width: size.width, height: 12)
            ctx.fill(Path(band), with: .color(Palette.band))
            for y in [band.minY, band.maxY] {
                ctx.fill(Path(CGRect(x: 0, y: y - 0.65, width: size.width, height: 1.3)), with: .color(Palette.ink))
            }
            for (i, position) in positions.enumerated() {
                guard let position else { continue }
                // Usual values stay clear of the lines, others clearly cross them.
                let offset: CGFloat = abs(position) <= 1 ? CGFloat(position) * 2.6 : (position > 0 ? 9 : -9)
                let box = CGRect(x: 7 + CGFloat(i) * 11 - 4, y: 12 - offset - 3, width: 8, height: 6)
                let bubble = BubbleShape().path(in: box)
                ctx.fill(bubble, with: .color(Palette.air))
                ctx.stroke(bubble, with: .color(Palette.rim), lineWidth: 1.3)
            }
        }
        .frame(width: CGFloat(positions.count) * 11 + 3, height: 24)
        .accessibilityHidden(true)
    }
}

/// Little drawings for the keys under charts.
enum KeyMark: View, Equatable {
    case bubble, range, typical, band, line, lines, bracket

    var body: some View {
        Canvas { ctx, size in
            let w = size.width, h = size.height, mid = h / 2
            func bar(_ x: CGFloat, _ y: CGFloat, _ bw: CGFloat, _ bh: CGFloat, _ color: Color) {
                ctx.fill(Path(CGRect(x: x, y: y, width: bw, height: bh)), with: .color(color))
            }
            switch self {
            case .bubble:
                let p = BubbleShape().path(in: CGRect(x: 1, y: mid - 5, width: 14, height: 10))
                ctx.fill(p, with: .color(Palette.air))
                ctx.stroke(p, with: .color(Palette.rim), lineWidth: 1.4)
            case .range:
                bar(3, mid - 5, w - 6, 10, Palette.spirit)
                bar(1.2, mid - 7, 1.6, 14, Palette.ink)
                bar(w - 2.8, mid - 7, 1.6, 14, Palette.ink)
            case .typical:
                var p = Path()
                p.move(to: CGPoint(x: w / 2, y: 0))
                p.addLine(to: CGPoint(x: w / 2, y: h))
                ctx.stroke(p, with: .color(Palette.ink), style: StrokeStyle(lineWidth: 1.2, dash: [1.5, 2.5]))
            case .band:
                bar(0, mid - 6, w, 12, Palette.band)
                bar(0, mid - 6, w, 1, Palette.spiritEdge)
                bar(0, mid + 5, w, 1, Palette.spiritEdge)
            case .line:
                var p = Path()
                p.move(to: CGPoint(x: 0, y: mid + 3))
                p.addLine(to: CGPoint(x: 5, y: mid - 2))
                p.addLine(to: CGPoint(x: 10, y: mid + 2))
                p.addLine(to: CGPoint(x: w, y: mid - 4))
                ctx.stroke(p, with: .color(Palette.steel), style: StrokeStyle(lineWidth: 2, lineJoin: .round))
            case .lines:
                for (x, y, l) in [(2, 3, 9), (6, 0, 11), (10, 5, 9)] as [(CGFloat, CGFloat, CGFloat)] {
                    bar(x - 0.85, mid - 7 + y, 1.7, l, Palette.steel)
                }
            case .bracket:
                var p = Path()
                p.move(to: CGPoint(x: 1, y: mid + 4))
                p.addLine(to: CGPoint(x: 1, y: mid - 3))
                p.addLine(to: CGPoint(x: w - 1, y: mid - 3))
                p.addLine(to: CGPoint(x: w - 1, y: mid + 4))
                ctx.stroke(p, with: .color(Palette.ink), lineWidth: 1.4)
            }
        }
        .frame(width: self == .typical ? 4 : (self == .lines ? 12 : 16), height: 16)
        .accessibilityHidden(true)
    }
}

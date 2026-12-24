import SwiftUI

/// Load is not placed in a straight line. The scale is bent so that a typical day always
/// sits in the middle; the bubble, both marks and every graduation use this one function.
struct BalanceScale: Equatable {
    var typical: Double

    private var gamma: Double { log(0.5) / log(min(max(typical, 20), 60) / 100) }

    /// 0…1 from the left stop to the right stop.
    func position(_ load: Double) -> Double { pow(min(max(load, 0), 100) / 100, gamma) }

    /// The load at a place on the scale, for a finger that moves the bubble.
    func load(at position: Double) -> Double { 100 * pow(min(max(position, 0), 1), 1 / gamma) }
}

/// What the vial shows.
struct VialReading: Equatable {
    var load: Double?
    var low: Double
    var high: Double
    var typical: Double
    var state: State

    enum State: Equatable {
        case known
        /// Still learning: dashed marks.
        case learning
        /// No night, so no range. Never a guess.
        case unknown
    }

    static let empty = VialReading(load: nil, low: 0, high: 0, typical: 40, state: .unknown)
}

/// Measures of the vial at one size. Only the width stretches.
struct VialSpec: Equatable {
    /// The vial inside its frame.
    var rect: CGRect
    var bow: CGFloat
    var corner: CGFloat
    var bubble: CGSize
    var wall: CGFloat
    var mark: CGFloat
    /// Small flat drawing for rows and tables.
    var isFlat = false

    static func hero(_ width: CGFloat) -> VialSpec {
        // On wide screens the vial stops growing and stays in the middle.
        let w = min(width - 24, 460)
        return VialSpec(rect: CGRect(x: (width - w) / 2, y: 50, width: w, height: 72), bow: 5, corner: 13,
                        bubble: CGSize(width: 42, height: 29), wall: 4, mark: 2.4)
    }

    static func medium(_ width: CGFloat) -> VialSpec {
        VialSpec(rect: CGRect(x: 3, y: 5, width: width - 6, height: 42), bow: 3, corner: 9,
                 bubble: CGSize(width: 32, height: 20), wall: 2.5, mark: 2)
    }

    static func small(_ width: CGFloat) -> VialSpec {
        VialSpec(rect: CGRect(x: 2, y: 4, width: width - 4, height: 45), bow: 2.6, corner: 9,
                 bubble: CGSize(width: 17, height: 14), wall: 2, mark: 1.8)
    }

    static func row(_ width: CGFloat) -> VialSpec {
        VialSpec(rect: CGRect(x: 1, y: 3, width: width - 2, height: 16), bow: 1, corner: 5,
                 bubble: CGSize(width: 12, height: 9), wall: 0, mark: 1.6, isFlat: true)
    }

    /// A bubble at 0 or 100 rests just inside the glass.
    func x(_ position: Double) -> CGFloat {
        let inset = bubble.width / 2 + (isFlat ? 2 : 5)
        return rect.minX + inset + position * (rect.width - 2 * inset)
    }

    var bubbleY: CGFloat { rect.minY + rect.height * 0.46 }

    /// A barrel with square shoulders.
    func glass(outset o: CGFloat = 0) -> Path {
        let r = rect.insetBy(dx: -o * 0.6, dy: -o), c = corner + o * 0.6
        let top = r.minY + bow, bottom = r.maxY - bow
        var p = Path()
        p.move(to: CGPoint(x: r.minX + c, y: top))
        p.addQuadCurve(to: CGPoint(x: r.maxX - c, y: top), control: CGPoint(x: r.midX, y: top - 2 * bow))
        p.addQuadCurve(to: CGPoint(x: r.maxX, y: top + c), control: CGPoint(x: r.maxX, y: top))
        p.addLine(to: CGPoint(x: r.maxX, y: bottom - c))
        p.addQuadCurve(to: CGPoint(x: r.maxX - c, y: bottom), control: CGPoint(x: r.maxX, y: bottom))
        p.addQuadCurve(to: CGPoint(x: r.minX + c, y: bottom), control: CGPoint(x: r.midX, y: bottom + 2 * bow))
        p.addQuadCurve(to: CGPoint(x: r.minX, y: bottom - c), control: CGPoint(x: r.minX, y: bottom))
        p.addLine(to: CGPoint(x: r.minX, y: top + c))
        p.addQuadCurve(to: CGPoint(x: r.minX + c, y: top), control: CGPoint(x: r.minX, y: top))
        p.closeSubpath()
        return p
    }

    /// How far the marks reach over the glass.
    var overhang: CGFloat { isFlat ? 2.5 : wall + 1 }
    /// Marks lie on a round tube, so they bow outwards.
    var markBow: CGFloat { isFlat ? 0 : rect.height * 0.05 }

    func markPath(at x: CGFloat, outwards side: CGFloat) -> Path {
        let top = rect.minY - overhang, bottom = rect.maxY + overhang
        var p = Path()
        p.move(to: CGPoint(x: x, y: top))
        p.addQuadCurve(to: CGPoint(x: x, y: bottom), control: CGPoint(x: x + side * markBow * 2, y: (top + bottom) / 2))
        return p
    }

    /// Everything on the outer side of a mark.
    func outside(of x: CGFloat, side: CGFloat) -> Path {
        var p = markPath(at: x, outwards: side)
        let edge = side < 0 ? rect.minX - 6 : rect.maxX + 6
        p.addLine(to: CGPoint(x: edge, y: rect.maxY + overhang))
        p.addLine(to: CGPoint(x: edge, y: rect.minY - overhang))
        p.closeSubpath()
        return p
    }
}

/// A squeezed circle, like an air bubble in a tube. Not a pill.
struct BubbleShape: Shape {
    func path(in r: CGRect) -> Path {
        let a = r.width / 2, b = r.height / 2, k = 0.6 * a, m = 0.8 * b
        func pt(_ x: CGFloat, _ y: CGFloat) -> CGPoint { CGPoint(x: r.midX + x, y: r.midY + y) }
        var p = Path()
        p.move(to: pt(-a, 0))
        p.addCurve(to: pt(0, -b), control1: pt(-a, -m), control2: pt(-k, -b))
        p.addCurve(to: pt(a, 0), control1: pt(k, -b), control2: pt(a, -m))
        p.addCurve(to: pt(0, b), control1: pt(a, m), control2: pt(k, b))
        p.addCurve(to: pt(-a, 0), control1: pt(-k, b), control2: pt(-a, m))
        p.closeSubpath()
        return p
    }
}

extension VialReading {
    /// The words under the vial, for people who switched scores off.
    var loadWord: String {
        let position = BalanceScale(typical: typical).position(load ?? 0)
        return position < 0.35 ? "Light" : (position < 0.65 ? "Typical" : "Hard")
    }
}

import SwiftUI

/// Line icons cut like the lettering: even strokes, round ends.
struct IconShape: Shape {
    enum Kind { case today, trends, body, settings, down, right, back, close, check, ask, plus, share, heart }

    let kind: Kind

    /// Size of the drawing in points.
    var box: CGSize {
        switch kind {
        case .today, .trends, .body: return CGSize(width: 26, height: 24)
        case .settings, .close, .check, .ask, .plus, .share, .heart: return CGSize(width: 24, height: 24)
        case .down: return CGSize(width: 12, height: 8)
        case .right: return CGSize(width: 9, height: 15)
        case .back: return CGSize(width: 12, height: 19)
        }
    }

    var lineWidth: CGFloat {
        switch kind {
        case .back: return 2
        case .down, .right, .trends, .close, .check, .plus: return 1.8
        default: return 1.7
        }
    }

    func path(in rect: CGRect) -> Path {
        var p = Path()
        func pt(_ x: CGFloat, _ y: CGFloat) -> CGPoint { CGPoint(x: x, y: y) }
        func lines(_ points: [(CGFloat, CGFloat)]) { p.addLines(points.map { pt($0.0, $0.1) }) }
        func circle(_ x: CGFloat, _ y: CGFloat, _ r: CGFloat) { p.addEllipse(in: CGRect(x: x - r, y: y - r, width: 2 * r, height: 2 * r)) }
        switch kind {
        case .today:
            p.move(to: pt(4, 6.6))
            p.addQuadCurve(to: pt(22, 6.6), control: pt(13, 4.6))
            p.addQuadCurve(to: pt(24, 8.5), control: pt(24, 6.8))
            p.addLine(to: pt(24, 15.5))
            p.addQuadCurve(to: pt(22, 17.4), control: pt(24, 17.2))
            p.addQuadCurve(to: pt(4, 17.4), control: pt(13, 19.4))
            p.addQuadCurve(to: pt(2, 15.5), control: pt(2, 17.2))
            p.addLine(to: pt(2, 8.5))
            p.addQuadCurve(to: pt(4, 6.6), control: pt(2, 6.8))
            p.closeSubpath()
            lines([(9, 3.5), (9, 20.5)])
            lines([(17, 3.5), (17, 20.5)])
            p.addEllipse(in: CGRect(x: 11.8, y: 11, width: 2.4, height: 2))
        case .trends:
            for (x, y) in [(3, 16), (8, 13), (13, 15), (18, 10), (23, 5)] as [(CGFloat, CGFloat)] { lines([(x, 20), (x, y)]) }
        case .body:
            circle(13, 7, 3.8)
            p.move(to: pt(4.5, 20.5))
            p.addCurve(to: pt(13, 13.5), control1: pt(5.1, 15.9), control2: pt(8.5, 13.5))
            p.addCurve(to: pt(21.5, 20.5), control1: pt(17.5, 13.5), control2: pt(20.9, 15.9))
        case .settings:
            lines([(3, 7), (12, 7)])
            lines([(18, 7), (21, 7)])
            lines([(3, 17), (6, 17)])
            lines([(12, 17), (21, 17)])
            circle(15, 7, 2.6)
            circle(9, 17, 2.6)
        case .down: lines([(2, 2), (6, 6), (10, 2)])
        case .right: lines([(1.5, 1.5), (7.5, 7.5), (1.5, 13.5)])
        case .back: lines([(10, 2), (2.5, 9.5), (10, 17)])
        case .close:
            lines([(6, 6), (18, 18)])
            lines([(18, 6), (6, 18)])
        case .check: lines([(5, 12.5), (10, 17.5), (19.5, 7)])
        case .plus:
            lines([(12, 5), (12, 19)])
            lines([(5, 12), (19, 12)])
        case .ask:
            p.move(to: pt(5, 4.5))
            p.addLine(to: pt(19, 4.5))
            p.addQuadCurve(to: pt(21, 6.5), control: pt(21, 4.5))
            p.addLine(to: pt(21, 14.5))
            p.addQuadCurve(to: pt(19, 16.5), control: pt(21, 16.5))
            p.addLine(to: pt(11.5, 16.5))
            p.addLine(to: pt(7, 20.5))
            p.addLine(to: pt(7, 16.5))
            p.addLine(to: pt(5, 16.5))
            p.addQuadCurve(to: pt(3, 14.5), control: pt(3, 16.5))
            p.addLine(to: pt(3, 6.5))
            p.addQuadCurve(to: pt(5, 4.5), control: pt(3, 4.5))
            p.closeSubpath()
        case .share:
            lines([(12, 14.5), (12, 3.5)])
            lines([(8, 7), (12, 3.2), (16, 7)])
            lines([(8, 10.5), (5, 10.5), (5, 20.5), (19, 20.5), (19, 10.5), (16, 10.5)])
        case .heart:
            p.move(to: pt(12, 20))
            p.addCurve(to: pt(3, 9.3), control1: pt(7.4, 16.6), control2: pt(3, 13.2))
            p.addCurve(to: pt(12, 7.6), control1: pt(3, 3.9), control2: pt(9.6, 3))
            p.addCurve(to: pt(21, 9.3), control1: pt(14.4, 3), control2: pt(21, 3.9))
            p.addCurve(to: pt(12, 20), control1: pt(21, 13.2), control2: pt(16.6, 16.6))
            p.closeSubpath()
        }
        return p.applying(
            CGAffineTransform(scaleX: rect.width / box.width, y: rect.height / box.height)
                .concatenating(CGAffineTransform(translationX: rect.minX, y: rect.minY))
        )
    }
}

/// An icon at its own size. Colour comes from `foregroundStyle`.
struct Icon: View {
    let shape: IconShape
    var scale: CGFloat = 1

    init(_ kind: IconShape.Kind, scale: CGFloat = 1) {
        shape = IconShape(kind: kind)
        self.scale = scale
    }

    var body: some View {
        shape
            .stroke(style: StrokeStyle(lineWidth: shape.lineWidth * scale, lineCap: .round, lineJoin: .round))
            .frame(width: shape.box.width * scale, height: shape.box.height * scale)
            .accessibilityHidden(true)
    }
}

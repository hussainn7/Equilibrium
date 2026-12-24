import SwiftUI

/// Where the moving parts of the vial are at one moment.
struct VialFrame: Equatable {
    var low: CGFloat
    var high: CGFloat
    var bubble: CGFloat
    /// The light under the bubble trails it a little.
    var light: CGFloat
    /// 0…0.2, how far the bubble is stretched by its speed.
    var stretch: CGFloat = 0
}

/// Draws the vial itself: glass, liquid, marks and bubble. Used by the app and the widgets.
struct VialDrawing {
    let spec: VialSpec
    let reading: VialReading

    func frame(_ scale: BalanceScale) -> VialFrame {
        var low = spec.x(scale.position(reading.low)), high = spec.x(scale.position(reading.high))
        // Marks that nearly touch are drawn apart; the label keeps the true numbers.
        let least: CGFloat = spec.isFlat ? 8 : 14
        if high - low < least { (low, high) = ((low + high - least) / 2, (low + high + least) / 2) }
        let bubble = spec.x(scale.position(reading.load ?? 0))
        return VialFrame(low: low, high: high, bubble: bubble, light: bubble)
    }

    /// - Parameter shine: how far the reflection has moved; nil leaves it out.
    func draw(_ f: VialFrame, in ctx: GraphicsContext, shine: CGFloat? = 0) {
        let r = spec.rect, glass = spec.glass(), known = reading.state != .unknown
        let hasBubble = known && reading.load != nil
        let soft = r.height * 0.03

        if !spec.isFlat {
            var shadow = ctx
            shadow.addFilter(.blur(radius: r.height * 0.07))
            shadow.fill(ellipse(r.midX, r.maxY + spec.wall - 1, r.width * 0.485, r.height * 0.09), with: .color(Palette.contact))
            let wall = spec.glass(outset: spec.wall)
            ctx.fill(wall, with: .color(Palette.glass))
            ctx.stroke(wall, with: .color(Palette.glassLine), lineWidth: 0.75)
        }

        guard known else {
            ctx.fill(glass, with: .color(Palette.emptyGlass))
            ctx.stroke(glass, with: .color(Palette.glassLine), lineWidth: 1)
            if !spec.isFlat, let shine { drawShine(ctx, shine) }
            return
        }

        var inside = ctx
        inside.clip(to: glass)
        inside.fill(glass, with: .linearGradient(
            Gradient(stops: Palette.liquid), startPoint: CGPoint(x: 0, y: r.minY), endPoint: CGPoint(x: 0, y: r.maxY)
        ))
        inside.fill(spec.outside(of: f.low, side: -1), with: .color(Palette.veil))
        inside.fill(spec.outside(of: f.high, side: 1), with: .color(Palette.veil))

        if !spec.isFlat {
            let clear = Palette.endShade.opacity(0)
            inside.fill(Path(r.insetBy(dx: 0, dy: -4)), with: .linearGradient(
                Gradient(stops: [
                    .init(color: Palette.endShade, location: 0), .init(color: clear, location: 0.05),
                    .init(color: clear, location: 0.95), .init(color: Palette.endShade, location: 1),
                ]),
                startPoint: CGPoint(x: r.minX, y: 0), endPoint: CGPoint(x: r.maxX, y: 0)
            ))
            var glow = inside
            glow.addFilter(.blur(radius: soft))
            glow.fill(ellipse(r.midX, r.minY + r.height * 0.83, r.width * 0.47, r.height * 0.03), with: .color(Palette.caustic))
            if hasBubble {
                glow.fill(ellipse(f.light, spec.bubbleY + r.height * 0.36, spec.bubble.width * 0.46, r.height * 0.075), with: .color(Palette.caustic))
                glow.fill(ellipse(
                    f.bubble, spec.bubbleY + spec.bubble.height * 0.18,
                    spec.bubble.width * 0.56 * (1 + f.stretch), spec.bubble.height * 0.52
                ), with: .color(Palette.bubbleShade))
            }
        }

        if hasBubble { drawBubble(ctx, f) }

        let dashes: [CGFloat] = reading.state == .learning ? [spec.isFlat ? 2.5 : 5, spec.isFlat ? 2 : 4] : []
        let style = StrokeStyle(lineWidth: spec.mark, dash: dashes)
        let color = spec.isFlat ? Palette.ink : Palette.mark
        ctx.stroke(spec.markPath(at: f.low, outwards: -1), with: .color(color), style: style)
        ctx.stroke(spec.markPath(at: f.high, outwards: 1), with: .color(color), style: style)

        if !spec.isFlat, let shine { drawShine(ctx, shine) }
    }

    private func drawBubble(_ ctx: GraphicsContext, _ f: VialFrame) {
        let w = spec.bubble.width * (1 + f.stretch), h = spec.bubble.height * (1 - f.stretch * 0.45)
        let box = CGRect(x: f.bubble - w / 2, y: spec.bubbleY - h / 2, width: w, height: h)
        let shape = BubbleShape().path(in: box)
        if spec.isFlat {
            ctx.fill(shape, with: .color(Palette.air))
            ctx.stroke(shape, with: .color(Palette.rim), lineWidth: 1.4)
            return
        }
        let top = CGPoint(x: 0, y: box.minY), bottom = CGPoint(x: 0, y: box.maxY)
        let line = min(max(spec.bubble.height * 0.05, 1.2), 1.6)
        ctx.fill(shape, with: .linearGradient(
            Gradient(stops: [
                .init(color: Palette.airTop, location: 0), .init(color: Palette.airMiddle, location: 0.55),
                .init(color: Palette.airBottom, location: 1),
            ]), startPoint: top, endPoint: bottom
        ))
        ctx.stroke(shape, with: .linearGradient(
            Gradient(colors: [Palette.rim, Palette.rim.opacity(0.62)]), startPoint: top, endPoint: bottom
        ), lineWidth: line)

        // Light caught on the lower wall, and one small reflection.
        let a = w / 2, b = h / 2
        func pt(_ x: CGFloat, _ y: CGFloat) -> CGPoint { CGPoint(x: box.midX + x * a, y: box.midY + y * b) }
        var lower = Path()
        lower.move(to: pt(-0.86, 0.16))
        lower.addCurve(to: pt(0, 0.86), control1: pt(-0.84, 0.62), control2: pt(-0.5, 0.86))
        lower.addCurve(to: pt(0.86, 0.16), control1: pt(0.5, 0.86), control2: pt(0.84, 0.62))
        ctx.stroke(lower, with: .color(.white), style: StrokeStyle(lineWidth: line * 0.9, lineCap: .round))
        var spark = Path()
        spark.move(to: pt(-0.66, -0.30))
        spark.addQuadCurve(to: pt(-0.22, -0.64), control: pt(-0.60, -0.60))
        ctx.stroke(spark, with: .color(.white), style: StrokeStyle(lineWidth: b * 0.15, lineCap: .round))
    }

    /// One thin reflection along the glass. The only part that answers to tilting the phone.
    func drawShine(_ ctx: GraphicsContext, _ offset: CGFloat) {
        let r = spec.rect, y = r.minY + r.height * 0.12
        var p = Path()
        p.move(to: CGPoint(x: r.minX + spec.corner, y: y + spec.bow * 0.6))
        p.addQuadCurve(to: CGPoint(x: r.maxX - spec.corner, y: y + spec.bow * 0.6), control: CGPoint(x: r.midX, y: y - spec.bow * 1.2))
        func stop(_ alpha: Double, _ at: CGFloat) -> Gradient.Stop { .init(color: Palette.shine.opacity(alpha), location: at) }
        ctx.stroke(p, with: .linearGradient(
            Gradient(stops: [stop(0, 0), stop(1, 0.08), stop(0.75, 0.55), stop(0.25, 0.64), stop(0.9, 0.72), stop(0, 0.95), stop(0, 1)]),
            startPoint: CGPoint(x: r.minX + offset, y: 0), endPoint: CGPoint(x: r.maxX + offset, y: 0)
        ), style: StrokeStyle(lineWidth: r.height * 0.032, lineCap: .round))
    }

    private func ellipse(_ x: CGFloat, _ y: CGFloat, _ rx: CGFloat, _ ry: CGFloat) -> Path {
        Path(ellipseIn: CGRect(x: x - rx, y: y - ry, width: 2 * rx, height: 2 * ry))
    }
}

/// The groove the vial lies in. The only depth in the app.
struct Groove: View {
    var body: some View {
        LinearGradient(colors: [Palette.recess, Palette.recess2], startPoint: .top, endPoint: .bottom)
            .overlay(alignment: .top) {
                LinearGradient(colors: [Palette.shade.opacity(0.26), Palette.shade.opacity(0)], startPoint: .top, endPoint: .bottom)
                    .frame(height: 7)
            }
            .overlay(alignment: .top) { Palette.shade.opacity(0.42).frame(height: 1) }
            .overlay(alignment: .bottom) { Palette.lineHighlight.frame(height: 1).offset(y: 1) }
    }
}

/// A still vial in one of the smaller sizes: widgets, day rows, details.
struct StaticVial: View {
    enum Size { case medium, small, row }

    let reading: VialReading
    let size: Size
    /// Graduations below the glass.
    var showsScale = true

    private var height: CGFloat {
        switch size {
        case .medium: return showsScale ? 60 : 53
        case .small: return showsScale ? 60 : 54
        case .row: return 22
        }
    }

    var body: some View {
        Canvas { ctx, canvas in
            let spec: VialSpec
            switch size {
            case .medium: spec = .medium(canvas.width)
            case .small: spec = .small(canvas.width)
            case .row: spec = .row(canvas.width)
            }
            let scale = BalanceScale(typical: reading.typical)
            let drawing = VialDrawing(spec: spec, reading: reading)
            if showsScale, size != .row {
                Graduations.draw(ctx, spec: spec, scale: scale, y: spec.rect.maxY + spec.wall + 3.5, step: size == .small ? 10 : 5)
            }
            drawing.draw(drawing.frame(scale), in: ctx)
        }
        .frame(height: height)
        .accessibilityHidden(true)
    }
}

enum Graduations {
    /// - Parameter step: distance between lines; every tenth unit is longer.
    static func draw(_ ctx: GraphicsContext, spec: VialSpec, scale: BalanceScale, y: CGFloat, step: Int, hero: Bool = false) {
        for load in stride(from: 0, through: 100, by: step) {
            let isMajor = load % 10 == 0, x = spec.x(scale.position(Double(load)))
            let length: CGFloat = hero ? (isMajor ? 9 : 5) : (isMajor ? 4.5 : 3)
            line(ctx, x, y, length, isMajor ? 1.25 : 0.9, Palette.tick.opacity(isMajor ? 1 : 0.75))
        }
        line(ctx, spec.x(scale.position(scale.typical)), y, hero ? 16 : 7.5, hero ? 2.4 : 2, Palette.ink)
    }

    private static func line(_ ctx: GraphicsContext, _ x: CGFloat, _ y: CGFloat, _ length: CGFloat, _ width: CGFloat, _ color: Color) {
        ctx.fill(Path(CGRect(x: x - width / 2, y: y, width: width, height: length)), with: .color(color))
    }
}

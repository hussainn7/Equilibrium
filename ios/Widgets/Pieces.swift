import SwiftUI
import WidgetKit

/// The groove from edge to edge with the vial in it, as on Today.
struct WidgetVial: View {
    let reading: Reading
    let size: StaticVial.Size

    @Environment(\.widgetRenderingMode) private var mode
    @Environment(\.showsWidgetContainerBackground) private var hasBackground

    private var isSmall: Bool { size == .small }

    var body: some View {
        if mode == .fullColor {
            StaticVial(reading: reading.vial, size: size)
                .opacity(reading.isStale ? 0.6 : 1)
                .padding(.horizontal, isSmall ? 8 : 16)
                .background(alignment: .top) {
                    if hasBackground { Groove().frame(height: isSmall ? 54 : 53) }
                }
        } else {
            // Tinted and clear home screens keep only shapes, so draw only shapes.
            LineVial(reading: reading.vial)
                .frame(height: 30)
                .padding(.horizontal, 16)
                .padding(.vertical, 12)
        }
    }
}

/// The vial in one colour: outline, lit range, two marks, solid bubble. For the Lock Screen
/// and for tinted widgets.
struct LineVial: View {
    let reading: VialReading

    var body: some View {
        Canvas { ctx, size in
            let h = size.height - 6
            let spec = VialSpec(
                rect: CGRect(x: 1, y: 3, width: size.width - 2, height: h), bow: 1.5, corner: 5,
                bubble: CGSize(width: h * 0.82, height: h * 0.58), wall: 0, mark: 2, isFlat: true
            )
            let glass = spec.glass()
            ctx.fill(glass, with: .color(.primary.opacity(0.18)))
            ctx.stroke(glass, with: .color(.primary.opacity(0.9)), lineWidth: 1.3)
            guard reading.state != .unknown else { return }

            let f = VialDrawing(spec: spec, reading: reading).frame(BalanceScale(typical: reading.typical))
            ctx.fill(Path(CGRect(x: f.low, y: 3, width: f.high - f.low, height: h)), with: .color(.primary.opacity(0.4)))
            let dash: [CGFloat] = reading.state == .learning ? [3, 2] : []
            for x in [f.low, f.high] {
                var mark = Path()
                mark.move(to: CGPoint(x: x, y: 0))
                mark.addLine(to: CGPoint(x: x, y: size.height))
                ctx.stroke(mark, with: .color(.primary), style: StrokeStyle(lineWidth: 2, dash: dash))
            }
            guard reading.load != nil else { return }
            let bubble = CGRect(
                x: f.bubble - spec.bubble.width / 2, y: size.height / 2 - spec.bubble.height / 2,
                width: spec.bubble.width, height: spec.bubble.height
            )
            // A thin gap keeps the bubble apart from the marks and the lit range.
            ctx.blendMode = .destinationOut
            ctx.fill(BubbleShape().path(in: bubble.insetBy(dx: -1.5, dy: -1.5)), with: .color(.black))
            ctx.blendMode = .normal
            ctx.fill(BubbleShape().path(in: bubble), with: .color(.primary))
        }
        .widgetAccentable()
        .accessibilityHidden(true)
    }
}

/// Fixed sizes: a widget cannot grow, so its text only gets smaller to fit.
extension Text {
    func widget(_ size: CGFloat, _ weight: CGFloat = 500, _ color: Color = Palette.ink) -> some View {
        font(Typeface.fixed(size, weight: weight)).foregroundStyle(color).lineLimit(1).minimumScaleFactor(0.7)
    }
}

/// "7 h 40" at a fixed size.
func durationText(_ minutes: Double, size: CGFloat, weight: CGFloat) -> Text {
    let total = Int(minutes.rounded()), figures = Typeface.fixed(size, weight: weight), unit = Typeface.fixed(size * 0.6, weight: weight)
    if total < 60 { return Text("\(total)").font(figures) + Text(" min").font(unit) }
    return Text("\(total / 60)").font(figures) + Text(" h ").font(unit) + Text(String(format: "%02d", total % 60)).font(figures)
}

extension View {
    /// The enamel housing, lit from the top.
    func housing() -> some View {
        containerBackground(for: .widget) {
            LinearGradient(colors: [Palette.lit, Palette.enamel], startPoint: .top, endPoint: .bottom)
        }
    }
}

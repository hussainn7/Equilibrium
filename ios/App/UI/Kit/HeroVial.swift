import CoreMotion
import SwiftUI

/// The vial on Today and on the Balance screen: range label, groove, vial, graduations and
/// the words under them.
struct HeroVial: View {
    let reading: VialReading
    /// The day shown. A new result for it lets the bubble travel once.
    let day: String
    var isToday = true
    /// Data is hours old: the vial steps back and the header says from when it is.
    var isStale = false
    /// Off for people who chose words instead of scores.
    var showsNumbers = true
    /// The word under the bubble. It says "Now", or something else in the introduction.
    var bubbleWord: String?
    /// Set only in the introduction, where the bubble can be played with. Everywhere else it is data.
    var onDrag: ((Double) -> Void)?

    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @ScaledMetric(relativeTo: .subheadline) private var labelSize = 15.0
    @ScaledMetric(relativeTo: .footnote) private var axisSize = 13.0
    @State private var settle: Settle?
    @State private var tilt = Tilt()
    /// Where the bubble was when the finger came down, 0…1 on the scale.
    @State private var grip: Double?

    // Text in the drawing stops growing at 1.4×; the verdict above it never does.
    private var label: CGFloat { min(labelSize, 21) }
    private var axis: CGFloat { min(axisSize, 18) }
    private var top: CGFloat { (label - 15) * 1.2 }
    private var height: CGFloat { 180 + top + (axis - 13) * 1.4 }

    private var scale: BalanceScale { BalanceScale(typical: reading.typical) }

    var body: some View {
        if onDrag == nil {
            vial
        } else {
            vial
                .overlay { GeometryReader { box in SidewaysPan { drag($0, width: box.size.width) } } }
                .accessibilityAdjustableAction { direction in
                    let step = direction == .increment ? 10.0 : -10
                    onDrag?(min(max((reading.load ?? 0) + step, 0), 100))
                }
        }
    }

    private var vial: some View {
        ZStack(alignment: .top) {
            Groove().frame(height: 100).padding(.top, 36 + top)
            TimelineView(.animation(paused: settle == nil)) { time in
                Canvas { ctx, size in
                    ctx.translateBy(x: 0, y: top)
                    let spec = VialSpec.hero(size.width)
                    draw(ctx, spec, size, frame(spec, at: time.date))
                }
            }
            .id(reduceMotion ? "\(reading)" : day)
            .transition(.opacity)
            shine
        }
        .frame(height: height)
        .animation(reduceMotion ? .easeInOut(duration: 0.2) : nil, value: reading)
        .task(id: "\(day) \(reading)") { await play() }
        .onAppear { if !reduceMotion { tilt.start() } }
        .onDisappear { tilt.stop() }
        .accessibilityElement()
        .accessibilityLabel("Balance")
        .accessibilityValue(reading.spoken(isToday: isToday, showsNumbers: showsNumbers))
    }

    private var shine: some View {
        Canvas { ctx, size in
            ctx.translateBy(x: 0, y: top)
            VialDrawing(spec: .hero(size.width), reading: reading).drawShine(ctx, tilt.offset)
        }
        .opacity(isStale ? 0.6 : 1)
        .allowsHitTesting(false)
    }

    // MARK: Drawing

    private func draw(_ ctx: GraphicsContext, _ spec: VialSpec, _ size: CGSize, _ f: VialFrame) {
        let drawing = VialDrawing(spec: spec, reading: reading), grooveBottom: CGFloat = 136
        Graduations.draw(ctx, spec: spec, scale: scale, y: grooveBottom + 5, step: 2, hero: true)

        var vial = ctx
        if isStale { vial.opacity = 0.6 }
        vial.drawLayer { drawing.draw(f, in: $0, shine: nil) }

        drawRange(ctx, spec, size, f)
        drawWords(ctx, spec, size, f, y: grooveBottom + 32)
    }

    private func drawRange(_ ctx: GraphicsContext, _ spec: VialSpec, _ size: CGSize, _ f: VialFrame) {
        let words: String
        switch reading.state {
        case .unknown: words = isToday ? "No range today" : "No range that day"
        case .learning: words = "First estimate"
        case .known: words = isToday ? "Today’s range" : "That day’s range"
        }
        var text = Text(words).font(Typeface.fixed(label)).foregroundColor(Palette.ink2)
        if reading.state != .unknown, showsNumbers {
            text = text + Text(" \(Int(reading.low.rounded()))–\(Int(reading.high.rounded()))")
                .font(Typeface.fixed(label, weight: 650)).foregroundColor(Palette.ink)
        }
        let resolved = ctx.resolve(text), width = resolved.measure(in: size).width
        let middle = reading.state == .unknown ? spec.x(scale.position(reading.typical)) : (f.low + f.high) / 2
        let x = min(max(middle, 20 + width / 2), size.width - 20 - width / 2)
        ctx.draw(resolved, at: CGPoint(x: x, y: 20), anchor: .bottom)

        guard reading.state != .unknown else { return }
        var bracket = Path()
        bracket.move(to: CGPoint(x: f.low, y: spec.rect.minY - spec.wall))
        bracket.addLine(to: CGPoint(x: f.low, y: 25))
        bracket.addLine(to: CGPoint(x: f.high, y: 25))
        bracket.addLine(to: CGPoint(x: f.high, y: spec.rect.minY - spec.wall))
        ctx.stroke(bracket, with: .color(Palette.ink), lineWidth: 1.4)
    }

    private func drawWords(_ ctx: GraphicsContext, _ spec: VialSpec, _ size: CGSize, _ f: VialFrame, y: CGFloat) {
        func word(_ s: String, _ color: Color, _ weight: CGFloat = 500) -> (GraphicsContext.ResolvedText, CGFloat) {
            let t = ctx.resolve(Text(s).font(Typeface.fixed(axis, weight: weight)).foregroundColor(color))
            return (t, t.measure(in: size).width)
        }
        let hasNow = reading.state != .unknown && reading.load != nil
        let left = spec.rect.minX + 12, right = spec.rect.maxX - 12, middleY = y + 2
        let (typical, typicalWidth) = word("Typical day", Palette.ink2)
        let (light, lightWidth) = word("Light", Palette.ink2)
        let (hard, hardWidth) = word("Hard", Palette.ink2)
        let (now, nowWidth) = word(bubbleWord ?? (isToday ? "Now" : "Load"), Palette.steel, 650)

        // Now comes first, then Typical day, then Light and Hard.
        var typicalX = spec.x(scale.position(scale.typical))
        if hasNow, abs(f.bubble - typicalX) < (nowWidth + typicalWidth) / 2 + 14 {
            typicalX = f.bubble > typicalX
                ? min(typicalX, f.bubble - nowWidth / 2 - 12 - typicalWidth / 2)
                : max(typicalX, f.bubble + nowWidth / 2 + 12 + typicalWidth / 2)
        }
        let nowX = min(max(f.bubble, left + nowWidth / 2 - 8), right - nowWidth / 2 + 8)
        var taken = [(typicalX - typicalWidth / 2, typicalX + typicalWidth / 2)]
        if hasNow { taken.append((nowX - nowWidth / 2, nowX + nowWidth / 2)) }
        func isFree(_ a: CGFloat, _ b: CGFloat) -> Bool { taken.allSatisfy { b + 10 < $0.0 || a - 10 > $0.1 } }

        ctx.draw(typical, at: CGPoint(x: typicalX, y: middleY), anchor: .center)
        if isFree(left, left + lightWidth) { ctx.draw(light, at: CGPoint(x: left, y: middleY), anchor: .leading) }
        if isFree(right - hardWidth, right) { ctx.draw(hard, at: CGPoint(x: right, y: middleY), anchor: .trailing) }

        guard hasNow else { return }
        var pointer = Path()
        pointer.addLines([CGPoint(x: f.bubble, y: 137), CGPoint(x: f.bubble + 5.5, y: 147), CGPoint(x: f.bubble - 5.5, y: 147)])
        pointer.closeSubpath()
        ctx.fill(pointer, with: .color(Palette.steel))
        ctx.draw(now, at: CGPoint(x: nowX, y: middleY), anchor: .center)
    }

    // MARK: Motion

    /// The bubble goes along with the finger, without the travel of a new result.
    private func drag(_ phase: SidewaysPan.Phase, width: CGFloat) {
        guard case .moved(let by) = phase else { return grip = nil }
        let spec = VialSpec.hero(width), start = grip ?? scale.position(reading.load ?? 0)
        grip = start
        var moved = reading
        moved.load = scale.load(at: start + by / (spec.x(1) - spec.x(0)))
        settle = nil
        Settle.last = (day, moved)
        if let load = moved.load { onDrag?(load) }
    }

    private func frame(_ spec: VialSpec, at date: Date) -> VialFrame {
        let target = VialDrawing(spec: spec, reading: reading).frame(scale)
        guard let settle, settle.day == day, settle.reading == reading else {
            // Between a new result and the start of its travel, stay where the last one was.
            return target
        }
        return settle.frame(at: date.timeIntervalSince(settle.start), target: target) { spec.x($0) }
    }

    /// Once per new result. Not on every visit, not while scrolling.
    private func play() async {
        guard reading.state != .unknown else { return }
        let last = Settle.last
        guard last?.day != day || last?.reading != reading else { return }
        Settle.last = (day, reading)
        guard !reduceMotion else { return }

        let typical = scale.position(scale.typical)
        let previous = last?.day == day && last?.reading.typical == reading.typical ? last?.reading : nil
        settle = Settle(
            day: day, reading: reading, start: .now,
            low: previous.map { scale.position($0.low) } ?? typical,
            high: previous.map { scale.position($0.high) } ?? typical,
            bubble: scale.position(previous?.load ?? 0)
        )
        try? await Task.sleep(for: .milliseconds(450))
        if !Task.isCancelled, reading.load != nil, isToday {
            UIImpactFeedbackGenerator(style: .soft).impactOccurred(intensity: 0.6)
        }
        try? await Task.sleep(for: .milliseconds(550))
        if settle?.reading == reading { settle = nil }
    }
}

/// The marks open from a typical day to the range while the bubble travels to its place.
private struct Settle {
    /// What the vial showed last, so that coming back to the screen moves nothing.
    @MainActor static var last: (day: String, reading: VialReading)?

    let day: String
    let reading: VialReading
    let start: Date
    // Where everything comes from, 0…1 on the scale.
    let low: Double
    let high: Double
    let bubble: Double

    func frame(at t: Double, target: VialFrame, x: (Double) -> CGFloat) -> VialFrame {
        guard t < 0.95 else { return target }
        let open = Self.ease(t / 0.42), from = x(bubble), way = target.bubble - from
        let speed = (Self.spring(t - 0.13) - Self.spring(t - 0.15)) / 0.02
        return VialFrame(
            low: x(low) + (target.low - x(low)) * open,
            high: x(high) + (target.high - x(high)) * open,
            bubble: from + way * Self.spring(t - 0.14),
            light: from + way * Self.spring(t - 0.156),
            stretch: min(0.2, abs(speed * way) / 5200)
        )
    }

    private static func ease(_ t: Double) -> Double { 1 - pow(1 - min(max(t, 0), 1), 3.2) }

    /// Response 0.62, damping 0.68: one small overshoot, like an air bubble in spirit.
    private static func spring(_ t: Double) -> Double {
        guard t > 0 else { return 0 }
        let w = 2 * Double.pi / 0.62, z = 0.68, d = w * (1 - z * z).squareRoot()
        return 1 - exp(-z * w * t) * (cos(d * t) + z * w / d * sin(d * t))
    }
}

/// Moves only the reflection on the glass. The bubble never follows the tilt.
@MainActor
@Observable
private final class Tilt {
    private(set) var offset: CGFloat = 0
    @ObservationIgnored private let motion = CMMotionManager()

    func start() {
        guard motion.isDeviceMotionAvailable, !motion.isDeviceMotionActive else { return }
        motion.deviceMotionUpdateInterval = 1 / 30
        motion.startDeviceMotionUpdates(to: .main) { [weak self] data, _ in
            guard let self, let roll = data?.attitude.roll else { return }
            let next = min(max(-roll * 14, -8), 8)
            // Half a point is the least anyone can see, so a phone on a table redraws nothing.
            MainActor.assumeIsolated { if abs(next - self.offset) > 0.5 { self.offset = next } }
        }
    }

    func stop() { motion.stopDeviceMotionUpdates() }
}

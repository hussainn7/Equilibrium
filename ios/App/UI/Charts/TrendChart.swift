import SwiftUI

/// One value per day as a line over your usual band. A bubble marks the last day.
struct TrendChart: View {
    /// Oldest first, one entry per day. nil leaves a gap; nothing is drawn across it.
    let points: [(day: String, value: Double?)]
    /// Your usual range.
    var usual: ClosedRange<Double>?
    /// nil fits the scale to the values.
    var domain: ClosedRange<Double>?
    var format: (Double) -> String = { "\(Int($0.rounded()))" }
    /// The day under the finger, so the title above can show its value.
    @Binding var selection: String?

    var body: some View {
        Canvas { ctx, size in
            let values = points.compactMap(\.value)
            guard let low = values.min(), let high = values.max() else { return }
            let range = domain ?? (low - 5)...(high + 5)
            func y(_ v: Double) -> CGFloat { size.height * (1 - (v - range.lowerBound) / (range.upperBound - range.lowerBound)) }
            var line = Path(), isOpen = false
            for (i, point) in points.enumerated() {
                guard let value = point.value else { isOpen = false; continue }
                let p = CGPoint(x: size.width * CGFloat(i) / CGFloat(max(points.count - 1, 1)), y: y(value))
                if isOpen { line.addLine(to: p) } else { line.move(to: p) }
                isOpen = true
            }
            ctx.stroke(line, with: .color(Palette.steel), lineWidth: 2)
        }
        .frame(height: 128)
    }
}

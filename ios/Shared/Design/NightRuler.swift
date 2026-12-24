import SwiftUI

extension SleepStage {
    /// The order used in every key and table.
    static let shown: [SleepStage] = [.awake, .rem, .light, .deep]

    var label: String {
        switch self {
        case .awake: return "Awake"
        case .rem: return "REM"
        case .light, .unknown: return "Light"
        case .deep: return "Deep"
        }
    }

    /// The deeper the sleep, the longer the line.
    var lineLength: CGFloat {
        switch self {
        case .awake: return 10
        case .rem: return 18
        case .light, .unknown: return 34
        case .deep: return 54
        }
    }

    /// Repeats what the length already says.
    var color: Color {
        switch self {
        case .awake: return Palette.ink
        case .rem: return Palette.spiritEdge
        case .light, .unknown: return Palette.steel2
        case .deep: return Palette.steel
        }
    }
}

/// The night as a ruler: one line per step hangs from a baseline, awake stands above it.
struct NightRuler: View {
    let night: Night
    /// 1 on Today, 1.85 on the sleep screen, 0.68 in the small widget.
    var scale: CGFloat = 1
    /// Smallest distance between two lines.
    var pitch: CGFloat = 2.85
    var lineWidth: CGFloat = 1.7
    /// 0…1, lines grow from the baseline.
    var growth: CGFloat = 1
    /// Part under the finger while scrubbing, 0…1.
    var cursor: CGFloat?

    @Environment(\.displayScale) private var displayScale

    private var above: CGFloat { 12 * scale }
    var height: CGFloat { above + 56 * scale }

    var body: some View {
        Canvas { ctx, size in
            let baseline = above
            // Steps people can count: 4 minutes when there is room for them.
            let steps: [Double] = [4, 5, 6, 8, 10, 12, 15]
            let step = steps.first { size.width / CGFloat(night.minutes / $0) >= pitch } ?? 20
            let parts = night.parts(max(1, Int(night.minutes / step)))
            let gap = size.width / CGFloat(parts.count)
            for (i, stage) in parts.enumerated() {
                let x = snap((CGFloat(i) + 0.5) * gap)
                let length = stage.lineLength * scale * growth
                let y = stage == .awake ? baseline - 0.6 - length : baseline + 0.6
                ctx.fill(
                    Path(CGRect(x: x - lineWidth / 2, y: y, width: lineWidth, height: length)), with: .color(stage.color)
                )
            }
            ctx.fill(Path(CGRect(x: 0, y: baseline - 0.6, width: size.width, height: 1.2)), with: .color(Palette.ink))
            if let cursor {
                ctx.fill(Path(CGRect(x: cursor * size.width - 0.5, y: 0, width: 1, height: size.height)), with: .color(Palette.steel))
            }
        }
        .frame(height: height)
        .accessibilityHidden(true)
    }

    private func snap(_ x: CGFloat) -> CGFloat { (x * displayScale).rounded() / displayScale }
}

/// Three short lines, the key for one stage.
struct StageSwatch: View {
    let stage: SleepStage

    var body: some View {
        Canvas { ctx, _ in
            let length = stage == .awake ? 6 : stage.lineLength / 54 * 15 + 1
            for x in [2, 6.5, 11] as [CGFloat] {
                ctx.fill(Path(CGRect(x: x - 1, y: stage == .awake ? 3 : 0, width: 2, height: length)), with: .color(stage.color))
            }
        }
        .frame(width: 13, height: 16)
        .accessibilityHidden(true)
    }
}

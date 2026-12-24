import SwiftUI

/// Sets a number by sliding a graduated scale under a fixed mark, like the drum of an
/// instrument. Runs from edge to edge.
struct ScaleDial: View {
    let name: String
    @Binding var value: Int
    let range: ClosedRange<Int>
    /// Distance between two lines.
    var step = 1
    /// Every so many units a line is long and carries its number.
    var major = 10
    var label: (Int) -> String = { "\($0)" }
    var spoken: (Int) -> String = { "\($0)" }

    @State private var position: Int?
    private static let pitch: CGFloat = 11

    var body: some View {
        GeometryReader { frame in
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(alignment: .top, spacing: 0) {
                    ForEach(marks, id: \.self) { line($0).frame(width: Self.pitch, height: 60, alignment: .top) }
                }
                .scrollTargetLayout()
            }
            .contentMargins(.horizontal, (frame.size.width - Self.pitch) / 2, for: .scrollContent)
            .scrollTargetBehavior(.viewAligned)
            .scrollPosition(id: $position, anchor: .center)
        }
        .frame(height: 60)
        .overlay(alignment: .top) { Palette.ink.frame(width: 2.4, height: 30).allowsHitTesting(false) }
        .sensoryFeedback(.selection, trigger: value)
        .onAppear { position = nearest(value) }
        .onChange(of: position) { _, new in if let new, new != nearest(value) { value = new } }
        .onChange(of: value) { _, new in if nearest(new) != position { position = nearest(new) } }
        .accessibilityElement()
        .accessibilityLabel(name)
        .accessibilityValue(spoken(value))
        .accessibilityAdjustableAction { direction in
            switch direction {
            case .increment: value = min(value + step, range.upperBound)
            case .decrement: value = max(value - step, range.lowerBound)
            @unknown default: break
            }
        }
    }

    private var marks: [Int] { Array(stride(from: range.lowerBound, through: range.upperBound, by: step)) }

    private func nearest(_ value: Int) -> Int {
        let steps = (Double(value - range.lowerBound) / Double(step)).rounded()
        return min(max(range.lowerBound + Int(steps) * step, range.lowerBound), range.upperBound)
    }

    private func line(_ mark: Int) -> some View {
        let isMajor = mark % major == 0, isHalf = mark % major == major / 2
        return VStack(spacing: 6) {
            Rectangle()
                .fill(isMajor ? Palette.ink2 : Palette.tick)
                .frame(width: isMajor ? 1.6 : 1.1, height: isMajor ? 22 : (isHalf ? 16 : 11))
            if isMajor {
                Text(label(mark)).font(Typeface.fixed(13)).foregroundStyle(Palette.ink2).fixedSize()
            }
        }
    }
}

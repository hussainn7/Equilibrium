import SwiftUI

/// Lets the lines of a chart grow the first time it comes into view.
struct GrowIn<Content: View>: View {
    @ViewBuilder let content: (CGFloat) -> Content

    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var isGrown = false

    var body: some View {
        Growing(growth: isGrown || reduceMotion ? 1 : 0, content: content)
            .background {
                if !isGrown, !reduceMotion {
                    GeometryReader { box in
                        let isVisible = box.frame(in: .global).midY < UIScreen.main.bounds.height - 90
                        Color.clear.onChange(of: isVisible, initial: true) { _, visible in
                            if visible { withAnimation(.easeOut(duration: 0.36)) { isGrown = true } }
                        }
                    }
                }
            }
    }
}

private struct Growing<Content: View>: View, Animatable {
    var growth: CGFloat
    let content: (CGFloat) -> Content

    var animatableData: CGFloat {
        get { growth }
        set { growth = newValue }
    }

    var body: some View { content(growth) }
}

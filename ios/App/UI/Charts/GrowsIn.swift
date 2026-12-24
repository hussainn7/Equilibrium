import SwiftUI

private struct IsOpenTabKey: EnvironmentKey { static let defaultValue = true }

extension EnvironmentValues {
    /// Tabs stay alive behind the open one; their charts wait until they are looked at.
    var isOpenTab: Bool {
        get { self[IsOpenTabKey.self] }
        set { self[IsOpenTabKey.self] = newValue }
    }
}

/// Lets the lines of a chart grow from their baseline the first time they are on screen.
struct GrowsIn<Content: View>: View {
    @ViewBuilder let content: (CGFloat) -> Content

    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.isOpenTab) private var isOpenTab
    @State private var isOnScreen = false
    @State private var growth: CGFloat = 0

    var body: some View {
        Growing(growth: reduceMotion ? 1 : growth, content: content)
            .opacity(reduceMotion ? growth : 1)
            .onGeometryChange(for: Bool.self) { proxy in
                guard let screen = proxy.bounds(of: .scrollView) else { return true }
                return screen.intersection(CGRect(origin: .zero, size: proxy.size)).height > proxy.size.height * 0.35
            } action: { isOnScreen = $0 }
            .onChange(of: isOnScreen && isOpenTab, initial: true) { _, isSeen in
                guard isSeen, growth == 0 else { return }
                withAnimation(.easeOut(duration: reduceMotion ? 0.2 : 0.36)) { growth = 1 }
            }
    }
}

/// Hands every step of the animation to the drawing.
private struct Growing<Content: View>: View, Animatable {
    var growth: CGFloat
    let content: (CGFloat) -> Content

    var animatableData: CGFloat {
        get { growth }
        set { growth = newValue }
    }

    var body: some View { content(growth) }
}

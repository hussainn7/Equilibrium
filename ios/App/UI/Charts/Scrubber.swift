import SwiftUI
import UIKit

/// Follows a finger along a chart: hold, or move sideways. Moving up or down still scrolls
/// the page, which a SwiftUI drag gesture inside a scroll view can't promise.
struct Scrubber: UIViewRepresentable {
    /// What is under a point: anything that changes when the finger reaches the next thing.
    let target: (CGFloat) -> Int
    /// The finger's position, or nil once it has gone.
    let onChange: (CGFloat?) -> Void

    func makeUIView(context: Context) -> UIView {
        let view = UIView(), coordinator = context.coordinator
        let pan = UIPanGestureRecognizer(target: coordinator, action: #selector(Coordinator.moved))
        let press = UILongPressGestureRecognizer(target: coordinator, action: #selector(Coordinator.moved))
        press.minimumPressDuration = 0.18
        for gesture in [pan, press] {
            gesture.delegate = coordinator
            view.addGestureRecognizer(gesture)
        }
        return view
    }

    func updateUIView(_ view: UIView, context: Context) { context.coordinator.parent = self }

    func makeCoordinator() -> Coordinator { Coordinator(self) }

    final class Coordinator: NSObject, UIGestureRecognizerDelegate {
        var parent: Scrubber
        private let haptic = UISelectionFeedbackGenerator()
        private var last: Int?

        init(_ parent: Scrubber) { self.parent = parent }

        @objc func moved(_ gesture: UIGestureRecognizer) {
            switch gesture.state {
            case .began, .changed:
                let x = gesture.location(in: gesture.view).x, target = parent.target(x)
                if target != last {
                    haptic.selectionChanged()
                    haptic.prepare()
                    last = target
                }
                parent.onChange(x)
            case .ended, .cancelled, .failed:
                last = nil
                parent.onChange(nil)
            default: break
            }
        }

        func gestureRecognizerShouldBegin(_ gesture: UIGestureRecognizer) -> Bool {
            guard let pan = gesture as? UIPanGestureRecognizer else { return true }
            let speed = pan.velocity(in: pan.view)
            return abs(speed.x) > abs(speed.y)
        }

        func gestureRecognizer(_ gesture: UIGestureRecognizer, shouldRecognizeSimultaneouslyWith other: UIGestureRecognizer) -> Bool {
            gesture.view === other.view
        }

        /// Scrolling and swiping back wait until this is clearly not a sideways move. The
        /// swipe that starts at the edge of the phone doesn't wait.
        func gestureRecognizer(_ gesture: UIGestureRecognizer, shouldBeRequiredToFailBy other: UIGestureRecognizer) -> Bool {
            gesture is UIPanGestureRecognizer && other is UIPanGestureRecognizer
                && !(other is UIScreenEdgePanGestureRecognizer) && gesture.view !== other.view
        }
    }
}

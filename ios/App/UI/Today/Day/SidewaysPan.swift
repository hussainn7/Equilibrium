import SwiftUI
import UIKit

/// Lies over a part of the page and follows a finger that moves sideways. Moving up or
/// down still scrolls, which a SwiftUI drag gesture inside a scroll view can't promise.
struct SidewaysPan: UIViewRepresentable {
    enum Phase {
        case moved(by: CGFloat)
        case ended(by: CGFloat, speed: CGFloat)
        case cancelled
    }

    var onTap: (() -> Void)?
    let onChange: (Phase) -> Void

    func makeUIView(context: Context) -> UIView {
        let view = UIView(), handler = context.coordinator
        let pan = UIPanGestureRecognizer(target: handler, action: #selector(Handler.pan))
        pan.delegate = handler
        pan.maximumNumberOfTouches = 1
        view.addGestureRecognizer(pan)
        if onTap != nil {
            view.addGestureRecognizer(UITapGestureRecognizer(target: handler, action: #selector(Handler.tap)))
        }
        return view
    }

    func updateUIView(_ view: UIView, context: Context) { context.coordinator.parent = self }
    func makeCoordinator() -> Handler { Handler(self) }

    final class Handler: NSObject, UIGestureRecognizerDelegate {
        var parent: SidewaysPan

        init(_ parent: SidewaysPan) { self.parent = parent }

        @objc func pan(_ gesture: UIPanGestureRecognizer) {
            let by = gesture.translation(in: gesture.view).x
            switch gesture.state {
            case .began, .changed: parent.onChange(.moved(by: by))
            case .ended: parent.onChange(.ended(by: by, speed: gesture.velocity(in: gesture.view).x))
            case .cancelled, .failed: parent.onChange(.cancelled)
            default: break
            }
        }

        @objc func tap() { parent.onTap?() }

        func gestureRecognizerShouldBegin(_ gesture: UIGestureRecognizer) -> Bool {
            guard let pan = gesture as? UIPanGestureRecognizer else { return true }
            let speed = pan.velocity(in: pan.view)
            return abs(speed.x) > abs(speed.y) * 1.2
        }

        /// The page waits with scrolling until this is clearly not a sideways move.
        func gestureRecognizer(_ gesture: UIGestureRecognizer, shouldBeRequiredToFailBy other: UIGestureRecognizer) -> Bool {
            gesture is UIPanGestureRecognizer && other is UIPanGestureRecognizer
                && !(other is UIScreenEdgePanGestureRecognizer) && gesture.view !== other.view
        }
    }
}

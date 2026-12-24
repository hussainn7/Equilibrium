import SwiftUI
import UIKit

/// Lies over a drawing and follows a finger that moves sideways. The page underneath keeps
/// every other touch, so it still scrolls up and down.
struct SidewaysPan: UIViewRepresentable {
    enum Phase {
        /// `x` is the place in the view, `by` the way travelled.
        case moved(x: CGFloat, by: CGFloat)
        case ended(by: CGFloat, speed: CGFloat)
        case cancelled
    }

    /// Also follow a finger that rests first, for reading values off a chart.
    var startsByHolding = false
    var onTap: (() -> Void)?
    let onChange: (Phase) -> Void

    func makeUIView(context: Context) -> UIView {
        let view = UIView(), handler = context.coordinator
        let pan = UIPanGestureRecognizer(target: handler, action: #selector(Handler.pan))
        pan.delegate = handler
        pan.maximumNumberOfTouches = 1
        view.addGestureRecognizer(pan)
        if startsByHolding {
            let hold = UILongPressGestureRecognizer(target: handler, action: #selector(Handler.hold))
            hold.minimumPressDuration = 0.2
            view.addGestureRecognizer(hold)
        }
        if onTap != nil {
            view.addGestureRecognizer(UITapGestureRecognizer(target: handler, action: #selector(Handler.tap)))
        }
        return view
    }

    func updateUIView(_ view: UIView, context: Context) { context.coordinator.parent = self }
    func makeCoordinator() -> Handler { Handler(self) }

    @MainActor
    final class Handler: NSObject, UIGestureRecognizerDelegate {
        var parent: SidewaysPan

        init(_ parent: SidewaysPan) { self.parent = parent }

        func gestureRecognizerShouldBegin(_ gesture: UIGestureRecognizer) -> Bool {
            guard let pan = gesture as? UIPanGestureRecognizer else { return true }
            let speed = pan.velocity(in: pan.view)
            return abs(speed.x) > abs(speed.y) * 1.2
        }

        @objc func pan(_ gesture: UIPanGestureRecognizer) {
            let by = gesture.translation(in: gesture.view).x
            switch gesture.state {
            case .began, .changed: parent.onChange(.moved(x: gesture.location(in: gesture.view).x, by: by))
            case .ended: parent.onChange(.ended(by: by, speed: gesture.velocity(in: gesture.view).x))
            case .cancelled, .failed: parent.onChange(.cancelled)
            default: break
            }
        }

        @objc func hold(_ gesture: UILongPressGestureRecognizer) {
            switch gesture.state {
            case .began, .changed: parent.onChange(.moved(x: gesture.location(in: gesture.view).x, by: 0))
            case .ended: parent.onChange(.ended(by: 0, speed: 0))
            case .cancelled, .failed: parent.onChange(.cancelled)
            default: break
            }
        }

        @objc func tap() { parent.onTap?() }
    }
}

extension View {
    /// Reads a chart under the finger: 0…1 along its width, nil when the finger is gone.
    func scrubbing(width inset: CGFloat = 0, _ position: Binding<CGFloat?>) -> some View {
        overlay {
            GeometryReader { box in
                SidewaysPan(startsByHolding: true) { phase in
                    if case .moved(let x, _) = phase {
                        position.wrappedValue = min(max(x / max(box.size.width - inset, 1), 0), 1)
                    } else {
                        position.wrappedValue = nil
                    }
                }
            }
            .accessibilityHidden(true)
        }
    }
}

import Core
import UIKit

/// How the parts of a screen arrive each time it is opened: each fades in and rises into its
/// place on the move spring, one after another, so the order of things is seen. Nothing waits for
/// it: what is arriving can be tapped already. With the system's motion reduced nothing arrives,
/// everything stands in its place.
@MainActor
enum Entrance {
    /// Whether anything arrives: false while the phone reduces motion.
    static var moves: Bool { !UIAccessibility.isReduceMotionEnabled }

    /// Lets `screen`, opened or come back to, play its opening. The one place that decides it: the
    /// navigator asks for every screen it puts on the display (see `Screen.opened`).
    static func open(_ screen: Screen) {
        if moves { screen.opened() }
    }

    /// Lets `view`, the `order`th of the views arriving together, rise in from a little further
    /// down than the one before it, so they arrive one after another although they start together.
    static func riseIn(_ view: UIView, order: Int, clock: FrameClock) {
        rise(view, clock: clock, from: CGFloat(Metrics.spaceXXL) * CGFloat(order + 1))
    }

    /// Lets `views` rise in one after another, the first after `delayMs` and each next one
    /// `Motion.stepMs` later, each from `Motion.rise` below its place. They are hidden until
    /// their turn.
    static func inTurn(_ views: [UIView], clock: FrameClock, delayMs: Int64 = 0) {
        guard moves else { return }
        for (i, view) in views.enumerated() {
            view.alpha = 0
            Later.run(afterMs: delayMs + Int64(i) * Motion.stepMs) { [weak view] in
                guard let view else { return }
                rise(view, clock: clock, from: CGFloat(Motion.rise))
            }
        }
    }

    /// Moves only up and down: a part of a screen coming in is slid sideways by the navigator
    /// at the same time, which keeps the rise.
    private static func rise(_ view: UIView, clock: FrameClock, from: CGFloat) {
        guard moves else {
            view.alpha = 1
            return
        }
        view.alpha = 0
        view.transform = CGAffineTransform(translationX: view.transform.tx, y: from)
        // The clock holds a moving value only weakly: the value holds itself until it settles.
        var arriving: AnimatedValue?
        arriving = AnimatedValue(clock: clock, initial: 0, threshold: 0.001) { [weak view] arrived in
            guard let view else { return }
            view.transform = CGAffineTransform(translationX: view.transform.tx, y: (1 - CGFloat(arrived)) * from)
            view.alpha = CGFloat(min(max(arrived, 0), 1))
        }
        arriving?.animateTo(1, spring: Motion.move) { arriving = nil }
    }
}

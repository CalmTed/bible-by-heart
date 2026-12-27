/// A finger's touch on a control, as UIKit reports it.
public enum PressTouch: Sendable {
    case began
    case moved
    case ended
    case cancelled
}

/// Sinks a control a little while a finger holds it and springs it back on release: `onScale`
/// receives the scale to give the control. The owner passes every touch to `touch`.
///
/// The press shows the moment the finger lands, so the control answers at once. A finger that
/// slides off by more than `slop` points lets go, and sliding back does not press again.
///
/// Used on the main thread only.
public final class PressScale {
    /// How far a finger may slide off a control and still hold it, in points: Android's touch slop.
    public static let touchSlop: Float = 8

    private let slop: Float
    private let scale: AnimatedValue
    /// Whether a finger holds the control: lifting it now is a tap.
    public private(set) var held = false

    public init(clock: FrameClock, slop: Float = touchSlop, onScale: @escaping (Float) -> Void) {
        self.slop = slop
        scale = AnimatedValue(clock: clock, initial: 1, threshold: 0.001, onChange: onScale)
    }

    /// A touch at (`x`, `y`) in a control of `width` by `height` points.
    public func touch(_ touch: PressTouch, x: Float, y: Float, width: Float, height: Float) {
        hold(Self.heldAfter(touch, x: x, y: y, width: width, height: height, slop: slop, held: held))
    }

    /// Springs back, for a control that stops taking touches while held.
    public func release() {
        hold(false)
    }

    private func hold(_ next: Bool) {
        if next == held { return }
        held = next
        scale.animateTo(held ? Motion.pressScale : 1, spring: Motion.quick)
    }

    /// Whether the control is held after `touch` at (`x`, `y`) on a control of `width` by
    /// `height` points, when it was `held` before.
    public static func heldAfter(
        _ touch: PressTouch,
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        slop: Float,
        held: Bool
    ) -> Bool {
        switch touch {
        case .began: true
        case .moved: held && x >= -slop && y >= -slop && x < width + slop && y < height + slop
        case .ended, .cancelled: false
        }
    }
}

import Core
import UIKit

/// A control that sinks a little while a finger holds it (`PressScale`) and runs `onPress` when
/// the finger lifts while still holding it, or when VoiceOver activates it. The kit's buttons
/// are built on it.
@MainActor
class PressControl: UIControl {
    private let onPress: () -> Void
    private lazy var press = PressScale(clock: clock) { [weak self] scale in
        guard let self else { return }
        // A part still rising in keeps its place while it sinks.
        self.transform = CGAffineTransform(translationX: self.transform.tx, y: self.transform.ty).scaledBy(
            x: CGFloat(scale), y: CGFloat(scale))
    }
    private let clock: FrameClock

    /// Where the finger last touched the control, so what a press starts can start there.
    let touchPoint = TouchPoint()

    init(clock: FrameClock, description: String? = nil, onPress: @escaping () -> Void) {
        self.clock = clock
        self.onPress = onPress
        super.init(frame: .zero)
        isAccessibilityElement = true
        accessibilityTraits = .button
        accessibilityLabel = description
    }

    required init?(coder: NSCoder) { nil }

    override var isEnabled: Bool {
        didSet {
            if !isEnabled { press.release() }
            accessibilityTraits = isEnabled ? .button : [.button, .notEnabled]
        }
    }

    override func beginTracking(_ touch: UITouch, with event: UIEvent?) -> Bool {
        report(.began, touch)
        return true
    }

    override func continueTracking(_ touch: UITouch, with event: UIEvent?) -> Bool {
        report(.moved, touch)
        return true
    }

    override func endTracking(_ touch: UITouch?, with event: UIEvent?) {
        if let touch {
            report(.moved, touch)
            let point = touch.location(in: self)
            touchPoint.record(.ended, x: Float(point.x), y: Float(point.y), width: Float(bounds.width), height: Float(bounds.height))
        }
        let tapped = press.held
        press.touch(.ended, x: 0, y: 0, width: 0, height: 0)
        if tapped && isEnabled { onPress() }
    }

    override func cancelTracking(with event: UIEvent?) {
        press.touch(.cancelled, x: 0, y: 0, width: 0, height: 0)
        touchPoint.record(.cancelled, x: 0, y: 0, width: 0, height: 0)
    }

    override func accessibilityActivate() -> Bool {
        guard isEnabled else { return false }
        onPress()
        return true
    }

    /// The press follows the control's own size, not its sunken one.
    private func report(_ phase: PressTouch, _ touch: UITouch) {
        let point = touch.location(in: self)
        touchPoint.record(phase, x: Float(point.x), y: Float(point.y), width: Float(bounds.width), height: Float(bounds.height))
        press.touch(
            phase, x: Float(point.x), y: Float(point.y),
            width: Float(bounds.width), height: Float(bounds.height)
        )
    }
}

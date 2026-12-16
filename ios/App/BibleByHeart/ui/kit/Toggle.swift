import Core
import UIKit

/// An on/off switch drawn at the end of a row: the accent gradient track with the knob at the
/// end when on, the empty-mark track with the knob at the start when off. The knob slides on
/// the quick spring and the gradient fades in under it. It takes no touches itself: the row it
/// sits in is the touch target and sets `isOn`.
@MainActor
final class Toggle: UIView {
    private let theme: Theme
    private let offTrack = CALayer()
    private let onTrack: CAGradientLayer
    private let knob = CALayer()

    /// 0 off, 1 on; the spring may pass either end a little.
    private lazy var shown = AnimatedValue(clock: clock, initial: isOn ? 1 : 0, threshold: 0.002) { [weak self] _ in
        self?.draw()
    }

    private let clock: FrameClock

    var isOn: Bool {
        didSet {
            guard isOn != oldValue else { return }
            shown.animateTo(isOn ? 1 : 0, spring: Motion.quick)
        }
    }

    init(theme: Theme, clock: FrameClock, on: Bool) {
        self.theme = theme
        self.clock = clock
        isOn = on
        onTrack = theme.gradient(radius: Metrics.cornerPill)
        super.init(frame: .zero)
        isUserInteractionEnabled = false
        isAccessibilityElement = false
        theme.rounded(offTrack, color: theme.palette.emptyMark, radius: Metrics.cornerPill)
        layer.addSublayer(offTrack)
        layer.addSublayer(onTrack)
        layer.addSublayer(knob)
        setContentHuggingPriority(.required, for: .horizontal)
        setContentCompressionResistancePriority(.required, for: .horizontal)
    }

    required init?(coder: NSCoder) { nil }

    override var intrinsicContentSize: CGSize { CGSize(width: CGFloat(Self.width), height: CGFloat(Self.height)) }

    override func layoutSubviews() {
        super.layoutSubviews()
        draw()
    }

    private func draw() {
        let t = shown.value
        let seen = min(max(t, 0), 1)
        let height = bounds.height
        let radius = height / 2 - CGFloat(Self.knobInset)
        let from = height / 2
        let to = bounds.width - height / 2
        let offKnob = theme.isDark ? theme.palette.textSecond : Self.knobColor
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        offTrack.frame = bounds
        onTrack.frame = bounds
        onTrack.opacity = seen
        Pill.round(offTrack, onTrack)
        knob.backgroundColor = theme.color(blend(offKnob, Self.knobColor, seen)).cgColor
        knob.cornerRadius = radius
        let x = from + (to - from) * CGFloat(t)
        knob.frame = CGRect(x: x - radius, y: height / 2 - radius, width: 2 * radius, height: 2 * radius)
        CATransaction.commit()
    }

    private static let width: Float = 48
    private static let height: Float = 28
    private static let knobInset: Float = 3
    private static let knobColor: UInt32 = 0xFFFF_FFFF
}

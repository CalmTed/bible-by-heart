import Core
import UIKit

/// The five levels as round steps in a row, from the start: the chosen one filled with the accent
/// gradient, the one ready to take ringed with it, the others on `plate`, the card color unless
/// the steps stand on a card, and those not reached yet faded and not to be tapped. A tap on an
/// earned step runs `onPick` with its level. The steps shrink together on a screen too narrow
/// for them.
@MainActor
final class LevelSteps: UIView {
    private let theme: Theme
    private let strings: Strings
    private var steps: [Step] = []

    init(theme: Theme, clock: FrameClock, strings: Strings, plate: UInt32? = nil, onPick: @escaping (PassageLevel) -> Void) {
        self.theme = theme
        self.strings = strings
        super.init(frame: .zero)
        steps = PassageLevel.allCases.map { level in
            let step = Step(theme: theme, clock: clock, number: level.number, plate: plate ?? theme.palette.surface) { onPick(level) }
            addSubview(step)
            return step
        }
    }

    required init?(coder: NSCoder) { nil }

    /// Paints the steps: `chosen` filled, `ready` ringed, the levels past `reached` faded.
    func show(chosen: PassageLevel, reached: PassageLevel, ready: PassageLevel?) {
        for (step, level) in zip(steps, PassageLevel.allCases) {
            let earned = level <= reached
            step.isEnabled = earned
            step.paint(chosen: level == chosen, ready: level == ready, earned: earned)
            let key =
                level == chosen ? "passage_editor_level_chosen" : earned ? "passage_editor_level_step" : "passage_editor_level_not_reached"
            step.accessibilityLabel = strings.format(key, level.number)
            step.accessibilityTraits = level == chosen ? [.button, .selected] : earned ? .button : [.button, .notEnabled]
        }
    }

    /// A step's side, given `width` for the row.
    private func side(_ width: CGFloat) -> CGFloat {
        let count = CGFloat(steps.count)
        return min(CGFloat(Self.side), (width - CGFloat(Self.gap) * (count - 1)) / count)
    }

    override var intrinsicContentSize: CGSize {
        let count = CGFloat(steps.count)
        return CGSize(width: CGFloat(Self.side) * count + CGFloat(Self.gap) * (count - 1), height: CGFloat(Self.side))
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        let side = side(bounds.width)
        var x: CGFloat = 0
        for step in steps {
            step.frame = CGRect(x: x, y: (bounds.height - side) / 2, width: side, height: side)
            x += side + CGFloat(Self.gap)
        }
    }

    /// A step's side, in points: the platform's minimum touch target.
    private static let side: Float = 48

    /// Between two steps, in points.
    private static let gap: Float = Metrics.spaceM
}

/// One round step that sinks under the finger.
@MainActor
private final class Step: PressControl {
    private let theme: Theme
    private let plate: UInt32
    private let number: Label
    private let ring: CAGradientLayer
    private let inside: CALayer

    init(theme: Theme, clock: FrameClock, number: Int, plate: UInt32, onPress: @escaping () -> Void) {
        self.theme = theme
        self.plate = plate
        self.number = Label(theme: theme, style: .bodyStrong, text: String(number))
        let outline = theme.gradientOutline(radius: Metrics.cornerPill)
        ring = outline.ring
        inside = outline.inside
        super.init(clock: clock, onPress: onPress)
        layer.addSublayer(ring)
        layer.cornerRadius = CGFloat(Metrics.cornerPill)
        self.number.textAlignment = .center
        self.number.isUserInteractionEnabled = false
        addSubview(self.number)
    }

    required init?(coder: NSCoder) { nil }

    func paint(chosen: Bool, ready: Bool, earned: Bool) {
        ring.isHidden = !chosen && !ready
        inside.isHidden = chosen
        layer.backgroundColor = theme.color(plate).cgColor
        number.textColor = theme.color(
            chosen ? theme.palette.onAccent : earned ? theme.palette.text : theme.palette.textSecond)
        alpha = earned ? 1 : CGFloat(Metrics.disabledAlpha)
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        let radius = bounds.width / 2
        layer.cornerRadius = radius
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        ring.frame = bounds
        ring.cornerRadius = radius
        let outline = CGFloat(Metrics.outline)
        inside.frame = bounds.insetBy(dx: outline, dy: outline)
        inside.cornerRadius = radius - outline
        CATransaction.commit()
        number.frame = bounds
    }
}
